/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.utils

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.content.res.XmlResourceParser
import android.os.Process
import android.provider.Settings
import android.util.Log
import android.util.TypedValue
import androidx.annotation.ArrayRes
import androidx.annotation.StringRes
import androidx.annotation.XmlRes
import androidx.fragment.app.Fragment
import com.android.settings.R
import com.android.settingslib.development.SystemPropPoker
import org.synkaeon.settings.fragments.lockscreen.ChargingAnimationSettings
import org.synkaeon.settings.fragments.lockscreen.ClockStyles
import org.synkaeon.settings.fragments.lockscreen.CustomClockPreview
import org.synkaeon.settings.fragments.lockscreen.EdgeLightSettings
import org.synkaeon.settings.fragments.lockscreen.LockScreen
import org.synkaeon.settings.fragments.lockscreen.LockScreenWidgets
import org.synkaeon.settings.fragments.lockscreen.MediaArtSettings
import org.synkaeon.settings.fragments.lockscreen.PulseSettings
import org.synkaeon.settings.fragments.lockscreen.ShortcutStyleSettings
import org.synkaeon.settings.fragments.lockscreen.WallpaperDepth
import org.synkaeon.settings.fragments.miscellaneous.BackAppSwitcherSettings
import org.synkaeon.settings.fragments.miscellaneous.Miscellaneous
import org.synkaeon.settings.fragments.miscellaneous.SmartPixels
import org.synkaeon.settings.fragments.notifications.Notifications
import org.synkaeon.settings.fragments.powermenu.PowerMenu
import org.synkaeon.settings.fragments.quicksettings.LayoutSettings
import org.synkaeon.settings.fragments.quicksettings.QsHeaderImageSettings
import org.synkaeon.settings.fragments.quicksettings.QsPanelStyleSettings
import org.synkaeon.settings.fragments.quicksettings.QsTileColumnsPreference
import org.synkaeon.settings.fragments.quicksettings.QuickSettings
import org.synkaeon.settings.fragments.statusbar.BatteryBar
import org.synkaeon.settings.fragments.statusbar.Clock
import org.synkaeon.settings.fragments.statusbar.CutoutProgressSettingsFragment
import org.synkaeon.settings.fragments.statusbar.DynamicBar
import org.synkaeon.settings.fragments.statusbar.DynamicBarLyrics
import org.synkaeon.settings.fragments.statusbar.DynamicIslandSettings
import org.synkaeon.settings.fragments.statusbar.NetworkTrafficSettings
import org.synkaeon.settings.fragments.statusbar.StatusBar
import org.synkaeon.settings.fragments.themes.ColorOSExperienceSettings
import org.synkaeon.settings.fragments.themes.GradientSettings
import org.synkaeon.settings.fragments.themes.LiquidGlassSettings
import org.synkaeon.settings.fragments.themes.LockGlympsSettings
import org.synkaeon.settings.fragments.themes.SettingsLookSettings
import org.synkaeon.settings.fragments.themes.SystemStyleSettings
import org.synkaeon.settings.fragments.themes.Themes
import org.synkaeon.settings.fragments.themes.VolumePanelStyleSettings
import org.synkaeon.settings.fragments.themes.Wallpaper

/** How the value of an option is compared and shown. */
enum class OptionKind { SWITCH, COLOR, VALUE }

