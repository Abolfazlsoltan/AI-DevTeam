package com.aidevteam.domain

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentOrchestratorTest {
    @Test
    fun `uses manager plan and synthesizes specialist output`() = runBlocking {
        val gateway = FakeCompletionGateway(
            planning = """{"tasks":[
                {"specialist":"architect","task":"طراحی معماری","deliverable":"سند معماری"},
                {"specialist":"qa","task":"تعریف تست‌ها","deliverable":"سناریوهای تست"}
            ]}"""
        )
        val orchestrator = AgentOrchestrator(gateway)
        val progress = mutableListOf<AgentProgress>()

        val report = orchestrator.runProject(
            request = "یک اپلیکیشن اندروید بساز",
            token = "",
            modelPool = listOf("fake/model"),
            parallelism = 2,
            onProgress = { progress += it }
        )

        assertEquals("گزارش نهایی", report.finalReport)
        assertEquals(4, gateway.requests.size)
        assertTrue(report.agents.any { it.role.id == "architect" && it.status == AgentStatus.COMPLETED })
        assertTrue(report.agents.any { it.role.id == "qa" && it.status == AgentStatus.COMPLETED })
        assertTrue(progress.any { it.role.id == "manager" && it.status == AgentStatus.COMPLETED })
    }

    @Test
    fun `falls back to registry when planner returns invalid json`() = runBlocking {
        val gateway = FakeCompletionGateway(planning = "این یک برنامه معتبر نیست")
        val orchestrator = AgentOrchestrator(gateway)

        val report = orchestrator.runProject(
            request = "یک اپلیکیشن اندروید با دیتابیس و امنیت",
            token = "",
            modelPool = listOf("fake/model"),
            parallelism = 4,
            onProgress = {}
        )

        assertEquals("گزارش نهایی", report.finalReport)
        assertTrue(report.agents.any { it.role.id == "architect" })
        assertTrue(report.agents.any { it.role.id == "qa" })
        assertTrue(gateway.requests.size > 2)
    }

    private class FakeCompletionGateway(
        private val planning: String
    ) : CompletionGateway {
        val requests = mutableListOf<CompletionRequest>()

        override suspend fun complete(request: CompletionRequest): ModelCompletion {
            requests += request
            val content = when {
                request.maxTokens == 1100 -> planning
                request.systemPrompt.contains("گزارش متخصصان") -> "گزارش نهایی"
                else -> "خروجی متخصص"
            }
            return ModelCompletion("fake/model", content)
        }
    }
}
