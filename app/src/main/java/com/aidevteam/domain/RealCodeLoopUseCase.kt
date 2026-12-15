package com.aidevteam.domain

class RealCodeLoopUseCase(
    private val generateCodePatch: suspend (prompt: String, modelId: String) -> String,
    private val applyPatchToWorkspace: suspend (patchText: String) -> List<String>,
    private val publishAndVerifyCi: suspend (
        owner: String,
        repo: String,
        commitMessage: String,
    ) -> CiVerificationResult,
) {
    data class CiVerificationResult(
        val branchName: String,
        val prUrl: String,
        val status: String,
        val failureLogs: String? = null,
    )

    data class LoopOutcome(
        val succeeded: Boolean,
        val changedFiles: List<String>,
        val prUrl: String,
        val ciStatus: String,
        val attempts: Int,
        val message: String,
    )

    suspend fun execute(
        userGoal: String,
        repoOwner: String,
        repoName: String,
        modelId: String,
        relevantFilesSnapshot: Map<String, String>,
        maxRepairAttempts: Int = 1,
    ): LoopOutcome {
        require(userGoal.isNotBlank()) { "User goal must not be blank." }
        require(relevantFilesSnapshot.isNotEmpty()) {
            "Provide at least one real file from the workspace so the model does not hallucinate."
        }

        var attempt = 0
        var lastFailureLog: String? = null

        while (true) {
            attempt++
            val prompt = buildStrictCoderPrompt(
                userGoal = userGoal,
                files = relevantFilesSnapshot,
                previousCiError = lastFailureLog,
            )

            val rawPatch = generateCodePatch(prompt, modelId)
            val changedFiles = applyPatchToWorkspace(rawPatch)
            if (changedFiles.isEmpty()) {
                return LoopOutcome(
                    succeeded = false,
                    changedFiles = emptyList(),
                    prUrl = "",
                    ciStatus = "NO_CHANGES",
                    attempts = attempt,
                    message = "Model produced no applicable file changes.",
                )
            }

            val ci = publishAndVerifyCi(
                repoOwner,
                repoName,
                "ai-devteam: $userGoal (attempt $attempt)",
            )

            if (ci.status == "PASSED" || ci.status == "NO_WORKFLOW") {
                return LoopOutcome(
                    succeeded = true,
                    changedFiles = changedFiles,
                    prUrl = ci.prUrl,
                    ciStatus = ci.status,
                    attempts = attempt,
                    message = "PR created and verified (${ci.status}).",
                )
            }

            if (attempt > maxRepairAttempts || ci.failureLogs.isNullOrBlank()) {
                return LoopOutcome(
                    succeeded = false,
                    changedFiles = changedFiles,
                    prUrl = ci.prUrl,
                    ciStatus = ci.status,
                    attempts = attempt,
                    message = "CI failed (${ci.status}). Inspect PR and logs.",
                )
            }

            lastFailureLog = ci.failureLogs
        }
    }

    private fun buildStrictCoderPrompt(
        userGoal: String,
        files: Map<String, String>,
        previousCiError: String?,
    ): String = buildString {
        appendLine("You are a senior software engineer. Output ONLY concrete file changes—no summaries, no prose reports, no placeholders, no TODO stubs.")
        appendLine()
        appendLine("GOAL:")
        appendLine(userGoal.trim())
        appendLine()
        if (!previousCiError.isNullOrBlank()) {
            appendLine("PREVIOUS CI BUILD/TEST FAILURE LOG (FIX THIS EXACT ERROR):")
            appendLine(previousCiError.take(4000))
            appendLine()
        }
        appendLine("CURRENT REAL FILES:")
        files.forEach { (path, content) ->
            appendLine("=== FILE: $path ===")
            appendLine(content.take(6000))
        }
    }
}
