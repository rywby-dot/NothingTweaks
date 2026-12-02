package com.souleven.nothingos.hooks

import android.appwidget.AppWidgetHostView
import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.util.SparseIntArray
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import com.souleven.nothingos.MainHook.Companion.TAG
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam
import java.util.Collections
import java.util.WeakHashMap

class HomeScreenColorHooks : HookModule {
    private val desktopDraw = ThreadLocal<Boolean>()
    private val hosts = Collections.newSetFromMap(WeakHashMap<View, Boolean>())
    private val widgetMappings = WeakHashMap<View, SparseIntArray?>()
    private val appliedWidgets = Collections.newSetFromMap(WeakHashMap<View, Boolean>())
    private val roots = Collections.newSetFromMap(WeakHashMap<View, Boolean>())
    private val refreshing = ThreadLocal<Boolean>()
    private val solidBackgrounds = WeakHashMap<GradientDrawable, android.content.res.ColorStateList>()
    private val plainBackgrounds = WeakHashMap<ColorDrawable, Int>()
    private val widgetPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var iconFilterColor: Int? = null
    private var iconFilter: ColorFilter? = null

    override fun handleLoadPackage(lpparam: LoadPackageParam, prefs: Prefs) {
        val loader = lpparam.classLoader
        val cardHost = XposedHelpers.findClass("com.nothing.cardhost.CardWidgetHostView", loader)
        val appWidgetHost = XposedHelpers.findClass("com.android.launcher3.widget.LauncherAppWidgetHostView", loader)
        val main = Handler(Looper.getMainLooper())
        fun color(key: String): Int? = MaterialThemeConfig.parse(prefs.getString(key, ""))
        val launcher = XposedHelpers.findClass("com.android.launcher3.Launcher", loader)
        XposedBridge.hookAllMethods(launcher, "onResume", object : XC_MethodHook() {
            override fun afterHookedMethod(param: MethodHookParam) {
                val root = (param.thisObject as android.app.Activity).window.decorView
                roots.add(root)
                if (HomeScreenColors.KEYS.any { color(it) != null }) invalidateTree(root)
            }
        })

        for ((name, method) in listOf("com.android.launcher3.BubbleTextView" to "onDraw",
            "com.android.launcher3.folder.FolderIcon" to "dispatchDraw")) {
            val type = XposedHelpers.findClass(name, loader)
            XposedHelpers.findAndHookMethod(type, method, Canvas::class.java, object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    param.setObjectExtra("desktopDraw", desktopDraw.get())
                    desktopDraw.set(isDesktop(param.thisObject as View))
                }
                override fun afterHookedMethod(param: MethodHookParam) {
                    val previous = param.getObjectExtra("desktopDraw") as? Boolean
                    if (previous == null) desktopDraw.remove() else desktopDraw.set(previous)
                }
            })
        }
        val delegate = XposedHelpers.findClass("com.android.launcher3.icons.mono.ThemedIconDelegate", loader)
        XposedBridge.hookAllMethods(delegate, "drawContent", object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                if (desktopDraw.get() != true) return
                val selected = color(HomeScreenColors.KEY_ICONS) ?: return
                val paint = param.args[4] as Paint
                val foreground = XposedHelpers.getObjectField(param.thisObject, "monoPaint") as Paint
                param.setObjectExtra("iconPaint", paint.color)
                param.setObjectExtra("iconFilter", foreground.colorFilter)
                param.setObjectExtra("iconChanged", true)
                val alpha = paint.alpha
                paint.color = selected
                paint.alpha = alpha
                val contrast = HomeScreenColors.foreground(selected)
                if (iconFilterColor != contrast) {
                    iconFilterColor = contrast
                    iconFilter = PorterDuffColorFilter(contrast, PorterDuff.Mode.SRC_IN)
                }
                foreground.colorFilter = iconFilter
            }
            override fun afterHookedMethod(param: MethodHookParam) {
                if (param.getObjectExtra("iconChanged") != true) return
                (param.args[4] as Paint).color = param.getObjectExtra("iconPaint") as Int
                (XposedHelpers.getObjectField(param.thisObject, "monoPaint") as Paint).colorFilter =
                    param.getObjectExtra("iconFilter") as? ColorFilter
            }
        })

        val preview = XposedHelpers.findClass("com.android.launcher3.folder.PreviewBackground", loader)
        XposedBridge.hookAllMethods(preview, "getBgColor", object : XC_MethodHook() {
            override fun afterHookedMethod(param: MethodHookParam) {
                color(HomeScreenColors.KEY_FOLDERS)?.let { param.result = it }
            }
        })
        XposedBridge.hookAllMethods(preview, "refreshFrostedBackdrop", object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                if (color(HomeScreenColors.KEY_FOLDERS) != null) param.result = false
            }
        })
        // Nothing Launcher 5 uses this separate drawable for enlarged folders.
        val largeFolder = XposedHelpers.findClass("com.nothing.launcher.folder.l", loader)
        XposedBridge.hookAllMethods(largeFolder, "y", object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                if (color(HomeScreenColors.KEY_FOLDERS) != null) param.result = false
            }
        })
        XposedBridge.hookAllMethods(largeFolder, "draw", object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                val selected = color(HomeScreenColors.KEY_FOLDERS) ?: return
                val paint = XposedHelpers.getObjectField(param.thisObject, "k") as Paint
                param.setObjectExtra("folderPaint", paint.color)
                val alpha = paint.alpha
                paint.color = selected
                paint.alpha = alpha
            }
            override fun afterHookedMethod(param: MethodHookParam) {
                val original = param.getObjectExtra("folderPaint") as? Int ?: return
                (XposedHelpers.getObjectField(param.thisObject, "k") as Paint).color = original
            }
        })

        for (type in listOf(cardHost, appWidgetHost)) {
            XposedHelpers.findAndHookMethod(type, "setColorResources", SparseIntArray::class.java, object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    val host = param.thisObject as View
                    if (!isDesktop(host)) return
                    if (refreshing.get() != true) widgetMappings[host] = (param.args[0] as? SparseIntArray)?.clone()
                    val selected = color(HomeScreenColors.KEY_WIDGETS) ?: return
                    hosts.add(host)
                    appliedWidgets.add(host)
                    param.args[0] = widgetPalette(host.resources, param.args[0] as? SparseIntArray, selected)
                }
            })
            XposedBridge.hookAllConstructors(type, object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    val host = param.thisObject as View
                    if (!hosts.add(host)) return
                    host.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                        override fun onViewAttachedToWindow(v: View) { main.post { refreshWidget(v, prefs) } }
                        override fun onViewDetachedFromWindow(v: View) {}
                    })
                }
            })
        }
        // Solid Nothing cards: recolor only a full-card background, never a photo,
        // an inner progress bar, or an independently styled third-party widget.
        XposedHelpers.findAndHookMethod(GradientDrawable::class.java, "draw", Canvas::class.java, object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                val drawable = param.thisObject as GradientDrawable
                val selected = color(HomeScreenColors.KEY_WIDGETS)
                if (selected == null) {
                    solidBackgrounds.remove(drawable)?.let { drawable.setColor(it) }
                    return
                }
                val owner = ownerView(drawable) ?: return
                if (owner is ImageView || drawable.colors != null) return
                val host = widgetHost(owner, cardHost) ?: return
                if (!isNothingWidget(host, cardHost) || !fullCard(owner, host)) return
                val original = drawable.color ?: return
                if (!solidBackgrounds.containsKey(drawable)) solidBackgrounds[drawable] = original
                if (drawable.color?.defaultColor != selected) drawable.setColor(selected)
            }
        })
        XposedHelpers.findAndHookMethod(ColorDrawable::class.java, "draw", Canvas::class.java, object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                val drawable = param.thisObject as ColorDrawable
                val selected = color(HomeScreenColors.KEY_WIDGETS)
                if (selected == null) {
                    plainBackgrounds.remove(drawable)?.let { drawable.color = it }
                    return
                }
                val owner = ownerView(drawable) ?: return
                if (owner is ImageView) return
                val host = widgetHost(owner, cardHost) ?: return
                if (!isNothingWidget(host, cardHost) || !fullCard(owner, host)) return
                if (!plainBackgrounds.containsKey(drawable)) plainBackgrounds[drawable] = drawable.color
                if ((drawable.color and 0xFFFFFF) != (selected and 0xFFFFFF)) {
                    val alpha = drawable.alpha
                    drawable.color = selected
                    drawable.alpha = alpha
                }
            }
        })
        val frosted = XposedHelpers.findClass("com.nothing.commBase.frosted.stdview.FrostedBackdropDrawable", loader)
        XposedBridge.hookAllMethods(frosted, "draw", object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                val selected = color(HomeScreenColors.KEY_WIDGETS) ?: return
                val drawable = param.thisObject as Drawable
                val owner = ownerView(drawable) ?: return
                val host = widgetHost(owner, cardHost) ?: return
                if (!isNothingWidget(host, cardHost) || !fullCard(owner, host)) return
                (XposedHelpers.getObjectField(drawable, "drawRect") as RectF).set(drawable.bounds)
                widgetPaint.color = selected
                widgetPaint.alpha = (XposedHelpers.getObjectField(drawable, "paint") as Paint).alpha
                XposedHelpers.callMethod(drawable, "drawShape", param.args[0], widgetPaint)
                param.result = null
            }
        })
        var previousColors = HomeScreenColors.KEYS.map { prefs.getString(it, "") }
        val widgetIndex = HomeScreenColors.KEYS.indexOf(HomeScreenColors.KEY_WIDGETS)
        prefs.addListener {
            val next = HomeScreenColors.KEYS.map { prefs.getString(it, "") }
            if (next == previousColors) return@addListener
            val widgetsChanged = next[widgetIndex] != previousColors[widgetIndex]
            previousColors = next
            main.post {
                if (widgetsChanged && color(HomeScreenColors.KEY_WIDGETS) == null) {
                    solidBackgrounds.toMap().forEach { (drawable, original) -> drawable.setColor(original) }
                    solidBackgrounds.clear()
                    plainBackgrounds.toMap().forEach { (drawable, original) -> drawable.color = original }
                    plainBackgrounds.clear()
                }
                if (widgetsChanged) {
                    hosts.toList().filter { it.isAttachedToWindow && isDesktop(it) }.forEach { refreshWidget(it, prefs) }
                }
                roots.toList().forEach { invalidateTree(it) }
            }
        }
    }

    private fun refreshWidget(host: View, prefs: Prefs) {
        if (!isDesktop(host)) return
        val selected = MaterialThemeConfig.parse(prefs.getString(HomeScreenColors.KEY_WIDGETS, ""))
        if (selected == null && host !in appliedWidgets) return
        try {
            refreshing.set(true)
            val original = widgetMappings[host]
            if (selected == null && original == null) XposedHelpers.callMethod(host, "resetColorResources")
            else XposedHelpers.callMethod(host, "setColorResources", original ?: SparseIntArray())
            // Both native setters reapply their content when the mapping changes.
            if (selected == null) appliedWidgets.remove(host)
            host.invalidate()
        } catch (t: Throwable) {
            XposedBridge.log("$TAG Widget color refresh failed: ${t.message}")
        } finally {
            refreshing.remove()
        }
    }

    private fun invalidateTree(view: View) {
        view.invalidate()
        if (view is ViewGroup) for (index in 0 until view.childCount) invalidateTree(view.getChildAt(index))
    }

    private fun widgetPalette(resources: Resources, original: SparseIntArray?, background: Int): SparseIntArray {
        val colors = original?.clone() ?: SparseIntArray()
        val dark = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        val roles = mutableListOf("background", "surface", "surface_dim", "surface_bright", "surface_variant", "widget_background",
            "surface_container_lowest", "surface_container_low", "surface_container", "surface_container_high", "surface_container_highest",
            "on_background", "on_surface", "on_surface_variant")
        for (tone in listOf(0, 10, 50, 100, 200, 300, 400, 500, 600, 700, 800, 900, 1000)) roles.add("neutral1_$tone")
        for (role in roles) for (suffix in listOf("", "_light", "_dark")) {
            val value = HomeScreenColors.widgetColor(role, background, if (suffix == "_light") false else if (suffix == "_dark") true else dark) ?: continue
            val id = resources.getIdentifier("system_$role$suffix", "color", "android")
            if (id != 0) colors.put(id, value)
        }
        return colors
    }

    private fun isDesktop(view: View): Boolean {
        var current: View? = view
        while (current != null) {
            if (generateSequence(current.javaClass as Class<*>?) { it.superclass }.any {
                it.name == "com.android.launcher3.Workspace" || it.name == "com.android.launcher3.Hotseat" ||
                    it.name == "com.android.launcher3.folder.Folder"
            }) return true
            current = current.parent as? View
        }
        return false
    }

    private fun widgetHost(view: View, cardHost: Class<*>): View? {
        var current: View? = view
        while (current != null) {
            if (current is AppWidgetHostView || cardHost.isInstance(current)) return current.takeIf { isDesktop(it) }
            current = current.parent as? View
        }
        return null
    }

    private fun ownerView(drawable: Drawable): View? {
        var callback = drawable.callback
        repeat(8) {
            if (callback is View) return callback as View
            callback = (callback as? Drawable)?.callback ?: return null
        }
        return null
    }

    private fun fullCard(view: View, host: View): Boolean = host.width > 0 && host.height > 0 &&
        view.width >= host.width * 0.8f && view.height >= host.height * 0.8f

    private fun isNothingWidget(host: View, cardHost: Class<*>): Boolean = try {
        val info = XposedHelpers.callMethod(host, "getAppWidgetInfo")
        val packageName = if (cardHost.isInstance(host)) XposedHelpers.callMethod(info, "H") as? String
            else (info as? android.appwidget.AppWidgetProviderInfo)?.provider?.packageName
        packageName == "com.nothing.hearthstone"
    } catch (_: Throwable) { false }
}
