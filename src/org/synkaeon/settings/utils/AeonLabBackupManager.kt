/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.utils

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.util.Log
import com.android.settings.R
import org.json.JSONException
import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.StandardCharsets

/** Exports and restores Aeon Lab settings as a versioned JSON document. */
object AeonLabBackupManager {

    private const val TAG = "AeonLabBackupManager"

    const val BACKUP_FORMAT = "aeonlab_settings_backup"
    const val BACKUP_VERSION = 1
    const val MAX_IMPORT_BYTES = 2 * 1024 * 1024 // 2 MB

    const val PREFS_NAME = "aeonlab_backup_prefs"
    const val PREF_INCLUDE_SPOOFING = "include_spoofing"
    const val PREF_LAST_BACKUP_TIME = "last_backup_time"
    const val PREF_LAST_BACKUP_COUNT = "last_backup_count"
    const val PREF_LAST_RESTORE_TIME = "last_restore_time"
    const val PREF_LAST_RESTORE_COUNT = "last_restore_count"

    private const val CLOCK_COLOR_MODE = "lock_screen_custom_clock_color_mode"

    sealed class ParseResult {
        data class Success(val backup: ParsedBackup) : ParseResult()
        data class Error(val errorRes: Int) : ParseResult()
    }

    data class ParsedBackup(
        val createdAt: Long,
        val device: String,
        val includeSpoofing: Boolean,
        val entries: Map<SettingKey, String>,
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

    fun export(context: Context, includeSpoofing: Boolean): ExportResult {
        val values = SettingValues.read(DeviceSettingStore(context), KnownSettings.all(context))
            .filter { (key, value) ->
                value != null && (includeSpoofing || !isSpoofingKey(key.name))
            }

        val root = JSONObject().apply {
            put("format", BACKUP_FORMAT)
            put("version", BACKUP_VERSION)
            put("created_at", System.currentTimeMillis())
            put("device", Build.DEVICE ?: "")
            put("android_version", Build.VERSION.RELEASE ?: "")
            put("include_spoofing", includeSpoofing)
            put("settings", SettingValues.toJson(values))
        }

        return ExportResult(json = root.toString(2), count = values.size)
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

        val entries = LinkedHashMap<SettingKey, String>()
        for ((key, value) in SettingValues.fromJson(settingsObj, KnownSettings.all(context))) {
            if (value == null || key.table == SettingTable.PROPERTY && value.isEmpty()) continue
            entries[key] = value
        }
        if (entries.isEmpty()) {
            return ParseResult.Error(R.string.restore_no_settings)
        }
        val hasSpoofing = entries.keys.any { isSpoofingKey(it.name) }

        return ParseResult.Success(
            ParsedBackup(
                createdAt = root.optLong("created_at", 0L),
                device = root.optString("device", ""),
                includeSpoofing = root.optBoolean("include_spoofing", hasSpoofing),
                entries = entries,
                totalCount = entries.size,
                containsSpoofingKeys = hasSpoofing,
            )
        )
    }

    fun restore(context: Context, backup: ParsedBackup): RestoreResult {
        val store = DeviceSettingStore(context)
        val known = KnownSettings.all(context)

        if (losesWhite(backup.entries)) store.put(SettingKey.secure(CLOCK_COLOR_MODE), "default")
        val result = SettingValues.write(store, backup.entries.filterKeys { it in known })

        startServices(context)
        return RestoreResult(restored = result.written, failed = result.failed)
    }

    /**
     * A clock without a color was white until the clocks could match the wallpaper. Backups from
     * then do not have the key that SystemUI stores since, see its CustomClockSettings. Returns
     * whether such a backup needs its white stored.
     */
    private fun losesWhite(entries: Map<SettingKey, String>): Boolean {
        val style = entries[SettingKey.secure(Settings.Secure.LOCK_SCREEN_CUSTOM_CLOCK_STYLE)]
        return style != null && style != "0" &&
            SettingKey.secure(CLOCK_COLOR_MODE) !in entries &&
            SettingKey.secure(KnownSettings.CLOCK_COLOR_STEP_DONE) !in entries
    }

    /** Services that their switches start, and that otherwise only start with the phone. */
    private fun startServices(context: Context) {
        WallpaperSubjectExtractorService.startIfAuto(context, extractNow = true)
        if (Settings.System.getInt(context.contentResolver, "lock_glymps_enabled", 0) == 1) {
            try {
                context.startService(Intent().setClassName("com.android.systemui",
                    "com.android.systemui.lockglymps.LockGlympsService"))
            } catch (e: IllegalStateException) {
                Log.w(TAG, "Cannot start Wallpaper Glymps", e)
            }
        }
    }
}
