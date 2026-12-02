package com.souleven.nothingos.hooks

import android.app.ActivityManager
import android.content.Context
import android.content.res.Resources
import android.graphics.Insets
import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import com.souleven.nothingos.MainHook
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam
import java.util.Collections
import java.util.WeakHashMap
import java.util.concurrent.ConcurrentHashMap

class ImeNavBarHooks : HookModule {
    private val main by lazy { Handler(Looper.getMainLooper()) }
    private val resourceNames = ConcurrentHashMap<Int, String>()
    private var keyboardResources: Resources? = null

    override fun handleLoadPackage(lpparam: LoadPackageParam, prefs: Prefs) {
        // Equivalent to disabling config_imeDrawsImeNavBar in a framework overlay.
        // The keyboard, IMMS and SystemUI must agree who draws the navigation area.
        XposedHelpers.findAndHookMethod(Resources::class.java, "getBoolean", Int::class.javaPrimitiveType,
            object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    if (param.hasThrowable()) return
                    val id = param.args[0] as Int
                    if (id ushr 24 != 1 || !prefs.getBoolean(ImeSpacePolicy.KEY, false)) return
                    val resources = param.thisObject as Resources
                    val name = resourceNames.getOrPut(id) { resources.getResourceEntryName(id) }
                    if (name != "config_imeDrawsImeNavBar" && name != "config_hideNavBarForKeyboard") return
                    // Leave the IME's decor-fit policy native. Its bottom insets are
                    // filtered below, without changing persistent window layout flags.
                    ImeSpacePolicy.resourceOverride(name, enabled(prefs, resources),
                        lpparam.packageName == "com.google.android.inputmethod.latin")?.let { param.result = it }
                }
            })
        when (lpparam.packageName) {
            "android" -> installSystemServer(lpparam.classLoader, prefs)
            MainHook.PKG_SYSTEMUI -> installSystemUi(lpparam.classLoader, prefs)
            "com.google.android.inputmethod.latin" -> installKeyboard(lpparam.classLoader, prefs)
        }
    }

    private fun enabled(prefs: Prefs, resources: Resources): Boolean {
        if (!prefs.getBoolean(ImeSpacePolicy.KEY, false)) return false
        val id = resources.getIdentifier("config_navBarInteractionMode", "integer", "android")
        return id != 0 && ImeSpacePolicy.active(true, resources.getInteger(id))
    }

    private fun installSystemServer(loader: ClassLoader, prefs: Prefs) {
        val policy = XposedHelpers.findClass("com.android.server.wm.InsetsPolicy", loader)
        val state = XposedHelpers.findClass("android.view.InsetsState", loader)
        XposedBridge.hookAllMethods(policy, "adjustInsetsForWindow", object : XC_MethodHook() {
            override fun afterHookedMethod(param: MethodHookParam) {
                if (param.hasThrowable() || param.result == null || !prefs.getBoolean(ImeSpacePolicy.KEY, false)) return
                val target = param.args[0] ?: return
                val attrs = XposedHelpers.getObjectField(target, "mAttrs") as WindowManager.LayoutParams
                if (attrs.type != WindowManager.LayoutParams.TYPE_INPUT_METHOD) return
                val displayPolicy = XposedHelpers.getObjectField(param.thisObject, "mPolicy")
                val context = XposedHelpers.callMethod(displayPolicy, "getContext") as Context
                if (!enabled(prefs, context.resources)) return
                val original = param.result
                var copy: Any? = null
                val size = XposedHelpers.callMethod(original, "sourceSize") as Int
                for (index in size - 1 downTo 0) {
                    val source = XposedHelpers.callMethod(original, "sourceAt", index)
                    if (XposedHelpers.callMethod(source, "getType") != WindowInsets.Type.navigationBars()) continue
                    if (copy == null) copy = XposedHelpers.newInstance(state, original, true)
                    // Remove only the IME client's navbar source. Never mutate the shared
                    // InsetsState or the application's own IME/status/cutout insets.
                    XposedHelpers.callMethod(copy, "removeSource", XposedHelpers.callMethod(source, "getId"))
                }
                copy?.let { param.result = it }
            }
        })
        val service = XposedHelpers.findClass("com.android.server.inputmethod.InputMethodManagerService", loader)
        val services = Collections.newSetFromMap(WeakHashMap<Any, Boolean>())
        XposedBridge.hookAllConstructors(service, object : XC_MethodHook() {
            override fun afterHookedMethod(param: MethodHookParam) {
                synchronized(services) { services.add(param.thisObject) }
            }
        })
        XposedBridge.hookAllMethods(service, "getInputMethodNavButtonFlagsLocked", object : XC_MethodHook() {
            override fun afterHookedMethod(param: MethodHookParam) {
                if (!param.hasThrowable() && param.result is Int) {
                    val context = XposedHelpers.getObjectField(param.thisObject, "mContext") as Context
                    param.result = ImeSpacePolicy.navFlags(param.result as Int, enabled(prefs, context.resources))
                }
            }
        })
        observe(prefs) {
            synchronized(services) { services.toList() }.forEach { instance ->
                try {
                    val handler = XposedHelpers.getObjectField(instance, "mHandler") as Handler
                    handler.post {
                        try {
                            val user = XposedHelpers.callStaticMethod(ActivityManager::class.java, "getCurrentUser") as Int
                            XposedHelpers.callMethod(instance, "onUpdateResourceOverlay", user)
                        } catch (t: Throwable) { log("Refreshing IME navigation flags", t) }
                    }
                } catch (t: Throwable) { log("Scheduling IME refresh", t) }
            }
        }
    }

    private fun installKeyboard(loader: ClassLoader, prefs: Prefs) {
        val controller = XposedHelpers.findClass("android.inputmethodservice.NavigationBarController", loader)
        val flags = WeakHashMap<Any, Int>()
        val keyboards = Collections.newSetFromMap(WeakHashMap<InputMethodService, Boolean>())
        XposedBridge.hookAllMethods(controller, "onNavButtonFlagsChanged", object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                val original = param.args[0] as Int
                flags[param.thisObject] = original
                param.args[0] = ImeSpacePolicy.navFlags(original, enabled(prefs, keyboardResources ?: Resources.getSystem()))
            }
        })
        // Android 15+ reserves a separate IME caption inset. Hiding its View does
        // not remove this inset; the framework controller must receive height zero.
        val insetsController = XposedHelpers.findClass("android.view.InsetsController", loader)
        XposedBridge.hookAllMethods(insetsController, "setImeCaptionBarInsetsHeight", object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                if (enabled(prefs, keyboardResources ?: Resources.getSystem())) param.args[0] = 0
            }
        })
        val decor = XposedHelpers.findClass("com.android.internal.policy.DecorView", loader)
        XposedHelpers.findAndHookMethod(decor, "onApplyWindowInsets", WindowInsets::class.java, object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                val view = param.thisObject as View
                if (!enabled(prefs, view.resources)) return
                val window = XposedHelpers.getObjectField(view, "mWindow")
                val attrs = XposedHelpers.callMethod(window, "getAttributes") as WindowManager.LayoutParams
                if (attrs.type != WindowManager.LayoutParams.TYPE_INPUT_METHOD) return
                val original = param.args[0] as WindowInsets
                val builder = WindowInsets.Builder(original)
                for (type in listOf(WindowInsets.Type.navigationBars(), WindowInsets.Type.captionBar())) {
                    fun withoutBottom(insets: Insets) = Insets.of(insets.left, insets.top, insets.right, 0)
                    builder.setInsets(type, withoutBottom(original.getInsets(type)))
                    builder.setInsetsIgnoringVisibility(type, withoutBottom(original.getInsetsIgnoringVisibility(type)))
                }
                param.args[0] = builder.build()
            }
        })
        XposedBridge.hookAllMethods(InputMethodService::class.java, "onCreate", object : XC_MethodHook() {
            override fun afterHookedMethod(param: MethodHookParam) {
                val service = param.thisObject as InputMethodService
                keyboardResources = service.resources
                keyboards.add(service)
            }
        })
        observe(prefs) {
            flags.toMap().forEach { (instance, original) ->
                try { XposedHelpers.callMethod(instance, "onNavButtonFlagsChanged", original) }
                catch (t: Throwable) { log("Refreshing keyboard caption", t) }
            }
            keyboards.toList().forEach { service ->
                service.window?.window?.decorView?.let { it.requestApplyInsets(); it.requestLayout() }
            }
        }
    }

    private fun installSystemUi(loader: ClassLoader, prefs: Prefs) {
        val type = XposedHelpers.findClass("com.android.systemui.navigationbar.views.NavigationBarView", loader)
        val views = Collections.newSetFromMap(WeakHashMap<View, Boolean>())
        XposedBridge.hookAllConstructors(type, object : XC_MethodHook() {
            override fun afterHookedMethod(param: MethodHookParam) { views.add(param.thisObject as View) }
        })
        XposedHelpers.findAndHookMethod(type, "updateNavButtonIcons", object : XC_MethodHook() {
            override fun afterHookedMethod(param: MethodHookParam) {
                val view = param.thisObject as View
                val flags = XposedHelpers.getIntField(view, "mNavbarFlags")
                val mode = XposedHelpers.getIntField(view, "mNavBarMode")
                if (!ImeSpacePolicy.active(prefs.getBoolean(ImeSpacePolicy.KEY, false), mode) || (flags and 2) == 0) return
                for (getter in listOf("getBackButton", "getImeSwitchButton", "getHomeHandle")) {
                    XposedHelpers.callMethod(XposedHelpers.callMethod(view, getter), "setVisibility", View.INVISIBLE)
                }
                // Recompute touch regions after hiding the buttons, so their old
                // regions do not intercept taps on the bottom row of the keyboard.
                XposedHelpers.callMethod(view, "notifyActiveTouchRegions")
            }
        })
        observe(prefs) {
            views.toList().forEach {
                try { XposedHelpers.callMethod(it, "updateNavButtonIcons") }
                catch (t: Throwable) { log("Refreshing system navigation buttons", t) }
            }
        }
    }

    private fun observe(prefs: Prefs, refresh: () -> Unit) {
        var previous = prefs.getBoolean(ImeSpacePolicy.KEY, false)
        prefs.addListener {
            val next = prefs.getBoolean(ImeSpacePolicy.KEY, false)
            if (next != previous) {
                previous = next
                main.post(refresh)
            }
        }
    }

    private fun log(action: String, error: Throwable) {
        XposedBridge.log("${MainHook.TAG} [ImeNavBarHooks] $action: ${error.message}")
    }
}
