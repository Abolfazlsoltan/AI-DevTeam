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
        ".env", ".env.local", ".env.production", "local.properties",
        "secrets.properties", "credentials.json", "id_rsa", "id_ed25519"
    )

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
        require(segments.none { it == ".git" || it == ".idea" || it == "build" }) {
            "ویرایش پوشه‌های داخلی ابزار ساخت در این نسخه مجاز نیست."
        }
        return segments.joinToString("/")
    }

    fun classify(change: ProposedFileChange, batchSize: Int): ReviewRisk {
        val path = runCatching { validatePath(change.path) }.getOrDefault(change.path)
        val fileName = path.substringAfterLast('/').lowercase()
        val lowerPath = path.lowercase()

        if (
            fileName in secretNames ||
            fileName.endsWith(".jks") ||
            fileName.endsWith(".keystore") ||
            fileName.endsWith(".pem") ||
            fileName.endsWith(".p12") ||
            fileName.endsWith(".pfx") ||
            fileName.endsWith(".mobileprovision")
        ) return ReviewRisk.CRITICAL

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

    fun calculateProjectBytes(files: List<WorkspaceFile>): Int =
        files.sumOf { it.content.toByteArray(Charsets.UTF_8).size }
}

object WorkspaceIds {
    fun newId(): String = UUID.randomUUID().toString()
}
