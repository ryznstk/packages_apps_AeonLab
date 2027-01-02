/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments.lockscreen.editor

import android.content.Context
import androidx.annotation.XmlRes
import com.android.settings.R
import org.synkaeon.settings.utils.KnownSettings
import org.synkaeon.settings.utils.OptionCatalog
import org.synkaeon.settings.utils.SettingKey

/**
 * What a look of the lock screen is made of. The keys come from the pages of Aeon Lab and from the
 * tables of the editor. The effects of the wallpaper are not here, as they are one value for all
 * users of the phone.
 */
enum class LookPart(@XmlRes private val page: Int, private val others: List<SettingKey>) {
    CLOCK(
        R.xml.lockscreen_clock_preview_settings,
        listOf(EditorOptions.CLOCK_STYLE, EditorOptions.CLOCK_FACE) +
            EditorOptions.CLOCK.map { it.key },
    ),
    WIDGETS(
        R.xml.synkaeon_settings_lock_screen_widgets,
        listOf(EditorOptions.BIG_WIDGETS, EditorOptions.SMALL_WIDGETS),
    ),
    SHORTCUTS(R.xml.lockscreen_shortcut_settings, emptyList()),
    DEPTH(R.xml.wallpaper_depth, emptyList()),
    INFORMATION(
        0,
        listOf(
            SettingKey.secure("lockscreen_hide_lock_icon"),
            SettingKey.secure("lockscreen_smartspace_enabled"),
            SettingKey.system("lockscreen_weather_enabled"),
            SettingKey.system("lockscreen_weather_location"),
            SettingKey.system("lockscreen_weather_text"),
            SettingKey.system("lockscreen_weather_wind_info"),
            SettingKey.system("lockscreen_weather_humidity_info"),
        ),
    ),
    NOTIFICATIONS(0, EditorOptions.NOTIFICATIONS.map { it.key }),
    AOD(0, EditorOptions.AOD.map { it.key });

    fun keys(context: Context): Set<SettingKey> {
        val ofPage = if (page != 0) KnownSettings.of(context, page) else emptySet()
        return (ofPage + others).filterNotTo(LinkedHashSet()) { it.name in OptionCatalog.PAGE_ONLY }
    }

    companion object {
        fun allKeys(context: Context): Set<SettingKey> =
            entries.flatMapTo(LinkedHashSet()) { it.keys(context) }
    }
}
