package com.souleven.nothingos.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.fragment.app.Fragment

/** A separate window lets Android provide its native cross-activity predictive back animation. */
class CategoryActivity : BaseSettingsActivity() {
    override val showBackButton = true
    override val fallbackTitle: CharSequence get() = intent.getStringExtra(SettingsFragment.ARG_TITLE) ?: super.fallbackTitle

    override fun createContent(): Fragment {
        val key = intent.getStringExtra(SettingsFragment.ARG_CATEGORY)
        return if (key == AppAppearance.CATEGORY) AppSettingsFragment().apply {
            arguments = intent.extras
        } else SettingsFragment().apply { arguments = intent.extras }
    }

    companion object {
        fun open(context: Context, key: String, title: String, preference: String? = null) {
            context.startActivity(Intent(context, CategoryActivity::class.java).apply {
                putExtra(SettingsFragment.ARG_CATEGORY, key)
                putExtra(SettingsFragment.ARG_TITLE, title)
                putExtra(MaterialPreferenceFragment.ARG_SCROLL_KEY, preference)
            })
        }
    }
}
