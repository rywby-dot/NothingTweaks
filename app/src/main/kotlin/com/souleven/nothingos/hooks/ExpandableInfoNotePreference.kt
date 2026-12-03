package com.souleven.nothingos.hooks

import android.content.Context
import androidx.transition.TransitionManager
import androidx.transition.AutoTransition
import com.google.android.material.motion.MotionUtils
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder
import com.souleven.nothingos.R

class ExpandableInfoNotePreference @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : Preference(context, attrs) {

    private var isExpanded: Boolean = false

    init {
        layoutResource = R.layout.preference_info_note
        isSelectable = false
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)

        val card = holder.itemView.findViewById<View>(R.id.info_note_card) ?: holder.itemView
        val summaryView = holder.findViewById(android.R.id.summary) as? TextView
        val arrow = holder.findViewById(R.id.expand_arrow) as? ImageView

        summaryView?.visibility = if (isExpanded) View.VISIBLE else View.GONE
        arrow?.rotation = if (isExpanded) 180f else 0f

        card.isClickable = true
        card.setOnClickListener {
            isExpanded = !isExpanded
            val parent = holder.itemView.parent as? ViewGroup
            val duration = MotionUtils.resolveThemeDuration(context,
                com.google.android.material.R.attr.motionDurationMedium2, 300).toLong()
            val curve = MotionUtils.resolveThemeInterpolator(context,
                com.google.android.material.R.attr.motionEasingEmphasizedInterpolator,
                android.view.animation.PathInterpolator(0.2f, 0f, 0f, 1f))
            if (parent != null) {
                TransitionManager.beginDelayedTransition(parent, AutoTransition().apply {
                    this.duration = duration
                    interpolator = curve
                })
            }
            summaryView?.visibility = if (isExpanded) View.VISIBLE else View.GONE
            arrow?.animate()?.rotation(if (isExpanded) 180f else 0f)?.setDuration(duration)?.setInterpolator(curve)?.start()
        }
    }
}
