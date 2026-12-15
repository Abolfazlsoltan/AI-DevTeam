package com.aidevteam.background

import com.aidevteam.data.OpenRouterClient
import com.aidevteam.domain.ModelRoutingPolicy

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.os.Build
import android.content.pm.ServiceInfo
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.aidevteam.MainActivity
import com.aidevteam.data.AgentPromptStore
import com.aidevteam.data.HuggingFaceClient
import com.aidevteam.data.SecureOpenRouterTokenStore
import com.aidevteam.data.SecureTokenStore
import com.aidevteam.domain.AgentOrchestrator
import com.aidevteam.offline.LocalModelRuntimeHolder
import com.aidevteam.ui.ChatMessage
import com.aidevteam.ui.loadChatConversations
import com.aidevteam.ui.saveChatConversations
import kotlinx.coroutines.CancellationException
import org.json.JSONObject

class AgentChatWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val conversationId = inputData.getString(KEY_CONVERSATION_ID)
            ?: return Result.failure()
        val request = inputData.getString(KEY_REQUEST)?.takeIf { it.isNotBlank() }
            ?: return Result.failure()
        val modelIds = inputData.getStringArray(KEY_MODEL_POOL)?.toList().orEmpty()
        val modelId = modelIds.singleOrNull()
            ?.takeIf { ModelRoutingPolicy.openRouterModelId(it) != null }
            ?: return Result.failure()

        createNotificationChannel()
        setForeground(foregroundInfo("در حال پاسخ‌گویی با مدل رایگان OpenRouter…"))

        val preferences = applicationContext.getSharedPreferences("app_preferences", Context.MODE_PRIVATE)
        val apiKey = SecureOpenRouterTokenStore(applicationContext).read().orEmpty()
        if (apiKey.isBlank()) {
            appendAssistantMessage(preferences, conversationId, "کلید OpenRouter تنظیم نشده است.")
            return Result.failure()
        }

        return try {
            val completion = OpenRouterClient().chatCompletion(
                apiKey = apiKey,
                modelIds = listOf(modelId),
                systemPrompt = "تو دستیار هوش مصنوعی دقیق و مفید هستی. پاسخ را روشن، عملی و به زبان کاربر بنویس. اگر مطمئن نیستی، صادقانه بگو.",
                userPrompt = request,
                maxTokens = 3000
            )
            appendAssistantMessage(preferences, conversationId, completion.content)
            notifyReplyReady()
            Result.success()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            appendAssistantMessage(
                preferences,
                conversationId,
                "پاسخ از OpenRouter دریافت نشد. ${error.message ?: "لطفاً اتصال و کلید API را بررسی کن."}"
            )
            Result.failure()
        }
    }

    private fun appendAssistantMessage(
        preferences: android.content.SharedPreferences,
        conversationId: String,
        content: String
    ) {
        val conversations = loadChatConversations(preferences).toMutableList()
        val index = conversations.indexOfFirst { it.id == conversationId }
        if (index < 0) return
        val current = conversations[index]
        conversations[index] = current.copy(
            updatedAt = System.currentTimeMillis(),
            messages = (current.messages + ChatMessage(
                id = java.util.UUID.randomUUID().toString(),
                fromUser = false,
                content = content.trim()
            )).takeLast(120)
        )
        saveChatConversations(preferences, conversations)
    }

    private fun notifyReplyReady() {
        val openApp = PendingIntent.getActivity(
            applicationContext,
            4,
            android.content.Intent(applicationContext, MainActivity::class.java)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle("AI DevTeam")
            .setContentText("پاسخ آماده است؛ برای مشاهده به گفت‌وگو برگرد.")
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        NotificationManagerCompat.from(applicationContext).notify(4104, notification)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "فعالیت‌های AI DevTeam",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "وضعیت اجرای درخواست‌ها در پس‌زمینه"
                setShowBadge(false)
            }
        )
    }

    private fun foregroundInfo(message: String): ForegroundInfo {
        val openApp = PendingIntent.getActivity(
            applicationContext,
            0,
            android.content.Intent(applicationContext, MainActivity::class.java)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle("AI DevTeam")
            .setContentText(message)
            .setContentIntent(openApp)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        return ForegroundInfo(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
    }

    companion object {
        const val KEY_CONVERSATION_ID = "conversation_id"
        const val KEY_REQUEST = "request"
        const val KEY_MODEL_POOL = "model_pool"
        const val KEY_PARALLELISM = "parallelism"
        const val CHANNEL_ID = "ai_devteam_background"
        private const val NOTIFICATION_ID = 4101
    }
}
