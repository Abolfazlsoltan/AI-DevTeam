package com.aidevteam.workspace

import android.content.Context
import android.net.Uri
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class WorkspaceArchiveResult(
    val fileCount: Int,
    val totalBytes: Long,
    val changeBatch: ChangeBatch? = null,
    val changeBatches: List<ChangeBatch> = emptyList(),
    val skippedSensitiveFiles: Int = 0
)

/**
 * Imports and exports text-only project workspaces through Android's Storage Access Framework.
 * ZIP entry paths are normalized and bounded before a batch is created.
 */
class WorkspaceArchiveService(
    context: Context,
    private val store: WorkspaceStore
) {
    private val resolver = context.applicationContext.contentResolver

    fun exportProject(projectId: String, destination: Uri): WorkspaceArchiveResult {
        val project = store.listProjects().firstOrNull { it.id == projectId }
            ?: throw IOException("پروژه برای خروجی گرفتن پیدا نشد.")
        val allFiles = store.listFiles(projectId)
        require(allFiles.size <= WorkspacePolicy.MAX_FILES_PER_PROJECT) {
            "تعداد فایل‌های پروژه بیش از سقف مجاز است."
        }
        val safeFiles = allFiles.filterNot { WorkspacePolicy.isSensitivePath(it.path) }
        val skippedSensitive = allFiles.size - safeFiles.size
        val totalBytes = WorkspacePolicy.calculateProjectBytes(safeFiles).toLong()
        require(totalBytes <= WorkspacePolicy.MAX_PROJECT_BYTES) {
            "حجم پروژه بیش از سقف مجاز است."
        }
        val output = resolver.openOutputStream(destination, "w")
            ?: throw IOException("فایل مقصد برای نوشتن باز نشد.")

        ZipOutputStream(BufferedOutputStream(output)).use { zip ->
            safeFiles.sortedBy { it.path }.forEach { file ->
                val path = WorkspacePolicy.validatePath(file.path)
                val entry = ZipEntry(path).apply { time = file.updatedAt }
                zip.putNextEntry(entry)
                zip.write(file.content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            zip.finish()
        }
        return WorkspaceArchiveResult(
            fileCount = safeFiles.size,
            totalBytes = totalBytes,
            skippedSensitiveFiles = skippedSensitive
        )
    }

    fun importProject(projectId: String, source: Uri): WorkspaceArchiveResult {
        val project = store.listProjects().firstOrNull { it.id == projectId }
            ?: throw IOException("پروژه برای وارد کردن فایل پیدا نشد.")

        val current = store.listFiles(projectId).associateBy { it.path }
        val seen = mutableSetOf<String>()
        val changes = mutableListOf<ProposedFileChange>()
        var totalBytes = 0L

        val input = resolver.openInputStream(source)
            ?: throw IOException("فایل ZIP برای خواندن باز نشد.")

        ZipInputStream(BufferedInputStream(input)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                try {
                    if (entry.isDirectory) continue
                    if (entry.name.startsWith("__MACOSX/") || entry.name.endsWith("/.DS_Store")) continue
                    if (changes.size >= WorkspacePolicy.MAX_FILES_PER_PROJECT) {
                        throw IOException("ZIP شامل بیش از ۲۵۰ فایل است.")
                    }

                    val path = try {
                        WorkspacePolicy.validatePath(entry.name)
                    } catch (error: IllegalArgumentException) {
                        throw IOException("مسیر نامعتبر در ZIP: ${entry.name}", error)
                    }
                    if (WorkspacePolicy.isSensitivePath(path)) {
                        throw IOException("آرشیو شامل فایل محرمانه است و وارد کردن آن مجاز نیست: $path")
                    }
                    if (!seen.add(path.lowercase())) throw IOException("ZIP یک مسیر تکراری دارد (با احتساب تفاوت حروف): $path")

                    val bytes = readBoundedEntry(zip, WorkspacePolicy.MAX_FILE_BYTES)
                    totalBytes += bytes.size
                    if (totalBytes > WorkspacePolicy.MAX_PROJECT_BYTES) {
                        throw IOException("حجم بازشده ZIP بیش از ۵ مگابایت است.")
                    }
                    if (bytes.any { it == 0.toByte() }) {
                        throw IOException("فایل دودویی در ZIP پشتیبانی نمی‌شود: $path")
                    }

                    val content = try {
                        StandardCharsets.UTF_8.newDecoder()
                            .onMalformedInput(CodingErrorAction.REPORT)
                            .onUnmappableCharacter(CodingErrorAction.REPORT)
                            .decode(ByteBuffer.wrap(bytes))
                            .toString()
                    } catch (error: Exception) {
                        throw IOException("فایل UTF-8 معتبر نیست: $path", error)
                    }
                    val operation = if (path in current) FileOperation.UPDATE else FileOperation.CREATE
                    changes += ProposedFileChange(
                        path = path,
                        operation = operation,
                        content = content,
                        summary = if (operation == FileOperation.CREATE) {
                            "فایل از آرشیو پروژه وارد می‌شود."
                        } else {
                            "نسخه موجود با فایل آرشیو جایگزین می‌شود."
                        },
                        risk = ReviewRisk.MEDIUM
                    )
                } finally {
                    zip.closeEntry()
                }
            }
        }

        if (changes.isEmpty()) throw IOException("در ZIP هیچ فایل متنی قابل وارد کردنی پیدا نشد.")
        val chunks = changes.chunked(WorkspacePolicy.MAX_CHANGES_PER_BATCH)
        val batches = chunks.mapIndexed { index, chunk ->
            store.createChangeBatch(
                projectId = project.id,
                title = if (chunks.size == 1) "وارد کردن آرشیو پروژه"
                else "وارد کردن آرشیو · بخش ${index + 1} از ${chunks.size}",
                summary = "${chunk.size} فایل از ZIP وارد شده‌اند. تغییرات مهم نیازمند تأیید هستند؛ فایل‌های محرمانه خودکار مسدود می‌شوند.",
                proposedChanges = chunk
            )
        }
        return WorkspaceArchiveResult(changes.size, totalBytes, batches.firstOrNull(), batches)
    }

    private fun readBoundedEntry(zip: ZipInputStream, maxBytes: Int): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val count = zip.read(buffer)
            if (count < 0) break
            total += count
            if (total > maxBytes) throw IOException("حجم یکی از فایل‌های ZIP بیش از ۲۵۶ کیلوبایت است.")
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }
}
