/*
 * SPDX-FileCopyrightText: Evolution X
 * SPDX-License-Identifier: Apache-2.0
 */
package org.synkaeon.settings.fragments.themes

import android.content.Context
import android.content.res.Configuration
import android.database.ContentObserver
import android.graphics.Canvas
import android.graphics.Outline
import android.graphics.Paint
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.provider.Settings
import android.util.AttributeSet
import android.view.View
import android.view.ViewOutlineProvider

import com.android.internal.graphics.drawable.AxBlurCustomization

import com.android.settings.R

import org.synkaeon.settings.utils.PreviewStage

/**
 * Live examples of Liquid Glass over a stand-in wallpaper, drawn by
 * [GlassPreviewRenderer]. They follow the stored settings while the view is on the screen, and
 * [preview] shows a value that is not stored yet. Mini mode shows a tile and a slider for
 * thumbnails.
 */
class LiquidGlassPreviewView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    /** What the example is of: the shade, or another place that has settings of its own. */
    enum class Scene { SHADE, HEADS_UP, LOCK, TAB_BAR }

    private val renderer = GlassPreviewRenderer(context)
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = context.getColor(android.R.color.system_accent1_200)
    }
    private val density = resources.displayMetrics.density
    private val cardRadius = resources.getDimension(R.dimen.preview_card_corner_radius)

    private var state = GlassPreviewState.read(context)
    private var scene = Scene.SHADE
    private var exampleStyle: Int? = null
    private var mini = false

    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) = applySettings()
    }
    private val blurLookListener = Runnable { applySettings() }

    init {
        // The thumbnails round themselves; the full preview is clipped by its PreviewStage.
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, cardRadius)
            }
        }
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    /** Follows the stored settings. */
    fun applySettings() = show(GlassPreviewState.read(context))

    /** Shows the setting [key] at [value] until the settings change. */
    fun preview(key: String, value: Any) = show(state.with(key, value))

    /** Shows the place that [value] stands for. */
    fun showScene(value: Scene) {
        if (scene == value) return
        scene = value
        invalidate()
    }

    /** Makes this an example of one glass style, whichever is picked. */
    fun setGlassStyle(style: Int) {
        exampleStyle = style
        invalidate()
    }

    fun setMini(value: Boolean) {
        mini = value
        clipToOutline = value
        invalidateOutline()
        invalidate()
    }

    private fun show(value: GlassPreviewState) {
        if (state == value) return
        state = value
        invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        GlassPreviewState.KEYS.forEach {
            context.contentResolver.registerContentObserver(it, false, observer,
                UserHandle.USER_ALL)
        }
        AxBlurCustomization.getInstance(context).addListener(blurLookListener)
        applySettings()
    }

    override fun onDetachedFromWindow() {
        AxBlurCustomization.getInstance(context).removeListener(blurLookListener)
        context.contentResolver.unregisterContentObserver(observer)
        renderer.release()
        super.onDetachedFromWindow()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        requestLayout()
        invalidate()
    }

    /**
     * Without a height of its own, the view is as high as the scene is at its width, but leaves
     * most of a low window, such as one in landscape, to the settings below it.
     */
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val window = resources.configuration.screenHeightDp * density
        val landscape = !PreviewStage.hasRoomAboveThumbs(context)
        val maxWindowPart = if (landscape) MAX_WINDOW_PART_LANDSCAPE else MAX_WINDOW_PART
        val minHeight = resources.getDimension(R.dimen.preview_stage_height_compact) *
            if (landscape) LANDSCAPE_MIN_PART else 1f
        val height = minOf(width * SCENE_RATIO,
            resources.getDimension(R.dimen.preview_stage_height_tall), window * maxWindowPart)
            .coerceAtLeast(minHeight)
        setMeasuredDimension(getDefaultSize(suggestedMinimumWidth, widthMeasureSpec),
            resolveSize(height.toInt(), heightMeasureSpec))
    }

    override fun onDraw(canvas: Canvas) {
        val shown = exampleStyle?.let { state.asExample(it) } ?: state
        renderer.draw(canvas, width, height, shown, scene, mini, isLayoutRtl)

        if (isSelected) {
            val stroke = 2.5f * density
            ringPaint.strokeWidth = stroke
            val inset = stroke / 2
            val radius = cardRadius - density
            canvas.drawRoundRect(inset, inset, width - inset, height - inset, radius, radius,
                ringPaint)
        }
    }

    companion object {
        const val STYLE_IOS = 0
        const val STYLE_COLOR_OS = 1
        const val SLIDER_IOS = 1
        const val KEY_STYLE = "liquid_glass_style"
        const val KEY_REFRACTION = "liquid_glass_refraction"
        const val KEY_DUAL_TONE = "liquid_glass_dual_tone"
        const val KEY_SLIDER_STYLE = "liquid_glass_slider_style"
        private const val SCENE_RATIO = .64f
        private const val MAX_WINDOW_PART = .38f
        private const val MAX_WINDOW_PART_LANDSCAPE = .19f
        private const val LANDSCAPE_MIN_PART = .5f

        fun readStyle(context: Context): Int = readInt(context, KEY_STYLE, STYLE_IOS)

        fun readRefraction(context: Context): Int =
            readInt(context, KEY_REFRACTION, GlassPreviewState.DEFAULT_REFRACTION)

        private fun readInt(context: Context, key: String, default: Int): Int =
            Settings.Secure.getIntForUser(context.contentResolver, key, default,
                UserHandle.USER_CURRENT)
    }
}
