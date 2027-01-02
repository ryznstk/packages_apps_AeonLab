/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments.lockscreen.editor

import android.content.Context
import androidx.annotation.StringRes
import com.android.settings.R
import org.synkaeon.settings.preferences.LockClockFonts
import org.synkaeon.settings.utils.SettingKey

/**
 * Finished looks to start from. They keep the wallpaper. Every setting of the clock and the
 * shortcuts that a template does not name goes back to its default, so nothing of the last look is
 * left over. [DEFAULT] takes back everything and is the lock screen without any look.
 */
enum class LookTemplate(
    @StringRes val title: Int,
    private val resets: Set<LookPart> = setOf(LookPart.CLOCK, LookPart.SHORTCUTS),
    private vararg val settings: Pair<SettingKey, String>,
) {
    DEFAULT(R.string.lock_look_default, LookPart.entries.toSet()),
    SMALL(
        R.string.lock_look_small,
        settings = arrayOf(EditorOptions.CLOCK_IS_LARGE to "0", EditorOptions.SHORTCUT_STYLE to ICON),
    ),
    STACKED(
        R.string.lock_look_stacked,
        settings = arrayOf(EditorOptions.CLOCK_STYLE to "93", EditorOptions.SHORTCUT_STYLE to GLASS),
    ),
    TALL(
        R.string.lock_look_tall,
        settings = arrayOf(EditorOptions.CLOCK_STYLE to "103", EditorOptions.SHORTCUT_STYLE to DARK),
    ),
    MAGAZINE(
        R.string.lock_look_magazine,
        settings = arrayOf(EditorOptions.CLOCK_STYLE to "94", EditorOptions.SHORTCUT_STYLE to ICON),
    ),
    FRAME(
        R.string.lock_look_frame,
        settings = arrayOf(EditorOptions.CLOCK_STYLE to "96", EditorOptions.SHORTCUT_STYLE to GLASS),
    ),
    ANALOG(
        R.string.lock_look_analog,
        settings = arrayOf(
            EditorOptions.CLOCK_STYLE to "25",
            EditorOptions.CLOCK_COLOR_MODE to "accent",
        ),
    ),
    TEXT(
        R.string.lock_look_text,
        settings = arrayOf(EditorOptions.CLOCK_STYLE to "104", EditorOptions.SHORTCUT_STYLE to ICON),
    ),
    CONTROLS(
        R.string.lock_look_controls,
        settings = arrayOf(
            EditorOptions.CLOCK_STYLE to "101",
            EditorOptions.SHORTCUT_STYLE to DARK,
            EditorOptions.WIDGETS_ENABLED to "1",
            EditorOptions.WIDGETS_STYLE to "5",
            EditorOptions.BIG_WIDGETS to "weather,media",
            EditorOptions.SMALL_WIDGETS to "wifi,bt,torch,ringer",
        ),
    );

    fun toLook(context: Context): Look {
        val all = LinkedHashMap<SettingKey, String?>()
        for (part in resets) part.keys(context).associateWithTo(all) { null }
        // What the user put into the slots stays, it is only not shown
        all[EditorOptions.WIDGETS_ENABLED] = null
        all.putAll(settings)
        return Look(
            id = name,
            kind = Look.Kind.TEMPLATE,
            name = context.getString(title),
            createdAt = 0,
            values = all,
            font = LockClockFonts.DEFAULT,
        )
    }
}

// The values of ShortcutStyle in SystemUI
private const val GLASS = "1"
private const val DARK = "2"
private const val ICON = "3"
