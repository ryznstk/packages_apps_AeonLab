/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.utils

import android.content.ContentResolver
import android.content.Context
import android.content.res.XmlResourceParser
import android.os.Build
import android.os.SystemProperties
import android.os.UserHandle
import android.provider.Settings
import android.util.Log
import com.android.settings.R
import lineageos.providers.LineageSettings
import org.json.JSONException
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.StandardCharsets

/** Exports and restores Aeon Lab settings as a versioned JSON document. */
object AeonLabBackupManager {

    private const val TAG = "AeonLabBackupManager"
    private const val ANDROID_NS = "http://schemas.android.com/apk/res/android"

    const val BACKUP_FORMAT = "aeonlab_settings_backup"
    const val BACKUP_VERSION = 1
    const val MAX_IMPORT_BYTES = 2 * 1024 * 1024 // 2 MB

    const val PREFS_NAME = "aeonlab_backup_prefs"
    const val PREF_INCLUDE_SPOOFING = "include_spoofing"
    const val PREF_LAST_BACKUP_TIME = "last_backup_time"
    const val PREF_LAST_BACKUP_COUNT = "last_backup_count"
    const val PREF_LAST_RESTORE_TIME = "last_restore_time"
    const val PREF_LAST_RESTORE_COUNT = "last_restore_count"

    private const val NS_SYSTEM = "system"
    private const val NS_SECURE = "secure"
    private const val NS_GLOBAL = "global"
    private const val NS_LINEAGE_SYSTEM = "lineage_system"
    private const val NS_LINEAGE_SECURE = "lineage_secure"
    private const val NS_SYSPROP = "sysprop"

    private val NAMESPACES = listOf(
        NS_SYSTEM,
        NS_SECURE,
        NS_GLOBAL,
        NS_LINEAGE_SYSTEM,
        NS_LINEAGE_SECURE,
        NS_SYSPROP,
    )

    /** Aeon Lab XML preference screens parsed dynamically to discover keys and namespaces. */
    private val AEONLAB_XML_RES = intArrayOf(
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
        R.xml.media_art_settings,
        R.xml.monet_settings,
        R.xml.network_traffic_settings,
        R.xml.power_menu_actions,
        R.xml.pulse_settings,
        R.xml.qs_header_image_settings,
        R.xml.qs_layout_settings,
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
        R.xml.wallpaper_depth,
        R.xml.wallpaper_settings,
    )

