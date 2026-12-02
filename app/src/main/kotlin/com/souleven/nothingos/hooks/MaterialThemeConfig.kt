package com.souleven.nothingos.hooks

import java.util.Locale

data class MaterialThemeConfig(
    val enabled: Boolean = false,
    val mode: String = MODE_SEED,
    val seed: Int? = null,
    val families: Map<Family, Int> = emptyMap(),
    val amoled: String = AMOLED_OFF
) {
    enum class Family(val suffix: String) {
        PRIMARY("primary"), SECONDARY("secondary"), TERTIARY("tertiary"),
        NEUTRAL("neutral"), NEUTRAL_VARIANT("neutral_variant");

        val key: String get() = "pref_material_$suffix"
    }

    fun encode(): String = (listOf("1", if (enabled) "1" else "0", mode, amoled, format(seed)) +
        Family.entries.map { format(families[it]) }).joinToString("|")

    fun blackSurface(role: String): Boolean {
        if (!enabled || amoled == AMOLED_OFF) return false
        if (role in BASE_SURFACES) return true
        return amoled == AMOLED_ALL && (role in ALL_SURFACES ||
            role.startsWith("surface_container") || role.startsWith("surface_effect_") ||
            LEGACY_DARK_TONE.matches(role))
    }

    fun needsLightForeground(role: String): Boolean = enabled && amoled == AMOLED_ALL &&
        (role in INVERSE_FOREGROUNDS || role.startsWith("on_") && blackSurface(role.removePrefix("on_")))

    companion object {
        const val KEY_ENABLED = "pref_material_enabled"
        const val KEY_MODE = "pref_material_mode"
        const val KEY_SEED = "pref_material_seed"
        const val KEY_AMOLED = "pref_material_amoled"
        const val KEY_APPLIED = "pref_material_applied"
        const val KEY_APPLY = "pref_material_apply"
        const val MODE_SEED = "seed"
        const val MODE_FAMILIES = "families"
        const val AMOLED_OFF = "off"
        const val AMOLED_BACKGROUND = "background"
        const val AMOLED_ALL = "all"
        private val HEX = Regex("[0-9a-fA-F]{6}")
        private val LEGACY_DARK_TONE = Regex("(?:accent[123]|neutral[12])_(?:600|700|800|900|1000)")
        private val BASE_SURFACES = setOf("background", "surface", "surface_dim",
            "surface_container_lowest", "under_surface", "overview_background")
        private val ALL_SURFACES = setOf("surface_bright", "surface_variant", "surface_tint", "outline", "outline_variant",
            "inverse_surface", "primary_container", "secondary_container", "tertiary_container",
            "error_container", "primary_fixed", "primary_fixed_dim", "secondary_fixed",
            "secondary_fixed_dim", "tertiary_fixed", "tertiary_fixed_dim", "widget_background",
            "theme_app", "theme_app_ring", "theme_notif", "shade_active", "shade_inactive", "shade_disabled")
        private val INVERSE_FOREGROUNDS = setOf("inverse_on_surface", "inverse_primary",
            "on_primary_fixed", "on_primary_fixed_variant", "on_secondary_fixed",
            "on_secondary_fixed_variant", "on_tertiary_fixed", "on_tertiary_fixed_variant",
            "on_shade_active", "on_shade_active_variant", "on_theme_app")

        fun isColorKey(key: String?): Boolean = key == KEY_SEED || Family.entries.any { it.key == key }

        /** Empty selects automatic generation. System palettes use opaque RGB colors. */
        fun normalize(raw: String): String? {
            val hex = raw.trim().removePrefix("#")
            if (hex.isEmpty()) return if (raw.trim().isEmpty()) "" else null
            return if (HEX.matches(hex)) "#${hex.uppercase(Locale.ROOT)}" else null
        }

        fun parse(raw: String): Int? = normalize(raw)?.takeIf { it.isNotEmpty() }
            ?.substring(1)?.toInt(16)?.or(0xFF000000.toInt())

        private fun format(color: Int?): String = color?.let {
            String.format(Locale.ROOT, "#%06X", it and 0xFFFFFF)
        }.orEmpty()

        fun fromDraft(enabled: Boolean, read: (String) -> String): MaterialThemeConfig = MaterialThemeConfig(
            enabled = enabled,
            mode = read(KEY_MODE).takeIf { it == MODE_FAMILIES } ?: MODE_SEED,
            seed = parse(read(KEY_SEED)),
            families = Family.entries.mapNotNull { family -> parse(read(family.key))?.let { family to it } }.toMap(),
            amoled = read(KEY_AMOLED).takeIf { it in setOf(AMOLED_BACKGROUND, AMOLED_ALL) } ?: AMOLED_OFF
        )

        fun decode(value: String): MaterialThemeConfig {
            val fields = value.split('|')
            if (fields.size != 10 || fields[0] != "1" || fields[1] !in setOf("0", "1") ||
                fields[2] !in setOf(MODE_SEED, MODE_FAMILIES) ||
                fields[3] !in setOf(AMOLED_OFF, AMOLED_BACKGROUND, AMOLED_ALL) ||
                fields.drop(4).any { normalize(it) == null }) return MaterialThemeConfig()
            return MaterialThemeConfig(fields[1] == "1", fields[2], parse(fields[4]),
                Family.entries.mapIndexedNotNull { index, family ->
                    parse(fields[index + 5])?.let { family to it }
                }.toMap(), fields[3])
        }
    }
}
