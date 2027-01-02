/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments.miscellaneous

import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.os.Process
import android.os.SystemProperties
import android.util.AttributeSet
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.android.internal.logging.nano.MetricsProto.MetricsEvent
import com.android.internal.util.synkaeon.RecentsProviderUtils
import com.android.internal.util.synkaeon.SystemRestartUtils
import com.android.settings.R
import com.android.settings.SettingsPreferenceFragment
import com.android.settings.search.BaseSearchIndexProvider
import com.android.settingslib.search.SearchIndexable
import com.android.settingslib.spa.framework.theme.SettingsDimension
import com.android.settingslib.spa.framework.theme.SettingsSpace
import com.android.settingslib.spa.framework.theme.SettingsTheme
import com.android.settingslib.widget.LayoutPreference

/**
 * Lets the user switch the default Home launcher and, for Quickstep-capable Launcher3 forks,
 * replace the system recents & gesture provider without root modules.
 */
@SearchIndexable
class DefaultLauncherSettings : SettingsPreferenceFragment() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        addPreferencesFromResource(R.xml.default_launcher_settings)
    }

    override fun onResume() {
        super.onResume()
        defaultLauncherRefreshTick.intValue++
    }

    override fun getMetricsCategory() = MetricsEvent.AEONLAB

    companion object {
        @JvmField
        val SEARCH_INDEX_DATA_PROVIDER = BaseSearchIndexProvider(R.xml.default_launcher_settings)
    }
}

private const val TAG = "DefaultLauncherSettings"

private data class LauncherEntry(
    val packageName: String,
    val label: String,
    val icon: Drawable?,
    val isSystem: Boolean,
    val recentsComponent: ComponentName?,
    val isDefaultHome: Boolean,
    val isStockRecents: Boolean,
    val isOverrideRecents: Boolean,
    val isDisabled: Boolean,
) {
    val supportsQuickstep: Boolean get() = recentsComponent != null
}

private val defaultLauncherRefreshTick = mutableIntStateOf(0)

class DefaultLauncherPreference(context: Context, attrs: AttributeSet?) :
    LayoutPreference(
        context,
        ComposeView(context).apply {
            setViewCompositionStrategy(
                ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
            )
            setContent {
                SettingsTheme {
                    DefaultLauncherScreen(refreshTick = defaultLauncherRefreshTick.intValue)
                }
            }
        },
    ) {
    init {
        isSelectable = false
    }
}

private fun loadLaunchers(context: Context): List<LauncherEntry> {
    val pm = context.packageManager
    val roleManager = context.getSystemService(RoleManager::class.java)
    val currentHome = roleManager?.getRoleHolders(RoleManager.ROLE_HOME)?.firstOrNull()
    val defaultRecentsPkg = RecentsProviderUtils.getDefaultRecentsComponent(context)?.packageName
    val overridePkg = RecentsProviderUtils.getOverridePackageName()

    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
    val flags = PackageManager.MATCH_DEFAULT_ONLY or PackageManager.MATCH_DISABLED_COMPONENTS
    val seen = HashSet<String>()
    val entries = ArrayList<LauncherEntry>()

    for (ri in pm.queryIntentActivities(intent, flags)) {
        val ai = ri.activityInfo ?: continue
        val pkg = ai.packageName
        if (pkg == "android" || pkg == "com.android.settings" || !seen.add(pkg)) {
            continue
        }
        val appInfo = try {
            pm.getApplicationInfo(pkg, PackageManager.MATCH_DISABLED_COMPONENTS)
        } catch (_: PackageManager.NameNotFoundException) {
            continue
        }
        val recentsComponent = RecentsProviderUtils.resolveRecentsComponent(context, pkg)
        entries += LauncherEntry(
            packageName = pkg,
            label = appInfo.loadLabel(pm).toString(),
            icon = runCatching { appInfo.loadIcon(pm) }.getOrNull(),
            isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0,
            recentsComponent = recentsComponent,
            isDefaultHome = pkg == currentHome,
            isStockRecents = pkg == defaultRecentsPkg,
            isOverrideRecents = pkg == overridePkg,
            isDisabled = !appInfo.enabled,
        )
    }

    // Keep the stock recents launcher visible so the user can switch back after it is disabled.
    if (defaultRecentsPkg != null && seen.add(defaultRecentsPkg)) {
        val appInfo = runCatching {
            pm.getApplicationInfo(defaultRecentsPkg, PackageManager.MATCH_DISABLED_COMPONENTS)
        }.getOrNull()
        val recentsComponent =
            if (appInfo != null) RecentsProviderUtils.resolveRecentsComponent(context, defaultRecentsPkg)
            else null
        if (appInfo != null && recentsComponent != null) {
            entries += LauncherEntry(
                packageName = defaultRecentsPkg,
                label = appInfo.loadLabel(pm).toString(),
                icon = runCatching { appInfo.loadIcon(pm) }.getOrNull(),
                isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0,
                recentsComponent = recentsComponent,
                isDefaultHome = defaultRecentsPkg == currentHome,
                isStockRecents = true,
                isOverrideRecents = defaultRecentsPkg == overridePkg,
                isDisabled = !appInfo.enabled,
            )
        }
    }

    return entries.sortedWith(
        compareByDescending<LauncherEntry> { it.isDefaultHome }
            .thenByDescending { it.supportsQuickstep }
            .thenBy { it.label.lowercase() }
    )
}

