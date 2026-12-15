package com.aidevteam.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale

data class AppUpdateInfo(
    val currentVersion: String,
    val latestVersion: String,
    val versionCode: Long,
    val sha256: String,
    val releaseNotes: String
)

enum class AppUpdateInstallResult {
    INSTALLER_OPENED,
    PERMISSION_REQUIRED
}

/**
 * Downloads only official GitHub Releases assets, verifies the manifest and APK digest,
 * checks package identity and signing certificate, then delegates the update to Android.
 * Android's package installer performs the in-place update and preserves app data.
 */
class AppUpdateManager(private val context: Context) {
    companion object {
        private const val APP_ID = "com.aidevteam"
        private const val APK_NAME = "AI-DevTeam.apk"
        private const val MANIFEST_URL =
            "https://github.com/Abolfazlsoltan/AI-DevTeam/releases/latest/download/AI-DevTeam-update.json"
        private const val APK_URL =
            "https://github.com/Abolfazlsoltan/AI-DevTeam/releases/latest/download/AI-DevTeam.apk"
        private const val MAX_MANIFEST_BYTES = 128 * 1024
        private const val MAX_APK_BYTES = 250L * 1024L * 1024L
        private val SHA256_PATTERN = Regex("^[a-fA-F0-9]{64}$")
    }

    suspend fun checkForUpdate(): AppUpdateInfo? = withContext(Dispatchers.IO) {
        val manifest = fetchManifest()
        val installed = installedPackageInfo()
        val currentCode = installed.longVersionCodeCompat()
        val latestCode = manifest.getLong("version_code")
        if (latestCode <= currentCode) return@withContext null
        AppUpdateInfo(
            currentVersion = installed.versionName ?: "نامشخص",
            latestVersion = manifest.getString("version_name"),
            versionCode = latestCode,
            sha256 = manifest.getString("sha256").lowercase(Locale.ROOT),
            releaseNotes = manifest.optString("release_notes", "")
        )
    }

    suspend fun downloadVerifiedApk(expectedSha256: String): File = withContext(Dispatchers.IO) {
        require(SHA256_PATTERN.matches(expectedSha256)) { "شناسه صحت فایل معتبر نیست." }
        val manifest = fetchManifest()
        val manifestSha = manifest.getString("sha256").lowercase(Locale.ROOT)
        require(MessageDigest.isEqual(
            expectedSha256.lowercase(Locale.ROOT).toByteArray(Charsets.US_ASCII),
            manifestSha.toByteArray(Charsets.US_ASCII)
        )) { "اطلاعات نسخه تغییر کرده است؛ دوباره نسخه‌ها را بررسی کن." }
        val installed = installedPackageInfo()
        val versionCode = manifest.getLong("version_code")
        require(versionCode > installed.longVersionCodeCompat()) { "نسخه جدیدتری برای نصب وجود ندارد." }
        downloadAndVerify(manifestSha, versionCode)
    }

