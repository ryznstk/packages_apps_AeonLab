/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.Drawable
import androidx.annotation.ColorInt
import androidx.core.graphics.ColorUtils
import com.android.settingslib.look.R as LookR
import com.android.settingslib.look.SettingsLook
import com.android.settingslib.widget.theme.R as ThemeR

/**
 * The container of a tile, chip or button. Its corners move on a spring between a resting, a
 * selected and a pressed radius, and its colour follows the selection. A radius larger than half
 * the height gives a pill.
 */
internal class ExpressiveContainerDrawable(
    @ColorInt private val restColor: Int,
    @ColorInt private val selectedColor: Int,
    private val restRadius: Float,
    private val selectedRadius: Float,
    private val pressedRadius: Float,
    private val restRadiusEnd: Float = restRadius,
) : Drawable() {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val path = Path()
    private val radii = FloatArray(8)
    private val radius = SpringValue(restRadius) { invalidateSelf() }
    private val radiusEnd = SpringValue(restRadiusEnd) { invalidateSelf() }
    private val selection = SpringValue(0f, dampingRatio = 1f) { invalidateSelf() }
    private var enabled = true
    private var stateKnown = false

    override fun draw(canvas: Canvas) {
        rect.set(bounds)
        val fraction = selection.value.coerceIn(0f, 1f)
        val color = ColorUtils.blendARGB(restColor, selectedColor, fraction)
        paint.color = if (enabled) color else ColorUtils.setAlphaComponent(color, DISABLED_ALPHA)
        val max = minOf(rect.width(), rect.height()) / 2f
        val start = radius.value.coerceIn(0f, max)
        val end = radiusEnd.value.coerceIn(0f, max)
        val rtl = layoutDirection == android.util.LayoutDirection.RTL
        val left = if (rtl) end else start
        val right = if (rtl) start else end
        // Top left, top right, bottom right, bottom left, two values each.
        for (i in radii.indices) radii[i] = if (i in 2..5) right else left
        path.rewind()
        path.addRoundRect(rect, radii, Path.Direction.CW)
        canvas.drawPath(path, paint)
    }

    override fun isStateful() = true

    override fun onStateChange(state: IntArray): Boolean {
        val selected = android.R.attr.state_selected in state ||
            android.R.attr.state_activated in state
        val pressed = android.R.attr.state_pressed in state
        enabled = android.R.attr.state_enabled in state
        // A pill's radius is far above what is drawn, so start the spring at the visible one.
        val visibleMax = minOf(bounds.width(), bounds.height()) / 2f
        fun target(rest: Float) = when {
            pressed -> pressedRadius
            selected -> selectedRadius
            else -> rest
        }.let { if (visibleMax > 0f) minOf(it, visibleMax) else it }
        if (stateKnown && visibleMax > 0f) {
            if (radius.value > visibleMax) radius.snapTo(visibleMax)
            if (radiusEnd.value > visibleMax) radiusEnd.snapTo(visibleMax)
            radius.animateTo(target(restRadius))
            radiusEnd.animateTo(target(restRadiusEnd))
            selection.animateTo(if (selected) 1f else 0f)
        } else {
            // The first state is where the view starts, not a change to show.
            radius.snapTo(target(restRadius))
            radiusEnd.snapTo(target(restRadiusEnd))
            selection.snapTo(if (selected) 1f else 0f)
            stateKnown = true
        }
        invalidateSelf()
        return true
    }

    override fun setAlpha(alpha: Int) = Unit

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT

    companion object {
        private const val DISABLED_ALPHA = 0x1F
        private const val PILL = 1000f

        private fun Context.dp(value: Float) = value * resources.displayMetrics.density

        /** The corner of the cards in the look of Settings, or [stock] without one. */
        fun Context.cardCorner(stock: Float): Float {
            val corner = SettingsLook.sizeOf(this, LookR.attr.settingsLookCorner, -1)
            return if (corner < 0) dp(stock) else corner.toFloat()
        }

        /** A picker tile: rounder when it is the chosen one. */
        fun tile(context: Context) = ExpressiveContainerDrawable(
            restColor = context.getColor(ThemeR.color.settingslib_materialColorSurfaceBright),
            selectedColor = context.getColor(ThemeR.color.settingslib_materialColorPrimaryContainer),
            restRadius = context.dp(16f),
            selectedRadius = context.dp(32f),
            pressedRadius = context.dp(10f),
        )

        /** A feature tile: in the colour of the theme while the feature is on. */
        fun feature(context: Context) = ExpressiveContainerDrawable(
            restColor = context.getColor(ThemeR.color.settingslib_materialColorSurfaceBright),
            selectedColor = context.getColor(ThemeR.color.settingslib_materialColorPrimaryContainer),
            restRadius = context.cardCorner(28f),
            selectedRadius = context.cardCorner(28f),
            pressedRadius = minOf(context.dp(14f), context.cardCorner(28f)),
        )

        /** A filter chip: a pill that squares off when it is the chosen one. */
        fun chip(context: Context) = ExpressiveContainerDrawable(
            restColor = context.getColor(ThemeR.color.settingslib_materialColorSurfaceBright),
            selectedColor = context.getColor(ThemeR.color.settingslib_materialColorPrimary),
            restRadius = context.dp(PILL),
            selectedRadius = context.dp(12f),
            pressedRadius = context.dp(8f),
        )

        /** A button of a connected group: only the outer ends of the group are round. */
        fun groupButton(context: Context, first: Boolean, last: Boolean) =
            ExpressiveContainerDrawable(
                restColor = context.getColor(
                    ThemeR.color.settingslib_materialColorSurfaceContainerHigh),
                selectedColor = context.getColor(ThemeR.color.settingslib_materialColorPrimary),
                restRadius = context.dp(if (first) PILL else 8f),
                selectedRadius = context.dp(PILL),
                pressedRadius = context.dp(6f),
                restRadiusEnd = context.dp(if (last) PILL else 8f),
            )

        /** A tonal icon button. */
        fun button(context: Context) = ExpressiveContainerDrawable(
            restColor = context.getColor(
                ThemeR.color.settingslib_materialColorSecondaryContainer),
            selectedColor = context.getColor(
                ThemeR.color.settingslib_materialColorSecondaryContainer),
            restRadius = context.dp(PILL),
            selectedRadius = context.dp(PILL),
            pressedRadius = context.dp(10f),
        )
    }
}
