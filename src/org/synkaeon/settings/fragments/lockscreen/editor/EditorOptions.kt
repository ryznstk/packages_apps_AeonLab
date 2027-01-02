/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments.lockscreen.editor

import android.provider.Settings
import androidx.annotation.ArrayRes
import androidx.annotation.StringRes
import com.android.settings.R
import org.synkaeon.settings.utils.SettingKey

/** Gives the value that the picture of the editor shows, or null if the setting has none. */
typealias ValueOf = (SettingKey) -> String?

/** One control of a tab, with the [default] that applies while the setting has no value. */
sealed class EditorOption(
    val key: SettingKey,
    @StringRes val title: Int,
    val default: String,
    private val shownIf: ValueOf.() -> Boolean,
) {
    fun isShown(valueOf: ValueOf) = valueOf.shownIf()

    class Toggle(
        key: SettingKey,
        @StringRes title: Int,
        @StringRes val summary: Int,
        default: String = "0",
        shownIf: ValueOf.() -> Boolean = { true },
    ) : EditorOption(key, title, default, shownIf)

    class Choice(
        key: SettingKey,
        @StringRes title: Int,
        @ArrayRes val entries: Int,
        @ArrayRes val values: Int,
        default: String = "0",
        shownIf: ValueOf.() -> Boolean = { true },
    ) : EditorOption(key, title, default, shownIf)

    class Number(
        key: SettingKey,
        @StringRes title: Int,
        val range: IntRange,
        val unit: String,
        default: String,
        shownIf: ValueOf.() -> Boolean = { true },
    ) : EditorOption(key, title, default, shownIf)

    class Color(
        key: SettingKey,
        @StringRes title: Int,
        default: String = "-1",
        shownIf: ValueOf.() -> Boolean = { true },
    ) : EditorOption(key, title, default, shownIf)
}

/**
 * The controls of the tabs. A line in [NOTIFICATIONS] or [AOD] is all that a new setting needs: the
 * tab shows it and the looks hold it. The pages behind "More options" have the rest.
 */
object EditorOptions {
    val CLOCK_STYLE = SettingKey.secure(Settings.Secure.LOCK_SCREEN_CUSTOM_CLOCK_STYLE)
    /** The clock of Google that is shown while there is none of ours. */
    val CLOCK_FACE = SettingKey.secure(Settings.Secure.LOCK_SCREEN_CUSTOM_CLOCK_FACE)
    val CLOCK_COLOR_MODE = SettingKey.secure(Settings.Secure.LOCK_SCREEN_CUSTOM_CLOCK_COLOR_MODE)
    val CLOCK_IS_LARGE = SettingKey.secure(Settings.Secure.LOCKSCREEN_USE_DOUBLE_LINE_CLOCK)
    val WIDGETS_ENABLED = SettingKey.system("lockscreen_widgets_enabled")
    val WIDGETS_STYLE = SettingKey.system("lockscreen_widgets_style")
    val BIG_WIDGETS = SettingKey.system("lockscreen_widgets")
    val SMALL_WIDGETS = SettingKey.system("lockscreen_widgets_extras")
    val SHORTCUT_STYLE = SettingKey.secure("lockscreen_shortcut_style")
    val DEPTH_ENABLED = SettingKey.system("depth_wallpaper_enabled")
    val DEPTH_OPACITY = SettingKey.system("depth_wallpaper_opacity")

    private val GRADIENT = SettingKey.secure(Settings.Secure.LOCK_SCREEN_CUSTOM_CLOCK_GRADIENT_ENABLED)
    private val INFO_WIDGETS = SettingKey.system("lockscreen_info_widgets_enabled")

    private fun ValueOf.isOn(key: SettingKey) = invoke(key).let { it != null && it != "0" }

    /** Ours have the options, those of Google are set in their picker. */
    private fun ValueOf.hasOurClock() = isOn(CLOCK_STYLE)

