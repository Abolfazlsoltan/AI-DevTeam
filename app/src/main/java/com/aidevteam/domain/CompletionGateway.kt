package com.aidevteam.domain

data class CompletionRequest(
    val preferredModel: String,
    val candidates: List<String>,
    val huggingFaceToken: String,
    val openRouterToken: String,
    val systemPrompt: String,
    val userPrompt: String,
    val maxTokens: Int = 1800
)

interface CompletionGateway {
    suspend fun complete(request: CompletionRequest): ModelCompletion
}

class GatewayCompletionAdapter(
    private val gateway: ModelProviderGateway
) : CompletionGateway {
    override suspend fun complete(request: CompletionRequest): ModelCompletion =
        gateway.complete(
            preferredModel = request.preferredModel,
            candidates = request.candidates,
            huggingFaceToken = request.huggingFaceToken,
            openRouterToken = request.openRouterToken,
            systemPrompt = request.systemPrompt,
            userPrompt = request.userPrompt,
            maxTokens = request.maxTokens
        )
}