    suspend fun downloadAndInstall(expectedSha256: String): AppUpdateInstallResult =
        withContext(Dispatchers.IO) {
            require(SHA256_PATTERN.matches(expectedSha256)) { "شناسه صحت فایل معتبر نیست." }
            val manifest = fetchManifest()
            val manifestSha = manifest.getString("sha256").lowercase(Locale.ROOT)
            require(MessageDigest.isEqual(
                expectedSha256.lowercase(Locale.ROOT).toByteArray(Charsets.US_ASCII),
                manifestSha.toByteArray(Charsets.US_ASCII)
            )) { "اطلاعات نسخه تغییر کرده است؛ دوباره نسخه‌ها را بررسی کن." }

            val installed = installedPackageInfo()
            require(manifest.getLong("version_code") > installed.longVersionCodeCompat()) {
                "نسخه جدیدتری برای نصب وجود ندارد."
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                !context.packageManager.canRequestPackageInstalls()
            ) {
                withContext(Dispatchers.Main) {
                    val intent = Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${context.packageName}")
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(intent)
                }
                return@withContext AppUpdateInstallResult.PERMISSION_REQUIRED
            }

            val apk = downloadAndVerify(manifestSha, manifest.getLong("version_code"))
            withContext(Dispatchers.Main) {
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    apk
                )
                val installIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(installIntent)
            }
            AppUpdateInstallResult.INSTALLER_OPENED
        }

    private fun fetchManifest(): JSONObject {
        val body = readText(MANIFEST_URL, MAX_MANIFEST_BYTES)
        val manifest = JSONObject(body)
        require(manifest.optString("app_id") == APP_ID) {
            "شناسه برنامه در فایل انتشار معتبر نیست."
        }
        require(manifest.optString("apk_name") == APK_NAME) {
            "نام فایل APK در فایل انتشار معتبر نیست."
        }
        require(manifest.optLong("version_code", 0L) > 0L &&
            manifest.optString("version_name").isNotBlank()
        ) { "شماره نسخه در فایل انتشار معتبر نیست." }
        require(SHA256_PATTERN.matches(manifest.optString("sha256"))) {
            "چکیده امنیتی فایل انتشار معتبر نیست."
        }
        return manifest
    }

    private fun readText(address: String, maxBytes: Int): String {
        val connection = openConnection(address, "application/json", 25_000)
        try {
            require(connection.responseCode == HttpURLConnection.HTTP_OK) {
                "سرویس انتشار پاسخ ${connection.responseCode} برگرداند."
            }
            validateFinalHost(connection.url)
            connection.inputStream.use { input ->
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var total = 0
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    require(total <= maxBytes) { "فایل اطلاعات نسخه بیش از حد بزرگ است." }
                    output.write(buffer, 0, count)
                }
                return output.toString(Charsets.UTF_8.name())
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun downloadAndVerify(expectedSha: String, expectedVersionCode: Long): File {
        val directory = File(context.cacheDir, "ai-devteam-updates")
        require(directory.exists() || directory.mkdirs()) { "فضای موقت دریافت فایل ساخته نشد." }
        val partial = File(directory, "$APK_NAME.part")
        val apk = File(directory, APK_NAME)
        if (apk.isFile && apk.length() in 1..MAX_APK_BYTES) {
            val cachedSha = sha256(apk)
            if (MessageDigest.isEqual(
                expectedSha.toByteArray(Charsets.US_ASCII),
                cachedSha.toByteArray(Charsets.US_ASCII)
            )) {
                verifyPackageAndSigning(apk, expectedVersionCode)
                return apk
            }
            apk.delete()
        }
        var resumeFrom = partial.takeIf { it.isFile }?.length() ?: 0L
        if (resumeFrom >= MAX_APK_BYTES || resumeFrom < 0L) {
            partial.delete()
            resumeFrom = 0L
        }

        val connection = openConnection(
            APK_URL,
            "application/vnd.android.package-archive",
            60_000,
            rangeStart = resumeFrom.takeIf { it > 0L }
        )
        try {
            val append = resumeFrom > 0L && connection.responseCode == HttpURLConnection.HTTP_PARTIAL
            if (resumeFrom > 0L && connection.responseCode == HttpURLConnection.HTTP_OK) {
                // GitHub/CDN ignored Range; restart cleanly instead of corruptly appending.
                resumeFrom = 0L
            } else {
                require(connection.responseCode == HttpURLConnection.HTTP_PARTIAL || connection.responseCode == HttpURLConnection.HTTP_OK) {
                    "دریافت فایل نسخه با پاسخ ${connection.responseCode} متوقف شد؛ فایل ناقص نگه داشته شد."
                }
            }
            validateFinalHost(connection.url)
            require(connection.contentLengthLong <= MAX_APK_BYTES) {
                "حجم فایل نصب از حد مجاز بیشتر است."
            }
            val digest = MessageDigest.getInstance("SHA-256")
            if (append) {
                val rangeStart = Regex("^bytes (\\d+)-").find(connection.getHeaderField("Content-Range").orEmpty())
                    ?.groupValues?.getOrNull(1)?.toLongOrNull()
                require(rangeStart == resumeFrom) { "محدوده ادامه دانلود APK با فایل ناقص هم‌خوانی ندارد." }
                partial.inputStream().buffered().use { existing ->
                    val existingBuffer = ByteArray(32 * 1024)
                    while (true) {
                        val count = existing.read(existingBuffer)
                        if (count < 0) break
                        digest.update(existingBuffer, 0, count)
                    }
                }
            }
            connection.inputStream.use { input ->
                FileOutputStream(partial, append).use { output ->
                    val buffer = ByteArray(32 * 1024)
                    var total = resumeFrom
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        require(total <= MAX_APK_BYTES) { "حجم فایل نصب از حد مجاز بیشتر است." }
                        digest.update(buffer, 0, count)
                        output.write(buffer, 0, count)
                    }
                    output.fd.sync()
                }
            }
            val actualSha = digest.digest().toHex()
            if (!MessageDigest.isEqual(
                expectedSha.toByteArray(Charsets.US_ASCII),
                actualSha.toByteArray(Charsets.US_ASCII)
            )) {
                partial.delete()
                throw SecurityException("صحت فایل APK تأیید نشد؛ فایل ناقص پاک و نصب متوقف شد.")
            }

            verifyPackageAndSigning(partial, expectedVersionCode)
            require(partial.renameTo(apk)) { "ذخیره فایل نصب نهایی ممکن نشد." }
            return apk
        } catch (error: Exception) {
            // Keep a partial APK after transient network/process failures so the next attempt resumes.
            if (error is SecurityException) partial.delete()
            apk.delete()
            throw error
        } finally {
            connection.disconnect()
        }
    }

    private fun verifyPackageAndSigning(apk: File, expectedVersionCode: Long) {
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        val candidate = context.packageManager.getPackageArchiveInfo(apk.absolutePath, flags)
            ?: throw SecurityException("فایل دریافتی یک APK معتبر نیست.")
        require(candidate.packageName == APP_ID) {
            "شناسه برنامه داخل APK با این برنامه مطابقت ندارد."
        }
        require(candidate.longVersionCodeCompat() == expectedVersionCode) {
            "شماره نسخه APK با فایل اطلاعات انتشار یکسان نیست."
        }

        val installed = installedPackageInfo(flags)
        val installedSignatures = installed.signaturesCompat()
        val candidateSignatures = candidate.signaturesCompat()
        require(installedSignatures.isNotEmpty() && candidateSignatures.isNotEmpty()) {
            "گواهی امضای برنامه قابل بررسی نیست."
        }
        val installedDigests = installedSignatures.map { sha256(it.toByteArray()) }.toSet()
        val candidateDigests = candidateSignatures.map { sha256(it.toByteArray()) }.toSet()
        require(installedDigests == candidateDigests) {
            "گواهی امضای APK جدید با نسخه نصب‌شده یکسان نیست؛ برای جلوگیری از خراب شدن نصب، به‌روزرسانی متوقف شد."
        }
    }

    private fun installedPackageInfo(flags: Int = 0): PackageInfo =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(
                context.packageName,
                PackageManager.PackageInfoFlags.of(flags.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, flags)
        }

    private fun PackageInfo.longVersionCodeCompat(): Long {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            longVersionCode
        } else {
            @Suppress("DEPRECATION")
            versionCode.toLong()
        }
    }

    private fun PackageInfo.signaturesCompat(): Array<android.content.pm.Signature> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            signingInfo?.apkContentsSigners ?: emptyArray()
        } else {
            @Suppress("DEPRECATION")
            signatures ?: emptyArray()
        }
    }

    private fun openConnection(
        address: String,
        accept: String,
        readTimeout: Int,
        rangeStart: Long? = null
    ): HttpURLConnection {
        val connection = URL(address).openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.connectTimeout = 20_000
        connection.readTimeout = readTimeout
        connection.instanceFollowRedirects = true
        connection.useCaches = false
        connection.setRequestProperty("User-Agent", "AI-DevTeam-Android")
        connection.setRequestProperty("Accept", accept)
        if (rangeStart != null && rangeStart > 0L) {
            connection.setRequestProperty("Range", "bytes=$rangeStart-")
        }
        return connection
    }

    private fun validateFinalHost(url: URL) {
        val host = url.host.lowercase(Locale.ROOT)
        val allowed = host == "github.com" ||
            host == "release-assets.githubusercontent.com" ||
            host == "objects.githubusercontent.com" ||
            host.endsWith(".githubusercontent.com")
        if (!url.protocol.equals("https", true) || !allowed) {
            throw SecurityException("میزبان دریافت فایل معتبر نیست.")
        }
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).toHex()

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(32 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().toHex()
    }

    private fun ByteArray.toHex(): String = joinToString("") {
        "%02x".format(Locale.ROOT, it.toInt() and 0xff)
    }
}
