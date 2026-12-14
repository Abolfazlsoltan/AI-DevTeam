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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.foundation.layout.widthIn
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
import com.aidevteam.domain.SpecialistRegistry
import com.aidevteam.workspace.ChangeBatch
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class AppTab {
    CHAT, WORKSPACE, TEAM, MODELS, SETTINGS
}

private data class ChatMessage(
    val id: String,
    val fromUser: Boolean,
    val content: String
)

private fun loadChatMessages(preferences: android.content.SharedPreferences): List<ChatMessage> {
    val raw = preferences.getString("chat_messages", null) ?: return emptyList()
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

private fun saveChatMessages(
    preferences: android.content.SharedPreferences,
    messages: List<ChatMessage>
) {
    val array = org.json.JSONArray()
    messages.takeLast(120).forEach { message ->
        array.put(
            org.json.JSONObject()
                .put("id", message.id)
                .put("from_user", message.fromUser)
                .put("content", message.content)
        )
    }
    preferences.edit().putString("chat_messages", array.toString()).apply()
}

@Composable
fun AIDevTeamApp() {
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences("app_preferences", Context.MODE_PRIVATE) }
    val tokenStore = remember { SecureTokenStore(context) }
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
    var appUpdateStatus by remember { mutableStateOf("در حال آماده‌سازی بررسی نسخه...") }
    var appUpdateBusy by remember { mutableStateOf(false) }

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
        scope.launch {
            appUpdateBusy = true
            appUpdateStatus = "در حال دریافت و بررسی فایل نصب..."
            try {
                when (appUpdateManager.downloadAndInstall(available.sha256)) {
                    AppUpdateInstallResult.PERMISSION_REQUIRED -> {
                        appUpdateStatus = "اجازه نصب برای AI DevTeam باز شد. پس از فعال‌سازی، به برنامه برگرد و دوباره «دانلود و نصب» را بزن."
                    }
                    AppUpdateInstallResult.INSTALLER_OPENED -> {
                        appUpdateStatus = "نسخه دریافت و اعتبارسنجی شد؛ تأیید نهایی را در پنجره نصب اندروید انجام بده."
                    }
                }
            } catch (error: Exception) {
                appUpdateStatus = error.message ?: "دریافت یا نصب نسخه جدید ناموفق بود."
            } finally {
                appUpdateBusy = false
            }
        }
    }

    var activeTab by rememberSaveable { mutableStateOf(AppTab.CHAT) }
    var menuExpanded by remember { mutableStateOf(false) }
    var chatDraft by rememberSaveable { mutableStateOf("") }
    val chatMessages = remember {
        androidx.compose.runtime.mutableStateListOf<ChatMessage>().apply {
            addAll(loadChatMessages(preferences))
        }
    }
    var token by remember { mutableStateOf(tokenStore.read()) }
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
    var localModelInstalled by remember { mutableStateOf(LocalModelCatalog.isInstalled(context)) }
    var localModelDownloading by remember { mutableStateOf(false) }
    var localDownloadJob by remember { mutableStateOf<Job?>(null) }
    var localModelProgress by remember { mutableStateOf<ModelDownloadProgress?>(null) }
    var localModelMessage by remember { mutableStateOf("") }
    var localModelError by remember { mutableStateOf(false) }
    var parallelism by remember { mutableStateOf(preferences.getInt("parallelism", 5).toFloat()) }
    var prompts by remember { mutableStateOf(promptStore.loadAll()) }
    var editingRole by remember { mutableStateOf<AgentRole?>(null) }
    var editedPrompt by remember { mutableStateOf("") }
    var projectRunning by remember { mutableStateOf(false) }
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

    LaunchedEffect(token) {
        if (token.isNullOrBlank()) {
            hfUser = null
            models = emptyList()
            return@LaunchedEffect
        }
        try {
            hfUser = client.getCurrentUser(token!!)
            modelsLoading = true
            modelError = ""
            models = client.listChatModels(token!!)
            modelsLoading = false
            if (selectedModels.isEmpty() && models.isNotEmpty()) {
                selectedModels = setOf(models.first().id)
                preferences.edit().putStringSet("selected_models", selectedModels).apply()
            }
        } catch (error: Exception) {
            modelsLoading = false
            modelError = error.message ?: "دریافت اطلاعات Hugging Face ناموفق بود."
        }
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

    fun refreshModels() {
        val activeToken = token ?: return
        scope.launch {
            modelsLoading = true
            modelError = ""
            try {
                models = client.listChatModels(activeToken)
            } catch (error: Exception) {
                modelError = error.message ?: "مدل‌ها دریافت نشدند."
            } finally {
                modelsLoading = false
            }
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

    fun addChatMessage(fromUser: Boolean, content: String) {
        if (content.isBlank()) return
        chatMessages.add(ChatMessage(UUID.randomUUID().toString(), fromUser, content.trim()))
        saveChatMessages(preferences, chatMessages)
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
                val files = withContext(Dispatchers.IO) {
                    workspaceStore.listFiles(project.id)
                }
                if (files.isEmpty()) throw IllegalStateException("پروژه هیچ فایلی برای انتشار ندارد.")
                val publication = gitHubClient.publishWorkspace(
                    token = activeToken,
                    repository = repository,
                    project = project,
                    files = files,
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
        val previousContext = chatMessages.takeLast(16).joinToString("\n") { message ->
            "${if (message.fromUser) "کاربر" else "مدیر"}: ${message.content}"
        }
        addChatMessage(fromUser = true, content = request)
        chatDraft = ""

        val activeToken = token.orEmpty()
        val orderedModelPool = selectedModels.sortedWith(
            compareBy<String> { it == LocalModelCatalog.MODEL_ID }.thenBy { it }
        )
        if (selectedModels.isEmpty()) {
            addChatMessage(false, "برای شروع، از منوی برنامه وارد «کتابخانه مدل‌ها» شو و یک مدل را انتخاب کن.")
            return
        }
        val needsOnline = selectedModels.any { it != LocalModelCatalog.MODEL_ID }
        if (needsOnline && token.isNullOrBlank()) {
            addChatMessage(false, "برای استفاده از مدل‌های آنلاین، ابتدا افزونه Hugging Face را از تنظیمات متصل کن.")
            return
        }
        if (LocalModelCatalog.MODEL_ID in selectedModels && !LocalModelCatalog.isInstalled(context)) {
            addChatMessage(false, "مدل آفلاین انتخاب‌شده هنوز نصب نشده است. آن را از کتابخانه مدل‌ها دریافت کن.")
            return
        }

        val orchestratorRequest = buildString {
            if (previousContext.isNotBlank()) {
                append("خلاصه گفتگوی قبلی برای حفظ زمینه:\n")
                append(previousContext)
                append("\n\n")
            }
            append("درخواست جدید کاربر:\n")
            append(request)
        }
        scope.launch {
            projectRunning = true
            progress.clear()
            try {
                val report = AgentOrchestrator(client, localRuntime).runProject(
                    request = orchestratorRequest,
                    token = activeToken,
                    modelPool = orderedModelPool,
                    parallelism = parallelism.toInt(),
                    promptOverrides = prompts,
                    onProgress = { update -> progress[update.role.id] = update }
                )
                addChatMessage(fromUser = false, content = report.finalReport)
            } catch (error: Exception) {
                addChatMessage(
                    fromUser = false,
                    content = "متأسفم، انجام این درخواست با مشکل روبه‌رو شد. ${error.message ?: "لطفاً دوباره تلاش کن."}"
                )
            } finally {
                projectRunning = false
            }
        }
    }

    fun startWorkspaceBuild(project: WorkspaceProject, request: String) {
        val activeToken = token.orEmpty()
        val modelPool = selectedModels.sortedWith(
            compareBy<String> { it == LocalModelCatalog.MODEL_ID }.thenBy { it }
        )
        if (modelPool.isEmpty()) {
            workspaceBuildMessage = "ابتدا دست‌کم یک مدل انتخاب کنید."
            workspaceBuildError = true
            activeTab = AppTab.MODELS
            return
        }
        val needsOnline = modelPool.any { it != LocalModelCatalog.MODEL_ID }
        if (needsOnline && token.isNullOrBlank()) {
            workspaceBuildMessage = "برای مدل‌های آنلاین، ابتدا حساب Hugging Face را متصل کنید."
            workspaceBuildError = true
            activeTab = AppTab.SETTINGS
            return
        }
        if (LocalModelCatalog.MODEL_ID in modelPool && !LocalModelCatalog.isInstalled(context)) {
            workspaceBuildMessage = "مدل آفلاین انتخاب شده ولی هنوز نصب نشده است."
            workspaceBuildError = true
            activeTab = AppTab.MODELS
            return
        }
        if (request.isBlank()) {
            workspaceBuildMessage = "درخواست ساخت خالی است."
            workspaceBuildError = true
            return
        }
        scope.launch {
            workspaceBuildRunning = true
            workspaceBuildMessage = "مدیر پروژه در حال انتخاب متخصصان است..."
            workspaceBuildError = false
            workspacePendingBatch = null
            progress.clear()
            try {
                val report = AgentOrchestrator(client, localRuntime).runProject(
                    request = request,
                    token = activeToken,
                    modelPool = modelPool,
                    parallelism = parallelism.toInt(),
                    promptOverrides = prompts,
                    onProgress = { update ->
                        progress[update.role.id] = update
                        workspaceBuildMessage = when (update.status) {
                            AgentStatus.RUNNING -> "در حال کار: ${update.role.title}"
                            AgentStatus.COMPLETED -> "تکمیل: ${update.role.title}"
                            AgentStatus.FAILED -> "خطا در متخصص: ${update.role.title}"
                            AgentStatus.QUEUED -> "در صف: ${update.role.title}"
                        }
                    }
                )
                val specialistContext = buildString {
                    append(report.finalReport)
                    report.agents.filter { it.status == AgentStatus.COMPLETED }.forEach { agent ->
                        append("\n\n## ")
                        append(agent.role.title)
                        append("\n")
                        append(agent.output.take(4_000))
                    }
                }
                val result = WorkspaceBuildService(client, workspaceStore, localRuntime).proposeChanges(
                    projectId = project.id,
                    request = request,
                    token = activeToken,
                    modelId = modelPool.first(),
                    specialistReport = specialistContext,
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
        localDownloadJob = scope.launch {
            localModelDownloading = true
            localModelProgress = null
            localModelMessage = "در حال آماده‌سازی فضای ذخیره‌سازی..."
            localModelError = false
            try {
                val result = localDownloader.download { progress ->
                    scope.launch(Dispatchers.Main.immediate) {
                        localModelProgress = progress
                        localModelMessage = "دریافت ${LocalModelCatalog.formatBytes(progress.downloadedBytes)} از ${LocalModelCatalog.formatBytes(progress.totalBytes)}"
                    }
                }
                localModelInstalled = true
                localModelMessage = "مدل نصب شد؛ SHA-256: ${result.sha256.take(16)}…"
                localModelError = false
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                localModelMessage = "دانلود مدل لغو شد؛ فایل ناقص پاک شد."
                localModelError = false
                throw cancelled
            } catch (error: Exception) {
                localModelMessage = error.message ?: "دانلود مدل آفلاین ناموفق بود."
                localModelError = true
            } finally {
                localModelDownloading = false
                localDownloadJob = null
            }
        }
    }

    fun cancelLocalModelDownload() {
        localDownloadJob?.cancel()
        localModelMessage = "در حال لغو دانلود و پاک‌سازی فایل موقت..."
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
        contentWindowInsets = WindowInsets.navigationBars,
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                AppTab.entries.forEach { tab ->
                    val icon = when (tab) {
                        AppTab.CHAT -> Icons.Default.Home
                        AppTab.WORKSPACE -> Icons.Default.FolderOpen
                        AppTab.TEAM -> Icons.Default.Group
                        AppTab.MODELS -> Icons.Default.ModelTraining
                        AppTab.SETTINGS -> Icons.Default.Settings
                    }
                    NavigationBarItem(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        icon = { Icon(icon, contentDescription = null) },
                        label = { Text(tab.title, fontSize = 11.sp) }
                    )
                }
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (activeTab) {
                AppTab.HOME -> HomeScreen(
                    user = hfUser,
                    localModelSelected = LocalModelCatalog.MODEL_ID in selectedModels,
                    selectedModelCount = selectedModels.size,
                    projectRequest = projectRequest,
                    onRequestChange = { projectRequest = it },
                    projectRunning = projectRunning,
                    progress = progress.values.toList(),
                    finalReport = finalReport,
                    runError = runError,
                    onStart = ::startProject,
                    onGoSettings = { activeTab = AppTab.SETTINGS },
                    onGoModels = { activeTab = AppTab.MODELS }
                )
                AppTab.WORKSPACE -> WorkspaceScreen(
                    store = workspaceStore,
                    canBuild = selectedModels.isNotEmpty() &&
                        (token != null || selectedModels.all { it == LocalModelCatalog.MODEL_ID }),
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
                    isConnected = token != null,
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
                    clientId = clientId,
                    onClientIdChange = { clientId = it },
                    manualToken = manualToken,
                    onManualTokenChange = { manualToken = it },
                    authMessage = authMessage,
                    authError = authError,
                    authLoading = authLoading,
                    deviceAuthorization = deviceAuthorization,
                    onOpenOAuthSettings = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://huggingface.co/settings/applications")))
                    },
                    onStartOAuth = ::startDeviceLogin,
                    onConnectToken = { connectWithToken(manualToken) },
                    onDisconnect = {
                        tokenStore.clear()
                        token = null
                        hfUser = null
                        authMessage = "از حساب Hugging Face خارج شدید."
                        authError = false
                    },
                    parallelism = parallelism,
                    onParallelismChange = {
                        parallelism = it
                        preferences.edit().putInt("parallelism", it.toInt()).apply()
                    },
                    gitHubUsername = gitHubUser?.login,
                    gitHubTokenInput = gitHubTokenInput,
                    onGitHubTokenChange = { gitHubTokenInput = it },
                    gitHubRepository = gitHubRepository,
                    onGitHubRepositoryChange = {
                        gitHubRepository = it
                        preferences.edit().putString("github_repository", it).apply()
                    },
                    gitHubMessage = gitHubMessage,
                    gitHubError = gitHubError,
                    gitHubLoading = gitHubLoading,
                    onConnectGitHub = { connectGitHub(gitHubTokenInput) },
                    onDisconnectGitHub = {
                        gitHubTokenStore.clear()
                        gitHubToken = null
                        gitHubUser = null
                        gitHubMessage = "اتصال GitHub قطع شد."
                        gitHubError = false
                    }
                )
            }
        }
    }

    if (showAppUpdatePrompt && appUpdateInfo != null) {
        AlertDialog(
            onDismissRequest = { showAppUpdatePrompt = false },
            title = { Text("نسخه جدید AI DevTeam آماده است") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("نسخه فعلی: ${appUpdateInfo?.currentVersion}")
                    Text("نسخه جدید: ${appUpdateInfo?.latestVersion}")
                    if (appUpdateInfo?.releaseNotes?.isNotBlank() == true) {
                        Text("تغییرات: ${appUpdateInfo?.releaseNotes}")
                    }
                    Text("برنامه حذف نمی‌شود؛ نصب‌کننده اندروید نسخه فعلی را به‌روزرسانی می‌کند.")
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showAppUpdatePrompt = false
                    installAppUpdate()
                }) { Text("دریافت و نصب") }
            },
            dismissButton = {
                TextButton(onClick = { showAppUpdatePrompt = false }) { Text("بعداً") }
            },
            containerColor = MaterialTheme.colorScheme.surface
        )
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
private fun HomeScreen(
    user: HuggingFaceUser?,
    localModelSelected: Boolean,
    selectedModelCount: Int,
    projectRequest: String,
    onRequestChange: (String) -> Unit,
    projectRunning: Boolean,
    progress: List<AgentProgress>,
    finalReport: String,
    runError: String,
    onStart: () -> Unit,
    onGoSettings: () -> Unit,
    onGoModels: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(16.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF8F74FF), Color(0xFF49CDBE)))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(27.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("AI DevTeam", fontSize = 23.sp, fontWeight = FontWeight.Bold)
                    Text("تیم هوشمند ساخت و توسعه پروژه", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                }
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceVariant) {
                    Text("نسخه ۰.۱", modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp), fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF252247))
            ) {
                Box(
                    Modifier.fillMaxWidth().background(
                        Brush.linearGradient(listOf(Color(0xFF30265E), Color(0xFF173E4A)))
                    ).padding(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("ایده‌ات را به تیم بسپار", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        Text(
                            "متخصصان متناسب با نیاز پروژه انتخاب می‌شوند، هم‌زمان کار می‌کنند و در پایان مدیر، خروجی‌ها را یکپارچه می‌کند.",
                            color = Color(0xFFD8D8F2), fontSize = 13.sp, lineHeight = 21.sp
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Lan, contentDescription = null, tint = Color(0xFF80E4D9), modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(7.dp))
                            Text(
                                when {
                                    user != null -> "متصل به Hugging Face · ${user.username}"
                                    localModelSelected -> "مدل آفلاین روی گوشی انتخاب شده"
                                    else -> "برای مدل‌های آنلاین، Hugging Face را متصل کنید"
                                },
                                color = Color.White, fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricCard(
                    modifier = Modifier.weight(1f),
                    title = "مدل‌های انتخاب‌شده",
                    value = selectedModelCount.toString(),
                    detail = "حداکثر ۱۰ مدل",
                    icon = Icons.Default.ModelTraining
                )
                MetricCard(
                    modifier = Modifier.weight(1f),
                    title = "متخصصان آماده",
                    value = SpecialistRegistry.all.size.toString(),
                    detail = "انتخاب پویا",
                    icon = Icons.Default.Group
                )
            }
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.RocketLaunch, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("پروژه جدید", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    }
                    OutlinedTextField(
                        value = projectRequest,
                        onValueChange = onRequestChange,
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 4,
                        maxLines = 7,
                        placeholder = { Text("چه چیزی می‌خواهی بسازی؟ هدف، امکانات و جزئیات را بنویس...") },
                        label = { Text("شرح پروژه") }
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("$selectedModelCount مدل در صف تیم", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, modifier = Modifier.weight(1f))
                        TextButton(onClick = onGoModels) { Text("مدیریت مدل‌ها") }
                    }
                    Button(
                        onClick = onStart,
                        enabled = !projectRunning && projectRequest.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        if (projectRunning) {
                            CircularProgressIndicator(modifier = Modifier.size(19.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(9.dp))
                            Text("تیم در حال کار است...")
                        } else {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("شروع همکاری متخصصان")
                        }
                    }
                    if (user == null && !localModelSelected) {
                        TextButton(onClick = onGoSettings, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                            Text("اتصال حساب Hugging Face")
                        }
                    }
                    if (runError.isNotBlank()) {
                        Text(runError, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                    }
                }
            }
        }
        if (progress.isNotEmpty()) {
            item {
                Text("وضعیت اعضای تیم", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
            items(progress.sortedBy { it.role.id }, key = { it.role.id }) { item ->
                AgentProgressCard(item)
            }
        }
        if (projectRunning) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(9.dp))
                    Text("پاسخ متخصصان دریافت و سپس توسط مدیر تلفیق می‌شود.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (finalReport.isNotBlank()) {
            item {
                Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Verified, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Spacer(Modifier.width(8.dp))
                            Text("جمع‌بندی مدیر پروژه", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        }
                        Text(finalReport, fontSize = 13.sp, lineHeight = 22.sp, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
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
    val memoryStatus = LocalModelCatalog.memoryStatus(LocalContext.current)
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
                    Text(
                        "دانلود حدود ۳۲۸ مگابایت؛ پنجره متن ۴۰۹۶ توکن. برای اجرا به حافظه RAM بیشتری از اندازه فایل نیاز دارد و روی گوشی‌های ضعیف ممکن است کند یا ناموفق باشد.",
                        fontSize = 11.sp,
                        lineHeight = 18.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "RAM آزاد فعلی: ${LocalModelCatalog.formatBytes(memoryStatus.availableBytes)} از ${LocalModelCatalog.formatBytes(memoryStatus.totalBytes)}",
                        fontSize = 10.sp,
                        color = if (memoryStatus.canAttemptInference) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
                    )
                    if (!memoryStatus.canAttemptInference) {
                        Text(
                            "فعلاً اجرای مدل به‌دلیل RAM آزاد کم یا وضعیت هشدار حافظه متوقف خواهد شد؛ فایل مدل حذف نمی‌شود.",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.error,
                            lineHeight = 16.sp
                        )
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
        if (!isConnected && models.isEmpty()) {
            item {
                Text(
                    "برای مدل‌های آنلاین، حساب Hugging Face لازم است؛ مدل آفلاین نصب‌شده بدون ورود هم قابل استفاده است.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
            }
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
                    Text(model.id, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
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
        item {
            Text("توجه: متن‌باز یا قابل‌دسترسی بودن یک مدل به معنی رایگان بودن اجرای آن نیست؛ هزینه و محدودیت هر ارائه‌دهنده از حساب Hugging Face پیروی می‌کند.", fontSize = 11.sp, lineHeight = 19.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
    clientId: String,
    onClientIdChange: (String) -> Unit,
    manualToken: String,
    onManualTokenChange: (String) -> Unit,
    authMessage: String,
    authError: Boolean,
    authLoading: Boolean,
    deviceAuthorization: DeviceAuthorization?,
    onOpenOAuthSettings: () -> Unit,
    onStartOAuth: () -> Unit,
    onConnectToken: () -> Unit,
    onDisconnect: () -> Unit,
    parallelism: Float,
    onParallelismChange: (Float) -> Unit,
    gitHubUsername: String?,
    gitHubTokenInput: String,
    onGitHubTokenChange: (String) -> Unit,
    gitHubRepository: String,
    onGitHubRepositoryChange: (String) -> Unit,
    gitHubMessage: String,
    gitHubError: Boolean,
    gitHubLoading: Boolean,
    onConnectGitHub: () -> Unit,
    onDisconnectGitHub: () -> Unit
) {
    val context = LocalContext.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { ScreenHeading("تنظیمات", "اتصال امن سرویس‌ها و کنترل اجرای تیم") }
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
            Card(shape = RoundedCornerShape(21.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(Color(0xFFFFD166).copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
                            Text("🤗", fontSize = 23.sp)
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Hugging Face", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text(username?.let { "متصل با حساب $it" } ?: "حساب هنوز متصل نشده", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (username != null) Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    }
                    if (username != null) {
                        OutlinedButton(onClick = onDisconnect, modifier = Modifier.fillMaxWidth()) { Text("قطع اتصال حساب") }
                    } else {
                        Text("روش اول: ورود رسمی با کد دستگاه", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text("در تنظیمات Hugging Face یک OAuth App عمومی (بدون Client Secret) بساز و مجوز inference-api را برای آن فعال کن. سپس Client ID را اینجا قرار بده.", fontSize = 11.sp, lineHeight = 19.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        OutlinedTextField(
                            value = clientId,
                            onValueChange = onClientIdChange,
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text("OAuth Client ID") }
                        )
                        Button(onClick = onStartOAuth, enabled = !authLoading && clientId.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                            if (authLoading) CircularProgressIndicator(Modifier.size(17.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            else Icon(Icons.Default.Key, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("ورود با Hugging Face")
                        }
                        TextButton(
                            onClick = onOpenOAuthSettings,
                            modifier = Modifier.align(Alignment.End)
                        ) { Text("ساخت OAuth App از تنظیمات HF", color = MaterialTheme.colorScheme.primary) }
                        Text("روش دوم: توکن دسترسی شخصی", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        OutlinedTextField(
                            value = manualToken,
                            onValueChange = onManualTokenChange,
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text("HF access token") },
                            placeholder = { Text("hf_…") },
                            visualTransformation = PasswordVisualTransformation()
                        )
                        OutlinedButton(onClick = onConnectToken, enabled = !authLoading && manualToken.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                            Text("بررسی و ذخیره توکن")
                        }
                    }
                    if (deviceAuthorization != null) {
                        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                            Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text("کد تأیید شما", color = MaterialTheme.colorScheme.onPrimaryContainer, fontSize = 11.sp)
                                Text(deviceAuthorization.userCode, color = MaterialTheme.colorScheme.onPrimaryContainer, fontSize = 25.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                                Text("در صفحه‌ای که باز شده کد را وارد و دسترسی را تأیید کن.", color = MaterialTheme.colorScheme.onPrimaryContainer, fontSize = 11.sp)
                            }
                        }
                    }
                    AnimatedVisibility(authMessage.isNotBlank()) {
                        Text(authMessage, fontSize = 11.sp, color = if (authError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary, lineHeight = 18.sp)
                    }
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(21.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Code, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text("GitHub · اجرای واقعی CI", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text(
                                gitHubUsername?.let { "متصل با حساب $it" } ?: "برای انتشار شاخه و دریافت نتیجه Actions",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (gitHubUsername != null) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        }
                    }
                    Text(
                        "یک Fine-grained Personal Access Token بساز و فقط به مخزن موردنظر دسترسی بده: Contents (Read and write)، Pull requests (Read and write)، Actions (Read-only). Metadata (Read-only) نیز لازم است.",
                        fontSize = 11.sp,
                        lineHeight = 18.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (gitHubUsername == null) {
                        OutlinedTextField(
                            value = gitHubTokenInput,
                            onValueChange = onGitHubTokenChange,
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text("GitHub fine-grained token") },
                            placeholder = { Text("github_pat_…") },
                            visualTransformation = PasswordVisualTransformation()
                        )
                        Button(
                            onClick = onConnectGitHub,
                            enabled = !gitHubLoading && gitHubTokenInput.isNotBlank(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (gitHubLoading) CircularProgressIndicator(Modifier.size(17.dp), strokeWidth = 2.dp)
                            else Icon(Icons.Default.Key, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("بررسی و ذخیره امن توکن GitHub")
                        }
                    } else {
                        OutlinedTextField(
                            value = gitHubRepository,
                            onValueChange = onGitHubRepositoryChange,
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text("مخزن مقصد (owner/repository)") },
                            placeholder = { Text("username/my-project") }
                        )
                        OutlinedButton(onClick = onDisconnectGitHub, modifier = Modifier.fillMaxWidth()) {
                            Text("قطع اتصال GitHub")
                        }
                    }
                    if (gitHubMessage.isNotBlank()) {
                        Text(
                            gitHubMessage,
                            fontSize = 11.sp,
                            color = if (gitHubError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                            lineHeight = 18.sp
                        )
                    }
                    TextButton(
                        onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/settings/personal-access-tokens/new"))) },
                        modifier = Modifier.align(Alignment.End)
                    ) { Text("ساخت Fine-grained token") }
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(21.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text("اجرای هم‌زمان متخصصان", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("${parallelism.toInt()} درخواست هم‌زمان", color = MaterialTheme.colorScheme.secondary, fontSize = 13.sp)
                    Slider(value = parallelism, onValueChange = onParallelismChange, valueRange = 1f..10f, steps = 8)
                    Text("عدد بالاتر می‌تواند سرعت را افزایش دهد، اما ممکن است با محدودیت نرخ یا هزینه ارائه‌دهنده روبه‌رو شود.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 18.sp)
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(21.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("امنیت و حریم خصوصی", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text("توکن در فضای خصوصی برنامه و با کلید AES در Android Keystore رمزگذاری می‌شود. کلید یا توکن داخل کد منبع قرار نمی‌گیرد. متن درخواست‌ها برای اجرای مدل به سرویس‌دهنده انتخاب‌شده ارسال می‌شود.", fontSize = 11.sp, lineHeight = 19.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                        updateInfo?.let { "نسخه جدید ${it.latestVersion}" } ?: "بررسی خودکار و دستی نسخه‌ها",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (busy) CircularProgressIndicator(Modifier.size(19.dp), strokeWidth = 2.dp)
                else if (updateInfo != null) Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            }
            Text(status, fontSize = 11.sp, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
            Text(
                "برای به‌روزرسانی، برنامه را حذف نکن. نصب‌کننده اندروید نسخه جدید را روی نسخه فعلی جایگزین می‌کند و اطلاعات و پروژه‌های ذخیره‌شده را نگه می‌دارد. تأیید نهایی نصب طبق امنیت اندروید با خودت است.",
                fontSize = 10.sp,
                lineHeight = 17.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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
