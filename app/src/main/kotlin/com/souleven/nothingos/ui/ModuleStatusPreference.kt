package com.souleven.nothingos.ui

import android.content.Context
import android.widget.TextView
import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder
import com.google.android.material.card.MaterialCardView
import com.google.android.material.color.MaterialColors
import com.souleven.nothingos.ModuleStatus
import com.souleven.nothingos.R

internal class ModuleStatusPreference(context: Context) : Preference(context) {
    init {
        isSelectable = false
        isPersistent = false
        layoutResource = R.layout.preference_material_card
    }

    fun refresh() = notifyChanged()

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        val active = ModuleStatus.isModuleActive()
        val container = if (active) com.google.android.material.R.attr.colorSecondaryContainer
            else com.google.android.material.R.attr.colorErrorContainer
        val foreground = if (active) com.google.android.material.R.attr.colorOnSecondaryContainer
            else com.google.android.material.R.attr.colorOnErrorContainer
        (holder.itemView as MaterialCardView).setCardBackgroundColor(MaterialColors.getColor(holder.itemView, container))
        (holder.findViewById(android.R.id.title) as TextView).apply {
            visibility = android.view.View.VISIBLE
            setText(if (active) R.string.status_active else R.string.status_inactive)
            setTextColor(MaterialColors.getColor(this, foreground))
        }
        (holder.findViewById(android.R.id.summary) as TextView).apply {
            setText(if (active) R.string.status_active_desc else R.string.status_inactive_desc)
            setTextColor(MaterialColors.getColor(this, foreground))
            visibility = android.view.View.VISIBLE
        }
    }
}
