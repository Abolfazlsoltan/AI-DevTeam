package com.aidevteam.workspace

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkspacePolicyTest {
    @Test
    fun acceptsNormalRelativePaths() {
        assertEquals("app/src/main/AndroidManifest.xml",
            WorkspacePolicy.validatePath("app\\src\\main\\AndroidManifest.xml"))
        assertEquals(".github/workflows/android.yml",
            WorkspacePolicy.validatePath(".github/workflows/android.yml"))
    }

    @Test
    fun rejectsTraversalAndMetadataDirectories() {
        val invalid = listOf(
            "../secret.txt",
            "app/../../secret.txt",
            "/etc/passwd",
            "~/id_rsa",
            ".git/config",
            ".GIT/config",
            "app/.git/index",
            "BUILD/output.apk",
            "folder//file.txt"
        )
        invalid.forEach { path ->
            assertFalse(
                "Path should have been rejected: $path",
                runCatching { WorkspacePolicy.validatePath(path) }.isSuccess
            )
        }
    }

    @Test
    fun identifiesSecretsRegardlessOfDirectoryDepthOrCase() {
        val sensitive = listOf(
            ".env",
            ".env.production",
            "config/.env.local",
            "credentials.json",
            "service-account-key.json",
            ".ssh/id_ed25519",
            ".aws/credentials",
            "signing/release.jks",
            "certs/private.PEM",
            "keys/deploy.key"
        )
        sensitive.forEach { path ->
            assertTrue("Sensitive path was not detected: $path", WorkspacePolicy.isSensitivePath(path))
        }
        assertFalse(WorkspacePolicy.isSensitivePath("app/src/main/MainActivity.kt"))
        assertFalse(WorkspacePolicy.isSensitivePath(".env.example"))
        assertFalse(WorkspacePolicy.isSensitivePath("config/.env.template"))
    }

    @Test
    fun classifiesHighImpactAndSecretChangesCorrectly() {
        fun change(path: String, operation: FileOperation = FileOperation.UPDATE) =
            ProposedFileChange(path, operation, "content", "test", ReviewRisk.LOW)

        assertEquals(
            ReviewRisk.HIGH,
            WorkspacePolicy.classify(change("app/build.gradle.kts"), 1)
        )
        assertEquals(
            ReviewRisk.HIGH,
            WorkspacePolicy.classify(change("src/main/AndroidManifest.xml"), 1)
        )
        assertEquals(
            ReviewRisk.HIGH,
            WorkspacePolicy.classify(change(".github/workflows/android.yml"), 1)
        )
        assertEquals(
            ReviewRisk.HIGH,
            WorkspacePolicy.classify(change("README.md", FileOperation.DELETE), 1)
        )
        assertEquals(
            ReviewRisk.MEDIUM,
            WorkspacePolicy.classify(change("src/MainActivity.kt"), 1)
        )
        assertEquals(
            ReviewRisk.LOW,
            WorkspacePolicy.classify(change("notes/overview.md"), 1)
        )
        assertEquals(
            ReviewRisk.CRITICAL,
            WorkspacePolicy.classify(change(".env"), 1)
        )
    }

    @Test
    fun approvalAndBlockPoliciesAreSeparate() {
        val ordinary = ProposedFileChange(
            "notes.md", FileOperation.UPDATE, "text", "copy", ReviewRisk.LOW
        )
        val high = ProposedFileChange(
            "app/build.gradle.kts", FileOperation.UPDATE, "plugins {}", "build config", ReviewRisk.HIGH
        )
        val critical = ProposedFileChange(
            ".env", FileOperation.CREATE, "TOKEN=x", "secret", ReviewRisk.CRITICAL
        )

        assertFalse(WorkspacePolicy.requiresApproval(listOf(ordinary)))
        assertTrue(WorkspacePolicy.requiresApproval(listOf(high)))
        assertFalse(WorkspacePolicy.containsBlockedChange(listOf(high)))
        assertTrue(WorkspacePolicy.containsBlockedChange(listOf(critical)))
    }

    @Test
    fun staleFileProposalsCannotOverwriteNewerVersions() {
        assertTrue(WorkspacePolicy.expectedVersionMatches(3, 3))
        assertFalse(WorkspacePolicy.expectedVersionMatches(4, 3))
        // Legacy proposals without a recorded version remain applicable only when
        // the caller deliberately accepts the compatibility path.
        assertTrue(WorkspacePolicy.expectedVersionMatches(4, null))
    }

    @Test
    fun onlyExplicitlyDeletedWorkspacePathsAreSynced() {
        val revisions = listOf(
            FileRevision("p", "README.md", "old", 1L, 1),
            FileRevision("p", "src/Main.kt", "old", 2L, 1),
            FileRevision("p", ".env", "secret", 3L, 1)
        )
        val current = listOf(
            WorkspaceFile("p", "src/Main.kt", "new", 4L, 2),
            WorkspaceFile("p", "build.gradle.kts", "plugins {}", 5L, 1)
        )

        assertEquals(listOf("README.md"), WorkspacePolicy.findDeletedPaths(revisions, current))
    }

    @Test
    fun enforcesProjectFileAndBatchLimits() {
        assertEquals(256 * 1024, WorkspacePolicy.MAX_FILE_BYTES)
        assertEquals(5 * 1024 * 1024, WorkspacePolicy.MAX_PROJECT_BYTES)
        assertEquals(250, WorkspacePolicy.MAX_FILES_PER_PROJECT)
        assertEquals(20, WorkspacePolicy.MAX_CHANGES_PER_BATCH)
    }
}
