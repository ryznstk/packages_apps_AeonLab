/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.widget

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.ColorDrawable
import android.util.AttributeSet
import android.view.View
import android.view.ViewOutlineProvider
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import androidx.annotation.ColorInt
import androidx.core.graphics.ColorUtils
import androidx.core.view.children
import androidx.graphics.shapes.toPath
import androidx.recyclerview.widget.RecyclerView
import com.android.settingslib.widget.theme.R as ThemeR
import org.synkaeon.settings.widget.ExpressiveContainerDrawable.Companion.cardCorner

/**
 * A card in the colour of a category, with the category's shape cut off at its end. The corners
 * tighten and the shape turns while it is pressed.
 */
class CategoryCardView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null,
) : FrameLayout(context, attrs) {

    private val density = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val matrix = Matrix()
    private val drawn = Path()
    private var shape: Path? = null
    private var container: ColorDrawable? = null
    private val restRadius = context.cardCorner(REST_RADIUS) / density
    private val radius = SpringValue(restRadius) { invalidateOutline() }
    private val turn = SpringValue(0f) { invalidate() }
    private val pressScale = SpringValue(1f) { scaleX = it; scaleY = it }

    init {
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(
                    0, 0, view.width, view.height, radius.value.coerceAtLeast(0f) * density)
            }
        }
        clipToOutline = true
    }

    fun setAccent(@ColorInt accent: Int, shapeIndex: Int) {
        val surface = context.getColor(ThemeR.color.settingslib_materialColorSurfaceBright)
        // The accents are light colours, so a light surface needs much more of them.
        val night = resources.configuration.isNightModeActive
        container = ColorDrawable(ColorUtils.blendARGB(
            surface, accent, if (night) CONTAINER_TINT_NIGHT else CONTAINER_TINT_DAY))
        background = container
        paint.color = if (night) {
            ColorUtils.setAlphaComponent(accent, SHAPE_ALPHA_NIGHT)
        } else {
            ColorUtils.blendARGB(accent, Color.BLACK, SHAPE_SHADE_DAY)
        }
        shape = materialShape(shapeIndex).toPath()
        invalidate()
    }

    // The preference list gives each row a background, side padding and no clipping. This card is
    // the whole row and brings its own, also after the highlight of a search result.
    override fun setBackgroundResource(resId: Int) {
        container?.let { if (background !== it) background = it }
    }

    override fun setPaddingRelative(start: Int, top: Int, end: Int, bottom: Int) = Unit

    override fun setClipToOutline(clipToOutline: Boolean) = super.setClipToOutline(true)

    override fun setPressed(pressed: Boolean) {
        super.setPressed(pressed)
        radius.animateTo(if (pressed) minOf(PRESSED_RADIUS, restRadius) else restRadius)
        turn.animateTo(if (pressed) 1f else 0f)
        pressScale.animateTo(if (pressed) PRESSED_SCALE else 1f)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val path = shape ?: return
        val size = height * SHAPE_SIZE
        val x = if (layoutDirection == LAYOUT_DIRECTION_RTL) 0f else width.toFloat()
        matrix.setScale(size, size)
        matrix.postTranslate(-size / 2f, -size / 2f)
        matrix.postRotate(turn.value * PRESSED_TURN)
        matrix.postTranslate(x - (if (x > 0f) 1 else -1) * size * .12f, height * .3f)
        path.transform(matrix, drawn)
        canvas.drawPath(drawn, paint)
    }

    private companion object {
        const val REST_RADIUS = 28f
        const val PRESSED_RADIUS = 14f
        const val PRESSED_SCALE = .97f
        const val PRESSED_TURN = 60f
        const val SHAPE_SIZE = .95f
        const val SHAPE_ALPHA_NIGHT = 0x2B
        const val SHAPE_SHADE_DAY = .07f
        const val CONTAINER_TINT_NIGHT = .22f
        const val CONTAINER_TINT_DAY = .8f
    }
}

/** Lets the rows of a page rise into place one after the other, once for each page. */
internal object EntranceMotion {
    private const val RISE_DP = 56f
    private const val STAGGER_MS = 28L
    private const val DURATION_MS = 420L
    // An emphasized curve with a small overshoot, like the expressive spatial springs.
    private val CURVE = PathInterpolator(.3f, 1.25f, .4f, 1f)

    fun play(row: View) {
        val list = row.parent as? RecyclerView ?: return
        val rise = RISE_DP * list.resources.displayMetrics.density
        list.children.sortedBy { it.top }.forEachIndexed { i, child ->
            child.translationY = rise
            child.alpha = 0f
            child.animate().translationY(0f).alpha(1f).setInterpolator(CURVE)
                .setStartDelay(i * STAGGER_MS).setDuration(DURATION_MS)
                .setListener(object : AnimatorListenerAdapter() {
                    // A row that changes meanwhile ends this, and the list only resets its place.
                    override fun onAnimationCancel(animation: Animator) {
                        child.alpha = 1f
                    }

                    override fun onAnimationEnd(animation: Animator) {
                        child.animate().setListener(null)
                    }
                })
                .start()
        }
    }
}
