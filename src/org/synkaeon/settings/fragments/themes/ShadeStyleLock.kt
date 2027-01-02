/*
 * Copyright (C) 2026 The Evolution X Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments.themes

import android.content.ContentResolver
import android.os.UserHandle
import android.provider.Settings
import androidx.preference.Preference
import com.android.settings.R

/**
 * Who draws the shade instead of the shade style, as SystemUI's ShadeColors reads it: on the blur
 * path the ColorOS shade, the ColorOS QS panel with its Shade switch on, then
 * Liquid Glass, which follows the shade blur; without blur, and otherwise, the shade style.
 */
object ShadeStyleLock {
    private const val KEY_COS_SHADE = "cos_shade"
    private const val KEY_COS_EXPERIENCE = "cos_experience"
    private const val KEY_LIQUID_GLASS = "liquid_glass"
    private const val KEY_SHADE_BLUR = "qs_blur_enabled"
    private const val QS_PANEL_STYLE_COLOROS = 2

    /**
     * Locks [pref], the shade style, while a glass look draws instead of it, and says which.
     * [blurPath] is whether the surface takes the blur path: the shade only with the shade blur
     * on, the Dynamic Island cards always.
     */
    @JvmStatic
    fun bind(pref: Preference, blurPath: Boolean) {
        val resolver = pref.context.contentResolver
        val summary =
            when {
                blurPath && isColorOSShade(resolver) -> R.string.shade_color_style_summary_coloros
                isLiquidGlass(resolver) -> R.string.shade_color_style_summary_liquid_glass
                else -> R.string.shade_color_style_summary
            }
        pref.isEnabled = summary == R.string.shade_color_style_summary
        pref.setSummary(summary)
    }

    @JvmStatic
    fun isShadeBlurOn(resolver: ContentResolver): Boolean =
        Settings.Secure.getInt(resolver, KEY_SHADE_BLUR, 1) != 0

    private fun isColorOSShade(resolver: ContentResolver): Boolean {
        if (
            Settings.System.getIntForUser(
                resolver,
                Settings.System.QS_PANEL_STYLE,
                0,
                UserHandle.USER_CURRENT,
            ) != QS_PANEL_STYLE_COLOROS
        ) {
            return false
        }
        return isCosShadeOn(resolver)
    }

    /** Whether SystemUI draws the ColorOS shade, which follows the master switch until it is set. */
    @JvmStatic
    fun isCosShadeOn(resolver: ContentResolver): Boolean {
        fun secure(key: String, default: Int) =
            Settings.Secure.getIntForUser(resolver, key, default, UserHandle.USER_CURRENT)
        return secure(KEY_COS_SHADE, secure(KEY_COS_EXPERIENCE, 0)) == 1
    }

    // Liquid Glass is off without the shade blur, whatever surface asks.
    private fun isLiquidGlass(resolver: ContentResolver): Boolean =
        isShadeBlurOn(resolver) &&
            Settings.Secure.getIntForUser(resolver, KEY_LIQUID_GLASS, 0, UserHandle.USER_CURRENT) !=
                0
}
