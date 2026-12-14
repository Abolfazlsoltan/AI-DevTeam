package com.aidevteam.domain

import com.aidevteam.data.HuggingFaceClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.json.JSONObject

class AgentOrchestrator(private val client: HuggingFaceClient) {
    suspend fun runProject(
        request: String,
        token: String,
        modelPool: List<String>,
        parallelism: Int,
        promptOverrides: Map<String, String> = emptyMap(),
        onProgress: suspend (AgentProgress) -> Unit
    ): AgentReport {
        require(request.isNotBlank()) { "شرح پروژه خالی است." }
        require(modelPool.isNotEmpty()) { "حداقل یک مدل را انتخاب کنید." }

        val manager = SpecialistRegistry.byId("manager")
            ?: error("پروفایل مدیر پروژه تعریف نشده است.")
        val managerModel = modelPool.first()
        val managerSystemPrompt = promptOverrides["manager"]
            ?.takeIf { it.isNotBlank() } ?: manager.systemPrompt

        onProgress(AgentProgress(manager, managerModel, AgentStatus.RUNNING, output = "در حال تحلیل درخواست و انتخاب متخصصان..."))

        val availableRoles = SpecialistRegistry.all
            .filter { it.id != "manager" }
            .joinToString("\n") { "- " + it.id + ": " + it.title + " — " + it.subtitle }
        val planningPrompt = """
            درخواست کاربر:
            $request

            فهرست متخصصان قابل فراخوانی:
            $availableRoles

            فقط نقش‌هایی را انتخاب کن که برای این درخواست واقعاً لازم‌اند.
            پاسخ باید فقط یک JSON معتبر و بدون Markdown باشد، با این ساختار:
            {"specialists":["architect","developer","qa"]}
            حداقل دو نقش و حداکثر هشت نقش انتخاب کن. نقش manager را در فهرست نیاور.
        """.trimIndent()

        val plannerResult: Result<String> = try {
            Result.success(
                client.chatCompletion(
                    token = token,
                    model = managerModel,
                    systemPrompt = managerSystemPrompt,
                    userPrompt = planningPrompt,
                    maxTokens = 500
                )
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Result.failure(error)
        }
        val fallbackRoles = SpecialistRegistry.chooseFor(request)
        val plannedIds = plannerResult.getOrNull()
            ?.let { raw -> runCatching { parseSpecialistIds(raw) }.getOrNull() }
            .orEmpty()
        val roles = plannedIds
            .mapNotNull { SpecialistRegistry.byId(it) }
            .filter { it.id != "manager" }
            .distinctBy { it.id }
            .take(8)
            .takeIf { it.size >= 2 }
            ?: fallbackRoles

        val plannerNote = if (plannerResult.isSuccess) {
            "متخصصان انتخاب‌شده: " + roles.joinToString("، ") { it.title }
        } else {
            "انتخاب متخصصان با قواعد پشتیبان انجام شد: " + roles.joinToString("، ") { it.title }
        }
        onProgress(AgentProgress(manager, managerModel, AgentStatus.COMPLETED, output = plannerNote))

        val semaphore = Semaphore(parallelism.coerceIn(1, 10))
        roles.forEachIndexed { index, role ->
            onProgress(AgentProgress(role, modelPool[index % modelPool.size], AgentStatus.QUEUED))
        }

        val completed = coroutineScope {
            roles.mapIndexed { index, role ->
                async {
                    val model = modelPool[index % modelPool.size]
                    semaphore.withPermit {
                        onProgress(AgentProgress(role, model, AgentStatus.RUNNING))
                        try {
                            val task = """
                                درخواست اصلی کاربر:
                                $request

                                مسئولیت اختصاصی تو:
                                ${role.subtitle}

                                خروجی را به فارسی، ساختاریافته و عملی ارائه کن. تصمیم‌های خودت را از فرضیات جدا کن.
                                بخش‌های نامشخص را علامت بزن و برای آن‌ها راه‌حل امن پیشنهادی بده.
                            """.trimIndent()
                            val systemPrompt = promptOverrides[role.id]
                                ?.takeIf { it.isNotBlank() } ?: role.systemPrompt
                            val output = client.chatCompletion(
                                token = token,
                                model = model,
                                systemPrompt = systemPrompt,
                                userPrompt = task
                            )
                            AgentProgress(role, model, AgentStatus.COMPLETED, output = output)
                                .also { onProgress(it) }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            AgentProgress(
                                role,
                                model,
                                AgentStatus.FAILED,
                                error = error.message ?: "خطای نامشخص"
                            ).also { onProgress(it) }
                        }
                    }
                }
            }.awaitAll()
        }

        val usable = completed.filter { it.status == AgentStatus.COMPLETED }
        if (usable.isEmpty()) {
            throw IllegalStateException(completed.firstOrNull()?.error ?: "هیچ متخصصی نتوانست پاسخ دریافت کند.")
        }

        val material = completed.joinToString("\n\n") { result ->
            buildString {
                append("### " + result.role.title + " — " + result.modelId + "\n")
                if (result.status == AgentStatus.COMPLETED) append(result.output)
                else append("این متخصص پاسخ نگرفت: " + result.error)
            }
        }

        onProgress(AgentProgress(manager, managerModel, AgentStatus.RUNNING, output = "در حال داوری و یکپارچه‌سازی گزارش‌ها..."))
        val synthesisPrompt = """
            تو مدیر ارشد یک تیم چندعاملی هستی. خروجی متخصصان را با دقت ادغام کن.
            تناقض‌ها را آشکار کن، ادعاهای بدون پشتوانه را قطعی جلوه نده و موارد مهم جاافتاده را مشخص کن.
            یک پاسخ نهایی منسجم به فارسی بده که شامل این بخش‌ها باشد:
            ۱) جمع‌بندی تصمیم‌ها
            ۲) برنامه اجرایی مرحله‌بندی‌شده
            ۳) ریسک‌ها و وابستگی‌ها
            ۴) معیارهای پایان کار و تست پذیرش
            ۵) مواردی که حتماً باید از کاربر تأیید گرفته شود.
            اگر خروجی یکی از متخصصان ناقص یا نامعتبر است، صریحاً اعلام کن.
        """.trimIndent()

        val finalReport = try {
            client.chatCompletion(
                token = token,
                model = managerModel,
                systemPrompt = managerSystemPrompt + "\n\n" + synthesisPrompt,
                userPrompt = "درخواست کاربر:\n" + request + "\n\nگزارش متخصصان:\n" + material,
                maxTokens = 2600
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            "گزارش مدیر در مرحله تلفیق تولید نشد: " + error.message + "\n\nخروجی متخصصان:\n" + material
        }
        onProgress(AgentProgress(manager, managerModel, AgentStatus.COMPLETED, output = "برنامه‌ریزی و داوری پایان یافت."))
        return AgentReport(listOf(AgentProgress(manager, managerModel, AgentStatus.COMPLETED)) + completed, finalReport)
    }

    private fun parseSpecialistIds(raw: String): List<String> {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        if (start < 0 || end <= start) return emptyList()
        val json = JSONObject(raw.substring(start, end + 1))
        val values = json.optJSONArray("specialists") ?: return emptyList()
        return buildList {
            for (index in 0 until values.length()) {
                values.optString(index).takeIf { it.isNotBlank() }?.let { add(it) }
            }
        }
    }
}
