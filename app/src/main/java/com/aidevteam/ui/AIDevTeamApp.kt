package com.aidevteam.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.text.TextStyle
import java.util.UUID
import com.aidevteam.github.GitHubDeviceAuthorization
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.ModelTraining
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aidevteam.data.AgentPromptStore
import com.aidevteam.data.DeviceAuthorization
import com.aidevteam.data.HuggingFaceClient
import com.aidevteam.data.OpenRouterClient
import com.aidevteam.data.SecureOpenRouterTokenStore
import com.aidevteam.data.HuggingFaceModel
import com.aidevteam.data.HuggingFaceUser
import com.aidevteam.data.SecureTokenStore
import com.aidevteam.data.SecureGitHubTokenStore
import com.aidevteam.github.GitHubApiClient
import com.aidevteam.github.GitHubUser
import com.aidevteam.github.GitHubPublication
import com.aidevteam.github.GitHubCheckResult
import com.aidevteam.github.GitHubCheckState
import com.aidevteam.domain.AgentOrchestrator
import com.aidevteam.domain.AgentProgress
import com.aidevteam.domain.AgentRole
import com.aidevteam.domain.AgentStatus
import com.aidevteam.domain.ModelRoutingPolicy
import com.aidevteam.domain.SpecialistRegistry
import com.aidevteam.workspace.ChangeBatch
import com.aidevteam.workspace.FileOperation
import com.aidevteam.workspace.LocalScaffold
import com.aidevteam.workspace.ProposedFileChange
import com.aidevteam.workspace.ChangeBatchStatus
import com.aidevteam.workspace.WorkspaceBuildService
import com.aidevteam.workspace.WorkspacePolicy
import com.aidevteam.workspace.WorkspaceProject
import com.aidevteam.workspace.WorkspaceStore
import com.aidevteam.workspace.WorkspaceArchiveService
import com.aidevteam.offline.LocalModelCatalog
import com.aidevteam.offline.LocalModelDownloader
import com.aidevteam.offline.LocalModelRuntimeHolder
import com.aidevteam.offline.ModelDownloadProgress
import com.aidevteam.update.AppUpdateInfo
import com.aidevteam.update.AppUpdateManager
import com.aidevteam.update.AppUpdateInstallResult
import kotlinx.coroutines.Dispatchers
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.aidevteam.background.AgentChatWorker
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class AppTab {
    CHAT, WORKSPACE, TEAM, MODELS, SETTINGS
}

internal data class ChatMessage(
    val id: String,
    val fromUser: Boolean,
    val content: String
)

internal data class ChatConversation(
    val id: String,
    val title: String,
    val updatedAt: Long,
    val messages: List<ChatMessage>
)

internal fun loadChatConversations(preferences: android.content.SharedPreferences): List<ChatConversation> {
    val raw = preferences.getString("chat_conversations", null)
    if (raw.isNullOrBlank()) {
        val legacy = preferences.getString("chat_messages", null) ?: return emptyList()
        val messages = decodeChatMessages(legacy)
        if (messages.isEmpty()) return emptyList()
        val firstPrompt = messages.firstOrNull { it.fromUser }?.content.orEmpty()
        return listOf(
            ChatConversation(
                id = UUID.randomUUID().toString(),
                title = firstPrompt.take(42).ifBlank { "گفتگوی قبلی" },
                updatedAt = System.currentTimeMillis(),
                messages = messages
            )
        )
    }
    return runCatching {
        val array = org.json.JSONArray(raw)
        buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val messages = decodeChatMessages(item.optJSONArray("messages")?.toString().orEmpty())
                if (messages.isNotEmpty()) {
                    add(
                        ChatConversation(
                            id = item.optString("id").ifBlank { UUID.randomUUID().toString() },
                            title = item.optString("title").ifBlank { "گفتگوی جدید" },
                            updatedAt = item.optLong("updated_at", 0L),
                            messages = messages
                        )
                    )
                }
            }
        }.sortedByDescending { it.updatedAt }
    }.getOrDefault(emptyList())
}

private fun decodeChatMessages(raw: String): List<ChatMessage> {
    if (raw.isBlank()) return emptyList()
    return runCatching {
        val array = org.json.JSONArray(raw)
        buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val content = item.optString("content")
                if (content.isNotBlank()) {
                    add(
                        ChatMessage(
                            id = item.optString("id").ifBlank { UUID.randomUUID().toString() },
                            fromUser = item.optBoolean("from_user"),
                            content = content
                        )
                    )
                }
            }
        }
    }.getOrDefault(emptyList())
}

internal fun saveChatConversations(
    preferences: android.content.SharedPreferences,
    conversations: List<ChatConversation>
) {
    val array = org.json.JSONArray()
    conversations.sortedByDescending { it.updatedAt }.take(40).forEach { conversation ->
        val messages = org.json.JSONArray()
        conversation.messages.takeLast(120).forEach { message ->
            messages.put(
                org.json.JSONObject()
                    .put("id", message.id)
                    .put("from_user", message.fromUser)
                    .put("content", message.content)
            )
        }
        array.put(
            org.json.JSONObject()
                .put("id", conversation.id)
                .put("title", conversation.title)
                .put("updated_at", conversation.updatedAt)
                .put("messages", messages)
        )
    }
    preferences.edit().putString("chat_conversations", array.toString()).apply()
}