/** One option of a page with the [default] that applies while it is not set. */
class Option(
    val key: SettingKey,
    val title: CharSequence,
    val page: OptionPage,
    val default: String?,
    val kind: OptionKind,
    private val entries: Map<String, CharSequence> = emptyMap(),
) {
    /** Whether [stored] does something else than the default. */
    fun isChangedBy(stored: String?): Boolean =
        stored != null && normalize(stored, kind) != normalize(default, kind)

    /** [value] as the page shows it, or null if only the page can tell. */
    fun describe(context: Context, value: String?): CharSequence? {
        val plain = normalize(value, kind)
        return when {
            kind == OptionKind.SWITCH ->
                context.getText(
                    if (plain == "1") R.string.gesture_setting_on else R.string.gesture_setting_off)
            plain == null -> null
            kind == OptionKind.COLOR ->
                plain.toIntOrNull()?.let { String.format("#%06X", it and 0xFFFFFF) }
            else -> entries[plain] ?: plain.takeIf { it.toFloatOrNull() != null }
        }
    }

    companion object {
        /** The same text for values that mean the same, such as "true" and "1". */
        fun normalize(value: String?, kind: OptionKind): String? =
            when (kind) {
                OptionKind.SWITCH -> if (value == null || value == "0" || value == "false") "0" else "1"
                OptionKind.COLOR -> value?.let { parseColor(it)?.toString() ?: it }
                OptionKind.VALUE -> value?.ifEmpty { null }
            }

        private fun parseColor(value: String): Int? =
            when {
                value.startsWith("0x") || value.startsWith("0X") ->
                    value.substring(2).toLongOrNull(16)?.toInt()
                value.startsWith("#") && value.length == 9 ->
                    value.substring(1).toLongOrNull(16)?.toInt()
                else -> value.toLongOrNull()?.toInt()
            }
    }
}

/** An option that its page stores in code, so the XML does not tell where. */
class CodeOption(
    val key: SettingKey,
    @StringRes val title: Int,
    val default: String? = "0",
    val kind: OptionKind = OptionKind.VALUE,
    @ArrayRes val entries: Int = 0,
    @ArrayRes val entryValues: Int = 0,
)

private fun system(
    name: String,
    @StringRes title: Int,
    default: String? = "0",
    @ArrayRes entries: Int = 0,
    @ArrayRes values: Int = 0,
) = CodeOption(SettingKey.system(name), title, default, OptionKind.VALUE, entries, values)

private fun secure(name: String, @StringRes title: Int, default: String? = "0") =
    CodeOption(SettingKey.secure(name), title, default)

private fun secureSwitch(name: String, @StringRes title: Int) =
    CodeOption(SettingKey.secure(name), title, "0", OptionKind.SWITCH)

/**
 * The pages whose options can be reset and listed. A page comes before the one that leads to it, as
 * the switch of a feature is on both. Not here: Spoofing hub, which has a reset of its own, and the
 * colors, which share one value with the fonts and icons.
 */
