package com.aidevteam.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aidevteam.workspace.ChangeBatch
import com.aidevteam.workspace.ChangeBatchStatus
import com.aidevteam.workspace.FileRevision
import com.aidevteam.workspace.ProposedFileChange
import com.aidevteam.workspace.ReviewRisk
import com.aidevteam.workspace.WorkspaceFile
import com.aidevteam.workspace.WorkspacePolicy
import com.aidevteam.workspace.WorkspaceProject
import com.aidevteam.workspace.WorkspaceStore
import com.aidevteam.github.GitHubPublication
import com.aidevteam.github.GitHubCheckResult
import com.aidevteam.github.GitHubCheckState
import com.aidevteam.workspace.WorkspaceValidator
import com.aidevteam.workspace.WorkspaceValidationReport
import com.aidevteam.workspace.ValidationSeverity

@Composable
fun WorkspaceScreen(
    store: WorkspaceStore,
    canBuild: Boolean,
    isBuilding: Boolean,
    buildMessage: String,
    buildError: Boolean,
    pendingBatch: ChangeBatch?,
    reloadKey: Int,
    onBuild: (WorkspaceProject, String) -> Unit,
    onApprove: (String) -> Unit,
    onReject: (String) -> Unit,
    githubConnected: Boolean,
    githubRepository: String,
    remotePublishing: Boolean,
    remotePublication: GitHubPublication?,
    remoteCheckResult: GitHubCheckResult?,
    onPublishToGitHub: (WorkspaceProject) -> Unit,
    onOpenRemoteLink: (String) -> Unit,
    onRequestRemoteFix: (WorkspaceProject) -> Unit,
    onExportProject: (WorkspaceProject) -> Unit,
    onImportProject: (WorkspaceProject) -> Unit
) {
    var projects by remember(store) { mutableStateOf(store.listProjects()) }
    var selectedProjectId by rememberSaveable { mutableStateOf("") }
    var files by remember(store) { mutableStateOf(emptyList<WorkspaceFile>()) }
    var selectedPath by rememberSaveable { mutableStateOf("") }
    var editorContent by rememberSaveable { mutableStateOf("") }
    var buildRequest by rememberSaveable { mutableStateOf("") }
    var newProjectOpen by remember { mutableStateOf(false) }
    var newFileOpen by remember { mutableStateOf(false) }
    var historyOpen by remember { mutableStateOf(false) }
    var projectName by rememberSaveable { mutableStateOf("") }
    var projectDescription by rememberSaveable { mutableStateOf("") }
    var newFilePath by rememberSaveable { mutableStateOf("") }
    var localMessage by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf(false) }
    var history by remember { mutableStateOf(emptyList<FileRevision>()) }
    var localPendingBatch by remember(store) { mutableStateOf<ChangeBatch?>(null) }
    var validationReport by remember { mutableStateOf<WorkspaceValidationReport?>(null) }

    fun refreshProjects() {
        projects = store.listProjects()
        files = if (selectedProjectId.isBlank()) emptyList() else store.listFiles(selectedProjectId)
        if (selectedPath.isNotBlank() && files.none { it.path == selectedPath }) {
            selectedPath = ""
            editorContent = ""
        }
    }

    LaunchedEffect(reloadKey) { refreshProjects() }
    LaunchedEffect(projects) {
        if (selectedProjectId.isBlank() && projects.isNotEmpty()) selectedProjectId = projects.first().id
    }
    LaunchedEffect(selectedProjectId, reloadKey) {
        localPendingBatch = if (selectedProjectId.isBlank()) null
        else store.pendingBatches(selectedProjectId).firstOrNull()
        files = if (selectedProjectId.isBlank()) emptyList() else store.listFiles(selectedProjectId)
        if (selectedPath.isNotBlank()) {
            val current = files.firstOrNull { it.path == selectedPath }
            editorContent = current?.content.orEmpty()
            if (current == null) selectedPath = ""
        }
    }

    val currentProject = projects.firstOrNull { it.id == selectedProjectId }
    val selectedFile = files.firstOrNull { it.path == selectedPath }
    val batchToReview = pendingBatch?.takeIf { it.projectId == selectedProjectId } ?: localPendingBatch

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("فضای کاری پروژه", fontSize = 23.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "پروژه‌ها و فایل‌ها روی همین دستگاه نگهداری می‌شوند.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(onClick = { refreshProjects() }) {
                    Icon(Icons.Default.Refresh, contentDescription = "تازه‌سازی")
                }
            }
        }

        item {
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("پروژه‌های من", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text("${projects.size} پروژه", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (projects.isEmpty()) {
                        Text(
                            "هنوز پروژه‌ای نساخته‌ای. یک فضای کاری بساز تا فایل‌ها، پیشنهادها و تاریخچه تغییراتت در آن نگهداری شوند.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 19.sp
                        )
                    } else {
                        projects.forEach { project ->
                            Row(
                                modifier = Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(
                                        if (project.id == selectedProjectId) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                    )
                                    .clickable {
                                        selectedProjectId = project.id
                                        selectedPath = ""
                                        editorContent = ""
                                        localMessage = ""
                                    }
                                    .padding(11.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.width(9.dp))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(project.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        project.description.ifBlank { "بدون توضیحات" },
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text("${store.listFiles(project.id).size} فایل", fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    OutlinedButton(onClick = { newProjectOpen = true }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.CreateNewFolder, contentDescription = null)
                        Spacer(Modifier.width(7.dp))
                        Text("ساخت پروژه جدید")
                    }
                }
            }
        }

        if (currentProject != null) {
            item {
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Archive, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Spacer(Modifier.width(8.dp))
                            Text("فایل‌های ${currentProject.name}", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text("${files.size} / ${WorkspacePolicy.MAX_FILES_PER_PROJECT}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (files.isEmpty()) {
                            Text(
                                "این پروژه هنوز فایلی ندارد. فایل را دستی بساز یا از دستیار بخواه پیشنهاد ایجاد فایل آماده کند.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 19.sp
                            )
                        } else {
                            files.forEach { file ->
                                Row(
                                    modifier = Modifier.fillMaxWidth()
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(
                                            if (file.path == selectedPath) MaterialTheme.colorScheme.secondaryContainer
                                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                        )
                                        .clickable {
                                            selectedPath = file.path
                                            editorContent = file.content
                                            localMessage = ""
                                        }
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Description, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(file.path, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("نسخه ${file.version}", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (file.path == selectedPath) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = "انتخاب شده", tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(17.dp))
                                    }
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = { newFileOpen = true },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = files.size < WorkspacePolicy.MAX_FILES_PER_PROJECT
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(Modifier.width(7.dp))
                            Text("ساخت فایل جدید")
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { onImportProject(currentProject) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("ورود ZIP", fontSize = 11.sp)
                            }
                            OutlinedButton(
                                onClick = { onExportProject(currentProject) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("خروجی ZIP", fontSize = 11.sp)
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                validationReport = WorkspaceValidator().validate(currentProject, files)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null)
                            Spacer(Modifier.width(7.dp))
                            Text("بررسی ساختار پروژه")
                        }
                        validationReport?.let { report ->
                            ValidationReportCard(report)
                        }
                    }
                }
            }

            if (selectedFile != null) {
                item {
                    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Code, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(7.dp))
                                Text(selectedFile.path, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                Icon(
                                    Icons.Default.History,
                                    contentDescription = "نسخه‌های قبلی",
                                    modifier = Modifier.clickable {
                                        history = store.history(currentProject.id, selectedFile.path)
                                        historyOpen = true
                                    }.padding(5.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            OutlinedTextField(
                                value = editorContent,
                                onValueChange = { editorContent = it },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 8,
                                maxLines = 16,
                                label = { Text("محتوای فایل") }
                            )
                            Button(
                                onClick = {
                                    try {
                                        store.saveFile(currentProject.id, selectedFile.path, editorContent)
                                        refreshProjects()
                                        localMessage = "فایل ذخیره شد؛ نسخه قبلی در تاریخچه نگهداری شد."
                                        localError = false
                                    } catch (error: Exception) {
                                        localMessage = error.message ?: "ذخیره فایل ناموفق بود."
                                        localError = true
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Save, contentDescription = null)
                                Spacer(Modifier.width(7.dp))
                                Text("ذخیره نسخه جدید")
                            }
                        }
                    }
                }
            }

            item {
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Code, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("ساخت و توسعه با دستیار", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            "درخواست را شرح بده. یک مدل رایگان OpenRouter پیشنهاد تغییر فایل‌ها را آماده می‌کند؛ پیش از اعمال، می‌توانی جزئیات و ریسک هر تغییر را بازبینی کنی.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 18.sp
                        )
                        OutlinedTextField(
                            value = buildRequest,
                            onValueChange = { buildRequest = it },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 3,
                            maxLines = 6,
                            label = { Text("چه چیزی باید ساخته یا اصلاح شود؟") }
                        )
                        Button(
                            onClick = { onBuild(currentProject, buildRequest.trim()) },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = canBuild && !isBuilding && buildRequest.isNotBlank()
                        ) {
                            if (isBuilding) {
                                CircularProgressIndicator(Modifier.size(17.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("دستیار در حال بررسی پروژه است...")
                            } else {
                                Icon(Icons.Default.Code, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("تحلیل و تولید تغییرات")
                            }
                        }
                        if (!canBuild) {
                            Text(
                                "برای ساخت پیشنهاد، کلید OpenRouter را در تنظیمات ثبت کن و یک مدل رایگان انتخاب کن.",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (buildMessage.isNotBlank()) {
                            Text(
                                buildMessage,
                                fontSize = 11.sp,
                                color = if (buildError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                                lineHeight = 18.sp
                            )
                        }
                        if (localMessage.isNotBlank()) {
                            Text(
                                localMessage,
                                fontSize = 11.sp,
                                color = if (localError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }

            if (batchToReview != null) {
                item {
                    ChangeReviewCard(
                        batch = batchToReview,
                        onApprove = { onApprove(batchToReview.id) },
                        onReject = { onReject(batchToReview.id) }
                    )
                }
            }

            item {
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Code, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text("اعتبارسنجی واقعی در GitHub", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text("انتشار روی شاخه جدا و ساخت Pull Request", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Text(
                            "فایل‌های غیرحساس پروژه در یک شاخه جدید منتشر می‌شوند. اگر مخزن workflow داشته باشد، نتیجه build/test از GitHub Actions دریافت می‌شود؛ شاخه اصلی خودکار تغییر نمی‌کند.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 18.sp
                        )
                        Button(
                            onClick = { onPublishToGitHub(currentProject) },
                            enabled = githubConnected && githubRepository.isNotBlank() && !remotePublishing && files.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (remotePublishing) {
                                CircularProgressIndicator(Modifier.size(17.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("در حال انتشار و اجرای CI...")
                            } else {
                                Icon(Icons.Default.RocketLaunch, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("انتشار شاخه و اجرای CI")
                            }
                        }
                        if (!githubConnected) {
                            Text(
                                "برای استفاده، GitHub را در تنظیمات متصل کن و دسترسی مخزن مقصد را بده.",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else if (githubRepository.isBlank()) {
                            Text(
                                "نام مخزن مقصد را در تنظیمات با قالب owner/repository وارد کن.",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Text("مخزن مقصد: $githubRepository", fontSize = 10.sp, color = MaterialTheme.colorScheme.secondary)
                        }
                        remotePublication?.let { publication ->
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                            Text(
                                "Pull Request #${publication.pullRequestNumber} · ${publication.branch}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            TextButton(
                                onClick = { onOpenRemoteLink(publication.pullRequestUrl) },
                                modifier = Modifier.align(Alignment.End)
                            ) { Text("باز کردن Pull Request") }
                        }
                        remoteCheckResult?.let { result ->
                            val tint = when (result.state) {
                                GitHubCheckState.PASSED -> MaterialTheme.colorScheme.secondary
                                GitHubCheckState.FAILED -> MaterialTheme.colorScheme.error
                                GitHubCheckState.NO_WORKFLOW, GitHubCheckState.TIMED_OUT -> MaterialTheme.colorScheme.primary
                            }
                            Text(result.message, fontSize = 11.sp, color = tint, lineHeight = 18.sp)
                            result.runUrl?.let { url ->
                                TextButton(
                                    onClick = { onOpenRemoteLink(url) },
                                    modifier = Modifier.align(Alignment.End)
                                ) { Text("مشاهده نتیجه GitHub Actions") }
                            }
                            if (result.state == GitHubCheckState.FAILED) {
                                Text(
                                    result.failureLog.take(2_500).ifBlank { "لاگ متنی قابل استخراج نبود؛ گزارش کامل را در GitHub ببین." },
                                    fontSize = 9.sp,
                                    lineHeight = 14.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 12,
                                    overflow = TextOverflow.Ellipsis
                                )
                                OutlinedButton(
                                    onClick = { onRequestRemoteFix(currentProject) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("درخواست تحلیل خطای CI از دستیار")
                                }
                            }
                        }
                    }
                }
            }
        } else {
            item {
                Text(
                    "برای شروع، یک پروژه بساز. هر پروژه فایل‌ها و تاریخچه مستقل خود را دارد.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp
                )
            }
        }

        item {
            Surface(shape = RoundedCornerShape(15.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.width(9.dp))
                    Text(
                        "فایل‌ها در پوشه خصوصی برنامه و فعلاً فقط روی همین دستگاه ذخیره می‌شوند؛ هنوز به گیت یا فضای ابری همگام نشده‌اند.",
                        fontSize = 10.sp,
                        lineHeight = 17.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (newProjectOpen) {
        AlertDialog(
            onDismissRequest = { newProjectOpen = false },
            title = { Text("ساخت پروژه جدید") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    OutlinedTextField(
                        value = projectName,
                        onValueChange = { projectName = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("نام پروژه") }
                    )
                    OutlinedTextField(
                        value = projectDescription,
                        onValueChange = { projectDescription = it },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        label = { Text("توضیحات کوتاه") }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    try {
                        val project = store.createProject(projectName, projectDescription)
                        selectedProjectId = project.id
                        selectedPath = ""
                        editorContent = ""
                        projectName = ""
                        projectDescription = ""
                        newProjectOpen = false
                        refreshProjects()
                        localMessage = "پروژه ساخته شد."
                        localError = false
                    } catch (error: Exception) {
                        localMessage = error.message ?: "ساخت پروژه ناموفق بود."
                        localError = true
                    }
                }) { Text("ساخت") }
            },
            dismissButton = { TextButton(onClick = { newProjectOpen = false }) { Text("انصراف") } }
        )
    }

    if (newFileOpen && currentProject != null) {
        AlertDialog(
            onDismissRequest = { newFileOpen = false },
            title = { Text("ساخت فایل") },
            text = {
                OutlinedTextField(
                    value = newFilePath,
                    onValueChange = { newFilePath = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("مسیر نسبی فایل") },
                    placeholder = { Text("src/Main.kt یا README.md") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    try {
                        val file = store.saveFile(currentProject.id, newFilePath, "")
                        refreshProjects()
                        selectedPath = file.path
                        editorContent = ""
                        newFilePath = ""
                        newFileOpen = false
                        localMessage = "فایل جدید ساخته شد."
                        localError = false
                    } catch (error: Exception) {
                        localMessage = error.message ?: "ساخت فایل ناموفق بود."
                        localError = true
                    }
                }) { Text("ساخت فایل") }
            },
            dismissButton = { TextButton(onClick = { newFileOpen = false }) { Text("انصراف") } }
        )
    }

    if (historyOpen && selectedFile != null && currentProject != null) {
        AlertDialog(
            onDismissRequest = { historyOpen = false },
            title = { Text("نسخه‌های قبلی فایل") },
            text = {
                if (history.isEmpty()) {
                    Text("هنوز نسخه پشتیبانی برای این فایل ثبت نشده است.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        history.take(8).forEach { revision ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("نسخه ${revision.version}", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                    Text(
                                        java.text.DateFormat.getDateTimeInstance().format(java.util.Date(revision.savedAt)),
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(onClick = {
                                    try {
                                        val restored = store.restoreRevision(currentProject.id, revision)
                                        refreshProjects()
                                        selectedPath = restored.path
                                        editorContent = restored.content
                                        historyOpen = false
                                        localMessage = "نسخه قبلی بازیابی شد."
                                        localError = false
                                    } catch (error: Exception) {
                                        localMessage = error.message ?: "بازیابی نسخه ناموفق بود."
                                        localError = true
                                    }
                                }) { Text("بازیابی") }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { historyOpen = false }) { Text("بستن") } }
        )
    }
}

@Composable
private fun ValidationReportCard(report: WorkspaceValidationReport) {
    val tint = when {
        report.errorCount > 0 -> MaterialTheme.colorScheme.error
        report.warningCount > 0 -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.secondary
    }
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = tint)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text("گزارش بررسی ایستا", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(
                        "${report.projectType} · ${report.checkedFiles} فایل · ${"%.1f".format(report.totalBytes / (1024.0 * 1024.0))} MB",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("خطا: ${report.errorCount}", fontSize = 10.sp, color = MaterialTheme.colorScheme.error)
                Text("هشدار: ${report.warningCount}", fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
            }
            report.items.forEach { item ->
                val color = when (item.severity) {
                    ValidationSeverity.ERROR -> MaterialTheme.colorScheme.error
                    ValidationSeverity.WARNING -> MaterialTheme.colorScheme.primary
                    ValidationSeverity.INFO -> MaterialTheme.colorScheme.secondary
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            when (item.severity) {
                                ValidationSeverity.ERROR -> "خطا"
                                ValidationSeverity.WARNING -> "هشدار"
                                ValidationSeverity.INFO -> "اطلاع"
                            },
                            fontSize = 9.sp,
                            color = color,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(item.title, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Text(item.detail, fontSize = 10.sp, lineHeight = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    item.path?.let { Text(it, fontSize = 9.sp, color = color) }
                }
            }
        }
    }
}

@Composable
private fun ChangeReviewCard(
    batch: ChangeBatch,
    onApprove: () -> Unit,
    onReject: () -> Unit
) {
    val blocked = batch.status == ChangeBatchStatus.BLOCKED ||
        WorkspacePolicy.containsBlockedChange(batch.changes)
    val needsApproval = WorkspacePolicy.requiresApproval(batch.changes)
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (blocked) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surface
        )
    ) {
        Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (blocked) Icons.Default.WarningAmber else Icons.Default.Archive,
                    contentDescription = null,
                    tint = if (blocked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(batch.title, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(
                        when {
                            blocked -> "مسدود به‌دلیل مسیر محرمانه"
                            needsApproval -> "نیازمند تأیید تغییر مهم"
                            else -> "آماده اعمال"
                        },
                        fontSize = 10.sp,
                        color = if (blocked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                    )
                }
            }
            Text(batch.summary, fontSize = 11.sp, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            batch.changes.forEach { change ->
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(change.path, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text(riskLabel(change.risk), fontSize = 9.sp, color = riskColor(change.risk))
                    }
                    Text(
                        operationLabel(change) + " · " + change.summary,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 16.sp
                    )
                }
            }
            if (blocked) {
                Text(
                    "تغییر فایل محرمانه یا کلید امنیتی به‌صورت خودکار مسدود می‌شود؛ برای ادامه صف، این بسته را رد کن و فایل را دستی مدیریت کن.",
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 10.sp,
                    lineHeight = 17.sp
                )
                OutlinedButton(onClick = onReject, modifier = Modifier.fillMaxWidth()) {
                    Text("رد این بسته و ادامه بررسی")
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onApprove, modifier = Modifier.weight(1f)) {
                        Text(if (needsApproval) "تأیید و اعمال" else "اعمال تغییرات")
                    }
                    OutlinedButton(onClick = onReject, modifier = Modifier.weight(1f)) { Text("رد پیشنهاد") }
                }
            }
            Text(
                "پیش از اعمال، نسخه قبلی فایل‌های تغییرکرده نگهداری می‌شود.",
                fontSize = 9.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun operationLabel(change: ProposedFileChange): String = when (change.operation.name) {
    "CREATE" -> "ایجاد"
    "UPDATE" -> "ویرایش"
    "DELETE" -> "حذف"
    else -> "تغییر"
}

private fun riskLabel(risk: ReviewRisk): String = when (risk) {
    ReviewRisk.LOW -> "کم‌ریسک"
    ReviewRisk.MEDIUM -> "متوسط"
    ReviewRisk.HIGH -> "مهم"
    ReviewRisk.CRITICAL -> "مسدود"
}

@Composable
private fun riskColor(risk: ReviewRisk) = when (risk) {
    ReviewRisk.LOW -> MaterialTheme.colorScheme.secondary
    ReviewRisk.MEDIUM -> MaterialTheme.colorScheme.primary
    ReviewRisk.HIGH, ReviewRisk.CRITICAL -> MaterialTheme.colorScheme.error
}
