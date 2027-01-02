/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.preferences

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.util.Log
import android.widget.Toast
import androidx.preference.Preference
import androidx.preference.PreferenceManager
import com.android.settings.R
import java.util.concurrent.Executors

class LockClockFontsPreference @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = androidx.preference.R.attr.preferenceStyle
) : Preference(context, attrs, defStyleAttr) {

    private var dialog: ComposeDialogHandle? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    private val pkgs: List<String> = LockClockFonts.packages(context)

    override fun onAttachedToHierarchy(preferenceManager: PreferenceManager) {
        super.onAttachedToHierarchy(preferenceManager)
        updateSummary()
    }

    override fun onDetached() {
        dialog?.dismiss()
        dialog = null
        super.onDetached()
    }

    override fun onClick() {
        val ctx = context
        dialog?.dismiss()

        val current = getAppliedPkg()
        val time = pickerClockText(ctx)
        val options = pkgs.map { LockClockFonts.pickerOption(ctx, it, time) }

        dialog = ctx.showPickerDialog(
            title = title,
            options = options,
            selectedIndex = pkgs.indexOf(current).coerceAtLeast(0),
            onClosed = { dialog = null },
        ) { index ->
            val pkg = pkgs[index]
            if (pkg == current) return@showPickerDialog false
            applyFont(ctx, old = current, pkg = pkg)
            true
        }
    }

    private fun applyFont(ctx: Context, old: String, pkg: String) {
        applyOverlayInBackground(
            old, pkg,
            onFailed = {
                updateSummary()
                Toast.makeText(ctx, R.string.toast_failed_apply_font, Toast.LENGTH_SHORT).show()
            },
            onDone = { updateSummary() }
        )
    }

    private fun applyOverlayInBackground(
        oldPkg: String,
        newPkg: String,
        onFailed: () -> Unit,
        onDone: () -> Unit
    ) {
        overlayExecutor.execute {
            try {
                LockClockFonts.apply(context, oldPkg, newPkg)
                mainHandler.post { onDone() }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to apply lock clock font overlay", e)
                mainHandler.post { onFailed() }
            }
        }
    }

    private fun getAppliedPkg(): String = LockClockFonts.applied(context)

    private fun updateSummary() {
        summary = LockClockFonts.label(context, getAppliedPkg())
    }

    companion object {
        private const val TAG = "LockClockFontsPreference"

        private val overlayExecutor = Executors.newSingleThreadExecutor()
    }
}
