package com.souleven.nothingos.ui

import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import android.content.SharedPreferences
import android.view.View
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.lifecycleScope
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.appbar.CollapsingToolbarLayout
import com.google.android.material.appbar.MaterialToolbar
import com.souleven.nothingos.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

abstract class BaseSettingsActivity : AppCompatActivity(), SharedPreferences.OnSharedPreferenceChangeListener {
    protected open val showBackButton = false
    protected open val fallbackTitle: CharSequence get() = getString(R.string.app_name)
    protected abstract fun createContent(): Fragment
    private var appearance = ""
    private var recreatePosted = false

    override fun attachBaseContext(newBase: Context) {
        val base = if (AppAppearance.preferences(newBase).getBoolean(AppAppearance.KEY_AMOLED, false)) {
            val config = Configuration(newBase.resources.configuration).apply {
                uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or Configuration.UI_MODE_NIGHT_YES
            }
            newBase.createConfigurationContext(config)
        } else newBase
        super.attachBaseContext(base)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        delegate.localNightMode = if (AppAppearance.preferences(this).getBoolean(AppAppearance.KEY_AMOLED, false))
            AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        AppAppearance.apply(this)
        enableEdgeToEdge()
        val state = savedInstanceState?.takeIf { it.getInt("navigation_schema") == 2 }
        super.onCreate(state)
        setContentView(R.layout.activity_main)
        val toolbar = findViewById<MaterialToolbar>(R.id.toolbar)
        toolbar.setNavigationOnClickListener { finish() }
        toolbar.inflateMenu(R.menu.main_menu)
        toolbar.menu.findItem(R.id.action_restart)?.icon?.setTint(
            com.google.android.material.color.MaterialColors.getColor(toolbar, com.google.android.material.R.attr.colorOnSurface))
        lifecycleScope.launch {
            val hasRoot = withContext(Dispatchers.IO) {
                try {
                    Runtime.getRuntime().exec(arrayOf("su", "-c", "id")).waitFor() == 0
                } catch (_: Exception) { false }
            }
            toolbar.setOnMenuItemClickListener { item ->
                if (item.itemId != R.id.action_restart) return@setOnMenuItemClickListener false
                if (hasRoot) {
                    lifecycleScope.launch(Dispatchers.IO) {
                        try {
                            Runtime.getRuntime().exec(arrayOf("su", "-c",
                                "pkill systemui; pkill launcher; pkill -f com.google.android.inputmethod.latin"))
                        } catch (e: Exception) {
                            android.util.Log.w("NothingTweaks", "Could not restart hooked apps", e)
                        }
                    }
                } else Toast.makeText(this@BaseSettingsActivity, R.string.toast_root_required, Toast.LENGTH_SHORT).show()
                true
            }
        }
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.root)) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            findViewById<View>(R.id.app_bar).updatePadding(left = bars.left, top = bars.top, right = bars.right)
            findViewById<View>(R.id.settings_container).updatePadding(left = bars.left, right = bars.right,
                bottom = maxOf(bars.bottom, insets.getInsets(WindowInsetsCompat.Type.ime()).bottom))
            WindowInsetsCompat.CONSUMED
        }
        supportFragmentManager.registerFragmentLifecycleCallbacks(object : FragmentManager.FragmentLifecycleCallbacks() {
            override fun onFragmentResumed(fm: FragmentManager, f: Fragment) { updateTitle() }
        }, false)
        if (showBackButton) {
            toolbar.setNavigationIcon(R.drawable.ic_arrow_back)
            toolbar.setNavigationContentDescription(R.string.navigate_up)
            findViewById<AppBarLayout>(R.id.app_bar).setExpanded(false, false)
        }
        if (state == null) {
            supportFragmentManager.beginTransaction().replace(R.id.settings_container, createContent()).commit()
        }
        updateTitle()
        appearance = AppAppearance.snapshot(this)
        AppAppearance.preferences(this).registerOnSharedPreferenceChangeListener(this)
    }

    private fun updateTitle() {
        val current = supportFragmentManager.findFragmentById(R.id.settings_container) as? MaterialPreferenceFragment
        findViewById<CollapsingToolbarLayout>(R.id.collapsing_toolbar).title = current?.screenTitle ?: fallbackTitle
    }

    override fun onSharedPreferenceChanged(prefs: SharedPreferences?, key: String?) {
        val next = AppAppearance.snapshot(this)
        if (next == appearance) return
        appearance = next
        if (recreatePosted) return
        recreatePosted = true
        window.decorView.post { if (!isFinishing && !isDestroyed) recreate() }
    }

    override fun onDestroy() {
        AppAppearance.preferences(this).unregisterOnSharedPreferenceChangeListener(this)
        super.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("navigation_schema", 2)
    }
}
