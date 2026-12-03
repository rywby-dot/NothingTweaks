package com.souleven.nothingos.hooks

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Binder
import android.os.IBinder
import android.provider.Settings
import com.souleven.nothingos.MainHook.Companion.TAG
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam
import java.io.File
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

class BatteryCapHooks : HookModule {

    companion object {
        const val KEY_ENABLED = "pref_battery_cap_enabled"
        const val KEY_LEVEL = "pref_battery_cap_level"
        const val KEY_NOTIFY = "pref_battery_cap_notify"
        private const val DEFAULT_LEVEL = 80
        private const val SETTING_PAUSED = "nothing_tweaks_battery_cap_paused"
        private const val CLASS_BATTERY_SERVICE = "com.android.server.BatteryService"
        private const val ICHARGE_SERVICE_NAME = "vendor.noth.hardware.charge.ICharge/default"
        private const val NOTIFICATION_CHANNEL_ID = "battery_cap_channel"
        private const val NOTIFICATION_ID = 8080
    }

    private lateinit var prefsRef: Prefs
    private var appContext: Context? = null
    private var classLoaderRef: ClassLoader? = null
    private var batteryServiceInstance: Any? = null

    private var iChargeInstance: Any? = null
    private var iChargeResolved = false
    @Volatile private var scheduler: BatteryChargeScheduler? = null
    @Volatile private var scheduleNotification: BatteryScheduleNotification? = null
    private val ownHardwareCall = ThreadLocal<Boolean>()
    private val hardwareLock = ReentrantLock()
    @Volatile private var nativeChargingEnabled = true

    @Volatile
    private var isCapped = false

    @Volatile
    private var lastCapLevel = -1

    @Volatile
    private var lastHardwareEnabled: Boolean? = null

    @Volatile
    private var isNotificationShown = false

    @Volatile
    private var lastNotifiedLevel = -1

    private var receiverRegistered = false

    override fun handleLoadPackage(lpparam: LoadPackageParam, prefs: Prefs) {
        if (lpparam.packageName != "android") return
        prefsRef = prefs
        classLoaderRef = lpparam.classLoader

        hookChargingRequests(lpparam.classLoader)
        hookBatteryService(lpparam.classLoader)
    }