@Composable
fun AIDevTeamApp() {
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences("app_preferences", Context.MODE_PRIVATE) }
    val tokenStore = remember { SecureTokenStore(context) }
    val openRouterTokenStore = remember { SecureOpenRouterTokenStore(context) }
    val openRouterClient = remember { OpenRouterClient() }
    val gitHubTokenStore = remember { SecureGitHubTokenStore(context) }
    val gitHubClient = remember { GitHubApiClient() }
    val promptStore = remember { AgentPromptStore(context) }
    val workspaceStore = remember { WorkspaceStore(context) }
    val localRuntime = remember { LocalModelRuntimeHolder.get(context) }
    val localDownloader = remember { LocalModelDownloader(context) }
    val client = remember { HuggingFaceClient() }
    val scope = rememberCoroutineScope()
    val appUpdateManager = remember(context) { AppUpdateManager(context) }
    var appUpdateInfo by remember { mutableStateOf<AppUpdateInfo?>(null) }
    var appUpdateStatus by remember { mutableStateOf("") }
    var appUpdateBusy by remember { mutableStateOf(false) }
    var appUpdateDownloaded by remember { mutableStateOf(false) }

    fun checkForAppUpdate() {
        if (appUpdateBusy) return
        scope.launch {
            appUpdateBusy = true
            appUpdateStatus = "در حال بررسی نسخه منتشرشده..."
            try {
                appUpdateInfo = appUpdateManager.checkForUpdate()
                appUpdateStatus = if (appUpdateInfo == null) {
                    "برنامه به‌روز است؛ نسخه فعلی آخرین نسخه منتشرشده است."
                } else {
                    "نسخه جدید ${appUpdateInfo?.latestVersion} آماده دریافت است."
                }
            } catch (error: Exception) {
                appUpdateStatus = error.message ?: "بررسی نسخه جدید انجام نشد؛ اتصال اینترنت را بررسی کن."
            } finally {
                appUpdateBusy = false
            }
        }
    }

    fun installAppUpdate() {
        val available = appUpdateInfo ?: return
        if (appUpdateBusy) return
        if (appUpdateDownloaded) {
            scope.launch {
                appUpdateBusy = true
                try {
                    when (appUpdateManager.downloadAndInstall(available.sha256)) {
                        AppUpdateInstallResult.PERMISSION_REQUIRED -> {
                            appUpdateStatus = "اجازه نصب برای AI DevTeam باز شد. پس از فعال‌سازی، دوباره «دانلود و نصب» را بزن."
                        }
                        AppUpdateInstallResult.INSTALLER_OPENED -> {
                            appUpdateStatus = "فایل دریافت و اعتبارسنجی شد؛ تأیید نهایی را در پنجره نصب اندروید انجام بده."
                        }
                    }
                } catch (error: Exception) {
                    appUpdateStatus = error.message ?: "نصب نسخه جدید ناموفق بود."
                } finally {
                    appUpdateBusy = false
                }
            }
            return
        }
        val work = OneTimeWorkRequestBuilder<com.aidevteam.background.AppUpdateDownloadWorker>()
            .setInputData(workDataOf(com.aidevteam.background.AppUpdateDownloadWorker.KEY_SHA256 to available.sha256))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            "app-update-download",
            ExistingWorkPolicy.KEEP,
            work
        )
        appUpdateBusy = true
        appUpdateStatus = "دانلود نسخه در پس‌زمینه آغاز شد؛ در صورت قطع شدن، از همان نقطه ادامه می‌یابد."
    }

    var activeTab by rememberSaveable { mutableStateOf(AppTab.CHAT) }
    var menuExpanded by remember { mutableStateOf(false) }
    var chatDraft by rememberSaveable { mutableStateOf("") }
    val conversations = remember {
        androidx.compose.runtime.mutableStateListOf<ChatConversation>().apply {
            addAll(loadChatConversations(preferences))
        }
    }
    var activeConversationId by rememberSaveable {
        mutableStateOf(preferences.getString("active_chat_id", null))
    }
    val activeConversation = conversations.firstOrNull { it.id == activeConversationId }
    val chatMessages = activeConversation?.messages.orEmpty()
    var localModelInstalled by remember { mutableStateOf(LocalModelCatalog.isInstalled(context)) }
    var localModelDownloading by remember { mutableStateOf(false) }
    var localModelProgress by remember { mutableStateOf<ModelDownloadProgress?>(null) }
    var localModelMessage by remember { mutableStateOf("") }
    var localModelError by remember { mutableStateOf(false) }
    var projectRunning by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        WorkManager.getInstance(context)
            .getWorkInfosForUniqueWorkFlow("app-update-download")
            .collect { infos ->
                val info = infos.lastOrNull() ?: return@collect
                when (info.state) {
                    androidx.work.WorkInfo.State.ENQUEUED,
                    androidx.work.WorkInfo.State.RUNNING,
                    androidx.work.WorkInfo.State.BLOCKED -> {
                        appUpdateBusy = true
                        appUpdateStatus = "در حال دریافت فایل به‌روزرسانی در پس‌زمینه…"
                    }
                    androidx.work.WorkInfo.State.SUCCEEDED -> {
                        appUpdateBusy = false
                        appUpdateDownloaded = true
                        appUpdateStatus = "دانلود کامل و فایل تأیید شد. برای نصب، دوباره «دانلود و نصب» را بزن."
                    }
                    androidx.work.WorkInfo.State.FAILED -> {
                        appUpdateBusy = false
                        appUpdateStatus = info.outputData.getString(com.aidevteam.background.AppUpdateDownloadWorker.KEY_ERROR)
                            ?: "دانلود متوقف شد؛ با تلاش دوباره از فایل ناقص ادامه می‌یابد."
                    }
                    androidx.work.WorkInfo.State.CANCELLED -> {
                        appUpdateBusy = false
                        appUpdateStatus = "دانلود متوقف شد؛ فایل دریافت‌شده حفظ شده است."
                    }
                    else -> Unit
                }
            }
    }
    LaunchedEffect(Unit) {
        WorkManager.getInstance(context)
            .getWorkInfosForUniqueWorkFlow("local-model-download")
            .collect { infos ->
                val info = infos.lastOrNull() ?: return@collect
                localModelDownloading = info.state == androidx.work.WorkInfo.State.ENQUEUED ||
                    info.state == androidx.work.WorkInfo.State.RUNNING || info.state == androidx.work.WorkInfo.State.BLOCKED
                val downloaded = info.progress.getLong(com.aidevteam.background.LocalModelDownloadWorker.KEY_DOWNLOADED, 0L)
                val total = info.progress.getLong(com.aidevteam.background.LocalModelDownloadWorker.KEY_TOTAL, 0L)
                val fraction = info.progress.getFloat(com.aidevteam.background.LocalModelDownloadWorker.KEY_FRACTION, 0f)
                val speed = info.progress.getLong(com.aidevteam.background.LocalModelDownloadWorker.KEY_SPEED, 0L)
                if (total > 0L) {
                    localModelProgress = ModelDownloadProgress(downloaded, total, fraction, speed)
                    localModelMessage = "دریافت ${LocalModelCatalog.formatBytes(downloaded)} از ${LocalModelCatalog.formatBytes(total)}"
                }
                when (info.state) {
                    androidx.work.WorkInfo.State.SUCCEEDED -> {
                        localModelInstalled = LocalModelCatalog.isInstalled(context)
                        localModelMessage = "مدل دریافت و بررسی شد؛ SHA-256: ${info.outputData.getString(com.aidevteam.background.LocalModelDownloadWorker.KEY_SHA256)?.take(16).orEmpty()}…"
                        localModelError = false
                        localModelProgress = null
                    }
                    androidx.work.WorkInfo.State.FAILED -> {
                        localModelMessage = info.outputData.getString(com.aidevteam.background.LocalModelDownloadWorker.KEY_ERROR)
                            ?: "دانلود مدل ناموفق بود؛ فایل ناقص برای ادامه نگه داشته شد."
                        localModelError = true
                    }
                    androidx.work.WorkInfo.State.CANCELLED -> {
                        localModelMessage = "دانلود متوقف شد؛ با شروع دوباره از همان نقطه ادامه می‌یابد."
                        localModelError = false
                    }
                    else -> Unit
                }
            }
    }
    LaunchedEffect(activeConversationId) {
        val conversationId = activeConversationId ?: return@LaunchedEffect
        WorkManager.getInstance(context)
            .getWorkInfosForUniqueWorkFlow("chat-$conversationId")
            .collect { infos ->
                val state = infos.lastOrNull()?.state
                projectRunning = state == androidx.work.WorkInfo.State.ENQUEUED ||
                    state == androidx.work.WorkInfo.State.RUNNING ||
                    state == androidx.work.WorkInfo.State.BLOCKED
                if (state == androidx.work.WorkInfo.State.SUCCEEDED ||
                    state == androidx.work.WorkInfo.State.FAILED ||
                    state == androidx.work.WorkInfo.State.CANCELLED
                ) {
                    val latest = loadChatConversations(preferences)
                    conversations.clear()
                    conversations.addAll(latest)
                }
            }
    }
    var token by remember { mutableStateOf(tokenStore.read()) }
    var openRouterToken by remember { mutableStateOf(openRouterTokenStore.read()) }
    var openRouterKeyDraft by rememberSaveable { mutableStateOf("") }
    var openRouterMessage by remember { mutableStateOf("") }
    var openRouterError by remember { mutableStateOf(false) }
    var hfUser by remember { mutableStateOf<HuggingFaceUser?>(null) }
    var gitHubToken by remember { mutableStateOf(gitHubTokenStore.read()) }
    var gitHubUser by remember { mutableStateOf<GitHubUser?>(null) }
    var gitHubRepository by rememberSaveable {
        mutableStateOf(preferences.getString("github_repository", "") ?: "")
    }
    var gitHubMessage by remember { mutableStateOf("") }
    var gitHubError by remember { mutableStateOf(false) }
    var gitHubLoading by remember { mutableStateOf(false) }
    var remotePublishing by remember { mutableStateOf(false) }
    var remotePublication by remember { mutableStateOf<GitHubPublication?>(null) }
    var remoteCheckResult by remember { mutableStateOf<GitHubCheckResult?>(null) }
    var authMessage by remember { mutableStateOf("") }
    var authError by remember { mutableStateOf(false) }
    var authLoading by remember { mutableStateOf(false) }
    var deviceAuthorization by remember { mutableStateOf<DeviceAuthorization?>(null) }
    var gitHubDeviceAuthorization by remember { mutableStateOf<GitHubDeviceAuthorization?>(null) }
    var models by remember { mutableStateOf<List<HuggingFaceModel>>(emptyList()) }
    var selectedModels by remember {
        mutableStateOf(preferences.getStringSet("selected_models", emptySet())?.toSet() ?: emptySet())
    }
    var modelSearch by rememberSaveable { mutableStateOf("") }
    var manualModelId by rememberSaveable { mutableStateOf("") }
    var modelsLoading by remember { mutableStateOf(false) }
    var modelError by remember { mutableStateOf("") }
    var localDownloadJob by remember { mutableStateOf<Job?>(null) }
    var parallelism by remember { mutableStateOf(preferences.getInt("parallelism", 5).toFloat()) }
    var prompts by remember { mutableStateOf(promptStore.loadAll()) }
    var editingRole by remember { mutableStateOf<AgentRole?>(null) }
    var editedPrompt by remember { mutableStateOf("") }
    val progress = remember { mutableStateMapOf<String, AgentProgress>() }
    var workspaceBuildRunning by remember { mutableStateOf(false) }
    var workspaceBuildMessage by remember { mutableStateOf("") }
    var workspaceBuildError by remember { mutableStateOf(false) }
    var workspacePendingBatch by remember { mutableStateOf<ChangeBatch?>(null) }
    var workspaceReloadKey by remember { mutableIntStateOf(0) }
    var archiveProjectId by rememberSaveable { mutableStateOf("") }
    val archiveService = remember { WorkspaceArchiveService(context, workspaceStore) }

    val exportArchiveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        val projectId = archiveProjectId
        if (uri != null && projectId.isNotBlank()) {
            scope.launch {
                try {
                    val result = withContext(Dispatchers.IO) {
                        archiveService.exportProject(projectId, uri)
                    }
                    workspaceBuildMessage = buildString {
                        append("${result.fileCount} فایل در آرشیو ZIP ذخیره شد (${LocalModelCatalog.formatBytes(result.totalBytes)}).")
                        if (result.skippedSensitiveFiles > 0) {
                            append(" ${result.skippedSensitiveFiles} فایل حساس برای جلوگیری از نشت اطلاعات، از آرشیو حذف شد.")
                        }
                    }
                    workspaceBuildError = false
                } catch (error: Exception) {
                    workspaceBuildMessage = error.message ?: "خروجی گرفتن از پروژه ناموفق بود."
                    workspaceBuildError = true
                }
            }
        }
    }

    val importArchiveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val projectId = archiveProjectId
        if (uri != null && projectId.isNotBlank()) {
            scope.launch {
                try {
                    workspaceBuildMessage = "در حال بررسی آرشیو و مسیر فایل‌ها..."
                    workspaceBuildError = false
                    val result = withContext(Dispatchers.IO) {
                        archiveService.importProject(projectId, uri)
                    }
                    var appliedFiles = 0
                    result.changeBatches.forEach { batch ->
                        val needsReview = batch.status == ChangeBatchStatus.BLOCKED ||
                            WorkspacePolicy.requiresApproval(batch.changes)
                        if (!needsReview) {
                            appliedFiles += workspaceStore.applyBatch(batch.id, approved = false).changes.size
                        }
                    }
                    workspacePendingBatch = workspaceStore.pendingBatches(projectId).firstOrNull()
                    workspaceReloadKey++
                    workspaceBuildMessage = buildString {
                        append("${result.fileCount} فایل از ZIP خوانده شد. ")
                        if (appliedFiles > 0) append("${appliedFiles} تغییر کم‌ریسک اعمال شد. ")
                        if (workspacePendingBatch != null) append("بسته‌های مهم/محرمانه برای بررسی در صف هستند.")
                        else append("همه تغییرات قابل‌اعمال ذخیره شدند.")
                    }
                    workspaceBuildError = false
                } catch (error: Exception) {
                    workspaceBuildMessage = error.message ?: "وارد کردن آرشیو پروژه ناموفق بود."
                    workspaceBuildError = true
                }
            }
        }
    }

    LaunchedEffect(gitHubToken) {
        val activeToken = gitHubToken
        if (activeToken.isNullOrBlank()) {
            gitHubUser = null
            return@LaunchedEffect
        }
        try {
            gitHubUser = gitHubClient.whoAmI(activeToken)
            gitHubMessage = "GitHub متصل است."
            gitHubError = false
        } catch (error: Exception) {
            gitHubUser = null
            gitHubMessage = error.message ?: "بررسی اتصال GitHub ناموفق بود."
            gitHubError = true
        }
    }

    LaunchedEffect(token, openRouterToken) {
        modelsLoading = true
        modelError = ""
        val combined = mutableListOf<HuggingFaceModel>()
        val errors = mutableListOf<String>()

        val hfToken = token
        if (!hfToken.isNullOrBlank()) {
            try {
                hfUser = client.getCurrentUser(hfToken)
                combined += client.listChatModels(hfToken)
            } catch (error: Exception) {
                hfUser = null
                errors += "Hugging Face: ${error.message ?: "اتصال برقرار نشد."}"
            }
        } else {
            hfUser = null
        }

        val routerToken = openRouterToken
        if (!routerToken.isNullOrBlank()) {
            try {
                combined += openRouterClient.listFreeModels(routerToken)
                openRouterMessage = "OpenRouter متصل است؛ فقط مدل‌های رایگان نمایش داده می‌شوند."
                openRouterError = false
            } catch (error: Exception) {
                errors += "OpenRouter: ${error.message ?: "دریافت مدل‌ها ناموفق بود."}"
            }
        }

        models = combined.distinctBy { it.id }
        val hasConfiguredSelectedModel = selectedModels.any { id ->
            when {
                ModelRoutingPolicy.isLocalModel(id) -> LocalModelCatalog.isInstalled(context)
                ModelRoutingPolicy.isOpenRouterModel(id) -> !routerToken.isNullOrBlank()
                else -> !hfToken.isNullOrBlank()
            }
        }
        if (!hasConfiguredSelectedModel && !routerToken.isNullOrBlank() &&
            selectedModels.size < 10 && OpenRouterClient.AUTO_FREE_MODEL_ID !in selectedModels
        ) {
            selectedModels = selectedModels + OpenRouterClient.AUTO_FREE_MODEL_ID
            preferences.edit().putStringSet("selected_models", selectedModels).apply()
        } else if (selectedModels.isEmpty() && models.isNotEmpty()) {
            selectedModels = setOf(models.first().id)
            preferences.edit().putStringSet("selected_models", selectedModels).apply()
        }

        modelError = errors.joinToString("\n")
        modelsLoading = false
    }

    fun persistSelectedModels(updated: Set<String>) {
        selectedModels = updated
        preferences.edit().putStringSet("selected_models", updated).apply()
    }

    fun startDeviceLogin() {
        val oauthClientId = com.aidevteam.BuildConfig.HUGGINGFACE_OAUTH_CLIENT_ID
        if (oauthClientId.isBlank()) {
            authMessage = "اتصال Hugging Face هنوز برای این نسخه فعال نشده است."
            authError = true
            return
        }
        scope.launch {
            authLoading = true
            authMessage = "در حال اتصال به Hugging Face..."
            authError = false
            deviceAuthorization = null
            try {
                val authorization = client.beginDeviceAuthorization(oauthClientId)
                deviceAuthorization = authorization
                authMessage = "در صفحه Hugging Face دسترسی را تأیید کن."
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(authorization.verificationUri)))
                val accessToken = client.waitForDeviceToken(oauthClientId, authorization)
                val user = client.getCurrentUser(accessToken)
                tokenStore.save(accessToken)
                token = accessToken
                hfUser = user
                deviceAuthorization = null
                authMessage = "متصل شد."
            } catch (error: Exception) {
                deviceAuthorization = null
                authMessage = error.message ?: "اتصال انجام نشد."
                authError = true
            } finally {
                authLoading = false
            }
        }
    }

    fun saveOpenRouterKey() {
        val candidate = openRouterKeyDraft.trim()
        if (candidate.isBlank()) {
            openRouterMessage = "کلید OpenRouter را وارد کنید."
            openRouterError = true
            return
        }
        try {
            openRouterTokenStore.save(candidate)
            openRouterToken = candidate
            openRouterKeyDraft = ""
            openRouterMessage = "کلید به‌صورت رمزگذاری‌شده روی این دستگاه ذخیره شد."
            openRouterError = false
        } catch (error: Exception) {
            openRouterMessage = error.message ?: "ذخیره کلید انجام نشد."
            openRouterError = true
        }
    }

    fun disconnectOpenRouter() {
        openRouterTokenStore.clear()
        openRouterToken = null
        selectedModels = selectedModels.filterNot { ModelRoutingPolicy.isOpenRouterModel(it) }.toSet()
        preferences.edit().putStringSet("selected_models", selectedModels).apply()
        openRouterMessage = "اتصال OpenRouter قطع شد."
        openRouterError = false
    }

    fun refreshModels() {
        scope.launch {
            modelsLoading = true
            modelError = ""
            val combined = mutableListOf<HuggingFaceModel>()
            val errors = mutableListOf<String>()
            val hfToken = token
            if (!hfToken.isNullOrBlank()) {
                try {
                    combined += client.listChatModels(hfToken)
                } catch (error: Exception) {
                    errors += "Hugging Face: ${error.message ?: "دریافت مدل‌ها ناموفق بود."}"
                }
            }
            val routerToken = openRouterToken
            if (!routerToken.isNullOrBlank()) {
                try {
                    combined += openRouterClient.listFreeModels(routerToken)
                } catch (error: Exception) {
                    errors += "OpenRouter: ${error.message ?: "دریافت مدل‌ها ناموفق بود."}"
                }
            }
            models = combined.distinctBy { it.id }
            modelError = errors.joinToString("\n")
            modelsLoading = false
        }
    }

    fun startGitHubDeviceLogin() {
        val oauthClientId = com.aidevteam.BuildConfig.GITHUB_OAUTH_CLIENT_ID
        if (oauthClientId.isBlank()) {
            gitHubMessage = "اتصال GitHub هنوز برای این نسخه فعال نشده است."
            gitHubError = true
            return
        }
        scope.launch {
            gitHubLoading = true
            gitHubMessage = "در حال اتصال به GitHub..."
            gitHubError = false
            gitHubDeviceAuthorization = null
            try {
                val authorization = gitHubClient.beginDeviceAuthorization(oauthClientId)
                gitHubDeviceAuthorization = authorization
                gitHubMessage = "کد را در صفحه GitHub وارد و دسترسی را تأیید کن."
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(authorization.verificationUri)))
                val accessToken = gitHubClient.waitForDeviceToken(oauthClientId, authorization)
                val account = gitHubClient.whoAmI(accessToken)
                gitHubTokenStore.save(accessToken)
                gitHubToken = accessToken
                gitHubUser = account
                gitHubDeviceAuthorization = null
                gitHubMessage = "متصل شد."
            } catch (error: Exception) {
                gitHubDeviceAuthorization = null
                gitHubMessage = error.message ?: "اتصال انجام نشد."
                gitHubError = true
            } finally {
                gitHubLoading = false
            }
        }
    }

    fun createNewChat(): String {
        val id = UUID.randomUUID().toString()
        val conversation = ChatConversation(
            id = id,
            title = "گفتگوی جدید",
            updatedAt = System.currentTimeMillis(),
            messages = emptyList()
        )
        conversations.add(0, conversation)
        activeConversationId = id
        preferences.edit().putString("active_chat_id", id).apply()
        activeTab = AppTab.CHAT
        chatDraft = ""
        return id
    }

    fun selectChat(conversationId: String) {
        if (conversations.none { it.id == conversationId }) return
        activeConversationId = conversationId
        preferences.edit().putString("active_chat_id", conversationId).apply()
        activeTab = AppTab.CHAT
        menuExpanded = false
        chatDraft = ""
    }

    fun addChatMessage(fromUser: Boolean, content: String, targetConversationId: String? = null) {
        if (content.isBlank()) return
        val conversationId = targetConversationId
            ?: activeConversationId?.takeIf { id -> conversations.any { it.id == id } }
            ?: createNewChat()
        val index = conversations.indexOfFirst { it.id == conversationId }
        if (index < 0) return
        val conversation = conversations[index]
        val message = ChatMessage(UUID.randomUUID().toString(), fromUser, content.trim())
        val nextMessages = conversation.messages + message
        val firstUserMessage = nextMessages.firstOrNull { it.fromUser }?.content.orEmpty()
        val title = if (conversation.title == "گفتگوی جدید" && fromUser) {
            firstUserMessage.replace("\\n", " ").take(42)
        } else conversation.title
        conversations[index] = conversation.copy(
            title = title.ifBlank { "گفتگوی جدید" },
            updatedAt = System.currentTimeMillis(),
            messages = nextMessages.takeLast(120)
        )
        val ordered = conversations.sortedByDescending { it.updatedAt }
        conversations.clear()
        conversations.addAll(ordered.take(40))
        saveChatConversations(preferences, conversations)
    }

    fun publishWorkspaceToGitHub(project: WorkspaceProject) {
        val activeToken = gitHubToken
        val repository = gitHubRepository.trim()
        if (activeToken.isNullOrBlank() || gitHubUser == null) {
            gitHubMessage = "ابتدا GitHub را در تنظیمات متصل کنید."
            gitHubError = true
            activeTab = AppTab.SETTINGS
            return
        }
        if (repository.isBlank()) {
            gitHubMessage = "نام مخزن را در تنظیمات وارد کنید (owner/repository)."
            gitHubError = true
            activeTab = AppTab.SETTINGS
            return
        }
        scope.launch {
            remotePublishing = true
            remotePublication = null
            remoteCheckResult = null
            workspaceBuildMessage = "در حال آماده‌سازی شاخه امن GitHub..."
            workspaceBuildError = false
            try {
                val (files, deletedPaths) = withContext(Dispatchers.IO) {
                    workspaceStore.listFiles(project.id) to workspaceStore.deletedPaths(project.id)
                }
                if (files.isEmpty() && deletedPaths.isEmpty()) {
                    throw IllegalStateException("پروژه هیچ فایل یا حذف ثبت‌شده‌ای برای انتشار ندارد.")
                }
                val publication = gitHubClient.publishWorkspace(
                    token = activeToken,
                    repository = repository,
                    project = project,
                    files = files,
                    deletedPaths = deletedPaths,
                    title = "Workspace validation: ${project.name}",
                    summary = "ارسال snapshot پروژه برای build و test از طریق Pull Request.",
                    onStatus = { status ->
                        scope.launch(Dispatchers.Main.immediate) { workspaceBuildMessage = status }
                    }
                )
                remotePublication = publication
                workspaceBuildMessage = "Pull Request #${publication.pullRequestNumber} ساخته شد؛ منتظر CI هستیم."
                val check = gitHubClient.waitForChecks(
                    token = activeToken,
                    publication = publication,
                    timeoutSeconds = 300L,
                    onStatus = { status ->
                        scope.launch(Dispatchers.Main.immediate) { workspaceBuildMessage = status }
                    }
                )
                remoteCheckResult = check
                workspaceBuildError = check.state == GitHubCheckState.FAILED
                workspaceBuildMessage = when (check.state) {
                    GitHubCheckState.PASSED -> "Build/CI با موفقیت پایان یافت."
                    GitHubCheckState.FAILED -> "Build/CI ناموفق بود؛ لاگ خطا آماده بررسی متخصصان است."
                    GitHubCheckState.NO_WORKFLOW -> "شاخه و Pull Request ساخته شد، اما workflow قابل اجرا در مخزن پیدا نشد."
                    GitHubCheckState.TIMED_OUT -> "زمان انتظار تمام شد؛ وضعیت CI را در GitHub بررسی کن."
                }
            } catch (error: Exception) {
                workspaceBuildMessage = error.message ?: "انتشار و اعتبارسنجی GitHub ناموفق بود."
                workspaceBuildError = true
            } finally {
                remotePublishing = false
            }
        }
    }

    fun openRemoteLink(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }.onFailure {
            workspaceBuildMessage = "باز کردن لینک GitHub ناموفق بود: ${it.message}"
            workspaceBuildError = true
        }
    }

    fun startProject(rawRequest: String) {
        val request = rawRequest.trim()
        if (request.isBlank() || projectRunning) return
        val requestConversationId = activeConversationId
            ?.takeIf { id -> conversations.any { it.id == id } }
            ?: createNewChat()
        val previousContext = conversations.firstOrNull { it.id == requestConversationId }
            ?.messages.orEmpty().takeLast(16).joinToString("\n") { message ->
                "${if (message.fromUser) "کاربر" else "دستیار"}: ${message.content}"
            }
        addChatMessage(fromUser = true, content = request, targetConversationId = requestConversationId)
        chatDraft = ""

        val modelId = selectedModels.sorted().firstOrNull {
            ModelRoutingPolicy.openRouterModelId(it) != null
        }
        if (modelId == null) {
            addChatMessage(false, "برای اجرای دستیار، یک مدل رایگان OpenRouter را انتخاب کن.", requestConversationId)
            return
        }
        if (openRouterToken.isNullOrBlank()) {
            addChatMessage(false, "ابتدا کلید OpenRouter را در تنظیمات وارد کن.", requestConversationId)
            return
        }

        val prompt = buildString {
            if (previousContext.isNotBlank()) {
                append("خلاصه گفتگوی قبلی برای حفظ زمینه:\n")
                append(previousContext)
                append("\n\n")
            }
            append("درخواست کاربر:\n")
            append(request)
        }
        val work = OneTimeWorkRequestBuilder<AgentChatWorker>()
            .setInputData(
                workDataOf(
                    AgentChatWorker.KEY_CONVERSATION_ID to requestConversationId,
                    AgentChatWorker.KEY_REQUEST to prompt,
                    AgentChatWorker.KEY_MODEL_POOL to arrayOf(modelId)
                )
            )
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            "chat-$requestConversationId",
            ExistingWorkPolicy.APPEND_OR_REPLACE,
            work
        )
        projectRunning = true
        progress.clear()
    }

    fun startWorkspaceBuild(project: WorkspaceProject, request: String) {
        if (request.isBlank()) {
            workspaceBuildMessage = "درخواست ساخت خالی است."
            workspaceBuildError = true
            return
        }
        val apiKey = openRouterToken.orEmpty()
        if (apiKey.isBlank()) {
            scope.launch {
                workspaceBuildRunning = true
                workspaceBuildMessage = "کلید مدل نیست؛ پیشنهاد محلی بدون اتصال ابری ساخته می‌شود..."
                workspaceBuildError = false
                workspacePendingBatch = null
                try {
                    val proposal = LocalScaffold.propose(request)
                    val existing = workspaceStore.listFiles(project.id).map { it.path }.toSet()
                    val changes = proposal.changes.map { change ->
                        if (change.path in existing && change.operation == FileOperation.CREATE) {
                            change.copy(operation = FileOperation.UPDATE)
                        } else {
                            change
                        }
                    }
                    val batch = workspaceStore.createChangeBatch(
                        projectId = project.id,
                        title = proposal.title,
                        summary = proposal.summary,
                        proposedChanges = changes
                    )
                    workspacePendingBatch = workspaceStore.pendingBatches(project.id).firstOrNull()
                    if (batch.status == ChangeBatchStatus.BLOCKED) {
                        workspaceBuildMessage = "بسته محلی به دلیل مسیر محرمانه مسدود شد."
                        workspaceBuildError = true
                    } else if (WorkspacePolicy.requiresApproval(batch.changes)) {
                        workspaceBuildMessage = "پیشنهاد محلی آماده تأیید است."
                        workspaceBuildError = false
                    } else {
                        workspaceStore.applyBatch(batch.id, approved = false)
                        workspacePendingBatch = workspaceStore.pendingBatches(project.id).firstOrNull()
                        workspaceReloadKey++
                        workspaceBuildMessage = "${batch.changes.size} فایل محلی اعمال شد. این کار build را اجرا نکرده است."
                        workspaceBuildError = false
                    }
                } catch (error: Exception) {
                    workspaceBuildMessage = error.message ?: "ساخت محلی ناموفق بود."
                    workspaceBuildError = true
                } finally {
                    workspaceBuildRunning = false
                }
            }
            return
        }
        val modelPool = selectedModels.toList().sorted().filter { id ->
            when {
                ModelRoutingPolicy.isLocalModel(id) -> localModelInstalled
                ModelRoutingPolicy.isOpenRouterModel(id) ->
                    !apiKey.isBlank() && ModelRoutingPolicy.openRouterModelId(id) != null
                else -> !token.isNullOrBlank()
            }
        }
        if (modelPool.isEmpty()) {
            workspaceBuildMessage = "هیچ مدل انتخاب‌شده‌ای برای ارائه‌دهندهٔ متصل یا مدل محلیِ نصب‌شده در دسترس نیست."
            workspaceBuildError = true
            activeTab = AppTab.MODELS
            return
        }
        scope.launch {
            workspaceBuildRunning = true
            workspaceBuildMessage = "مدیر تیم در حال تقسیم وظیفه بین متخصصان است..."
            workspaceBuildError = false
            workspacePendingBatch = null
            progress.clear()
            try {
                val specialistReport = AgentOrchestrator(client, localRuntime).runProject(
                    request = request,
                    token = token.orEmpty(),
                    modelPool = modelPool,
                    parallelism = parallelism.toInt().coerceIn(1, 10),
                    openRouterToken = apiKey,
                    promptOverrides = prompts,
                    onProgress = { item ->
                        progress[item.role.id] = item
                        val status = when (item.status) {
                            AgentStatus.QUEUED -> "در صف"
                            AgentStatus.RUNNING -> "در حال اجرا"
                            AgentStatus.COMPLETED -> "تحلیل تکمیل شد"
                            AgentStatus.FAILED -> "ناموفق"
                        }
                        workspaceBuildMessage = "${item.role.title}: $status"
                    }
                ).finalReport

                val primaryModel = modelPool.first()
                val result = WorkspaceBuildService(client, workspaceStore).proposeChanges(
                    projectId = project.id,
                    request = request,
                    token = token.orEmpty(),
                    modelId = primaryModel,
                    openRouterToken = apiKey,
                    modelPool = modelPool,
                    specialistReport = specialistReport,
                    onStatus = { message ->
                        workspaceBuildMessage = message
                        workspaceBuildError = false
                    }
                )
                workspacePendingBatch = workspaceStore.pendingBatches(project.id).firstOrNull()
                if (result.batch.status == ChangeBatchStatus.BLOCKED) {
                    workspaceBuildMessage = "بسته تغییرات به دلیل مسیر محرمانه مسدود شد."
                    workspaceBuildError = true
                } else if (WorkspacePolicy.requiresApproval(result.batch.changes)) {
                    workspaceBuildMessage = "تغییرات مهم آماده بررسی‌اند؛ قبل از اعمال، جزئیات را ببین و تأیید کن."
                    workspaceBuildError = false
                } else {
                    workspaceStore.applyBatch(result.batch.id, approved = false)
                    workspacePendingBatch = workspaceStore.pendingBatches(project.id).firstOrNull()
                    workspaceReloadKey++
                    workspaceBuildMessage = "${result.batch.changes.size} تغییر کم‌ریسک/متوسط با موفقیت اعمال شد؛ نسخه‌های قبلی نگهداری شدند."
                    workspaceBuildError = false
                }
            } catch (error: Exception) {
                workspaceBuildMessage = error.message ?: "ساخت تغییرات پروژه ناموفق بود."
                workspaceBuildError = true
            } finally {
                workspaceBuildRunning = false
            }
        }
    }

    fun requestFixForRemoteFailure(project: WorkspaceProject) {
        val result = remoteCheckResult
        if (result?.state != GitHubCheckState.FAILED) return
        val prompt = buildString {
            append("CI در GitHub برای commit منتشرشده ناموفق شد. لطفاً گزارش متخصصان و لاگ واقعی را بررسی کن و فقط تغییرات لازم برای رفع خطا را پیشنهاد بده.\n\n")
            append("نتیجه: ").append(result.message).append("\n\n")
            append("لاگ‌های خطا:\n").append(result.failureLog.take(18_000))
        }
        startWorkspaceBuild(project, prompt)
    }

    fun approveWorkspaceBatch(batchId: String) {
        try {
            val ownerProjectId = workspaceStore.getBatch(batchId)?.projectId
            val applied = workspaceStore.applyBatch(batchId, approved = true)
            workspacePendingBatch = ownerProjectId?.let { workspaceStore.pendingBatches(it).firstOrNull() }
            workspaceReloadKey++
            workspaceBuildMessage = "${applied.changes.size} تغییر مهم با تأیید تو اعمال شد."
            workspaceBuildError = false
        } catch (error: Exception) {
            workspaceBuildMessage = error.message ?: "اعمال تغییرات ناموفق بود."
            workspaceBuildError = true
        }
    }

    fun rejectWorkspaceBatch(batchId: String) {
        try {
            val ownerProjectId = workspaceStore.getBatch(batchId)?.projectId
            workspaceStore.rejectBatch(batchId)
            workspacePendingBatch = ownerProjectId?.let { workspaceStore.pendingBatches(it).firstOrNull() }
            workspaceReloadKey++
            workspaceBuildMessage = "پیشنهاد رد شد و هیچ فایلی تغییر نکرد."
            workspaceBuildError = false
        } catch (error: Exception) {
            workspaceBuildMessage = error.message ?: "رد پیشنهاد ناموفق بود."
            workspaceBuildError = true
        }
    }

    fun downloadLocalModel() {
        if (localModelDownloading) return
        val work = OneTimeWorkRequestBuilder<com.aidevteam.background.LocalModelDownloadWorker>().build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            "local-model-download",
            ExistingWorkPolicy.KEEP,
            work
        )
        localModelDownloading = true
        localModelMessage = "دانلود در پس‌زمینه آغاز شد؛ در صورت قطع شدن، ادامه از بخش دریافت‌شده انجام می‌شود."
        localModelError = false
    }

    fun cancelLocalModelDownload() {
        WorkManager.getInstance(context).cancelUniqueWork("local-model-download")
        localModelDownloading = false
        localModelMessage = "دانلود متوقف شد؛ فایل دریافت‌شده نگه داشته شده و با شروع دوباره ادامه می‌یابد."
        localModelError = false
    }

    fun deleteLocalModel() {
        scope.launch {
            try {
                localRuntime.releaseFromMemory()
                localDownloader.deleteModel()
                localModelInstalled = false
                selectedModels = selectedModels - LocalModelCatalog.MODEL_ID
                preferences.edit().putStringSet("selected_models", selectedModels).apply()
                localModelMessage = "فایل مدل از حافظه دستگاه پاک شد."
                localModelError = false
                localModelProgress = null
            } catch (error: Exception) {
                localModelMessage = error.message ?: "پاک کردن مدل ناموفق بود."
                localModelError = true
            }
        }
    }

    fun releaseLocalModelFromRam() {
        scope.launch {
            try {
                val backend = localRuntime.activeBackend()
                localRuntime.releaseFromMemory()
                localModelMessage = if (backend == null) {
                    "موتور محلی از قبل در RAM بارگذاری نشده بود."
                } else {
                    "موتور مدل از RAM آزاد شد؛ فایل نصب‌شده باقی ماند."
                }
                localModelError = false
            } catch (error: Exception) {
                localModelMessage = error.message ?: "آزادسازی حافظه ناموفق بود."
                localModelError = true
            }
        }
    }

    Scaffold(
        topBar = {
            Row(
                modifier = Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Default.Menu, contentDescription = "منو")
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("گفتگوی جدید") },
                            leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                createNewChat()
                            }
                        )
                        if (conversations.isNotEmpty()) {
                            HorizontalDivider()
                            conversations.take(12).forEach { conversation ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            conversation.title,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    onClick = { selectChat(conversation.id) }
                                )
                            }
                            HorizontalDivider()
                        }
                        DropdownMenuItem(
                            text = { Text("فضای کار") },
                            leadingIcon = { Icon(Icons.Default.FolderOpen, contentDescription = null) },
                            onClick = { menuExpanded = false; activeTab = AppTab.WORKSPACE }
                        )
                        DropdownMenuItem(
                            text = { Text("متخصصان") },
                            leadingIcon = { Icon(Icons.Default.Group, contentDescription = null) },
                            onClick = { menuExpanded = false; activeTab = AppTab.TEAM }
                        )
                        DropdownMenuItem(
                            text = { Text("کتابخانه مدل‌ها") },
                            leadingIcon = { Icon(Icons.Default.ModelTraining, contentDescription = null) },
                            onClick = { menuExpanded = false; activeTab = AppTab.MODELS }
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("افزونه‌ها و تنظیمات") },
                            leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null) },
                            onClick = { menuExpanded = false; activeTab = AppTab.SETTINGS }
                        )
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        when (activeTab) {
                            AppTab.CHAT -> "AI DevTeam"
                            AppTab.WORKSPACE -> "فضای کار"
                            AppTab.TEAM -> "متخصصان"
                            AppTab.MODELS -> "مدل‌ها"
                            AppTab.SETTINGS -> "افزونه‌ها و تنظیمات"
                        },
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (activeTab == AppTab.CHAT) {
                        Text(
                            activeConversation?.title ?: "گفت‌وگو با مدیر تیم",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (activeTab == AppTab.CHAT) {
                    IconButton(onClick = { createNewChat() }) {
                        Icon(Icons.Default.Add, contentDescription = "گفتگوی جدید")
                    }
                }
            }
        },
        contentWindowInsets = WindowInsets.navigationBars,
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (activeTab) {
                AppTab.CHAT -> ChatScreen(
                    messages = chatMessages.toList(),
                    draft = chatDraft,
                    onDraftChange = { chatDraft = it },
                    isThinking = projectRunning,
                    progress = progress.values.toList(),
                    onSend = { startProject(chatDraft) }
                )
                AppTab.WORKSPACE -> WorkspaceScreen(
                    store = workspaceStore,
                    canBuild = selectedModels.any { id ->
                        when {
                            ModelRoutingPolicy.isLocalModel(id) -> localModelInstalled
                            ModelRoutingPolicy.isOpenRouterModel(id) -> !openRouterToken.isNullOrBlank()
                            else -> !token.isNullOrBlank()
                        }
                    },
                    isBuilding = workspaceBuildRunning,
                    buildMessage = workspaceBuildMessage,
                    buildError = workspaceBuildError,
                    pendingBatch = workspacePendingBatch,
                    reloadKey = workspaceReloadKey,
                    onBuild = ::startWorkspaceBuild,
                    onApprove = ::approveWorkspaceBatch,
                    onReject = ::rejectWorkspaceBatch,
                    githubConnected = gitHubUser != null && !gitHubToken.isNullOrBlank(),
                    githubRepository = gitHubRepository,
                    remotePublishing = remotePublishing,
                    remotePublication = remotePublication,
                    remoteCheckResult = remoteCheckResult,
                    onPublishToGitHub = ::publishWorkspaceToGitHub,
                    onOpenRemoteLink = ::openRemoteLink,
                    onRequestRemoteFix = ::requestFixForRemoteFailure,
                    onExportProject = { project ->
                        archiveProjectId = project.id
                        val safeName = project.name.replace("/", "_").replace("\\", "_")
                        exportArchiveLauncher.launch("${safeName}.zip")
                    },
                    onImportProject = { project ->
                        archiveProjectId = project.id
                        importArchiveLauncher.launch(
                            arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")
                        )
                    }
                )
                AppTab.TEAM -> TeamScreen(
                    roles = SpecialistRegistry.all,
                    prompts = prompts,
                    onEdit = { role ->
                        editingRole = role
                        editedPrompt = prompts[role.id] ?: role.systemPrompt
                    }
                )
                AppTab.MODELS -> ModelsScreen(
                    models = models,
                    selectedModels = selectedModels,
                    query = modelSearch,
                    onQueryChange = { modelSearch = it },
                    manualModelId = manualModelId,
                    onManualModelChange = { manualModelId = it },
                    onAddManualModel = {
                        val id = manualModelId.trim()
                        if (id.isNotBlank()) {
                            models = (models + HuggingFaceModel(id)).distinctBy { it.id }
                            if (selectedModels.size < 10 || id in selectedModels) persistSelectedModels(selectedModels + id)
                            manualModelId = ""
                        }
                    },
                    onToggle = { model ->
                        val updated = if (model.id in selectedModels) selectedModels - model.id
                        else if (selectedModels.size < 10) selectedModels + model.id else selectedModels
                        persistSelectedModels(updated)
                    },
                    loading = modelsLoading,
                    error = modelError,
                    onRefresh = ::refreshModels,
                    isConnected = token != null || openRouterToken != null,
                    localModelInstalled = localModelInstalled,
                    localModelDownloading = localModelDownloading,
                    localModelProgress = localModelProgress?.fraction ?: 0f,
                    localModelMessage = localModelMessage,
                    localModelError = localModelError,
                    onDownloadLocalModel = ::downloadLocalModel,
                    onCancelLocalModelDownload = ::cancelLocalModelDownload,
                    onDeleteLocalModel = ::deleteLocalModel,
                    onReleaseLocalModel = ::releaseLocalModelFromRam,
                    onToggleLocalModel = {
                        val updated = if (LocalModelCatalog.MODEL_ID in selectedModels) {
                            selectedModels - LocalModelCatalog.MODEL_ID
                        } else if (selectedModels.size < 10) {
                            selectedModels + LocalModelCatalog.MODEL_ID
                        } else selectedModels
                        selectedModels = updated
                        preferences.edit().putStringSet("selected_models", updated).apply()
                    }
                )
                AppTab.SETTINGS -> SettingsScreen(
                    appUpdateInfo = appUpdateInfo,
                    appUpdateStatus = appUpdateStatus,
                    appUpdateBusy = appUpdateBusy,
                    onCheckForAppUpdate = ::checkForAppUpdate,
                    onInstallAppUpdate = ::installAppUpdate,
                    username = hfUser?.username,
                    authMessage = authMessage,
                    authError = authError,
                    authLoading = authLoading,
                    deviceAuthorization = deviceAuthorization,
                    onStartOAuth = ::startDeviceLogin,
                    onDisconnect = {
                        tokenStore.clear()
                        token = null
                        hfUser = null
                        deviceAuthorization = null
                        authMessage = ""
                        authError = false
                    },
                    openRouterConnected = openRouterToken != null,
                    openRouterKeyDraft = openRouterKeyDraft,
                    onOpenRouterKeyDraftChange = { openRouterKeyDraft = it },
                    openRouterMessage = openRouterMessage,
                    openRouterError = openRouterError,
                    onSaveOpenRouterKey = ::saveOpenRouterKey,
                    onDisconnectOpenRouter = ::disconnectOpenRouter,
                    gitHubUsername = gitHubUser?.login,
                    gitHubDeviceAuthorization = gitHubDeviceAuthorization,
                    gitHubRepository = gitHubRepository,
                    onGitHubRepositoryChange = {
                        gitHubRepository = it
                        preferences.edit().putString("github_repository", it).apply()
                    },
                    gitHubMessage = gitHubMessage,
                    gitHubError = gitHubError,
                    gitHubLoading = gitHubLoading,
                    onConnectGitHub = ::startGitHubDeviceLogin,
                    onDisconnectGitHub = {
                        gitHubTokenStore.clear()
                        gitHubToken = null
                        gitHubUser = null
                        gitHubDeviceAuthorization = null
                        gitHubMessage = ""
                        gitHubError = false
                    }
                )
            }
        }
    }

    editingRole?.let { role ->
        AlertDialog(
            onDismissRequest = { editingRole = null },
            title = { Text("پرامپت سیستمی: ${role.title}") },
            text = {
                OutlinedTextField(
                    value = editedPrompt,
                    onValueChange = { editedPrompt = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 7,
                    maxLines = 12,
                    label = { Text("دستور اختصاصی متخصص") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    promptStore.save(role, editedPrompt)
                    prompts = prompts + (role.id to editedPrompt)
                    editingRole = null
                }) { Text("ذخیره") }
            },
            dismissButton = {
                TextButton(onClick = { editingRole = null }) { Text("انصراف") }
            },
            containerColor = MaterialTheme.colorScheme.surface
        )
    }
}

