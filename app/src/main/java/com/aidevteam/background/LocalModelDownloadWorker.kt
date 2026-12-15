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
import com.aidevteam.offline.LocalModelCatalog
import com.aidevteam.offline.LocalModelDownloader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

class LocalModelDownloadWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        createChannel()
        setForeground(foregroundInfo("در حال آماده‌سازی دانلود مدل…"))
        return try {
            val progressScope = CoroutineScope(kotlin.coroutines.coroutineContext)
            val result = LocalModelDownloader(applicationContext).download { progress ->
                progressScope.launch {
                    setProgress(workDataOf(
                        KEY_DOWNLOADED to progress.downloadedBytes,
                        KEY_TOTAL to progress.totalBytes,
                        KEY_FRACTION to progress.fraction,
                        KEY_SPEED to progress.bytesPerSecond
                    ))
                    setForeground(foregroundInfo(
                        "دریافت ${LocalModelCatalog.formatBytes(progress.downloadedBytes)} از " +
                            LocalModelCatalog.formatBytes(progress.totalBytes)
                    ))
                }
            }
            Result.success(workDataOf(KEY_SHA256 to result.sha256))
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Result.failure(workDataOf(KEY_ERROR to (error.message ?: "دانلود مدل ناموفق بود.")))
        }
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "دانلودهای AI DevTeam", NotificationManager.IMPORTANCE_LOW)
                .apply { setShowBadge(false) }
        )
    }

    private fun foregroundInfo(message: String): ForegroundInfo {
        val pendingIntent = PendingIntent.getActivity(
            applicationContext, 1,
            Intent(applicationContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("AI DevTeam · دانلود مدل")
            .setContentText(message)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        return ForegroundInfo(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
    }

    companion object {
        const val KEY_DOWNLOADED = "downloaded"
        const val KEY_TOTAL = "total"
        const val KEY_FRACTION = "fraction"
        const val KEY_SPEED = "speed"
        const val KEY_SHA256 = "sha256"
        const val KEY_ERROR = "error"
        const val CHANNEL_ID = "ai_devteam_downloads"
        private const val NOTIFICATION_ID = 4102
    }
}
