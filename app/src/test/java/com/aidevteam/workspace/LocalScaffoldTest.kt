package com.aidevteam.workspace

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalScaffoldTest {
    @Test
    fun pythonRequestCreatesHealthServiceWithoutSecrets() {
        val proposal = LocalScaffold.propose("یک سرویس Python FastAPI با health بساز")
        val paths = proposal.changes.map { it.path }
        assertTrue(paths.contains("app/main.py"))
        assertTrue(paths.contains("requirements.txt"))
        assertTrue(proposal.changes.all { it.operation == FileOperation.CREATE })
        assertTrue(proposal.changes.none { WorkspacePolicy.isSensitivePath(it.path) })
        assertTrue(proposal.changes.first { it.path == "app/main.py" }.content.contains("/api/health"))
    }

    @Test
    fun refusesEmptyRequest() {
        val failed = runCatching { LocalScaffold.propose("   ") }
        assertFalse(failed.isSuccess)
    }

    @Test
    fun plainRequestBecomesANote() {
        val proposal = LocalScaffold.propose("یادداشت معماری برای صف تأیید")
        assertEquals("docs/request.md", proposal.changes.single().path)
    }
}
