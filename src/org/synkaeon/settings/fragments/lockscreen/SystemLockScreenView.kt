/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments.lockscreen

import android.app.WallpaperColors
import android.content.Context
import android.graphics.PixelFormat
import android.graphics.Point
import android.graphics.Rect
import android.net.Uri
import android.os.Bundle
import android.os.Message
import android.os.RemoteException
import android.util.AttributeSet
import android.util.Log
import android.view.SurfaceControlViewHost
import android.view.SurfaceView
import android.view.View
import android.view.ViewTreeObserver
import com.android.settingslib.utils.ThreadUtils
import org.json.JSONException
import org.json.JSONObject

/**
 * The lock screen as SystemUI draws it, without the wallpaper, to lie over a picture of it. It is
 * see-through and takes no touches, so what is below still scrolls.
 *
 * It is drawn above the window of the page, so it only shows while nothing of the page can cover it.
 * [onShownChanged] tells when a preview that the page draws itself has to stand in: always, if
 * SystemUI gives none.
 *
 * With [showBelowWindow] it lies below the window instead, for a page that puts things in front of
 * the lock screen and never covers or scrolls it.
 */
class SystemLockScreenView(context: Context, attrs: AttributeSet?) : SurfaceView(context, attrs) {

    var onShownChanged: ((Boolean) -> Unit)? = null

    /** Hides the preview while the page moves the picture or covers it. */
    var isHeldBack = false
        set(value) {
            if (field == value) return
            field = value
            updateShown()
        }

    private var style: Map<String, String>? = null
    private var extras: Extras = Extras()
    private var isBelowWindow = false
    private var callback: Message? = null
    private var surfacePackage: SurfaceControlViewHost.SurfacePackage? = null
    /** Only the answer to the last request counts. */
    private var request = 0
    private var isReady = false
    private var isShownNow = false
    private val visibleRect = Rect()

    private val scrollListener = ViewTreeObserver.OnScrollChangedListener { updateShown() }
    private val ready = Runnable {
        isReady = true
        updateShown()
    }

    init {
        setZOrderOnTop(true)
        holder.setFormat(PixelFormat.TRANSPARENT)
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        alpha = 0f
    }

    /**
     * What a request has beside the settings: the [colors] of a wallpaper that is not set yet, and
     * the [clockFace] of Google that is not chosen yet, as the picker stores it.
     */
    data class Extras(val colors: WallpaperColors? = null, val clockFace: String? = null)

    /** Lies below the window and above other surfaces there. Call it before the view is attached. */
    fun showBelowWindow() {
        isBelowWindow = true
        setZOrderOnTop(false)
        setZOrderMediaOverlay(true)
        alpha = 1f
    }

    /** Shows the lock screen with [values], by the name of the setting, over the stored ones. */
    @JvmOverloads
    fun show(values: Map<String, String>, newExtras: Extras = Extras()) {
        if (values == style && newExtras == extras) return
        style = values
        if (newExtras != extras) {
            // They are only read when SystemUI starts to draw
            extras = newExtras
            close()
        }
        val message = callback
        if (message == null) {
            open()
            return
        }
        try {
            message.replyTo.send(
                Message.obtain().apply {
                    what = MESSAGE_ID_STYLE
                    data = Bundle().apply { putBundle(KEY_STYLE, bundleOf(values)) }
                }
            )
            waitUntilDrawn()
        } catch (e: RemoteException) {
            Log.w(TAG, "The preview of SystemUI has ended", e)
            close()
            open()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        viewTreeObserver.addOnScrollChangedListener(scrollListener)
    }

    override fun onDetachedFromWindow() {
        viewTreeObserver.removeOnScrollChangedListener(scrollListener)
        close()
        super.onDetachedFromWindow()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == View.VISIBLE) open() else close()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        close()
        post { open() }
    }

