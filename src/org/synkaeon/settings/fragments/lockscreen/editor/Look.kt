/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments.lockscreen.editor

import android.graphics.Rect
import java.io.File
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.synkaeon.settings.utils.SettingKey
import org.synkaeon.settings.utils.SettingValues

/** A picture that a setting names by its path, and that SystemUI reads from there. */
enum class LookPicture(
    val setting: SettingKey,
    val id: String,
    val folder: String,
    val prefix: String,
) {
    /** What stands in front of the clock. SystemUI ties it to the wallpaper of that moment. */
    SUBJECT(
        SettingKey.system("depth_wallpaper_subject_image_uri"),
        "subject", "depthwallpaper", "DEPTH_WALLPAPER_SUBJECT",
    ),
    AOD_IMAGE(
        SettingKey.system("custom_aod_image_uri"),
        "aod_image", "lockscreen_aod_image", "LOCKSCREEN_CUSTOM_AOD_IMAGE",
    ),
}

/** A live wallpaper, with what its service needs to show the same one again. */
data class LiveWallpaper(
    val component: String,
    val id: String? = null,
    /** A PersistableBundle in Base64. */
    val content: String? = null,
)

/**
 * A wallpaper for the lock screen: a picture, or the [live] one.
 *
 * @param crops the part of the picture to show, by the orientation that WallpaperManager gives it
 * @param sourceId the ID that it had in the system when it was read, or 0
 * @param isShared whether it was the one of the home screen then
 */
data class LookWallpaper(
    val image: File? = null,
    val crops: Map<Int, Rect> = emptyMap(),
    val live: LiveWallpaper? = null,
    val sourceId: Int = 0,
    val isShared: Boolean = false,
)

/**
 * A lock screen that can be applied. What it does not have stays as it is: a setting that is not in
 * [values], a null [font] or [wallpaper], and a picture that is not in [pictures]. A value of null
 * means that the setting gets none, so the default applies.
 */
data class Look(
    val id: String,
    val kind: Kind,
    val name: String,
    val createdAt: Long,
    val values: Map<SettingKey, String?>,
    val font: String? = null,
    val wallpaper: LookWallpaper? = null,
    val pictures: Map<LookPicture, File?> = emptyMap(),
) {
    enum class Kind { TEMPLATE, BEFORE, SAVED }

    /** The description that lies next to the files of the look. */
    fun toJson() = JSONObject().apply {
        put("format", FORMAT)
        put("version", VERSION)
        put("kind", kind.name)
        put("name", name)
        put("created_at", createdAt)
        put("settings", SettingValues.toJson(values))
        putOpt("font", font)
        putOpt("wallpaper", wallpaper?.let(::wallpaperToJson))
        val files = JSONObject()
        for ((picture, file) in pictures) files.put(picture.id, file?.name ?: JSONObject.NULL)
        put("pictures", files)
    }

    companion object {
        const val FORMAT = "aeonlab_lock_screen_look"
        const val VERSION = 1

        /** The look in the folder [dir], with the settings that are [allowed]. Null if broken. */
        fun fromJson(json: JSONObject, dir: File, allowed: Set<SettingKey>): Look? {
            if (json.optString("format") != FORMAT || json.optInt("version") !in 1..VERSION) {
                return null
            }
            return try {
                val files = json.getJSONObject("pictures")
                Look(
                    id = dir.name,
                    kind = Kind.valueOf(json.getString("kind")),
                    name = json.getString("name"),
                    createdAt = json.getLong("created_at"),
                    values = SettingValues.fromJson(json.getJSONObject("settings"), allowed),
                    font = json.optString("font").ifEmpty { null },
                    wallpaper = json.optJSONObject("wallpaper")?.let { wallpaperFromJson(it, dir) },
                    pictures = LookPicture.entries.filter { files.has(it.id) }.associateWith {
                        if (files.isNull(it.id)) null else fileIn(dir, files.getString(it.id))
                    },
                )
            } catch (e: JSONException) {
                null
            } catch (e: IllegalArgumentException) {
                null
            }
        }

        private fun wallpaperToJson(wallpaper: LookWallpaper) = JSONObject().apply {
            putOpt("image", wallpaper.image?.name)
            put("source_id", wallpaper.sourceId)
            put("shared", wallpaper.isShared)
            val crops = JSONObject()
            for ((orientation, rect) in wallpaper.crops) {
                crops.put(orientation.toString(),
                    JSONArray(listOf(rect.left, rect.top, rect.right, rect.bottom)))
            }
            put("crops", crops)
            wallpaper.live?.let {
                put("live", JSONObject().apply {
                    put("component", it.component)
                    putOpt("id", it.id)
                    putOpt("content", it.content)
                })
            }
        }

        private fun wallpaperFromJson(json: JSONObject, dir: File): LookWallpaper {
            val crops = json.getJSONObject("crops")
            return LookWallpaper(
                image = json.optString("image").ifEmpty { null }?.let { fileIn(dir, it) },
                crops = crops.keys().asSequence().associate { orientation ->
                    val edges = crops.getJSONArray(orientation)
                    orientation.toInt() to
                        Rect(edges.getInt(0), edges.getInt(1), edges.getInt(2), edges.getInt(3))
                },
                live = json.optJSONObject("live")?.let {
                    LiveWallpaper(
                        it.getString("component"),
                        it.optString("id").ifEmpty { null },
                        it.optString("content").ifEmpty { null },
                    )
                },
                sourceId = json.getInt("source_id"),
                isShared = json.getBoolean("shared"),
            )
        }

        private fun fileIn(dir: File, name: String): File {
            require(File(name).name == name) { "Not a file name: $name" }
            return File(dir, name)
        }
    }
}
