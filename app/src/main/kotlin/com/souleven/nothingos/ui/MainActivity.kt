package com.souleven.nothingos.ui

import androidx.fragment.app.Fragment

class MainActivity : BaseSettingsActivity() {
    override fun createContent(): Fragment = CategoryListFragment()

    fun openCategory(key: String, title: String) {
        CategoryActivity.open(this, key, title)
    }
}
