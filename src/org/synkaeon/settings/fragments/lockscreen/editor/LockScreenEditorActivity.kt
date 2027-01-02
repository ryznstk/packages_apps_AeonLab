/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments.lockscreen.editor

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.annotation.StringRes
import androidx.fragment.app.Fragment
import com.android.internal.logging.nano.MetricsProto.MetricsEvent
import com.android.settings.R
import com.android.settings.core.SubSettingLauncher
import org.synkaeon.settings.fragments.miscellaneous.ExpressiveTheme

/**
 * One screen for all of the lock screen. Nothing changes until "Apply". It is not exported: Aeon Lab
 * opens it, and SystemUI from the menu that a long press on the lock screen shows.
 */
class LockScreenEditorActivity : ComponentActivity() {
    private val viewModel: EditorViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ExpressiveTheme {
                EditorScreen(
                    viewModel = viewModel,
                    onClose = ::finish,
                    onOpenPage = ::openPage,
                    onOpenPicker = ::openWallpaperPicker,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refresh()
    }

    private fun openPage(page: Class<out Fragment>, @StringRes title: Int) {
        SubSettingLauncher(this)
            .setDestination(page.name)
            .setTitleRes(title)
            .setSourceMetricsCategory(MetricsEvent.AEONLAB)
            .launch()
    }

    private fun openWallpaperPicker() {
        val intent = Intent(Intent.ACTION_SET_WALLPAPER)
            .setPackage(getString(R.string.config_wallpaper_picker_package))
        if (intent.resolveActivity(packageManager) == null) intent.setPackage(null)
        try {
            startActivity(intent)
        } catch (e: RuntimeException) {
            Log.w(TAG, "No wallpaper picker", e)
        }
    }

    private companion object {
        const val TAG = "LockScreenEditor"
    }
}
