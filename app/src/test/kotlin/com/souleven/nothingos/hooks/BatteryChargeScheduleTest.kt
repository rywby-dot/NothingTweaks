package com.souleven.nothingos.hooks

import org.junit.Assert.*
import org.junit.Test
import java.time.ZonedDateTime
import java.time.ZoneId

class BatteryChargeScheduleTest {
    private val zone = ZoneId.of("Europe/Podgorica")
    private val night = BatteryChargeSchedule.Config(enabled = true, scheduled = true)
    private fun time(value: String) = ZonedDateTime.parse(value).toInstant().toEpochMilli()
    private fun state(at: String, config: BatteryChargeSchedule.Config = night, alarm: String? = null, released: Long = 0L) =
        BatteryChargeSchedule.evaluate(config, time(at), zone, alarm?.let(::time), released)

    @Test fun overnightRangeIncludesStartAndExcludesEnd() {
        assertFalse(state("2026-12-02T21:59+01:00").limitActive)
        assertTrue(state("2026-12-02T22:00+01:00").limitActive)
        assertTrue(state("2026-12-03T00:00+01:00").limitActive)
        assertTrue(state("2026-12-03T06:59+01:00").limitActive)
        val end = state("2026-12-03T07:00+01:00")
        assertFalse(end.limitActive)
        assertEquals(time("2026-12-03T22:00+01:00"), end.nextTransition)
    }

    @Test fun daytimeRangeAndNextStart() {
        val config = night.copy(start = 8 * 60, end = 17 * 60)
        assertFalse(state("2026-12-02T07:59+01:00", config).limitActive)
        assertTrue(state("2026-12-02T08:00+01:00", config).limitActive)
        val end = state("2026-12-02T17:00+01:00", config)
        assertFalse(end.limitActive)
        assertEquals(time("2026-12-03T08:00+01:00"), end.nextTransition)
    }

    @Test fun ordinaryCapAndDisabledFeatureDoNotScheduleWakeups() {
        assertEquals(BatteryChargeSchedule.State(true), state("2026-12-02T12:00+01:00", night.copy(scheduled = false)))
        assertEquals(BatteryChargeSchedule.State(false), state("2026-12-02T23:00+01:00", night.copy(enabled = false)))
    }

    @Test fun alarmReleasesAtExactCutoffAndStaysReleasedAfterDismissal() {
        val config = night.copy(releaseBeforeAlarm = true)
        val waiting = state("2026-12-03T05:00+01:00", config, "2026-12-03T06:30+01:00")
        assertTrue(waiting.limitActive)
        assertEquals(time("2026-12-03T05:30+01:00"), waiting.nextTransition)
        val released = state("2026-12-03T05:30+01:00", config, "2026-12-03T06:30+01:00")
        assertFalse(released.limitActive)
        assertEquals(time("2026-12-03T07:00+01:00"), released.releasedUntil)
        assertFalse(state("2026-12-03T06:31+01:00", config, released = released.releasedUntil).limitActive)
        assertTrue(state("2026-12-03T06:31+01:00", config.copy(releaseBeforeAlarm = false),
            released = released.releasedUntil).limitActive)
        assertTrue(state("2026-12-03T22:00+01:00", config, released = released.releasedUntil).limitActive)
    }

    @Test fun alarmAfterRangeCanReleaseEarlyButDistantAndPastAlarmsCannot() {
        val config = night.copy(releaseBeforeAlarm = true)
        assertFalse(state("2026-12-03T06:45+01:00", config, "2026-12-03T07:30+01:00").limitActive)
        assertTrue(state("2026-12-03T06:45+01:00", config, "2026-12-04T07:30+01:00").limitActive)
        assertTrue(state("2026-12-03T06:45+01:00", config, "2026-12-03T05:30+01:00").limitActive)
        assertTrue(state("2026-12-03T06:45+01:00", config).limitActive)
    }

    @Test fun releaseCanCoverEntireRangeAndOneMinuteLeadIsSupported() {
        val config = night.copy(releaseBeforeAlarm = true, minutesBeforeAlarm = 120)
        assertFalse(state("2026-12-02T22:00+01:00", config, "2026-12-02T23:00+01:00").limitActive)
        val one = state("2026-12-02T22:00+01:00", config.copy(minutesBeforeAlarm = 1), "2026-12-02T23:00+01:00")
        assertTrue(one.limitActive)
        assertEquals(time("2026-12-02T22:59+01:00"), one.nextTransition)
    }

