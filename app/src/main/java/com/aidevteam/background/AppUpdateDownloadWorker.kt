package com.aidevteam.background

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.aidevteam.MainActivity
import com.aidevteam.update.AppUpdateManager

class AppUpdateDownloadWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val expectedSha = inputData.getString(KEY_SHA256)?.takeIf { it.isNotBlank() }
            ?: return Result.failure()
        createChannel()
        setForeground(foregroundInfo("در حال دریافت نسخه جدید؛ دانلود قابل ادامه است."))
        return try {
            val apk = AppUpdateManager(applicationContext).downloadVerifiedApk(expectedSha)
            Result.success(workDataOf(KEY_APK_PATH to apk.absolutePath))
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Result.failure(workDataOf(KEY_ERROR to (error.message ?: "دریافت نسخه جدید ناموفق بود.")))
        }
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "به‌روزرسانی AI DevTeam", NotificationManager.IMPORTANCE_LOW)
                .apply { setShowBadge(false) }
        )
    }

    private fun foregroundInfo(message: String): ForegroundInfo {
        val pendingIntent = PendingIntent.getActivity(
            applicationContext, 2,
            Intent(applicationContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("AI DevTeam · به‌روزرسانی")
            .setContentText(message)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        return ForegroundInfo(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
    }

    companion object {
        const val KEY_SHA256 = "expected_sha256"
        const val KEY_APK_PATH = "apk_path"
        const val KEY_ERROR = "error"
        const val CHANNEL_ID = "ai_devteam_update"
        private const val NOTIFICATION_ID = 4103
    }
}