    /** Settings written programmatically in Kotlin/Java without typed XML preference tags. */
    private val EXTRA_KEYS: Map<String, Set<String>> = mapOf(
        NS_SYSTEM to setOf(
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
            Settings.System.UDFPS_ANIM_STYLE,
            Settings.System.UDFPS_ICON,
            "qs_remix_style",
            "network_traffic_style",
            "lockscreen_widgets",
            "lockscreen_widgets_extras",
            "status_bar_carrier_key",
            "synkaeon_themed_logo",
            "aeon_lab_expressive",
            "aeon_lab_expressive_main",
            "aeon_lab_expressive_android_version",
            "spoof_pif_enabled",
            "spoof_trickystore_enabled",
        ),
        NS_SECURE to setOf(
            Settings.Secure.AX_DYNAMIC_BAR_EVENTS,
            Settings.Secure.AX_DYNAMIC_BAR_LYRICS_SOURCES,
            Settings.Secure.AX_DYNAMIC_BAR_LYRICS_TRANSLATE_TO,
            Settings.Secure.DUAL_SHADE,
            "dual_shade_full_width_landscape",
            "dual_shade_swap_sides",
            Settings.Secure.LOCK_SCREEN_CUSTOM_CLOCK_STYLE,
            Settings.Secure.SHADE_COLOR_STYLE,
            Settings.Secure.THEME_CUSTOMIZATION_OVERLAY_PACKAGES,
            Settings.Secure.CUSTOM_SPOOF_PROFILES,
            Settings.Secure.PER_APPS_DEVICE_SPOOF,
            Settings.Secure.PER_APPS_DEVICE_SPOOF_ENABLED,
            Settings.Secure.PI_TENSOR_SPOOF,
            Settings.Secure.SPOOF_GAMEPROPS_CONFIG,
            "cos_experience",
            "volume_panel_style",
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
        NS_LINEAGE_SYSTEM to setOf(
            LineageSettings.System.KEY_THREE_FINGERS_SWIPE_ACTION,
        ),
        NS_LINEAGE_SECURE to setOf(
            LineageSettings.Secure.POWER_MENU_ACTIONS,
        ),
        NS_SYSPROP to setOf(
            "persist.sys.ax_emoji_style",
            "persist.sys.bootanimation_style",
            "persist.sys.wallpaper.dim_level",
            "persist.sys.wallpaper.pixelation_size",
            "persist.sys.wallpaper.posterize_levels",
            "persist.sys.wallpaper.saturation_level",
            "persist.sys.wallpaper.vignette_intensity",
        ),
    )

    /** Ephemeral caches, timestamps, and local file URIs that must never be backed up or restored. */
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

    sealed class ParseResult {
        data class Success(val backup: ParsedBackup) : ParseResult()
        data class Error(val errorRes: Int) : ParseResult()
    }

    data class ParsedBackup(
        val createdAt: Long,
        val device: String,
        val includeSpoofing: Boolean,
        val entries: Map<String, Map<String, String>>,
        val totalCount: Int,
        val containsSpoofingKeys: Boolean,
    )

    data class ExportResult(
        val json: String,
        val count: Int,
    )

    data class RestoreResult(
        val restored: Int,
        val failed: Int,
    )

    private fun isSpoofingKey(key: String): Boolean =
        key.startsWith("spoof_") ||
            key.startsWith("pi_") ||
            key.startsWith("tensor_targets") ||
            key.startsWith("per_apps_device_spoof") ||
            key == "custom_spoof_profiles" ||
            key == "persist.sys.pairip.activity.block"

    /** Discovers all known Aeon Lab setting keys grouped by storage namespace. */
    private fun collectKnownKeys(context: Context): Map<String, Set<String>> {
        val result = NAMESPACES.associateWith { linkedSetOf<String>() }.toMutableMap()
        val resources = context.resources

        for (xmlRes in AEONLAB_XML_RES) {
            try {
                resources.getXml(xmlRes).use { parser ->
                    parseXmlKeys(context, parser, result)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to parse XML resource $xmlRes", e)
            }
        }

        for ((ns, keys) in EXTRA_KEYS) {
            result[ns]?.addAll(keys)
        }

        for (ns in NAMESPACES) {
            result[ns]?.removeAll(EXCLUDED_KEYS)
        }

        return result
    }

    private fun parseXmlKeys(
        context: Context,
        parser: XmlResourceParser,
        out: Map<String, MutableSet<String>>,
    ) {
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) {
                val ns = namespaceForTag(parser.name)
                if (ns != null) {
                    val key = readKeyAttribute(context, parser)
                    if (!key.isNullOrEmpty() && key !in EXCLUDED_KEYS) {
                        out[ns]?.add(key)
                    }
                }
            }
            event = parser.next()
        }
    }

    private fun namespaceForTag(tag: String): String? = when {
        "LineageSecureSetting" in tag -> NS_LINEAGE_SECURE
        "LineageSystemSetting" in tag -> NS_LINEAGE_SYSTEM
        "GlobalSetting" in tag -> NS_GLOBAL
        "SecureSetting" in tag -> NS_SECURE
        "SystemSetting" in tag -> NS_SYSTEM
        "SystemProperty" in tag -> NS_SYSPROP
        else -> null
    }

    private fun readKeyAttribute(context: Context, parser: XmlResourceParser): String? {
        val resId = parser.getAttributeResourceValue(ANDROID_NS, "key", 0)
        return if (resId != 0) {
            try {
                context.getString(resId)
            } catch (_: Exception) {
                null
            }
        } else {
            parser.getAttributeValue(ANDROID_NS, "key")
        }
    }

    fun export(context: Context, includeSpoofing: Boolean): ExportResult {
        val resolver = context.contentResolver
        val knownKeys = collectKnownKeys(context)
        val settingsObj = JSONObject()
        var total = 0

        for (ns in NAMESPACES) {
            val keys = knownKeys[ns].orEmpty()
            val nsObj = JSONObject()
            for (key in keys.sorted()) {
                if (!includeSpoofing && isSpoofingKey(key)) continue
                val value = readSetting(resolver, ns, key) ?: continue
                nsObj.put(key, value)
                total++
            }
            if (nsObj.length() > 0) {
                settingsObj.put(ns, nsObj)
            }
        }

        val root = JSONObject().apply {
            put("format", BACKUP_FORMAT)
            put("version", BACKUP_VERSION)
            put("created_at", System.currentTimeMillis())
            put("device", Build.DEVICE ?: "")
            put("android_version", Build.VERSION.RELEASE ?: "")
            put("include_spoofing", includeSpoofing)
            put("settings", settingsObj)
        }

        return ExportResult(json = root.toString(2), count = total)
    }

    fun parse(context: Context, rawBytes: ByteArray): ParseResult {
        if (rawBytes.size > MAX_IMPORT_BYTES) {
            return ParseResult.Error(R.string.restore_file_too_large)
        }

        val text = try {
            StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(rawBytes)).toString()
        } catch (_: CharacterCodingException) {
            return ParseResult.Error(R.string.restore_invalid_file)
        }

