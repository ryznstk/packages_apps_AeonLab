/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.utils

import android.content.Context
import android.content.res.XmlResourceParser
import android.provider.Settings
import android.util.Log
import androidx.annotation.XmlRes
import com.android.settings.R
import lineageos.providers.LineageSettings
import org.lineageos.internal.util.DeviceKeysConstants.getLaunchAppSetting
import org.lineageos.internal.util.DeviceKeysConstants.getLaunchShortcutSetting

/** Every setting of Aeon Lab, for the backup and for the looks of the lock screen. */
object KnownSettings {
    private const val TAG = "AeonLabKnownSettings"
    private const val ANDROID_NS = "http://schemas.android.com/apk/res/android"

    /** SystemUI stores it once the clocks can match the wallpaper, see its CustomClockSettings. */
    const val CLOCK_COLOR_STEP_DONE = "lock_screen_custom_clock_color_step_done"

    /** The pages of Aeon Lab, whose XML tells the keys and where they are stored. */
    private val PAGES = intArrayOf(
        R.xml.back_app_switcher_settings,
        R.xml.battery_bar,
        R.xml.charging_animation_settings,
        R.xml.clock_styles,
        R.xml.coloros_experience_settings,
        R.xml.cutout_progress_settings,
        R.xml.dynamic_bar,
        R.xml.dynamic_bar_lyrics,
        R.xml.dynamic_island_settings,
        R.xml.edge_light_settings,
        R.xml.gradient_settings,
        R.xml.liquid_glass_settings,
        R.xml.liquid_glass_tab_bar_apps,
        R.xml.lock_glymps_settings,
        R.xml.lockscreen_clock_preview_settings,
        R.xml.lockscreen_shortcut_settings,
        R.xml.media_art_settings,
        R.xml.monet_settings,
        R.xml.network_traffic_settings,
        R.xml.power_menu_actions,
        R.xml.pulse_settings,
        R.xml.qs_header_image_settings,
        R.xml.qs_layout_settings,
        R.xml.settings_look_settings,
        R.xml.smart_pixels,
        R.xml.spoofing,
        R.xml.status_bar_clock,
        R.xml.synkaeon_settings_about,
        R.xml.synkaeon_settings_lock_screen,
        R.xml.synkaeon_settings_lock_screen_widgets,
        R.xml.synkaeon_settings_miscellaneous,
        R.xml.synkaeon_settings_notifications,
        R.xml.synkaeon_settings_power_menu,
        R.xml.synkaeon_settings_qs_panel_style,
        R.xml.synkaeon_settings_quick_settings,
        R.xml.synkaeon_settings_status_bar,
        R.xml.synkaeon_settings_themes,
        R.xml.synkaeon_settings_volume_panel_style,
        R.xml.system_style_settings,
        R.xml.wallpaper_depth,
        R.xml.wallpaper_settings,
    )

