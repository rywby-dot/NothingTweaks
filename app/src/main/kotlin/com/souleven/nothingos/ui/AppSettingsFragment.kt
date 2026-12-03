package com.souleven.nothingos.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.preference.Preference
import com.souleven.nothingos.R

class AppSettingsFragment : MaterialPreferenceFragment() {
    override val screenTitle: CharSequence get() = getString(R.string.app_settings_title)

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        preferenceManager.setStorageDeviceProtected()
        preferenceManager.sharedPreferencesName = AppAppearance.PREFS
        setPreferencesFromResource(R.xml.app_preferences, rootKey)
        findPreference<Preference>("app_version")?.summary =
            requireContext().packageManager.getPackageInfo(requireContext().packageName, 0).versionName
        link("app_developer", getString(R.string.about_developer_url))
        link("app_fork", "https://github.com/rywby-dot")
        link("app_source", "https://github.com/rywby-dot/NothingTweaks")
        link("app_original", getString(R.string.about_source_url))
        link("app_issues", getString(R.string.about_issue_url))
        link("app_features", getString(R.string.about_feature_url))
    }

    private fun link(key: String, url: String) {
        findPreference<Preference>(key)?.setOnPreferenceClickListener {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            } catch (_: android.content.ActivityNotFoundException) {
                Toast.makeText(requireContext(), R.string.toast_browser_unavailable, Toast.LENGTH_SHORT).show()
            }
            true
        }
    }

}
