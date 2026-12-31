/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments.miscellaneous

import android.content.ContentResolver
import android.content.Context
import android.os.Bundle
import android.os.UserHandle
import android.provider.Settings
import android.util.AttributeSet
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.android.internal.logging.nano.MetricsProto.MetricsEvent
import com.android.settings.R
import com.android.settings.SettingsPreferenceFragment
import com.android.settings.search.BaseSearchIndexProvider
import com.android.settingslib.search.SearchIndexable
import com.android.settingslib.spa.framework.theme.SettingsTheme
import com.android.settingslib.widget.LayoutPreference
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Chooses how the last apps look when the back gesture is held. */
@SearchIndexable
class BackAppSwitcherSettings : SettingsPreferenceFragment() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        addPreferencesFromResource(R.xml.back_app_switcher_settings)
    }

    override fun getMetricsCategory() = MetricsEvent.AEONLAB

    companion object {
        @JvmField
        val SEARCH_INDEX_DATA_PROVIDER = BaseSearchIndexProvider(R.xml.back_app_switcher_settings)
    }
}

class BackAppSwitcherPreference(context: Context, attrs: AttributeSet?) :
    LayoutPreference(
        context,
        ComposeView(context).apply {
            setViewCompositionStrategy(
                ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent { SettingsTheme { StylePicker() } }
        },
    ) {
    init {
        key = "back_app_switcher_picker"
        isSelectable = false
    }
}

/** In the order of Settings.System.BACK_GESTURE_APP_SWITCHER, 0 is off. */
private enum class Style(@StringRes val title: Int, @StringRes val summary: Int) {
    CARDS(R.string.back_app_switcher_cards_title, R.string.back_app_switcher_cards_summary),
    CAPSULE(R.string.back_app_switcher_capsule_title, R.string.back_app_switcher_capsule_summary),
    FAN(R.string.back_app_switcher_fan_title, R.string.back_app_switcher_fan_summary),
    PREVIEWS(
        R.string.back_app_switcher_previews_title,
        R.string.back_app_switcher_previews_summary,
    );

    val value = ordinal + 1
}

private const val DEFAULT_DELAY = 100
private const val MIN_DELAY = 40
private const val MAX_DELAY = 400

private const val ALL_APPS = 0
private const val DEFAULT_COUNT = 3
private const val MIN_COUNT = 2
private const val MAX_COUNT = 10

private fun ContentResolver.read(key: String, fallback: Int) =
    Settings.System.getIntForUser(this, key, fallback, UserHandle.USER_CURRENT)

private fun ContentResolver.write(key: String, value: Int) {
    Settings.System.putIntForUser(this, key, value, UserHandle.USER_CURRENT)
}

/** The switch, a large preview of the chosen style, the four styles, how many apps and how long. */
@Composable
private fun StylePicker() {
    val resolver = LocalContext.current.contentResolver
    var current by remember {
        mutableIntStateOf(resolver.read(Settings.System.BACK_GESTURE_APP_SWITCHER, 0))
    }
    // The style that the switch brings back
    var last by remember { mutableIntStateOf(if (current > 0) current else Style.CARDS.value) }
    var delay by remember {
        mutableFloatStateOf(
            resolver
                .read(Settings.System.BACK_GESTURE_APP_SWITCHER_DELAY, DEFAULT_DELAY)
                .coerceIn(MIN_DELAY, MAX_DELAY)
                .toFloat()
        )
    }
    val savedCount = remember {
        resolver.read(Settings.System.BACK_GESTURE_APP_SWITCHER_COUNT, DEFAULT_COUNT)
    }
    var showAll by remember { mutableStateOf(savedCount == ALL_APPS) }
    // The number that comes back when not all are shown any more
    var count by remember {
        mutableIntStateOf(
            if (savedCount == ALL_APPS) DEFAULT_COUNT
            else savedCount.coerceIn(MIN_COUNT, MAX_COUNT)
        )
    }
    fun saveCount() =
        resolver.write(
            Settings.System.BACK_GESTURE_APP_SWITCHER_COUNT,
            if (showAll) ALL_APPS else count,
        )
    fun pick(value: Int) {
        current = value
        if (value > 0) last = value
        resolver.write(Settings.System.BACK_GESTURE_APP_SWITCHER, value)
    }
    val enabled = current > 0
    val shown = Style.entries[(if (enabled) current else last).coerceIn(1, Style.entries.size) - 1]
    val colors = MaterialTheme.colorScheme
    val card = RoundedCornerShape(28.dp)

    Column(
        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            modifier =
                Modifier.fillMaxWidth()
                    .clip(card)
                    .toggleable(value = enabled, role = Role.Switch) {
                        pick(if (it) last else 0)
                    },
            shape = card,
            color = if (enabled) colors.primaryContainer else colors.surfaceBright,
            contentColor = if (enabled) colors.onPrimaryContainer else colors.onSurface,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.back_app_switcher_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                Switch(checked = enabled, onCheckedChange = null)
            }
        }

        Surface(modifier = Modifier.fillMaxWidth(), shape = card, color = colors.surfaceBright) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StylePreview(shown, enabled, Modifier.size(200.dp, 274.dp))
                Text(stringResource(shown.title), style = MaterialTheme.typography.titleLarge)
                Text(
                    stringResource(shown.summary),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }

        Text(
            stringResource(R.string.back_app_switcher_style_header),
            style = MaterialTheme.typography.titleSmall,
            color = colors.primary,
            modifier = Modifier.padding(start = 16.dp, top = 8.dp),
        )
        Column(
            modifier = Modifier.selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Style.entries.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach {
                        StyleTile(it, current == it.value, Modifier.weight(1f)) { pick(it.value) }
                    }
                }
            }
        }

        Surface(modifier = Modifier.fillMaxWidth(), shape = card, color = colors.surfaceBright) {
            Column {
                Column(modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(R.string.back_app_switcher_count_title),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            if (showAll) stringResource(R.string.back_app_switcher_all)
                            else count.toString(),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.primary,
                        )
                    }
                    Text(
                        stringResource(R.string.back_app_switcher_count_summary),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                    )
                    Slider(
                        value = count.toFloat(),
                        onValueChange = { count = it.roundToInt() },
                        onValueChangeFinished = { saveCount() },
                        valueRange = MIN_COUNT.toFloat()..MAX_COUNT.toFloat(),
                        steps = MAX_COUNT - MIN_COUNT - 1,
                        enabled = enabled && !showAll,
                    )
                }
                Row(
                    modifier =
                        Modifier.fillMaxWidth()
                            .toggleable(value = showAll, enabled = enabled, role = Role.Switch) {
                                showAll = it
                                saveCount()
                            }
                            .padding(horizontal = 24.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.back_app_switcher_all_title),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            stringResource(R.string.back_app_switcher_all_summary),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    Switch(checked = showAll, onCheckedChange = null, enabled = enabled)
                }
            }
        }

        Surface(modifier = Modifier.fillMaxWidth(), shape = card, color = colors.surfaceBright) {
            Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.back_app_switcher_delay_title),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "${delay.roundToInt()} " +
                            stringResource(R.string.unit_milliseconds_short),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.primary,
                    )
                }
                Text(
                    stringResource(R.string.back_app_switcher_delay_summary),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
                Slider(
                    value = delay,
                    onValueChange = { delay = (it / 10f).roundToInt() * 10f },
                    onValueChangeFinished = {
                        resolver.write(
                            Settings.System.BACK_GESTURE_APP_SWITCHER_DELAY,
                            delay.roundToInt(),
                        )
                    },
                    valueRange = MIN_DELAY.toFloat()..MAX_DELAY.toFloat(),
                    enabled = enabled,
                )
                Row {
                    Text(
                        stringResource(R.string.back_app_switcher_faster),
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        stringResource(R.string.back_app_switcher_slower),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    }
}

@Composable
private fun StyleTile(
    style: Style,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(24.dp)
    Surface(
        modifier =
            modifier
                .clip(shape)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        shape = shape,
        color = if (selected) colors.primaryContainer else colors.surfaceBright,
        contentColor = if (selected) colors.onPrimaryContainer else colors.onSurface,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            StylePreview(style, false, Modifier.size(100.dp, 137.dp))
            Text(stringResource(style.title), style = MaterialTheme.typography.titleSmall)
        }
    }
}

