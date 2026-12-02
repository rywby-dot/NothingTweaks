package com.souleven.nothingos.hooks

import org.junit.Assert.*
import org.junit.Test

class MaterialThemeConfigTest {
    @Test
    fun acceptsOpaqueRgbAndAutomaticButRejectsAlphaAndMalformedInput() {
        assertEquals("#12ABEF", MaterialThemeConfig.normalize(" 12abef "))
        assertEquals("", MaterialThemeConfig.normalize("  "))
        assertNull(MaterialThemeConfig.parse(""))
        assertEquals(0xFF000000.toInt(), MaterialThemeConfig.parse("#000000"))
        for (value in listOf("#", "#123", "#80123456", "0x123456", "GGGGGG", "1234567")) {
            assertNull(value, MaterialThemeConfig.normalize(value))
        }
    }

    @Test
    fun partialFamiliesKeepUnspecifiedFamiliesAutomatic() {
        val values = mapOf(MaterialThemeConfig.KEY_MODE to MaterialThemeConfig.MODE_FAMILIES,
            MaterialThemeConfig.Family.SECONDARY.key to "#00FF00",
            MaterialThemeConfig.Family.NEUTRAL.key to "#000000")
        val config = MaterialThemeConfig.fromDraft(true) { values[it].orEmpty() }
        assertNull(config.seed)
        assertEquals(setOf(MaterialThemeConfig.Family.SECONDARY, MaterialThemeConfig.Family.NEUTRAL), config.families.keys)
        assertEquals(0xFF000000.toInt(), config.families[MaterialThemeConfig.Family.NEUTRAL])
    }

    @Test
    fun appliedSnapshotRoundTripsIndependentOfFurtherDraftChanges() {
        val config = MaterialThemeConfig(true, MaterialThemeConfig.MODE_FAMILIES, 0xFF6750A4.toInt(),
            mapOf(MaterialThemeConfig.Family.PRIMARY to 0xFF000000.toInt()), MaterialThemeConfig.AMOLED_ALL)
        assertEquals(config, MaterialThemeConfig.decode(config.encode()))
        assertEquals(MaterialThemeConfig(), MaterialThemeConfig.decode(MaterialThemeConfig().encode()))
        val allFamilies = config.copy(families = MaterialThemeConfig.Family.entries.associateWith { 0xFFFFFFFF.toInt() })
        assertEquals(allFamilies, MaterialThemeConfig.decode(allFamilies.encode()))
    }

    @Test
    fun corruptedOrUnknownSnapshotsSafelyDisableCustomization() {
        for (value in listOf("", "{}", "2|1|seed|off||||||", "1|1|unknown|off||||||",
            "1|1|seed|unknown||||||", "1|1|seed|off|#GGGGGG|||||")) {
            assertFalse(value, MaterialThemeConfig.decode(value).enabled)
        }
    }

    @Test
    fun normalAmoledRetainsTonalCardsAndAccents() {
        val config = MaterialThemeConfig(enabled = true, amoled = MaterialThemeConfig.AMOLED_BACKGROUND)
        assertTrue(config.blackSurface("background"))
        assertTrue(config.blackSurface("surface"))
        assertTrue(config.blackSurface("surface_container_lowest"))
        for (role in listOf("surface_container", "surface_container_highest", "primary_container",
            "primary", "on_surface", "neutral1_900", "widget_background")) {
            assertFalse(role, config.blackSurface(role))
        }
    }

    @Test
    fun strictAmoledCoversCardsLegacyDarkTonesAndNothingSurfaces() {
        val config = MaterialThemeConfig(enabled = true, amoled = MaterialThemeConfig.AMOLED_ALL)
        for (role in listOf("surface_container", "surface_variant", "primary_container", "inverse_surface",
            "neutral1_900", "accent2_700", "widget_background", "shade_active", "surface_effect_0_fallback", "outline")) {
            assertTrue(role, config.blackSurface(role))
        }
        for (role in listOf("on_surface", "primary", "error", "neutral1_100", "accent2_200")) {
            assertFalse(role, config.blackSurface(role))
        }
        for (role in listOf("inverse_on_surface", "on_primary_fixed", "on_primary_container", "on_shade_active")) {
            assertTrue(role, config.needsLightForeground(role))
        }
        assertFalse(config.needsLightForeground("on_primary"))
    }

    @Test
    fun disabledCustomizationAndAmoledOffDoNotOverrideAnyRoles() {
        for (config in listOf(MaterialThemeConfig(amoled = MaterialThemeConfig.AMOLED_ALL),
            MaterialThemeConfig(enabled = true))) {
            assertFalse(config.blackSurface("surface"))
            assertFalse(config.needsLightForeground("inverse_on_surface"))
        }
    }
}
