/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments.statusbar

import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceGroup
import com.android.settings.R
import com.android.settingslib.widget.LayoutPreference
import org.synkaeon.settings.utils.DeviceSettingStore
import org.synkaeon.settings.utils.NewStylePart
import org.synkaeon.settings.utils.SettingKey
import org.synkaeon.settings.utils.SettingStore
import org.synkaeon.settings.utils.SettingTable
import org.synkaeon.settings.utils.SystemStyle

/**
 * The looks of the status bar: their summaries, which say what a look that follows the system style
 * is now, and the preview above them.
 */
class StatusBarLooks(private val screen: PreferenceGroup) {
    private val store: SettingStore = DeviceSettingStore(screen.context)

    init {
        for (key in LOOKS.map { it.setting } + BATTERY_STYLE.name + BATTERY_PERCENT.name) {
            screen.findPreference<Preference>(key)?.setOnPreferenceChangeListener { _, value ->
                update(key, value.toString())
                true
            }
        }
    }

    /** Shows the settings again, with [changed] as it is about to be stored. */
    @JvmOverloads
    fun update(changed: String? = null, value: String? = null) {
        fun read(key: SettingKey): String? = if (key.name == changed) value else store[key]

        val system = SystemStyle.of(store[SettingKey.secure(SystemStyle.SETTING)])
        val styles =
            LOOKS.associateWith { look ->
                val own = read(look.key) ?: NewStylePart.FOLLOW
                val follows = own == NewStylePart.FOLLOW
                val style = if (follows) system else SystemStyle.of(own)
                val name = screen.context.getText(style.title)
                var summary: CharSequence =
                    if (follows) {
                        screen.context.getString(R.string.notification_look_follow_summary, name)
                    } else {
                        name
                    }
                val hasOwnBattery = (read(BATTERY_STYLE) ?: "0") != "0"
                if (look == NewStylePart.STATUS_BAR_BATTERY && hasOwnBattery) {
                    summary =
                        screen.context.getString(R.string.status_bar_battery_look_own_summary, summary)
                }
                screen.findPreference<ListPreference>(look.setting)?.summary = summary
                style
            }

        val battery = styles.getValue(NewStylePart.STATUS_BAR_BATTERY)
        // As in SystemUI: until it is set, One UI and HyperOS have the number in the battery.
        val hasNumber =
            when (read(BATTERY_PERCENT)) {
                null -> battery == SystemStyle.ONE_UI || battery == SystemStyle.HYPER_OS
                else -> read(BATTERY_PERCENT) == PERCENT_INSIDE
            }
        screen
            .findPreference<LayoutPreference>(KEY_PREVIEW)
            ?.findViewById<StatusBarStylePreviewView>(R.id.status_bar_style_preview)
            ?.setStyles(
                battery,
                styles.getValue(NewStylePart.STATUS_BAR_SIGNAL),
                styles.getValue(NewStylePart.STATUS_BAR_CLOCK),
                hasNumber,
            )
    }

    private companion object {
        const val KEY_PREVIEW = "status_bar_look_preview"
        const val PERCENT_INSIDE = "1"

        val BATTERY_STYLE = SettingKey(SettingTable.LINEAGE_SYSTEM, "status_bar_battery_style")
        val BATTERY_PERCENT =
            SettingKey(SettingTable.LINEAGE_SYSTEM, "status_bar_show_battery_percent")
        val LOOKS =
            listOf(
                NewStylePart.STATUS_BAR_BATTERY,
                NewStylePart.STATUS_BAR_SIGNAL,
                NewStylePart.STATUS_BAR_CLOCK,
            )
    }
}
