package com.souleven.nothingos.hooks

object ReverseCharging {
    const val KEY_ENABLED = "pref_reverse_charging_override"
    const val KEY_LEVEL = "pref_reverse_charging_level"
    const val SETTING_LEVEL = "nt_reverse_charging_limiting_level"
    const val SETTING_BACKUP = "nothing_tweaks_reverse_charging_original_level"
    const val UNSET = "unset"

    fun threshold(level: Int): Int = level.coerceIn(0, 99)

    fun restoreValue(backup: String): String? = if (backup == UNSET) null else
        backup.toIntOrNull()?.takeIf { it in 0..100 }?.toString() ?: "30"
}
