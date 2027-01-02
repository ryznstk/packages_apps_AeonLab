/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.utils

import android.util.Log
import androidx.annotation.StringRes
import com.android.settings.R
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * A look for the whole system. The values are those of Settings.System.QS_PANEL_STYLE and the same
 * as in com.android.systemui.style.SystemStyle.
 */
enum class SystemStyle(val value: Int, @StringRes val title: Int) {
    STOCK(0, R.string.system_style_stock),
    HYPER_OS(8, R.string.qs_panel_style_hyperos),
    ONE_UI(7, R.string.qs_panel_style_oneui),
    COLOR_OS(2, R.string.qs_panel_style_coloros);

    companion object {
        /** A secure setting of each user, which [NewStylePart]s follow. */
        const val SETTING = "system_style"

        /** What the parts had before the first style, a secure setting of each user. */
        const val SETTING_BACKUP = "system_style_backup"

        fun of(value: String?): SystemStyle =
            entries.firstOrNull { it.value.toString() == value } ?: STOCK
    }
}

/**
 * A part that is older than the system style. It keeps its own settings, and a style writes them.
 * [table] has the value of each setting for ColorOS, One UI and HyperOS, in this order.
 *
 * The parts of ColorOS are all written, also as 0, since a part without a value follows
 * cos_experience. That one is left alone: it turns on parts that are not in this list too.
 */
enum class StylePart(
    @StringRes val title: Int,
    private val table: Map<SettingKey, List<Int?>>,
    /** Whether it is ticked before the user chose. */
    val isTicked: Boolean = true,
) {
    QUICK_SETTINGS(
        R.string.qs_panel_style_title,
        mapOf(SettingKey.system("qs_panel_style") to listOf(2, 7, 8)),
    ),
    SHADE(
        R.string.system_style_part_shade,
        mapOf(SettingKey.secure("cos_shade") to listOf(1, 0, 0)),
    ),
    VOLUME(
        R.string.volume_panel_style_title,
        mapOf(
            SettingKey.secure("volume_panel_style") to listOf(4, 2, 8),
            SettingKey.secure("cos_volume") to listOf(1, 0, 0),
        ),
    ),
    MEDIA(
        R.string.system_style_part_media,
        mapOf(
            SettingKey.secure("cos_media") to listOf(1, 0, 0),
            SettingKey.system("media_waveform_seekbar") to listOf(4, 0, 0),
        ),
    ),
    MOBILE_ICONS(
        R.string.coloros_experience_mobile_icons_title,
        mapOf(SettingKey.secure("cos_mobile_icons") to listOf(1, 0, 0)),
    ),
    NETWORK_TRAFFIC(
        R.string.system_style_part_network_traffic,
        mapOf(SettingKey.system("network_traffic_style") to listOf(2, 3, 1)),
    ),
    SHORTCUTS(
        R.string.system_style_part_shortcuts,
        mapOf(SettingKey.secure("lockscreen_shortcut_style") to listOf(1, 2, 0)),
    ),
    LOCK_SCREEN_GLASS(
        R.string.coloros_experience_lockscreen_glass_title,
        mapOf(SettingKey.secure("cos_lockscreen_glass") to listOf(1, 0, 0)),
    ),
    CHARGING(
        R.string.system_style_part_charging,
        mapOf(SettingKey.system("charging_plug_animation") to listOf(4, 1, 5)),
    ),
    NOTIFICATION_PILE(
        R.string.coloros_experience_notification_pile_title,
        mapOf(SettingKey.secure("cos_notification_pile") to listOf(1, null, null)),
        isTicked = false,
    );

    val keys: Set<SettingKey>
        get() = table.keys

    fun supports(style: SystemStyle): Boolean = valuesFor(style).isNotEmpty()

    /** What [style] writes, nothing if it does not have this part. */
    fun valuesFor(style: SystemStyle): Map<SettingKey, String> {
        val column = COLUMNS.indexOf(style)
        if (column < 0) return emptyMap()
        return table.mapNotNull { (key, row) -> row[column]?.let { key to it.toString() } }.toMap()
    }

    /** Whether [style] has a look of its own for this part, and not the stock one. */
    fun hasOwnLook(style: SystemStyle): Boolean = valuesFor(style).values.any { it != "0" }

    private companion object {
        val COLUMNS = listOf(SystemStyle.COLOR_OS, SystemStyle.ONE_UI, SystemStyle.HYPER_OS)
    }
}

/**
 * A part that came with the system style. Its [setting] is the value of a [SystemStyle], and while
 * it is not set or [FOLLOW], SystemUI or Settings takes the style of the system. So a style writes
 * nothing here.
 */