    private fun hookBatteryService(classLoader: ClassLoader) {
        val batteryServiceClass = try {
            XposedHelpers.findClass(CLASS_BATTERY_SERVICE, classLoader)
        } catch (t: Throwable) {
            XposedBridge.log("$TAG [BatteryCap] BatteryService not found: ${t.message}")
            return
        }

        // hook BatteryService constructor to capture Context and instance early
        try {
            XposedHelpers.findAndHookConstructor(
                batteryServiceClass,
                Context::class.java,
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        batteryServiceInstance = param.thisObject
                        val ctx = param.args[0] as? Context
                        if (ctx != null) {
                            appContext = ctx
                        }
                    }
                }
            )
        } catch (_: Throwable) {}

        try {
            XposedHelpers.findAndHookMethod(batteryServiceClass, "update",
                XposedHelpers.findClass("android.hardware.health.HealthInfo", classLoader),
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        if (param.hasThrowable()) return
                        batteryServiceInstance = param.thisObject
                        onPreferencesChanged()
                    }
                })
        } catch (t: Throwable) {
            XposedBridge.log("$TAG [BatteryCap] Failed to hook BatteryService#update: ${t.message}")
        }

        try {
            XposedHelpers.findAndHookMethod(
                batteryServiceClass, "onBootPhase", Int::class.javaPrimitiveType,
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        if ((param.args[0] as Int) != 600) return
                        val ctx = appContext ?: return
                        try {
                            if (Settings.Global.getInt(ctx.contentResolver, SETTING_PAUSED, 0) == 1) {
                                lastHardwareEnabled = false
                            }
                            registerCapReceiver(ctx)
                            scheduleNotification = BatteryScheduleNotification(ctx)
                            scheduler = BatteryChargeScheduler(ctx, prefsRef) { onPreferencesChanged() }
                            scheduler?.start()
                            prefsRef.init(ctx)
                        } catch (t: Throwable) {
                            XposedBridge.log("$TAG [BatteryCap] Scheduler initialization failed: ${t.message}")
                        }
                    }
                }
            )
        } catch (t: Throwable) {
            XposedBridge.log("$TAG [BatteryCap] Failed to hook boot phase: ${t.message}")
        }
    }

    private fun registerCapReceiver(context: Context) {
        if (receiverRegistered) return
        synchronized(this) {
            if (receiverRegistered) return
            try {
                val filter = IntentFilter().apply {
                    addAction("com.souleven.nothingos.BATTERY_CAP_CHANGED")
                    addAction("com.souleven.nothingos.PREFERENCES_CHANGED")
                }
                val receiver = object : BroadcastReceiver() {
                    override fun onReceive(ctx: Context?, intent: Intent?) {
                        if (intent == null) return
                        // Read persisted preferences; never accept hardware settings from broadcast extras.
                        prefsRef.forceReload()
                    }
                }

                context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
                receiverRegistered = true
                XposedBridge.log("$TAG [BatteryCap] Dynamic BATTERY_CAP_CHANGED receiver registered")
            } catch (t: Throwable) {
                XposedBridge.log("$TAG [BatteryCap] Failed to register receiver: ${t.message}")
            }
        }
    }

    private fun enforceBatteryCap(service: Any, classLoader: ClassLoader) {
        if (!::prefsRef.isInitialized || !prefsRef.isLoaded) return

        val healthInfo = try {
            XposedHelpers.getObjectField(service, "mHealthInfo")
        } catch (_: Throwable) { null } ?: return

        val batteryLevel = try {
            XposedHelpers.getIntField(healthInfo, "batteryLevel")
        } catch (_: Throwable) { 0 }

        val plugType = try {
            XposedHelpers.callStaticMethod(service.javaClass, "plugType", healthInfo) as? Int
                ?: XposedHelpers.getIntField(service, "mPlugType")
        } catch (_: Throwable) {
            try { XposedHelpers.getIntField(service, "mPlugType") } catch (_: Throwable) { 0 }
        }

        val isPlugged = plugType != 0
        val scheduleState = scheduler?.state
        val scheduled = prefsRef.getBoolean(BatteryChargeSchedule.KEY_SCHEDULE, false)
        val enabled = prefsRef.getBoolean(KEY_ENABLED, false) &&
            (!scheduled || scheduleState?.limitActive == true)
        val capLevel = prefsRef.getInt(KEY_LEVEL, DEFAULT_LEVEL).coerceIn(1, 100)
        val notify = prefsRef.getBoolean(KEY_NOTIFY, true) && !scheduled

        if (!enabled || !isPlugged) {
            // Release only our own pause, leaving Nothing OS and thermal protection in control.
            isCapped = false
            releaseHardwarePause(batteryLevel, classLoader)
            updateNotification(false, capLevel, notify)
            scheduleNotification?.update(false, capLevel, false, null)
            lastCapLevel = capLevel
            return
        }

        // detect if target cap was changed by the user in NothingTweaks
        if (lastCapLevel != -1 && capLevel != lastCapLevel) {
            XposedBridge.log("$TAG [BatteryCap] Target cap updated from $lastCapLevel% to $capLevel% (current: $batteryLevel%)")
            if (batteryLevel < capLevel) {
                // user increased cap above current battery level: force resume charging immediately
                isCapped = false
                releaseHardwarePause(batteryLevel, classLoader)
                updateNotification(false, capLevel, notify)
            }
        }
        lastCapLevel = capLevel

        if (BatteryChargeSchedule.shouldPause(batteryLevel, capLevel, isCapped,
                prefsRef.getBoolean(BatteryChargeSchedule.KEY_SCHEDULE, false))) {
            // limit reached or exceeded: stop charging
            if (!isCapped) {
                isCapped = true
                XposedBridge.log("$TAG [BatteryCap] Battery level ($batteryLevel%) reached cap ($capLevel%). Pausing charging.")
            }
            setHardwareChargingEnabled(false, classLoader)
            updateNotification(true, capLevel, notify)
        } else {
            isCapped = false
            releaseHardwarePause(batteryLevel, classLoader)
            updateNotification(false, capLevel, notify)
        }
        scheduleNotification?.update(scheduled, capLevel, isCapped, scheduleState?.windowEnd)
    }

    private fun releaseHardwarePause(batteryLevel: Int, classLoader: ClassLoader) {
        if (lastHardwareEnabled != false) return
        val resolver = appContext?.contentResolver ?: return
        val mode = Settings.System.getInt(resolver, NothingChargingLimit.SETTING_MODE, 0)
        val chargeFull = Settings.System.getInt(resolver, NothingChargingLimit.SETTING_CHARGE_FULL, 0) != 0
        if (NothingChargingLimit.permitsCharging(mode, batteryLevel, chargeFull)) {
            setHardwareChargingEnabled(true, classLoader)
        }
    }

    private fun onPreferencesChanged() {
        val service = batteryServiceInstance ?: return
        val classLoader = classLoaderRef ?: return
        val identity = Binder.clearCallingIdentity()
        try {
            val lock = XposedHelpers.getObjectField(service, "mLock")
            if (lock != null) {
                synchronized(lock) {
                    enforceBatteryCap(service, classLoader)
                }
            } else {
                enforceBatteryCap(service, classLoader)
            }
        } catch (t: Throwable) {
            XposedBridge.log("$TAG [BatteryCap] Failed to update charging limit: ${t.message}")
        } finally {
            Binder.restoreCallingIdentity(identity)
        }
    }

    private fun getICharge(classLoader: ClassLoader): Any? {
        if (iChargeResolved) return iChargeInstance
        try {
            val smClass = Class.forName("android.os.ServiceManager")
            val getServiceMethod = smClass.getMethod("getService", String::class.java)
            val binder = getServiceMethod.invoke(null, ICHARGE_SERVICE_NAME) as? IBinder
            if (binder != null) {
                val stubClass = XposedHelpers.findClassIfExists("vendor.noth.hardware.charge.ICharge\$Stub", classLoader)
                if (stubClass != null) {
                    iChargeInstance = XposedHelpers.callStaticMethod(stubClass, "asInterface", binder)
                    iChargeResolved = true
                    XposedBridge.log("$TAG [BatteryCap] Connected to Nothing ICharge HAL")
                }
            }
        } catch (t: Throwable) {
            XposedBridge.log("$TAG [BatteryCap] Could not bind to ICharge HAL: ${t.message}")
        }
        return iChargeInstance
    }

    private fun hookChargingRequests(classLoader: ClassLoader) {
        val proxy = XposedHelpers.findClassIfExists("vendor.noth.hardware.charge.ICharge\$Stub\$Proxy", classLoader) ?: return
        try {
            XposedHelpers.findAndHookMethod(proxy, "setUsb_charger_en", Int::class.javaPrimitiveType,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        if (ownHardwareCall.get() == true) return
                        hardwareLock.lock()
                        nativeChargingEnabled = (param.args[0] as Int) != 0
                        if (isCapped) param.args[0] = 0
                    }

                    override fun afterHookedMethod(param: MethodHookParam) {
                        if (ownHardwareCall.get() != true) hardwareLock.unlock()
                    }
                })
        } catch (t: Throwable) {
            XposedBridge.log("$TAG [BatteryCap] Failed to observe native charging requests: ${t.message}")
        }
    }

    private fun setHardwareChargingEnabled(enabled: Boolean, classLoader: ClassLoader) = hardwareLock.withLock {
        if (lastHardwareEnabled == enabled) return
        val value = if (enabled && nativeChargingEnabled) 1 else 0
        var applied = false
        val iCharge = getICharge(classLoader)
        if (iCharge != null) {
            try {
                ownHardwareCall.set(true)
                XposedHelpers.callMethod(iCharge, "setUsb_charger_en", value)
                applied = true
            } catch (t: Throwable) {
                iChargeResolved = false
                iChargeInstance = null
                XposedBridge.log("$TAG [BatteryCap] ICharge#setUsb_charger_en error: ${t.message}")
            } finally {
                ownHardwareCall.remove()
            }
        }
        if (!applied) {
            for (path in listOf("/sys/class/power_supply/battery/charging_enabled",
                    "/sys/class/power_supply/battery/battery_charging_enabled",
                    "/sys/class/qcom-battery/charging_enabled")) {
                try {
                    val file = File(path)
                    if (file.exists() && file.canWrite()) {
                        file.writeText(value.toString())
                        applied = true
                    }
                } catch (_: Throwable) {}
            }
        }
        if (applied) {
            lastHardwareEnabled = enabled
            appContext?.let { Settings.Global.putInt(it.contentResolver, SETTING_PAUSED, if (enabled) 0 else 1) }
        }
    }

    private fun updateNotification(show: Boolean, capLevel: Int, allowNotify: Boolean) {
        val ctx = appContext ?: return
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        if (!show || !allowNotify) {
            if (isNotificationShown) {
                try {
                    nm.cancel(NOTIFICATION_ID)
                } catch (_: Throwable) {}
                isNotificationShown = false
                lastNotifiedLevel = -1
            }
            return
        }

        if (isNotificationShown && lastNotifiedLevel == capLevel) {
            return
        }

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    NOTIFICATION_CHANNEL_ID,
                    "Battery Protection",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Notifies when battery charging is paused at the set limit"
                    setShowBadge(false)
                }
                nm.createNotificationChannel(channel)
            }

            val notification = Notification.Builder(ctx, NOTIFICATION_CHANNEL_ID)
                .setContentTitle("Charging paused at $capLevel%")
                .setContentText("Battery protection is active to preserve battery lifespan.")
                .setSmallIcon(android.R.drawable.ic_lock_idle_charging)
                .setOngoing(true)
                .setAutoCancel(false)
                .setShowWhen(false)
                .build()

            nm.notify(NOTIFICATION_ID, notification)
            isNotificationShown = true
            lastNotifiedLevel = capLevel
        } catch (t: Throwable) {
            XposedBridge.log("$TAG [BatteryCap] Failed to post notification: ${t.message}")
        }
    }
}
