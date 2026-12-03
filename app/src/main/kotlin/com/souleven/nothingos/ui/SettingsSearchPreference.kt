package com.souleven.nothingos.ui

import android.content.Context
import android.content.Intent
import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder
import com.google.android.material.search.SearchBar
import com.souleven.nothingos.R

internal class SettingsSearchPreference(context: Context) : Preference(context) {
    init {
        isPersistent = false
        isSelectable = false
        layoutResource = R.layout.preference_settings_search
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        holder.findViewById(R.id.settings_search_bar).setOnClickListener {
            context.startActivity(Intent(context, SettingsSearchActivity::class.java))
        }
    }
}
