package com.aidevteam.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpecialistRegistryTest {
    @Test
    fun managerExistsAndIsNotSelectedAsAWorker() {
        assertNotNull(SpecialistRegistry.byId("manager"))
        val selected = SpecialistRegistry.chooseFor("Build a general software project")
        assertFalse(selected.any { it.id == "manager" })
    }

    @Test
    fun androidProjectSelectsRelevantSpecialists() {
        val selected = SpecialistRegistry.chooseFor("یک اپلیکیشن بومی اندروید با رابط زیبا بساز")
            .map { it.id }
        assertTrue(selected.contains("architect"))
        assertTrue(selected.contains("developer"))
        assertTrue(selected.contains("android"))
        assertTrue(selected.contains("designer"))
        assertTrue(selected.contains("qa"))
    }

    @Test
    fun securityKeywordsSelectSecuritySpecialist() {
        val selected = SpecialistRegistry.chooseFor("Configure OAuth login and secure API tokens")
            .map { it.id }
        assertTrue(selected.contains("security"))
        assertTrue(selected.contains("qa"))
    }

    @Test
    fun roleIdentifiersAreUniqueAndEveryRoleHasSystemPrompt() {
        val all = SpecialistRegistry.all
        assertEquals(all.size, all.map { it.id }.distinct().size)
        all.forEach { role ->
            assertTrue(role.id.isNotBlank())
            assertTrue(role.title.isNotBlank())
            assertTrue(role.systemPrompt.isNotBlank())
        }
    }
}
