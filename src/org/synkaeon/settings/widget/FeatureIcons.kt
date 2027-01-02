/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.widget

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.CallToAction
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Flare
import androidx.compose.material.icons.rounded.Gradient
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LinearScale
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Power
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.graphics.vector.toPath
import kotlin.math.absoluteValue

/** The Material icon of the feature with the preference key [key]. */
internal fun featureIcon(key: String?): ImageVector = when (key) {
    // Lock screen
    "lock_screen_editor" -> Icons.Rounded.Edit
    "clock_styles_settings" -> Icons.Rounded.Schedule
    "create_my_widget", "lockscreen_widgets_enabled" -> Icons.Rounded.Widgets
    "now_playing_saved_songs" -> Icons.Rounded.Favorite
    "edge_light_enabled" -> Icons.Rounded.Flare
    "ls_media_art_enabled" -> Icons.Rounded.Album
    "lockscreen_pulse_enabled" -> Icons.Rounded.GraphicEq
    "charging_animation_enabled" -> Icons.Rounded.BatteryChargingFull
    "charging_plug_theme" -> Icons.Rounded.Power
    "lockscreen_custom_clock_style" -> Icons.Rounded.Watch
    "depth_wallpaper_enabled" -> Icons.Rounded.Layers
    // The settings of the weather service have no key
    null -> Icons.Rounded.WbSunny
    // Status bar
    "ax_dynamic_bar_enabled" -> Icons.Rounded.NotificationsActive
    "status_bar_show_dynamic_island" -> Icons.Rounded.CallToAction
    "cutout_progress_enabled" -> Icons.Rounded.DataUsage
    "network_traffic_enabled" -> Icons.Rounded.SwapVert
    "signal_icons" -> Icons.Rounded.SignalCellularAlt
    "wifi_icons" -> Icons.Rounded.Wifi
    "clock" -> Icons.Rounded.AccessTime
    "status_bar_battery_theme" -> Icons.Rounded.BatteryFull
    "statusbar_battery_bar" -> Icons.Rounded.LinearScale
    "dynamic_bar_lyrics_settings" -> Icons.Rounded.Lyrics
    "dynamic_bar_guide" -> Icons.Rounded.Info
    // Quick settings
    "status_bar_custom_header" -> Icons.Rounded.Image
    "qs_panel_style_page" -> Icons.Rounded.Style
    "shade_layout" -> Icons.Rounded.ViewAgenda
    "qs_layout_columns_rows" -> Icons.Rounded.GridView
    // Themes
    "system_font" -> Icons.Rounded.TextFields
    "persist.sys.ax_emoji_style" -> Icons.Rounded.EmojiEmotions
    "monet_settings" -> Icons.Rounded.Palette
    "gradient_settings" -> Icons.Rounded.Gradient
    "liquid_glass_settings" -> Icons.Rounded.WaterDrop
    "coloros_experience_settings" -> Icons.Rounded.AutoAwesome
    "volume_panel_style_settings" -> Icons.AutoMirrored.Rounded.VolumeUp
    "icon_pack", "liquid_glass_tab_bars_apps" -> Icons.Rounded.Apps
    "android.theme.customization.adaptive_icon_shape" -> Icons.Rounded.Category
    "android.theme.customization.navbar" -> Icons.Rounded.Navigation
    "udfps_icon", "udfps_animation" -> Icons.Rounded.Fingerprint
    "boot_animation" -> Icons.Rounded.PlayCircle
    "lock_glymps_enabled" -> Icons.Rounded.Collections
    "wallpaper_settings" -> Icons.Rounded.Wallpaper
    // Power menu and miscellaneous
    "power_menu_actions" -> Icons.Rounded.PowerSettingsNew
    "spoofing" -> Icons.Rounded.Shield
    "smart_pixel_filter_enabled" -> Icons.Rounded.Grain
    "default_usb_configuration" -> Icons.Rounded.Usb
    "default_launcher_settings" -> Icons.Rounded.Home
    else -> Icons.Rounded.Tune
}

/** A shape for the badge of the feature [key], always the same one. */
internal fun featureShape(key: String?): Int = 1 + (key.hashCode() % 7).absoluteValue

/** Draws a single coloured [icon] of Compose where a View needs a drawable. */
internal class ImageVectorDrawable(private val icon: ImageVector) : Drawable() {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val source = Path().apply { addNodes(icon.root, this) }
    private val matrix = Matrix()
    private val scaled = Path()

    private fun addNodes(group: VectorGroup, target: Path) {
        for (node in group) when (node) {
            is VectorPath -> target.addPath(node.pathData.toPath().asAndroidPath())
            is VectorGroup -> addNodes(node, target)
        }
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        matrix.setScale(b.width() / icon.viewportWidth, b.height() / icon.viewportHeight)
        matrix.postTranslate(b.left.toFloat(), b.top.toFloat())
        if (icon.autoMirror && layoutDirection == android.util.LayoutDirection.RTL) {
            matrix.postScale(-1f, 1f, b.exactCenterX(), b.exactCenterY())
        }
        source.transform(matrix, scaled)
        canvas.drawPath(scaled, paint)
    }

    override fun setTint(tintColor: Int) {
        paint.color = tintColor
        invalidateSelf()
    }

    override fun getIntrinsicWidth() = SIZE

    override fun getIntrinsicHeight() = SIZE

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT

    private companion object {
        // Large enough for fitCenter to scale it to the view it is in.
        const val SIZE = 96
    }
}
