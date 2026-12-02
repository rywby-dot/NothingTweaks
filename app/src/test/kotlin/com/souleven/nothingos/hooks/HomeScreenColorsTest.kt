package com.souleven.nothingos.hooks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeScreenColorsTest {
    @Test
    fun choosesReadableIconForegroundForDarkLightAndSaturatedBackgrounds() {
        assertEquals(-1, HomeScreenColors.foreground(0xFF000000.toInt()))
        assertEquals(-1, HomeScreenColors.foreground(0xFF0000FF.toInt()))
        assertEquals(0xFF000000.toInt(), HomeScreenColors.foreground(0xFFFF0000.toInt()))
        assertEquals(0xFF000000.toInt(), HomeScreenColors.foreground(-1))
        assertEquals(0xFF000000.toInt(), HomeScreenColors.foreground(0xFF00FF00.toInt()))
    }

    @Test
    fun changesWidgetSurfacesAndMatchingTextWithoutChangingAccents() {
        val background = 0xFF123456.toInt()
        assertEquals(background, HomeScreenColors.widgetColor("surface_container_high", background, true))
        assertEquals(-1, HomeScreenColors.widgetColor("on_surface_dark", background, true))
        for (role in listOf("primary", "error", "accent1_200", "on_primary", "image_background", "container_unknown")) {
            assertNull(role, HomeScreenColors.widgetColor(role, background, true))
        }
    }

    @Test
    fun legacyWidgetPaletteRespectsThemeAndKeepsTextContrasting() {
        val background = 0xFFAAEEFF.toInt()
        assertEquals(background, HomeScreenColors.widgetColor("neutral1_900", background, true))
        assertEquals(0xFF000000.toInt(), HomeScreenColors.widgetColor("neutral1_100", background, true))
        assertEquals(background, HomeScreenColors.widgetColor("neutral1_100", background, false))
        assertEquals(0xFF000000.toInt(), HomeScreenColors.widgetColor("neutral1_900", background, false))
        assertNull(HomeScreenColors.widgetColor("neutral2_900", background, true))
    }

    @Test
    fun onlyThreeIndependentHomeColorKeysAreRecognized() {
        assertEquals(3, HomeScreenColors.KEYS.distinct().size)
        HomeScreenColors.KEYS.forEach { assertTrue(HomeScreenColors.isColorKey(it)) }
        assertFalse(HomeScreenColors.isColorKey(MaterialThemeConfig.KEY_SEED))
        assertFalse(HomeScreenColors.isColorKey(null))
    }
}