    /** Settings written programmatically in Kotlin/Java without typed XML preference tags. */
    private val EXTRA_KEYS: Map<SettingTable, Set<String>> = mapOf(
        SettingTable.SYSTEM to setOf(
            Settings.System.BACK_GESTURE_APP_SWITCHER,
            Settings.System.BACK_GESTURE_APP_SWITCHER_COUNT,
            Settings.System.BACK_GESTURE_APP_SWITCHER_DELAY,
            Settings.System.STATUSBAR_CLOCK_CHIP,
            Settings.System.STATUS_BAR_CLOCK_DATE_FORMAT,
            Settings.System.STATUS_BAR_CUSTOM_HEADER_PROVIDER,
            Settings.System.STATUS_BAR_DAYLIGHT_HEADER_PACK,
            Settings.System.STATUS_BAR_CUSTOM_HEADER_IMAGE,
            Settings.System.STATUS_BAR_CUSTOM_HEADER_ZOOM,
            Settings.System.STATUS_BAR_CUSTOM_HEADER_POSITION_X,
            Settings.System.STATUS_BAR_CUSTOM_HEADER_POSITION_Y,
            Settings.System.STATUS_BAR_LOGO_STYLE,
            Settings.System.LOCKSCREEN_SHOW_CUSTOM_CARRIER_TEXT,
            Settings.System.MEDIA_WAVEFORM_SEEKBAR,
            Settings.System.UDFPS_ANIM_STYLE,
            Settings.System.UDFPS_ICON,
            "qs_remix_style",
            "qs_tiles_columns",
            "qs_tiles_columns_landscape",
            "qs_tiles_rows",
            "qs_tiles_rows_landscape",
            "network_traffic_style",
            "lockscreen_widgets",
            "lockscreen_widgets_extras",
            "lock_glymps_custom_urls",
            "status_bar_carrier_key",
            "synkaeon_themed_logo",
            "aeon_lab_expressive",
            "aeon_lab_expressive_main",
            "aeon_lab_expressive_android_version",
            "spoof_pif_enabled",
            "spoof_trickystore_enabled",
        ),
        SettingTable.SECURE to setOf(
            Settings.Secure.AX_DYNAMIC_BAR_EVENTS,
            Settings.Secure.AX_DYNAMIC_BAR_LYRICS_SOURCES,
            Settings.Secure.AX_DYNAMIC_BAR_LYRICS_TRANSLATE_TO,
            Settings.Secure.DUAL_SHADE,
            "dual_shade_full_width_landscape",
            "dual_shade_swap_sides",
            Settings.Secure.LOCK_SCREEN_CUSTOM_CLOCK_STYLE,
            CLOCK_COLOR_STEP_DONE,
            Settings.Secure.SHADE_COLOR_STYLE,
            Settings.Secure.THEME_CUSTOMIZATION_OVERLAY_PACKAGES,
            Settings.Secure.CUSTOM_SPOOF_PROFILES,
            Settings.Secure.PER_APPS_DEVICE_SPOOF,
            Settings.Secure.PER_APPS_DEVICE_SPOOF_ENABLED,
            Settings.Secure.PI_TENSOR_SPOOF,
            Settings.Secure.SPOOF_GAMEPROPS_CONFIG,
            "status_bar_show_hd_calling",
            "status_bar_hd_calling_style",
            "cos_experience",
            "cos_media",
            "cos_volume",
            "cos_mobile_icons",
            "cos_lockscreen_glass",
            "cos_notification_pile",
            "volume_panel_style",
            SystemStyle.SETTING,
            SystemStyle.SETTING_BACKUP,
            // The edited layout of the HyperOS Quick Settings.
            "modular_qs_hyperos_controls",
            "modular_qs_hyperos_tiles",
            "modular_qs_hyperos_spans",
            "modular_qs_hyperos_positions",
            "modular_qs_hyperos_control_columns",
            "modular_qs_hyperos_tile_columns",
            "modular_qs_hyperos_tile_labels",
            "modular_qs_hyperos_brightness_slider_style",
            "modular_qs_hyperos_volume_slider_style",
            "liquid_glass_tab_bars_float",
            "liquid_glass_tab_bars_excluded",
            "lock_screen_custom_clock_custom_color",
            "lock_screen_custom_clock_gradient_color_start",
            "lock_screen_custom_clock_gradient_color_end",
            "pi_pp_spoof",
            "pi_pp_model",
            "pi_pp_targets",
            "tensor_targets",
            "spoof_pif_config",
            "spoof_duck_rkp_enabled",
            "spoof_trickystore_auto_target",
            "spoof_trickystore_keybox",
            "spoof_trickystore_keybox_alerts",
            "spoof_trickystore_keybox_source",
            "spoof_trickystore_patch",
            "spoof_trickystore_target",
        ),
        SettingTable.GLOBAL to setOf(
            Settings.Global.LOCK_SOUND,
            Settings.Global.UNLOCK_SOUND,
        ),
        SettingTable.LINEAGE_SYSTEM to setOf(
            LineageSettings.System.KEY_THREE_FINGERS_SWIPE_ACTION,
            // The app and the shortcut of "Open app"
            getLaunchAppSetting(LineageSettings.System.KEY_THREE_FINGERS_SWIPE_ACTION),
            getLaunchShortcutSetting(LineageSettings.System.KEY_THREE_FINGERS_SWIPE_ACTION),
            getLaunchAppSetting(LineageSettings.System.KEY_SHAKE_GESTURE_ACTION),
            getLaunchShortcutSetting(LineageSettings.System.KEY_SHAKE_GESTURE_ACTION),
        ),
        SettingTable.LINEAGE_SECURE to setOf(
            LineageSettings.Secure.POWER_MENU_ACTIONS,
        ),
        SettingTable.PROPERTY to setOf(
            "persist.sys.ax_emoji_style",
            "persist.sys.bootanimation_style",
            "persist.sys.wallpaper.dim_level",
            "persist.sys.wallpaper.pixelation_size",
            "persist.sys.wallpaper.posterize_levels",
            "persist.sys.wallpaper.saturation_level",
            "persist.sys.wallpaper.vignette_intensity",
        ),
    )

