/*
 * SPDX-FileCopyrightText: Evolution X
 * SPDX-License-Identifier: Apache-2.0
 */
package org.synkaeon.settings.fragments.themes

import android.os.Bundle
import android.os.UserHandle
import android.provider.Settings
import androidx.preference.Preference
import androidx.preference.SwitchPreferenceCompat

import com.android.internal.logging.nano.MetricsProto

import com.android.settings.R
import com.android.settings.SettingsPreferenceFragment

class ColorOSExperienceSettings : SettingsPreferenceFragment() {

    private lateinit var master: SwitchPreferenceCompat

    override fun onCreate(icicle: Bundle?) {
        super.onCreate(icicle)
        addPreferencesFromResource(R.xml.coloros_experience_settings)

        master = findPreference(KEY_MASTER)!!
        master.isChecked = PARTS.any { readPart(it) }
        // The master switch writes every part, so each part shows its own state.
        master.setOnPreferenceChangeListener { _, newValue ->
            val on = newValue == true
            putInt(KEY_MASTER, if (on) 1 else 0)
            PARTS.forEach { part ->
                putInt(part.key, if (on) 1 else 0)
                findPreference<SwitchPreferenceCompat>(part.key)?.isChecked = on
            }
            true
        }
        PARTS.forEach { part ->
            val pref = findPreference<SwitchPreferenceCompat>(part.key) ?: return@forEach
            // Read and written here, as a part follows the master switch until it is set.
            pref.isChecked = readPart(part)
            pref.setOnPreferenceChangeListener { _, newValue ->
                putInt(part.key, if (newValue == true) 1 else 0)
                // Read the other parts as they are and this one as it is about to be.
                master.isChecked = PARTS.any { if (it == part) newValue == true else readPart(it) }
                true
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // The island part can be switched from the Dynamic Island page too.
        PARTS.forEach { part ->
            findPreference<SwitchPreferenceCompat>(part.key)?.isChecked = readPart(part)
        }
        master.isChecked = PARTS.any { readPart(it) }
    }

    // The part if it was set, else the master switch, else off. This is the order SystemUI
    // reads them in.
    private fun readPart(part: Part): Boolean {
        val resolver = requireContext().contentResolver
        val own = Settings.Secure.getIntForUser(resolver, part.key, UNSET, UserHandle.USER_CURRENT)
        if (own != UNSET) return own == 1
        return Settings.Secure.getIntForUser(
            resolver, KEY_MASTER, 0, UserHandle.USER_CURRENT) == 1
    }

    private fun putInt(key: String, value: Int) =
        Settings.Secure.putIntForUser(
            requireContext().contentResolver, key, value, UserHandle.USER_CURRENT)

    // The parts of the COS experience that exist in SystemUI. Keys match the CosFeature enum
    // there. The shade has a switch of its own on the QS panel style page.
    private class Part(val key: String)

    private companion object {
        const val KEY_MASTER = "cos_experience"
        const val UNSET = -1


        val PARTS = listOf(
            Part("cos_media"),
            Part("cos_volume"),
            Part("cos_mobile_icons"),
            Part("cos_lockscreen_glass"),
        )
    }

    override fun getMetricsCategory(): Int = MetricsProto.MetricsEvent.VIEW_UNKNOWN
}
