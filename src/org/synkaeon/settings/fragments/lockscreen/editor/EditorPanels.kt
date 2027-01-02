/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

@file:OptIn(ExperimentalLayoutApi::class)

package org.synkaeon.settings.fragments.lockscreen.editor

import android.Manifest
import android.content.Context
import android.hardware.display.AmbientDisplayConfiguration
import android.util.Size
import android.view.View
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.android.settings.R
import com.android.settings.security.LockscreenDashboardFragment
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.synkaeon.settings.fragments.lockscreen.ClockStyles
import org.synkaeon.settings.fragments.lockscreen.ClockUtils
import org.synkaeon.settings.fragments.lockscreen.CustomClockPreview
import org.synkaeon.settings.fragments.lockscreen.LockScreen
import org.synkaeon.settings.fragments.lockscreen.LockScreenClockView
import org.synkaeon.settings.fragments.lockscreen.LockScreenWidgets
import org.synkaeon.settings.fragments.lockscreen.ShortcutStyleSettings
import org.synkaeon.settings.fragments.lockscreen.WallpaperDepth
import org.synkaeon.settings.fragments.miscellaneous.ExpressiveConfirmDialog
import org.synkaeon.settings.fragments.miscellaneous.ExpressiveCorners
import org.synkaeon.settings.fragments.miscellaneous.ExpressiveNavRow
import org.synkaeon.settings.fragments.miscellaneous.ExpressiveRow
import org.synkaeon.settings.fragments.miscellaneous.ExpressiveSwitchRow
import org.synkaeon.settings.fragments.miscellaneous.ExpressiveTextButton
import org.synkaeon.settings.fragments.miscellaneous.SectionTitle
import org.synkaeon.settings.fragments.miscellaneous.expressiveVerticalScroll
import org.synkaeon.settings.fragments.notifications.Notifications
import org.synkaeon.settings.fragments.themes.Wallpaper
import org.synkaeon.settings.preferences.LockClockFonts
import org.synkaeon.settings.preferences.PickerOption
import org.synkaeon.settings.preferences.pickerClockText
import org.synkaeon.settings.preferences.showPickerDialog
import org.synkaeon.settings.preferences.showTextInputDialog
import org.synkaeon.settings.utils.ClockColorPickerDialog
import org.synkaeon.settings.utils.SettingKey

internal fun hasAod(context: Context) = AmbientDisplayConfiguration(context).alwaysOnAvailable()

