package com.aidevteam.workspace

import com.aidevteam.data.HuggingFaceClient
import com.aidevteam.data.OpenRouterClient
import com.aidevteam.domain.SpecialistRegistry
import org.json.JSONObject
import com.aidevteam.offline.LocalModelRuntime
import com.aidevteam.domain.ModelProviderGateway
import java.io.IOException

data class WorkspaceBuildResult(
    val batch: ChangeBatch,
    val modelId: String,
    val rawResponse: String
)

/**
 * Converts a user request into a reviewable full-file change proposal.
 * The model never receives a write capability; all writes go through WorkspaceStore.
 */
class WorkspaceBuildService(
    client: HuggingFaceClient,
    private val store: WorkspaceStore,
    private val localRuntime: LocalModelRuntime? = null,
    private val gateway: ModelProviderGateway = ModelProviderGateway(
        huggingFace = client,
        openRouter = OpenRouterClient(),
        localRuntime = localRuntime
    )
) {
    suspend fun proposeChanges(
        projectId: String,
        request: String,
        token: String,
        modelId: String,
        openRouterToken: String = "",
        modelPool: List<String> = listOf(modelId),
        specialistReport: String = "",
        onStatus: (String) -> Unit = {}
    ): WorkspaceBuildResult {
        require(request.isNotBlank()) { "درخواست ساخت خالی است." }
        require(modelId.isNotBlank()) { "مدل برنامه‌نویس انتخاب نشده است." }

        val project = store.listProjects().firstOrNull { it.id == projectId }
            ?: throw IllegalArgumentException("پروژه فضای کاری پیدا نشد.")
        val files = store.listFiles(projectId)
        require(files.size <= WorkspacePolicy.MAX_FILES_PER_PROJECT)

        onStatus("در حال آماده‌سازی فایل‌های فعلی پروژه...")
        val sensitiveFilesExcluded = files.count { WorkspacePolicy.isSensitivePath(it.path) }
        val safeFiles = files.filterNot { WorkspacePolicy.isSensitivePath(it.path) }
        val workspaceContext = safeFiles
            .sortedBy { it.path }
            .take(35)
            .joinToString("\n\n") { file ->
                val safeContent = file.content.take(MAX_CONTEXT_CHARS_PER_FILE)
                "===== FILE: ${file.path} (version ${file.version}) =====\n" +
                    safeContent +
                    if (safeContent.length < file.content.length) "\n[content truncated for context]" else ""
            }
            .ifBlank { "(پروژه هنوز فایلی ندارد.)" }

        val role = SpecialistRegistry.byId("developer")
        val systemPrompt = role?.systemPrompt ?: "تو مهندس ارشد نرم‌افزار هستی."
        val userPrompt = """
            نام پروژه:
            ${project.name}

            توضیحات پروژه:
            ${project.description.ifBlank { "ثبت نشده" }}

            درخواست جدید کاربر:
            $request

            گزارش تحلیل و متخصصان:
            ${specialistReport.take(MAX_REPORT_CHARS).ifBlank { "گزارش تکمیلی در دسترس نیست." }}

            فایل‌های فعلی پروژه (فایل‌های محرمانه عمداً حذف شده‌اند):
            $workspaceContext

            تعداد فایل‌های حساس که برای حفظ امنیت به مدل ارسال نشده‌اند: $sensitiveFilesExcluded
            محتوای فایل‌های حساس مانند .env، کلیدهای خصوصی، credentials و پوشه‌های .ssh/.aws هرگز به سرویس مدل ارسال نمی‌شوند.

            وظیفه تو:
            - درخواست را به تغییرات واقعی و منسجم فایل‌ها تبدیل کن.
            - فایل‌های موجود را حفظ کن و فقط محتوای لازم را تغییر بده.
            - هرگز فایل محرمانه، کلید، توکن، فایل .env، keystore یا local.properties نساز.
            - مسیرها باید نسبی و داخل ریشه پروژه باشند.
            - برای فایل موجود از operation=update، برای فایل جدید از create و فقط در صورت ضرورت واقعی از delete استفاده کن.
            - تغییرات را کامل و قابل اعمال بنویس؛ diff یا توضیح را به جای محتوای فایل نگذار.
            - حداکثر ۲۰ تغییر پیشنهاد بده. از تولید فایل‌های غیرضروری خودداری کن.
            - در صورت نامشخص بودن جزئیات، فرض‌های ایمن را در summary بنویس.
            - هیچ ادعایی درباره اجرای تست یا build نکن؛ فایل‌ها فقط پیشنهاد می‌شوند و هنوز روی دستگاه اجرا نشده‌اند.

            پاسخ فقط یک JSON معتبر، بدون Markdown و بدون code fence باشد:
            {
              "title": "عنوان کوتاه مرحله",
              "summary": "خلاصه تغییرات و فرضیات",
              "changes": [
                {
                  "path": "relative/path.ext",
                  "operation": "create|update|delete",
                  "summary": "علت و اثر تغییر",
                  "content": "full file content; empty for delete"
                }
              ]
            }
        """.trimIndent()

        onStatus("متخصص برنامه‌نویس در حال تولید پیشنهاد تغییر فایل‌هاست...")
        val completion = gateway.complete(
            preferredModel = modelId,
            candidates = modelPool,
            huggingFaceToken = token,
            openRouterToken = openRouterToken,
            systemPrompt = systemPrompt,
            userPrompt = userPrompt,
            maxTokens = 6500
        )
        val raw = completion.content

        onStatus("در حال بررسی مسیرها، حجم فایل‌ها و سطح ریسک تغییرات...")
        val json = extractJson(raw)
        val changeArray = json.optJSONArray("changes")
            ?: throw IOException("پاسخ مدل فهرست changes معتبر ندارد.")
        if (changeArray.length() == 0) throw IOException("مدل هیچ تغییر قابل اعمالی پیشنهاد نکرد.")
        if (changeArray.length() > WorkspacePolicy.MAX_CHANGES_PER_BATCH) {
            throw IOException("مدل بیش از ۲۰ تغییر پیشنهاد داده است؛ درخواست را کوچک‌تر کنید.")
        }

        val changes = buildList {
            for (index in 0 until changeArray.length()) {
                val item = changeArray.optJSONObject(index)
                    ?: throw IOException("ساختار تغییر شماره ${index + 1} معتبر نیست.")
                val path = item.optString("path").trim()
                val operation = when (item.optString("operation").lowercase()) {
                    "create" -> FileOperation.CREATE
                    "update" -> FileOperation.UPDATE
                    "delete" -> FileOperation.DELETE
                    else -> throw IOException("عملیات فایل ناشناخته است: " + item.optString("operation"))
                }
                add(
                    ProposedFileChange(
                        path = WorkspacePolicy.validatePath(path),
                        operation = operation,
                        content = item.optString("content"),
                        summary = item.optString("summary").take(300),
                        risk = ReviewRisk.MEDIUM
                    )
                )
            }
        }

        val batch = store.createChangeBatch(
            projectId = projectId,
            title = json.optString("title").ifBlank { "تغییرات پیشنهادی تیم" },
            summary = json.optString("summary").ifBlank { "پیشنهاد تولیدشده توسط مدل ${completion.modelId}" },
            proposedChanges = changes
        )
        onStatus(
            if (batch.status == ChangeBatchStatus.BLOCKED) {
                "پیشنهاد شامل مسیر محرمانه است و مسدود شد."
            } else if (WorkspacePolicy.requiresApproval(batch.changes)) {
                "تغییرات مهم آماده بررسی و تأیید هستند."
            } else {
                "پیشنهاد آماده اعمال امن و ثبت نسخه پشتیبان است."
            }
        )
        return WorkspaceBuildResult(batch, completion.modelId, raw)
    }

    private fun extractJson(raw: String): JSONObject {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        if (start < 0 || end <= start) throw IOException("مدل پاسخ JSON قابل‌خواندن تولید نکرد.")
        return try {
            JSONObject(raw.substring(start, end + 1))
        } catch (error: Exception) {
            throw IOException("ساختار JSON پاسخ مدل نامعتبر است: ${error.message}")
        }
    }

    private companion object {
        const val MAX_CONTEXT_CHARS_PER_FILE = 18_000
        const val MAX_REPORT_CHARS = 12_000
    }
}
