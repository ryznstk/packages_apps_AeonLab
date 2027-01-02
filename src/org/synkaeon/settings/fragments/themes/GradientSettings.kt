/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments.themes

import android.content.ContentResolver
import android.content.Context
import android.os.Bundle
import android.os.UserHandle
import android.provider.Settings
import androidx.preference.Preference
import androidx.preference.Preference.OnPreferenceChangeListener
import com.android.internal.logging.nano.MetricsProto
import com.android.settings.R
import com.android.settings.search.BaseSearchIndexProvider
import com.android.settingslib.search.SearchIndexable
import org.synkaeon.settings.fragments.AeonLabPageFragment
import org.synkaeon.settings.preferences.SystemSettingListPreference
import org.synkaeon.settings.preferences.colorpicker.SystemSettingColorPickerPreference

@SearchIndexable
class GradientSettings : AeonLabPageFragment() {

    private lateinit var colorModePref: SystemSettingListPreference
    private lateinit var startColorPref: SystemSettingColorPickerPreference
    private lateinit var endColorPref: SystemSettingColorPickerPreference

    private val resolver: ContentResolver
        get() = requireContext().contentResolver

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        addPreferencesFromResource(R.xml.gradient_settings)

        colorModePref = findPreference(KEY_CUSTOM_GRADIENT_COLOR_MODE)!!
        startColorPref = findPreference(KEY_CUSTOM_GRADIENT_START_COLOR)!!
        endColorPref = findPreference(KEY_CUSTOM_GRADIENT_END_COLOR)!!

        colorModePref.onPreferenceChangeListener = OnPreferenceChangeListener { _, newValue ->
            val enabled = (newValue as? String)?.toIntOrNull() == 1
            updateCustomColorPrefs(enabled)
            true
        }

        syncCustomColorPrefsFromSetting()
    }

    override fun onResume() {
        super.onResume()
        syncCustomColorPrefsFromSetting()
    }

    private fun syncCustomColorPrefsFromSetting() {
        val mode = Settings.System.getIntForUser(
            resolver, Settings.System.CUSTOM_GRADIENT_COLOR_MODE, 0,
            UserHandle.USER_CURRENT
        )
        updateCustomColorPrefs(mode == 1)
        syncCustomColor(startColorPref, com.android.internal.R.color.materialColorPrimary)
        syncCustomColor(endColorPref, com.android.internal.R.color.materialColorSecondary)
    }

    // SystemUI draws the accent color for a color that was not picked, which it reads as 0.
    private fun syncCustomColor(pref: SystemSettingColorPickerPreference, accentRes: Int) {
        val accent = requireContext().getColor(accentRes)
        pref.setDefaultValue(accent)
        val picked = Settings.System.getIntForUser(
            resolver, pref.key, 0, UserHandle.USER_CURRENT
        )
        if (picked == 0) pref.setColor(accent)
        // Reset gives the accent color of now, but is to follow it.
        pref.onPreferenceChangeListener = OnPreferenceChangeListener { _, color ->
            if (color == accent) {
                Settings.System.putIntForUser(resolver, pref.key, 0, UserHandle.USER_CURRENT)
            }
            true
        }
    }

    // Hide (rather than disable) the custom colors unless custom mode is active.
    private fun updateCustomColorPrefs(enabled: Boolean) {
        startColorPref.isVisible = enabled
        endColorPref.isVisible = enabled
    }

    override fun getMetricsCategory(): Int {
        return MetricsProto.MetricsEvent.AEONLAB
    }

    companion object {
        private const val KEY_CUSTOM_GRADIENT_COLOR_MODE = "custom_gradient_color_mode"
        private const val KEY_CUSTOM_GRADIENT_START_COLOR = "custom_gradient_start_color"
        private const val KEY_CUSTOM_GRADIENT_END_COLOR = "custom_gradient_end_color"

        @JvmStatic
        fun reset(context: Context) {
            val resolver = context.contentResolver
            Settings.System.putIntForUser(
                resolver, Settings.System.QS_TILE_GRADIENT, 0,
                UserHandle.USER_CURRENT
            )
            Settings.System.putIntForUser(
                resolver, Settings.System.QS_BRIGHTNESS_SLIDER_GRADIENT, 0,
                UserHandle.USER_CURRENT
            )
            Settings.System.putIntForUser(
                resolver, Settings.System.VOLUME_SLIDER_GRADIENT, 0,
                UserHandle.USER_CURRENT
            )
            Settings.System.putIntForUser(
                resolver, Settings.System.CUSTOM_GRADIENT_COLOR_MODE, 0,
                UserHandle.USER_CURRENT
            )
            Settings.System.putIntForUser(
                resolver, Settings.System.CUSTOM_GRADIENT_START_COLOR, 0,
                UserHandle.USER_CURRENT
            )
            Settings.System.putIntForUser(
                resolver, Settings.System.CUSTOM_GRADIENT_END_COLOR, 0,
                UserHandle.USER_CURRENT
            )
            Settings.System.putIntForUser(
                resolver, Settings.System.CUSTOM_GRADIENT_ANGLE, 0,
                UserHandle.USER_CURRENT
            )
        }

        @JvmField
        val SEARCH_INDEX_DATA_PROVIDER = BaseSearchIndexProvider(R.xml.gradient_settings)
    }
}