    @Test fun daylightSavingAndTimezoneUseLocalWallClock() {
        val spring = state("2026-03-29T01:30+01:00")
        assertTrue(spring.limitActive)
        assertEquals(time("2026-03-29T07:00+02:00"), spring.nextTransition)
        val autumn = state("2026-10-25T02:30+02:00")
        assertTrue(autumn.limitActive)
        assertEquals(time("2026-10-25T07:00+01:00"), autumn.nextTransition)
        val sameInstant = time("2026-12-02T22:30+01:00")
        assertFalse(BatteryChargeSchedule.evaluate(night, sameInstant, ZoneId.of("UTC")).limitActive)
        assertTrue(BatteryChargeSchedule.evaluate(night, sameInstant, zone).limitActive)
    }

    @Test fun invalidRangesDoNotPauseCharging() {
        for (config in listOf(night.copy(start = 420), night.copy(start = -1), night.copy(end = 1440))) {
            assertEquals(BatteryChargeSchedule.State(false), state("2026-12-02T23:00+01:00", config))
        }
    }

    @Test fun aboveLimitPausesAndScheduledChargingResumesAsSoonAsBelowLimit() {
        assertTrue(BatteryChargeSchedule.shouldPause(90, 80, false, true))
        assertTrue(BatteryChargeSchedule.shouldPause(80, 80, false, true))
        assertFalse(BatteryChargeSchedule.shouldPause(79, 80, true, true))
        assertTrue(BatteryChargeSchedule.shouldPause(79, 80, true, false))
        assertFalse(BatteryChargeSchedule.shouldPause(78, 80, true, false))
        assertFalse(BatteryChargeSchedule.shouldPause(99, 100, false, true))
    }

    @Test fun releasingNightLimitDoesNotResumeAboveNothingOsLimit() {
        val released = state("2026-12-03T07:00+01:00")
        assertFalse(released.limitActive)
        for ((mode, level) in listOf(2 to 70, 3 to 80, 4 to 90)) {
            assertFalse(NothingChargingLimit.permitsCharging(mode, level))
            assertFalse(NothingChargingLimit.permitsCharging(mode, level + 1))
            assertTrue(NothingChargingLimit.permitsCharging(mode, level - 1))
            assertTrue(NothingChargingLimit.permitsCharging(mode, level + 1, chargeFull = true))
        }
        // Switching the native manual limit off allows our outstanding pause to be released.
        assertTrue(NothingChargingLimit.permitsCharging(0, 95))
        assertTrue(NothingChargingLimit.permitsCharging(1, 95))
    }

    @Test fun skippingOvernightRangeSurvivesMidnightAndDoesNotSkipTomorrow() {
        val end = time("2026-12-03T07:00+01:00")
        for (at in listOf("2026-12-02T22:30+01:00", "2026-12-03T00:00+01:00", "2026-12-03T06:59+01:00")) {
            // A fresh evaluation with the persisted timestamp also models a restart.
            val skipped = BatteryChargeSchedule.evaluate(night, time(at), zone, skippedUntil = end)
            assertFalse(skipped.limitActive)
            assertEquals(end, skipped.windowEnd)
            assertEquals(end, skipped.nextTransition)
        }
        val outside = BatteryChargeSchedule.evaluate(night, end, zone, skippedUntil = end)
        assertNull(outside.windowEnd)
        val tomorrow = BatteryChargeSchedule.evaluate(night, time("2026-12-03T22:00+01:00"), zone, skippedUntil = end)
        assertTrue(tomorrow.limitActive)
        assertNotEquals(end, tomorrow.windowEnd)
    }

    @Test fun skippingWorksWithoutAlarmAndRemainsAfterAlarmOptionsChange() {
        val end = time("2026-12-03T07:00+01:00")
        for (alarm in listOf(false, true)) {
            val state = BatteryChargeSchedule.evaluate(night.copy(releaseBeforeAlarm = alarm),
                time("2026-12-03T01:00+01:00"), zone, time("2026-12-03T06:00+01:00"), skippedUntil = end)
            assertFalse(state.limitActive)
            assertEquals(end, state.nextTransition)
        }
    }

    @Test fun skipDoesNotDisableOrdinaryCapOrAChangedWindow() {
        val end = time("2026-12-03T07:00+01:00")
        val now = time("2026-12-03T01:00+01:00")
        assertTrue(BatteryChargeSchedule.evaluate(night.copy(scheduled = false), now, zone, skippedUntil = end).limitActive)
        assertTrue(BatteryChargeSchedule.evaluate(night.copy(end = 8 * 60), now, zone, skippedUntil = end).limitActive)
        assertEquals(BatteryChargeSchedule.State(false), BatteryChargeSchedule.evaluate(night.copy(enabled = false),
            now, zone, skippedUntil = end))
    }
}
