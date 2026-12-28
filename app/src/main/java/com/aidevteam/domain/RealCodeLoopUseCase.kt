package com.aidevteam.domain

class RealCodeLoopUseCase(
    private val generateCodePatch: suspend (prompt: String, modelId: String) -> String,
    private val applyPatchToWorkspace: suspend (patchText: String) -> List<String>,
    private val publishAndVerifyCi: suspend (owner: String, repo: String, commitMessage: String) -> CiVerificationResult,
) {
    data class CiVerificationResult(val branchName: String, val prUrl: String, val status: String, val failureLogs: String? = null)
    data class LoopOutcome(val succeeded: Boolean, val changedFiles: List<String>, val prUrl: String, val ciStatus: String, val attempts: Int, val message: String)

    suspend fun execute(
        userGoal: String, repoOwner: String, repoName: String, modelId: String,
        relevantFilesSnapshot: Map<String, String>, maxRepairAttempts: Int = 1,
    ): LoopOutcome {
        require(userGoal.isNotBlank()) { "User goal must not be blank." }
        require(relevantFilesSnapshot.isNotEmpty()) { "Provide at least one real file from the workspace so the model does not hallucinate." }
        require(maxRepairAttempts >= 0) { "Repair attempts cannot be negative." }
        var attempt = 0
        var lastFailureLog: String? = null
        while (true) {
            attempt++
            val prompt = buildStrictCoderPrompt(userGoal, relevantFilesSnapshot, lastFailureLog)
            val changedFiles = applyPatchToWorkspace(generateCodePatch(prompt, modelId))
            if (changedFiles.isEmpty()) return LoopOutcome(false, emptyList(), "", "NO_CHANGES", attempt, "Model produced no applicable file changes.")
            val ci = publishAndVerifyCi(repoOwner, repoName, "ai-devteam: $userGoal (attempt $attempt)")
            when (ci.status) {
                "PASSED" -> return LoopOutcome(true, changedFiles, ci.prUrl, ci.status, attempt, "PR created and CI passed.")
                "NO_WORKFLOW" -> return LoopOutcome(false, changedFiles, ci.prUrl, ci.status, attempt, "PR created, but no CI workflow was found; verification is incomplete.")
            }
            if (attempt > maxRepairAttempts || ci.failureLogs.isNullOrBlank()) {
                return LoopOutcome(false, changedFiles, ci.prUrl, ci.status, attempt, "CI failed (\${ci.status}). Inspect PR and logs.")
            }
            lastFailureLog = ci.failureLogs
        }
    }

    private fun buildStrictCoderPrompt(userGoal: String, files: Map<String, String>, previousCiError: String?): String = buildString {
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