private fun setDefaultHome(
    context: Context,
    packageName: String,
    onResult: (Boolean) -> Unit,
) {
    val roleManager = context.getSystemService(RoleManager::class.java)
    if (roleManager == null) {
        onResult(false)
        return
    }
    val executor = context.mainExecutor
    roleManager.addRoleHolderAsUser(
        RoleManager.ROLE_HOME,
        packageName,
        0,
        Process.myUserHandle(),
        executor,
    ) { success ->
        if (!success) {
            Log.w(TAG, "Failed to set ROLE_HOME to $packageName")
        }
        onResult(success)
    }
}

private fun setRecentsOverride(component: ComponentName?) {
    val value = component?.flattenToString() ?: ""
    SystemProperties.set(RecentsProviderUtils.PROP_RECENTS_COMPONENT, value)
}

private fun setStockRecentsEnabled(context: Context, enabled: Boolean) {
    val pkg = RecentsProviderUtils.getDefaultRecentsComponent(context)?.packageName ?: return
    val state = if (enabled) {
        PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
    } else {
        PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER
    }
    runCatching {
        context.packageManager.setApplicationEnabledSetting(pkg, state, 0)
    }.onFailure {
        Log.w(TAG, "Failed to update stock recents state ($pkg enabled=$enabled)", it)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DefaultLauncherScreen(refreshTick: Int) {
    val context = LocalContext.current
    var reloadKey by remember { mutableIntStateOf(0) }
    val effectiveReloadKey = reloadKey + refreshTick

    val launchers = remember(effectiveReloadKey) { loadLaunchers(context) }
    val overridePkg = remember(effectiveReloadKey) { RecentsProviderUtils.getOverridePackageName() }
    val defaultRecentsPkg = remember(effectiveReloadKey) {
        RecentsProviderUtils.getDefaultRecentsComponent(context)?.packageName
    }
    val activeHomeLabel = launchers.firstOrNull { it.isDefaultHome }?.label
        ?: stringResource(R.string.default_launcher_none)
    val configuredRecentsPkg = overridePkg ?: defaultRecentsPkg
    val configuredRecentsLabel = launchers.firstOrNull { it.packageName == configuredRecentsPkg }?.label
        ?: configuredRecentsPkg
        ?: stringResource(R.string.default_launcher_none)

    var pendingQuickstep by remember { mutableStateOf<LauncherEntry?>(null) }
    var pendingResetRecents by remember { mutableStateOf(false) }
    var showRebootDialog by remember { mutableStateOf(false) }
    var rebootRequired by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = SettingsSpace.small3, vertical = SettingsSpace.small1),
    ) {
        // Status summary card
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(SettingsSpace.small3)) {
                Text(
                    text = stringResource(R.string.default_launcher_status_home, activeHomeLabel),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(
                        R.string.default_launcher_status_recents,
                        configuredRecentsLabel,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (rebootRequired || overridePkg != null) {
                    Spacer(modifier = Modifier.height(SettingsSpace.small1))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(SettingsSpace.small1),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (rebootRequired) {
                            Button(
                                onClick = { SystemRestartUtils.restartSystem(context) },
                            ) {
                                Text(stringResource(R.string.default_launcher_reboot_now))
                            }
                        }
                        if (overridePkg != null) {
                            FilledTonalButton(
                                onClick = {
                                    setStockRecentsEnabled(context, true)
                                    setRecentsOverride(null)
                                    rebootRequired = true
                                    reloadKey++
                                    showRebootDialog = true
                                },
                            ) {
                                Text(stringResource(R.string.default_launcher_reset_recents))
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(SettingsSpace.small3))

        // Installed launchers list
        if (launchers.isEmpty()) {
            Text(
                text = stringResource(R.string.default_launcher_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(SettingsSpace.small3),
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                launchers.forEachIndexed { index, entry ->
                    LauncherRow(
                        entry = entry,
                        shapes = expressiveRowShapes(index = index, count = launchers.size),
                        onClick = {
                            if (entry.supportsQuickstep) {
                                val alreadyMatchesRecents =
                                    (entry.isStockRecents && overridePkg == null) ||
                                        entry.isOverrideRecents
                                if (entry.isDefaultHome && alreadyMatchesRecents) {
                                    return@LauncherRow
                                }
                                if (alreadyMatchesRecents) {
                                    if (entry.isStockRecents) {
                                        setStockRecentsEnabled(context, true)
                                    }
                                    setDefaultHome(context, entry.packageName) { ok ->
                                        if (!ok) {
                                            Toast.makeText(
                                                context,
                                                R.string.default_launcher_apply_failed,
                                                Toast.LENGTH_SHORT,
                                            ).show()
                                        }
                                        reloadKey++
                                    }
                                } else {
                                    pendingQuickstep = entry
                                }
                            } else {
                                setDefaultHome(context, entry.packageName) { ok ->
                                    if (!ok) {
                                        Toast.makeText(
                                            context,
                                            R.string.default_launcher_apply_failed,
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    }
                                    reloadKey++
                                    if (ok && overridePkg != null) {
                                        pendingResetRecents = true
                                    }
                                }
                            }
                        },
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(SettingsSpace.small3))

        Text(
            text = stringResource(R.string.default_launcher_footer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = SettingsSpace.small1),
        )
    }

    pendingQuickstep?.let { entry ->
        val messageRes = if (entry.isSystem || entry.isStockRecents) {
            R.string.default_launcher_confirm_quickstep_system
        } else {
            R.string.default_launcher_confirm_quickstep_user
        }
        ExpressiveDialog(
            onDismissRequest = { pendingQuickstep = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            title = {
                Text(
                    text = stringResource(R.string.default_launcher_confirm_title, entry.label),
                    style = MaterialTheme.typography.headlineSmall,
                )
            },
            text = {
                Text(
                    text = stringResource(messageRes, entry.label),
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                ExpressiveTextButton(
                    onClick = {
                        pendingQuickstep = null
                        if (entry.isStockRecents) {
                            setStockRecentsEnabled(context, true)
                        }
                        setDefaultHome(context, entry.packageName) { ok ->
                            if (!ok) {
                                if (entry.isStockRecents && overridePkg != null) {
                                    setStockRecentsEnabled(context, false)
                                }
                                Toast.makeText(
                                    context,
                                    R.string.default_launcher_apply_failed,
                                    Toast.LENGTH_SHORT,
                                ).show()
                                return@setDefaultHome
                            }
                            if (entry.isStockRecents) {
                                setRecentsOverride(null)
                            } else {
                                setRecentsOverride(entry.recentsComponent)
                                setStockRecentsEnabled(context, false)
                            }
                            rebootRequired = true
                            reloadKey++
                            showRebootDialog = true
                        }
                    },
                ) {
                    Text(stringResource(R.string.default_launcher_apply_action))
                }
            },
            dismissButton = {
                ExpressiveTextButton(onClick = { pendingQuickstep = null }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }

    if (pendingResetRecents) {
        ExpressiveDialog(
            onDismissRequest = { pendingResetRecents = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            title = {
                Text(
                    text = stringResource(R.string.default_launcher_reset_prompt_title),
                    style = MaterialTheme.typography.headlineSmall,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.default_launcher_reset_prompt_message),
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                ExpressiveTextButton(
                    onClick = {
                        pendingResetRecents = false
                        setStockRecentsEnabled(context, true)
                        setRecentsOverride(null)
                        rebootRequired = true
                        reloadKey++
                        showRebootDialog = true
                    },
                ) {
                    Text(stringResource(R.string.default_launcher_reset_recents))
                }
            },
            dismissButton = {
                ExpressiveTextButton(onClick = { pendingResetRecents = false }) {
                    Text(stringResource(R.string.default_launcher_keep_current))
                }
            },
        )
    }

    if (showRebootDialog) {
        ExpressiveDialog(
            onDismissRequest = { showRebootDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            title = {
                Text(
                    text = stringResource(R.string.default_launcher_reboot_title),
                    style = MaterialTheme.typography.headlineSmall,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.default_launcher_reboot_message),
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                ExpressiveTextButton(
                    onClick = {
                        showRebootDialog = false
                        SystemRestartUtils.restartSystem(context)
                    },
                ) {
                    Text(stringResource(R.string.default_launcher_reboot_now))
                }
            },
            dismissButton = {
                ExpressiveTextButton(onClick = { showRebootDialog = false }) {
                    Text(stringResource(R.string.systemui_restart_not_now))
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LauncherRow(
    entry: LauncherEntry,
    shapes: androidx.compose.material3.ListItemShapes,
    onClick: () -> Unit,
) {
    val clickSound = rememberClickSound()
    SegmentedListItem(
        onClick = {
            clickSound()
            onClick()
        },
        shapes = shapes,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = SettingsDimension.preferenceMinHeight),
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceBright),
        verticalAlignment = Alignment.CenterVertically,
        contentPadding = ExpressiveRowPadding,
        leadingContent = {
            AppIconOrPlaceholder(
                packageName = entry.packageName,
                icon = entry.icon,
                sizeDp = APP_ICON_SIZE_CARD,
            )
        },
        trailingContent = {
            RadioButton(
                selected = entry.isDefaultHome,
                onClick = null,
            )
        },
        supportingContent = {
            Column {
                Text(
                    text = entry.packageName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LauncherBadge(
                        text = stringResource(
                            if (entry.supportsQuickstep) {
                                R.string.default_launcher_badge_quickstep
                            } else {
                                R.string.default_launcher_badge_home_only
                            }
                        ),
                        highlighted = entry.supportsQuickstep,
                    )
                    if (entry.isOverrideRecents) {
                        LauncherBadge(
                            text = stringResource(R.string.default_launcher_badge_recents_provider),
                            highlighted = true,
                        )
                    }
                    if (entry.isDisabled) {
                        LauncherBadge(
                            text = stringResource(R.string.default_launcher_badge_disabled),
                            highlighted = false,
                        )
                    }
                }
            }
        },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = entry.label,
                style = MaterialTheme.typography.bodyLargeEmphasized,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (entry.isSystem) {
                Spacer(modifier = Modifier.width(SettingsSpace.extraSmall3))
                SystemAppBadge()
            }
        }
    }
}

@Composable
private fun LauncherBadge(text: String, highlighted: Boolean) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (highlighted) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        },
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = if (highlighted) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}
