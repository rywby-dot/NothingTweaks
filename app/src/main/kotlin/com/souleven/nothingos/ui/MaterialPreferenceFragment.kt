package com.souleven.nothingos.ui

import android.graphics.Color
import android.os.Bundle
import android.view.View
import androidx.preference.PreferenceFragmentCompat
import com.google.android.material.color.MaterialColors

abstract class MaterialPreferenceFragment : PreferenceFragmentCompat() {
    companion object { const val ARG_SCROLL_KEY = "scroll_to_preference" }

    open val screenTitle: CharSequence? get() = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        view.setBackgroundColor(MaterialColors.getColor(requireContext(), android.R.attr.colorBackground, Color.BLACK))
        listView.apply {
            isNestedScrollingEnabled = true
            clipToPadding = false
            itemAnimator = null
            addItemDecoration(GroupedPreferenceDecoration { preferenceScreen })
            val density = resources.displayMetrics.density
            setPadding(0, (8 * density).toInt(), 0, (24 * density).toInt())
        }
        setDivider(null)
        arguments?.getString(ARG_SCROLL_KEY)?.let { key ->
            listView.post { if (isAdded) scrollToPreference(key) }
        }
    }
}