enum class NewStylePart(val setting: String, @StringRes val title: Int) {
    NOTIFICATION_CARDS("notification_card_style", R.string.system_style_part_notification_cards),
    HEADS_UP("heads_up_card_style", R.string.system_style_part_heads_up),
    TOAST("toast_style", R.string.system_style_part_toast),
    POWER_MENU("power_menu_style", R.string.power_menu_title),
    SETTINGS_LOOK("settings_look", R.string.settings_look_title),
    STATUS_BAR_BATTERY("status_bar_battery_look", R.string.system_style_part_status_bar_battery),
    STATUS_BAR_SIGNAL("status_bar_signal_look", R.string.system_style_part_status_bar_signal),
    STATUS_BAR_CLOCK("status_bar_clock_look", R.string.system_style_part_status_bar_clock);

    val key: SettingKey
        get() = SettingKey.secure(setting)

    companion object {
        const val FOLLOW = "-1"
    }
}

/** How a part stands to the chosen style. */
enum class PartState { APPLIED, CHANGED_BY_HAND, LEFT_OUT }

/** Applies a [SystemStyle] to the settings in [store], and takes it back. */
class SystemStyles(private val store: SettingStore) {

    /** What the [parts] with a style had before, null for a setting that was not set. */
    private class Backup(
        val parts: MutableSet<StylePart> = linkedSetOf(),
        val values: MutableMap<SettingKey, String?> = linkedMapOf(),
    )

    val current: SystemStyle
        get() = SystemStyle.of(store[STYLE])

    fun stateOf(part: StylePart): PartState {
        val written = part.valuesFor(current)
        return when {
            part !in readBackup().parts -> PartState.LEFT_OUT
            written.all { (key, value) -> store[key] == value } -> PartState.APPLIED
            else -> PartState.CHANGED_BY_HAND
        }
    }

    /**
     * Gives the [parts] the look of [style], and those with a style that are not in [parts] what
     * they had before. The setting of the style comes last, as the new parts follow it.
     */
    fun apply(style: SystemStyle, parts: Set<StylePart>) {
        if (style == SystemStyle.STOCK) {
            undo()
            return
        }
        val before = current
        val backup = readBackup()
        val applied = parts.filterTo(linkedSetOf()) { it.supports(style) }
        val dropped = backup.parts - applied
        for (part in applied - backup.parts) {
            part.keys.forEach { backup.values[it] = store[it] }
        }
        // Kept first, so that nothing is lost if this ends halfway.
        backup.parts += applied
        writeBackup(backup)

        dropped.forEach { giveBack(it, before, backup) }
        for (part in applied) {
            part.valuesFor(style).forEach { (key, value) -> store.put(key, value) }
        }
        backup.parts -= dropped
        writeBackup(backup)
        store.put(STYLE, style.value.toString())
    }

    /** Gives every part back what it had before the first style, except what was changed since. */
    fun undo() {
        val backup = readBackup()
        val before = current
        backup.parts.forEach { giveBack(it, before, backup) }
        store.put(BACKUP, null)
        store.put(STYLE, null)
    }

    /** A part that was changed by hand after [style] keeps the choice of the user. */
    private fun giveBack(part: StylePart, style: SystemStyle, backup: Backup) {
        if (part.valuesFor(style).all { (key, value) -> store[key] == value }) {
            part.keys.forEach { store.put(it, backup.values[it]) }
        }
        part.keys.forEach { backup.values.remove(it) }
    }

    private fun readBackup(): Backup {
        val backup = Backup()
        val text = store[BACKUP] ?: return backup
        try {
            val json = JSONObject(text)
            val names = json.getJSONArray(JSON_PARTS)
            val values = json.getJSONObject(JSON_VALUES)
            for (i in 0 until names.length()) {
                // Only what is in the table, whatever a restored file has.
                val part = StylePart.entries.firstOrNull { it.name == names.optString(i) } ?: continue
                backup.parts += part
                for (key in part.keys) {
                    val name = key.toString()
                    backup.values[key] =
                        if (!values.has(name) || values.isNull(name)) null
                        else values.getString(name)
                }
            }
        } catch (e: JSONException) {
            Log.w(TAG, "Cannot read what the parts had before", e)
        }
        return backup
    }

    private fun writeBackup(backup: Backup) {
        val values = JSONObject()
        backup.values.forEach { (key, value) -> values.put(key.toString(), value ?: JSONObject.NULL) }
        val json = JSONObject()
            .put(JSON_PARTS, JSONArray(backup.parts.map { it.name }))
            .put(JSON_VALUES, values)
        store.put(BACKUP, json.toString())
    }

    private companion object {
        const val TAG = "AeonLabSystemStyle"
        const val JSON_PARTS = "parts"
        const val JSON_VALUES = "values"
        val STYLE = SettingKey.secure(SystemStyle.SETTING)
        val BACKUP = SettingKey.secure(SystemStyle.SETTING_BACKUP)
    }
}
