package com.souleven.nothingos.hooks

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

object BatteryChargeSchedule {
    const val KEY_SCHEDULE = "pref_battery_cap_schedule"
    const val KEY_START = "pref_battery_cap_start"
    const val KEY_END = "pref_battery_cap_end"
    const val KEY_ALARM = "pref_battery_cap_alarm"
    const val KEY_MINUTES = "pref_battery_cap_alarm_minutes"
    const val DEFAULT_START = 22 * 60
    const val DEFAULT_END = 7 * 60
    const val DEFAULT_MINUTES = 60

    data class Config(
        val enabled: Boolean = false,
        val scheduled: Boolean = false,
        val start: Int = DEFAULT_START,
        val end: Int = DEFAULT_END,
        val releaseBeforeAlarm: Boolean = false,
        val minutesBeforeAlarm: Int = DEFAULT_MINUTES
    )

    data class State(
        val limitActive: Boolean,
        val nextTransition: Long? = null,
        val releasedUntil: Long = 0L,
        val windowEnd: Long? = null
    )

    fun evaluate(
        config: Config,
        now: Long,
        zone: ZoneId,
        nextAlarm: Long? = null,
        releasedUntil: Long = 0L,
        skippedUntil: Long = 0L
    ): State {
        if (!config.enabled) return State(false)
        if (!config.scheduled) return State(true)
        if (config.start !in 0..1439 || config.end !in 0..1439 || config.start == config.end) {
            return State(false)
        }

        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        fun at(date: LocalDate, minutes: Int): Long =
            date.atTime(LocalTime.of(minutes / 60, minutes % 60)).atZone(zone).toInstant().toEpochMilli()

        // Build each occurrence from local dates, rather than adding 24 hours across DST changes.
        for (offset in -1L..1L) {
            val date = today.plusDays(offset)
            val start = at(date, config.start)
            val end = at(if (config.end < config.start) date.plusDays(1) else date, config.end)
            if (now < start) return State(false, start)
            if (now >= end) continue

            if (skippedUntil == end) return State(false, end, windowEnd = end)
            if (config.releaseBeforeAlarm && releasedUntil == end) return State(false, end, end, end)
            val cutoff = nextAlarm?.takeIf { config.releaseBeforeAlarm && it > now && it >= start }
                ?.minus(config.minutesBeforeAlarm.coerceIn(1, 1440) * 60_000L)
            if (cutoff != null && cutoff < end) {
                if (now >= cutoff) return State(false, end, end, end)
                return State(true, cutoff, windowEnd = end)
            }
            return State(true, end, windowEnd = end)
        }
        return State(false)
    }

    fun shouldPause(level: Int, cap: Int, wasPaused: Boolean, scheduled: Boolean): Boolean {
        val threshold = cap.coerceIn(1, 100)
        val hysteresis = if (scheduled) 1 else 2
        return level >= threshold || (wasPaused && level > threshold - hysteresis)
    }
}
