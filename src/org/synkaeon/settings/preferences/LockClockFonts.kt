/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.preferences

import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.Typeface
import android.util.Log
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.android.internal.util.synkaeon.ThemeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The fonts for the clock of the lock screen. Each is an overlay of the main user, so one font
 * counts for all users of the phone.
 */
object LockClockFonts {
    /** Stands for the font without an overlay. */
    const val DEFAULT = "android"

    private const val TAG = "LockClockFonts"
    private const val CATEGORY = "android.theme.customization.lockscreen_clock_font"

    /** The packages to choose from, with [DEFAULT] first. */
    fun packages(context: Context): List<String> =
        ThemeUtils.getInstance(context).getOverlayPackagesForCategory(CATEGORY, DEFAULT)

    fun applied(context: Context): String =
        ThemeUtils.getInstance(context).getOverlayInfos(CATEGORY)
            .firstOrNull { it.isEnabled }?.packageName ?: DEFAULT

    /** Takes a moment, so not on the main thread. */
    fun apply(context: Context, old: String, new: String) {
        val themeUtils = ThemeUtils.getInstance(context)
        themeUtils.setOverlayEnabled(CATEGORY, old, old)
        themeUtils.setOverlayEnabled(CATEGORY, new, DEFAULT)
    }

    fun label(context: Context, pkg: String): String {
        if (pkg == DEFAULT) return "Default"
        return try {
            val pm = context.packageManager
            pm.getApplicationInfo(pkg, 0).loadLabel(pm).toString()
        } catch (e: PackageManager.NameNotFoundException) {
            pkg
        }
    }

    /** A row of the picker with [time] in the font. */
    fun pickerOption(context: Context, pkg: String, time: String) =
        PickerOption(label = label(context, pkg)) {
            // Loaded when the row scrolls into view, not for the whole list up front, and off
            // the main thread because a typeface means opening the overlay's resources.
            val family by produceState<FontFamily?>(initialValue = null, pkg) {
                value = withContext(Dispatchers.IO) {
                    typeface(context, pkg)?.let { FontFamily(it) }
                }
            }
            Text(
                text = time,
                style = MaterialTheme.typography.titleMedium,
                fontFamily = family,
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier.width(84.dp).padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }

    private fun typeface(context: Context, pkg: String): Typeface? {
        return try {
            val res =
                if (pkg == DEFAULT) Resources.getSystem()
                else context.packageManager.getResourcesForApplication(pkg)
            val id = res.getIdentifier("config_clockFontFamily", "string", pkg)
            if (id == 0) return null
            Typeface.create(res.getString(id), Typeface.NORMAL)
        } catch (e: Exception) {
            Log.e(TAG, "Typeface load failed for pkg: $pkg", e)
            null
        }
    }
}
