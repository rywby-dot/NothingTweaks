package com.souleven.nothingos.ui

import android.graphics.Canvas
import android.graphics.Rect
import android.view.View
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceGroup
import androidx.preference.PreferenceScreen
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.card.MaterialCardView
import com.google.android.material.color.MaterialColors
import com.souleven.nothingos.R
import java.util.WeakHashMap

/** Adjacent preferences in the same category form a single surface. */
internal class GroupedPreferenceDecoration(private val screen: () -> PreferenceScreen?) : RecyclerView.ItemDecoration() {
    private val shapes = WeakHashMap<MaterialCardView, Int>()
    private var items: List<Preference> = emptyList()

    private fun visibleItems(): List<Preference> {
        val result = mutableListOf<Preference>()
        fun append(group: PreferenceGroup) {
            for (index in 0 until group.preferenceCount) {
                val preference = group.getPreference(index)
                if (!preference.isVisible) continue
                result.add(preference)
                if (preference is PreferenceGroup && preference !is PreferenceScreen) append(preference)
            }
        }
        screen()?.let { append(it) }
        return result
    }

    private fun item(position: Int): Preference? = items.getOrNull(position)

    private fun grouped(a: Preference?, b: Preference?): Boolean = a != null && b != null &&
        a !is PreferenceCategory && b !is PreferenceCategory &&
        a !is ModuleStatusPreference && b !is ModuleStatusPreference && a.parent === b.parent

    private fun card(view: View): MaterialCardView? =
        view as? MaterialCardView ?: view.findViewById(R.id.info_note_card)

    override fun getItemOffsets(outRect: Rect, view: View, parent: RecyclerView, state: RecyclerView.State) {
        if (card(view) != null) outRect.top = (2 * parent.resources.displayMetrics.density).toInt()
    }

    override fun onDraw(canvas: Canvas, parent: RecyclerView, state: RecyclerView.State) {
        items = visibleItems().takeIf { it.size == parent.adapter?.itemCount } ?: emptyList()
        val radius = 20 * parent.resources.displayMetrics.density
        val innerRadius = 4 * parent.resources.displayMetrics.density
        for (index in 0 until parent.childCount) {
            val view = parent.getChildAt(index)
            val position = parent.getChildAdapterPosition(view)
            if (position == RecyclerView.NO_POSITION) continue
            val preference = item(position) ?: continue
            if (preference is PreferenceCategory || preference is ModuleStatusPreference) continue
            val card = card(view) ?: continue
            val first = !grouped(item(position - 1), preference)
            val last = !grouped(preference, item(position + 1))
            val shape = (if (first) 1 else 0) or (if (last) 2 else 0)
            if (shapes[card] == shape) continue
            card.shapeAppearanceModel = card.shapeAppearanceModel.toBuilder()
                .setTopLeftCornerSize(if (first) radius else innerRadius)
                .setTopRightCornerSize(if (first) radius else innerRadius)
                .setBottomLeftCornerSize(if (last) radius else innerRadius)
                .setBottomRightCornerSize(if (last) radius else innerRadius)
                .build()
            shapes[card] = shape
        }
    }

}
