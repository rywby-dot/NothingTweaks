package com.souleven.nothingos.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.TextView
import androidx.core.widget.addTextChangedListener
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.card.MaterialCardView
import com.google.android.material.textfield.TextInputEditText
import com.souleven.nothingos.R

class SettingsSearchActivity : BaseSettingsActivity() {
    override val showBackButton = true
    override val fallbackTitle: CharSequence get() = getString(R.string.search_settings)
    override fun createContent(): Fragment = SettingsSearchFragment()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
            WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
    }
}

class SettingsSearchFragment : Fragment(R.layout.fragment_settings_search) {
    private var query = ""

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val input = view.findViewById<TextInputEditText>(R.id.settings_search_input)
        val empty = view.findViewById<TextView>(R.id.settings_search_empty)
        val recycler = view.findViewById<RecyclerView>(R.id.settings_search_results)
        val entries = settingsSearchIndex(requireContext())
        val adapter = SearchResultsAdapter { entry ->
            CategoryActivity.open(requireContext(), entry.category, entry.categoryTitle, entry.key)
        }
        recycler.layoutManager = LinearLayoutManager(requireContext())
        recycler.adapter = adapter
        recycler.itemAnimator = null
        recycler.clipToPadding = false
        fun filter(value: String) {
            query = value
            val results = filterSettings(entries, value)
            adapter.submit(results)
            empty.setText(if (value.isBlank()) R.string.search_settings_hint else R.string.no_features_found)
            empty.visibility = if (results.isEmpty()) View.VISIBLE else View.GONE
        }
        input.setText(savedInstanceState?.getString("query").orEmpty())
        input.addTextChangedListener { filter(it?.toString().orEmpty()) }
        filter(input.text?.toString().orEmpty())
        input.requestFocus()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("query", query)
    }
}

private class SearchResultsAdapter(private val open: (SettingSearchEntry) -> Unit) :
    RecyclerView.Adapter<SearchResultsAdapter.Holder>() {
    private var entries: List<SettingSearchEntry> = emptyList()

    fun submit(entries: List<SettingSearchEntry>) {
        val oldCount = this.entries.size
        this.entries = entries
        if (oldCount > 0) notifyItemRangeRemoved(0, oldCount)
        if (entries.isNotEmpty()) notifyItemRangeInserted(0, entries.size)
    }

    override fun getItemCount() = entries.size
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder = Holder(
        LayoutInflater.from(parent.context).inflate(R.layout.item_setting_search, parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val entry = entries[position]
        holder.title.text = entry.title
        holder.summary.text = entry.categoryTitle + if (entry.summary.isBlank()) "" else "\n${entry.summary}"
        val density = holder.itemView.resources.displayMetrics.density
        holder.card.shapeAppearanceModel = holder.card.shapeAppearanceModel.toBuilder()
            .setTopLeftCornerSize(if (position == 0) 20 * density else 4 * density)
            .setTopRightCornerSize(if (position == 0) 20 * density else 4 * density)
            .setBottomLeftCornerSize(if (position == entries.lastIndex) 20 * density else 4 * density)
            .setBottomRightCornerSize(if (position == entries.lastIndex) 20 * density else 4 * density).build()
        holder.itemView.setOnClickListener { open(entry) }
    }

    class Holder(view: View) : RecyclerView.ViewHolder(view) {
        val card = view as MaterialCardView
        val title: TextView = view.findViewById(android.R.id.title)
        val summary: TextView = view.findViewById(android.R.id.summary)
    }
}
