/*
 * SPDX-FileCopyrightText: Evolution X
 * SPDX-License-Identifier: Apache-2.0
 */
package org.synkaeon.settings.fragments.themes

import android.app.AlertDialog
import android.app.Dialog
import android.content.Context
import android.os.Bundle
import android.os.UserHandle
import android.provider.Settings
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.widget.TextView
import androidx.preference.ListPreference
import androidx.preference.Preference

import com.android.internal.logging.nano.MetricsProto

import com.android.settings.R
import com.android.settings.SettingsPreferenceFragment
import com.android.settings.search.BaseSearchIndexProvider
import com.android.settingslib.search.SearchIndexable
import com.android.settingslib.widget.LayoutPreference
import org.synkaeon.settings.preferences.CustomSeekBarPreference
import org.synkaeon.settings.preferences.GlobalSettingSwitchPreference
import org.synkaeon.settings.preferences.GlobalSettingsStore
import org.synkaeon.settings.preferences.SecureSettingSwitchPreference
import org.synkaeon.settings.preferences.SecureSettingsStore
import org.synkaeon.settings.utils.PreferenceUtils
import org.synkaeon.settings.widget.StyleThumbs

/**
 * The Liquid Glass page. A preview at the top follows the settings as they change, and the two
 * styles can be picked from thumbnails.
 */
@SearchIndexable
class LiquidGlassSettings : SettingsPreferenceFragment() {

    private var preview: LiquidGlassPreviewView? = null
    private val thumbs = arrayOfNulls<LiquidGlassPreviewView>(2)
    private var stylePref: ListPreference? = null

    override fun onCreate(icicle: Bundle?) {
        super.onCreate(icicle)
        loadPreferences()
    }

    private fun loadPreferences() {
        addPreferencesFromResource(R.xml.liquid_glass_settings)

        // The ColorOS style is frosted and does not refract.
        val refraction = findPreference<Preference>(KEY_REFRACTION)
        stylePref = findPreference<ListPreference>(KEY_STYLE)
        val dispersion = findPreference<Preference>(KEY_DISPERSION)
        refraction?.isVisible = readStyle() == STYLE_IOS
        dispersion?.isVisible = readStyle() == STYLE_IOS
        // The preview shows the place that a setting is for, also while its slider is dragged.
        PreferenceUtils.getAllPreferences(preferenceScreen).forEach { pref ->
            val scene = SCENES[pref.key] ?: LiquidGlassPreviewView.Scene.SHADE
            pref.setOnPreferenceChangeListener { _, newValue ->
                if (pref.key == KEY_STYLE) {
                    val style = newValue.toString().toIntOrNull() ?: STYLE_IOS
                    refraction?.isVisible = style == STYLE_IOS
                    dispersion?.isVisible = style == STYLE_IOS
                    selectThumb(style)
                }
                preview?.showScene(scene)
                preview?.preview(pref.key, newValue)
                true
            }
            (pref as? CustomSeekBarPreference)?.setOnDragListener({ value ->
                preview?.showScene(scene)
                preview?.preview(pref.key, value)
            }) { preview?.applySettings() }
        }
        bindThumbs()
    }

    override fun onResume() {
        super.onResume()
        updateSwitch()
    }

