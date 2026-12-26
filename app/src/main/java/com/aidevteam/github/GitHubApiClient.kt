package com.aidevteam.github

import com.aidevteam.workspace.WorkspaceFile
import com.aidevteam.workspace.WorkspacePolicy
import com.aidevteam.workspace.WorkspaceProject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

data class GitHubUser(val login: String, val name: String? = null)
data class GitHubDeviceAuthorization(
    val deviceCode: String,
    val userCode: String,
    val verificationUri: String,
    val intervalSeconds: Long,
    val expiresInSeconds: Long
)
data class GitHubRepositoryInfo(
    val fullName: String,
    val defaultBranch: String,
    val isPrivate: Boolean,
    val canPush: Boolean
)
data class GitHubPublication(
    val repository: String,
    val branch: String,
    val commitSha: String,
    val pullRequestNumber: Int,
    val pullRequestUrl: String
)

enum class GitHubCheckState { PASSED, FAILED, NO_WORKFLOW, TIMED_OUT }

data class GitHubCheckResult(
    val state: GitHubCheckState,
    val message: String,
    val runUrl: String? = null,
    val failureLog: String = ""
)

/**
 * Optional GitHub integration.
 *
 * It publishes only to a new feature branch, opens a pull request and never
 * merges it. Project source is not uploaded until the user explicitly starts
 * the remote validation action in the UI.
 */
class GitHubApiClient {
    private val http = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(90, TimeUnit.SECONDS)
        .callTimeout(120, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    suspend fun dispatchAutonomousRun(
        token: String,
        targetRepository: String,
        task: String
    ): Unit = withContext(Dispatchers.IO) {
        val target = targetRepository.trim()
        if (target.isNotBlank()) normalizeRepositoryName(target)
        val inputs = JSONObject()
            .put("target_repository", target)
            .put("task", task.trim().take(3000))
        val body = JSONObject().put("ref", "main").put("inputs", inputs)
        val request = authorizedRequest(
            token,
            "$API_ROOT/repos/Abolfazlsoltan/AI-DevTeam/actions/workflows/autonomous-development.yml/dispatches"
        ).post(body.toString().toRequestBody(JSON_MEDIA)).build()
        http.newCall(request).execute().use { response ->
            if (response.code != 204) {
                val detail = response.body?.string().orEmpty().take(700)
                throw IOException(
                    "اجرای خودکار GitHub آغاز نشد (HTTP ${response.code}). " +
                        detail.ifBlank { "مجوز Actions: write و دسترسی workflow را بررسی کن." }
                )
            }
        }
    }

    suspend fun beginDeviceAuthorization(clientId: String): GitHubDeviceAuthorization = withContext(Dispatchers.IO) {
        require(clientId.isNotBlank()) { "اتصال GitHub برای این نسخه فعال نشده است." }
        val body = FormBody.Builder()
            .add("client_id", clientId.trim())
            .add("scope", "repo workflow")
            .build()
        val request = Request.Builder()
            .url("https://github.com/login/device/code")
            .post(body)
            .header("Accept", "application/json")
            .header("User-Agent", USER_AGENT)
            .build()
        val json = executeOAuthJson(request)
        GitHubDeviceAuthorization(
            deviceCode = json.getString("device_code"),
            userCode = json.getString("user_code"),
            verificationUri = json.optString("verification_uri", "https://github.com/login/device"),
            intervalSeconds = json.optLong("interval", 5L).coerceAtLeast(2L),
            expiresInSeconds = json.optLong("expires_in", 900L).coerceAtLeast(60L)
        )
    }

    suspend fun waitForDeviceToken(clientId: String, authorization: GitHubDeviceAuthorization): String {
        val deadline = System.currentTimeMillis() + authorization.expiresInSeconds * 1_000L
        var interval = authorization.intervalSeconds
        while (System.currentTimeMillis() < deadline) {
            delay(interval * 1_000L)
            val body = FormBody.Builder()
                .add("client_id", clientId.trim())
                .add("device_code", authorization.deviceCode)
                .add("grant_type", "urn:ietf:params:oauth:grant-type:device_code")
                .build()
            val request = Request.Builder()
                .url("https://github.com/login/oauth/access_token")
                .post(body)
                .header("Accept", "application/json")
                .header("User-Agent", USER_AGENT)
                .build()
            val response = withContext(Dispatchers.IO) {
                http.newCall(request).execute().use { result ->
                    Triple(result.code, result.isSuccessful, result.body?.string().orEmpty())
                }
            }
            val json = runCatching { JSONObject(response.third) }.getOrNull()
            if (response.second && json?.optString("access_token").orEmpty().isNotBlank()) {
                return json!!.getString("access_token")
            }
            when (json?.optString("error").orEmpty()) {
                "authorization_pending" -> Unit
                "slow_down" -> interval += 5L
                "access_denied" -> throw IOException("درخواست اتصال GitHub رد شد.")
                "expired_token" -> throw IOException("کد اتصال GitHub منقضی شد؛ دوباره تلاش کن.")
                else -> {
                    val description = json?.optString("error_description").orEmpty()
                    if (!response.second) {
                        throw IOException(description.ifBlank { "اتصال GitHub ناموفق بود (HTTP ${response.first})." })
                    }
                }
            }
        }
        throw IOException("زمان مجاز اتصال GitHub تمام شد؛ دوباره تلاش کن.")
    }

    private fun executeOAuthJson(request: Request): JSONObject {
        http.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            val json = runCatching { JSONObject(text) }.getOrNull()
            if (!response.isSuccessful || json == null || json.has("error")) {
                val detail = json?.optString("error_description")
                    ?.takeIf { it.isNotBlank() }
                    ?: json?.optString("error")?.takeIf { it.isNotBlank() }
                    ?: "HTTP ${response.code}"
                throw IOException("GitHub OAuth: $detail")
            }
            return json
        }
    }

