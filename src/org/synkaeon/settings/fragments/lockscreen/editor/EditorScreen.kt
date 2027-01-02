/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

@file:OptIn(ExperimentalMaterial3Api::class)

package org.synkaeon.settings.fragments.lockscreen.editor

import android.util.Size
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.viewinterop.AndroidView
import androidx.fragment.app.Fragment
import com.android.settings.R
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.synkaeon.settings.fragments.miscellaneous.ExpressiveConfirmDialog
import org.synkaeon.settings.fragments.miscellaneous.ExpressiveCorners
import org.synkaeon.settings.fragments.miscellaneous.ExpressiveTextButton

internal enum class EditorTab(@StringRes val title: Int) {
    LOOKS(R.string.lock_editor_tab_looks),
    CLOCK(R.string.lock_editor_tab_clock),
    WALLPAPER(R.string.lock_editor_tab_wallpaper),
    WIDGETS(R.string.lock_editor_tab_widgets),
    NOTIFICATIONS(R.string.lock_editor_tab_notifications),
    AOD(R.string.lock_editor_tab_aod),
}

/** Opens a page of Settings with this title. */
typealias OpenPage = (Class<out Fragment>, Int) -> Unit

@Composable
fun EditorScreen(
    viewModel: EditorViewModel,
    onClose: () -> Unit,
    onOpenPage: OpenPage,
    onOpenPicker: () -> Unit,
) {
    val context = LocalContext.current
    var tab by rememberSaveable { mutableStateOf(EditorTab.LOOKS) }
    var asksToLeave by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = viewModel.hasChanges) { asksToLeave = true }
    LaunchedEffect(viewModel.message) {
        viewModel.message?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            viewModel.message = null
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .safeDrawingPadding(),
    ) {
        // A phone on its side and a wide screen have the controls beside the picture
        val isWide = maxWidth > maxHeight
        val pictureHeight = maxHeight * PICTURE_PART
        Column(modifier = Modifier.fillMaxSize()) {
            EditorBar(
                canApply = viewModel.hasChanges && !viewModel.isBusy,
                onCancel = onClose,
                onApply = {
                    viewModel.apply {
                        Toast.makeText(context, R.string.lock_editor_applied, Toast.LENGTH_SHORT)
                            .show()
                        onClose()
                    }
                },
            )
            if (isWide) {
                Row(modifier = Modifier.weight(1f)) {
                    LockScreenPicture(
                        viewModel, tab, { tab = it },
                        Modifier.weight(WIDE_PICTURE_PART).fillMaxHeight().padding(12.dp))
                    Column(modifier = Modifier.weight(1 - WIDE_PICTURE_PART)) {
                        EditorTabs(tab) { tab = it }
                        EditorPanel(viewModel, tab, onOpenPage, onOpenPicker)
                    }
                }
            } else {
                LockScreenPicture(
                    viewModel, tab, { tab = it },
                    Modifier.fillMaxWidth().height(pictureHeight).padding(vertical = 8.dp))
                EditorTabs(tab) { tab = it }
                EditorPanel(viewModel, tab, onOpenPage, onOpenPicker)
            }
        }
    }

    if (asksToLeave) {
        ExpressiveConfirmDialog(
            title = stringResource(R.string.lock_editor_discard_title),
            message = stringResource(R.string.lock_editor_discard_message),
            confirmText = stringResource(R.string.lock_editor_discard),
            onConfirm = onClose,
            onDismiss = { asksToLeave = false },
        )
    }
}

@Composable
private fun EditorBar(canApply: Boolean, onCancel: () -> Unit, onApply: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ExpressiveTextButton(onClick = onCancel) { Text(stringResource(android.R.string.cancel)) }
        Text(
            text = stringResource(R.string.lock_editor_title),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp).semantics { heading() },
        )
        Button(onClick = onApply, enabled = canApply) {
            Text(stringResource(R.string.action_apply))
        }
    }
}

@Composable
private fun EditorTabs(selected: EditorTab, onSelect: (EditorTab) -> Unit) {
    val context = LocalContext.current
    val tabs = remember { EditorTab.entries.filter { it != EditorTab.AOD || hasAod(context) } }
    PrimaryScrollableTabRow(
        selectedTabIndex = tabs.indexOf(selected).coerceAtLeast(0),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        edgePadding = 12.dp,
    ) {
        for (tab in tabs) {
            Tab(
                selected = tab == selected,
                onClick = { onSelect(tab) },
                text = { Text(stringResource(tab.title), maxLines = 1) },
            )
        }
    }
}

/**
 * The lock screen in the ratio of the screen as it is held now. A tap on a part of it opens the tab
 * of that part, and a swipe shows the next look while the looks are open.
 */
