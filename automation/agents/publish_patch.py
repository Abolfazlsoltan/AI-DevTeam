#!/usr/bin/env python3
"""Publish a sandbox-generated patch as a branch and human-review Pull Request."""

from __future__ import annotations

import argparse
import base64
import json
import os
import re
import subprocess
import tempfile
import urllib.error
import urllib.parse
import urllib.request
from datetime import datetime, timezone
from pathlib import Path
from typing import Any

API_ROOT = "https://api.github.com"
MAX_PATCH_BYTES = 2_500_000
BLOCKED_PATH_PARTS = (
    ".env", ".ssh", ".aws", "keystore", "credentials", "secrets.",
    "id_rsa", "id_ed25519", "private_key", "service-account",
)
BLOCKED_EXTENSIONS = (".jks", ".keystore", ".p12", ".pfx", ".pem", ".key")
SECRET_PATTERNS = (
    re.compile(r"-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----"),
    re.compile(r"\bgh[pousr]_[A-Za-z0-9_]{30,}\b"),
    re.compile(r"\bsk-or-v1-[A-Za-z0-9_-]{24,}\b"),
    re.compile(r"\bAKIA[0-9A-Z]{16}\b"),
)


def run(command: list[str], cwd: Path, env: dict[str, str] | None = None) -> str:
    result = subprocess.run(
        command,
        cwd=str(cwd),
        env=env,
        text=True,
        stdout=subprocess.PIPE,
        stderr=subprocess.PIPE,
        check=False,
    )
    if result.returncode:
        raise RuntimeError(
            f"Command failed ({result.returncode}): {' '.join(command)}\n"
            f"{result.stderr[-1800:]}"
        )
    return result.stdout.strip()


def api_request(url: str, token: str, method: str = "GET", payload: dict[str, Any] | None = None) -> Any:
    body = json.dumps(payload).encode() if payload is not None else None
    headers = {
        "Authorization": f"Bearer {token}",
        "Accept": "application/vnd.github+json",
        "X-GitHub-Api-Version": "2022-11-28",
        "User-Agent": "AI-DevTeam-OpenHands",
    }
    if body is not None:
        headers["Content-Type"] = "application/json"
    request = urllib.request.Request(url, data=body, method=method, headers=headers)
    try:
        with urllib.request.urlopen(request, timeout=45) as response:
            raw = response.read()
            return json.loads(raw) if raw else None
    except urllib.error.HTTPError as error:
        detail = error.read().decode("utf-8", "replace")[:900]
        raise RuntimeError(f"GitHub API {method} failed (HTTP {error.code}): {detail}") from error



IN_PROGRESS_LABEL = "ai-devteam-in-progress"
PR_OPEN_LABEL = "ai-devteam-pr-open"
NEEDS_HUMAN_LABEL = "ai-devteam-needs-human"


def ensure_label(repo: str, token: str, name: str, color: str, description: str) -> None:
    labels = api_request(f"{API_ROOT}/repos/{repo}/labels?per_page=100", token)
    if any(item.get("name") == name for item in labels):
        return
    try:
        api_request(
            f"{API_ROOT}/repos/{repo}/labels",
            token,
            "POST",
            {"name": name, "color": color, "description": description[:100]},
        )
    except RuntimeError as error:
        if "already_exists" not in str(error) and "422" not in str(error):
            raise


def change_issue_status(
    repo: str,
    token: str,
    issue_number: int,
    status: str,
    comment: str,
) -> None:
    definitions = {
        IN_PROGRESS_LABEL: ("1D76DB", "An AI DevTeam agent currently owns this issue."),
        PR_OPEN_LABEL: ("0E8A16", "A reviewable AI DevTeam pull request is open for this issue."),
        NEEDS_HUMAN_LABEL: ("D93F0B", "An AI DevTeam run needs human review or a retry decision."),
    }
    for old_status in definitions:
        if old_status == status:
            continue
        label_url = (
            f"{API_ROOT}/repos/{repo}/issues/{issue_number}/labels/"
            f"{urllib.parse.quote(old_status, safe='')}"
        )
        try:
            api_request(label_url, token, "DELETE")
        except RuntimeError as error:
            if "404" not in str(error) and "Not Found" not in str(error):
                raise
    color, description = definitions[status]
    ensure_label(repo, token, status, color, description)
    api_request(
        f"{API_ROOT}/repos/{repo}/issues/{issue_number}/labels",
        token,
        "POST",
        {"labels": [status]},
    )
    if comment.strip():
        api_request(
            f"{API_ROOT}/repos/{repo}/issues/{issue_number}/comments",
            token,
            "POST",
            {"body": comment.strip()[:5000]},
        )


