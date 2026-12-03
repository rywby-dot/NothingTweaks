package com.souleven.nothingos.ui

import android.os.Bundle
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import com.souleven.nothingos.R
import org.xmlpull.v1.XmlPullParser

class CategoryListFragment : MaterialPreferenceFragment() {
    private var status: ModuleStatusPreference? = null
    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        val context = preferenceManager.context
        preferenceScreen = preferenceManager.createPreferenceScreen(context)
        preferenceScreen.addPreference(SettingsSearchPreference(context))
        preferenceScreen.addPreference(ModuleStatusPreference(context).also { status = it })
        val categories = linkedMapOf(AppAppearance.CATEGORY to getString(R.string.app_settings_title))
        resources.getXml(R.xml.preferences).use { parser ->
            while (parser.eventType != XmlPullParser.END_DOCUMENT) {
                if (parser.eventType == XmlPullParser.START_TAG && parser.name == "PreferenceCategory") {
                    val key = parser.getAttributeValue(APP_NAMESPACE, "key")
                    val title = parser.getAttributeResourceValue(APP_NAMESPACE, "title", 0)
                    if (key != null && title != 0) categories[key] = getString(title)
                }
                parser.next()
            }
        }

        fun addCategory(group: PreferenceCategory, key: String, title: String) {
            group.addPreference(Preference(context).apply {
                this.key = "menu_$key"
                this.title = title
                isPersistent = false
                isIconSpaceReserved = false
                widgetLayoutResource = R.layout.preference_widget_category
                setOnPreferenceClickListener {
                    (requireActivity() as MainActivity).openCategory(key, title)
                    true
                }
            })
        }

        for ((index, section) in SECTIONS.withIndex()) {
            val group = PreferenceCategory(context).apply {
                setTitle(section.first)
                isIconSpaceReserved = false
            }
            preferenceScreen.addPreference(group)
            for (key in section.second) {
                val title = categories.remove(key) ?: continue
                addCategory(group, key, title)
            }
            // Keep future categories accessible even before they are assigned to a section.
            if (index == SECTIONS.lastIndex) {
                for ((key, title) in categories) addCategory(group, key, title)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        status?.refresh()
    }

    companion object {
        private const val APP_NAMESPACE = "http://schemas.android.com/apk/res-auto"
        private val SECTIONS = listOf(
            R.string.menu_interface to listOf("cat_material_theme", "cat_statusbar", "cat_navigation", "cat_lockscreen"),
            R.string.menu_device to listOf("cat_battery", "cat_fingerprint", "cat_features", "cat_capture", "cat_ai_misc", AppAppearance.CATEGORY)
        )
    }
}
