package com.aidevteam.domain

object StrictPatchParser {
    data class FilePatch(val path: String, val content: String)
    private val BLOCKED_SEGMENTS = setOf(".git", ".env", "keystore", "local.properties", "id_rsa")
    private val FILE_BLOCK_REGEX = Regex(
        pattern = """===\s*FILE:\s*([^\n=]+?)\s*===\r?\n(.*?)(?=\r?\n===\s*(?:END\s+FILE|FILE:)|\z)""",
        options = setOf(RegexOption.DOT_MATCHES_ALL),
    )
    private val FENCE_HEADER_REGEX = Regex(
        pattern = """\`\`\`[a-zA-Z0-9_-]*\r?\n(?://|#|--)\s*(?:file|path):\s*([^\r\n]+)\r?\n(.*?)\`\`\`""",
        options = setOf(RegexOption.DOT_MATCHES_ALL),
    )

    fun parse(rawModelOutput: String): List<FilePatch> {
        if (rawModelOutput.isBlank()) return emptyList()
        val collected = linkedMapOf<String, String>()
        FILE_BLOCK_REGEX.findAll(rawModelOutput).forEach { match ->
            val path = sanitizePath(match.groupValues[1]) ?: return@forEach
            val body = stripOuterMarkdownFence(match.groupValues[2].trimEnd())
            if (body.isNotBlank()) collected[path] = body + "\n"
        }
        if (collected.isEmpty()) {
            FENCE_HEADER_REGEX.findAll(rawModelOutput).forEach { match ->
                val path = sanitizePath(match.groupValues[1]) ?: return@forEach
                val body = match.groupValues[2].trimEnd()
                if (body.isNotBlank()) collected[path] = body + "\n"
            }
        }
        return collected.entries.map { FilePatch(it.key, it.value) }
    }

    fun sanitizePath(rawPath: String): String? {
        val candidate = rawPath.trim()
        if (candidate.isBlank() || candidate.contains('\u0000')) return null
        // Reject absolute paths before separator normalization.
        if (candidate.startsWith("/") || candidate.startsWith("\\\\") ||
            Regex("^[A-Za-z]:").containsMatchIn(candidate)
        ) return null

        val segments = candidate.replace('\\', '/').split('/')
        if (segments.any { it.isBlank() || it == ".." }) return null
        val safeSegments = segments.filterNot { it == "." }
        if (safeSegments.isEmpty()) return null
        val lowerSegments = safeSegments.map { it.lowercase() }
        if (lowerSegments.any { seg ->
                BLOCKED_SEGMENTS.any { blocked -> seg == blocked || seg.startsWith(".env") }
            }
        ) return null
        return safeSegments.joinToString("/")
    }

    private fun stripOuterMarkdownFence(text: String): String {
        val trimmed = text.trim()
        if (!trimmed.startsWith("\`\`\`")) return text
        val firstNewline = trimmed.indexOf('\n')
        if (firstNewline == -1) return text
        val lastFence = trimmed.lastIndexOf("\`\`\`")
        if (lastFence <= firstNewline) return text
        return trimmed.substring(firstNewline + 1, lastFence).trimEnd()
    }
}