    val CLOCK = listOf(
        EditorOption.Choice(
            CLOCK_COLOR_MODE, R.string.lockscreen_custom_clock_color_mode_title,
            R.array.lockscreen_clock_color_entries, R.array.lockscreen_clock_color_values,
            default = "auto") { hasOurClock() },
        EditorOption.Color(
            SettingKey.secure(Settings.Secure.LOCK_SCREEN_CUSTOM_CLOCK_CUSTOM_COLOR),
            R.string.custom_color) { hasOurClock() && invoke(CLOCK_COLOR_MODE) == "custom" },
        EditorOption.Toggle(
            GRADIENT, R.string.lockscreen_custom_clock_gradient_enabled_title,
            R.string.lockscreen_custom_clock_gradient_enabled_summary) { hasOurClock() },
        EditorOption.Color(
            SettingKey.secure(Settings.Secure.LOCK_SCREEN_CUSTOM_CLOCK_GRADIENT_COLOR_START),
            R.string.lockscreen_custom_clock_gradient_start_title,
            default = 0xFF00E5FF.toInt().toString()) { hasOurClock() && isOn(GRADIENT) },
        EditorOption.Color(
            SettingKey.secure(Settings.Secure.LOCK_SCREEN_CUSTOM_CLOCK_GRADIENT_COLOR_END),
            R.string.lockscreen_custom_clock_gradient_end_title,
            default = 0xFFFF2DAA.toInt().toString()) { hasOurClock() && isOn(GRADIENT) },
        EditorOption.Number(
            SettingKey.secure(Settings.Secure.LOCK_SCREEN_CUSTOM_CLOCK_SIZE),
            R.string.clock_size_title, 50..150, "%", default = "100") { hasOurClock() },
        EditorOption.Number(
            SettingKey.secure(Settings.Secure.LOCK_SCREEN_CUSTOM_CLOCK_OPACITY),
            R.string.lockscreen_custom_clock_opacity_title, 10..100, "%",
            default = "100") { hasOurClock() },
        EditorOption.Toggle(
            CLOCK_IS_LARGE, R.string.lockscreen_custom_clock_dynamic_size_title,
            R.string.lockscreen_custom_clock_dynamic_size_summary, default = "1"),
    )

    val WIDGETS = listOf(
        EditorOption.Toggle(
            WIDGETS_ENABLED, R.string.lockscreen_widgets_enabled_title,
            R.string.lockscreen_widgets_enabled_summary),
        EditorOption.Choice(
            WIDGETS_STYLE, R.string.lockscreen_widgets_style_title,
            R.array.lockscreen_widgets_style_entries,
            R.array.lockscreen_widgets_style_values) { isOn(WIDGETS_ENABLED) },
        EditorOption.Number(
            SettingKey.system("lockscreen_widgets_transparency"),
            R.string.lockscreen_widgets_transparency_title, 0..100, "%",
            default = "30") { isOn(WIDGETS_ENABLED) && invoke(WIDGETS_STYLE) in setOf("2", "3") },
        EditorOption.Toggle(
            INFO_WIDGETS, R.string.lockscreen_display_widgets_title,
            R.string.lockscreen_display_widgets_summary) { isOn(WIDGETS_ENABLED) },
    )

    val SHORTCUTS = listOf(
        EditorOption.Choice(
            SHORTCUT_STYLE, R.string.lockscreen_shortcut_style_title,
            R.array.lockscreen_shortcut_style_entries, R.array.lockscreen_shortcut_style_values),
    )

    val DEPTH = listOf(
        EditorOption.Toggle(
            DEPTH_ENABLED, R.string.depthwall_wallpaper_enabled_title,
            R.string.lock_editor_depth_summary),
        EditorOption.Number(
            DEPTH_OPACITY, R.string.depthwall_wallpaper_opacity_title, 1..100, "%",
            default = "100") { isOn(DEPTH_ENABLED) },
    )

    val NOTIFICATIONS = listOf<EditorOption>(
        EditorOption.Choice(
            SettingKey.secure("lockscreen_notification_layout"),
            R.string.lockscreen_notification_layout_title,
            R.array.lockscreen_notification_layout_entries,
            R.array.lockscreen_notification_layout_values),
        EditorOption.Toggle(
            SettingKey.secure("notification_row_transparency_lockscreen"),
            R.string.notification_row_transparency_lockscreen_title,
            R.string.notification_row_transparency_lockscreen_summary, default = "1"),
    )

    val AOD = listOf<EditorOption>(
        EditorOption.Choice(
            SettingKey.secure("doze_always_on_show_mode"), R.string.aod_show_mode_title,
            R.array.aod_show_mode_entries, R.array.aod_show_mode_values),
        EditorOption.Toggle(
            SettingKey.secure("aod_clock_color"), R.string.aod_clock_color_title,
            R.string.aod_clock_color_summary) { hasOurClock() },
        EditorOption.Toggle(
            SettingKey.secure("doze_always_on_wallpaper_enabled"),
            R.string.ambient_wallpaper_title, R.string.doze_always_on_wallpaper_summary),
        EditorOption.Toggle(
            SettingKey.system("custom_aod_image_enabled"),
            R.string.lockscreen_custom_image_enabled_title,
            R.string.lockscreen_custom_image_summary) { hasOurClock() },
    )
}
