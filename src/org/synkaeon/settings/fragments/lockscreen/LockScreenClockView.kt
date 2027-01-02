/*
 * SPDX-FileCopyrightText: Evolution X
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments.lockscreen

import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.content.res.Resources
import android.database.ContentObserver
import android.graphics.Rect
import android.graphics.RectF
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemProperties
import android.os.UserHandle
import android.os.UserManager
import android.provider.Settings
import android.text.Layout
import android.util.AttributeSet
import android.util.Log
import android.util.Size
import android.util.TypedValue
import android.view.Gravity
import android.view.InflateException
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextClock
import android.widget.TextView
import androidx.core.view.children
import androidx.core.view.isVisible
import com.android.internal.util.UserIcons
import com.android.settings.R
import com.android.settingslib.drawable.CircleFramedDrawable
import kotlin.math.abs
import kotlin.math.min
import org.synkaeon.settings.utils.WholeScreen

/**
 * A lock screen clock where SystemUI puts it and as large as it gets there without notifications.
 * It is laid out on the size of the real screen, which is then scaled down to this view. With
 * [isCropped] the view shows only the part with the clock.
 */
class LockScreenClockView
@JvmOverloads
constructor(
    context: Context,
    clock: ClockUtils.ClockDef,
    private val isCropped: Boolean = false,
) : FrameLayout(context) {

    private val isLargeScreen = WholeScreen.isLarge(context)
    private val screenSize =
        LockScreenPictureView.screenSize(context).let {
            if (isCropped && isLargeScreen) Size(it.width / 2, it.height) else it
        }
    private val isDefault = clock.id == 0
    private val hasMarginStart = clock.id !in NO_MARGIN_START

    /** The lock screen, and what SystemUI calls ClockStyle and clock_frame. */
    private val screen = FrameLayout(context)
    private val style = FrameLayout(context)
    private val frame = FrameLayout(context)
    private val clock = inflateClock(clock.layout)
    private val fixedSize = clock.fixedSize
    private val clockTags = ArrayList<Pair<View, ClockTag>>()

    private val observer =
        object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) = update()
        }

    init {
        clipChildren = true
        readTags(this.clock)
        for (parent in listOf(screen, style, frame)) parent.clipChildren = false
        val matchParent = LayoutParams.MATCH_PARENT
        frame.addView(this.clock, LayoutParams(matchParent, LayoutParams.WRAP_CONTENT))
        style.addView(frame, LayoutParams(matchParent, LayoutParams.WRAP_CONTENT))
        screen.addView(style, LayoutParams(matchParent, LayoutParams.WRAP_CONTENT))
        addView(screen)
        update()
    }

    /** Fonts and lines that only SystemUI would change, see [ClockTag]. */
    private fun readTags(view: View) {
        ClockTag.of(view)?.let { tag ->
            clockTags += view to tag
            if (view is TextView) tag.applyFont(view)
        }
        (view as? ViewGroup)?.children?.forEach { readTags(it) }
    }

    /**
     * The layout of SystemUI itself, as the one here is smaller by a different ratio for every
     * clock. A clock with a view of its own only has the one here, which is about half the size.
     */
    private fun inflateClock(layout: Int): View {
        if (!isDefault) {
            try {
                // Without the flag the fonts of another package are not used.
                val systemUi =
                    context.createPackageContext(SYSTEMUI, Context.CONTEXT_IGNORE_SECURITY)
                val name = resources.getResourceEntryName(layout)
                val id = systemUi.resources.getIdentifier(name, "layout", SYSTEMUI)
                if (id != 0) {
                    val inflater = LayoutInflater.from(systemUi)
                    inflater.factory2 = WeatherRemover
                    return inflater.inflate(id, frame, false).also { fillNames(it, systemUi) }
                }
            } catch (e: PackageManager.NameNotFoundException) {
                Log.w(TAG, "No SystemUI", e)
            } catch (e: Resources.NotFoundException) {
                Log.w(TAG, "No clock in SystemUI", e)
            } catch (e: InflateException) {
                Log.i(TAG, "No preview from SystemUI: ${e.message}")
            }
        }
        val config = Configuration(resources.configuration)
        if (!isDefault) config.densityDpi *= 2
        return LayoutInflater.from(context.createConfigurationContext(config))
            .inflate(layout, frame, false)
    }

    /** Some clocks show the user and the device, as UserProfileUtils of SystemUI names them. */
    private fun fillNames(view: View, systemUi: Context) {
        fun <T : View> find(name: String): T? =
            systemUi.resources.getIdentifier(name, "id", SYSTEMUI).let {
                if (it == 0) null else view.findViewById(it)
            }
        val userManager = context.getSystemService(UserManager::class.java)
        find<TextView>("user_name")?.text = userManager.userName.ifEmpty { "User" }
        find<TextView>("device_name")?.text =
            SystemProperties.get("ro.product.marketname").ifEmpty { Build.MODEL }
        find<ImageView>("user_profile_icon")?.let { image ->
            val userId = UserHandle.myUserId()
            val icon =
                userManager.getUserIcon(userId)
                    ?: UserIcons.convertToBitmap(
                        UserIcons.getDefaultUserIcon(resources, userId, false))
            image.setImageDrawable(CircleFramedDrawable.getInstance(context, icon))
        }
    }

    /** The weather is a view of SystemUI, and hidden until there is some. */
    private object WeatherRemover : LayoutInflater.Factory2 {
        override fun onCreateView(
            parent: View?,
            name: String,
            context: Context,
            attrs: AttributeSet,
        ): View? = onCreateView(name, context, attrs)

        override fun onCreateView(name: String, context: Context, attrs: AttributeSet): View? =
            if (name.startsWith("$SYSTEMUI.weather.")) {
                View(context).apply { visibility = GONE }
            } else {
                null
            }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        for (key in KEYS) {
            context.contentResolver.registerContentObserver(
                Settings.Secure.getUriFor(key), false, observer, UserHandle.USER_ALL)
        }
        update()
    }

    override fun onDetachedFromWindow() {
        context.contentResolver.unregisterContentObserver(observer)
        super.onDetachedFromWindow()
    }

    private fun update() {
        // On a large screen the clock has the half beside the notifications, which open from the
        // start with separate panels and take the end of the combined shade.
        val isAtEnd =
            isLargeScreen &&
                !isCropped &&
                secure(KEY_DUAL_SHADE, 1) != 0 &&
                secure(KEY_SWAP_SIDES, 0) == 0
        val half = if (isCropped) screenSize.width else screenSize.width / 2
        val params = style.layoutParams as LayoutParams
        params.width = if (isLargeScreen) half else screenSize.width
        params.marginStart = if (isAtEnd) half else 0
        params.topMargin = 0
        if (isDefault) {
            if (!isLarge()) {
                params.width -= dp(SMALL_START_DP)
                params.marginStart += dp(SMALL_START_DP)
                params.topMargin = dp(SMALL_TOP_DP)
            }
            updateDefaultClock()
        } else if (isLargeScreen) {
            params.width -= dp(PADDING_START_DP + PADDING_END_DP)
            params.marginStart += dp(if (isAtEnd) PADDING_END_DP else PADDING_START_DP)
            params.topMargin = dp(TOP_LARGE_SCREEN_DP)
        } else {
            params.width -= dp(PADDING_DP) * 2
            params.marginStart = dp(PADDING_DP)
            params.topMargin = dp(TOP_DP)
        }
        style.layoutParams = params
        for ((view, tag) in clockTags) view.isVisible = tag.isShown(isLarge())
        if (!isDefault) {
            val margins = frame.layoutParams as LayoutParams
            margins.topMargin = dp(secure(KEY_MARGIN_TOP, 15))
            margins.marginStart = if (hasMarginStart) dp(secure(KEY_MARGIN_START, 0)) else 0
            frame.layoutParams = margins
        }
    }

    /** The clock of the system has two lines while it is large, in the middle of the screen. */
    private fun updateDefaultClock() {
        val text = clock.requireViewById<TextClock>(R.id.default_clock)
        val isLarge = isLarge()
        text.format12Hour = if (isLarge) "hh\nmm" else "h:mm"
        text.format24Hour = if (isLarge) "HH\nmm" else "HH:mm"
        text.gravity = if (isLarge) Gravity.CENTER_HORIZONTAL else Gravity.START
        text.letterSpacing = if (isLarge) 0f else SMALL_LETTER_SPACING
        val height = dp(if (isLarge) LARGE_DIGIT_DP else SMALL_DIGIT_DP)
        text.setTextSize(TypedValue.COMPLEX_UNIT_PX, height * 100f / digitHeight(text, 100f))
        if (isLarge) text.lineHeight = height + dp(LARGE_LINE_GAP_DP)
    }

    private fun digitHeight(text: TextView, size: Float): Int {
        text.setTextSize(TypedValue.COMPLEX_UNIT_PX, size)
        return Rect().also { text.paint.getTextBounds("0", 0, 1, it) }.height().coerceAtLeast(1)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(
            MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.getSize(heightMeasureSpec))
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        if (width == 0 || height == 0) return
        // Not in onMeasure(), as a list measures its next items some frames before it lays them out.
        // A centered text scrolls to its middle in the next frame after it was measured, which
        // would be for a width of 0.
        screen.measure(
            MeasureSpec.makeMeasureSpec(screenSize.width, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(screenSize.height, MeasureSpec.EXACTLY),
        )
        screen.layout(0, 0, screenSize.width, screenSize.height)
        // That next frame does not come by itself when Compose lays this out while it draws.
        postInvalidateOnAnimation()
        screen.pivotX = 0f
        screen.pivotY = 0f
        var scale = width / screenSize.width.toFloat()
        if (isCropped) scale = min(scale, height / (screenSize.height * CROPPED_HEIGHT))
        screen.scaleX = scale
        screen.scaleY = scale
        screen.translationX = (width - screenSize.width * scale) / 2
        if (isDefault) centerDefaultClock() else scaleClock()
    }

    private fun centerDefaultClock() {
        val text = clock.requireViewById<TextView>(R.id.default_clock)
        val lines = text.layout ?: return
        if (!isLarge()) {
            frame.translationY = 0f
            return
        }
        val digits = text.totalPaddingTop + text.top +
            (lines.getLineBaseline(0) - dp(LARGE_DIGIT_DP) +
                lines.getLineBaseline(lines.lineCount - 1)) / 2f
        val center =
            when {
                isCropped -> height / screen.scaleY / 2
                isLargeScreen -> screenSize.height / 2f - dp(LARGE_SCREEN_RISE_DP)
                else -> screenSize.height / 2f
            }
        frame.translationY = center - digits
    }

    /** What ClockStyle of SystemUI does with the size of a clock. */
    private fun scaleClock() {
        val size = secure(KEY_SIZE, 100).coerceIn(50, 150) / 100f
        style.pivotX = style.width / 2f
        // The height follows the size.
        style.pivotY = (frame.top + clock.height * size) / 2f
        style.scaleX = STYLE_SCALE
        style.scaleY = STYLE_SCALE
        clock.pivotX = clock.width / 2f
        clock.pivotY = 0f
        clock.scaleX = size
        clock.scaleY = size

        var grown = 1f
        val content = RectF()
        if (isLarge() && !fixedSize) {
            addContent(clock, content)
            content.set(
                clock.pivotX + (content.left - clock.pivotX) * size,
                content.top * size,
                clock.pivotX + (content.right - clock.pivotX) * size,
                content.bottom * size,
            )
        }
        if (!content.isEmpty) {
            content.offset(frame.left.toFloat(), 0f)
            val width = style.width.toFloat()
            val edge = dp(EDGE_DP)
            val room: Float
            if (abs(content.centerX() - width / 2) <= dp(CENTER_TOLERANCE_DP)) {
                frame.pivotX = content.centerX() - frame.left
                room = 2 * (min(content.centerX(), width - content.centerX()) - edge)
            } else if (content.centerX() < width / 2) {
                frame.pivotX = content.left - frame.left
                room = width - edge - content.left
            } else {
                frame.pivotX = content.right - frame.left
                room = content.right - edge
            }
            frame.pivotY = content.top
            grown =
                minOf(
                    MAX_GROWN,
                    room / content.width(),
                    screenSize.height * MAX_HEIGHT / content.height(),
                )
            if (grown < MIN_GROWN) grown = 1f
        }
        frame.scaleX = grown
        frame.scaleY = grown
    }

    /** Adds what is to be seen of [view] to [content], of a text only the text. */
    private fun addContent(view: View, content: RectF) {
        if (view.visibility != VISIBLE || view.width == 0 || view.height == 0) return
        if (view is ViewGroup && view.childCount > 0) {
            view.children.forEach { addContent(it, content) }
            if (view === clock || view.background == null) return
        }
        val rect = Rect(0, 0, view.width, view.height)
        val lines = (view as? TextView)?.layout
        if (view is TextView && lines != null) {
            val room = view.width - view.totalPaddingLeft - view.totalPaddingRight
            val widest = (0 until lines.lineCount).maxOfOrNull { lines.getLineWidth(it) } ?: 0f
            val width = min(room, widest.toInt())
            val isRtl =
                when (view.textAlignment) {
                    TEXT_ALIGNMENT_VIEW_START, TEXT_ALIGNMENT_VIEW_END ->
                        view.layoutDirection == LAYOUT_DIRECTION_RTL
                    else -> lines.getParagraphDirection(0) == Layout.DIR_RIGHT_TO_LEFT
                }
            val gravity =
                when (view.textAlignment) {
                    TEXT_ALIGNMENT_CENTER -> Gravity.CENTER_HORIZONTAL
                    TEXT_ALIGNMENT_VIEW_START, TEXT_ALIGNMENT_TEXT_START -> Gravity.START
                    TEXT_ALIGNMENT_VIEW_END, TEXT_ALIGNMENT_TEXT_END -> Gravity.END
                    else -> view.gravity
                }
            Gravity.apply(
                gravity and Gravity.RELATIVE_HORIZONTAL_GRAVITY_MASK or Gravity.FILL_VERTICAL,
                width,
                view.height,
                Rect(view.totalPaddingLeft, 0, view.totalPaddingLeft + room, view.height),
                rect,
                if (isRtl) LAYOUT_DIRECTION_RTL else LAYOUT_DIRECTION_LTR,
            )
        }
        if (view !== clock) {
            // The offset also takes the scroll of the view itself away, which the bounds do not
            // have. It is large for a centered text in a single line.
            rect.offset(view.scrollX, view.scrollY)
            (clock as ViewGroup).offsetDescendantRectToMyCoords(view, rect)
        }
        content.union(RectF(rect))
    }

    private fun isLarge() = secure(KEY_DYNAMIC_SIZE, 1) != 0

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun secure(key: String, default: Int) =
        Settings.Secure.getIntForUser(
            context.contentResolver, key, default, UserHandle.USER_CURRENT)

    private companion object {
        const val TAG = "LockScreenClockView"
        const val SYSTEMUI = "com.android.systemui"

        const val KEY_SIZE = "lock_screen_custom_clock_size_scale"
        const val KEY_MARGIN_TOP = "lock_screen_custom_clock_margin_top"
        const val KEY_MARGIN_START = "lock_screen_custom_clock_margin_start"
        const val KEY_DYNAMIC_SIZE = "lockscreen_use_double_line_clock"
        const val KEY_DUAL_SHADE = "dual_shade"
        const val KEY_SWAP_SIDES = "dual_shade_swap_sides"
        val KEYS =
            listOf(
                KEY_SIZE,
                KEY_MARGIN_TOP,
                KEY_MARGIN_START,
                KEY_DYNAMIC_SIZE,
                KEY_DUAL_SHADE,
                KEY_SWAP_SIDES,
            )

        // Where the lock screen has its clocks, which it draws a bit smaller.
        const val PADDING_DP = 16
        const val PADDING_START_DP = 26
        const val PADDING_END_DP = 18
        const val TOP_DP = 46
        const val TOP_LARGE_SCREEN_DP = 35
        const val STYLE_SCALE = .9f

        // The HyperOS clock and the two GoBold clocks ignore the start margin.
        val NO_MARGIN_START = setOf(45, 73, 74)

        // The part of the screen that has the clocks.
        const val CROPPED_HEIGHT = .7f

        // The clock of the system.
        const val SMALL_START_DP = 22
        const val SMALL_LETTER_SPACING = -.055f
        const val LARGE_SCREEN_RISE_DP = 27
        const val SMALL_TOP_DP = 56
        const val LARGE_DIGIT_DP = 131
        const val LARGE_LINE_GAP_DP = 12
        const val SMALL_DIGIT_DP = 57

        // The limits of ClockStyle for a clock that grows.
        const val MAX_GROWN = 1.35f
        const val MIN_GROWN = 1.08f
        const val MAX_HEIGHT = .4f
        const val EDGE_DP = 16
        const val CENTER_TOLERANCE_DP = 24
    }
}
