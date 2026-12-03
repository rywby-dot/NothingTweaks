package com.souleven.nothingos.ui

import android.content.Context
import android.content.SharedPreferences
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.color.DynamicColors
import com.google.android.material.color.DynamicColorsOptions
import com.souleven.nothingos.R

internal object AppAppearance {
    const val CATEGORY = "cat_app"
    const val PREFS = "appearance"
    const val KEY_MONET = "app_monet"
    const val KEY_ACCENT = "app_accent"
    const val KEY_AMOLED = "app_amoled"
    const val DEFAULT_ACCENT = "#D71921"
    const val DEFAULT_MONET = true

    fun preferences(context: Context): SharedPreferences =
        context.createDeviceProtectedStorageContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun snapshot(context: Context): String {
        val prefs = preferences(context)
        return listOf(prefs.getBoolean(KEY_MONET, DEFAULT_MONET),
            prefs.getString(KEY_ACCENT, DEFAULT_ACCENT), prefs.getBoolean(KEY_AMOLED, false)).joinToString("|")
    }

    fun normalizeAccent(value: String): String? {
        val hex = value.trim().removePrefix("#")
        return if (hex.length == 6 && hex.all { it.digitToIntOrNull(16) != null }) "#${hex.uppercase()}" else null
    }

    fun seed(value: String): Int = (0xff000000L or
        (normalizeAccent(value) ?: DEFAULT_ACCENT).removePrefix("#").toLong(16)).toInt()

    fun apply(activity: AppCompatActivity) {
        val prefs = preferences(activity)
        if (prefs.getBoolean(KEY_MONET, DEFAULT_MONET)) {
            DynamicColors.applyToActivityIfAvailable(activity)
        } else {
            DynamicColors.applyToActivityIfAvailable(activity, DynamicColorsOptions.Builder()
                .setContentBasedSource(seed(prefs.getString(KEY_ACCENT, DEFAULT_ACCENT).orEmpty())).build())
        }
        if (prefs.getBoolean(KEY_AMOLED, false)) {
            activity.theme.applyStyle(R.style.ThemeOverlay_NothingTweaks_Amoled, true)
        }
    }
}
