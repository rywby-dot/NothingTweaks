package com.souleven.nothingos.ui

import org.junit.Assert.*
import org.junit.Test

class AppAppearanceTest {
    @Test fun customAccentAcceptsRgbWithOrWithoutHash() {
        assertEquals("#12ABEF", AppAppearance.normalizeAccent("  #12abef  "))
        assertEquals("#000000", AppAppearance.normalizeAccent("000000"))
        assertEquals("#FFFFFF", AppAppearance.normalizeAccent("ffffff"))
    }

    @Test fun alphaAndMalformedInputsAreRejectedForAppAccent() {
        for (value in listOf("", "#FFF", "#80123456", "#GG0000", "##123456", "12 456")) {
            assertNull(value, AppAppearance.normalizeAccent(value))
        }
    }

    @Test fun seedIsOpaqueAndInvalidStoredValuesFallBackToNothingRed() {
        assertEquals(0xFF123456.toInt(), AppAppearance.seed("#123456"))
        assertEquals(0xFF000000.toInt(), AppAppearance.seed("#000000"))
        assertEquals(0xFFD71921.toInt(), AppAppearance.seed(""))
        assertEquals(0xFFD71921.toInt(), AppAppearance.seed("#80123456"))
    }
}
