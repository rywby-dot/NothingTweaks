package com.souleven.nothingos.hooks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReverseChargingTest {
    @Test
    fun zeroDisablesThePercentageCutoff() {
        assertEquals(0, ReverseCharging.threshold(0))
        assertEquals(0, ReverseCharging.threshold(-1))
    }

    @Test
    fun acceptsIndividualPercentagesOutsideTheStockRange() {
        for (level in listOf(1, 5, 17, 29, 30, 40, 50, 75, 99)) {
            assertEquals(level, ReverseCharging.threshold(level))
        }
        assertEquals(99, ReverseCharging.threshold(1000))
    }

    @Test
    fun restoresTheOriginalChoiceRatherThanAlwaysResettingToThirty() {
        for (level in listOf("0", "30", "40", "50", "75", "100")) {
            assertEquals(level, ReverseCharging.restoreValue(level))
        }
    }

    @Test
    fun restoresAnAbsentSettingAndRejectsCorruptBackupValues() {
        assertNull(ReverseCharging.restoreValue(ReverseCharging.UNSET))
        for (value in listOf("", "invalid", "-10", "101")) {
            assertEquals("30", ReverseCharging.restoreValue(value))
        }
    }
}