/** A small phone that plays the gesture, or stands still with the menu open. */
@Composable
private fun StylePreview(style: Style, animated: Boolean, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val gesture =
        remember(style, animated) {
            PreviewGesture().also {
                // Far enough into the gesture that the menu is open
                if (!animated) repeat(118) { step -> it.step(1L + step * 16_000_000L) }
            }
        }
    var frame by remember(gesture) { mutableLongStateOf(0L) }
    LaunchedEffect(gesture) {
        while (animated) {
            withFrameNanos {
                gesture.step(it)
                frame = it
            }
        }
    }
    Canvas(modifier.clip(RoundedCornerShape(20.dp))) {
        // Draws again with every frame
        if (frame >= 0) drawPhone(style, gesture, colors)
    }
}

private class Spring(start: Float, private val stiffness: Float, damping: Float) {
    private val friction = 2 * damping * sqrt(stiffness)
    private var velocity = 0f
    var value = start
        private set

    var target = start

    fun step(seconds: Float) {
        repeat(4) {
            velocity += (stiffness * (target - value) - friction * velocity) * seconds / 4
            value += velocity * seconds / 4
        }
    }

    fun reset(to: Float) {
        value = to
        target = to
        velocity = 0f
    }
}

private class PreviewGesture {
    val opened = Spring(0f, 240f, 0.8f)
    val highlight = Spring(1f, 420f, 0.7f)
    val appeared = List(3) { Spring(0f, 260f, 0.66f) }
    val chosen = List(3) { Spring(0f, 420f, 0.62f) }
    val launched = Spring(0f, 150f, 1f)
    var finger = Offset.Zero
    var fingerAlpha = 0f
    var slot = 1

