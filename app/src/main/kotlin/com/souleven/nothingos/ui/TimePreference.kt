package com.souleven.nothingos.ui

import android.content.Context
import android.content.res.TypedArray
import android.text.format.DateFormat
import android.util.AttributeSet
import android.widget.TimePicker
import androidx.core.content.ContextCompat
import androidx.preference.Preference
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.souleven.nothingos.R
import java.util.Calendar

class TimePreference @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : Preference(context, attrs) {
    private var defaultMinutes = 0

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

    override fun onClick() {
        val builder = MaterialAlertDialogBuilder(context)
        val picker = TimePicker(builder.context).apply {
            setIs24HourView(DateFormat.is24HourFormat(context))
            hour = minutes / 60
            minute = minutes % 60
        }
        builder.setTitle(title)
            .setBackground(ContextCompat.getDrawable(context, R.drawable.dialog_background))
            .setView(picker)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                val selected = picker.hour * 60 + picker.minute
                if (callChangeListener(selected)) {
                    persistInt(selected)
                    refreshSummary()
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .create().show()
    }
}
