package com.souleven.nothingos.hooks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ImeSpacePolicyTest {
    @Test
    fun onlyGestureNavigationCanLoseTheKeyboardNavigationArea() {
        assertTrue(ImeSpacePolicy.active(true, 2))
        assertFalse(ImeSpacePolicy.active(false, 2))
        assertFalse(ImeSpacePolicy.active(true, 0))
        assertFalse(ImeSpacePolicy.active(true, 1))
    }

    @Test
    fun removesRendererAndSwitcherFlagsButPreservesUnrelatedFlags() {
        for (flags in 0..7) {
            assertEquals(0, ImeSpacePolicy.navFlags(flags, true))
            assertEquals(128, ImeSpacePolicy.navFlags(flags or 128, true))
            assertEquals(flags, ImeSpacePolicy.navFlags(flags, false))
        }
    }

    @Test
    fun configuresBothCaptionRenderingAndKeyboardNavigationInsets() {
        assertEquals(false, ImeSpacePolicy.resourceOverride("config_imeDrawsImeNavBar", true))
        assertEquals(true, ImeSpacePolicy.resourceOverride("config_hideNavBarForKeyboard", true))
    }

    @Test
    fun disabledModeAndUnrelatedResourcesKeepTheirNativeValues() {
        assertNull(ImeSpacePolicy.resourceOverride("config_imeDrawsImeNavBar", false))
        assertNull(ImeSpacePolicy.resourceOverride("config_hideNavBarForKeyboard", false))
        for (resource in listOf("config_showNavigationBar", "config_supportAutoRotation", "config_enableWallpaperService")) {
            assertNull(ImeSpacePolicy.resourceOverride(resource, true))
        }
    }

    @Test
    fun keyboardKeepsItsOwnDecorFitPolicyForReversibleToggling() {
        assertNull(ImeSpacePolicy.resourceOverride("config_hideNavBarForKeyboard", true, true))
        assertEquals(false, ImeSpacePolicy.resourceOverride("config_imeDrawsImeNavBar", true, true))
    }
}