    suspend fun whoAmI(token: String): GitHubUser = withContext(Dispatchers.IO) {
        val json = executeJson(
            token,
            Request.Builder().url("$API_ROOT/user").get().build()
        )
        GitHubUser(
            login = json.optString("login").ifBlank { throw IOException("پاسخ GitHub نام کاربری ندارد.") },
            name = json.optString("name").takeIf { it.isNotBlank() }
        )
    }

    suspend fun getRepository(token: String, fullName: String): GitHubRepositoryInfo =
        withContext(Dispatchers.IO) {
            val repo = normalizeRepositoryName(fullName)
            val json = executeJson(
                token,
                Request.Builder().url("$API_ROOT/repos/$repo").get().build()
            )
            val permissions = json.optJSONObject("permissions")
            // Some token scopes omit the permissions object. Treat missing as unknown
            // and let the write API return the authoritative 403/permission error.
            val canPush = permissions?.let { !it.has("push") || it.optBoolean("push", false) } ?: true
            GitHubRepositoryInfo(
                fullName = json.optString("full_name", repo),
                defaultBranch = json.optString("default_branch").ifBlank {
                    throw IOException("شاخه پیش‌فرض مخزن GitHub مشخص نیست.")
                },
                isPrivate = json.optBoolean("private", false),
                canPush = canPush
            )
        }

