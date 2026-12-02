package com.souleven.nothingos.hooks

import kotlin.math.pow

object HomeScreenColors {
    const val KEY_ICONS = "pref_home_icon_background"
    const val KEY_FOLDERS = "pref_home_folder_background"
    const val KEY_WIDGETS = "pref_home_widget_background"
    val KEYS = listOf(KEY_ICONS, KEY_FOLDERS, KEY_WIDGETS)

    fun isColorKey(key: String?): Boolean = key in KEYS

    fun foreground(background: Int): Int {
        fun channel(shift: Int): Double {
            val value = (background ushr shift and 255) / 255.0
            return if (value <= 0.04045) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)
        }
        val luminance = 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
        return if (luminance > 0.179) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
    }

    /** Only background and matching text roles; accents and images stay native. */
    fun widgetColor(role: String, background: Int, dark: Boolean): Int? {
        val name = role.removeSuffix("_light").removeSuffix("_dark")
        if (name in setOf("background", "surface", "surface_dim", "surface_bright", "surface_variant", "widget_background") ||
            name.startsWith("surface_container")) return background
        if (name in setOf("on_background", "on_surface", "on_surface_variant")) return foreground(background)
        val shade = name.takeIf { it.startsWith("neutral1_") }?.substringAfterLast('_')?.toIntOrNull() ?: return null
        return when {
            dark && shade >= 600 || !dark && shade <= 400 -> background
            dark && shade <= 300 || !dark && shade >= 600 -> foreground(background)
            else -> null
        }
    }
}
