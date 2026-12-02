package com.souleven.nothingos.hooks

import org.junit.Assert.assertEquals
import org.junit.Test

class StatusBarOpacityHooksTest {
    @Test
    fun whiteModeUsesConfiguredOpacity() {
        assertEquals(0, StatusBarOpacityHooks.alpha(0, 0f))
        assertEquals(127, StatusBarOpacityHooks.alpha(50, 0f))
        assertEquals(255, StatusBarOpacityHooks.alpha(100, 0f))
    }

    @Test
    fun darkModeStaysOpaque() {
        for (percent in listOf(0, 20, 50, 100)) {
            assertEquals(255, StatusBarOpacityHooks.alpha(percent, 1f))
        }
    }

    @Test
    fun transitionsAndOutOfRangePreferencesStayBounded() {
        assertEquals(127, StatusBarOpacityHooks.alpha(0, 0.5f))
        assertEquals(0, StatusBarOpacityHooks.alpha(-10, -1f))
        assertEquals(255, StatusBarOpacityHooks.alpha(110, 2f))
    }
}