    private var time = 0f
    private var last = 0L

    fun step(nanos: Long) {
        val seconds = if (last == 0L) 0f else ((nanos - last) / 1e9f).coerceIn(0f, 0.034f)
        last = nanos
        time += seconds
        if (time > LENGTH) {
            time = 0f
            listOf(opened, launched).plus(appeared).plus(chosen).forEach { it.reset(0f) }
            highlight.reset(1f)
        }
        fun ramp(from: Float, to: Float): Float {
            val part = ((time - from) / (to - from)).coerceIn(0f, 1f)
            return part * part * (3 - 2 * part)
        }
        val offset = -ramp(1.95f, 2.25f) + ramp(2.8f, 3.1f) + ramp(3.55f, 3.85f)
        finger = Offset(4f + 62f * ramp(0.45f, 0.85f), CENTER + 46f * offset)
        fingerAlpha = ramp(0.35f, 0.5f) * (1f - ramp(4.4f, 4.5f))
        slot = (1 + offset).roundToInt()
        val holding = time in 1.2f..4.45f
        opened.target = if (holding) 1f else 0f
        launched.target = if (time > 4.5f) 1f else 0f
        highlight.target = slot.toFloat()
        for (i in 0..2) {
            if (holding && opened.value > 0.12f * abs(i - 1)) appeared[i].target = 1f
            chosen[i].target = if (holding && i == slot) 1f else 0f
            appeared[i].step(seconds)
            chosen[i].step(seconds)
        }
        opened.step(seconds)
        highlight.step(seconds)
        launched.step(seconds)
    }

    companion object {
        const val LENGTH = 6.2f
        const val WIDTH = 220f
        const val HEIGHT = 302f
        const val CENTER = 151f
    }
}