enum class OptionPage(
    @XmlRes val xml: Int,
    @StringRes val title: Int,
    val fragment: Class<out Fragment>,
    vararg val codeOptions: CodeOption,
) {
    SETTINGS_LOOK(R.xml.settings_look_settings, R.string.settings_look_title,
        SettingsLookSettings::class.java),
    SYSTEM_STYLE(R.xml.system_style_settings, R.string.system_style_title,
        SystemStyleSettings::class.java),
    LIQUID_GLASS(R.xml.liquid_glass_settings, R.string.liquid_glass_title,
        LiquidGlassSettings::class.java),
    GRADIENTS(R.xml.gradient_settings, R.string.gradient_settings_title,
        GradientSettings::class.java),
    COLOR_OS(R.xml.coloros_experience_settings, R.string.coloros_experience_title,
        ColorOSExperienceSettings::class.java,
        secureSwitch("cos_experience", R.string.coloros_experience_all_title),
        secureSwitch("cos_media", R.string.coloros_experience_media_title),
        secureSwitch("cos_volume", R.string.coloros_experience_volume_title),
        secureSwitch("cos_mobile_icons", R.string.coloros_experience_mobile_icons_title),
        secureSwitch("cos_lockscreen_glass", R.string.coloros_experience_lockscreen_glass_title),
        secureSwitch("cos_notification_pile", R.string.coloros_experience_notification_pile_title)),
    VOLUME_PANEL(R.xml.synkaeon_settings_volume_panel_style, R.string.volume_panel_style_title,
        VolumePanelStyleSettings::class.java,
        CodeOption(SettingKey.secure("volume_panel_style"), R.string.volume_panel_style_title, "0",
            OptionKind.VALUE, R.array.volume_panel_style_entries,
            R.array.volume_panel_style_values)),
    LOCK_GLYMPS(R.xml.lock_glymps_settings, R.string.lock_glymps_title,
        LockGlympsSettings::class.java),
    WALLPAPER(R.xml.wallpaper_settings, R.string.wallpaper_styles_title,
        Wallpaper::class.java),
    THEMES(R.xml.synkaeon_settings_themes, R.string.themes_title, Themes::class.java,
        system(Settings.System.UDFPS_ANIM_STYLE, R.string.themes_udfps_animation_title),
        system(Settings.System.UDFPS_ICON, R.string.themes_udfps_icon_title),
        CodeOption(SettingKey(SettingTable.GLOBAL, Settings.Global.LOCK_SOUND),
            R.string.themes_lock_sound_title, "/product/media/audio/ui/Lock.ogg", OptionKind.VALUE,
            R.array.themes_lock_unlock_sounds_entries, R.array.themes_lock_sounds_values),
        CodeOption(SettingKey(SettingTable.GLOBAL, Settings.Global.UNLOCK_SOUND),
            R.string.themes_unlock_sound_title, "/product/media/audio/ui/Unlock.ogg", OptionKind.VALUE,
            R.array.themes_lock_unlock_sounds_entries, R.array.themes_unlock_sounds_values)),

    CUSTOM_CLOCK(R.xml.lockscreen_clock_preview_settings,
        R.string.lockscreen_custom_clock_style_title, CustomClockPreview::class.java,
        secure(Settings.Secure.LOCK_SCREEN_CUSTOM_CLOCK_STYLE,
            R.string.lockscreen_custom_clock_style_title),
        CodeOption(SettingKey.secure("lock_screen_custom_clock_custom_color"),
            R.string.custom_color, "0xFFFFFFFF", OptionKind.COLOR),
        CodeOption(SettingKey.secure("lock_screen_custom_clock_gradient_color_start"),
            R.string.lockscreen_custom_clock_gradient_start_title, "0xFF00E5FF",
            OptionKind.COLOR),
        CodeOption(SettingKey.secure("lock_screen_custom_clock_gradient_color_end"),
            R.string.lockscreen_custom_clock_gradient_end_title, "0xFFFF2DAA",
            OptionKind.COLOR)),
    LOCK_SCREEN_WIDGETS(R.xml.synkaeon_settings_lock_screen_widgets,
        R.string.lockscreen_widgets_title, LockScreenWidgets::class.java,
        system("lockscreen_widgets", R.string.lockscreen_widgets_title, null),
        system("lockscreen_widgets_extras", R.string.lockscreen_widgets_title, null)),
    WALLPAPER_DEPTH(R.xml.wallpaper_depth, R.string.depthwall_wallpaper_enabled_title,
        WallpaperDepth::class.java),
    CLOCK_STYLES(R.xml.clock_styles, R.string.ls_clock_title, ClockStyles::class.java),
    SHORTCUT_STYLE(R.xml.lockscreen_shortcut_settings, R.string.lockscreen_shortcut_style_title,
        ShortcutStyleSettings::class.java),
    EDGE_LIGHT(R.xml.edge_light_settings, R.string.edge_light_title,
        EdgeLightSettings::class.java),
    MEDIA_ART(R.xml.media_art_settings, R.string.ls_media_art_title, MediaArtSettings::class.java),
    PULSE(R.xml.pulse_settings, R.string.pulse_settings_title, PulseSettings::class.java),
    CHARGING(R.xml.charging_animation_settings, R.string.charging_animation_title,
        ChargingAnimationSettings::class.java),
    LOCK_SCREEN(R.xml.synkaeon_settings_lock_screen, R.string.lock_screen_title,
        LockScreen::class.java),

    DYNAMIC_BAR_LYRICS(R.xml.dynamic_bar_lyrics, R.string.dynamic_bar_lyrics_title,
        DynamicBarLyrics::class.java,
        secure(Settings.Secure.AX_DYNAMIC_BAR_LYRICS_SOURCES,
            R.string.dynamic_bar_lyrics_sources, null),
        secure(Settings.Secure.AX_DYNAMIC_BAR_LYRICS_TRANSLATE_TO,
            R.string.dynamic_bar_lyrics_translate_to, null)),
    DYNAMIC_BAR(R.xml.dynamic_bar, R.string.dynamic_bar, DynamicBar::class.java,
        secure(Settings.Secure.AX_DYNAMIC_BAR_EVENTS, R.string.dynamic_bar_events, "[]")),
    DYNAMIC_ISLAND(R.xml.dynamic_island_settings, R.string.status_bar_dynamic_island_title,
        DynamicIslandSettings::class.java),
    CUTOUT_PROGRESS(R.xml.cutout_progress_settings, R.string.cutout_progress_title,
        CutoutProgressSettingsFragment::class.java),
    NETWORK_TRAFFIC(R.xml.network_traffic_settings, R.string.status_bar_network_traffic_settings_title,
        NetworkTrafficSettings::class.java,
        system(Settings.System.NETWORK_TRAFFIC_STYLE, R.string.network_traffic_style_title)),
    CLOCK(R.xml.status_bar_clock, R.string.status_bar_clock_and_date_title, Clock::class.java,
        system(Settings.System.STATUS_BAR_CLOCK_DATE_FORMAT,
            R.string.status_bar_date_format_title, null)),
    BATTERY_BAR(R.xml.battery_bar, R.string.battery_bar_title, BatteryBar::class.java),
    STATUS_BAR(R.xml.synkaeon_settings_status_bar, R.string.status_bar_title,
        StatusBar::class.java,
        secureSwitch("status_bar_show_hd_calling", R.string.status_bar_hd_calling_indicator_title),
        system(Settings.System.STATUSBAR_CLOCK_CHIP, R.string.statusbar_clock_chip_title),
        system(Settings.System.STATUS_BAR_LOGO_STYLE, R.string.status_bar_logo_style_title)),

    QS_PANEL_STYLE(R.xml.synkaeon_settings_qs_panel_style, R.string.qs_panel_style_title,
        QsPanelStyleSettings::class.java,
        system("qs_remix_style", R.string.qs_remix_style_title, "0",
            R.array.qs_remix_style_entries, R.array.qs_remix_style_values)),
    QS_LAYOUT(R.xml.qs_layout_settings, R.string.quick_settings_layout_columns_rows_title,
        LayoutSettings::class.java,
        system(Settings.System.QS_TILES_COLUMNS, R.string.quick_settings_columns_portrait_title),
        system(Settings.System.QS_TILES_COLUMNS_LANDSCAPE,
            R.string.quick_settings_columns_landscape_title),
        system(Settings.System.QS_TILES_ROWS, R.string.quick_settings_rows_portrait_title),
        system(Settings.System.QS_TILES_ROWS_LANDSCAPE, R.string.quick_settings_rows_landscape_title)),
    QS_HEADER(R.xml.qs_header_image_settings, R.string.quick_settings_header_image_title,
        QsHeaderImageSettings::class.java,
        system(Settings.System.STATUS_BAR_CUSTOM_HEADER_ZOOM, R.string.qs_header_preview_title,
            "100"),
        system(Settings.System.STATUS_BAR_CUSTOM_HEADER_POSITION_X,
            R.string.qs_header_preview_title, "500"),
        system(Settings.System.STATUS_BAR_CUSTOM_HEADER_POSITION_Y,
            R.string.qs_header_preview_title, "500")),
    QUICK_SETTINGS(R.xml.synkaeon_settings_quick_settings, R.string.quick_settings_title,
        QuickSettings::class.java,
        system(Settings.System.MEDIA_WAVEFORM_SEEKBAR, R.string.media_seekbar_style_title, "0",
            R.array.media_seekbar_style_entries, R.array.media_seekbar_style_values)),

    NOTIFICATIONS(R.xml.synkaeon_settings_notifications, R.string.notifications_title,
        Notifications::class.java),
    POWER_MENU(R.xml.synkaeon_settings_power_menu, R.string.power_menu_title,
        PowerMenu::class.java),

    BACK_APP_SWITCHER(R.xml.back_app_switcher_settings, R.string.back_app_switcher_title,
        BackAppSwitcherSettings::class.java,
        system(Settings.System.BACK_GESTURE_APP_SWITCHER, R.string.back_app_switcher_title),
        system(Settings.System.BACK_GESTURE_APP_SWITCHER_DELAY,
            R.string.back_app_switcher_delay_title, "100"),
        system(Settings.System.BACK_GESTURE_APP_SWITCHER_COUNT,
            R.string.back_app_switcher_count_title, "3")),
    SMART_PIXELS(R.xml.smart_pixels, R.string.smart_pixels_title, SmartPixels::class.java),
    MISCELLANEOUS(R.xml.synkaeon_settings_miscellaneous, R.string.miscellaneous_title,
        Miscellaneous::class.java);

    companion object {
        fun of(@XmlRes xml: Int): OptionPage? = entries.firstOrNull { it.xml == xml }
    }
}

