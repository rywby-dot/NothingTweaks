package com.souleven.nothingos.hooks

object ImeSpacePolicy {
    const val KEY = "pref_hide_ime_bar"
    private const val IME_NAV_FLAGS = 1 or 2 or 4

    fun active(enabled: Boolean, navigationMode: Int): Boolean = enabled && navigationMode == 2

    fun navFlags(flags: Int, hide: Boolean): Int = if (hide) flags and IME_NAV_FLAGS.inv() else flags

    fun resourceOverride(name: String, hide: Boolean, keyboardProcess: Boolean = false): Boolean? = if (!hide) null else when (name) {
        "config_imeDrawsImeNavBar" -> false
        "config_hideNavBarForKeyboard" -> if (keyboardProcess) null else true
        else -> null
    }
}