    /** Ephemeral caches, timestamps, and local file URIs that are never part of a backup or a look. */
    private val EXCLUDED_KEYS = setOf(
        "depth_wallpaper_subject_image_uri",
        "custom_aod_image_uri",
        "status_bar_file_header_image",
        "status_bar_logo_custom_image_uri",
        "persist.sys.bootanim.name",
        "custom_clock_disclaimer_dismissed",
        "per_apps_device_spoof_cache",
        "spoof_trickystore_cached_revoked_at",
        "spoof_trickystore_cached_revoked_serials",
        "spoof_trickystore_cached_roots",
        "spoof_trickystore_last_fetched",
        "spoof_trickystore_last_no_valid",
        "spoof_trickystore_last_revocation_check",
        "spoof_trickystore_last_revocation_reason",
        "spoof_trickystore_last_revocation_status",
        "spoof_trickystore_roots_cached_at",
        "spoof_pif_last_auto_fetch",
        "pi_tensor_spoof_expires_at",
    )

    /** What a backup holds, in the order of the tables. */
    fun all(context: Context): Set<SettingKey> {
        val keys = LinkedHashSet<SettingKey>()
        for (page in PAGES) collect(context, page, keys)
        for ((table, names) in EXTRA_KEYS) names.mapTo(keys) { SettingKey(table, it) }
        return keys.filterNot { it.name in EXCLUDED_KEYS }.toSortedSet(ORDER)
    }

    /** The settings that the XML of [pages] names. What a page stores from code is missing. */
    fun of(context: Context, @XmlRes vararg pages: Int): Set<SettingKey> {
        val keys = LinkedHashSet<SettingKey>()
        for (page in pages) collect(context, page, keys)
        return keys.filterNotTo(LinkedHashSet()) { it.name in EXCLUDED_KEYS }
    }

    private val ORDER = compareBy<SettingKey>({ it.table }, { it.name })

    private fun collect(context: Context, @XmlRes page: Int, out: MutableSet<SettingKey>) {
        try {
            context.resources.getXml(page).use { parser ->
                while (parser.next() != XmlResourceParser.END_DOCUMENT) {
                    if (parser.eventType != XmlResourceParser.START_TAG) continue
                    val table = SettingTable.ofTag(parser.name) ?: continue
                    val name = readKey(context, parser)
                    if (!name.isNullOrEmpty()) out += SettingKey(table, name)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to parse XML resource $page", e)
        }
    }

    private fun readKey(context: Context, parser: XmlResourceParser): String? {
        val id = parser.getAttributeResourceValue(ANDROID_NS, "key", 0)
        return if (id != 0) {
            try {
                context.getString(id)
            } catch (_: Exception) {
                null
            }
        } else {
            parser.getAttributeValue(ANDROID_NS, "key")
        }
    }
}