    suspend fun publishWorkspace(
        token: String,
        repository: String,
        project: WorkspaceProject,
        files: List<WorkspaceFile>,
        deletedPaths: List<String> = emptyList(),
        title: String,
        summary: String,
        onStatus: (String) -> Unit = {}
    ): GitHubPublication = withContext(Dispatchers.IO) {
        val fullName = normalizeRepositoryName(repository)
        require(files.size <= WorkspacePolicy.MAX_FILES_PER_PROJECT) {
            "تعداد فایل‌های پروژه بیش از سقف مجاز است."
        }
        require(WorkspacePolicy.calculateProjectBytes(files) <= WorkspacePolicy.MAX_PROJECT_BYTES) {
            "حجم پروژه بیش از سقف مجاز است."
        }

        val safeFiles = files.filterNot { WorkspacePolicy.isSensitivePath(it.path) }
        safeFiles.forEach { file ->
            WorkspacePolicy.validatePath(file.path)
            require(file.content.toByteArray(Charsets.UTF_8).size <= WorkspacePolicy.MAX_FILE_BYTES)
        }
        val safeFilePaths = safeFiles.mapTo(mutableSetOf()) { it.path }
        val safeDeletedPaths = deletedPaths
            .map(WorkspacePolicy::validatePath)
            .filterNot { it in safeFilePaths || WorkspacePolicy.isSensitivePath(it) }
            .distinct()
        require(safeFiles.isNotEmpty() || safeDeletedPaths.isNotEmpty()) {
            "هیچ فایل قابل انتشار یا حذف ثبت‌شده‌ای باقی نمانده است."
        }
        require(safeDeletedPaths.size <= WorkspacePolicy.MAX_FILES_PER_PROJECT) {
            "تعداد فایل‌های حذف‌شده برای همگام‌سازی بیش از سقف مجاز است."
        }

        onStatus("در حال بررسی دسترسی مخزن GitHub...")
        val repositoryInfo = getRepositoryBlocking(token, fullName)
        if (!repositoryInfo.canPush) {
            throw IOException("توکن GitHub اجازه نوشتن در ${repositoryInfo.fullName} را ندارد.")
        }

        onStatus("در حال دریافت شاخه پایه و ساخت snapshot فایل‌ها...")
        val baseRef = executeJson(
            token,
            Request.Builder()
                .url("$API_ROOT/repos/$fullName/git/ref/heads/${pathSegment(repositoryInfo.defaultBranch)}")
                .get().build()
        )
        val parentSha = baseRef.optJSONObject("object")?.optString("sha")
            ?.takeIf { it.isNotBlank() } ?: throw IOException("شناسه commit شاخه پایه دریافت نشد.")

        val parentCommit = executeJson(
            token,
            Request.Builder()
                .url("$API_ROOT/repos/$fullName/git/commits/$parentSha")
                .get().build()
        )
        val baseTreeSha = parentCommit.optJSONObject("tree")?.optString("sha")
            ?.takeIf { it.isNotBlank() } ?: throw IOException("درخت فایل شاخه پایه دریافت نشد.")

        onStatus("در حال بارگذاری ${safeFiles.size} فایل و حذف ${safeDeletedPaths.size} فایل حذف‌شده در GitHub...")
        val semaphore = Semaphore(3)
        val blobs = coroutineScope {
            safeFiles.map { file ->
                async {
                    semaphore.withPermit {
                        createBlob(token, fullName, file)
                    }
                }
            }.awaitAll()
        }

        val treeEntries = JSONArray()
        blobs.forEach { blob ->
            treeEntries.put(
                JSONObject()
                    .put("path", blob.first)
                    .put("mode", "100644")
                    .put("type", "blob")
                    .put("sha", blob.second)
            )
        }
        // A null SHA is GitHub's explicit tree-entry deletion marker. Only paths
        // recorded as local deletions are sent; unrelated remote files are untouched.
        safeDeletedPaths.forEach { path ->
            treeEntries.put(
                JSONObject()
                    .put("path", path)
                    .put("mode", "100644")
                    .put("type", "blob")
                    .put("sha", JSONObject.NULL)
            )
        }
        val treeBody = JSONObject()
            .put("base_tree", baseTreeSha)
            .put("tree", treeEntries)
        val tree = executeJson(
            token,
            Request.Builder()
                .url("$API_ROOT/repos/$fullName/git/trees")
                .post(treeBody.toString().toRequestBody(JSON_MEDIA))
                .build()
        )
        val newTreeSha = tree.optString("sha").takeIf { it.isNotBlank() }
            ?: throw IOException("ساخت درخت جدید GitHub ناموفق بود.")

        val commitBody = JSONObject()
            .put("message", "[AI DevTeam] " + title.trim().take(120))
            .put("tree", newTreeSha)
            .put("parents", JSONArray().put(parentSha))
        val commit = executeJson(
            token,
            Request.Builder()
                .url("$API_ROOT/repos/$fullName/git/commits")
                .post(commitBody.toString().toRequestBody(JSON_MEDIA))
                .build()
        )
        val commitSha = commit.optString("sha").takeIf { it.isNotBlank() }
            ?: throw IOException("ثبت commit روی شاخه آزمایشی ناموفق بود.")

        val branch = "ai-devteam/${project.id.take(8)}-${System.currentTimeMillis()}"
        val refBody = JSONObject()
            .put("ref", "refs/heads/$branch")
            .put("sha", commitSha)
        executeJson(
            token,
            Request.Builder()
                .url("$API_ROOT/repos/$fullName/git/refs")
                .post(refBody.toString().toRequestBody(JSON_MEDIA))
                .build()
        )

        onStatus("در حال باز کردن Pull Request؛ شاخه اصلی تغییر نمی‌کند...")
        val prBody = JSONObject()
            .put("title", "[AI DevTeam] " + title.trim().take(120))
            .put("head", branch)
            .put("base", repositoryInfo.defaultBranch)
            .put(
                "body",
                buildString {
                    append("## AI DevTeam remote validation\n\n")
                    append(summary.trim().take(3000))
                    append("\n\n")
                    append("- Project: ").append(project.name).append("\n")
                    append("- Files published: ").append(safeFiles.size).append("\n")
                    append("- Deleted files synchronized: ").append(safeDeletedPaths.size).append("\n")
                    append("- Sensitive files excluded: ").append(files.size - safeFiles.size).append("\n")
                    append("- Commit: ").append(commitSha).append("\n\n")
                    append("This pull request was created by AI DevTeam for review. ")
                    append("It has not been merged automatically.")
                }
            )
        val pr = executeJson(
            token,
            Request.Builder()
                .url("$API_ROOT/repos/$fullName/pulls")
                .post(prBody.toString().toRequestBody(JSON_MEDIA))
                .build()
        )
        val prUrl = pr.optString("html_url").takeIf { it.isNotBlank() }
            ?: throw IOException("Pull Request ساخته شد اما لینک آن دریافت نشد.")
        val prNumber = pr.optInt("number")
        GitHubPublication(fullName, branch, commitSha, prNumber, prUrl)
    }

