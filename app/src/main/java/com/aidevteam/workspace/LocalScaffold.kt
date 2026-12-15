package com.aidevteam.workspace

/**
 * Builds a small, reviewable file set without calling a model.
 * Used when the user has no provider key, or asks for a known starter.
 * It never emits secrets, env files, or keystores.
 */
object LocalScaffold {
    data class Proposal(
        val title: String,
        val summary: String,
        val changes: List<ProposedFileChange>
    )

    fun propose(request: String): Proposal {
        val text = request.trim()
        require(text.isNotEmpty()) { "درخواست ساخت خالی است." }
        val kind = when {
            Regex("fastapi|python|پایتون", RegexOption.IGNORE_CASE).containsMatchIn(text) -> "python"
            Regex("kotlin|android|اندروید|compose", RegexOption.IGNORE_CASE).containsMatchIn(text) -> "android"
            else -> "note"
        }
        val changes = when (kind) {
            "python" -> listOf(
                file(
                    "app/main.py",
                    """
                    from fastapi import FastAPI

                    app = FastAPI(title="Local service")

                    @app.get("/api/health")
                    def health():
                        return {"status": "ok"}
                    """.trimIndent() + "\n",
                    "سرویس FastAPI با مسیر سلامت"
                ),
                file("requirements.txt", "fastapi>=0.115\nuvicorn>=0.32\n", "وابستگی اجرای محلی")
            )
            "android" -> listOf(
                file(
                    "notes/ScreenSketch.kt",
                    """
                    package lab.notes

                    data class ScreenSketch(
                        val title: String = "AI DevTeam",
                        val needsUserApproval: Boolean = true
                    )
                    """.trimIndent() + "\n",
                    "طرح Kotlin قابل کپی؛ این پیشنهاد APK نمی‌سازد"
                )
            )
            else -> listOf(
                file(
                    "docs/request.md",
                    "# درخواست\n\n${text.take(4000)}\n",
                    "ثبت متن درخواست داخل فضای کاری"
                )
            )
        }
        changes.forEach { WorkspacePolicy.validatePath(it.path) }
        check(changes.none { WorkspacePolicy.isSensitivePath(it.path) })
        return Proposal(
            title = when (kind) {
                "python" -> "سرویس پایتون محلی"
                "android" -> "طرح اندروید"
                else -> "یادداشت پروژه"
            },
            summary = "این فایل‌ها بدون مدل ابری ساخته شدند و هنوز build یا تست نشده‌اند. ${text.take(180)}",
            changes = changes
        )
    }

    private fun file(path: String, content: String, summary: String) = ProposedFileChange(
        path = path,
        operation = FileOperation.CREATE,
        content = content,
        summary = summary,
        risk = ReviewRisk.LOW
    )
}
