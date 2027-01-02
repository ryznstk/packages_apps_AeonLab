/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments.lockscreen.editor

import java.io.File
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import org.synkaeon.settings.utils.SettingKey
import org.synkaeon.settings.utils.SettingStore

/** What a look changes beside the settings. */
interface LookDevice {
    /** The ID of the wallpaper that the lock screen shows. */
    fun wallpaperId(): Int

    /** Whether the lock screen shows [wallpaper] already. */
    fun shows(wallpaper: LookWallpaper): Boolean

    /** Returns false if the wallpaper could not be set. */
    fun setWallpaper(wallpaper: LookWallpaper): Boolean

    fun font(): String?

    fun setFont(font: String)

    /** Copies [file] to where SystemUI reads it. Returns the path for the setting, or null. */
    fun install(picture: LookPicture, file: File): String?

    /** Removes the older copies once the setting names the one at [path]. */
    fun removeOthers(picture: LookPicture, path: String)
}

/** Applies looks in the order that SystemUI needs. */
class LookApplier(private val store: SettingStore, private val device: LookDevice) {

    enum class Result {
        DONE,
        /** Some parts could not be stored, the others are. */
        PARTLY,
        /** The wallpaper could not be set, and nothing else was changed. */
        NO_WALLPAPER,
    }

    suspend fun apply(look: Look): Result {
        look.wallpaper?.takeUnless(device::shows)?.let { wallpaper ->
            val old = device.wallpaperId()
            if (!device.setWallpaper(wallpaper) || !waitForOther(old)) return Result.NO_WALLPAPER
        }

        var failed = 0
        // SystemUI ties the subject to the wallpaper of this moment, and removes an older one
        for ((picture, file) in look.pictures) {
            val path = file?.let { device.install(picture, it) }
            if (file != null && path == null || !store.put(picture.setting, path)) {
                failed++
            } else if (path != null) {
                device.removeOthers(picture, path)
            }
        }

        look.font?.takeIf { it != device.font() }?.let(device::setFont)
        for ((key, value) in inOrder(look.values)) {
            if (store[key] != value && !store.put(key, value)) failed++
        }
        return if (failed == 0) Result.DONE else Result.PARTLY
    }

    private suspend fun waitForOther(old: Int): Boolean =
        withTimeoutOrNull(WAIT_MS) {
            while (device.wallpaperId() == old) delay(STEP_MS)
            true
        } ?: false

    companion object {
        private const val WAIT_MS = 5000L
        private const val STEP_MS = 50L

        /**
         * The style of the clock comes last, so SystemUI builds the clock only once. A clock of
         * Google is left out if the look has one of ours: storing it would turn ours off.
         */
        internal fun inOrder(values: Map<SettingKey, String?>): List<Pair<SettingKey, String?>> {
            val style = EditorOptions.CLOCK_STYLE
            val hasOurClock = values[style].let { it != null && it != "0" }
            val others = values.filterKeys {
                it != style && !(hasOurClock && it == EditorOptions.CLOCK_FACE)
            }
            return others.toList() +
                (if (style in values) listOf(style to values[style]) else emptyList())
        }
    }
}
