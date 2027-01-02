/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments.lockscreen

import android.content.Context
import android.hardware.display.AmbientDisplayConfiguration
import android.os.UserHandle
import android.provider.Settings
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceScreen
import com.android.settings.R

/** The options of the always-on display on the page of the lock screen. */
class AodPreferences(private val context: Context, screen: PreferenceScreen) {
    private val config = AmbientDisplayConfiguration(context)
    private val user = UserHandle.myUserId()
    private val showMode: ListPreference = screen.findPreference(KEY_SHOW_MODE)!!
    private val clock: ListPreference = screen.findPreference(KEY_CLOCK)!!
    private val clockColor: Preference = screen.findPreference(KEY_CLOCK_COLOR)!!
    private val batterySaver: Preference = screen.findPreference(KEY_BATTERY_SAVER)!!

    init {
        if (!config.alwaysOnAvailable()) {
            screen.removePreferenceRecursively(KEY_CATEGORY)
        } else {
            setUpShowMode()
            setUpClock()
        }
    }

    private fun setUpClock() {
        val clocks = ClockUtils.CLOCKS.filter { it.id != GOOGLE_CLOCK }
        val names =
            clocks.map {
                if (it.id in THIN_ON_AOD) context.getString(R.string.aod_clock_saves_power, it.name)
                else it.name
            }
        clock.entries = (listOf(context.getString(R.string.aod_clock_same)) + names).toTypedArray()
        clock.entryValues = (listOf(CLOCK_SAME) + clocks.map { it.id.toString() }).toTypedArray()
    }

    /** Leaves out what the sensors of the device cannot do. */
    private fun setUpShowMode() {
        val modes = buildList {
            add(MODE_ALWAYS to R.string.aod_show_mode_always)
            tapLabel()?.let { add(MODE_TAP to it) }
            if (config.pulseOnNotificationAvailable()) {
                add(MODE_NOTIFICATIONS to R.string.aod_show_mode_notifications)
            }
        }
        showMode.entries = modes.map { context.getString(it.second) }.toTypedArray()
        showMode.entryValues = modes.map { it.first }.toTypedArray()
        showMode.setOnPreferenceChangeListener { _, newValue ->
            when (newValue) {
                MODE_TAP -> enableAnyGesture()
                MODE_NOTIFICATIONS ->
                    if (!config.pulseOnNotificationEnabled(user)) {
                        put(Settings.Secure.DOZE_ENABLED, 1)
                    }
            }
            true
        }
    }

    private fun tapLabel(): Int? {
        val canTap = config.tapSensorAvailable() || config.doubleTapSensorAvailable()
        val canLift = config.dozePickupSensorAvailable()
        return when {
            canTap && canLift -> R.string.aod_show_mode_tap_or_lift
            canTap -> R.string.aod_show_mode_tap
            canLift -> R.string.aod_show_mode_lift
            else -> null
        }
    }

    /** Without any of them the display could not be shown anymore. */
    private fun enableAnyGesture() {
        if (
            config.tapGestureEnabled(user) ||
                config.doubleTapGestureEnabled(user) ||
                config.pickupGestureEnabled(user)
        ) {
            return
        }
        if (config.tapSensorAvailable()) put(Settings.Secure.DOZE_TAP_SCREEN_GESTURE, 1)
        if (config.doubleTapSensorAvailable()) put(Settings.Secure.DOZE_DOUBLE_TAP_GESTURE, 1)
        if (config.dozePickupSensorAvailable()) put(Settings.Secure.DOZE_PICK_UP_GESTURE, 1)
    }

    /** The switch and the schedule of the always-on display are on a page of Settings. */
    fun update() {
        if (!config.alwaysOnAvailable()) return
        val isOn =
            config.alwaysOnEnabled(user) ||
                Settings.Secure.getIntForUser(
                    context.contentResolver,
                    Settings.Secure.DOZE_ALWAYS_ON_AUTO_MODE,
                    0,
                    user,
                ) != 0
        showMode.isEnabled = isOn
        batterySaver.isEnabled = isOn
        showMode.summary = if (isOn) "%s" else context.getString(R.string.aod_is_off)

        // Google's clock has its own look there.
        val hasOwnClock =
            Settings.Secure.getIntForUser(
                context.contentResolver,
                Settings.Secure.LOCK_SCREEN_CUSTOM_CLOCK_STYLE,
                GOOGLE_CLOCK,
                user,
            ) != GOOGLE_CLOCK
        clock.isEnabled = isOn && hasOwnClock
        clockColor.isEnabled = isOn && hasOwnClock
        clock.summary = if (hasOwnClock) "%s" else context.getString(R.string.aod_clock_needs_style)
    }

    private fun put(key: String, value: Int) {
        Settings.Secure.putIntForUser(context.contentResolver, key, value, user)
    }

    companion object {
        private const val KEY_CATEGORY = "aod_category"
        private const val KEY_SHOW_MODE = "doze_always_on_show_mode"
        private const val KEY_CLOCK = "aod_clock_style"
        private const val KEY_CLOCK_COLOR = "aod_clock_color"
        private const val KEY_BATTERY_SAVER = "doze_always_on_battery_saver"

        // The values of AodShowMode in SystemUI
        private const val MODE_ALWAYS = "0"
        private const val MODE_TAP = "1"
        private const val MODE_NOTIFICATIONS = "2"

        private const val GOOGLE_CLOCK = 0
        private const val CLOCK_SAME = "-1"

        /** The layouts of these have thinner digits or an outline for the always-on display. */
        private val THIN_ON_AOD = setOf(45, 84, 85) + (93..105)

        /** What the search in Settings must not find on this device. */
        @JvmStatic
        fun nonIndexableKeys(context: Context): List<String> =
            if (AmbientDisplayConfiguration(context).alwaysOnAvailable()) emptyList()
            else
                listOf(
                    KEY_CATEGORY,
                    KEY_SHOW_MODE,
                    KEY_CLOCK,
                    KEY_CLOCK_COLOR,
                    KEY_BATTERY_SAVER,
                )
    }
}