    suspend fun waitForChecks(
        token: String,
        publication: GitHubPublication,
        timeoutSeconds: Long = 300L,
        onStatus: (String) -> Unit = {}
    ): GitHubCheckResult = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        var sawRun = false
        var latestRunUrl: String? = null

        while ((System.currentTimeMillis() - start) < timeoutSeconds * 1000L) {
            currentCoroutineContext().ensureActive()
            val runsJson = try {
                executeJson(
                    token,
                    Request.Builder()
                        .url("$API_ROOT/repos/${publication.repository}/actions/runs?head_sha=${publication.commitSha}&per_page=10")
                        .get().build()
                )
            } catch (error: Exception) {
                val detail = error.message.orEmpty()
                if (detail.contains("403") || detail.contains("Resource not accessible") ||
                    detail.contains("Insufficient")) {
                    return@withContext GitHubCheckResult(
                        GitHubCheckState.NO_WORKFLOW,
                        "توکن به Actions دسترسی خواندن ندارد؛ مجوز Actions: Read-only را به Fine-grained token اضافه کن.",
                        null
                    )
                }
                onStatus("دریافت وضعیت GitHub Actions ناموفق بود؛ دوباره تلاش می‌شود.")
                delay(5_000L)
                continue
            }

            val runs = runsJson.optJSONArray("workflow_runs") ?: JSONArray()
            val latest = (0 until runs.length())
                .mapNotNull { runs.optJSONObject(it) }
                .maxByOrNull { it.optLong("run_number") }

            if (latest == null) {
                if (!sawRun && (System.currentTimeMillis() - start) > 45_000L) {
                    return@withContext GitHubCheckResult(
                        GitHubCheckState.NO_WORKFLOW,
                        "هیچ GitHub Actionsای برای این commit اجرا نشد. مخزن به workflow قابل اجرا نیاز دارد.",
                        null
                    )
                }
                onStatus("منتظر شروع workflow مربوط به Pull Request هستیم...")
                delay(5_000L)
                continue
            }

            sawRun = true
            latestRunUrl = latest.optString("html_url").takeIf { it.isNotBlank() }
            val status = latest.optString("status")
            val conclusion = latest.optString("conclusion")
            when {
                status != "completed" -> {
                    onStatus("GitHub Actions در حال اجراست: $status")
                    delay(5_000L)
                }
                conclusion == "success" -> {
                    return@withContext GitHubCheckResult(
                        GitHubCheckState.PASSED,
                        "تمام workflowهای گزارش‌شده برای commit با موفقیت پایان یافتند.",
                        latestRunUrl ?: publication.pullRequestUrl
                    )
                }
                conclusion == "failure" || conclusion == "cancelled" || conclusion == "timed_out" -> {
                    onStatus("GitHub Actions ناموفق شد؛ در حال دریافت لاگ خطا...")
                    val log = runCatching {
                        collectFailureLogs(token, publication.repository, latest.optLong("id"))
                    }.getOrElse { "دریافت لاگ شکست ناموفق بود: ${it.message}" }
                    return@withContext GitHubCheckResult(
                        GitHubCheckState.FAILED,
                        "GitHub Actions با نتیجه ${conclusion} پایان یافت.",
                        latestRunUrl ?: publication.pullRequestUrl,
                        log
                    )
                }
                else -> {
                    return@withContext GitHubCheckResult(
                        GitHubCheckState.FAILED,
                        "نتیجه workflow: ${conclusion.ifBlank { status }}",
                        latestRunUrl ?: publication.pullRequestUrl
                    )
                }
            }
        }

