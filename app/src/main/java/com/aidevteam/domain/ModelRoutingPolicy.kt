package com.aidevteam.domain

import com.aidevteam.offline.LocalModelCatalog

/**
 * IDs are namespaced in the UI so the same model name from two providers
 * cannot overwrite or be confused with another provider's model.
 */
object ModelRoutingPolicy {
    const val OPENROUTER_PREFIX = "openrouter:"

    fun isOpenRouterModel(modelId: String): Boolean =
        modelId.startsWith(OPENROUTER_PREFIX)

    fun openRouterModelId(modelId: String): String? {
        if (!isOpenRouterModel(modelId)) return null
        val candidate = modelId.removePrefix(OPENROUTER_PREFIX)
        return candidate.takeIf { isFreeOpenRouterModel(it) }
    }

    /**
     * Only the explicitly documented free router or :free model variants are
     * allowed. Other $0 listings can still require a funded account.
     */
    fun isFreeOpenRouterModel(modelId: String): Boolean =
        modelId == "openrouter/free" || modelId.endsWith(":free")

    fun isLocalModel(modelId: String): Boolean =
        modelId == LocalModelCatalog.MODEL_ID

    fun orderedCandidates(preferred: String, candidates: List<String>): List<String> =
        (listOf(preferred) + candidates)
            .filter { it.isNotBlank() }
            .distinct()
            .filter { modelId ->
                !isOpenRouterModel(modelId) || openRouterModelId(modelId) != null
            }

    fun isProviderCredentialError(statusCode: Int): Boolean =
        statusCode == 401 || statusCode == 402 || statusCode == 403

    fun shouldCoolDown(statusCode: Int): Boolean =
        statusCode == 408 || statusCode == 425 || statusCode == 429 || statusCode >= 500
}
