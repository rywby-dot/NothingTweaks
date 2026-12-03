package com.souleven.nothingos.ui

import android.content.Context
import android.content.res.ColorStateList
import android.content.res.TypedArray
import android.graphics.Color
import android.text.InputType
import android.util.AttributeSet
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import androidx.core.widget.addTextChangedListener
import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.color.MaterialColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.souleven.nothingos.R

class ColorPreference @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : Preference(context, attrs) {
    private val allowAlpha: Boolean
    private var value = "off"
    private var defaultValue = "off"

    init {
        val a = context.obtainStyledAttributes(attrs, R.styleable.ColorPreference)
        allowAlpha = a.getBoolean(R.styleable.ColorPreference_allowAlpha, true)
        a.recycle()
        widgetLayoutResource = R.layout.preference_widget_color
    }

    override fun onGetDefaultValue(a: TypedArray, index: Int): Any = a.getString(index) ?: "off"

    override fun onSetInitialValue(defaultValue: Any?) {
        this.defaultValue = defaultValue as? String ?: "off"
        value = getPersistedString(this.defaultValue)
        refreshSummary()
    }

    fun refreshSummary() {
        summary = if (value == "off") context.getString(R.string.color_system_default) else value
        notifyChanged()
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        val preview = holder.findViewById(R.id.color_preview) as MaterialCardView
        preview.alpha = if (isEnabled) 1f else 0.38f
        preview.setCardBackgroundColor(normalize(value)?.let(Color::parseColor)
            ?: MaterialColors.getColor(preview, com.google.android.material.R.attr.colorSurfaceContainerHighest))
    }

    private fun normalize(raw: String): String? {
        val hex = raw.trim().removePrefix("#")
        if (hex.any { it.digitToIntOrNull(16) == null }) return null
        return when {
            hex.length == 6 -> "#${if (allowAlpha) "FF" else ""}${hex.uppercase()}"
            allowAlpha && hex.length == 8 -> "#${hex.uppercase()}"
            else -> null
        }
    }

    override fun onClick() {
        val builder = MaterialAlertDialogBuilder(context)
        val themed = builder.context
        val density = themed.resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()
        val layout = LinearLayout(themed).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(8), dp(24), dp(8))
        }
        val field = TextInputLayout(themed).apply {
            boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_OUTLINE
            hint = if (allowAlpha) "#AARRGGBB" else "#RRGGBB"
            helperText = if (allowAlpha) null else themed.getString(R.string.app_accent_help)
        }
        val input = TextInputEditText(field.context).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            setSingleLine()
            setText(value.takeUnless { it == "off" }.orEmpty())
        }
        field.addView(input)
        val grid = GridLayout(themed).apply {
            columnCount = 4
            setPadding(0, 0, 0, dp(16))
        }
        val palette = listOf("D71921", "C2410C", "B8860B", "0B8043", "00838F", "1565C0",
            "6750A4", "B0005A", "795548", "777777", "000000", "FFFFFF")
        val buttons = palette.map { hex ->
            val color = Color.parseColor("#$hex")
            MaterialButton(themed).apply {
                layoutParams = GridLayout.LayoutParams().apply {
                    width = 0
                    height = dp(48)
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    setMargins(dp(4), dp(4), dp(4), dp(4))
                }
                minWidth = dp(48)
                minimumWidth = dp(48)
                insetTop = 0
                insetBottom = 0
                cornerRadius = dp(24)
                backgroundTintList = ColorStateList.valueOf(color)
                setTextColor(if (ColorUtils.calculateContrast(Color.BLACK, color) > ColorUtils.calculateContrast(Color.WHITE, color)) Color.BLACK else Color.WHITE)
                strokeWidth = dp(1)
                strokeColor = ColorStateList.valueOf(MaterialColors.getColor(this, com.google.android.material.R.attr.colorOutline))
                contentDescription = "#$hex"
                tooltipText = "#$hex"
                setOnClickListener { input.setText(normalize("#$hex")) }
                grid.addView(this)
            }
        }
        val preview = TextView(themed).apply {
            gravity = android.view.Gravity.CENTER
            setText(R.string.color_preview)
            setPadding(dp(16), dp(16), dp(16), dp(16))
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_TitleMedium)
        }
        val previewCard = MaterialCardView(themed).apply {
            radius = dp(16).toFloat()
            strokeWidth = dp(1)
            strokeColor = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOutline)
            addView(preview)
        }
        fun updatePreview() {
            val normalized = normalize(input.text?.toString().orEmpty())
            field.error = null
            val surface = MaterialColors.getColor(preview, com.google.android.material.R.attr.colorSurface)
            val color = normalized?.let(Color::parseColor) ?: surface
            previewCard.setCardBackgroundColor(color)
            val composite = ColorUtils.compositeColors(color, surface)
            preview.setTextColor(if (ColorUtils.calculateContrast(Color.BLACK, composite) > ColorUtils.calculateContrast(Color.WHITE, composite)) Color.BLACK else Color.WHITE)
            for ((index, button) in buttons.withIndex()) button.text =
                if (normalized?.takeLast(6) == palette[index]) "✓" else ""
        }
        input.addTextChangedListener { updatePreview() }
        updatePreview()
        layout.addView(grid)
        layout.addView(field)
        layout.addView(previewCard, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(16) })
        fun save(selected: String): Boolean {
            if (!callChangeListener(selected)) return false
            value = selected
            persistString(value)
            refreshSummary()
            return true
        }
        val dialog = builder.setTitle(title)
            .setView(ScrollView(themed).apply { addView(layout) })
            .setPositiveButton(android.R.string.ok, null)
            .setNegativeButton(android.R.string.cancel, null)
            .setNeutralButton(R.string.reset_txt) { _, _ -> save(defaultValue) }
            .show()
        dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).setOnClickListener {
            val normalized = normalize(input.text?.toString().orEmpty())
            if (normalized == null) {
                field.error = themed.getString(if (allowAlpha) R.string.color_hex_error else R.string.app_accent_error)
            } else if (save(normalized)) dialog.dismiss()
        }
    }
}
