/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments

import android.content.Context
import android.os.Bundle
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import androidx.lifecycle.lifecycleScope
import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder
import com.android.internal.logging.nano.MetricsProto.MetricsEvent
import com.android.settings.R
import com.android.settings.SettingsActivity
import com.android.settings.SettingsPreferenceFragment
import com.android.settings.core.SubSettingLauncher
import com.android.settingslib.widget.FooterPreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.synkaeon.settings.preferences.SectionPreferenceCategory
import org.synkaeon.settings.utils.ChangedOption
import org.synkaeon.settings.utils.DeviceSettingStore
import org.synkaeon.settings.utils.OptionCatalog

/** Lists the options that differ from their defaults, by page. */
class ChangedOptions : SettingsPreferenceFragment() {

    private lateinit var catalog: OptionCatalog
    private var changed = emptyList<ChangedOption>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        addPreferencesFromResource(R.xml.synkaeon_settings_changed)
        catalog = OptionCatalog(requireContext(), DeviceSettingStore(requireContext()))
    }

    override fun onResume() {
        super.onResume()
        load()
    }

    private fun load() {
        lifecycleScope.launch {
            val found = withContext(Dispatchers.IO) { catalog.changed() }
            if (isAdded) show(found)
        }
    }

    private fun show(found: List<ChangedOption>) {
        val context = requireContext()
        changed = found
        preferenceScreen.removeAll()
        for ((page, options) in found.groupBy { it.option.page }) {
            val category = SectionPreferenceCategory(context, null)
            category.key = page.name
            category.title = context.getText(page.title)
            preferenceScreen.addPreference(category)
            for (option in options) {
                category.addPreference(ChangedOptionPreference(context, option).apply {
                    setOnPreferenceClickListener { open(option); true }
                    onReset = {
                        ResetDialog.show(this@ChangedOptions, catalog, listOf(option),
                            context.getText(R.string.reset_option_question), this@ChangedOptions::load)
                    }
                })
            }
        }
        preferenceScreen.addPreference(FooterPreference(context).apply {
            key = "changed_options_footer"
            title = context.getText(
                if (found.isEmpty()) R.string.changed_options_none
                else R.string.changed_options_footer)
        })
        activity?.invalidateOptionsMenu()
    }

    private fun open(changed: ChangedOption) {
        val arguments = Bundle()
        arguments.putString(SettingsActivity.EXTRA_FRAGMENT_ARG_KEY, changed.option.key.name)
        SubSettingLauncher(requireContext())
            .setDestination(changed.option.page.fragment.name)
            .setArguments(arguments)
            .setTitleRes(changed.option.page.title)
            .setSourceMetricsCategory(metricsCategory)
            .launch()
    }

    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        super.onCreateOptionsMenu(menu, inflater)
        if (changed.isNotEmpty()) {
            menu.add(Menu.NONE, MENU_RESET_ALL, Menu.NONE, R.string.changed_options_reset_all)
                .setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER)
        }
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId != MENU_RESET_ALL) return super.onOptionsItemSelected(item)
        ResetDialog.show(this, catalog, changed,
            requireContext().getText(R.string.reset_all_question), this@ChangedOptions::load)
        return true
    }

    override fun getMetricsCategory(): Int = MetricsEvent.AEONLAB

    private companion object {
        const val MENU_RESET_ALL = Menu.FIRST
    }
}

/** An option with its value, its default and a button that resets it. */
private class ChangedOptionPreference(context: Context, private val changed: ChangedOption) :
    Preference(context) {

    var onReset: () -> Unit = {}

    init {
        val option = changed.option
        key = option.key.toString()
        isPersistent = false
        title = option.title
        val now = option.describe(context, changed.stored)
        summary = if (now == null) {
            context.getText(R.string.changed_options_custom)
        } else {
            context.getString(R.string.changed_options_value, now,
                option.describe(context, option.default)
                    ?: context.getText(R.string.changed_options_not_set))
        }
        widgetLayoutResource = R.layout.changed_option_reset
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        val reset = holder.findViewById(R.id.changed_option_reset) ?: return
        reset.contentDescription = context.getString(R.string.changed_options_reset_one, title)
        reset.setOnClickListener { onReset() }
    }
}
