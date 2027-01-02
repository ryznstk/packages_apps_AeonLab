/*
 * SPDX-FileCopyrightText: Evolution X
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments.lockscreen

import android.content.Context
import android.graphics.Outline
import android.util.AttributeSet
import android.util.Size
import android.view.View
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.widget.FrameLayout
import com.android.settings.R
import kotlin.math.max
import kotlin.math.min
import org.synkaeon.settings.utils.WholeScreen

/**
 * A picture of the device around the screen in its only child, in the ratio of the real screen: a
 * phone stands, a tablet lies on its side.
 */
class LockScreenPictureView(context: Context, attrs: AttributeSet?) : FrameLayout(context, attrs) {

    private val screen = screenSize(context)
    private val maxHeight = resources.getDimensionPixelSize(R.dimen.lock_screen_picture_height)
    private val bezel = resources.getDimensionPixelSize(R.dimen.phone_preview_shell_stroke_width)
    private val screenRadius =
        resources.getDimension(R.dimen.phone_preview_shell_corner_radius) - bezel

    init {
        setBackgroundResource(R.drawable.phone_preview_shell_background)
        setPadding(bezel, bezel, bezel, bezel)
    }

    override fun onViewAdded(child: View) {
        super.onViewAdded(child)
        child.clipToOutline = true
        child.outlineProvider =
            object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, screenRadius)
                }
            }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val frame = bezel * 2
        val ratio = screen.width / screen.height.toFloat()
        var width = ((maxHeight - frame) * ratio).toInt()
        if (MeasureSpec.getMode(widthMeasureSpec) != MeasureSpec.UNSPECIFIED) {
            width = min(width, MeasureSpec.getSize(widthMeasureSpec) - frame)
        }
        width = max(width, 0)
        super.onMeasure(
            MeasureSpec.makeMeasureSpec(width + frame, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec((width / ratio).toInt() + frame, MeasureSpec.EXACTLY),
        )
    }

    companion object {
        /** The size of the real screen, upright on a phone and on its side on a tablet. */
        fun screenSize(context: Context): Size {
            val bounds =
                context.getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds
            val short = min(bounds.width(), bounds.height())
            val long = max(bounds.width(), bounds.height())
            return if (WholeScreen.isLarge(context)) Size(long, short) else Size(short, long)
        }
    }
}