/** The controls of [tab], which scroll on their own. */
@Composable
internal fun ColumnScope.EditorPanel(
    viewModel: EditorViewModel,
    tab: EditorTab,
    onOpenPage: OpenPage,
    onOpenPicker: () -> Unit,
) {
    // Each tab starts at its top
    key(tab) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .expressiveVerticalScroll(rememberScrollState())
                .padding(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (!viewModel.isReady) return@Column
            when (tab) {
                EditorTab.LOOKS -> LooksPanel(viewModel)
                EditorTab.CLOCK -> ClockPanel(viewModel, onOpenPage)
                EditorTab.WALLPAPER -> WallpaperPanel(viewModel, onOpenPage, onOpenPicker)
                EditorTab.WIDGETS -> WidgetsPanel(viewModel, onOpenPage)
                EditorTab.NOTIFICATIONS -> {
                    Options(viewModel, EditorOptions.NOTIFICATIONS)
                    MoreOptions {
                        Page(R.string.notifications_title) {
                            onOpenPage(Notifications::class.java, R.string.notifications_title)
                        }
                        Page(R.string.lock_editor_system_lock_screen) {
                            onOpenPage(
                                LockscreenDashboardFragment::class.java,
                                R.string.lockscreen_settings_title)
                        }
                    }
                }
                EditorTab.AOD -> {
                    Options(viewModel, EditorOptions.AOD)
                    MoreOptions {
                        // The picture for the always-on display is chosen there
                        Page(R.string.ls_clock_title) {
                            onOpenPage(ClockStyles::class.java, R.string.ls_clock_title)
                        }
                        Page(R.string.lock_editor_system_lock_screen) {
                            onOpenPage(
                                LockscreenDashboardFragment::class.java,
                                R.string.lockscreen_settings_title)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LooksPanel(viewModel: EditorViewModel) {
    val context = LocalContext.current
    val selected = viewModel.looks.firstOrNull { it.id == viewModel.selectedLook }
    var deletes by rememberSaveable { mutableStateOf<String?>(null) }

    Title(R.string.lock_editor_templates)
    LookRow(viewModel, viewModel.templates)

    Title(R.string.lock_editor_my_looks)
    if (viewModel.looks.isNotEmpty()) LookRow(viewModel, viewModel.looks)
    FlowRow(
        modifier = Modifier.padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ExpressiveTextButton(
            enabled = viewModel.canSave && !viewModel.isBusy,
            onClick = {
                askName(context, R.string.lock_editor_save_look, null) { viewModel.saveLook(it) }
            },
        ) { Text(stringResource(R.string.lock_editor_save_look)) }
        if (selected?.kind == Look.Kind.SAVED) {
            ExpressiveTextButton(
                enabled = !viewModel.isBusy,
                onClick = {
                    askName(context, R.string.lock_editor_rename, selected.name) {
                        viewModel.renameLook(selected.id, it)
                    }
                },
            ) { Text(stringResource(R.string.lock_editor_rename)) }
        }
        if (selected != null) {
            ExpressiveTextButton(
                enabled = !viewModel.isBusy,
                onClick = { deletes = selected.id },
            ) { Text(stringResource(R.string.lock_editor_delete)) }
        }
    }
    Text(
        text = stringResource(
            if (viewModel.canSave) R.string.lock_editor_looks_info
            else R.string.lock_editor_looks_full, LookStore.MAX_SAVED),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
    )

    deletes?.let { id ->
        ExpressiveConfirmDialog(
            title = stringResource(R.string.lock_editor_delete_title),
            message = stringResource(R.string.lock_editor_delete_message),
            confirmText = stringResource(R.string.lock_editor_delete),
            onConfirm = { viewModel.deleteLook(id) },
            onDismiss = { deletes = null },
            destructive = true,
        )
    }
}

private fun askName(context: Context, title: Int, name: String?, onName: (String) -> Unit) {
    showTextInputDialog(
        context = context,
        title = context.getString(title),
        message = null,
        initialText = name,
        confirmText = context.getString(R.string.lock_editor_save),
        dismissText = context.getString(android.R.string.cancel),
        allowEmpty = false,
        placeholder = context.getString(R.string.lock_editor_look_name),
    ) { onName(it.trim()) }
}

@Composable
private fun LookRow(viewModel: EditorViewModel, looks: List<Look>) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(looks, key = { it.id }) { look ->
            val name = if (look.kind == Look.Kind.BEFORE) {
                stringResource(R.string.lock_look_before)
            } else {
                look.name
            }
            PictureCard(
                name = name,
                clock = look.values[EditorOptions.CLOCK_STYLE]?.toIntOrNull() ?: 0,
                isSelected = look.id == viewModel.selectedLook,
                wallpaper = rememberThumbnail(look.wallpaper, viewModel.wallpaperGeneration),
                onClick = { viewModel.choose(look) },
            )
        }
    }
}

/** A small picture of [wallpaper], or of the one that is set if that is null. */
@Composable
private fun rememberThumbnail(wallpaper: LookWallpaper?, generation: Int): ImageBitmap? {
    val context = LocalContext.current
    val image by produceState<ImageBitmap?>(null, wallpaper, generation) {
        value = withContext(Dispatchers.IO) {
            EditorPictureLoader(context.applicationContext)
                .load(wallpaper, null, THUMBNAIL_SIZE).wallpaper?.asImageBitmap()
        }
    }
    return image
}

/** A clock on a wallpaper with its name. */
@Composable
private fun PictureCard(
    name: String,
    clock: Int,
    isSelected: Boolean,
    wallpaper: ImageBitmap?,
    onClick: () -> Unit,
) {
    val definition = remember(clock) {
        ClockUtils.CLOCKS.firstOrNull { it.id == clock } ?: ClockUtils.CLOCKS.first()
    }
    Card(
        onClick = onClick,
        modifier = Modifier.width(104.dp).semantics { selected = isSelected },
        shape = ExpressiveCorners.single,
        border = if (isSelected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceBright),
    ) {
        Box(modifier = Modifier.fillMaxWidth().aspectRatio(.8f)) {
            if (wallpaper != null) {
                Image(
                    bitmap = wallpaper,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            }
            key(definition.id) {
                AndroidView(
                    factory = {
                        LockScreenClockView(it, definition, isCropped = true).apply {
                            importantForAccessibility =
                                View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                            descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Text(
            text = name,
            style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().padding(8.dp),
        )
    }
}

@Composable
private fun ClockPanel(viewModel: EditorViewModel, onOpenPage: OpenPage) {
    val context = LocalContext.current
    val style = viewModel.clockStyle
    // Null stands for the favorites
    var group by rememberSaveable {
        mutableStateOf(if (style in viewModel.favorites) null else ClockGroup.of(style))
    }
    val clocks = group?.clocks ?: ClockUtils.CLOCKS.filter { it.id in viewModel.favorites }
    val wallpaper = rememberThumbnail(viewModel.wallpaper, viewModel.wallpaperGeneration)

    Chips(
        labels = listOf(stringResource(R.string.lock_editor_clocks_favorites)) +
            ClockGroup.entries.map { stringResource(it.title) },
        selected = group?.let { it.ordinal + 1 } ?: 0,
        modifier = Modifier.padding(horizontal = 16.dp),
    ) { group = ClockGroup.entries.getOrNull(it - 1) }
    if (clocks.isEmpty()) {
        Text(
            text = stringResource(R.string.lock_editor_no_favorites),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
        )
    }
    key(group) {
        val list = rememberLazyListState()
        LaunchedEffect(Unit) {
            clocks.indexOfFirst { it.id == style }.takeIf { it > 0 }?.let { list.scrollToItem(it) }
        }
        LazyRow(
            state = list,
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(clocks, key = { it.id }) { clock ->
                PictureCard(
                    name = clock.name,
                    clock = clock.id,
                    isSelected = clock.id == style,
                    wallpaper = wallpaper,
                    onClick = { viewModel.set(EditorOptions.CLOCK_STYLE, clock.id.toString()) },
                )
            }
        }
    }

    val isFavorite = style in viewModel.favorites
    val favoriteLabel = stringResource(R.string.lock_editor_favorite)
    Inset {
        ExpressiveRow(
            title = ClockUtils.clockNameForId(style).orEmpty(),
            trailing = {
                IconToggleButton(
                    checked = isFavorite,
                    onCheckedChange = { viewModel.toggleFavorite(style) },
                    modifier = Modifier.semantics { contentDescription = favoriteLabel },
                ) {
                    Icon(
                        if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = null,
                    )
                }
            },
        )
    }
    if (viewModel.canChangeFont) {
        val title = stringResource(R.string.themes_lock_screen_clock_font_title)
        Inset {
            ExpressiveNavRow(
                title = title,
                summary = LockClockFonts.label(context, viewModel.font),
                onClick = {
                    val fonts = LockClockFonts.packages(context)
                    val time = pickerClockText(context)
                    context.showPickerDialog(
                        title = title,
                        options = fonts.map { LockClockFonts.pickerOption(context, it, time) },
                        selectedIndex = fonts.indexOf(viewModel.font),
                    ) {
                        viewModel.chooseFont(fonts[it])
                        true
                    }
                },
            )
        }
        if (viewModel.hasOtherFont) {
            Text(
                text = stringResource(R.string.lock_editor_font_info),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
        }
    }
    Options(viewModel, EditorOptions.CLOCK)
    MoreOptions {
        Page(R.string.lockscreen_custom_clock_style_title) {
            onOpenPage(
                CustomClockPreview::class.java, R.string.lockscreen_custom_clock_style_title)
        }
    }
}

@Composable
private fun WallpaperPanel(
    viewModel: EditorViewModel,
    onOpenPage: OpenPage,
    onOpenPicker: () -> Unit,
) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) {
        if (it != null) viewModel.chooseWallpaper(it)
    }
    val storage =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    Inset {
        ExpressiveNavRow(
            title = stringResource(R.string.lock_editor_choose_picture),
            summary = stringResource(R.string.lock_editor_choose_picture_summary),
            enabled = !viewModel.isBusy,
            onClick = { picker.launch("image/*") },
        )
    }
    Options(viewModel, EditorOptions.DEPTH) { key, value ->
        val needsStorage = key == EditorOptions.DEPTH_ENABLED && value == "1" &&
            !viewModel.canCutOut
        if (needsStorage) storage.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
    }
    MoreOptions {
        Page(R.string.lock_editor_wallpaper_picker, onOpenPicker)
        Page(R.string.depthwall_wallpaper_enabled_title) {
            onOpenPage(WallpaperDepth::class.java, R.string.depthwall_wallpaper_enabled_title)
        }
        Page(R.string.wallpaper_styles_title) {
            onOpenPage(Wallpaper::class.java, R.string.wallpaper_styles_title)
        }
    }
}

@Composable
private fun WidgetsPanel(viewModel: EditorViewModel, onOpenPage: OpenPage) {
    Options(viewModel, EditorOptions.WIDGETS)
    if (viewModel.valueOf(EditorOptions.WIDGETS_ENABLED) == "1") {
        for (slot in WidgetSlot.entries) WidgetSlotRow(viewModel, slot)
    }
    Options(viewModel, EditorOptions.SHORTCUTS)
    MoreOptions {
        Page(R.string.lockscreen_widgets_title) {
            onOpenPage(LockScreenWidgets::class.java, R.string.lockscreen_widgets_title)
        }
        Page(R.string.lockscreen_shortcut_style_title) {
            onOpenPage(
                ShortcutStyleSettings::class.java, R.string.lockscreen_shortcut_style_title)
        }
        Page(R.string.lock_screen_title) {
            onOpenPage(LockScreen::class.java, R.string.lock_screen_title)
        }
    }
}

@Composable
private fun WidgetSlotRow(viewModel: EditorViewModel, slot: WidgetSlot) {
    val context = LocalContext.current
    val title = stringResource(slot.title)
    val names = stringArrayResource(R.array.widget_entries)
    val values = stringArrayResource(R.array.widget_values)
    val index = values.indexOf(slot.read(viewModel.valueOf(slot.setting))).coerceAtLeast(0)
    Inset {
        ExpressiveNavRow(
            title = title,
            summary = names[index],
            onClick = {
                context.showPickerDialog(
                    title = title,
                    options = names.map { PickerOption(it) },
                    selectedIndex = index,
                ) {
                    viewModel.set(
                        slot.setting, slot.write(viewModel.valueOf(slot.setting), values[it]))
                    true
                }
            },
        )
    }
}

/** The controls that [options] has now. [onSet] hears what the user changes. */
@Composable
private fun Options(
    viewModel: EditorViewModel,
    options: List<EditorOption>,
    onSet: (SettingKey, String) -> Unit = { _, _ -> },
) {
    val valueOf: ValueOf = viewModel::valueOf
    for (option in options) {
        if (!option.isShown(valueOf)) continue
        val value = valueOf(option.key) ?: option.default
        val set = { new: String ->
            viewModel.set(option.key, new)
            onSet(option.key, new)
        }
        key(option.key) {
            Inset {
                when (option) {
                    is EditorOption.Toggle ->
                        ExpressiveSwitchRow(
                            titleText = stringResource(option.title),
                            summaryText = stringResource(option.summary),
                            isChecked = value != "0",
                            onChange = { set(if (it) "1" else "0") },
                        )
                    is EditorOption.Choice -> ChoiceOption(option, value, set)
                    is EditorOption.Number -> NumberOption(option, value, set)
                    is EditorOption.Color -> ColorOption(option, value, set)
                }
            }
        }
    }
}

@Composable
private fun ChoiceOption(option: EditorOption.Choice, value: String, onSet: (String) -> Unit) {
    val values = stringArrayResource(option.values)
    OptionCard {
        Text(stringResource(option.title), style = MaterialTheme.typography.titleMedium)
        Chips(
            labels = stringArrayResource(option.entries).toList(),
            selected = values.indexOf(value),
        ) { onSet(values[it]) }
    }
}

@Composable
private fun NumberOption(option: EditorOption.Number, value: String, onSet: (String) -> Unit) {
    val title = stringResource(option.title)
    val number = (value.toIntOrNull() ?: option.default.toInt()).coerceIn(option.range)
    val text = "$number ${option.unit}"
    OptionCard {
        Row {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            Text(
                text,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Slider(
            value = number.toFloat(),
            onValueChange = { new ->
                new.roundToInt().let { if (it != number) onSet(it.toString()) }
            },
            valueRange = option.range.first.toFloat()..option.range.last.toFloat(),
            modifier = Modifier.semantics {
                contentDescription = title
                stateDescription = text
            },
        )
    }
}

@Composable
private fun ColorOption(option: EditorOption.Color, value: String, onSet: (String) -> Unit) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    val title = stringResource(option.title)
    val color = value.toIntOrNull() ?: option.default.toInt()
    val hex = String.format("%06X", color and 0xFFFFFF)
    ExpressiveRow(
        title = title,
        summary = "#$hex",
        onClick = { isOpen = true },
        trailing = {
            Box(
                Modifier
                    .size(32.dp)
                    .background(Color(color), CircleShape)
                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape))
        },
    )
    if (isOpen) {
        ClockColorPickerDialog(
            initialColor = hex,
            title = title,
            onDismiss = { isOpen = false },
            onColorSelected = {
                onSet((it.toArgb() or 0xFF000000.toInt()).toString())
                isOpen = false
            },
        )
    }
}

@Composable
private fun Chips(
    labels: List<String>,
    selected: Int,
    modifier: Modifier = Modifier,
    onSelect: (Int) -> Unit,
) {
    FlowRow(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEachIndexed { index, label ->
            FilterChip(
                selected = index == selected,
                onClick = { onSelect(index) },
                label = { Text(label) },
            )
        }
    }
}

@Composable
private fun OptionCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = ExpressiveCorners.single,
        color = MaterialTheme.colorScheme.surfaceBright,
    ) {
        Column(modifier = Modifier.padding(16.dp), content = content)
    }
}

@Composable
private fun Inset(content: @Composable () -> Unit) {
    Box(modifier = Modifier.padding(horizontal = 16.dp)) { content() }
}

@Composable
private fun Title(title: Int) {
    Inset { SectionTitle(stringResource(title)) }
}

/** The links to the pages that have the rest. They store at once, as always. */
@Composable
private fun MoreOptions(pages: @Composable () -> Unit) {
    Title(R.string.lock_editor_more)
    pages()
}

@Composable
private fun Page(title: Int, onClick: () -> Unit) {
    Inset { ExpressiveNavRow(title = stringResource(title), onClick = onClick) }
}

private val THUMBNAIL_SIZE = Size(270, 480)
