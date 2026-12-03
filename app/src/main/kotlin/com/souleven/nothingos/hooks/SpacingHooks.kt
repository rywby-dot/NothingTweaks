package com.souleven.nothingos.hooks

import android.graphics.Insets
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam

class SpacingHooks : HookModule {
    override fun handleLoadPackage(lpparam: LoadPackageParam, prefs: Prefs) {
        try {
            val insetsClass = XposedHelpers.findClassIfExists(
                "com.android.systemui.statusbar.layout.StatusBarContentInsetsProviderImpl",
                lpparam.classLoader
            ) ?: XposedHelpers.findClassIfExists(
                "com.android.systemui.statusbar.phone.StatusBarContentInsetsProvider",
                lpparam.classLoader
            )
            if (insetsClass != null) {
                val insetsHook = object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        val step = prefs.getInt("pref_status_bar_padding", -1)
                        if (step < 0) return
                        val padding = step * 5
                        val res = param.result ?: return
                        when {
                            res is Insets -> {
                                param.result = Insets.of(padding, res.top, padding, res.bottom)
                            }
                            res is android.util.Pair<*, *> -> {
                                param.result = android.util.Pair(padding, padding)
                            }
                            res.javaClass.name == "kotlin.Pair" -> {
                                try {
                                    param.result = XposedHelpers.newInstance(res.javaClass, padding, padding)
                                } catch (_: Throwable) {}
                            }
                        }
                    }
                }
                XposedBridge.hookAllMethods(insetsClass, "getStatusBarContentInsetsForCurrentRotation", insetsHook)
                XposedBridge.hookAllMethods(insetsClass, "getStatusBarContentInsetsForRotation", insetsHook)
            }
        } catch (t: Throwable) {
            XposedBridge.log("NothingTweaks: [SpacingHooks] FAILED to hook StatusBarContentInsetsProviderImpl: ${t.message}")
        }

        try {
            val statusBarViewClass = XposedHelpers.findClassIfExists(
                "com.android.systemui.statusbar.phone.PhoneStatusBarView",
                lpparam.classLoader
            )
            if (statusBarViewClass != null) {
                val paddingHook = object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        val step = prefs.getInt("pref_status_bar_padding", -1)
                        if (step < 0) return
                        param.result = step * 5
                    }
                }
                XposedBridge.hookAllMethods(statusBarViewClass, "getPaddingStart", paddingHook)
                XposedBridge.hookAllMethods(statusBarViewClass, "getPaddingEnd", paddingHook)
            }
        } catch (t: Throwable) {
            XposedBridge.log("NothingTweaks: [SpacingHooks] FAILED to hook PhoneStatusBarView: ${t.message}")
        }
    }
}
