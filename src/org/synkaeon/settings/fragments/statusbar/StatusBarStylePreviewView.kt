/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments.statusbar

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View
import android.view.ViewOutlineProvider
import com.android.settings.R
import kotlin.math.asin
import kotlin.math.sin
import org.synkaeon.settings.fragments.lockscreen.chargingstyles.OneUiFont
import org.synkaeon.settings.utils.SystemStyle

/**
 * The status bar with its clock, signal, Wi-Fi and battery, and below it the battery while it is
 * charging, saved and low. The sizes and colors are those of SignalBars, WifiShape, StyledBattery
 * and ClockLook in SystemUI, keep them in step. Drawn in dp on an area of 200 by 64.
 */
class StatusBarStylePreviewView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    private enum class State { NORMAL, CHARGING, POWER_SAVE, LOW }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val cutout = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
    private val path = Path()
    private val rect = RectF()
    private val digits = Typeface.create(Typeface.DEFAULT, 700, false)
    private val isOnDark = resources.configuration.isNightModeActive
    private val tint = if (isOnDark) Color.WHITE else Color.BLACK
    private val surface =
        context.getColor(com.android.internal.R.color.materialColorSurfaceContainerHigh)

    private var battery = SystemStyle.STOCK
    private var signal = SystemStyle.STOCK
    private var clock = SystemStyle.STOCK
    private var hasNumber = false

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

    fun setStyles(
        battery: SystemStyle, signal: SystemStyle, clock: SystemStyle, hasNumber: Boolean,
    ) {
        this.battery = battery
        this.signal = signal
        this.clock = clock
        this.hasNumber = hasNumber
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(surface)
        val scale = minOf(width / AREA_WIDTH, height / AREA_HEIGHT)
        // The numbers and the battery are cut out of a layer.
        canvas.saveLayer(null, null)
        canvas.translate((width - AREA_WIDTH * scale) / 2f, (height - AREA_HEIGHT * scale) / 2f)
        canvas.scale(scale, scale)

        drawClock(canvas)
        val batteryWidth = batteryWidth(State.NORMAL)
        var end = AREA_WIDTH - MARGIN - batteryWidth
        at(canvas, end, 12f) { drawBattery(canvas, 64, State.NORMAL) }
        end -= 6f + 16f
        at(canvas, end, 13.5f) { drawWifi(canvas) }
        end -= 6f + 16f
        at(canvas, end, 13.5f) { drawSignal(canvas) }

        // The states share the width evenly.
        val states = listOf(State.CHARGING to 64, State.POWER_SAVE to 64, State.LOW to 12)
        states.forEachIndexed { index, (state, level) ->
            val middle = AREA_WIDTH * (index * 2 + 1) / 6f
            at(canvas, middle - batteryWidth(state) / 2f, 39f) { drawBattery(canvas, level, state) }
        }
        canvas.restore()
    }

    private inline fun at(canvas: Canvas, x: Float, y: Float, draw: () -> Unit) {
        canvas.save()
        canvas.translate(x, y)
        draw()
        canvas.restore()
    }

    private fun drawClock(canvas: Canvas) {
        paint.color = tint
        paint.textAlign = Paint.Align.LEFT
        paint.textSize = when (clock) {
            SystemStyle.COLOR_OS -> 13f
            SystemStyle.ONE_UI -> 15f
            else -> 14f
        }
        paint.typeface = when (clock) {
            SystemStyle.ONE_UI -> OneUiFont.typeface(context, 600)
            else -> Typeface.create(Typeface.DEFAULT, 500, false)
        }
        canvas.drawText("12:30", MARGIN, 19.5f - (paint.ascent() + paint.descent()) / 2f, paint)
    }

    /** Four bars with three of them lit, 12 high. */
    private fun drawSignal(canvas: Canvas) {
        val (barWidth, gap, corner) = when (signal) {
            SystemStyle.COLOR_OS -> Triple(2.4f, 1.6f, 1f)
            SystemStyle.ONE_UI -> Triple(1.6f, 1.5f, .8f)
            SystemStyle.HYPER_OS -> Triple(2.5f, 1.75f, .65f)
            SystemStyle.STOCK -> Triple(2.5f, 2f, 1.25f)
        }
        val heights = when (signal) {
            SystemStyle.COLOR_OS -> floatArrayOf(4.5f, 7f, 9.5f, 12f)
            SystemStyle.ONE_UI -> floatArrayOf(3.2f, 6.1f, 9.1f, 12f)
            SystemStyle.HYPER_OS -> floatArrayOf(4f, 6.25f, 9.35f, 12f)
            SystemStyle.STOCK -> floatArrayOf(5f, 7.5f, 10f, 12f)
        }
        // At the end of its place, next to the Wi-Fi
        var x = 16f - barWidth * 4 - gap * 3
        heights.forEachIndexed { index, height ->
            val color = if (index < 3) tint else pale(offAlpha(signal))
            drawRound(canvas, x, 12f - height, x + barWidth, 12f, corner, color)
            x += barWidth + gap
        }
    }

    private fun drawWifi(canvas: Canvas) {
        when (signal) {
            SystemStyle.ONE_UI -> {
                paint.color = tint
                canvas.drawCircle(8f, 9.4f, 1f, paint)
                paint.style = Paint.Style.STROKE
                paint.strokeCap = Paint.Cap.ROUND
                paint.strokeWidth = 1.5f
                for ((radius, angle) in listOf(3.29f to 48f, 6.09f to 46.3f, 8.84f to 46f)) {
                    setCircle(9.6f, radius)
                    canvas.drawArc(rect, UP - angle, angle * 2f, false, paint)
                }
                paint.style = Paint.Style.FILL
            }
            SystemStyle.COLOR_OS -> {
                drawWifiPart(canvas, 12.3f, 0f, 2.57f, 42f, .5f)
                drawWifiPart(canvas, 12.3f, 3.9f, 5.82f, 42f, .5f)
                drawWifiPart(canvas, 12.3f, 7.15f, 9.07f, 42f, .5f)
                drawWifiPart(canvas, 12.3f, 10.4f, 12.3f, 42f, .5f)
            }
            // The stock icon has the same three parts.
            SystemStyle.HYPER_OS,
            SystemStyle.STOCK -> {
                drawWifiPart(canvas, 12.2f, 0f, 3.92f, 43f, .45f)
                drawWifiPart(canvas, 12.2f, 5.6f, 7.95f, 43f, .45f)
                drawWifiPart(canvas, 12.2f, 9.63f, 11.99f, 43f, .45f)
            }
        }
    }

    private fun drawWifiPart(
        canvas: Canvas, centerY: Float, inner: Float, outer: Float, angle: Float, corner: Float,
    ) {
        fun angleAt(radius: Float) =
            angle - Math.toDegrees(asin(corner / radius).toDouble()).toFloat()
        path.rewind()
        val far = outer - corner
        setCircle(centerY, far)
        path.arcTo(rect, UP - angleAt(far), angleAt(far) * 2f, true)
        if (inner > 0f) {
            val near = inner + corner
            setCircle(centerY, near)
            path.arcTo(rect, UP + angleAt(near), -angleAt(near) * 2f, false)
        } else {
            path.lineTo(8f, centerY - corner / sin(Math.toRadians(angle.toDouble())).toFloat())
        }
        path.close()
        drawWithEdge(canvas, corner, tint)
    }

    private fun setCircle(centerY: Float, radius: Float) =
        rect.set(8f - radius, centerY - radius, 8f + radius, centerY + radius)

    private fun batteryWidth(state: State): Float {
        val isOutside = state == State.CHARGING && hasNumber
        return when (battery) {
            SystemStyle.STOCK -> 26.5f
            SystemStyle.ONE_UI -> if (hasNumber && hasOneUiSign(state)) 30f else 24f
            SystemStyle.COLOR_OS -> if (isOutside) 33.5f else 25f
            SystemStyle.HYPER_OS -> if (isOutside) 31.5f else 23f
        }
    }

    private fun hasOneUiSign(state: State) = state == State.CHARGING || state == State.POWER_SAVE

    /** Draws the battery in a height of 15. */
    private fun drawBattery(canvas: Canvas, level: Int, state: State) {
        val color = stateColor(state)
        when (battery) {
            SystemStyle.STOCK -> {
                drawLevel(canvas, 24f, level, pale(.35f), color ?: tint) {
                    drawRound(canvas, 0f, 1f, 24f, 14f, 4f, it)
                }
                drawRound(canvas, 25f, 4.5f, 26.5f, 10.5f, .7f, pale(.35f))
                if (hasNumber) {
                    drawNumber(canvas, level, 12f, 12f, if (isOnDark) Color.BLACK else Color.WHITE)
                }
                if (state == State.CHARGING && !hasNumber) drawBolt(canvas, 12f, 6f, 10f, true)
            }
            SystemStyle.ONE_UI -> drawOneUi(canvas, level, state, color)
            SystemStyle.COLOR_OS ->
                if (hasNumber) {
                    drawLevel(canvas, 25f, level, pale(.3f), color ?: tint) {
                        drawRound(canvas, 0f, 1.5f, 23f, 13.5f, 4.6f, it)
                        drawRound(canvas, 23.67f, 5f, 25f, 10f, .66f, it)
                    }
                    drawNumber(canvas, level, 11.5f, 10f, Color.WHITE, isCut = color == null)
                    if (state == State.CHARGING) drawBolt(canvas, 30f, 6.6f, 12f, false)
                } else {
                    drawFrame(canvas, .4f, 1.9f, 22.6f, 13.1f, 4.2f, .8f)
                    drawRound(canvas, 23.67f, 5f, 25f, 10f, .66f, tint)
                    drawRound(canvas, 2f, 3.5f, 2f + 19f * level / 100f, 11.5f, 2f, color ?: tint)
                    if (state == State.CHARGING) drawBolt(canvas, 11.5f, 6.6f, 12f, true)
                }
            SystemStyle.HYPER_OS ->
                if (hasNumber) {
                    path.rewind()
                    path.addRoundRect(0f, 1.4f, 21.6f, 13.6f, 4.9f, 4.9f, Path.Direction.CW)
                    path.addRoundRect(19f, 5.45f, 23f, 9.55f, 1.2f, 1.2f, Path.Direction.CW)
                    drawLevel(canvas, 23f, level, pale(.4f), color ?: tint) {
                        paint.color = it
                        canvas.drawPath(path, paint)
                    }
                    drawNumber(canvas, level, 10.8f, 9.6f, Color.WHITE, isCut = color == null)
                    if (state == State.CHARGING) drawBolt(canvas, 28f, 5.9f, 10.6f, false)
                } else {
                    drawFrame(canvas, .5f, 2.1f, 20.7f, 12.9f, 4.3f, 1.03f)
                    drawRound(canvas, 20.4f, 5.4f, 22.6f, 9.6f, 1.1f, tint)
                    drawRound(
                        canvas, 2.35f, 3.97f, 2.35f + 16.55f * level / 100f, 11.03f, 1.9f,
                        color ?: tint,
                    )
                    if (state == State.CHARGING) drawBolt(canvas, 10.6f, 6.5f, 11.8f, true)
                }
        }
    }

    private fun drawOneUi(canvas: Canvas, level: Int, state: State, color: Int?) {
        val width = batteryWidth(state)
        val content = pick(0xFF4D4D52, 0xFFE9E9EC)
        drawLevel(
            canvas, width, level, pick(0x99FFFFFF, 0x66000000), color ?: pick(0xE6FFFFFF, 0x80000000),
        ) {
            drawRound(canvas, 0f, .5f, width, 14.5f, 7f, it)
        }
        val signMiddle = if (hasNumber) 7.5f else width / 2f
        if (state == State.CHARGING) {
            drawBolt(canvas, signMiddle, 6f, 8f, false, content)
        } else if (state == State.POWER_SAVE) {
            drawLeaf(canvas, signMiddle - 3.5f, content)
        }
        if (hasNumber) {
            drawNumber(canvas, level, if (hasOneUiSign(state)) 19f else width / 2f, 10.9f, content)
        }
    }

    /** Draws a [shape] with its background, and up to [level] once more in [fill]. */
    private inline fun drawLevel(
        canvas: Canvas, width: Float, level: Int, back: Int, fill: Int, shape: (Int) -> Unit,
    ) {
        shape(back)
        canvas.save()
        canvas.clipRect(0f, 0f, width * level / 100f, 15f)
        shape(fill)
        canvas.restore()
    }

    private fun drawNumber(
        canvas: Canvas, level: Int, middle: Float, size: Float, color: Int, isCut: Boolean = false,
    ) {
        paint.typeface = digits
        paint.textSize = size
        paint.textAlign = Paint.Align.CENTER
        paint.color = color
        if (isCut) paint.xfermode = cutout
        // Digits have no descender, so their middle is that of the cap height.
        canvas.drawText(level.toString(), middle, 7.5f + size * .36f, paint)
        paint.xfermode = null
    }

    private fun drawBolt(
        canvas: Canvas, middle: Float, width: Float, height: Float, isCut: Boolean,
        color: Int = tint,
    ) {
        val left = middle - width / 2f
        val top = (15f - height) / 2f
        path.rewind()
        path.moveTo(left + width * .66f, top)
        path.lineTo(left, top + height * .585f)
        path.lineTo(left + width * .44f, top + height * .585f)
        path.lineTo(left + width * .34f, top + height)
        path.lineTo(left + width, top + height * .415f)
        path.lineTo(left + width * .56f, top + height * .415f)
        path.close()
        if (isCut) {
            paint.xfermode = cutout
            drawWithEdge(canvas, .9f, Color.BLACK)
            paint.xfermode = null
        }
        drawWithEdge(canvas, .2f, color)
    }

    private fun drawLeaf(canvas: Canvas, left: Float, color: Int) {
        path.rewind()
        path.moveTo(7f, 0f)
        path.lineTo(4.2f, 0f)
        path.cubicTo(2.3f, 0f, 1.2f, 1.4f, 1.2f, 3f)
        path.cubicTo(1.2f, 3.5f, 1.25f, 3.8f, 1.4f, 4.2f)
        path.lineTo(3.9f, 2.5f)
        path.lineTo(4.3f, 3f)
        path.lineTo(2.2f, 4.9f)
        path.cubicTo(2.8f, 5.7f, 3.6f, 6f, 4.4f, 6f)
        path.cubicTo(6.2f, 6f, 7f, 4.6f, 7f, 2.7f)
        path.close()
        path.offset(left, 4.5f)
        paint.color = color
        canvas.drawPath(path, paint)
    }

    /** Draws the path with round corners, [edge] larger on every side. */
    private fun drawWithEdge(canvas: Canvas, edge: Float, color: Int) {
        paint.color = color
        paint.style = Paint.Style.FILL_AND_STROKE
        paint.strokeJoin = Paint.Join.ROUND
        paint.strokeWidth = edge * 2f
        canvas.drawPath(path, paint)
        paint.style = Paint.Style.FILL
    }

    private fun drawFrame(
        canvas: Canvas, left: Float, top: Float, right: Float, bottom: Float, corner: Float,
        width: Float,
    ) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = width
        drawRound(canvas, left, top, right, bottom, corner, tint)
        paint.style = Paint.Style.FILL
    }

    private fun drawRound(
        canvas: Canvas, left: Float, top: Float, right: Float, bottom: Float, corner: Float,
        color: Int,
    ) {
        paint.color = color
        canvas.drawRoundRect(left, top, right, bottom, corner, corner, paint)
    }

    /** The color of a state, null where it is that of the icons. */
    private fun stateColor(state: State): Int? = when (battery) {
        SystemStyle.COLOR_OS -> when (state) {
            State.NORMAL -> null
            State.CHARGING -> pick(0xFF24B232, 0xFF00BD13)
            State.POWER_SAVE -> pick(0xFFE5A100, 0xFFFFB200)
            State.LOW -> pick(0xFFEB493D, 0xFFEB3B2F)
        }
        SystemStyle.HYPER_OS -> when (state) {
            State.NORMAL -> null
            State.CHARGING -> 0xFF1DCD3A.toInt()
            State.POWER_SAVE -> 0xFFFF9F05.toInt()
            State.LOW -> 0xFFFA382E.toInt()
        }
        SystemStyle.ONE_UI -> if (state == State.LOW) 0xFFD93E36.toInt() else null
        SystemStyle.STOCK -> when (state) {
            State.NORMAL -> null
            State.CHARGING -> 0xFF18CC47.toInt()
            State.POWER_SAVE -> 0xFFFFC917.toInt()
            State.LOW -> 0xFFFF0E01.toInt()
        }
    }

    private fun offAlpha(style: SystemStyle) =
        if (style == SystemStyle.ONE_UI || style == SystemStyle.HYPER_OS) .4f else .3f

    private fun pale(alpha: Float): Int =
        Color.argb((alpha * 255).toInt(), Color.red(tint), Color.green(tint), Color.blue(tint))

    private fun pick(onDark: Long, onLight: Long): Int = (if (isOnDark) onDark else onLight).toInt()

    private companion object {
        const val AREA_WIDTH = 200f
        const val AREA_HEIGHT = 64f
        const val MARGIN = 14f
        const val UP = 270f
    }
}
