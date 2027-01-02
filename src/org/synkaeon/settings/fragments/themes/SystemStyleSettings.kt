/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments.themes

import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.TextView
import androidx.lifecycle.lifecycleScope
import androidx.preference.CheckBoxPreference
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import com.android.internal.logging.nano.MetricsProto.MetricsEvent
import com.android.settings.R
import com.android.settings.SettingsPreferenceFragment
import com.android.settings.search.BaseSearchIndexProvider
import com.android.settingslib.look.SettingsLook
import com.android.settingslib.look.SettingsLookChoice
import com.android.settingslib.look.SettingsLookController
import com.android.settingslib.search.SearchIndexable
import com.android.settingslib.widget.LayoutPreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.synkaeon.settings.fragments.quicksettings.QsStylePreviewView
import org.synkaeon.settings.utils.DeviceSettingStore
import org.synkaeon.settings.utils.PartState
import org.synkaeon.settings.utils.StylePart
import org.synkaeon.settings.utils.SystemStyle
import org.synkaeon.settings.utils.SystemStyles
import org.synkaeon.settings.widget.StyleThumbs

/** One look for the whole system, and which parts take it. */
@SearchIndexable
class SystemStyleSettings : SettingsPreferenceFragment() {

    private lateinit var styles: SystemStyles
    private lateinit var undo: Preference
    private val thumbs = mutableMapOf<SystemStyle, View>()
    private val rows = mutableMapOf<StylePart, CheckBoxPreference>()
    // What is ticked. While a style is on, this is what the style changed.
    private val ticked = mutableSetOf<StylePart>()
    private var busy = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        addPreferencesFromResource(R.xml.system_style_settings)
        styles = SystemStyles(DeviceSettingStore(requireContext()))

        val saved = savedInstanceState?.getStringArrayList(STATE_TICKED)
        StylePart.entries.filterTo(ticked) { saved?.contains(it.name) ?: it.isTicked }

        undo = findPreference(KEY_UNDO)!!
        undo.setOnPreferenceClickListener {
            change { styles.undo() }
            true
        }
        bindThumbs()
        addParts()
    }

    override fun onResume() {
        super.onResume()
        // A part can be changed on its own page too.
        update()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putStringArrayList(STATE_TICKED, ArrayList(ticked.map { it.name }))
    }

    private fun bindThumbs() {
        val pref = findPreference<LayoutPreference>(KEY_THUMBS) ?: return
        for ((style, ids) in THUMBS) {
            val thumb = pref.findViewById<QsStylePreviewView>(ids.first)
            thumb.setMini(true)
            thumb.setStyle(style.value)
            thumb.contentDescription = pref.findViewById<TextView>(ids.second).text
            thumb.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
            thumb.setOnClickListener {
                val parts = ticked.toSet()
                change { styles.apply(style, parts) }
            }
            thumbs[style] = thumb
        }
    }

    private fun addParts() {
        val category = findPreference<PreferenceCategory>(KEY_PARTS) ?: return
        for (part in StylePart.entries) {
            val row = CheckBoxPreference(requireContext())
            row.key = "system_style_part_" + part.name.lowercase()
            row.isPersistent = false
            row.title = getText(part.title)
            row.setOnPreferenceChangeListener { _, checked ->
                if (busy) return@setOnPreferenceChangeListener false
                if (checked == true) ticked += part else ticked -= part
                val parts = ticked.toSet()
                // With a style on, a tick works at once.
                change { styles.current.takeIf { it != SystemStyle.STOCK }?.let { styles.apply(it, parts) } }
                true
            }
            category.addPreference(row)
            rows[part] = row
        }
    }

    private fun change(action: () -> Unit) {
        if (busy) return
        busy = true
        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) { action() }
            } finally {
                busy = false
            }
            if (!isAdded) return@launch
            update()
            // The pages of Settings follow the style too.
            SettingsLookController.refreshAll()
        }
    }

    private fun update() {
        val style = styles.current
        for ((of, thumb) in thumbs) StyleThumbs.setSelected(thumb, of == style)
        undo.isVisible = style != SystemStyle.STOCK
        updateSettingsLook()
        for ((part, row) in rows) {
            val state = styles.stateOf(part)
            if (style != SystemStyle.STOCK && part.supports(style)) {
                if (state == PartState.LEFT_OUT) ticked -= part else ticked += part
            }
            row.isEnabled = style == SystemStyle.STOCK || part.supports(style)
            row.isChecked = part in ticked && row.isEnabled
            row.summary = when {
                !row.isEnabled -> getText(R.string.system_style_state_none)
                part !in ticked -> getText(R.string.system_style_state_left_out)
                style == SystemStyle.STOCK -> getText(R.string.system_style_state_ready)
                state == PartState.CHANGED_BY_HAND -> getText(R.string.system_style_state_changed)
                part.hasOwnLook(style) -> getText(style.title)
                else -> getString(R.string.system_style_state_stock, getText(style.title))
            }
        }
    }

    private fun updateSettingsLook() {
        val resolver = requireContext().contentResolver
        val read = { key: String, default: Int -> Settings.Secure.getInt(resolver, key, default) }
        findPreference<Preference>(KEY_SETTINGS_LOOK)?.summary = SettingsLookSettings.describe(
            requireContext(),
            read(SettingsLook.SETTING, SettingsLook.FOLLOW),
            SettingsLookChoice.read(read).look,
        )
    }

    override fun getMetricsCategory(): Int = MetricsEvent.AEONLAB

    companion object {
        private const val KEY_THUMBS = "system_style_thumbs"
        private const val KEY_UNDO = "system_style_undo"
        private const val KEY_PARTS = "system_style_parts"
        private const val KEY_SETTINGS_LOOK = "settings_look_page"
        private const val STATE_TICKED = "ticked"

        private val THUMBS = mapOf(
            SystemStyle.STOCK to
                (R.id.system_style_thumb_stock to R.id.system_style_thumb_stock_title),
            SystemStyle.HYPER_OS to
                (R.id.system_style_thumb_hyperos to R.id.system_style_thumb_hyperos_title),
            SystemStyle.ONE_UI to
                (R.id.system_style_thumb_oneui to R.id.system_style_thumb_oneui_title),
            SystemStyle.COLOR_OS to
                (R.id.system_style_thumb_coloros to R.id.system_style_thumb_coloros_title),
        )

        @JvmField
        val SEARCH_INDEX_DATA_PROVIDER = BaseSearchIndexProvider(R.xml.system_style_settings)
    }
}
