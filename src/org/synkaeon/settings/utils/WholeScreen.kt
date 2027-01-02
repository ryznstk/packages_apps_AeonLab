/*
 * SPDX-FileCopyrightText: Evolution X
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.utils

import android.content.Context
import android.content.res.Configuration
import android.view.ContextThemeWrapper
import android.view.WindowManager
import com.android.settings.R
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Picks resources for the whole screen. A page has only a part of it in the two pane layout or in
 * split screen, so on a tablet its own context can miss the -sw600dp resources, and a picture of
 * the device has to follow the device and not the pane.
 */
object WholeScreen {
    private const val LARGE_SCREEN_DP = 600

    /** [context] itself, or on a large screen one that picks the -sw600dp resources. */
    @JvmStatic
    fun wrap(context: Context): Context {
        val config = context.resources.configuration
        if (config.smallestScreenWidthDp >= LARGE_SCREEN_DP) return context
        val bounds = context.getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds
        val density = config.densityDpi / 160f
        val shortSideDp = (min(bounds.width(), bounds.height()) / density).roundToInt()
        if (shortSideDp < LARGE_SCREEN_DP) return context
        return ContextThemeWrapper(context, R.style.WholeScreenOverlay).apply {
            applyOverrideConfiguration(Configuration().apply { smallestScreenWidthDp = shortSideDp })
        }
    }

    /** Whether the pictures of the device show a tablet. */
    @JvmStatic
    fun isLarge(context: Context): Boolean =
        wrap(context).resources.getBoolean(R.bool.device_pictures_large_screen)

    /** The long side of the screen in pixels. */
    @JvmStatic
    fun longSide(context: Context): Int =
        context.getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds.let {
            max(it.width(), it.height())
        }
}
