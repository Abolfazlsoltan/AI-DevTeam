package com.aidevteam.domain

import com.aidevteam.data.HuggingFaceClient
import com.aidevteam.data.ModelProviderException
import com.aidevteam.data.OpenRouterClient
import com.aidevteam.offline.LocalModelRuntime
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException

data class ModelCompletion(
    val modelId: String,
    val content: String
)

/**
 * A small on-device equivalent of a model router: no server is required.
 * It selects a configured provider, honors short cooldowns, and falls through
 * to other selected models after quota, network, or provider failures.
 */
class ModelProviderGateway(
    private val huggingFace: HuggingFaceClient,
    private val openRouter: OpenRouterClient,
    private val localRuntime: LocalModelRuntime? = null
) {
    private val cooldownUntil = ConcurrentHashMap<String, Long>()

    suspend fun complete(
        preferredModel: String,
        candidates: List<String>,
        huggingFaceToken: String,
        openRouterToken: String,
        systemPrompt: String,
        userPrompt: String,
        maxTokens: Int = 1800
    ): ModelCompletion {
        val ordered = ModelRoutingPolicy.orderedCandidates(preferredModel, candidates).take(10)
        require(ordered.isNotEmpty()) { "هیچ مدل مجازی برای اجرا انتخاب نشده است." }

        val failures = mutableListOf<String>()
        val skippedProviders = mutableSetOf<String>()

        for (modelId in ordered) {
            val provider = when {
                ModelRoutingPolicy.isLocalModel(modelId) -> "local"
                ModelRoutingPolicy.isOpenRouterModel(modelId) -> "openrouter"
                else -> "huggingface"
            }
            if (provider in skippedProviders) continue

            val now = System.currentTimeMillis()
            val until = cooldownUntil[provider] ?: 0L
            if (until > now && provider != "local") {
                failures += "$provider در وقفه کوتاه پس از خطا است."
                skippedProviders += provider
                continue
            }

            try {
                when (provider) {
                    "local" -> {
                        val runtime = localRuntime
                            ?: throw IllegalStateException("موتور مدل آفلاین راه‌اندازی نشده است.")
                        val output = runtime.complete(systemPrompt = systemPrompt, userPrompt = userPrompt)
                        return ModelCompletion(modelId, output)
                    }
                    "openrouter" -> {
                        if (openRouterToken.isBlank()) {
                            failures += "کلید OpenRouter وارد نشده است."
                            skippedProviders += provider
                            continue
                        }
                        val freeFallbacks = ordered.dropWhile { it != modelId }
                            .filter { ModelRoutingPolicy.isOpenRouterModel(it) }
                        val result = openRouter.chatCompletion(
                            apiKey = openRouterToken,
                            modelIds = freeFallbacks,
                            systemPrompt = systemPrompt,
                            userPrompt = userPrompt,
                            maxTokens = maxTokens
                        )
                        cooldownUntil.remove(provider)
                        return ModelCompletion(result.modelId, result.content)
                    }
                    else -> {
                        if (huggingFaceToken.isBlank()) {
                            failures += "حساب Hugging Face متصل نیست."
                            skippedProviders += provider
                            continue
                        }
                        val output = huggingFace.chatCompletion(
                            token = huggingFaceToken,
                            model = modelId,
                            systemPrompt = systemPrompt,
                            userPrompt = userPrompt,
                            maxTokens = maxTokens
                        )
                        cooldownUntil.remove(provider)
                        return ModelCompletion(modelId, output)
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: ModelProviderException) {
                failures += "$modelId: ${error.message}"
                if (error.shouldCoolDown) {
                    val seconds = error.retryAfterSeconds?.coerceIn(3L, 120L) ?: 30L
                    cooldownUntil[provider] = System.currentTimeMillis() + seconds * 1_000L
                }
                if (error.shouldSkipProvider) skippedProviders += provider
            } catch (error: Exception) {
                failures += "$modelId: ${error.message ?: "خطای نامشخص"}"
                // A network/timeout failure should not make every role immediately
                // hammer the same endpoint again.
                if (provider != "local") {
                    cooldownUntil[provider] = System.currentTimeMillis() + 15_000L
                    skippedProviders += provider
                }
            }
        }

        val summary = failures.distinct().take(4).joinToString("\n")
        throw IOException(
            if (summary.isBlank()) "هیچ مدل آماده‌ای برای پاسخ‌گویی وجود ندارد."
            else "مدل‌های انتخاب‌شده پاسخ ندادند.\n$summary"
        )
    }
}
