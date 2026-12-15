package com.aidevteam.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelRoutingPolicyTest {
    @Test
    fun onlyExplicitFreeIdsAreAccepted() {
        assertTrue(ModelRoutingPolicy.isFreeOpenRouterModel("openrouter/free"))
        assertTrue(ModelRoutingPolicy.isFreeOpenRouterModel("qwen/qwen3-4b:free"))
        assertFalse(ModelRoutingPolicy.isFreeOpenRouterModel("qwen/qwen3-4b"))
        assertFalse(ModelRoutingPolicy.isFreeOpenRouterModel("provider/model:paid"))
    }

    @Test
    fun providerPrefixIsParsedWithoutAcceptingPaidModels() {
        assertEquals("qwen/qwen3-4b:free", ModelRoutingPolicy.openRouterModelId("openrouter:qwen/qwen3-4b:free"))
        assertEquals("openrouter/free", ModelRoutingPolicy.openRouterModelId("openrouter:openrouter/free"))
        assertEquals(null, ModelRoutingPolicy.openRouterModelId("openrouter:qwen/qwen3-4b"))
        assertEquals(null, ModelRoutingPolicy.openRouterModelId("qwen/qwen3-4b:free"))
    }

    @Test
    fun orderedCandidatesKeepsPriorityAndRemovesDuplicatesAndPaidRouterIds() {
        val candidates = ModelRoutingPolicy.orderedCandidates(
            preferred = "openrouter:qwen/qwen3-4b:free",
            candidates = listOf(
                "hf/model-a",
                "openrouter:qwen/qwen3-4b:free",
                "openrouter:provider/model:paid",
                "openrouter:openrouter/free"
            )
        )
        assertEquals(
            listOf(
                "openrouter:qwen/qwen3-4b:free",
                "hf/model-a",
                "openrouter:openrouter/free"
            ),
            candidates
        )
    }

    @Test
    fun credentialAndCooldownStatusesAreClassified() {
        assertTrue(ModelRoutingPolicy.isProviderCredentialError(401))
        assertTrue(ModelRoutingPolicy.isProviderCredentialError(402))
        assertTrue(ModelRoutingPolicy.isProviderCredentialError(403))
        assertFalse(ModelRoutingPolicy.isProviderCredentialError(429))

        assertTrue(ModelRoutingPolicy.shouldCoolDown(408))
        assertTrue(ModelRoutingPolicy.shouldCoolDown(429))
        assertTrue(ModelRoutingPolicy.shouldCoolDown(503))
        assertFalse(ModelRoutingPolicy.shouldCoolDown(400))
    }
}
