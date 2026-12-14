package com.aidevteam.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpecialistRegistryTest {
    @Test
    fun managerIsAvailableButNeverRunsAsItsOwnSpecialist() {
        assertNotNull(SpecialistRegistry.byId("manager"))
        val chosen = SpecialistRegistry.chooseFor("Build a project")
        assertFalse(chosen.any { it.id == "manager" })
    }

    @Test
    fun androidApplicationSelectsRelevantExperts() {
        val chosenIds = SpecialistRegistry.chooseFor("یک اپلیکیشن بومی اندروید با رابط زیبا بساز")
            .map { it.id }
        assertTrue(chosenIds.contains("android"))
        assertTrue(chosenIds.contains("designer"))
        assertTrue(chosenIds.contains("qa"))
    }

    @Test
    fun generalRequestKeepsCoreEngineeringAndQualityRoles() {
        val chosenIds = SpecialistRegistry.chooseFor("Create a small software project")
            .map { it.id }
        assertTrue(chosenIds.contains("architect"))
        assertTrue(chosenIds.contains("developer"))
        assertTrue(chosenIds.contains("qa"))
    }
}