    private fun updateSwitch() {
        // Liquid Glass follows the shade blur, so it is off, and locked, while the blur is.
        val blur = Settings.Secure.getInt(requireContext().contentResolver, KEY_SHADE_BLUR, 1) != 0
        findPreference<Preference>(KEY_ENABLED)?.apply {
            isEnabled = blur
            setSummary(
                if (blur) R.string.liquid_glass_use_summary
                else R.string.liquid_glass_use_summary_no_blur
            )
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        // The pinned header sits above the list, so the preview stays in view while the options
        // below it scroll.
        val header = setPinnedHeaderView(R.layout.liquid_glass_preview_pinned)
        preview = header.findViewById(R.id.liquid_glass_preview)
    }

    override fun onDestroyView() {
        preview = null
        super.onDestroyView()
    }

    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        super.onCreateOptionsMenu(menu, inflater)
        menu.add(Menu.NONE, MENU_RESET, Menu.NONE, R.string.color_picker_reset)
            .setIcon(R.drawable.ic_settings_backup_restore)
            .setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId != MENU_RESET) return super.onOptionsItemSelected(item)
        showDialog(DIALOG_RESET)
        return true
    }

    override fun onCreateDialog(dialogId: Int): Dialog =
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.liquid_glass_reset_title)
            .setMessage(R.string.liquid_glass_reset_message)
            .setPositiveButton(R.string.action_reset) { _, _ -> resetSettings() }
            .setNegativeButton(android.R.string.cancel, null)
            .create()

    override fun getDialogMetricsCategory(dialogId: Int): Int =
        MetricsProto.MetricsEvent.AEONLAB

    /** Removes what the rows of this page and the tab bar apps store, except [KEPT_KEYS]. */
    private fun resetSettings() {
        val resolver = requireContext().contentResolver
        val user = UserHandle.USER_CURRENT
        PreferenceUtils.getAllPreferences(preferenceScreen)
            .filter { it.key !in KEPT_KEYS }.forEach { pref ->
                val store = pref.preferenceDataStore
                when {
                    pref is SecureSettingSwitchPreference || store is SecureSettingsStore ->
                        Settings.Secure.putStringForUser(resolver, pref.key, null, user)
                    pref is GlobalSettingSwitchPreference || store is GlobalSettingsStore ->
                        Settings.Global.putString(resolver, pref.key, null)
                }
            }
        // Not stored by their preferences.
        LiquidGlassTabBarApps.KEYS.forEach {
            Settings.Secure.putStringForUser(resolver, it, null, user)
        }

        preferenceScreen.removeAll()
        loadPreferences()
        updateSwitch()
        preview?.applySettings()
    }

    private fun bindThumbs() {
        val pref = findPreference<LayoutPreference>(KEY_THUMBS) ?: return
        val ids = intArrayOf(R.id.liquid_glass_thumb_ios, R.id.liquid_glass_thumb_coloros)
        val titles = intArrayOf(R.id.liquid_glass_thumb_ios_title,
            R.id.liquid_glass_thumb_coloros_title)
        for (i in thumbs.indices) {
            val thumb = pref.findViewById<LiquidGlassPreviewView>(ids[i])
            val title = pref.findViewById<TextView>(titles[i])
            thumb.setMini(true)
            thumb.setGlassStyle(i)
            StyleThumbs.setSelected(thumb, i == readStyle())
            thumb.contentDescription = title.text
            thumb.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
            thumb.setOnClickListener { selectStyle(i) }
            thumbs[i] = thumb
        }
    }

    private fun selectThumb(style: Int) {
        thumbs.forEachIndexed { i, thumb ->
            thumb?.let { StyleThumbs.setSelected(it, i == style) }
        }
    }

    private fun selectStyle(style: Int) {
        val pref = stylePref ?: return
        val value = style.toString()
        if (value == pref.value) return
        if (pref.callChangeListener(value)) {
            pref.value = value
        }
    }

    private fun readStyle(): Int = readInt(KEY_STYLE, STYLE_IOS)

    private fun readInt(key: String, default: Int): Int =
        Settings.Secure.getIntForUser(requireContext().contentResolver, key, default,
            UserHandle.USER_CURRENT)

    companion object {
        @JvmField
        val SEARCH_INDEX_DATA_PROVIDER = object : BaseSearchIndexProvider(R.xml.liquid_glass_settings) {
            override fun getNonIndexableKeys(context: Context): List<String> {
                val keys = super.getNonIndexableKeys(context).toMutableList()
                // The ColorOS style is frosted and does not refract.
                val style = Settings.Secure.getIntForUser(context.contentResolver, KEY_STYLE,
                    STYLE_IOS, UserHandle.USER_CURRENT)
                if (style != STYLE_IOS) keys += listOf(KEY_REFRACTION, KEY_DISPERSION)
                return keys
            }
        }

        const val KEY_ENABLED = "liquid_glass"
        const val KEY_SHADE_BLUR = "qs_blur_enabled"
        const val KEY_STYLE = "liquid_glass_style"
        const val KEY_REFRACTION = "liquid_glass_refraction"
        const val KEY_DISPERSION = "liquid_glass_dispersion"
        const val KEY_THUMBS = "liquid_glass_style_thumbs"
        const val STYLE_IOS = 0
        const val MENU_RESET = Menu.FIRST
        const val DIALOG_RESET = 1
        val KEPT_KEYS = setOf(KEY_ENABLED, KEY_STYLE)

        /** The settings that are not for the shade. */
        private val SCENES = mapOf(
            GlassPreviewState.KEY_NOTIF_BLUR to LiquidGlassPreviewView.Scene.HEADS_UP,
            GlassPreviewState.KEY_LOCK_BLUR to LiquidGlassPreviewView.Scene.LOCK,
            GlassPreviewState.KEY_TAB_BARS to LiquidGlassPreviewView.Scene.TAB_BAR,
        )
    }

    override fun getMetricsCategory(): Int = MetricsProto.MetricsEvent.VIEW_UNKNOWN
}
