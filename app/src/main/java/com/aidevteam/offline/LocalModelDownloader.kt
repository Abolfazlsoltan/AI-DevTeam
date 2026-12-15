package com.aidevteam.offline

import android.content.Context
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

data class ModelDownloadProgress(
    val downloadedBytes: Long,
    val totalBytes: Long,
    val fraction: Float,
    val bytesPerSecond: Long
)

data class ModelDownloadResult(
    val file: File,
    val sizeBytes: Long,
    val sha256: String
)

class LocalModelDownloader(context: Context) {
    private val appContext = context.applicationContext
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(90, TimeUnit.SECONDS)
        .callTimeout(0, TimeUnit.MILLISECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    suspend fun download(
        model: LocalModelDescriptor = LocalModelCatalog.qwen3Small,
        onProgress: (ModelDownloadProgress) -> Unit = {}
    ): ModelDownloadResult {
        LocalModelCatalog.requireSpace(appContext, model)
        val destination = LocalModelCatalog.modelFile(appContext, model)
        val metadata = LocalModelCatalog.metadataFile(appContext, model)
        if (LocalModelCatalog.isInstalled(appContext, model)) {
            return ModelDownloadResult(
                destination,
                destination.length(),
                sha256(destination)
            )
        }

        destination.parentFile?.let { directory ->
            if (!directory.exists() && !directory.mkdirs()) {
                throw IOException("پوشه ذخیره مدل ساخته نشد.")
            }
        }

        val partial = File(destination.absolutePath + ".part")
        var resumeFrom = partial.takeIf { it.isFile }?.length() ?: 0L
        if (resumeFrom >= model.expectedBytes || resumeFrom < 0L) {
            partial.delete()
            resumeFrom = 0L
        }

        val requestBuilder = Request.Builder()
            .url(model.downloadUrl)
            .get()
            .header("User-Agent", "AI-DevTeam-Android/0.1")
            .header("Accept", "application/octet-stream")
        if (resumeFrom > 0L) requestBuilder.header("Range", "bytes=$resumeFrom-")
        val request = requestBuilder.build()

        return suspendCancellableCoroutine { continuation ->
            val call = client.newCall(request)
            continuation.invokeOnCancellation {
                call.cancel()
            }

            call.enqueue(object : Callback {
                override fun onFailure(call: Call, error: IOException) {
                    if (continuation.isActive) {
                        continuation.resumeWithException(error)
                    }
                }

                override fun onResponse(call: Call, response: Response) {
                    try {
                        response.use { http ->
                            val append = resumeFrom > 0L && http.code == 206
                            if (resumeFrom > 0L && http.code == 200) {
                                // Server ignored Range; safely restart this transfer from byte zero.
                                resumeFrom = 0L
                            } else if (resumeFrom > 0L && http.code != 206) {
                                throw IOException("سرور ادامه دانلود را نپذیرفت (HTTP ${http.code})؛ فایل ناقص برای تلاش بعدی نگه داشته شد.")
                            } else if (!http.isSuccessful) {
                                throw IOException("دریافت مدل ناموفق بود (HTTP ${http.code}).")
                            }
                            val body = http.body ?: throw IOException("پاسخ سرور فایل مدل را ندارد.")
                            if (append) {
                                val rangeStart = Regex("^bytes (\\d+)-").find(http.header("Content-Range").orEmpty())
                                    ?.groupValues?.getOrNull(1)?.toLongOrNull()
                                if (rangeStart != resumeFrom) throw IOException("محدوده ادامه دانلود با فایل ناقص هم‌خوانی ندارد.")
                            }
                            val responseLength = body.contentLength()
                            val total = if (responseLength > 0L) responseLength + resumeFrom else model.expectedBytes
                            if (total < model.minimumBytes) {
                                throw IOException("اندازه فایل دریافتی غیرعادی است؛ دانلود لغو شد.")
                            }

                            val digest = MessageDigest.getInstance("SHA-256")
                            if (append && partial.exists()) {
                                partial.inputStream().buffered().use { existing ->
                                    val existingBuffer = ByteArray(64 * 1024)
                                    while (true) {
                                        val count = existing.read(existingBuffer)
                                        if (count < 0) break
                                        digest.update(existingBuffer, 0, count)
                                    }
                                }
                            }
                            var downloaded = resumeFrom
                            var lastReportAt = System.nanoTime()
                            var lastReportBytes = 0L
                            val startedAt = System.nanoTime()
                            val buffer = ByteArray(64 * 1024)

                            body.byteStream().use { input ->
                                FileOutputStream(partial, append).use { output ->
                                    while (true) {
                                        if (!continuation.isActive) {
                                            call.cancel()
                                            throw IOException("دانلود توسط کاربر لغو شد.")
                                        }
                                        val count = input.read(buffer)
                                        if (count < 0) break
                                        output.write(buffer, 0, count)
                                        digest.update(buffer, 0, count)
                                        downloaded += count
                                        val now = System.nanoTime()
                                        if (now - lastReportAt >= 400_000_000L) {
                                            val seconds = ((now - lastReportAt) / 1_000_000_000.0).coerceAtLeast(0.001)
                                            val speed = ((downloaded - lastReportBytes) / seconds).toLong()
                                            onProgress(
                                                ModelDownloadProgress(
                                                    downloadedBytes = downloaded,
                                                    totalBytes = total,
                                                    fraction = (downloaded.toFloat() / total).coerceIn(0f, 1f),
                                                    bytesPerSecond = speed
                                                )
                                            )
                                            lastReportAt = now
                                            lastReportBytes = downloaded
                                        }
                                    }
                                    output.flush()
                                    output.fd.sync()
                                }
                            }

                            if (downloaded < model.minimumBytes) {
                                throw IOException("فایل دانلودشده از حداقل اندازه مورد انتظار کوچک‌تر است.")
                            }
                            if (downloaded < total || downloaded < model.minimumBytes) {
                                throw IOException("دانلود کامل نشد؛ اندازه فایل با مقدار اعلام‌شده سرور برابر نیست.")
                            }

                            val hash = digest.digest().toHex()
                            if (destination.exists() && !destination.delete()) {
                                throw IOException("مدل قبلی جایگزین نشد.")
                            }
                            if (!partial.renameTo(destination)) {
                                throw IOException("ذخیره نهایی مدل ناموفق بود.")
                            }

                            val elapsedSeconds = ((System.nanoTime() - startedAt) / 1_000_000_000.0).coerceAtLeast(0.001)
                            onProgress(
                                ModelDownloadProgress(
                                    downloadedBytes = downloaded,
                                    totalBytes = downloaded,
                                    fraction = 1f,
                                    bytesPerSecond = (downloaded / elapsedSeconds).toLong()
                                )
                            )

                            metadata.writeText(
                                JSONObject()
                                    .put("modelId", model.id)
                                    .put("artifact", model.artifactName)
                                    .put("downloadUrl", model.downloadUrl)
                                    .put("sizeBytes", downloaded)
                                    .put("sha256", hash)
                                    .put("downloadedAt", System.currentTimeMillis())
                                    .toString()
                            )

                            if (continuation.isActive) {
                                continuation.resume(ModelDownloadResult(destination, downloaded, hash))
                            } else {
                                destination.delete()
                                metadata.delete()
                            }
                        }
                    } catch (error: Exception) {
                        if (continuation.isActive) {
                            continuation.resumeWithException(
                                if (error is IOException) error else IOException(error.message ?: "دانلود مدل ناموفق بود.", error)
                            )
                        }
                    }
                }
            })
        }
    }

    fun deleteModel(model: LocalModelDescriptor = LocalModelCatalog.qwen3Small) {
        val file = LocalModelCatalog.modelFile(appContext, model)
        val metadata = LocalModelCatalog.metadataFile(appContext, model)
        val partial = File(file.absolutePath + ".part")
        if (partial.exists() && !partial.delete()) throw IOException("فایل ناقص مدل پاک نشد.")
        if (file.exists() && !file.delete()) throw IOException("فایل مدل پاک نشد.")
        if (metadata.exists()) metadata.delete()
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().toHex()
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
}