        val root = try {
            JSONObject(text)
        } catch (_: JSONException) {
            return ParseResult.Error(R.string.restore_invalid_file)
        }

        if (root.optString("format") != BACKUP_FORMAT) {
            return ParseResult.Error(R.string.restore_invalid_file)
        }

        val version = root.optInt("version", -1)
        if (version < 1 || version > BACKUP_VERSION) {
            return ParseResult.Error(R.string.restore_unsupported_version)
        }

        val settingsObj = root.optJSONObject("settings")
            ?: return ParseResult.Error(R.string.restore_invalid_file)

        val knownKeys = collectKnownKeys(context)
        val entries = linkedMapOf<String, Map<String, String>>()
        var count = 0
        var hasSpoofing = false

        for (ns in NAMESPACES) {
            val nsObj = settingsObj.optJSONObject(ns) ?: continue
            val allowlist = knownKeys[ns].orEmpty()
            val nsMap = linkedMapOf<String, String>()
            val iter = nsObj.keys()
            while (iter.hasNext()) {
                val key = iter.next()
                if (key !in allowlist || key in EXCLUDED_KEYS || nsObj.isNull(key)) continue
                val value = nsObj.opt(key)?.toString() ?: continue
                if (ns == NS_SYSPROP && value.isEmpty()) continue
                nsMap[key] = value
                if (isSpoofingKey(key)) hasSpoofing = true
                count++
            }
            if (nsMap.isNotEmpty()) {
                entries[ns] = nsMap
            }
        }

        if (count == 0) {
            return ParseResult.Error(R.string.restore_no_settings)
        }

        return ParseResult.Success(
            ParsedBackup(
                createdAt = root.optLong("created_at", 0L),
                device = root.optString("device", ""),
                includeSpoofing = root.optBoolean("include_spoofing", hasSpoofing),
                entries = entries,
                totalCount = count,
                containsSpoofingKeys = hasSpoofing,
            )
        )
    }

    fun restore(context: Context, backup: ParsedBackup): RestoreResult {
        val resolver = context.contentResolver
        val knownKeys = collectKnownKeys(context)
        var restored = 0
        var failed = 0

        for ((ns, values) in backup.entries) {
            val allowlist = knownKeys[ns].orEmpty()
            for ((key, value) in values) {
                if (key !in allowlist || key in EXCLUDED_KEYS) continue
                if (writeSetting(resolver, ns, key, value)) {
                    restored++
                } else {
                    failed++
                }
            }
        }

        return RestoreResult(restored = restored, failed = failed)
    }

    private fun readSetting(resolver: ContentResolver, ns: String, key: String): String? =
        try {
            when (ns) {
                NS_SYSTEM -> Settings.System.getStringForUser(
                    resolver, key, UserHandle.USER_CURRENT)
                NS_SECURE -> Settings.Secure.getStringForUser(
                    resolver, key, UserHandle.USER_CURRENT)
                NS_GLOBAL -> Settings.Global.getString(resolver, key)
                NS_LINEAGE_SYSTEM -> LineageSettings.System.getStringForUser(
                    resolver, key, UserHandle.USER_CURRENT)
                NS_LINEAGE_SECURE -> LineageSettings.Secure.getStringForUser(
                    resolver, key, UserHandle.USER_CURRENT)
                NS_SYSPROP -> SystemProperties.get(key, "").takeIf { it.isNotEmpty() }
                else -> null
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to read $ns/$key", e)
            null
        }

    private fun writeSetting(
        resolver: ContentResolver,
        ns: String,
        key: String,
        value: String,
    ): Boolean = try {
        when (ns) {
            NS_SYSTEM -> Settings.System.putStringForUser(
                resolver, key, value, UserHandle.USER_CURRENT)
            NS_SECURE -> Settings.Secure.putStringForUser(
                resolver, key, value, UserHandle.USER_CURRENT)
            NS_GLOBAL -> Settings.Global.putString(resolver, key, value)
            NS_LINEAGE_SYSTEM -> LineageSettings.System.putStringForUser(
                resolver, key, value, UserHandle.USER_CURRENT)
            NS_LINEAGE_SECURE -> LineageSettings.Secure.putStringForUser(
                resolver, key, value, UserHandle.USER_CURRENT)
            NS_SYSPROP -> {
                if (!key.startsWith("persist.sys.")) {
                    false
                } else {
                    SystemProperties.set(key, value)
                    true
                }
            }
            else -> false
        }
    } catch (e: Exception) {
        Log.w(TAG, "Failed to restore $ns/$key", e)
        false
    }
}
