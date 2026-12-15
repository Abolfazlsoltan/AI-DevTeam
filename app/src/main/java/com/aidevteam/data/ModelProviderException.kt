package com.aidevteam.data

import java.io.IOException

/**
 * Normalized provider failure. The gateway uses status and Retry-After to
 * decide whether to skip a provider and place it in a short cooldown.
 * Never include request headers or credentials in [message].
 */
class ModelProviderException(
    val provider: String,
    val statusCode: Int,
    val retryAfterSeconds: Long? = null,
    detail: String
) : IOException("$provider (HTTP $statusCode): $detail") {
    val shouldCoolDown: Boolean
        get() = statusCode == 408 || statusCode == 425 || statusCode == 429 || statusCode >= 500

    val shouldSkipProvider: Boolean
        get() = statusCode == 401 || statusCode == 402 || statusCode == 403 ||
            statusCode == 408 || statusCode == 425 || statusCode == 429 || statusCode >= 500
}
