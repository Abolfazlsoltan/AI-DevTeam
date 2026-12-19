package com.aidevteam.domain

import com.aidevteam.data.HuggingFaceClient
import com.aidevteam.data.OpenRouterClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.json.JSONObject
import com.aidevteam.offline.LocalModelRuntime

class AgentOrchestrator(
    private val completionGateway: CompletionGateway
) {
    constructor(
        client: HuggingFaceClient,
        localRuntime: LocalModelRuntime? = null,
        gateway: ModelProviderGateway = ModelProviderGateway(
            huggingFace = client,
            openRouter = OpenRouterClient(),
            localRuntime = localRuntime
        )
    ) : this(GatewayCompletionAdapter(gateway))

    suspend fun runProject(
        request: String,
        token: String,
        modelPool: List<String>,
        parallelism: Int,
        openRouterToken: String = "",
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

        onProgress(
            AgentProgress(
                manager,
                managerModel,
                AgentStatus.RUNNING,
                output = "در حال تحلیل درخواست و طراحی وظایف تیم..."
            )
        )

        val availableRoles = SpecialistRegistry.all
            .filter { it.id != "manager" }
            .joinToString("\n") { role ->
                "- ${role.id}: ${role.title} — ${role.subtitle}"
            }

        val planningPrompt = """
            درخواست کاربر:
            $request

            متخصصان قابل فراخوانی:
            $availableRoles

            وظیفه تو فقط انتخاب نام نقش‌ها نیست. درخواست را به چند مسئولیت مستقل تقسیم کن
            و برای هر متخصص، یک وظیفه دقیق، اختصاصی و قابل تحویل بنویس.
            هر متخصص باید فقط روی مسئولیت خودش تمرکز کند و نتیجه‌ای ارائه دهد که مدیر بتواند ارزیابی کند.
            فقط نقش‌های واقعاً لازم را انتخاب کن؛ نقش manager را انتخاب نکن.
            پاسخ باید فقط JSON معتبر و بدون Markdown باشد، دقیقاً با این ساختار:
            {"tasks":[
              {"specialist":"architect","task":"وظیفه دقیق و اختصاصی","deliverable":"خروجی مورد انتظار"},
              {"specialist":"qa","task":"وظیفه دقیق و اختصاصی","deliverable":"خروجی مورد انتظار"}
            ]}
            حداقل دو نقش و حداکثر هشت نقش انتخاب کن.
        """.trimIndent()

        val planningResult: Result<ModelCompletion> = try {
            Result.success(
                complete(
                    token = token,
                    openRouterToken = openRouterToken,
                    preferredModel = managerModel,
                    modelPool = modelPool,
                    systemPrompt = managerSystemPrompt,
                    userPrompt = planningPrompt,
                    maxTokens = 1100
                )
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Result.failure(error)
        }

        val plannedTasks = planningResult.getOrNull()
            ?.content
            ?.let { raw -> runCatching { parseSpecialistTasks(raw) }.getOrNull() }
            .orEmpty()

        val plannedRoles = plannedTasks.keys
            .mapNotNull { SpecialistRegistry.byId(it) }
            .filter { it.id != "manager" }
            .distinctBy { it.id }
            .take(8)

        val fallbackRoles = SpecialistRegistry.chooseFor(request)
        val roles = plannedRoles.takeIf { it.size >= 2 } ?: fallbackRoles

        val taskByRole = if (plannedRoles.size >= 2) {
            plannedTasks
        } else {
            emptyMap()
        }

        val plannerNote = if (taskByRole.isNotEmpty()) {
            "مدیر برای ${roles.size} متخصص وظایف جداگانه تعیین کرد."
        } else {
            "برنامه‌ریزی مدل کامل نبود؛ انتخاب متخصصان با قواعد پشتیبان انجام شد."
        }
        onProgress(
            AgentProgress(
                manager,
                managerModel,
                AgentStatus.COMPLETED,
                output = plannerNote + " اعضا: " + roles.joinToString("، ") { it.title }
            )
        )

        val semaphore = Semaphore(parallelism.coerceIn(1, 10))
        roles.forEachIndexed { index, role ->
            onProgress(
                AgentProgress(
                    role,
                    modelPool[index % modelPool.size],
                    AgentStatus.QUEUED
                )
            )
        }

        val completed = coroutineScope {
            roles.mapIndexed { index, role ->
                async {
                    val model = modelPool[index % modelPool.size]
                    semaphore.withPermit {
                        onProgress(AgentProgress(role, model, AgentStatus.RUNNING))
                        try {
                            val assignedTask = taskByRole[role.id]
                                ?.takeIf { it.isNotBlank() }
                                ?: "مسئولیت اختصاصی تو: ${role.subtitle}"

                            val userTask = """
                                درخواست اصلی کاربر:
                                $request

                                وظیفه‌ای که مدیر به تو سپرده است:
                                $assignedTask

                                فقط روی همین وظیفه تمرکز کن.
                                خروجی را به فارسی، ساختاریافته، عملی و قابل ارزیابی ارائه کن.
                                فرضیات را از واقعیت جدا کن، ریسک‌ها و وابستگی‌ها را مشخص کن
                                و هر جا امکان دارد معیار پذیرش یا نمونه عملی ارائه بده.
                            """.trimIndent()

                            val systemPrompt = promptOverrides[role.id]
                                ?.takeIf { it.isNotBlank() } ?: role.systemPrompt

                            val completion = complete(
                                token = token,
                                openRouterToken = openRouterToken,
                                preferredModel = model,
                                modelPool = modelPool,
                                systemPrompt = systemPrompt,
                                userPrompt = userTask
                            )
                            AgentProgress(
                                role,
                                completion.modelId,
                                AgentStatus.COMPLETED,
                                output = completion.content
                            ).also { onProgress(it) }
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
            throw IllegalStateException(
                completed.firstOrNull()?.error ?: "هیچ متخصصی نتوانست پاسخ دریافت کند."
            )
        }

        val material = completed.joinToString("\n\n") { result ->
            buildString {
                append("### " + result.role.title + " — " + result.modelId + "\n")
                if (result.status == AgentStatus.COMPLETED) {
                    append(result.output)
                } else {
                    append("این متخصص پاسخ نگرفت: " + result.error)
                }
            }
        }

        onProgress(
            AgentProgress(
                manager,
                managerModel,
                AgentStatus.RUNNING,
                output = "در حال داوری و یکپارچه‌سازی گزارش‌های تخصصی..."
            )
        )

        val synthesisPrompt = """
            تو مدیر ارشد این تیم چندعاملی هستی.
            گزارش متخصصان را با دقت بررسی و یکپارچه کن.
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
            complete(
                token = token,
                openRouterToken = openRouterToken,
                preferredModel = managerModel,
                modelPool = modelPool,
                systemPrompt = managerSystemPrompt + "\n\n" + synthesisPrompt,
                userPrompt = "درخواست کاربر:\n" + request + "\n\nگزارش متخصصان:\n" + material,
                maxTokens = 2600
            ).content
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            "گزارش مدیر در مرحله تلفیق تولید نشد: " +
                error.message + "\n\nخروجی متخصصان:\n" + material
        }

        onProgress(
            AgentProgress(
                manager,
                managerModel,
                AgentStatus.COMPLETED,
                output = "برنامه‌ریزی، ارزیابی و یکپارچه‌سازی پایان یافت."
            )
        )

        return AgentReport(
            listOf(AgentProgress(manager, managerModel, AgentStatus.COMPLETED)) + completed,
            finalReport
        )
    }

    private suspend fun complete(
        token: String,
        openRouterToken: String,
        preferredModel: String,
        modelPool: List<String>,
        systemPrompt: String,
        userPrompt: String,
        maxTokens: Int = 1800
    ): ModelCompletion = completionGateway.complete(
        CompletionRequest(
            preferredModel = preferredModel,
            candidates = modelPool,
            huggingFaceToken = token,
            openRouterToken = openRouterToken,
            systemPrompt = systemPrompt,
            userPrompt = userPrompt,
            maxTokens = maxTokens
        )
    )

    private fun parseSpecialistTasks(raw: String): Map<String, String> {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        if (start < 0 || end <= start) return emptyMap()

        val json = JSONObject(raw.substring(start, end + 1))
        val tasks = json.optJSONArray("tasks") ?: return emptyMap()
        val result = linkedMapOf<String, String>()

        for (index in 0 until tasks.length()) {
            val item = tasks.optJSONObject(index) ?: continue
            val specialist = item.optString("specialist").trim()
            val task = item.optString("task").trim()
            val deliverable = item.optString("deliverable").trim()

            if (specialist.isBlank() || task.isBlank()) continue
            val fullTask = if (deliverable.isBlank()) {
                task
            } else {
                task + "\nخروجی مورد انتظار: " + deliverable
            }
            result[specialist] = fullTask
        }
        return result
    }
}