        GitHubCheckResult(
            GitHubCheckState.TIMED_OUT,
            "زمان انتظار برای GitHub Actions تمام شد؛ workflow ممکن است هنوز در صف یا در حال اجرا باشد.",
            latestRunUrl
        )
    }

    private suspend fun collectFailureLogs(token: String, repository: String, runId: Long): String =
        withContext(Dispatchers.IO) {
            val jobsJson = executeJson(
                token,
                Request.Builder()
                    .url("$API_ROOT/repos/$repository/actions/runs/$runId/jobs?per_page=50")
                    .get().build()
            )
            val jobs = jobsJson.optJSONArray("jobs") ?: JSONArray()
            val failedJobs = (0 until jobs.length())
                .mapNotNull { jobs.optJSONObject(it) }
                .filter { it.optString("conclusion") == "failure" }
                .take(5)

            if (failedJobs.isEmpty()) return@withContext "جزئیات job ناموفق از GitHub دریافت نشد."
            val output = StringBuilder()
            for (job in failedJobs) {
                if (output.length >= MAX_LOG_CHARS) break
                val jobId = job.optLong("id")
                output.append("\n### ").append(job.optString("name")).append("\n")
                val logText = fetchJobLog(token, repository, jobId)
                output.append(logText.take((MAX_LOG_CHARS - output.length).coerceAtLeast(0)))
            }
            output.toString().take(MAX_LOG_CHARS)
        }

    private fun fetchJobLog(token: String, repository: String, jobId: Long): String {
        val request = authorizedRequest(
            token,
            "$API_ROOT/repos/$repository/actions/jobs/$jobId/logs"
        ).get().build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return "دریافت لاگ job ناموفق بود (HTTP ${response.code})."
            val body = response.body ?: return "محتوای لاگ خالی بود."
            val output = StringBuilder()
            // Stream the archive directly: job logs can be large and should not be
            // materialized as one ByteArray on a phone with limited RAM.
            ZipInputStream(body.byteStream()).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (!entry.isDirectory && output.length < MAX_LOG_CHARS) {
                        val buffer = ByteArray(8 * 1024)
                        var readTotal = 0
                        while (true) {
                            val count = zip.read(buffer)
                            if (count < 0) break
                            readTotal += count
                            if (readTotal > MAX_JOB_LOG_BYTES) break
                            output.append(String(buffer, 0, count, Charsets.UTF_8))
                            if (output.length >= MAX_LOG_CHARS) break
                        }
                    }
                    zip.closeEntry()
                    if (output.length >= MAX_LOG_CHARS) break
                }
            }
            val lines = output.lines()
            val important = lines.filter { line ->
                val lower = line.lowercase()
                listOf(
                    "error", "failed", "exception", "could not", "unresolved",
                    "e:", "w:", "failure:", "what went wrong"
                ).any { keyword -> lower.contains(keyword) }
            }
            return (if (important.isNotEmpty()) important.joinToString("\n") else output.toString())
                .take(MAX_LOG_CHARS)
                .ifBlank { "لاگ متنی قابل استخراج پیدا نشد." }
        }
    }

    private fun createBlob(token: String, repository: String, file: WorkspaceFile): Pair<String, String> {
        val body = JSONObject()
            .put("content", file.content)
            .put("encoding", "utf-8")
        val response = executeJson(
            token,
            Request.Builder()
                .url("$API_ROOT/repos/$repository/git/blobs")
                .post(body.toString().toRequestBody(JSON_MEDIA))
                .build()
        )
        val sha = response.optString("sha").takeIf { it.isNotBlank() }
            ?: throw IOException("ساخت blob برای فایل ${file.path} ناموفق بود.")
        return file.path to sha
    }

    private fun getRepositoryBlocking(token: String, repository: String): GitHubRepositoryInfo {
        val json = executeJson(
            token,
            Request.Builder().url("$API_ROOT/repos/$repository").get().build()
        )
        val permissions = json.optJSONObject("permissions")
        return GitHubRepositoryInfo(
            fullName = json.optString("full_name", repository),
            defaultBranch = json.optString("default_branch").ifBlank {
                throw IOException("شاخه پیش‌فرض مخزن مشخص نیست.")
            },
            isPrivate = json.optBoolean("private", false),
            canPush = permissions?.let { !it.has("push") || it.optBoolean("push", false) } ?: true
        )
    }

    private fun executeJson(token: String, request: Request): JSONObject {
        val authorized = request.newBuilder()
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", API_VERSION)
            .header("User-Agent", USER_AGENT)
            .build()
        http.newCall(authorized).execute().use { response ->
            val text = response.body?.string().orEmpty()
            val json = runCatching { JSONObject(text) }.getOrNull()
            if (!response.isSuccessful) {
                val detail = json?.optString("message")?.takeIf { it.isNotBlank() }
                    ?: "HTTP ${response.code}"
                throw IOException("GitHub: $detail")
            }
            return json ?: throw IOException("پاسخ GitHub JSON معتبر نیست.")
        }
    }

    private fun authorizedRequest(token: String, url: String): Request.Builder =
        Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", API_VERSION)
            .header("User-Agent", USER_AGENT)

    private fun normalizeRepositoryName(value: String): String {
        val normalized = value.trim().removePrefix("https://github.com/").trimEnd('/')
        val parts = normalized.split('/')
        require(
            parts.size == 2 &&
                parts.all { part -> part.matches(Regex("^[A-Za-z0-9_.-]{1,100}$")) } &&
                parts.none { it == "." || it == ".." }
        ) {
            "نام مخزن باید به شکل owner/repository معتبر باشد."
        }
        return parts.joinToString("/")
    }

    private fun pathSegment(value: String): String =
        java.net.URLEncoder.encode(value, Charsets.UTF_8.name()).replace("+", "%20")

    private companion object {
        const val API_ROOT = "https://api.github.com"
        const val API_VERSION = "2022-11-28"
        const val USER_AGENT = "AI-DevTeam-Android"
        const val MAX_LOG_CHARS = 24_000
        const val MAX_JOB_LOG_BYTES = 2 * 1024 * 1024
        val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    }
}
