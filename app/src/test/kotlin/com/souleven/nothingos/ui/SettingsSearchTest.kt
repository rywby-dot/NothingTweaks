package com.souleven.nothingos.ui

import org.junit.Assert.*
import org.junit.Test

class SettingsSearchTest {
    private val entries = listOf(
        SettingSearchEntry("charge", "Charging limit", "Pause charging at a selected percentage", "battery", "Battery & Charging"),
        SettingSearchEntry("clock", "Show seconds", "Status bar clock", "status", "Status bar"),
        SettingSearchEntry("monet", "System colors (Monet)", "Follow the Material palette", "app", "App settings"),
        SettingSearchEntry("accent", "Akzentfarbe", "Eigene Farbe wählen", "app", "Darstellung")
    )

    @Test fun multipleWordsMatchAcrossSettingDescriptionAndCategory() {
        assertEquals(listOf("clock"), filterSettings(entries, "STATUS seconds").map { it.key })
        assertEquals(listOf("charge"), filterSettings(entries, "percentage battery").map { it.key })
    }

    @Test fun appAppearanceAndAccentedTranslationsAreSearchable() {
        assertEquals(listOf("monet"), filterSettings(entries, "monet").map { it.key })
        assertEquals(listOf("accent"), filterSettings(entries, "wahlen").map { it.key })
    }

    @Test fun blankOrUnmatchedQueriesHaveNoResults() {
        assertTrue(filterSettings(entries, "   ").isEmpty())
        assertTrue(filterSettings(entries, "not-a-setting").isEmpty())
    }
}
