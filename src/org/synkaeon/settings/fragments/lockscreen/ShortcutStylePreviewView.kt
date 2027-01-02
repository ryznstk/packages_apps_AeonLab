/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments.lockscreen

import android.app.WallpaperManager
import android.content.Context
import android.database.ContentObserver
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.provider.Settings
import android.util.AttributeSet
import android.view.View
import android.view.ViewOutlineProvider
import com.android.internal.graphics.ColorUtils
import com.android.settings.R

/**
 * The bottom of the lock screen with its two shortcuts, the first of which is on, over the colors
 * of the wallpaper. The sizes and colors are the ones of ShortcutStyle in SystemUI.
 */
class ShortcutStylePreviewView(context: Context, attrs: AttributeSet?) : View(context, attrs) {

    private class Look(val sizeDp: Float, val fill: Int, val hasOutline: Boolean = false)

    private val density = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val backdrop = Paint()
    private val colors = wallpaperColors()
    private val flashlight = icon(R.drawable.ic_flashlight)
    private val camera = icon(R.drawable.ic_settings_camera)
    private var style = STYLE_DEFAULT

    private val observer =
        object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) = readStyle()
        }

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        clipToOutline = true
        outlineProvider =
            object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, CORNER_DP * density)
                }
            }
    }

    private fun icon(id: Int): Drawable? = context.getDrawable(id)?.mutate()

    private fun wallpaperColors(): IntArray {
        val manager = WallpaperManager.getInstance(context)
        val colors =
            manager?.getWallpaperColors(WallpaperManager.FLAG_LOCK)
                ?: manager?.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
        val primary = colors?.primaryColor?.toArgb() ?: FALLBACK_COLOR
        val secondary = colors?.secondaryColor?.toArgb() ?: primary
        return intArrayOf(primary, ColorUtils.blendARGB(secondary, Color.BLACK, .25f))
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        context.contentResolver.registerContentObserver(
            Settings.Secure.getUriFor(SETTING), false, observer, UserHandle.USER_ALL)
        readStyle()
    }

    override fun onDetachedFromWindow() {
        context.contentResolver.unregisterContentObserver(observer)
        super.onDetachedFromWindow()
    }

    private fun readStyle() {
        style =
            Settings.Secure.getIntForUser(
                context.contentResolver, SETTING, STYLE_DEFAULT, UserHandle.USER_CURRENT)
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        backdrop.shader =
            LinearGradient(
                0f, 0f, 0f, h.toFloat(), colors[0], colors[1], Shader.TileMode.CLAMP)
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawPaint(backdrop)
        val look = LOOKS[style]
        val size = (look?.sizeDp ?: DEFAULT_SIZE_DP) * density
        val x = MARGIN_DP * density + size / 2
        drawShortcut(canvas, flashlight, x, size, look, isOn = true)
        drawShortcut(canvas, camera, width - x, size, look, isOn = false)
    }

    private fun drawShortcut(
        canvas: Canvas,
        icon: Drawable?,
        x: Float,
        size: Float,
        look: Look?,
        isOn: Boolean,
    ) {
        val y = height / 2f
        val iconColor: Int
        paint.style = Paint.Style.FILL
        if (look == null) {
            paint.color =
                context.getColor(
                    if (isOn) com.android.internal.R.color.materialColorPrimaryFixed
                    else com.android.internal.R.color.materialColorSurfaceContainerHigh)
            iconColor =
                context.getColor(
                    if (isOn) com.android.internal.R.color.materialColorOnPrimaryFixed
                    else com.android.internal.R.color.materialColorOnSurface)
        } else {
            paint.color = if (isOn) ACTIVE_FILL else look.fill
            iconColor = if (isOn) Color.BLACK else Color.WHITE
        }
        canvas.drawCircle(x, y, size / 2, paint)
        if (look?.hasOutline == true) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = OUTLINE_DP * density
            paint.color = OUTLINE_COLOR
            canvas.drawCircle(x, y, (size - paint.strokeWidth) / 2, paint)
        }
        val half = ICON_DP * density / 2
        icon?.setTint(iconColor)
        icon?.setBounds(
            (x - half).toInt(), (y - half).toInt(), (x + half).toInt(), (y + half).toInt())
        icon?.draw(canvas)
    }

    private companion object {
        const val SETTING = "lockscreen_shortcut_style"
        const val STYLE_DEFAULT = 0
        val LOOKS =
            mapOf(
                1 to Look(48f, 0x4D808080, hasOutline = true),
                2 to Look(50f, 0x4D000000),
                3 to Look(48f, Color.TRANSPARENT),
            )

        const val DEFAULT_SIZE_DP = 48f
        const val ICON_DP = 24f
        const val MARGIN_DP = 24f
        const val CORNER_DP = 28f
        const val OUTLINE_DP = .42f
        const val OUTLINE_COLOR = 0x1AFFFFFF
        const val ACTIVE_FILL = 0xE6FFFFFF.toInt()
        const val FALLBACK_COLOR = 0xFF5B6B8C.toInt()
    }
}
