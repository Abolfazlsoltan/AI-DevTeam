package com.aidevteam.domain

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RealCodeLoopUseCaseTest {

    private val sampleFiles = mapOf("src/App.kt" to "fun greet() = \"hi\"")

    @Test
    fun `succeeds on first attempt when CI passes`() = runBlocking {
        var ciCalled = 0
        val useCase = RealCodeLoopUseCase(
            generateCodePatch = { _, _ -> "=== FILE: src/App.kt ===\nfun greet() = \"hello\"\n" },
            applyPatchToWorkspace = { listOf("src/App.kt") },
            publishAndVerifyCi = { _, _, _ ->
                ciCalled++
                RealCodeLoopUseCase.CiVerificationResult(
                    branchName = "ai-devteam/1",
                    prUrl = "https://github.com/test/repo/pull/1",
                    status = "PASSED",
                )
            },
        )

        val outcome = useCase.execute(
            userGoal = "Update greeting",
            repoOwner = "test",
            repoName = "repo",
            modelId = "openrouter/free",
            relevantFilesSnapshot = sampleFiles,
        )

        assertTrue(outcome.succeeded)
        assertEquals(1, outcome.attempts)
        assertEquals(1, ciCalled)
        assertEquals("https://github.com/test/repo/pull/1", outcome.prUrl)
    }

    @Test
    fun `feeds CI failure logs back into repair attempt and succeeds`() = runBlocking {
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
                if (attemptCount == 1) {
                    RealCodeLoopUseCase.CiVerificationResult(
                        branchName = "ai-devteam/1",
                        prUrl = "https://github.com/test/repo/pull/2",
                        status = "FAILED",
                        failureLogs = "e: src/App.kt:1:15 Unresolved reference: typo",
                    )
                } else {
                    RealCodeLoopUseCase.CiVerificationResult(
                        branchName = "ai-devteam/1",
                        prUrl = "https://github.com/test/repo/pull/2",
                        status = "PASSED",
                    )
                }
            },
        )

        val outcome = useCase.execute(
            userGoal = "Fix greeting",
            repoOwner = "test",
            repoName = "repo",
            modelId = "openrouter/free",
            relevantFilesSnapshot = sampleFiles,
            maxRepairAttempts = 1,
        )

        assertTrue(outcome.succeeded)
        assertEquals(2, outcome.attempts)
        assertTrue(promptsSeen[1].contains("Unresolved reference: typo"))
    }

    @Test
    fun `stops without publishing when model produces no changes`() = runBlocking {
        var publishCalled = false
        val useCase = RealCodeLoopUseCase(
            generateCodePatch = { _, _ -> "No changes needed." },
            applyPatchToWorkspace = { emptyList() },
            publishAndVerifyCi = { _, _, _ ->
                publishCalled = true
                error("Should not publish")
            },
        )

        val outcome = useCase.execute(
            userGoal = "Do nothing",
            repoOwner = "test",
            repoName = "repo",
            modelId = "openrouter/free",
            relevantFilesSnapshot = sampleFiles,
        )

        assertFalse(outcome.succeeded)
        assertFalse(publishCalled)
        assertEquals("NO_CHANGES", outcome.ciStatus)
    }
}
