package com.souleven.nothingos.hooks

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.text.format.DateFormat
import androidx.core.app.NotificationCompat
import com.souleven.nothingos.MainHook
import com.souleven.nothingos.R
import de.robv.android.xposed.XposedBridge
import java.util.Date

internal class BatteryScheduleNotification(private val context: Context) {
    companion object {
        private const val CHANNEL_ID = "battery_charge_schedule"
        private const val NOTIFICATION_ID = 8081
    }

    private data class Content(val cap: Int, val paused: Boolean, val end: Long, val time: String, val locale: String)
    private var shown: Content? = null
    private val module by lazy { context.createPackageContext(MainHook.PKG_SELF, 0) }

    @SuppressLint("MissingPermission", "NotificationPermission") // Posted by system_server, not the module app.
    fun update(active: Boolean, cap: Int, paused: Boolean, windowEnd: Long?) {
        try {
            val manager = context.getSystemService(NotificationManager::class.java)
            if (!active || windowEnd == null) {
                if (shown != null) manager.cancel(NOTIFICATION_ID)
                shown = null
                return
            }
            val time = DateFormat.getTimeFormat(context).format(Date(windowEnd))
            val content = Content(cap, paused, windowEnd, time, module.resources.configuration.locales.toLanguageTags())
            if (content == shown) return

            val channel = NotificationChannel(CHANNEL_ID,
                module.getString(R.string.charging_schedule_notification_channel), NotificationManager.IMPORTANCE_LOW).apply {
                setSound(null, null)
                enableVibration(false)
                enableLights(false)
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
            val text = module.getString(R.string.charging_schedule_notification_text, cap, time)
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_lock_idle_charging)
                .setContentTitle(module.getString(if (paused) R.string.charging_schedule_notification_paused
                    else R.string.charging_schedule_notification_active))
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text + "\n\n" +
                    module.getString(R.string.charging_schedule_notification_details)))
                .addAction(0, module.getString(R.string.charging_schedule_notification_skip),
                    BatteryChargeScheduler.skipIntent(context, windowEnd))
                .setSilent(true)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setOnlyAlertOnce(true)
                .setOngoing(true)
                .setShowWhen(false)
                .build()
            manager.notify(NOTIFICATION_ID, notification)
            shown = content
        } catch (t: Throwable) {
            XposedBridge.log("${MainHook.TAG} [BatteryCap] Schedule notification failed: ${t.message}")
        }
    }
}
