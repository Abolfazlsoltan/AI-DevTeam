package com.aidevteam.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class HuggingFaceUser(val username: String, val displayName: String? = null)
data class DeviceAuthorization(
    val deviceCode: String,
    val userCode: String,
    val verificationUri: String,
    val intervalSeconds: Long,
    val expiresInSeconds: Long
)
data class HuggingFaceModel(
    val id: String,
    val provider: String? = null
)

class HuggingFaceClient {
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(100, TimeUnit.SECONDS)
        .callTimeout(120, TimeUnit.SECONDS)
        .build()

    suspend fun beginDeviceAuthorization(clientId: String): DeviceAuthorization = withContext(Dispatchers.IO) {
        require(clientId.isNotBlank()) { "شناسه OAuth را وارد کنید." }
        val body = FormBody.Builder()
            .add("client_id", clientId.trim())
            .add("scope", "openid profile inference-api")
            .build()
        val request = Request.Builder()
            .url("https://huggingface.co/oauth/device")
            .post(body)
            .header("Accept", "application/json")
            .build()
        val json = executeJson(request)
        DeviceAuthorization(
            deviceCode = json.getString("device_code"),
            userCode = json.getString("user_code"),
            verificationUri = json.optString("verification_uri_complete")
                .ifBlank { json.optString("verification_uri", "https://huggingface.co") },
            intervalSeconds = json.optLong("interval", 5L).coerceAtLeast(2L),
            expiresInSeconds = json.optLong("expires_in", 600L).coerceAtLeast(60L)
        )
    }

    suspend fun waitForDeviceToken(clientId: String, authorization: DeviceAuthorization): String {
        val deadline = System.currentTimeMillis() + authorization.expiresInSeconds * 1_000L
        var interval = authorization.intervalSeconds
        while (System.currentTimeMillis() < deadline) {
            delay(interval * 1_000L)
            val body = FormBody.Builder()
                .add("grant_type", "urn:ietf:params:oauth:grant-type:device_code")
                .add("device_code", authorization.deviceCode)
                .add("client_id", clientId.trim())
                .build()
            val request = Request.Builder()
                .url("https://huggingface.co/oauth/token")
                .post(body)
                .header("Accept", "application/json")
                .build()
            val responseData = withContext(Dispatchers.IO) {
                http.newCall(request).execute().use { response ->
                    Triple(response.code, response.isSuccessful, response.body?.string().orEmpty())
                }
            }
            val json = runCatching { JSONObject(responseData.third) }.getOrNull()
            if (responseData.second && json != null && json.has("access_token")) {
                return json.getString("access_token")
            }
            val error = json?.optString("error").orEmpty()
            when (error) {
                "authorization_pending" -> Unit
                "slow_down" -> interval += 5L
                "access_denied" -> throw IOException("درخواست ورود توسط کاربر رد شد.")
                "expired_token" -> throw IOException("کد ورود منقضی شد؛ دوباره تلاش کنید.")
                else -> {
                    val description = json?.optString("error_description").orEmpty()
                    if (!responseData.second) {
                        throw IOException(description.ifBlank { "ورود Hugging Face ناموفق بود (HTTP ${responseData.first})." })
                    }
                }
            }
        }
        throw IOException("زمان مجاز ورود تمام شد؛ دوباره کد دریافت کنید.")
    }

    suspend fun getCurrentUser(token: String): HuggingFaceUser = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("https://huggingface.co/api/whoami-v2")
            .get()
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/json")
            .build()
        val json = executeJson(request)
        HuggingFaceUser(
            username = json.optString("name").ifBlank { json.optString("fullname").ifBlank { "Hugging Face user" } },
            displayName = json.optString("fullname").takeIf { it.isNotBlank() }
        )
    }

    suspend fun listChatModels(token: String): List<HuggingFaceModel> = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("https://router.huggingface.co/v1/models")
            .get()
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/json")
            .build()
        val json = executeJson(request)
        val data = json.optJSONArray("data") ?: return@withContext emptyList()
        buildList {
            for (index in 0 until data.length()) {
                val item = data.optJSONObject(index) ?: continue
                val id = item.optString("id")
                if (id.isNotBlank()) add(HuggingFaceModel(id = id))
            }
        }.distinctBy { it.id }.sortedBy { it.id.lowercase() }
    }

    suspend fun chatCompletion(
        token: String,
        model: String,
        systemPrompt: String,
        userPrompt: String,
        maxTokens: Int = 1800
    ): String = withContext(Dispatchers.IO) {
        val payload = JSONObject()
            .put("model", model)
            .put("messages", org.json.JSONArray()
                .put(JSONObject().put("role", "system").put("content", systemPrompt))
                .put(JSONObject().put("role", "user").put("content", userPrompt)))
            .put("max_tokens", maxTokens)
            .put("temperature", 0.25)
            .put("stream", false)

        val request = Request.Builder()
            .url("https://router.huggingface.co/v1/chat/completions")
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .header("Authorization", "Bearer $token")
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .build()
        val json = executeJson(request)
        val choices = json.optJSONArray("choices")
        val message = choices?.optJSONObject(0)?.optJSONObject("message")
        message?.optString("content")?.takeIf { it.isNotBlank() }
            ?: throw IOException("مدل پاسخی برنگرداند.")
    }

    private fun executeJson(request: Request): JSONObject {
        http.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            val json = runCatching { JSONObject(text) }.getOrNull()
            if (!response.isSuccessful) {
                val detail = json?.optString("error")
                    ?.takeIf { it.isNotBlank() }
                    ?: json?.optString("message")?.takeIf { it.isNotBlank() }
                    ?: "HTTP ${response.code}"
                throw ModelProviderException(
                    provider = "Hugging Face",
                    statusCode = response.code,
                    retryAfterSeconds = response.header("Retry-After")?.toLongOrNull(),
                    detail = detail.take(300)
                )
            }
            return json ?: throw IOException("پاسخ سرور قابل‌خواندن نیست.")
        }
    }
}
