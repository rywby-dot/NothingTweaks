package com.souleven.nothingos.ui

import android.content.Context
import android.content.res.TypedArray
import android.util.AttributeSet
import android.widget.TextView
import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder
import com.google.android.material.slider.Slider
import com.souleven.nothingos.R
import java.text.NumberFormat
import kotlin.math.roundToInt

class MaterialSliderPreference @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : Preference(context, attrs) {
    private val min: Int
    private val max: Int
    private val increment: Int
    private var value = 0

    init {
        val a = context.obtainStyledAttributes(attrs, androidx.preference.R.styleable.SeekBarPreference)
        min = a.getInt(androidx.preference.R.styleable.SeekBarPreference_min, 0)
        max = a.getInt(androidx.preference.R.styleable.SeekBarPreference_android_max, 100).coerceAtLeast(min + 1)
        increment = a.getInt(androidx.preference.R.styleable.SeekBarPreference_seekBarIncrement, 1).coerceAtLeast(1)
        a.recycle()
        layoutResource = R.layout.preference_material_slider
        isSelectable = false
    }

    override fun onGetDefaultValue(a: TypedArray, index: Int): Any = a.getInt(index, min)

    override fun onSetInitialValue(defaultValue: Any?) {
        value = getPersistedInt(defaultValue as? Int ?: min).coerceIn(min, max)
    }

    private fun format(value: Int): String = when (key) {
        "pref_battery_cap_level", "pref_reverse_charging_level", "pref_statusbar_white_opacity" ->
            NumberFormat.getPercentInstance().format(value / 100.0)
        "pref_status_bar_padding" -> if (value == -1) context.getString(R.string.status_bar_padding_default) else "${value * 5} px"
        else -> NumberFormat.getIntegerInstance().format(value)
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        val slider = holder.findViewById(R.id.material_slider) as Slider
        val label = holder.findViewById(R.id.slider_value) as TextView
        slider.clearOnChangeListeners()
        slider.clearOnSliderTouchListeners()
        slider.valueFrom = min.toFloat()
        slider.valueTo = max.toFloat()
        slider.stepSize = increment.toFloat()
        slider.value = value.toFloat()
        slider.isEnabled = isEnabled
        slider.contentDescription = title
        slider.setLabelFormatter { format(it.roundToInt()) }
        label.text = format(value)
        var tracking = false
        fun commit() {
            val selected = slider.value.roundToInt()
            if (selected == value) return
            if (callChangeListener(selected)) {
                value = selected
                persistInt(selected)
            } else {
                slider.value = value.toFloat()
            }
            label.text = format(value)
        }
        slider.addOnChangeListener { _, selected, fromUser ->
            label.text = format(selected.roundToInt())
            if (fromUser && !tracking) commit()
        }
        slider.addOnSliderTouchListener(object : Slider.OnSliderTouchListener {
            override fun onStartTrackingTouch(slider: Slider) { tracking = true }
            override fun onStopTrackingTouch(slider: Slider) {
                tracking = false
                commit()
            }
        })
    }
}
