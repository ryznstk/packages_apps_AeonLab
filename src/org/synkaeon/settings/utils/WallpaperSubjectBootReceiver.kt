/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.utils

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Lets the depth wallpaper follow new wallpapers again after a restart. */
class WallpaperSubjectBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            WallpaperSubjectExtractorService.startIfAuto(context, extractNow = false)
        }
    }
}
