package com.souleven.nothingos.hooks

internal object NothingChargingLimit {
    const val SETTING_MODE = "nt_battery_health"
    const val SETTING_CHARGE_FULL = "charging_full_action_clicked"

    // Nothing OS 5 stores its manual limits as modes 2, 3 and 4, rather than percentages.
    // Mode 0 is normal charging; mode 1 is the stock smart charging algorithm.
    fun permitsCharging(mode: Int, level: Int, chargeFull: Boolean = false): Boolean = chargeFull || when (mode) {
        2 -> level < 70
        3 -> level < 80
        4 -> level < 90
        else -> true
    }
}