private fun DrawScope.drawPhone(style: Style, gesture: PreviewGesture, colors: ColorScheme) {
    val apps = listOf(colors.tertiary, colors.primary, colors.secondary)
    val open = gesture.opened.value.coerceAtLeast(0f)
    val shown = min(1f, open * 1.3f)
    // All sizes below are those of a phone 220 wide
    scale(size.width / PreviewGesture.WIDTH, pivot = Offset.Zero) {
        drawApp(Rect(0f, 0f, PreviewGesture.WIDTH, PreviewGesture.HEIGHT), colors.outline, colors)
        drawRect(
            Color.Black.copy(alpha = 0.3f * shown),
            size = Size(PreviewGesture.WIDTH, PreviewGesture.HEIGHT),
        )
        val places =
            when (style) {
                Style.CARDS -> drawRows(gesture, colors, apps, open, shown, 124f)
                Style.CAPSULE -> drawRows(gesture, colors, apps, open, shown, 52f)
                Style.FAN -> drawFan(gesture, colors, apps, open, shown)
                Style.PREVIEWS -> drawPreviews(gesture, colors, apps, shown)
            }
        val launch = gesture.launched.value.coerceIn(0f, 1f)
        if (launch > 0.001f) {
            val from = places[gesture.slot]
            val to = Rect(0f, 0f, PreviewGesture.WIDTH, PreviewGesture.HEIGHT)
            drawApp(from.moveTo(to, launch), apps[gesture.slot], colors, min(1f, launch * 5))
        }
        drawCircle(
            Color.White.copy(alpha = 0.55f * gesture.fingerAlpha),
            radius = 15f,
            center = gesture.finger,
        )
    }
}

private class Rect(val x: Float, val y: Float, val width: Float, val height: Float, val radius: Float = 0f) {
    fun moveTo(to: Rect, part: Float) =
        Rect(
            lerp(x, to.x, part),
            lerp(y, to.y, part),
            lerp(width, to.width, part),
            lerp(height, to.height, part),
            lerp(radius, to.radius, part),
        )
}

private fun DrawScope.fill(rect: Rect, color: Color, alpha: Float = 1f) =
    drawRoundRect(
        color,
        Offset(rect.x, rect.y),
        Size(rect.width, rect.height),
        CornerRadius(rect.radius),
        alpha = alpha.coerceIn(0f, 1f),
    )

/** An app with a title and some lines. */
private fun DrawScope.drawApp(rect: Rect, color: Color, colors: ColorScheme, alpha: Float = 1f) {
    fill(rect, lerp(colors.surfaceContainerLowest, color, 0.18f), alpha)
    val unit = rect.width / PreviewGesture.WIDTH
    fun part(x: Float, y: Float, width: Float, height: Float, strength: Float) {
        if ((y + height) * unit > rect.height - rect.radius / 2) return
        fill(
            Rect(rect.x + x * unit, rect.y + y * unit, width * unit, height * unit, height * unit / 2),
            color,
            alpha * strength,
        )
    }
    part(16f, 26f, 90f, 15f, 0.9f)
    for (i in 0..5) {
        val y = 62f + 40f * i
        part(16f, y, 26f, 26f, 0.5f)
        part(52f, y + 3f, 80f + 23f * (i % 3), 8f, 0.4f)
        part(52f, y + 16f, 60f + 31f * ((i + 1) % 3), 7f, 0.22f)
    }
}

