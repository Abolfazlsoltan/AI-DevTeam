package com.aidevteam.domain

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RealCodeLoopUseCaseTest {
    private val sampleFiles = mapOf("src/App.kt" to "fun greet() = \"hi\"")

    @Test
    fun \`succeeds only when CI passes\`() = runBlocking {
        val useCase = RealCodeLoopUseCase(
            generateCodePatch = { _, _ -> "=== FILE: src/App.kt ===\nfun greet() = \"hello\"\n" },
            applyPatchToWorkspace = { listOf("src/App.kt") },
            publishAndVerifyCi = { _, _, _ -> RealCodeLoopUseCase.CiVerificationResult("ai-devteam/1", "https://github.com/test/repo/pull/1", "PASSED") },
        )
        val outcome = useCase.execute("Update greeting", "test", "repo", "openrouter/free", sampleFiles)
        assertTrue(outcome.succeeded)
        assertEquals("PASSED", outcome.ciStatus)
    }

    @Test
    fun \`NO_WORKFLOW is not reported as success\`() = runBlocking {
        val useCase = RealCodeLoopUseCase(
            generateCodePatch = { _, _ -> "=== FILE: src/App.kt ===\nfun greet() = \"hello\"\n" },
            applyPatchToWorkspace = { listOf("src/App.kt") },
            publishAndVerifyCi = { _, _, _ -> RealCodeLoopUseCase.CiVerificationResult("ai-devteam/1", "https://github.com/test/repo/pull/2", "NO_WORKFLOW") },
        )
        val outcome = useCase.execute("Update greeting", "test", "repo", "openrouter/free", sampleFiles)
        assertFalse(outcome.succeeded)
        assertEquals("NO_WORKFLOW", outcome.ciStatus)
        assertTrue(outcome.message.contains("verification is incomplete"))
    }

    @Test
    fun \`feeds CI failure logs back into repair attempt and succeeds\`() = runBlocking {
        val promptsSeen = mutableListOf<String>()
        var attemptCount = 0
        val useCase = RealCodeLoopUseCase(
            generateCodePatch = { prompt, _ ->
                promptsSeen.add(prompt)
                "=== FILE: src/App.kt ===\nfun greet() = \"fixed\"\n"
            },
            applyPatchToWorkspace = { listOf("src/App.kt") },
            publishAndVerifyCi = { _, _, _ ->
                attemptCount++
                if (attemptCount == 1) RealCodeLoopUseCase.CiVerificationResult("ai-devteam/1", "https://github.com/test/repo/pull/3", "FAILED", "Unresolved reference: typo")
                else RealCodeLoopUseCase.CiVerificationResult("ai-devteam/1", "https://github.com/test/repo/pull/3", "PASSED")
            },
        )
        val outcome = useCase.execute("Fix greeting", "test", "repo", "openrouter/free", sampleFiles, 1)
        assertTrue(outcome.succeeded)
        assertEquals(2, outcome.attempts)
        assertTrue(promptsSeen[1].contains("Unresolved reference: typo"))
    }

    @Test
    fun \`stops without publishing when model produces no changes\`() = runBlocking {
        var publishCalled = false
        val useCase = RealCodeLoopUseCase(
            generateCodePatch = { _, _ -> "No changes needed." },
            applyPatchToWorkspace = { emptyList() },
            publishAndVerifyCi = { _, _, _ -> publishCalled = true; error("Should not publish") },
        )
        val outcome = useCase.execute("Do nothing", "test", "repo", "openrouter/free", sampleFiles)
        assertFalse(outcome.succeeded)
        assertFalse(publishCalled)
        assertEquals("NO_CHANGES", outcome.ciStatus)
    }
}