#!/usr/bin/env python3
"""Move a failed autonomous task to a visible human-review state."""

from __future__ import annotations

import argparse
import json
import os
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path
from typing import Any

API_ROOT = "https://api.github.com"
STATUS_LABELS = {
    "ai-devteam-in-progress": ("1D76DB", "An AI DevTeam agent currently owns this issue."),
    "ai-devteam-pr-open": ("0E8A16", "A reviewable AI DevTeam pull request is open for this issue."),
    "ai-devteam-needs-human": ("D93F0B", "An AI DevTeam run needs human review or a retry decision."),
}


def api_request(url: str, token: str, method: str = "GET", payload: dict[str, Any] | None = None) -> Any:
    data = json.dumps(payload).encode() if payload is not None else None
    headers = {
        "Authorization": f"Bearer {token}",
        "Accept": "application/vnd.github+json",
        "X-GitHub-Api-Version": "2022-11-28",
        "User-Agent": "AI-DevTeam-OpenHands",
    }
    if data is not None:
        headers["Content-Type"] = "application/json"
    request = urllib.request.Request(url, data=data, method=method, headers=headers)
    try:
        with urllib.request.urlopen(request, timeout=40) as response:
            raw = response.read()
            return json.loads(raw) if raw else None
    except urllib.error.HTTPError as error:
        detail = error.read().decode("utf-8", "replace")[:800]
        raise RuntimeError(f"GitHub API {method} failed (HTTP {error.code}): {detail}") from error


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--repository", required=True)
    parser.add_argument("--summary", required=True)
    parser.add_argument("--reason", default="The autonomous GitHub Actions run failed before producing a reviewable Pull Request.")
    args = parser.parse_args()
    repo = args.repository.strip()
    token = os.getenv("AI_DEVTEAM_GITHUB_TOKEN", "").strip()
    if not token:
        raise SystemExit("AI_DEVTEAM_GITHUB_TOKEN is required to mark a failed issue.")
    if "/" not in repo:
        raise SystemExit("Repository must use owner/name format.")

    summary = json.loads(Path(args.summary).read_text(encoding="utf-8"))
    issue_number = int(summary.get("issue_number", 0))
    if summary.get("repository") != repo or issue_number <= 0:
        raise RuntimeError("Run summary does not match the repository or contain a valid issue number.")

    for old_status in STATUS_LABELS:
        if old_status == "ai-devteam-needs-human":
            continue
        url = (
            f"{API_ROOT}/repos/{repo}/issues/{issue_number}/labels/"
            f"{urllib.parse.quote(old_status, safe='')}"
        )
        try:
            api_request(url, token, "DELETE")
        except RuntimeError as error:
            if "404" not in str(error) and "Not Found" not in str(error):
                raise

    labels = api_request(f"{API_ROOT}/repos/{repo}/labels?per_page=100", token)
    name = "ai-devteam-needs-human"
    if not any(item.get("name") == name for item in labels):
        try:
            api_request(
                f"{API_ROOT}/repos/{repo}/labels",
                token,
                "POST",
                {"name": name, "color": STATUS_LABELS[name][0], "description": STATUS_LABELS[name][1]},
            )
        except RuntimeError as error:
            if "already_exists" not in str(error) and "422" not in str(error):
                raise

    api_request(
        f"{API_ROOT}/repos/{repo}/issues/{issue_number}/labels",
        token,
        "POST",
        {"labels": [name]},
    )
    api_request(
        f"{API_ROOT}/repos/{repo}/issues/{issue_number}/comments",
        token,
        "POST",
        {
            "body": (
                "## AI DevTeam run failed and needs attention\n\n"
                + args.reason[:1200]
                + "\n\nThis issue is marked ai-devteam-needs-human so the next scheduled run "
                "will not repeat the same task. Review the Actions log, fix the blocker, then "
                "remove this label to allow the issue to be retried."
            )
        },
    )
    print(f"Marked {repo} issue #{issue_number} for human follow-up.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