private fun DrawScope.drawRows(
    gesture: PreviewGesture,
    colors: ColorScheme,
    apps: List<Color>,
    open: Float,
    shown: Float,
    width: Float,
): List<Rect> {
    val top = PreviewGesture.CENTER - 75f
    val left = 74f - 26f * (1f - open)
    val scale = 0.62f + 0.38f * open
    val height = 150f * scale
    val y = PreviewGesture.CENTER - height / 2
    fill(Rect(left, y, width * scale, height, 26f * scale), colors.surfaceContainer, 0.88f * shown)
    val row = y + (6f + 46f * gesture.highlight.value) * scale
    fill(
        Rect(left + 5f * scale, row + 1f, (width - 10f) * scale, 44f * scale, 22f * scale),
        colors.primaryContainer,
        shown,
    )
    return apps.indices.map { i ->
        val appear = gesture.appeared[i].value
        val choose = gesture.chosen[i].value
        val radius = 15f * (0.88f + 0.12f * choose)
        val push = if (width > 100f) 0f else 4f * choose
        val center = Offset(left + 26f - 12f * (1f - appear) + push, top + 6f + 46f * i + 23f)
        val alpha = (appear * shown).coerceIn(0f, 1f)
        drawCircle(apps[i], radius, center, alpha = alpha)
        val visible = choose.coerceIn(0f, 1f)
        if (width > 100f) {
            val text = lerp(colors.onSurface, colors.onPrimaryContainer, visible)
            fill(Rect(center.x + 25f, center.y - 4f, 42f + 8f * i, 8f, 4f), text, alpha * 0.8f)
        } else {
            drawLabel(center.x + 34f - 12f * (1f - visible), center.y, colors, visible * shown)
        }
        Rect(center.x - radius, center.y - radius, 2 * radius, 2 * radius, radius)
    }
}

private fun DrawScope.drawFan(
    gesture: PreviewGesture,
    colors: ColorScheme,
    apps: List<Color>,
    open: Float,
    shown: Float,
): List<Rect> {
    val middle = PreviewGesture.CENTER
    drawCircle(
        colors.surfaceContainer,
        128f * (0.3f + 0.7f * open),
        Offset(0f, middle),
        alpha = 0.88f * shown,
    )
    return apps.indices.map { i ->
        val appear = gesture.appeared[i].value
        val choose = gesture.chosen[i].value
        val angle = Math.toRadians(48.0 * (i - 1)).toFloat()
        val distance = (86f + 8f * choose) * appear
        val center = Offset(cos(angle) * distance, middle + sin(angle) * distance)
        val radius = (21f * (0.4f + 0.45f * appear + 0.15f * choose)).coerceAtLeast(0f)
        val ring = choose.coerceIn(0f, 1f) * shown
        drawCircle(colors.primaryContainer, radius + 5f, center, alpha = ring)
        drawCircle(apps[i], radius, center, alpha = (appear * shown).coerceIn(0f, 1f))
        val visible = choose.coerceIn(0f, 1f)
        drawLabel(center.x + 28f - 10f * (1f - visible), center.y, colors, visible * shown)
        Rect(center.x - radius, center.y - radius, 2 * radius, 2 * radius, radius)
    }
}

private fun DrawScope.drawPreviews(
    gesture: PreviewGesture,
    colors: ColorScheme,
    apps: List<Color>,
    shown: Float,
): List<Rect> {
    drawRect(
        colors.surfaceContainer,
        size = Size(PreviewGesture.WIDTH, PreviewGesture.HEIGHT),
        alpha = 0.6f * shown,
    )
    val places =
        apps.indices.map { i ->
            val appear = gesture.appeared[i].value
            val offset = i - gesture.highlight.value
            val distance = abs(offset).coerceAtMost(1.6f)
            val scale = (1.04f - 0.22f * distance) * (0.7f + 0.3f * appear)
            val width = 96f * scale
            val height = 140f * scale
            val x = 128f - 34f * (1f - appear) - 6f * distance
            val y = PreviewGesture.CENTER + offset * 74f
            Rect(x - width / 2, y - height / 2, width, height, 15f * scale)
        }
    // The chosen one is on top
    apps.indices
        .sortedByDescending { abs(it - gesture.highlight.value) }
        .forEach { drawApp(places[it], apps[it], colors, gesture.appeared[it].value * shown) }
    return places
}

private fun DrawScope.drawLabel(x: Float, y: Float, colors: ColorScheme, alpha: Float) {
    fill(Rect(x, y - 13f, 58f, 26f, 13f), colors.surfaceContainer, alpha)
    fill(Rect(x + 11f, y - 4f, 36f, 8f, 4f), colors.onSurface, alpha * 0.8f)
}