/** An option with the value that it has instead of its default. */
class ChangedOption(val option: Option, val stored: String)

/** The options of Aeon Lab, and which of them the user changed. */
class OptionCatalog(context: Context, private val store: SettingStore) {
    private val context = context.applicationContext
    // Only the main user changes what all users share.
    private val includesShared = Process.myUserHandle().isSystem

    /** The options of [page], without those that [isLeftOut]. */
    fun optionsOf(page: OptionPage): List<Option> {
        val found = LinkedHashMap<SettingKey, Option>()
        try {
            context.resources.getXml(page.xml).use { parser ->
                while (parser.next() != XmlResourceParser.END_DOCUMENT) {
                    if (parser.eventType != XmlResourceParser.START_TAG) continue
                    val option = readOption(parser, page) ?: continue
                    found.putIfAbsent(option.key, option)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Cannot read the options of $page", e)
        }
        for (code in page.codeOptions) {
            found.putIfAbsent(code.key, Option(
                code.key, context.getText(code.title), page,
                OptionDefaults.of(context, code.key.name, code.default), code.kind,
                entriesOf(code.entries, code.entryValues)))
        }
        return found.values.filterNot(::isLeftOut)
    }

    fun changedOn(page: OptionPage): List<ChangedOption> =
        optionsOf(page).mapNotNull { option ->
            store[option.key]?.takeIf(option::isChangedBy)?.let { ChangedOption(option, it) }
        }

    /** What is changed on all pages, each option once. */
    fun changed(): List<ChangedOption> =
        OptionPage.entries.flatMap(::changedOn).distinctBy { it.option.key }

    /** Takes [options] back to their defaults. Returns how many could not be. */
    fun reset(options: List<Option>): Int {
        val failed = options.count { option ->
            val value = if (option.key.name in LOADED_BY_SYSTEM) option.default else null
            !store.put(option.key, value)
        }
        if (options.any { it.key.table == SettingTable.PROPERTY }) {
            SystemPropPoker.getInstance().poke()
        }
        // Its switch starts and stops the service.
        if (options.any { it.key.name == "lock_glymps_enabled" }) {
            context.stopService(Intent().setClassName("com.android.systemui",
                "com.android.systemui.lockglymps.LockGlympsService"))
        }
        return failed
    }

    private fun isLeftOut(option: Option) =
        option.key.name in PAGE_ONLY || option.key.table.isShared && !includesShared

    private fun readOption(parser: XmlResourceParser, page: OptionPage): Option? {
        val tag = parser.name
        val name = text(parser, "key")?.toString() ?: return null
        val table =
            // Some sliders of the wallpaper page write a property from code.
            if (name.startsWith("persist.sys.")) SettingTable.PROPERTY.takeIf {
                SettingTable.ofTag(tag) != null
            } else SettingTable.ofTag(tag)
        if (table == null) return null
        val kind = when {
            "Switch" in tag -> OptionKind.SWITCH
            "ColorPicker" in tag -> OptionKind.COLOR
            else -> OptionKind.VALUE
        }
        return Option(
            SettingKey(table, name), text(parser, "title") ?: context.getText(page.title), page,
            OptionDefaults.of(context, name, defaultValue(parser)), kind,
            entriesOf(parser.getAttributeResourceValue(ANDROID_NS, "entries", 0),
                parser.getAttributeResourceValue(ANDROID_NS, "entryValues", 0)))
    }

    private fun text(parser: XmlResourceParser, attribute: String): CharSequence? {
        val id = parser.getAttributeResourceValue(ANDROID_NS, attribute, 0)
        return if (id != 0) context.getText(id) else parser.getAttributeValue(ANDROID_NS, attribute)
    }

    private fun defaultValue(parser: XmlResourceParser): String? {
        val id = parser.getAttributeResourceValue(ANDROID_NS, "defaultValue", 0)
        if (id == 0) return parser.getAttributeValue(ANDROID_NS, "defaultValue")
        val value = TypedValue()
        context.resources.getValue(id, value, true)
        return when (value.type) {
            TypedValue.TYPE_STRING -> value.string.toString()
            TypedValue.TYPE_INT_BOOLEAN -> if (value.data != 0) "1" else "0"
            else -> value.data.toString()
        }
    }

    private fun entriesOf(@ArrayRes names: Int, @ArrayRes values: Int): Map<String, CharSequence> {
        if (names == 0 || values == 0) return emptyMap()
        val texts = context.resources.getTextArray(names)
        return context.resources.getStringArray(values).zip(texts).toMap()
    }

    companion object {
        private const val TAG = "AeonLabOptions"
        private const val ANDROID_NS = "http://schemas.android.com/apk/res/android"

        /** What the page of the lock screen widgets collects until Apply stores them together. */
        internal val PAGE_ONLY = setOf(
            "main_custom_widgets1", "main_custom_widgets2",
            "custom_widgets1", "custom_widgets2", "custom_widgets3", "custom_widgets4",
        )

        /**
         * SettingsProvider stores these when the phone is set up, and without a value they are off
         * or silent. So they get their default back instead of none.
         */
        private val LOADED_BY_SYSTEM = setOf(
            Settings.Global.HEADS_UP_NOTIFICATIONS_ENABLED,
            Settings.Global.LOCK_SOUND,
            Settings.Global.UNLOCK_SOUND,
        )
    }
}

/** The defaults that the system takes from its own resources, and not those in the XML of a page. */
internal object OptionDefaults {
    private const val TAG = "AeonLabDefaults"
    private const val SYSTEMUI = "com.android.systemui"

    /** The default of the option [name], or [fromPage] if the page has the right one. */
    fun of(context: Context, name: String, fromPage: String?): String? =
        try {
            when (name) {
                Settings.Global.HEADS_UP_NOTIFICATIONS_ENABLED -> "1"
                Settings.Secure.LOCKSCREEN_USE_DOUBLE_LINE_CLOCK ->
                    context.resources.getInteger(
                        com.android.internal.R.integer.config_doublelineClockDefault).toString()
                "double_tap_sleep_gesture" ->
                    if (context.resources.getBoolean(org.lineageos.platform.internal.R.bool
                            .config_dt2sGestureEnabledByDefault)) "1" else "0"
                "heads_up_timeout" ->
                    (systemUiInteger(context, "heads_up_notification_decay") / 1000).toString()
                "qqs_tiles_rows" ->
                    systemUiInteger(context, "quick_qs_paginated_grid_num_rows").toString()
                "qs_tiles_columns", "qs_tiles_columns_landscape",
                "qs_tiles_rows", "qs_tiles_rows_landscape" ->
                    QsTileColumnsPreference.getDefaultCount(context, name)
                        .takeIf { it > 0 }?.toString() ?: fromPage
                else -> fromPage
            }
        } catch (e: Exception) {
            Log.w(TAG, "No default of the system for $name", e)
            fromPage
        }

    private fun systemUiInteger(context: Context, name: String): Int {
        // The options are those for portrait, however the phone is held now.
        val config = Configuration(context.resources.configuration)
        config.orientation = Configuration.ORIENTATION_PORTRAIT
        val res = context.createPackageContext(SYSTEMUI, 0).createConfigurationContext(config)
            .resources
        return res.getInteger(res.getIdentifier(name, "integer", SYSTEMUI))
    }
}
