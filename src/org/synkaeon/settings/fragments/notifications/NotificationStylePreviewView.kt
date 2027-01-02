/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments.notifications

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import android.view.ViewOutlineProvider

import com.android.settings.R

/**
 * A heads-up, two notifications and a toast, each in its own style. The sizes and fills are those
 * of NotificationCardStyle and ToastLook in SystemUI, keep them in step. They are drawn in dp on an
 * area of 320 by 200, scaled to the view.
 */
class NotificationStylePreviewView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val rect = RectF()
    private val night = resources.configuration.isNightModeActive
    private val stockCard =
        context.getColor(com.android.internal.R.color.materialColorSurfaceContainerHigh)
    private val stockText = context.getColor(com.android.internal.R.color.materialColorOnSurface)
    private val accent = context.getColor(com.android.internal.R.color.materialColorPrimary)
    private var backdrop: Shader? = null

    private var cards = STOCK
    private var headsUp = STOCK
    private var toast = STOCK

    init {
        val radius = resources.getDimension(R.dimen.preview_card_corner_radius)
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, radius)
            }
        }
        clipToOutline = true
        // The rows below name what is picked.
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    /** Shows the styles, in the values of the settings. */
    fun setStyles(cards: Int, headsUp: Int, toast: Int) {
        if (this.cards == cards && this.headsUp == headsUp && this.toast == toast) return
        this.cards = cards
        this.headsUp = headsUp
        this.toast = toast
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val colors = if (night) NIGHT_BACKDROP else DAY_BACKDROP
        backdrop = LinearGradient(0f, 0f, w * .6f, h.toFloat(), colors, null, Shader.TileMode.CLAMP)
    }

    override fun onDraw(canvas: Canvas) {
        paint.color = OPAQUE
        paint.shader = backdrop
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        paint.shader = null

        val scale = minOf(width / AREA_WIDTH, height / AREA_HEIGHT)
        canvas.save()
        if (layoutDirection == LAYOUT_DIRECTION_RTL) canvas.scale(-1f, 1f, width / 2f, 0f)
        canvas.translate((width - AREA_WIDTH * scale) / 2f, (height - AREA_HEIGHT * scale) / 2f)
        canvas.scale(scale, scale)
        drawHeadsUp(canvas)
        drawCards(canvas)
        drawToast(canvas)
        canvas.restore()
    }

    private fun drawHeadsUp(canvas: Canvas) {
        val corner = when (headsUp) {
            COLOR_OS -> 16f
            ONE_UI -> 36f
            HYPER_OS -> 24f
            else -> 28f
        }
        val fill = when (headsUp) {
            COLOR_OS -> pick(0xCCFFFFFF, 0xCC333333)
            ONE_UI -> pick(0xA6FCFCFF, 0xA6262628)
            HYPER_OS -> pick(0xF3FAFAFA, 0xF7171717)
            else -> stockCard
        }
        drawCard(canvas, 10f, 48f, corner, corner, fill, headsUp, 110f)
    }

    private fun drawCards(canvas: Canvas) {
        val corner = when (cards) {
            COLOR_OS -> 16f
            ONE_UI -> 36f
            HYPER_OS -> 24f
            else -> 28f
        }
        val fill = when (cards) {
            COLOR_OS -> pick(0xCCFFFFFF, 0xCC333333)
            ONE_UI -> pick(0x8CFFFFFF, 0x4D000000)
            HYPER_OS -> pick(0xF3FAFAFA, 0xF7171717)
            else -> stockCard
        }
        val isStock = cards == STOCK
        val gap = if (isStock) 2f else 8f
        // The stock cards are one block, with small corners between them.
        val inner = if (isStock) 4f else corner
        drawCard(canvas, 72f, 40f, corner, inner, fill, cards, 90f)
        drawCard(canvas, 72f + 40f + gap, 40f, inner, corner, fill, cards, 130f)
    }

    private fun drawCard(
        canvas: Canvas, top: Float, height: Float, topCorner: Float, bottomCorner: Float,
        fill: Int, style: Int, textWidth: Float,
    ) {
        rect.set(MARGIN, top, AREA_WIDTH - MARGIN, top + height)
        val limit = height / 2f
        val t = minOf(topCorner, limit)
        val b = minOf(bottomCorner, limit)
        path.rewind()
        path.addRoundRect(rect, floatArrayOf(t, t, t, t, b, b, b, b), Path.Direction.CW)
        paint.color = fill
        canvas.drawPath(path, paint)

        val middle = top + height / 2f
        val icon = when (style) {
            COLOR_OS -> 9f
            ONE_UI -> 12f
            HYPER_OS -> 10.5f
            else -> 11f
        }
        paint.color = accent
        canvas.drawCircle(MARGIN + 25f, middle, icon, paint)
        drawLine(canvas, MARGIN + 46f, middle - 9f, textWidth * .6f, 6f, text(style), 230)
        drawLine(canvas, MARGIN + 46f, middle + 3f, textWidth, 5f, text(style), 120)
    }

    private fun drawToast(canvas: Canvas) {
        val fill = when (toast) {
            COLOR_OS -> pick(0xFFFFFFFF, 0xFF333333)
            ONE_UI -> ONE_UI_TOAST
            HYPER_OS -> pick(0xFFFAFAFA, 0xFF1C1C1F)
            else -> stockCard
        }
        val corner = when (toast) {
            HYPER_OS -> 10f
            else -> 15f
        }
        // The one of HyperOS stays further away from the edge.
        val top = if (toast == HYPER_OS) AREA_HEIGHT - 36f else AREA_HEIGHT - 31f
        rect.set(AREA_WIDTH / 2f - 58f, top, AREA_WIDTH / 2f + 58f, top + 27f)
        paint.color = fill
        canvas.drawRoundRect(rect, minOf(corner, 13.5f), minOf(corner, 13.5f), paint)
        paint.color = accent
        canvas.drawCircle(rect.left + 17f, rect.centerY(), if (toast == COLOR_OS) 6f else 7f, paint)
        // The one of One UI is dark in both themes.
        val color = if (toast == ONE_UI) LIGHT_TEXT else text(toast)
        drawLine(canvas, rect.left + 31f, rect.centerY() - 2.5f, 68f, 5f, color, 200)
    }

    private fun drawLine(
        canvas: Canvas, left: Float, top: Float, width: Float, height: Float, color: Int,
        alpha: Int,
    ) {
        paint.color = color
        paint.alpha = alpha
        canvas.drawRoundRect(left, top, left + width, top + height, height / 2f, height / 2f, paint)
        paint.alpha = 255
    }

    private fun text(style: Int): Int =
        if (style == STOCK) stockText else if (night) LIGHT_TEXT else DARK_TEXT

    private fun pick(light: Long, dark: Long): Int = (if (night) dark else light).toInt()

    companion object {
        // The values of SystemStyle in SystemUI
        const val STOCK = 0
        const val COLOR_OS = 2
        const val ONE_UI = 7
        const val HYPER_OS = 8

        private const val AREA_WIDTH = 320f
        private const val AREA_HEIGHT = 200f
        private const val MARGIN = 14f
        private const val OPAQUE = 0xFF000000.toInt()
        private const val DARK_TEXT = 0xFF17181B.toInt()
        private const val LIGHT_TEXT = 0xFFF5F5F8.toInt()
        private const val ONE_UI_TOAST = 0xE647474A.toInt()
        private val DAY_BACKDROP =
            intArrayOf(0xFFE7B899.toInt(), 0xFF8FA9B0.toInt(), 0xFF587A86.toInt())
        private val NIGHT_BACKDROP =
            intArrayOf(0xFF4A3540.toInt(), 0xFF1C2A3A.toInt(), 0xFF101820.toInt())
    }
}
