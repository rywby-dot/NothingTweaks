package com.souleven.nothingos.ui

import android.content.Context
import com.souleven.nothingos.R
import org.xmlpull.v1.XmlPullParser
import java.text.Normalizer
import java.util.Locale

internal data class SettingSearchEntry(
    val key: String, val title: String, val summary: String, val category: String, val categoryTitle: String
)

internal fun filterSettings(entries: List<SettingSearchEntry>, query: String): List<SettingSearchEntry> {
    fun normalize(text: String) = Normalizer.normalize(text, Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "").lowercase(Locale.ROOT)
    val normalized = normalize(query.trim())
    if (normalized.isEmpty()) return emptyList()
    val words = normalized.split(Regex("\\s+"))
    return entries.filter { entry ->
        val text = normalize("${entry.title} ${entry.summary} ${entry.categoryTitle}")
        words.all { it in text }
    }.sortedWith(compareBy<SettingSearchEntry> {
        val title = normalize(it.title)
        when { title.startsWith(normalized) -> 0; normalized in title -> 1; else -> 2 }
    }.thenBy { it.title })
}

internal fun settingsSearchIndex(context: Context): List<SettingSearchEntry> {
    val entries = mutableListOf<SettingSearchEntry>()
    val namespace = "http://schemas.android.com/apk/res-auto"
    for ((xml, appSettings) in listOf(R.xml.preferences to false, R.xml.app_preferences to true)) {
        context.resources.getXml(xml).use { parser ->
            var category = ""
            var categoryTitle = ""
            fun attribute(name: String): String {
                val id = parser.getAttributeResourceValue(namespace, name, 0)
                return if (id != 0) context.getString(id) else parser.getAttributeValue(namespace, name).orEmpty()
            }
            while (parser.eventType != XmlPullParser.END_DOCUMENT) {
                if (parser.eventType == XmlPullParser.START_TAG) {
                    if (parser.name == "PreferenceCategory") {
                        category = if (appSettings) AppAppearance.CATEGORY else attribute("key")
                        categoryTitle = if (appSettings) context.getString(R.string.app_settings_title) else attribute("title")
                    } else if (parser.name != "PreferenceScreen" && category.isNotEmpty()) {
                        val key = attribute("key")
                        val title = attribute("title")
                        if (key.isNotEmpty() && title.isNotEmpty()) {
                            entries += SettingSearchEntry(key, title, attribute("summary"), category, categoryTitle)
                        }
                    }
                }
                parser.next()
            }
        }
    }
    return entries
}