    private fun open() {
        val values = style ?: return
        if (callback != null || !isAttachedToWindow || windowVisibility != View.VISIBLE) return
        val token = hostToken ?: return
        if (width == 0 || height == 0 || !hasScreenRatio()) return
        val bundle =
            Bundle().apply {
                putBinder("host_token", token)
                putInt("width", width)
                putInt("height", height)
                putInt("display_id", context.displayId)
                putBundle(KEY_STYLE, bundleOf(values))
                putExtras(this, extras)
            }
        val number = ++request
        val resolver = context.applicationContext.contentResolver
        // Not post(), which a detached view keeps to itself: the preview has to be ended
        val mainExecutor = context.mainExecutor
        ThreadUtils.postOnBackgroundThread(Runnable {
            val answer =
                try {
                    resolver.call(PROVIDER, "get_preview", null, bundle)
                } catch (e: RuntimeException) {
                    Log.w(TAG, "No preview from SystemUI", e)
                    null
                }
            mainExecutor.execute { onAnswer(number, values, answer) }
        })
    }

    private fun onAnswer(number: Int, values: Map<String, String>, answer: Bundle?) {
        val newPackage =
            answer?.getParcelable(
                "surface_package",
                SurfaceControlViewHost.SurfacePackage::class.java,
            )
        val newCallback = answer?.getParcelable("callback", Message::class.java)
        if (newPackage == null || newCallback?.replyTo == null) return
        if (number != request || !isAttachedToWindow) {
            end(newPackage, newCallback)
            return
        }
        surfacePackage = newPackage
        callback = newCallback
        setChildSurfacePackage(newPackage)
        waitUntilDrawn()
        // The page moved on while SystemUI was drawing
        val latest = style
        if (latest != null && latest != values) {
            style = null
            show(latest, extras)
        }
    }

    private fun close() {
        request++
        removeCallbacks(ready)
        isReady = false
        updateShown()
        callback?.let { end(surfacePackage, it) }
        callback = null
        surfacePackage = null
    }

    private fun end(surface: SurfaceControlViewHost.SurfacePackage?, callback: Message) {
        try {
            callback.replyTo.send(Message.obtain().apply { what = MESSAGE_ID_END })
        } catch (e: RemoteException) {
            // It has ended already
        }
        surface?.release()
    }

    /** SystemUI does not tell when the picture has changed. */
    private fun waitUntilDrawn() {
        // Below the window it stays, so a change does not flicker
        if (isBelowWindow && isShownNow) return
        removeCallbacks(ready)
        isReady = false
        updateShown()
        postDelayed(ready, DRAW_TIME_MS)
    }

    private fun updateShown() {
        val show = isReady && !isHeldBack && isWholeInSight()
        if (show == isShownNow) return
        isShownNow = show
        if (!isBelowWindow) alpha = if (show) 1f else 0f
        onShownChanged?.invoke(show)
    }

    private fun isWholeInSight() =
        isBelowWindow ||
            getGlobalVisibleRect(visibleRect) &&
                visibleRect.width() == width &&
                visibleRect.height() == height

    /** SystemUI draws the screen as it is held now, and the picture always stands on a phone. */
    private fun hasScreenRatio(): Boolean {
        val screen = Point()
        context.display.getRealSize(screen)
        return (screen.x > screen.y) == (width > height)
    }

    private fun bundleOf(values: Map<String, String>) =
        Bundle().apply { for ((key, value) in values) putString(key, value) }

    private fun putExtras(request: Bundle, extras: Extras) {
        extras.colors?.let { request.putParcelable("wallpaper_colors", it) }
        val face = extras.clockFace ?: return
        try {
            val json = JSONObject(face)
            val id = json.optString("clockId").ifEmpty { return }
            request.putString("clock_id", id)
            if (!json.isNull("seedColor")) request.putInt("seed_color", json.getInt("seedColor"))
            val axes = json.optJSONArray("axes") ?: return
            val style = Bundle()
            for (i in 0 until axes.length()) {
                val axis = axes.getJSONObject(i)
                style.putFloat(axis.getString("key"), axis.getDouble("value").toFloat())
            }
            request.putBundle("clock_style", style)
        } catch (e: JSONException) {
            Log.w(TAG, "Not a clock of the picker", e)
        }
    }

    private companion object {
        const val TAG = "SystemLockScreenView"
        val PROVIDER: Uri = Uri.parse("content://com.android.systemui.customization")

        // LockscreenPreviewStyle of SystemUI
        const val KEY_STYLE = "synkaeon_lockscreen_style"
        const val MESSAGE_ID_STYLE = 5102

        /** Any number that SystemUI does not know ends the preview. */
        const val MESSAGE_ID_END = 0

        const val DRAW_TIME_MS = 250L
    }
}
