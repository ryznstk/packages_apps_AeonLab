/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments.lockscreen.editor

import android.app.WallpaperInfo
import android.app.WallpaperManager
import android.app.WallpaperManager.FLAG_LOCK
import android.app.WallpaperManager.FLAG_SYSTEM
import android.app.wallpaper.WallpaperDescription
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Rect
import android.os.ParcelFileDescriptor
import android.os.PersistableBundle
import android.service.wallpaper.WallpaperService
import android.util.Base64
import android.util.Log
import android.util.SparseArray
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException

/** Reads and sets the wallpaper of the lock screen. Nothing here is for the main thread. */
class LookWallpapers(private val context: Context) {
    private val manager = WallpaperManager.getInstance(context)

    private val hasOwn: Boolean
        get() = manager.getWallpaperId(FLAG_LOCK) > 0

    /** The wallpaper that the lock screen shows, which is the one of the home screen without its own. */
    private val shown: Int
        get() = if (hasOwn) FLAG_LOCK else FLAG_SYSTEM

    fun id(): Int = manager.getWallpaperId(shown)

    fun shows(wallpaper: LookWallpaper) =
        wallpaper.sourceId > 0 && wallpaper.sourceId == id() && wallpaper.isShared == !hasOwn

    /** The wallpaper of now, with a copy of its picture as [copy]. */
    fun read(copy: File): LookWallpaper {
        val which = shown
        val live = manager.getWallpaperInfo(which)?.let { info ->
            val description = manager.getWallpaperInstance(which)?.description
            LiveWallpaper(
                info.component.flattenToString(),
                description?.id,
                description?.content?.takeUnless { it.isEmpty }?.let(::encode),
            )
        }
        val crops = HashMap<Int, Rect>()
        if (live == null) {
            val original = manager.getWallpaperFile(which, /* getCropped= */ false)
            if (original != null) {
                val ofOrientations = manager.getBitmapCrops(which)
                for (i in 0 until ofOrientations.size()) {
                    crops[ofOrientations.keyAt(i)] = ofOrientations.valueAt(i)
                }
            }
            val input = (original ?: manager.getWallpaperFile(which))
                ?.let { ParcelFileDescriptor.AutoCloseInputStream(it) }
                ?: WallpaperManager.openDefaultWallpaper(context, which)
                ?: throw IOException("The wallpaper cannot be read")
            input.use { copy.outputStream().use(it::copyTo) }
        }
        return LookWallpaper(
            image = copy.takeIf { live == null },
            crops = crops,
            live = live,
            sourceId = manager.getWallpaperId(which),
            isShared = which == FLAG_SYSTEM,
        )
    }

    fun set(wallpaper: LookWallpaper): Boolean =
        try {
            val live = wallpaper.live
            val image = wallpaper.image
            when {
                // Back to the one of the home screen, if that is still the same
                wallpaper.isShared && wallpaper.sourceId == manager.getWallpaperId(FLAG_SYSTEM) -> {
                    manager.clearWallpaper(FLAG_LOCK, context.userId)
                    true
                }
                live != null -> {
                    val component = ComponentName.unflattenFromString(live.component)
                    component != null && infoOf(component) != null &&
                        manager.setWallpaperComponentWithDescription(
                            describe(component, live), FLAG_LOCK)
                }
                image != null -> {
                    val crops = SparseArray<Rect>()
                    for ((orientation, rect) in wallpaper.crops) crops.put(orientation, rect)
                    image.inputStream().use {
                        manager.setStreamWithCrops(it, crops, /* allowBackup= */ true, FLAG_LOCK)
                    } > 0
                }
                else -> false
            }
        } catch (e: IOException) {
            Log.w(TAG, "Cannot set the wallpaper", e)
            false
        } catch (e: RuntimeException) {
            // The service passes on what it dislikes about a picture or a live wallpaper
            Log.w(TAG, "Cannot set the wallpaper", e)
            false
        }

    /** The live wallpaper [component], or null if its app is gone. */
    fun infoOf(component: ComponentName): WallpaperInfo? =
        context.packageManager
            .queryIntentServices(
                Intent(WallpaperService.SERVICE_INTERFACE).setComponent(component),
                PackageManager.GET_META_DATA)
            .firstOrNull()
            ?.let {
                try {
                    WallpaperInfo(context, it)
                } catch (e: Exception) {
                    Log.w(TAG, "Not a live wallpaper: $component", e)
                    null
                }
            }

    private fun describe(component: ComponentName, live: LiveWallpaper): WallpaperDescription {
        val builder = WallpaperDescription.Builder().setComponent(component).setId(live.id)
        live.content?.let(::decode)?.let(builder::setContent)
        return builder.build()
    }

    private fun encode(content: PersistableBundle): String? =
        try {
            val out = ByteArrayOutputStream()
            content.writeToStream(out)
            Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        } catch (e: IOException) {
            Log.w(TAG, "Cannot keep the content of the live wallpaper", e)
            null
        }

    private fun decode(content: String): PersistableBundle? =
        try {
            PersistableBundle.readFromStream(
                ByteArrayInputStream(Base64.decode(content, Base64.NO_WRAP)))
        } catch (e: IOException) {
            Log.w(TAG, "Cannot read the content of the live wallpaper", e)
            null
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "Cannot read the content of the live wallpaper", e)
            null
        }

    private companion object {
        const val TAG = "LookWallpapers"
    }
}
