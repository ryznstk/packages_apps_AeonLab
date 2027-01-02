/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments.lockscreen.editor

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Environment
import android.os.Process
import android.util.Log
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.synkaeon.settings.preferences.LockClockFonts
import org.synkaeon.settings.utils.SettingStore
import org.synkaeon.settings.utils.SettingValues
import org.synkaeon.settings.utils.WallpaperSubjectExtractorService

/** The lock screen of this phone and user. Nothing here is for the main thread. */
class LookPhone(private val context: Context, private val store: SettingStore) : LookDevice {
    private val wallpapers = LookWallpapers(context)

    /** One font counts for the whole phone, so only the main user changes it with a look. */
    val canChangeFont: Boolean = Process.myUserHandle().isSystem

    /**
     * The lock screen as it is now.
     *
     * @param dir gets a copy of the wallpaper
     * @throws IOException if the wallpaper cannot be read
     */
    fun read(kind: Look.Kind, name: String, dir: File) = Look(
        id = "",
        kind = kind,
        name = name,
        createdAt = System.currentTimeMillis(),
        values = SettingValues.read(store, LookPart.allKeys(context)),
        font = font(),
        wallpaper = wallpapers.read(File(dir, "current")),
        pictures = LookPicture.entries.associateWith(::pictureOf),
    )

    /** The file that the setting of [picture] names, or null if there is none. */
    fun pictureOf(picture: LookPicture): File? =
        store[picture.setting]?.takeIf { it.isNotEmpty() }?.let(::File)?.takeIf { it.isFile }

    override fun wallpaperId() = wallpapers.id()

    override fun shows(wallpaper: LookWallpaper) = wallpapers.shows(wallpaper)

    override fun setWallpaper(wallpaper: LookWallpaper) = wallpapers.set(wallpaper)

    override fun font(): String? = if (canChangeFont) LockClockFonts.applied(context) else null

    override fun setFont(font: String) {
        val current = font() ?: return
        if (font !in LockClockFonts.packages(context)) return
        LockClockFonts.apply(context, current, font)
    }

    /** SystemUI cannot read the files of a look, so the one in use lies where it always did. */
    override fun install(picture: LookPicture, file: File): String? {
        val dir = folderOf(picture)
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
        val end = file.extension.ifEmpty { "png" }
        val copy = File(dir, "${picture.prefix}_$stamp.$end")
        return try {
            if (!dir.isDirectory && !dir.mkdirs()) throw IOException("Cannot create $dir")
            file.copyTo(copy).absolutePath
        } catch (e: IOException) {
            Log.w(TAG, "Cannot copy the picture", e)
            copy.delete()
            null
        }
    }

    override fun removeOthers(picture: LookPicture, path: String) {
        val keep = File(path)
        folderOf(picture).listFiles { file -> file.name.startsWith(picture.prefix) && file != keep }
            ?.forEach { it.delete() }
    }

    /** Lets the subject be cut out of the wallpaper if the depth effect has none. */
    fun cutOutIfMissing() {
        val isOn = store[EditorOptions.DEPTH_ENABLED].let { it != null && it != "0" }
        val isMissing = isOn && pictureOf(LookPicture.SUBJECT) == null
        WallpaperSubjectExtractorService.startIfAuto(context, extractNow = isMissing)
        if (!isMissing || !canCutOut()) return
        try {
            context.startService(
                Intent(context, WallpaperSubjectExtractorService::class.java)
                    .setAction(WallpaperSubjectExtractorService.ACTION_EXTRACT_NOW))
        } catch (e: IllegalStateException) {
            Log.w(TAG, "Cannot cut out the subject", e)
        }
    }

    /** The page of the depth wallpaper asks for the same permission. */
    fun canCutOut() =
        context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
            PackageManager.PERMISSION_GRANTED

    private fun folderOf(picture: LookPicture) =
        File(Environment.getExternalStorageDirectory(), "Synkaeon/${picture.folder}")

    private companion object {
        const val TAG = "LookPhone"
    }
}
