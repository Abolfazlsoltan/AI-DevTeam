package com.aidevteam.workspace

import java.util.UUID

data class WorkspaceProject(
    val id: String,
    val name: String,
    val description: String,
    val createdAt: Long,
    val updatedAt: Long
)

data class WorkspaceFile(
    val projectId: String,
    val path: String,
    val content: String,
    val updatedAt: Long,
    val version: Int
)

data class FileRevision(
    val projectId: String,
    val path: String,
    val content: String,
    val savedAt: Long,
    val version: Int
)

enum class FileOperation { CREATE, UPDATE, DELETE }
enum class ReviewRisk { LOW, MEDIUM, HIGH, CRITICAL }
enum class ChangeBatchStatus { PENDING, APPLIED, REJECTED, BLOCKED }

data class ProposedFileChange(
    val path: String,
    val operation: FileOperation,
    val content: String,
    val summary: String,
    val risk: ReviewRisk,
    val expectedVersion: Int? = null
)

data class ChangeBatch(
    val id: String,
    val projectId: String,
    val title: String,
    val summary: String,
    val createdAt: Long,
    val status: ChangeBatchStatus,
    val changes: List<ProposedFileChange>
)

object WorkspacePolicy {
    const val MAX_FILE_BYTES = 256 * 1024
    const val MAX_PROJECT_BYTES = 5 * 1024 * 1024
    const val MAX_FILES_PER_PROJECT = 250
    const val MAX_CHANGES_PER_BATCH = 20
    const val MAX_REVISIONS_PER_FILE = 12

    private val secretNames = setOf(
        "local.properties", "secrets.properties", "credentials.json",
        "service-account.json", "service-account-key.json", "auth.json",
        ".npmrc", ".pypirc", ".netrc", "netrc", "id_rsa", "id_ed25519",
        "id_ecdsa", "id_ed25519_sk", "id_rsa_sk", "secrets.yaml",
        "secrets.yml", "secrets.json", "vault-token"
    )

    /**
     * Sensitive local files stay local: never send them to a model or include them
     * in project archives. Users can still keep/edit them inside the app sandbox.
     */
    fun isSensitivePath(rawPath: String): Boolean {
        val normalized = runCatching { validatePath(rawPath) }.getOrDefault(rawPath.replace('\\', '/'))
        val segments = normalized.split('/').map { it.lowercase() }
        val fileName = segments.lastOrNull().orEmpty()
        val sensitiveDirectories = setOf(".ssh", ".aws", ".azure", ".gnupg", ".secrets")
        if (segments.any { it in sensitiveDirectories }) return true
        if (fileName in secretNames) return true
        if (fileName in setOf(".env.example", ".env.sample", ".env.template", ".env.dist")) return false
        if (fileName == ".env" || fileName.startsWith(".env.")) return true
        if (fileName.endsWith(".jks") || fileName.endsWith(".keystore")) return true
        if (fileName.endsWith(".pem") || fileName.endsWith(".p12") || fileName.endsWith(".pfx")) return true
        if (fileName.endsWith(".key") || fileName.endsWith(".mobileprovision")) return true
        return false
    }

    fun validatePath(rawPath: String): String {
        val path = rawPath.trim().replace('\\', '/')
        require(path.isNotBlank()) { "مسیر فایل خالی است." }
        require(path.length <= 180) { "مسیر فایل بیش از حد طولانی است." }
        require(!path.startsWith("/") && !path.startsWith("~")) { "مسیر باید نسبی باشد." }
        require(!path.contains(':') && !path.contains('\u0000')) { "مسیر فایل معتبر نیست." }
        val segments = path.split('/')
        require(segments.none { it.isBlank() || it == "." || it == ".." }) {
            "مسیر شامل بخش نامعتبر یا تلاش برای خروج از پوشه پروژه است."
        }
        val reservedDirectories = setOf(".git", ".idea", "build")
        require(segments.none { it.lowercase() in reservedDirectories }) {
            "ویرایش پوشه‌های داخلی ابزار ساخت در این نسخه مجاز نیست."
        }
        return segments.joinToString("/")
    }

    fun classify(change: ProposedFileChange, batchSize: Int): ReviewRisk {
        val path = runCatching { validatePath(change.path) }.getOrDefault(change.path)
        val fileName = path.substringAfterLast('/').lowercase()
        val lowerPath = path.lowercase()

        if (isSensitivePath(path)) return ReviewRisk.CRITICAL

        if (change.operation == FileOperation.DELETE) return ReviewRisk.HIGH
        if (
            lowerPath == "app/src/main/androidmanifest.xml" ||
            lowerPath.endsWith("/androidmanifest.xml") ||
            lowerPath.endsWith("build.gradle") ||
            lowerPath.endsWith("build.gradle.kts") ||
            lowerPath == "settings.gradle.kts" ||
            lowerPath == "gradle.properties" ||
            lowerPath.startsWith(".github/workflows/")
        ) return ReviewRisk.HIGH

        if (batchSize > 5 || change.content.toByteArray(Charsets.UTF_8).size > 64 * 1024) {
            return ReviewRisk.HIGH
        }

        if (
            lowerPath.endsWith(".kt") ||
            lowerPath.endsWith(".java") ||
            lowerPath.endsWith(".xml") ||
            lowerPath.endsWith(".toml") ||
            lowerPath.endsWith(".yml") ||
            lowerPath.endsWith(".yaml") ||
            lowerPath.endsWith(".sh") ||
            lowerPath.endsWith(".bat")
        ) return ReviewRisk.MEDIUM

        return ReviewRisk.LOW
    }

    fun requiresApproval(changes: List<ProposedFileChange>): Boolean =
        changes.any { it.risk == ReviewRisk.HIGH }

    fun containsBlockedChange(changes: List<ProposedFileChange>): Boolean =
        changes.any { it.risk == ReviewRisk.CRITICAL }

    fun expectedVersionMatches(currentVersion: Int, expectedVersion: Int?): Boolean =
        expectedVersion == null || currentVersion == expectedVersion

    fun calculateProjectBytes(files: List<WorkspaceFile>): Int =
        files.sumOf { it.content.toByteArray(Charsets.UTF_8).size }

    /** Paths with a retained prior revision but no current file are explicit local deletions. */
    fun findDeletedPaths(
        revisions: List<FileRevision>,
        currentFiles: List<WorkspaceFile>
    ): List<String> {
        val currentPaths = currentFiles.mapTo(mutableSetOf()) { it.path }
        return revisions.asSequence()
            .map { it.path }
            .filter { it !in currentPaths && !isSensitivePath(it) }
            .distinct()
            .sorted()
            .toList()
    }
}

object WorkspaceIds {
    fun newId(): String = UUID.randomUUID().toString()
}
