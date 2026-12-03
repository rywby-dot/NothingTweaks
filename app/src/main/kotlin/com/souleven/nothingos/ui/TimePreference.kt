package com.souleven.nothingos.ui

import android.content.Context
import android.content.res.TypedArray
import android.text.format.DateFormat
import android.util.AttributeSet
import androidx.fragment.app.FragmentManager
import androidx.preference.Preference
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import java.util.Calendar

class TimePreference @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : Preference(context, attrs) {
    private var defaultMinutes = 0
    private var manager: FragmentManager? = null
    private val pickerTag: String get() = "time_picker_$key"
    val minutes: Int get() = getPersistedInt(defaultMinutes)

    override fun onGetDefaultValue(a: TypedArray, index: Int): Any = a.getInt(index, 0)

    override fun onSetInitialValue(defaultValue: Any?) {
        defaultMinutes = defaultValue as? Int ?: 0
        persistInt(minutes)
        refreshSummary()
    }

    fun refreshSummary() {
        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, minutes / 60)
            set(Calendar.MINUTE, minutes % 60)
        }
        summary = DateFormat.getTimeFormat(context).format(calendar.time)
    }

    fun bindPicker(manager: FragmentManager) {
        this.manager = manager
        (manager.findFragmentByTag(pickerTag) as? MaterialTimePicker)?.let { attach(it) }
    }

    private fun attach(picker: MaterialTimePicker) {
        picker.clearOnPositiveButtonClickListeners()
        picker.addOnPositiveButtonClickListener {
            val selected = picker.hour * 60 + picker.minute
            if (callChangeListener(selected)) {
                persistInt(selected)
                refreshSummary()
            }
        }
    }

    override fun onClick() {
        val manager = manager ?: return
        if (manager.isStateSaved || manager.findFragmentByTag(pickerTag) != null) return
        val picker = MaterialTimePicker.Builder()
            .setTimeFormat(if (DateFormat.is24HourFormat(context)) TimeFormat.CLOCK_24H else TimeFormat.CLOCK_12H)
            .setHour(minutes / 60).setMinute(minutes % 60).setTitleText(title).build()
        attach(picker)
        picker.show(manager, pickerTag)
    }
}
