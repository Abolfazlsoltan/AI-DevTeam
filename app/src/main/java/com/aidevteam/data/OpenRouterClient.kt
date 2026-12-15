package com.aidevteam.data

import com.aidevteam.domain.ModelRoutingPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.MediaType.Companion.toMediaType
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class OpenRouterCompletion(
    val modelId: String,
    val content: String
)

/**
 * OpenRouter uses an OpenAI-compatible API. The client deliberately exposes
 * only the :free variants and OpenRouter's automatic free-model router.
 */
class OpenRouterClient {
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(100, TimeUnit.SECONDS)
        .callTimeout(120, TimeUnit.SECONDS)
        .build()

    private val requestSlots = Semaphore(2)

    suspend fun listFreeModels(apiKey: String): List<HuggingFaceModel> = withContext(Dispatchers.IO) {
        require(apiKey.isNotBlank()) { "برای دریافت مدل‌های OpenRouter، کلید API را وارد کنید." }
        val request = Request.Builder()
            .url("$BASE_URL/models")
            .get()
            .header("Authorization", "Bearer ${apiKey.trim()}")
            .header("Accept", "application/json")
            .build()

        val json = executeJson(request)
        val data = json.optJSONArray("data") ?: JSONArray()
        val freeModels = buildList {
            add(
                HuggingFaceModel(
                    id = AUTO_FREE_MODEL_ID,
                    provider = "OpenRouter · انتخاب خودکار مدل رایگان"
                )
            )
            for (index in 0 until data.length()) {
                val item = data.optJSONObject(index) ?: continue
                val id = item.optString("id").trim()
                if (!ModelRoutingPolicy.isFreeOpenRouterModel(id) || id == "openrouter/free") continue
                val name = item.optString("name").takeIf { it.isNotBlank() }
                add(
                    HuggingFaceModel(
                        id = MODEL_ID_PREFIX + id,
                        provider = name?.let { "OpenRouter · رایگان · $it" } ?: "OpenRouter · رایگان"
                    )
                )
            }
        }
        freeModels.distinctBy { it.id }.sortedWith(
            compareBy<HuggingFaceModel> { it.id != AUTO_FREE_MODEL_ID }.thenBy { it.id.lowercase() }
        )
    }

    suspend fun chatCompletion(
        apiKey: String,
        modelIds: List<String>,
        systemPrompt: String,
        userPrompt: String,
        maxTokens: Int = 1800
    ): OpenRouterCompletion = requestSlots.withPermit {
        withContext(Dispatchers.IO) {
            require(apiKey.isNotBlank()) { "کلید OpenRouter وارد نشده است." }
            require(systemPrompt.isNotBlank() && userPrompt.isNotBlank()) {
                "متن درخواست مدل خالی است."
            }

            val allowedModels = modelIds.mapNotNull { ModelRoutingPolicy.openRouterModelId(it) }.distinct()
            if (allowedModels.isEmpty()) {
                throw IllegalArgumentException("مدل رایگان معتبری برای OpenRouter انتخاب نشده است.")
            }

            val payload = JSONObject()
                .put("model", allowedModels.first())
                .put("messages", JSONArray()
                    .put(JSONObject().put("role", "system").put("content", systemPrompt))
                    .put(JSONObject().put("role", "user").put("content", userPrompt)))
                .put("max_tokens", maxTokens.coerceIn(64, 8192))
                .put("temperature", 0.25)
                .put("stream", false)

            // OpenRouter tries these model IDs in order when one provider/model fails.
            // Every entry is revalidated above; this list can never contain a paid model.
            if (allowedModels.size > 1) {
                payload.put("models", JSONArray(allowedModels.drop(1)))
                payload.put("route", "fallback")
            }

            val request = Request.Builder()
                .url("$BASE_URL/chat/completions")
                .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                .header("Authorization", "Bearer ${apiKey.trim()}")
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .header("HTTP-Referer", "https://github.com/Abolfazlsoltan/AI-DevTeam")
                .header("X-Title", "AI DevTeam")
                .build()

            val json = executeJson(request)
            val choices = json.optJSONArray("choices")
            val message = choices?.optJSONObject(0)?.optJSONObject("message")
            val content = extractContent(message)
            if (content.isBlank()) throw IOException("OpenRouter پاسخی برنگرداند.")
            val servedModel = json.optString("model").ifBlank { allowedModels.first() }
            val safeServedModel = if (ModelRoutingPolicy.isFreeOpenRouterModel(servedModel)) {
                servedModel
            } else {
                // Refuse to silently accept an unexpected non-free model response.
                throw IOException("پاسخ‌دهنده OpenRouter خارج از فهرست مدل‌های رایگان مجاز بود.")
            }
            OpenRouterCompletion(MODEL_ID_PREFIX + safeServedModel, content)
        }
    }

    private fun extractContent(message: JSONObject?): String {
        if (message == null) return ""
        val content = message.opt("content")
        return when (content) {
            is String -> content.trim()
            is JSONArray -> buildString {
                for (index in 0 until content.length()) {
                    val part = content.optJSONObject(index) ?: continue
                    append(part.optString("text"))
                }
            }.trim()
            else -> ""
        }
    }

    private fun executeJson(request: Request): JSONObject {
        http.newCall(request).execute().use { response ->
            val responseText = response.body?.string().orEmpty()
            val json = runCatching { JSONObject(responseText) }.getOrNull()
            if (!response.isSuccessful) {
                val detail = json?.optJSONObject("error")?.optString("message")
                    ?.takeIf { it.isNotBlank() }
                    ?: json?.optString("message")?.takeIf { it.isNotBlank() }
                    ?: "درخواست OpenRouter ناموفق بود."
                val retryAfter = response.header("Retry-After")?.toLongOrNull()
                throw ModelProviderException(
                    provider = "OpenRouter",
                    statusCode = response.code,
                    retryAfterSeconds = retryAfter,
                    detail = detail.take(300)
                )
            }
            return json ?: throw IOException("پاسخ OpenRouter قابل‌خواندن نیست.")
        }
    }

    companion object {
        const val MODEL_ID_PREFIX = ModelRoutingPolicy.OPENROUTER_PREFIX
        const val AUTO_FREE_MODEL_ID = "openrouter:openrouter/free"
        private const val BASE_URL = "https://openrouter.ai/api/v1"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
