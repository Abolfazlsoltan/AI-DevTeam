import io
import tarfile
import unittest

from automation.agents.run_agent import issue_is_blocked_by_automation, redact_text, sanitize_repository_archive
from automation.agents.publish_patch import validate_patch


def make_archive(entries):
    output = io.BytesIO()
    with tarfile.open(fileobj=output, mode="w:gz") as archive:
        for path, content in entries:
            data = content if isinstance(content, bytes) else content.encode("utf-8")
            info = tarfile.TarInfo(name=f"demo-main/{path}")
            info.size = len(data)
            archive.addfile(info, io.BytesIO(data))
    return output.getvalue()


class AutomationIssueStateTests(unittest.TestCase):
    def test_completed_or_blocked_issue_is_not_selected_again(self):
        for label in ("ai-devteam-in-progress", "ai-devteam-pr-open", "ai-devteam-needs-human"):
            self.assertTrue(issue_is_blocked_by_automation([{"name": label}]))

    def test_normal_issue_remains_available(self):
        self.assertFalse(issue_is_blocked_by_automation([{"name": "bug"}]))
        self.assertFalse(issue_is_blocked_by_automation([]))


class SnapshotSecurityTests(unittest.TestCase):
    def test_removes_sensitive_paths_and_secret_material(self):
        archive = make_archive([
            ("README.md", "# Demo\n"),
            ("src/main.py", "print('safe')\n"),
            (".env", "API_TOKEN=not-for-agent\n"),
            ("config/local.properties", "sdk.dir=/private\n"),
            ("signing/release.jks", "not a real keystore"),
            ("docs/example.txt", "sk-or-v1-abcdefghijklmnopqrstuvwxyz012345"),
        ])
        sanitized, kept, excluded = sanitize_repository_archive(archive)
        self.assertEqual(kept, 2)
        self.assertGreaterEqual(excluded, 4)
        with tarfile.open(fileobj=io.BytesIO(sanitized), mode="r:gz") as result:
            names = {member.name for member in result.getmembers() if member.isfile()}
        self.assertEqual(names, {"README.md", "src/main.py"})

    def test_redacts_known_provider_tokens_from_issue_text(self):
        source = "public note sk-or-v1-abcdefghijklmnopqrstuvwxyz012345 end"
        redacted = redact_text(source)
        self.assertNotIn("sk-or-v1-", redacted)
        self.assertIn("[REDACTED_SECRET]", redacted)


class PatchPublicationSecurityTests(unittest.TestCase):
    def test_accepts_a_normal_source_patch(self):
        patch = (
            "diff --git a/src/main.py b/src/main.py\n"
            "index 1111111..2222222 100644\n"
            "--- a/src/main.py\n"
            "+++ b/src/main.py\n"
            "@@ -1 +1 @@\n"
            "-print('old')\n"
            "+print('new')\n"
        )
        validate_patch(patch)

    def test_rejects_environment_files(self):
        patch = (
            "diff --git a/.env.production b/.env.production\n"
            "new file mode 100644\n"
            "--- /dev/null\n"
            "+++ b/.env.production\n"
            "@@ -0,0 +1 @@\n"
            "+VALUE=hidden\n"
        )
        with self.assertRaises(RuntimeError):
            validate_patch(patch)

    def test_rejects_provider_secrets(self):
        patch = (
            "diff --git a/config.py b/config.py\n"
            "index 1111111..2222222 100644\n"
            "--- a/config.py\n"
            "+++ b/config.py\n"
            "@@ -1 +1 @@\n"
            "-KEY = ''\n"
            "+KEY = 'sk-or-v1-abcdefghijklmnopqrstuvwxyz012345'\n"
        )
        with self.assertRaises(RuntimeError):
            validate_patch(patch)


if __name__ == "__main__":
    unittest.main()
