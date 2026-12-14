package com.aidevteam.offline

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceMemoryStatusTest {
    @Test
    fun permitsInferenceOnlyWithEnoughTotalAndAvailableMemory() {
        val recommended = 2300L * 1024L * 1024L
        val enough = DeviceMemoryStatus(
            totalBytes = 8L * 1024L * 1024L * 1024L,
            availableBytes = recommended + 256L * 1024L * 1024L,
            lowMemory = false,
            suggestedMinimumAvailableBytes = recommended
        )
        assertTrue(enough.canAttemptInference)
    }

    @Test
    fun blocksInferenceWhenAvailableRamIsBelowRecommendation() {
        val recommended = 2300L * 1024L * 1024L
        val lowAvailable = DeviceMemoryStatus(
            totalBytes = 8L * 1024L * 1024L * 1024L,
            availableBytes = recommended - 1L,
            lowMemory = false,
            suggestedMinimumAvailableBytes = recommended
        )
        assertFalse(lowAvailable.canAttemptInference)
    }

    @Test
    fun blocksInferenceOnLowRamDevicesOrSystemLowMemoryState() {
        val recommended = 2300L * 1024L * 1024L
        val lowRamDevice = DeviceMemoryStatus(
            totalBytes = 3L * 1024L * 1024L * 1024L,
            availableBytes = recommended + 512L * 1024L * 1024L,
            lowMemory = false,
            suggestedMinimumAvailableBytes = recommended
        )
        val systemLowMemory = DeviceMemoryStatus(
            totalBytes = 8L * 1024L * 1024L * 1024L,
            availableBytes = recommended + 512L * 1024L * 1024L,
            lowMemory = true,
            suggestedMinimumAvailableBytes = recommended
        )
        assertFalse(lowRamDevice.canAttemptInference)
        assertFalse(systemLowMemory.canAttemptInference)
    }
}
