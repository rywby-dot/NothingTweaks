package com.souleven.nothingos.hooks

import android.graphics.Canvas
import android.os.Handler
import android.os.Looper
import android.view.View
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam
import java.util.Collections
import java.util.WeakHashMap

class StatusBarOpacityHooks : HookModule {
    companion object {
        const val KEY = "pref_statusbar_white_opacity"

        internal fun alpha(percent: Int, darkIntensity: Float): Int {
            val opacity = percent.coerceIn(0, 100) / 100f
            val intensity = darkIntensity.coerceIn(0f, 1f)
            return (255f * (opacity + (1f - opacity) * intensity)).toInt()
        }
    }

    override fun handleLoadPackage(lpparam: LoadPackageParam, prefs: Prefs) {
        val loader = lpparam.classLoader
        val statusBar = XposedHelpers.findClass(
            "com.android.systemui.statusbar.phone.PhoneStatusBarView", loader
        )
        val dispatcher = XposedHelpers.findClass(
            "com.android.systemui.statusbar.phone.DarkIconDispatcherImpl", loader
        )
        val plugin = XposedHelpers.findClass("com.android.systemui.plugins.DarkIconDispatcher", loader)
        val bars = Collections.newSetFromMap(WeakHashMap<View, Boolean>())
        val dispatchers = WeakHashMap<Any, Int>()
        val handler = Handler(Looper.getMainLooper())

        XposedBridge.hookAllConstructors(dispatcher, object : XC_MethodHook() {
            override fun afterHookedMethod(param: MethodHookParam) {
                val display = param.args.firstOrNull() as? Int ?: return
                dispatchers[param.thisObject] = display
                bars.toList().forEach { it.invalidate() }
            }
        })
        XposedHelpers.findAndHookMethod(dispatcher, "applyIconTint", object : XC_MethodHook() {
            override fun afterHookedMethod(param: MethodHookParam) {
                bars.toList().forEach { it.invalidate() }
            }
        })
        XposedBridge.hookAllMethods(statusBar, "onAttachedToWindow", object : XC_MethodHook() {
            override fun afterHookedMethod(param: MethodHookParam) {
                bars.add(param.thisObject as View)
            }
        })

        // dispatchDraw is inherited. Hook its actual declaring class and filter to
        // the status bar, including Compose children and every battery renderer.
        val draw = generateSequence(statusBar as Class<*>?) { it.superclass }
            .mapNotNull { XposedHelpers.findMethodExactIfExists(it, "dispatchDraw", Canvas::class.java) }
            .first()
        XposedBridge.hookMethod(draw, object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                if (!statusBar.isInstance(param.thisObject)) return
                val view = param.thisObject as View
                val percent = prefs.getInt(KEY, 100)
                if (percent >= 100) return
                val target = dispatchers.entries.firstOrNull { it.value == view.display?.displayId }?.key ?: return
                val inArea = XposedHelpers.callStaticMethod(plugin, "isInAreas",
                    XposedHelpers.getObjectField(target, "mTintAreas"), view) as Boolean
                val intensity = if (inArea) XposedHelpers.getFloatField(target, "mDarkIntensity") else 0f
                val opacity = alpha(percent, intensity)
                if (opacity == 255) return
                val canvas = param.args[0] as Canvas
                val save = canvas.saveLayerAlpha(0f, 0f, view.width.toFloat(), view.height.toFloat(), opacity)
                param.setObjectExtra("statusBarOpacitySave", save)
            }

            override fun afterHookedMethod(param: MethodHookParam) {
                val save = param.getObjectExtra("statusBarOpacitySave") as? Int ?: return
                (param.args[0] as Canvas).restoreToCount(save)
            }
        })
        prefs.addListener {
            handler.post { bars.toList().forEach { it.invalidate() } }
        }
    }
}