def validate_patch(patch: str) -> None:
    if not patch.strip():
        raise RuntimeError("The sandbox produced no code changes.")
    encoded = patch.encode("utf-8")
    if len(encoded) > MAX_PATCH_BYTES:
        raise RuntimeError("Patch exceeds the publication safety limit.")
    paths = re.findall(r"^diff --git a/(.*?) b/(.*?)$", patch, flags=re.MULTILINE)
    if not paths:
        raise RuntimeError("Patch contains no recognizable Git file changes.")
    for left, right in paths:
        for path in (left, right):
            normalized = path.replace("\\", "/").lower()
            parts = normalized.split("/")
            if any(part in BLOCKED_PATH_PARTS or part.startswith(".env") for part in parts):
                raise RuntimeError(f"Sensitive path rejected from autonomous patch: {path}")
            if normalized.endswith(BLOCKED_EXTENSIONS):
                raise RuntimeError(f"Private credential file rejected from autonomous patch: {path}")
    for pattern in SECRET_PATTERNS:
        if pattern.search(patch):
            raise RuntimeError("Patch rejected because it appears to contain a credential or private key.")


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--repository", required=True)
    parser.add_argument("--patch", required=True)
    parser.add_argument("--summary", required=True)
    args = parser.parse_args()

    repo = args.repository.strip()
    token = os.getenv("AI_DEVTEAM_GITHUB_TOKEN", "").strip()
    if not token:
        raise SystemExit("AI_DEVTEAM_GITHUB_TOKEN is required to publish a Pull Request.")
    if not re.fullmatch(r"[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+", repo):
        raise SystemExit("Repository must use owner/name format.")

    patch_path = Path(args.patch)
    patch = patch_path.read_text(encoding="utf-8", errors="strict") if patch_path.is_file() else ""
    summary = json.loads(Path(args.summary).read_text(encoding="utf-8"))
    if summary.get("repository") != repo:
        raise RuntimeError("Patch repository does not match the selected target.")
    issue_number = int(summary.get("issue_number", 0))
    if issue_number <= 0:
        raise RuntimeError("Agent summary does not contain a valid claimed issue number.")

    if not patch.strip():
        report = str(summary.get("report", "")).strip()
        change_issue_status(
            repo,
            token,
            issue_number,
            NEEDS_HUMAN_LABEL,
            "## AI DevTeam run needs attention\n\n"
            "The agent completed without a publishable code patch. The issue is marked "
            "ai-devteam-needs-human so later scheduled runs do not repeat the same task.\n\n"
            + (
                report[:3500]
                if report
                else "Review the GitHub Actions run log, refine the issue, or remove the status label to retry."
            ),
        )
        print(f"No patch for {repo} issue #{issue_number}; marked needs human review.")
        return 0

    validate_patch(patch)
    repository_info = api_request(f"{API_ROOT}/repos/{repo}", token)
    base_branch = str(repository_info.get("default_branch") or summary.get("default_branch") or "main")
    issue_title = str(summary.get("issue_title") or "Autonomous engineering update")[:85]
    timestamp = datetime.now(timezone.utc).strftime("%Y%m%d-%H%M%S")
    branch = f"ai-devteam/issue-{issue_number}-{timestamp}"

    # The token is injected only into this host-side publication process.
    # It is never forwarded to the Docker sandbox or the OpenHands agent.
    git_env = os.environ.copy()
    credential = base64.b64encode(f"x-access-token:{token}".encode()).decode()
    git_env["GIT_CONFIG_COUNT"] = "1"
    git_env["GIT_CONFIG_KEY_0"] = "http.https://github.com/.extraheader"
    git_env["GIT_CONFIG_VALUE_0"] = f"AUTHORIZATION: basic {credential}"

    with tempfile.TemporaryDirectory(prefix="ai-devteam-publish-") as temp:
        root = Path(temp)
        work = root / "repository"
        run(
            ["git", "clone", "--depth", "1", "--branch", base_branch, f"https://github.com/{repo}.git", str(work)],
            cwd=root,
            env=git_env,
        )
        patch_file = root / "agent.patch"
        patch_file.write_text(patch, encoding="utf-8")
        run(["git", "apply", "--index", str(patch_file)], cwd=work, env=git_env)
        run(["git", "config", "user.name", "AI DevTeam"], cwd=work)
        run(["git", "config", "user.email", "ai-devteam@users.noreply.github.com"], cwd=work)
        run(["git", "checkout", "-b", branch], cwd=work)
        run(["git", "commit", "-m", f"feat: {issue_title} (#{issue_number})"], cwd=work)
        run(["git", "push", "origin", branch], cwd=work, env=git_env)

    report = str(summary.get("report", "")).strip()
    issue_url = str(summary.get("issue_url", "")).strip()
    body = (
        "## AI DevTeam autonomous change\n\n"
        f"- Issue: #{issue_number} — {issue_title}\n"
        f"- Runtime: OpenHands Software Agent SDK in an isolated DockerWorkspace\n"
        f"- Model: {summary.get('model', 'configured OpenRouter model')}\n"
        f"- Triage: {summary.get('triage_reason', '')}\n\n"
        + (f"Original issue: {issue_url}\n\n" if issue_url else "")
        + "## Agent report\n\n"
        + (report[:9000] if report else "The agent produced a code patch. Review the diff and run repository CI.")
        + f"\n\nCloses #{issue_number} when this PR is merged.\n\n"
        + "This Pull Request is for human review. It has not been merged automatically."
    )
    pull = api_request(
        f"{API_ROOT}/repos/{repo}/pulls",
        token,
        "POST",
        {
            "title": f"AI DevTeam: {issue_title}",
            "head": branch,
            "base": base_branch,
            "body": body,
            "maintainer_can_modify": True,
        },
    )
    change_issue_status(
        repo,
        token,
        issue_number,
        PR_OPEN_LABEL,
        f"AI DevTeam opened review PR #{pull['number']}: {pull['html_url']}\n\n"
        "The issue will close automatically when the PR is merged. The next scheduled run "
        "will skip this issue and select another available task.",
    )
    print(f"Created PR #{pull['number']}: {pull['html_url']}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
