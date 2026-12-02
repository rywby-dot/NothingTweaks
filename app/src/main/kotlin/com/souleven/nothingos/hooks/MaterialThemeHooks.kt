package com.souleven.nothingos.hooks

import android.os.Handler
import com.souleven.nothingos.MainHook.Companion.TAG
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam
import java.util.Collections
import java.util.WeakHashMap

class MaterialThemeHooks : HookModule {
    private val generation = ThreadLocal<MaterialThemeConfig>()
    private val controllers = Collections.newSetFromMap(WeakHashMap<Any, Boolean>())
    @Volatile private var applied = MaterialThemeConfig()

    override fun handleLoadPackage(lpparam: LoadPackageParam, prefs: Prefs) {
        val loader = lpparam.classLoader
        val controller = XposedHelpers.findClass("com.android.systemui.theme.ThemeOverlayController", loader)
        val dynamicScheme = XposedHelpers.findClass("com.google.ux.material.libmonet.dynamiccolor.DynamicScheme", loader)
        val palette = XposedHelpers.findClass("com.google.ux.material.libmonet.palettes.TonalPalette", loader)
        val scheme = XposedHelpers.findClass("com.android.systemui.monet.ColorScheme", loader)
        val hct = XposedHelpers.findClass("com.google.ux.material.libmonet.hct.Hct", loader)
        // Verify the firmware's entry points before installing any behavior changes.
        val create = XposedHelpers.findMethodExact(controller, "createOverlays", Int::class.javaPrimitiveType)
        val dynamicColor = XposedHelpers.findClass("com.google.ux.material.libmonet.dynamiccolor.DynamicColor", loader)
        val argb = XposedHelpers.findMethodExact(dynamicColor, "getArgb", dynamicScheme)
        val source = XposedHelpers.findMethodExact(scheme, "lambda\$new\$0",
            Int::class.javaPrimitiveType, Integer::class.java)
        check(dynamicScheme.declaredConstructors.any {
            it.parameterTypes.size == 12 && it.parameterTypes[0] == List::class.java
        }) { "Unsupported Monet palette constructor" }
        applied = MaterialThemeConfig.decode(prefs.getString(MaterialThemeConfig.KEY_APPLIED, ""))

        XposedBridge.hookMethod(create, object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                val config = applied
                param.setObjectExtra("previousGeneration", generation.get())
                if (!config.enabled) {
                    generation.remove()
                    return
                }
                generation.set(config)
                config.seed?.let { param.args[0] = it }
            }

            override fun afterHookedMethod(param: MethodHookParam) {
                val previous = param.getObjectExtra("previousGeneration") as? MaterialThemeConfig
                if (previous == null) generation.remove() else generation.set(previous)
            }
        })
        XposedBridge.hookMethod(source, object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                // Stock Monet substitutes blue for very low-chroma seeds. Explicit
                // user colors, including grey and black, must remain valid inputs.
                if (generation.get()?.seed != null) {
                    param.result = XposedHelpers.callStaticMethod(hct, "fromInt", param.args[1])
                }
            }
        })
        XposedBridge.hookAllConstructors(dynamicScheme, object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                val config = generation.get() ?: return
                if (config.mode != MaterialThemeConfig.MODE_FAMILIES ||
                    param.args.size != 12 || param.args[0] !is List<*>) return
                // Replace only requested tonal families in the native constructor.
                // Native spec, contrast, error palette and automatic families survive.
                MaterialThemeConfig.Family.entries.forEachIndexed { index, family ->
                    config.families[family]?.let { color ->
                        param.args[index + 6] = XposedHelpers.callStaticMethod(palette, "fromInt", color)
                    }
                }
            }
        })
        XposedBridge.hookMethod(argb, object : XC_MethodHook() {
            override fun afterHookedMethod(param: MethodHookParam) {
                val config = generation.get() ?: return
                if (config.amoled == MaterialThemeConfig.AMOLED_OFF || param.hasThrowable()) return
                val material = param.args[0]
                if (!XposedHelpers.getBooleanField(material, "isDark")) return
                val role = XposedHelpers.getObjectField(param.thisObject, "name") as? String ?: return
                when {
                    config.blackSurface(role) -> param.result = 0xFF000000.toInt()
                    config.needsLightForeground(role) -> {
                        val neutral = XposedHelpers.getObjectField(material, "neutralPalette")
                        param.result = XposedHelpers.callMethod(neutral, "tone", 90)
                    }
                }
                // These results populate the framework overlays, including native
                // Nothing roles. No view repainting or duplicate overlay entries.
                // The light scheme remains exactly as generated by Monet.
            }
        })
        XposedBridge.hookAllMethods(controller, "start", object : XC_MethodHook() {
            override fun afterHookedMethod(param: MethodHookParam) {
                if (param.hasThrowable()) return
                synchronized(controllers) { controllers.add(param.thisObject) }
                if (applied.enabled) scheduleRefresh(param.thisObject)
            }
        })
        prefs.addListener {
            val next = MaterialThemeConfig.decode(prefs.getString(MaterialThemeConfig.KEY_APPLIED, ""))
            if (next != applied) {
                applied = next
                synchronized(controllers) { controllers.toList() }.forEach { scheduleRefresh(it) }
            }
        }
    }

    private fun scheduleRefresh(controller: Any) {
        val handler = XposedHelpers.getObjectField(controller, "mBgHandler") as Handler
        handler.post {
            try {
                XposedHelpers.callMethod(controller, "reevaluateSystemTheme", true)
            } catch (t: Throwable) {
                XposedBridge.log("$TAG Material theme refresh failed: ${t.message}")
                XposedBridge.log(t)
            }
        }
    }
}
