package com.souleven.nothingos.hooks

import android.content.ContentResolver
import android.content.Context
import android.app.Application
import android.app.Instrumentation
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import com.souleven.nothingos.MainHook
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam

class ReverseChargingHooks : HookModule {
    override fun handleLoadPackage(lpparam: LoadPackageParam, prefs: Prefs) {
        if (lpparam.packageName == MainHook.PKG_SETTINGS) {
            hookSettings(lpparam.classLoader, prefs)
            return
        }
        if (lpparam.processName != MainHook.PKG_SYSTEMUI) return
        val type = XposedHelpers.findClass(
            "com.nothing.systemui.statusbar.policy.BatteryShareControllerImpl", lpparam.classLoader
        )
        val handler = Handler(Looper.getMainLooper())
        var context: Context? = null
        val sync = Runnable {
            val resolver = context?.contentResolver ?: return@Runnable
            try {
                val backup = Settings.Global.getString(resolver, ReverseCharging.SETTING_BACKUP)
                if (prefs.getBoolean(ReverseCharging.KEY_ENABLED, false)) {
                    if (backup == null) {
                        val original = Settings.Global.getString(resolver, ReverseCharging.SETTING_LEVEL)
                        check(Settings.Global.putString(resolver, ReverseCharging.SETTING_BACKUP, original ?: ReverseCharging.UNSET))
                    }
                    val level = ReverseCharging.threshold(prefs.getInt(ReverseCharging.KEY_LEVEL, 0))
                    if (Settings.Global.getInt(resolver, ReverseCharging.SETTING_LEVEL, -1) != level) {
                        check(Settings.Global.putInt(resolver, ReverseCharging.SETTING_LEVEL, level))
                    }
                } else if (backup != null) {
                    check(Settings.Global.putString(resolver, ReverseCharging.SETTING_LEVEL, ReverseCharging.restoreValue(backup)))
                    check(Settings.Global.putString(resolver, ReverseCharging.SETTING_BACKUP, null))
                }
            } catch (t: Throwable) {
                XposedBridge.log("${MainHook.TAG} Reverse charging threshold update failed: ${t.message}")
                XposedBridge.log(t)
            }
        }
        val observer = object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) {
                handler.removeCallbacks(sync)
                handler.post(sync)
            }
        }
        fun attach(target: Context) {
            if (context != null) return
            val application = target.applicationContext ?: target
            context = application
            application.contentResolver.registerContentObserver(
                Settings.Global.getUriFor(ReverseCharging.SETTING_LEVEL), false, observer
            )
            handler.post(sync)
        }
        // Start even when the Battery Share tile/controller has not been created.
        XposedHelpers.findAndHookMethod(Instrumentation::class.java, "callApplicationOnCreate", Application::class.java,
            object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    if (!param.hasThrowable()) attach(param.args[0] as Application)
                }
            })
        XposedBridge.hookAllConstructors(type, object : XC_MethodHook() {
            override fun afterHookedMethod(param: MethodHookParam) {
                if (param.hasThrowable() || context != null) return
                val target = XposedHelpers.getObjectField(param.thisObject, "mContext") as Context
                attach(target)
            }
        })
        var previous = prefs.getBoolean(ReverseCharging.KEY_ENABLED, false) to prefs.getInt(ReverseCharging.KEY_LEVEL, 0)
        prefs.addListener {
            val next = prefs.getBoolean(ReverseCharging.KEY_ENABLED, false) to prefs.getInt(ReverseCharging.KEY_LEVEL, 0)
            if (next != previous) {
                previous = next
                handler.removeCallbacks(sync)
                handler.post(sync)
            }
        }
    }

    private fun hookSettings(loader: ClassLoader, prefs: Prefs) {
        // Settings' UI also checks the battery level before allowing activation.
        // Only replace its percentage input; tethering and charging checks survive.
        val controller = XposedHelpers.findClass("com.nothing.settings.fuelgauge.p", loader)
        for (method in listOf("N", "R")) {
            XposedHelpers.findAndHookMethod(controller, method, Int::class.javaPrimitiveType, object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    if (prefs.getBoolean(ReverseCharging.KEY_ENABLED, false)) {
                        param.args[0] = ReverseCharging.threshold(prefs.getInt(ReverseCharging.KEY_LEVEL, 0))
                    }
                }
            })
        }
        XposedHelpers.findAndHookMethod(Settings.Global::class.java, "putInt",
            ContentResolver::class.java, String::class.java, Int::class.javaPrimitiveType, object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    if (param.args[1] == ReverseCharging.SETTING_LEVEL && prefs.getBoolean(ReverseCharging.KEY_ENABLED, false)) {
                        param.args[2] = ReverseCharging.threshold(prefs.getInt(ReverseCharging.KEY_LEVEL, 0))
                    }
                }
            })
    }
}
