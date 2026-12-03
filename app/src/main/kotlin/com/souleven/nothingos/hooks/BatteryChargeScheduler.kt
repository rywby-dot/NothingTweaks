package com.souleven.nothingos.hooks

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.os.Handler
import android.os.HandlerThread
import android.net.Uri
import android.provider.Settings
import com.souleven.nothingos.MainHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import java.time.ZoneId

internal class BatteryChargeScheduler(
    private val context: Context,
    private val prefs: Prefs,
    private val onChanged: () -> Unit
) {
    companion object {
        private const val ACTION_REFRESH = "com.souleven.nothingos.BATTERY_CAP_SCHEDULE"
        private const val SETTING_RELEASED_UNTIL = "nothing_tweaks_battery_cap_released_until"
        private const val SETTING_SKIPPED_UNTIL = "nothing_tweaks_battery_cap_skipped_until"
        private const val ACTION_SKIP = "com.souleven.nothingos.BATTERY_CAP_SKIP_ONCE"
        private const val EXTRA_WINDOW_END = "window_end"

        fun skipIntent(context: Context, windowEnd: Long): PendingIntent = PendingIntent.getBroadcast(context, 8082,
            Intent(ACTION_SKIP).setPackage("android")
                .setData(Uri.parse("nothingtweaks://charging/skip/$windowEnd"))
                .putExtra(EXTRA_WINDOW_END, windowEnd),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private val handler = Handler(HandlerThread("NothingTweaks-Charging").apply { start() }.looper)
    private val alarmManager = context.getSystemService(AlarmManager::class.java)
    private val alarmIntent = PendingIntent.getBroadcast(context, 8081,
        Intent(ACTION_REFRESH).setPackage("android"), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    private var scheduledAt: Long? = null
    private var releasedUntil = Settings.Global.getLong(context.contentResolver, SETTING_RELEASED_UNTIL, 0L)
    private var skippedUntil = Settings.Global.getLong(context.contentResolver, SETTING_SKIPPED_UNTIL, 0L)
    private var previousConfig: BatteryChargeSchedule.Config? = null

    @Volatile var state = BatteryChargeSchedule.State(false)
        private set

    fun start() {
        val filter = IntentFilter().apply {
            addAction(ACTION_REFRESH)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction("android.intent.action.USER_SWITCHED")
            addAction(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED)
        }
        context.registerReceiver(object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = refresh()
        }, filter, null, handler, Context.RECEIVER_NOT_EXPORTED)
        val skipFilter = IntentFilter(ACTION_SKIP).apply { addDataScheme("nothingtweaks") }
        context.registerReceiver(object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                refresh(intent.getLongExtra(EXTRA_WINDOW_END, 0L))
            }
        }, skipFilter, null, handler, Context.RECEIVER_NOT_EXPORTED)
        val nativeObserver = object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) = refresh()
        }
        for (key in listOf(NothingChargingLimit.SETTING_MODE, NothingChargingLimit.SETTING_CHARGE_FULL)) {
            context.contentResolver.registerContentObserver(Settings.System.getUriFor(key), false, nativeObserver)
        }
        prefs.addListener { refresh() }
        refresh()
    }

    private fun refresh(skipWindowEnd: Long? = null) {
        handler.post {
            try {
                if (!prefs.isLoaded) return@post
                update()
                // A stale notification must never skip a later occurrence of the schedule.
                if (skipWindowEnd != null && state.limitActive && state.windowEnd == skipWindowEnd) {
                    check(Settings.Global.putLong(context.contentResolver, SETTING_SKIPPED_UNTIL, skipWindowEnd))
                    skippedUntil = skipWindowEnd
                    update()
                }
                onChanged()
            } catch (t: Throwable) {
                XposedBridge.log("${MainHook.TAG} [BatteryCap] Schedule update failed: ${t.message}")
            }
        }
    }

    @SuppressLint("MissingPermission") // This code runs in system_server, with the system UID's alarm permissions.
    private fun update() {
        val config = BatteryChargeSchedule.Config(
            enabled = prefs.getBoolean(BatteryCapHooks.KEY_ENABLED, false),
            scheduled = prefs.getBoolean(BatteryChargeSchedule.KEY_SCHEDULE, false),
            start = prefs.getInt(BatteryChargeSchedule.KEY_START, BatteryChargeSchedule.DEFAULT_START),
            end = prefs.getInt(BatteryChargeSchedule.KEY_END, BatteryChargeSchedule.DEFAULT_END),
            releaseBeforeAlarm = prefs.getBoolean(BatteryChargeSchedule.KEY_ALARM, false),
            minutesBeforeAlarm = prefs.getString(BatteryChargeSchedule.KEY_MINUTES,
                BatteryChargeSchedule.DEFAULT_MINUTES.toString()).toIntOrNull() ?: BatteryChargeSchedule.DEFAULT_MINUTES
        )
        val old = previousConfig
        val resetWindow = !config.enabled || !config.scheduled || (old != null &&
            (old.start != config.start || old.end != config.end || old.scheduled != config.scheduled))
        val resetAlarm = resetWindow || (old != null &&
            (old.releaseBeforeAlarm != config.releaseBeforeAlarm || old.minutesBeforeAlarm != config.minutesBeforeAlarm))
        val nextState = BatteryChargeSchedule.evaluate(config, System.currentTimeMillis(), ZoneId.systemDefault(),
            nextAlarm(), if (resetAlarm) 0L else releasedUntil, if (resetWindow) 0L else skippedUntil)
        previousConfig = config
        state = nextState
        if (skippedUntil != 0L && (resetWindow || skippedUntil != state.windowEnd)) {
            check(Settings.Global.putLong(context.contentResolver, SETTING_SKIPPED_UNTIL, 0L))
            skippedUntil = 0L
        }
        if (releasedUntil != state.releasedUntil) {
            releasedUntil = state.releasedUntil
            Settings.Global.putLong(context.contentResolver, SETTING_RELEASED_UNTIL, releasedUntil)
        }
        if (scheduledAt != state.nextTransition) {
            alarmManager.cancel(alarmIntent)
            scheduledAt = null
            state.nextTransition?.let {
                // Runs as system_server: exact wakeups also work while the phone is in Doze.
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, it, alarmIntent)
                scheduledAt = it
            }
        }
    }

    private fun nextAlarm(): Long? {
        return try {
            val user = XposedHelpers.callStaticMethod(Class.forName("android.app.ActivityManager"), "getCurrentUser") as Int
            (XposedHelpers.callMethod(alarmManager, "getNextAlarmClock", user) as? AlarmManager.AlarmClockInfo)?.triggerTime
        } catch (_: Throwable) {
            alarmManager.nextAlarmClock?.triggerTime
        }
    }
}
