/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.widget

import android.content.Context
import android.database.ContentObserver
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemProperties
import android.provider.Settings
import android.util.AttributeSet
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import androidx.graphics.shapes.toPath
import com.android.settings.R
import com.android.settingslib.widget.theme.R as ThemeR

/**
 * The card behind the ROM's name: large corners, and Material shapes that turn into place when it
 * appears and again while it is pressed.
 */
class ExpressiveHeroCard @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null,
) : FrameLayout(context, attrs) {

    private class Shape(
        val path: Path, val x: Float, val y: Float, val size: Float, val turn: Float,
        val paint: Paint,
    )

    private val density = resources.displayMetrics.density
    private val matrix = Matrix()
    private val drawn = Path()
    private val shapes: List<Shape>
    private val turn = SpringValue(
        1f, SpringValue.STIFFNESS_SLOW, SpringValue.DAMPING_SLOW) { invalidate() }

    private val container: ColorDrawable? = ColorDrawable(
        context.getColor(ThemeR.color.settingslib_materialColorPrimaryContainer))

    init {
        background = container
        val radius = resources.getDimension(R.dimen.synk_hero_corner_radius)
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, radius)
            }
        }
        clipToOutline = true

        val primary = context.getColor(ThemeR.color.settingslib_materialColorPrimary)
        val tertiary = context.getColor(ThemeR.color.settingslib_materialColorTertiary)
        fun paint(color: Int, alpha: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = ColorUtils.setAlphaComponent(color, alpha)
        }
        // x and y are the centre as a part of the card, the size is in dp.
        shapes = listOf(
            Shape(materialShape(5).toPath(), .94f, .12f, 150f, 60f, paint(primary, 0x2E)),
            Shape(materialShape(6).toPath(), .74f, 1.02f, 96f, -90f, paint(tertiary, 0x2E)),
            Shape(materialShape(7).toPath(), .02f, .98f, 72f, 45f, paint(primary, 0x1F)),
        )
    }

    // The preference list gives each row a background and side padding. The card is the whole row
    // and brings its own, also after the highlight of a search result.
    override fun setBackgroundResource(resId: Int) {
        container?.let { if (background !== it) background = it }
    }

    override fun setPaddingRelative(start: Int, top: Int, end: Int, bottom: Int) = Unit

    override fun setClipToOutline(clipToOutline: Boolean) = super.setClipToOutline(true)

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        turn.snapTo(-1f)
        turn.animateTo(0f)
    }

    override fun setPressed(pressed: Boolean) {
        super.setPressed(pressed)
        turn.animateTo(if (pressed) PRESSED_TURN else 0f)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val mirror = layoutDirection == LAYOUT_DIRECTION_RTL
        for (shape in shapes) {
            val size = shape.size * density
            val x = width * (if (mirror) 1f - shape.x else shape.x)
            matrix.setScale(size, size)
            matrix.postTranslate(-size / 2f, -size / 2f)
            matrix.postRotate(turn.value * shape.turn)
            matrix.postTranslate(x, height * shape.y)
            shape.path.transform(matrix, drawn)
            canvas.drawPath(drawn, shape.paint)
        }
    }

    private companion object {
        const val PRESSED_TURN = .5f
    }
}

/** The stacked logo of the ROM, in its own colours or, with the switch on the About page, Monet. */
class RomLogoView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null,
) : ImageView(context, attrs) {

    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) = update()
    }

    init {
        contentDescription = context.getString(R.string.about_title)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        context.contentResolver.registerContentObserver(
            Settings.System.getUriFor(KEY_THEMED_LOGO), false, observer)
        update()
    }

    override fun onDetachedFromWindow() {
        context.contentResolver.unregisterContentObserver(observer)
        super.onDetachedFromWindow()
    }

    private fun update() {
        val themed = Settings.System.getInt(context.contentResolver, KEY_THEMED_LOGO, 0) != 0
        setImageResource(if (themed) R.drawable.synkaeon_logo_stacked
            else R.drawable.synkaeon_logo_stacked_original)
    }

    private companion object {
        const val KEY_THEMED_LOGO = "synkaeon_themed_logo"
    }
}

/** Shows the version of the ROM and of Android. */
class RomVersionChip @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null,
) : TextView(context, attrs) {
    init {
        // For example v1.0-20261228: the date is on the firmware page already.
        val rom = SystemProperties.get("ro.synkaeon.display.version", "").substringBefore('-')
        val android = "Android ${Build.VERSION.RELEASE_OR_PREVIEW_DISPLAY}"
        text = if (rom.isEmpty()) android else "$rom \u00b7 $android"
    }
}