@Composable
private fun ChatScreen(
    messages: List<ChatMessage>,
    draft: String,
    onDraftChange: (String) -> Unit,
    isThinking: Boolean,
    progress: List<AgentProgress>,
    onSend: () -> Unit
) {
    val listState = rememberLazyListState()
    val suggestions = listOf(
        "یک برنامه حرفه‌ای برایم طراحی کن",
        "این ایده را تحلیل و مرحله‌بندی کن",
        "کد من را بررسی و اشکال‌زدایی کن"
    )
    LaunchedEffect(messages.size, isThinking, progress.size) {
        val lastItem = messages.size + if (isThinking) 1 else 0
        if (lastItem > 0) listState.animateScrollToItem(lastItem - 1)
    }

    Column(Modifier.fillMaxSize()) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(39.dp).clip(RoundedCornerShape(14.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF7867F5), Color(0xFF28B9A7)))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(21.dp))
                }
                Column(Modifier.weight(1f).padding(start = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("AI DevTeam", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(
                        if (isThinking) "تیم در حال پردازش درخواست توست" else "مدیر هوشمند · آماده همکاری",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = if (isThinking) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(Modifier.size(6.dp).clip(CircleShape).background(if (isThinking) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary))
                        Text(if (isThinking) "در حال کار" else "آنلاین / محلی", fontSize = 9.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }

        if (messages.isEmpty()) {
            Column(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier.size(82.dp).clip(RoundedCornerShape(27.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF7567F8), Color(0xFF35C6B4)))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(40.dp))
                }
                Spacer(Modifier.height(20.dp))
                Text("از ایده تا اجرا، کنارتم.", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text(
                    "درخواستت را بنویس؛ مدیر تیم آن را تحلیل می‌کند و متخصصان مناسب را برای انجامش هماهنگ می‌کند.",
                    modifier = Modifier.padding(top = 9.dp, bottom = 22.dp),
                    fontSize = 12.sp,
                    lineHeight = 20.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    suggestions.forEachIndexed { index, suggestion ->
                        Surface(
                            modifier = Modifier.fillMaxWidth().clickable { onDraftChange(suggestion) },
                            shape = RoundedCornerShape(15.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    when (index) {
                                        0 -> Icons.Default.RocketLaunch
                                        1 -> Icons.Default.ModelTraining
                                        else -> Icons.Default.Code
                                    },
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(suggestion, modifier = Modifier.weight(1f).padding(start = 10.dp), fontSize = 12.sp)
                                Text("›", color = MaterialTheme.colorScheme.primary, fontSize = 20.sp)
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 17.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp)
            ) {
                items(messages, key = { it.id }) { message ->
                    ChatMessageRow(message)
                }
                if (isThinking) {
                    item(key = "manager-thinking") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("مدیر در حال هماهنگی تیم است…", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                val active = progress.filter { it.status == AgentStatus.RUNNING }.map { it.role.title }
                                if (active.isNotEmpty()) {
                                    Text(active.joinToString("، "), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                } else {
                                    Text("در حال آماده‌سازی متخصصان", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }

        Surface(color = MaterialTheme.colorScheme.background, tonalElevation = 3.dp) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp)) {
                if (isThinking) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 5.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(Modifier.size(13.dp), strokeWidth = 2.dp)
                        Text("پاسخ در حال تولید است…", modifier = Modifier.padding(start = 8.dp), fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(25.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 7.dp, top = 7.dp, bottom = 7.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        BasicTextField(
                            value = draft,
                            onValueChange = onDraftChange,
                            modifier = Modifier.weight(1f).heightIn(min = 42.dp, max = 140.dp).padding(vertical = 11.dp),
                            textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp, lineHeight = 22.sp),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { if (draft.isNotBlank() && !isThinking) onSend() }),
                            minLines = 1,
                            maxLines = 5,
                            decorationBox = { innerTextField ->
                                Box {
                                    if (draft.isBlank()) {
                                        Text("پیامت را اینجا بنویس…", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                                    }
                                    innerTextField()
                                }
                            }
                        )
                        IconButton(
                            onClick = onSend,
                            enabled = draft.isNotBlank() && !isThinking,
                            modifier = Modifier.size(43.dp).clip(CircleShape)
                                .background(if (draft.isNotBlank() && !isThinking) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Icon(Icons.Default.Send, contentDescription = "ارسال پیام", tint = if (draft.isNotBlank() && !isThinking) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Text(
                    "پاسخ‌ها ممکن است بسته به مدل انتخاب‌شده متفاوت باشند.",
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 5.dp),
                    fontSize = 9.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
@Composable
private fun ChatMessageRow(message: ChatMessage) {
    if (message.fromUser) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Surface(
                modifier = Modifier.widthIn(max = 330.dp),
                shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 22.dp, bottomEnd = 6.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Text(
                    message.content,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    fontSize = 14.sp,
                    lineHeight = 23.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier.size(28.dp).clip(CircleShape)
                    .background(Brush.linearGradient(listOf(Color(0xFF8F74FF), Color(0xFF49CDBE)))),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
            }
            Spacer(Modifier.width(10.dp))
            Text(
                message.content,
                modifier = Modifier.weight(1f).padding(top = 2.dp),
                fontSize = 14.sp,
                lineHeight = 24.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun MetricCard(
    modifier: Modifier = Modifier,
    title: String,
    value: String,
    detail: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(21.dp))
            Text(value, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Text(title, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(detail, fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun TeamScreen(
    roles: List<AgentRole>,
    prompts: Map<String, String>,
    onEdit: (AgentRole) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeading("اعضای تیم", "هر متخصص دستور سیستمی مستقل و قابل ویرایش دارد.")
        }
        items(roles, key = { it.id }) { role ->
            Card(
                modifier = Modifier.fillMaxWidth().clickable { onEdit(role) },
                shape = RoundedCornerShape(19.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(44.dp).clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(roleIcon(role.id), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(role.title, fontWeight = FontWeight.SemiBold)
                        Text(role.subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            if (prompts[role.id] != role.systemPrompt) "پرامپت سفارشی‌شده" else "پرامپت پیش‌فرض",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    Text("ویرایش", color = MaterialTheme.colorScheme.primary, fontSize = 11.sp)
                }
            }
        }
        item {
            Text("مدیر پروژه اعضای لازم را بر اساس شرح هر درخواست انتخاب می‌کند؛ همه نقش‌ها در هر پروژه فعال نمی‌شوند.", fontSize = 12.sp, lineHeight = 20.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ModelsScreen(
    models: List<HuggingFaceModel>,
    selectedModels: Set<String>,
    query: String,
    onQueryChange: (String) -> Unit,
    manualModelId: String,
    onManualModelChange: (String) -> Unit,
    onAddManualModel: () -> Unit,
    onToggle: (HuggingFaceModel) -> Unit,
    loading: Boolean,
    error: String,
    onRefresh: () -> Unit,
    isConnected: Boolean,
    localModelInstalled: Boolean,
    localModelDownloading: Boolean,
    localModelProgress: Float,
    localModelMessage: String,
    localModelError: Boolean,
    onDownloadLocalModel: () -> Unit,
    onCancelLocalModelDownload: () -> Unit,
    onDeleteLocalModel: () -> Unit,
    onReleaseLocalModel: () -> Unit,
    onToggleLocalModel: () -> Unit
) {
    val availableModels = buildList {
        addAll(models)
        if (localModelInstalled) {
            add(HuggingFaceModel(id = LocalModelCatalog.MODEL_ID, provider = "محلی · LiteRT-LM"))
        }
    }
    val filtered = availableModels.filter { it.id.contains(query.trim(), ignoreCase = true) }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    ScreenHeading("کتابخانه مدل‌ها", "مدل‌های قابل استفاده از Inference Providers")
                }
                OutlinedButton(onClick = onRefresh, enabled = isConnected && !loading) {
                    if (loading) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    else Icon(Icons.Default.Refresh, contentDescription = null)
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(17.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                Text(
                    "تا ۱۰ مدل را به تیم اضافه کن. متخصصان به‌صورت موازی درخواست می‌فرستند و مدل‌ها به ترتیب بین نقش‌ها تخصیص می‌یابند.",
                    modifier = Modifier.padding(14.dp),
                    fontSize = 12.sp,
                    lineHeight = 20.sp,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }
        item {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("جست‌وجوی مدل") },
                placeholder = { Text("نام مدل یا ناشر") }
            )
        }
        item {
            Card(
                shape = RoundedCornerShape(19.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Devices, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text("مدل آفلاین روی گوشی", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("Qwen3 0.6B · LiteRT-LM · INT4", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (localModelInstalled) {
                            FilterChip(
                                selected = LocalModelCatalog.MODEL_ID in selectedModels,
                                onClick = onToggleLocalModel,
                                label = { Text(if (LocalModelCatalog.MODEL_ID in selectedModels) "فعال" else "افزودن") }
                            )
                        }
                    }
                    if (localModelDownloading) {
                        LinearProgressIndicator(
                            progress = { localModelProgress },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (localModelMessage.isNotBlank()) {
                        Text(
                            localModelMessage,
                            fontSize = 10.sp,
                            lineHeight = 17.sp,
                            color = if (localModelError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                        )
                    }
                    if (localModelInstalled) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = onReleaseLocalModel, modifier = Modifier.weight(1f)) {
                                Text("آزادسازی RAM", fontSize = 11.sp)
                            }
                            OutlinedButton(onClick = onDeleteLocalModel, modifier = Modifier.weight(1f)) {
                                Text("حذف فایل مدل", fontSize = 11.sp)
                            }
                        }
                    } else {
                        if (localModelDownloading) {
                            OutlinedButton(
                                onClick = onCancelLocalModelDownload,
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("لغو دانلود") }
                        } else {
                            Button(
                                onClick = onDownloadLocalModel,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("دانلود مدل آفلاین · ۳۲۸ MB")
                            }
                        }
                    }
                }
            }
        }
        item {
            Text("مدل‌های انتخاب‌شده: ${selectedModels.size} از ۱۰", color = MaterialTheme.colorScheme.secondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        if (loading) {
            item { Row(verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp); Spacer(Modifier.width(10.dp)); Text("در حال دریافت فهرست مدل‌ها...") } }
        }
        if (error.isNotBlank()) {
            item { Text(error, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
        }
        items(filtered, key = { it.id }) { model ->
            val selected = model.id in selectedModels
            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp))
                    .background(if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface)
                    .clickable { onToggle(model) }.padding(13.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.ModelTraining, contentDescription = null, tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(model.id.removePrefix(OpenRouterClient.MODEL_ID_PREFIX), fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(model.provider ?: "Inference Provider · چت", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                FilterChip(selected = selected, onClick = { onToggle(model) }, label = { Text(if (selected) "عضو تیم" else "افزودن") })
            }
        }
        item {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            Text("افزودن شناسه مدل به‌صورت دستی", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            OutlinedTextField(
                value = manualModelId,
                onValueChange = onManualModelChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("مثلاً organization/model-name") }
            )
            Button(onClick = onAddManualModel, enabled = manualModelId.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("افزودن مدل") }
        }
    }
}

@Composable
private fun SettingsScreen(
    appUpdateInfo: AppUpdateInfo?,
    appUpdateStatus: String,
    appUpdateBusy: Boolean,
    onCheckForAppUpdate: () -> Unit,
    onInstallAppUpdate: () -> Unit,
    username: String?,
    authMessage: String,
    authError: Boolean,
    authLoading: Boolean,
    deviceAuthorization: DeviceAuthorization?,
    onStartOAuth: () -> Unit,
    onDisconnect: () -> Unit,
    openRouterConnected: Boolean,
    openRouterKeyDraft: String,
    onOpenRouterKeyDraftChange: (String) -> Unit,
    openRouterMessage: String,
    openRouterError: Boolean,
    onSaveOpenRouterKey: () -> Unit,
    onDisconnectOpenRouter: () -> Unit,
    gitHubUsername: String?,
    gitHubDeviceAuthorization: GitHubDeviceAuthorization?,
    gitHubRepository: String,
    onGitHubRepositoryChange: (String) -> Unit,
    gitHubMessage: String,
    gitHubError: Boolean,
    gitHubLoading: Boolean,
    onConnectGitHub: () -> Unit,
    onDisconnectGitHub: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { ScreenHeading("افزونه‌ها", "سرویس‌هایی که مدیر برای انجام کارها استفاده می‌کند") }
        item {
            AppUpdateCard(
                updateInfo = appUpdateInfo,
                status = appUpdateStatus,
                busy = appUpdateBusy,
                onCheck = onCheckForAppUpdate,
                onInstall = onInstallAppUpdate
            )
        }
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("🤗", fontSize = 25.sp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Hugging Face", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                username?.let { "متصل به‌عنوان $it" } ?: "مدل‌های هوش مصنوعی",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (username != null) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        }
                    }
                    if (username == null) {
                        Button(
                            onClick = onStartOAuth,
                            enabled = !authLoading,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (authLoading) CircularProgressIndicator(Modifier.size(17.dp), strokeWidth = 2.dp)
                            else Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("اتصال Hugging Face")
                        }
                    } else {
                        OutlinedButton(onClick = onDisconnect, modifier = Modifier.fillMaxWidth()) {
                            Text("قطع اتصال")
                        }
                    }
                    if (deviceAuthorization != null) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Column(
                                Modifier.fillMaxWidth().padding(13.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text("کد تأیید", fontSize = 11.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                Text(
                                    deviceAuthorization.userCode,
                                    fontSize = 25.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 3.sp,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    "پس از تأیید در مرورگر، اتصال خودکار کامل می‌شود.",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                    if (authMessage.isNotBlank()) {
                        Text(
                            authMessage,
                            fontSize = 11.sp,
                            color = if (authError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
        }
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("OpenRouter", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                if (openRouterConnected) "متصل · مدل‌های رایگان فعال" else "اتصال به چندین مدل هوش مصنوعی رایگان",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (openRouterConnected) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        }
                    }
                    if (!openRouterConnected) {
                        OutlinedTextField(
                            value = openRouterKeyDraft,
                            onValueChange = onOpenRouterKeyDraftChange,
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text("کلید API") },
                            placeholder = { Text("sk-or-...") },
                            visualTransformation = PasswordVisualTransformation()
                        )
                        Button(
                            onClick = onSaveOpenRouterKey,
                            enabled = openRouterKeyDraft.isNotBlank(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("ذخیره و اتصال")
                        }
                    } else {
                        Text(
                            "کلید فقط روی همین دستگاه و به‌صورت رمزگذاری‌شده نگهداری می‌شود.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(onClick = onDisconnectOpenRouter, modifier = Modifier.fillMaxWidth()) {
                            Text("قطع اتصال OpenRouter")
                        }
                    }
                    if (openRouterMessage.isNotBlank()) {
                        Text(
                            openRouterMessage,
                            fontSize = 11.sp,
                            color = if (openRouterError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                        )
                    }
                    Text(
                        "در کتابخانه مدل‌ها فقط مدل‌های دارای شناسه :free و مسیریاب خودکار رایگان نمایش داده می‌شوند؛ سهمیه رایگان محدود است.",
                        fontSize = 10.sp,
                        lineHeight = 17.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Code, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("GitHub", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                gitHubUsername?.let { "متصل به‌عنوان $it" } ?: "مخزن‌ها و اجرای بررسی‌های کد",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (gitHubUsername != null) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        }
                    }
                    if (gitHubUsername == null) {
                        Button(
                            onClick = onConnectGitHub,
                            enabled = !gitHubLoading,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (gitHubLoading) CircularProgressIndicator(Modifier.size(17.dp), strokeWidth = 2.dp)
                            else Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("اتصال GitHub")
                        }
                    } else {
                        OutlinedTextField(
                            value = gitHubRepository,
                            onValueChange = onGitHubRepositoryChange,
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text("مخزن پیش‌فرض") },
                            placeholder = { Text("owner/repository") }
                        )
                        OutlinedButton(onClick = onDisconnectGitHub, modifier = Modifier.fillMaxWidth()) {
                            Text("قطع اتصال")
                        }
                    }
                    if (gitHubDeviceAuthorization != null) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Column(
                                Modifier.fillMaxWidth().padding(13.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text("کد تأیید", fontSize = 11.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                Text(
                                    gitHubDeviceAuthorization.userCode,
                                    fontSize = 25.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 3.sp,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    "پس از تأیید در مرورگر، اتصال خودکار کامل می‌شود.",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                    if (gitHubMessage.isNotBlank()) {
                        Text(
                            gitHubMessage,
                            fontSize = 11.sp,
                            color = if (gitHubError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppUpdateCard(
    updateInfo: AppUpdateInfo?,
    status: String,
    busy: Boolean,
    onCheck: () -> Unit,
    onInstall: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(21.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Download, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(9.dp))
                Column(Modifier.weight(1f)) {
                    Text("به‌روزرسانی برنامه", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(
                        updateInfo?.let { "نسخه جدید ${it.latestVersion}" } ?: "نسخه برنامه",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (busy) CircularProgressIndicator(Modifier.size(19.dp), strokeWidth = 2.dp)
                else if (updateInfo != null) Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            }
            if (status.isNotBlank()) {
                Text(status, fontSize = 11.sp, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (updateInfo != null && updateInfo.releaseNotes.isNotBlank()) {
                Text("تغییرات نسخه: ${updateInfo.releaseNotes}", fontSize = 11.sp, lineHeight = 18.sp)
            }
            if (updateInfo != null) {
                Button(
                    onClick = onInstall,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (busy) CircularProgressIndicator(Modifier.size(17.dp), strokeWidth = 2.dp)
                    else Icon(Icons.Default.Download, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("دانلود و نصب نسخه جدید")
                }
            }
            OutlinedButton(
                onClick = onCheck,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("بررسی دوباره نسخه")
            }
        }
    }
}

@Composable
private fun AgentProgressCard(item: AgentProgress) {
    val (label, tint) = when (item.status) {
        AgentStatus.QUEUED -> "در صف" to MaterialTheme.colorScheme.onSurfaceVariant
        AgentStatus.RUNNING -> "در حال اجرا" to MaterialTheme.colorScheme.primary
        AgentStatus.COMPLETED -> "تکمیل شد" to MaterialTheme.colorScheme.secondary
        AgentStatus.FAILED -> "ناموفق" to MaterialTheme.colorScheme.error
    }
    Card(shape = RoundedCornerShape(17.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(roleIcon(item.role.id), contentDescription = null, tint = tint)
                Spacer(Modifier.width(9.dp))
                Column(Modifier.weight(1f)) {
                    Text(item.role.title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Text(item.modelId, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(label, fontSize = 10.sp, color = tint)
            }
            if (item.status == AgentStatus.RUNNING) {
                androidx.compose.material3.LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            if (item.status == AgentStatus.FAILED) Text(item.error.orEmpty(), color = MaterialTheme.colorScheme.error, fontSize = 11.sp)
            if (item.status == AgentStatus.COMPLETED) {
                Text(item.output, fontSize = 11.sp, lineHeight = 18.sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun ScreenHeading(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(title, fontSize = 23.sp, fontWeight = FontWeight.Bold)
        Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 19.sp)
    }
}

private fun roleIcon(id: String): androidx.compose.ui.graphics.vector.ImageVector = when (id) {
    "architect" -> Icons.Default.Terminal
    "developer" -> Icons.Default.Code
    "android" -> Icons.Default.Devices
    "designer" -> Icons.Default.Palette
    "qa" -> Icons.Default.Verified
    "security" -> Icons.Default.Shield
    "data" -> Icons.Default.Lan
    else -> Icons.Default.Security
}