@Composable
private fun LockScreenPicture(
    viewModel: EditorViewModel,
    tab: EditorTab,
    onOpenTab: (EditorTab) -> Unit,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val screen = remember(configuration) {
        val bounds =
            context.getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds
        Size(bounds.width(), bounds.height())
    }
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.Center) {
        val ratio = screen.width / screen.height.toFloat()
        val width = min(maxWidth, maxHeight * ratio)
        val height = width / ratio
        val picture = rememberPicture(viewModel, width, height)
        val values by remember(viewModel) { derivedStateOf { viewModel.previewValues() } }

        BoxWithConstraints(
            modifier = Modifier.size(width, height).pointerInput(tab, isRtl) {
                if (tab != EditorTab.LOOKS) return@pointerInput
                var distance = 0f
                detectHorizontalDragGestures(
                    onDragStart = { distance = 0f },
                    onDragEnd = {
                        if (abs(distance) > SWIPE_DP.dp.toPx()) {
                            viewModel.chooseNext(if ((distance < 0) != isRtl) 1 else -1)
                        }
                    },
                ) { change, amount ->
                    change.consume()
                    distance += amount
                }
            },
        ) {
            AndroidView(
                factory = { EditorPictureView(it) },
                modifier = Modifier.fillMaxSize(),
                update = { view ->
                    // SystemUI needs the colors of the picture before it starts
                    if (viewModel.isReady && picture != null) {
                        view.showPicture(picture)
                        view.showSubject(subjectOpacity(viewModel, width < height))
                        view.showLockScreen(
                            values, viewModel.previewExtras(picture), viewModel.clockStyle)
                    }
                },
            )
            PictureParts(viewModel, tab, onOpenTab)
        }
    }
}

@Composable
private fun rememberPicture(viewModel: EditorViewModel, width: Dp, height: Dp): EditorPicture? {
    val context = LocalContext.current
    val density = LocalDensity.current
    val size = with(density) { Size(width.roundToPx(), height.roundToPx()) }
    val loader = remember { EditorPictureLoader(context.applicationContext) }
    var picture by remember { mutableStateOf<EditorPicture?>(null) }
    val wallpaper = viewModel.wallpaper
    val subject = viewModel.subject
    LaunchedEffect(wallpaper, subject, viewModel.wallpaperGeneration, size, viewModel.isReady) {
        if (viewModel.isReady && size.width > 0 && size.height > 0) {
            picture = withContext(Dispatchers.IO) { loader.load(wallpaper, subject, size) }
        }
    }
    return picture
}

/** SystemUI hides the subject while the phone lies on its side. */
private fun subjectOpacity(viewModel: EditorViewModel, isUpright: Boolean): Float? {
    val isOn = isUpright && viewModel.valueOf(EditorOptions.DEPTH_ENABLED) == "1"
    if (!isOn) return null
    return (viewModel.valueOf(EditorOptions.DEPTH_OPACITY)?.toFloatOrNull() ?: 100f) / 100f
}

/** Clear buttons over the picture. The tabs below do the same. */
@Composable
private fun BoxWithConstraintsScope.PictureParts(
    viewModel: EditorViewModel,
    tab: EditorTab,
    onOpenTab: (EditorTab) -> Unit,
) {
    @Composable
    fun Part(
        target: EditorTab,
        @StringRes title: Int,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        hasOutline: Boolean = true,
    ) {
        val description = stringResource(title)
        val shape = ExpressiveCorners.picker
        Box(
            modifier = Modifier
                .absoluteOffset(maxWidth * left, maxHeight * top)
                .size(maxWidth * (right - left), maxHeight * (bottom - top))
                .then(
                    if (hasOutline && tab == target) {
                        Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape)
                    } else {
                        Modifier
                    })
                .clickable(
                    interactionSource = null,
                    indication = null,
                    role = Role.Button,
                ) { onOpenTab(target) }
                .semantics { contentDescription = description },
        )
    }

    Part(EditorTab.WALLPAPER, R.string.lock_editor_tab_wallpaper, 0f, 0f, 1f, 1f, hasOutline = false)
    Part(EditorTab.CLOCK, R.string.lock_editor_tab_clock, .04f, .06f, .96f, .42f)
    if (viewModel.valueOf(EditorOptions.WIDGETS_ENABLED) == "1" && viewModel.clockStyle != 0) {
        Part(EditorTab.WIDGETS, R.string.lock_editor_tab_widgets, .04f, .43f, .96f, .58f)
    }
    Part(EditorTab.NOTIFICATIONS, R.string.lock_editor_tab_notifications, .04f, .59f, .96f, .82f)
    Part(EditorTab.WIDGETS, R.string.lock_editor_left_shortcut, .03f, .85f, .25f, .98f)
    Part(EditorTab.WIDGETS, R.string.lock_editor_right_shortcut, .75f, .85f, .97f, .98f)
}

private const val PICTURE_PART = .46f
private const val WIDE_PICTURE_PART = .45f
private const val SWIPE_DP = 48
