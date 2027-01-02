/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.format.DateUtils
import android.util.Log
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.lifecycleScope
import androidx.preference.Preference
import androidx.preference.SwitchPreferenceCompat
import com.android.internal.logging.nano.MetricsProto.MetricsEvent
import com.android.settings.R
import com.android.settings.SettingsPreferenceFragment
import com.android.settings.search.BaseSearchIndexProvider
import com.android.settingslib.search.SearchIndexable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.synkaeon.settings.preferences.showConfirmDialog
import org.synkaeon.settings.utils.AeonLabBackupManager
import org.synkaeon.settings.utils.SystemUtils
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@SearchIndexable
class BackupRestoreFragment : SettingsPreferenceFragment() {

    private var backupPref: Preference? = null
    private var restorePref: Preference? = null
    private var includeSpoofingPref: SwitchPreferenceCompat? = null
    private var busy = false

    private val backupLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@registerForActivityResult
        val uri = result.data?.data ?: return@registerForActivityResult
        performBackup(uri)
    }

    private val restoreLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@registerForActivityResult
        val uri = result.data?.data ?: return@registerForActivityResult
        loadBackupForConfirmation(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        addPreferencesFromResource(R.xml.synkaeon_settings_backup_restore)

        val prefs = requireContext().getSharedPreferences(
            AeonLabBackupManager.PREFS_NAME, Context.MODE_PRIVATE)

        backupPref = findPreference(KEY_BACKUP)
        restorePref = findPreference(KEY_RESTORE)
        includeSpoofingPref = findPreference(KEY_INCLUDE_SPOOFING)

        backupPref?.setOnPreferenceClickListener {
            if (!busy) launchBackupPicker()
            true
        }

        restorePref?.setOnPreferenceClickListener {
            if (!busy) launchRestorePicker()
            true
        }

        includeSpoofingPref?.apply {
            isChecked = prefs.getBoolean(AeonLabBackupManager.PREF_INCLUDE_SPOOFING, false)
            setOnPreferenceChangeListener { _, newValue ->
                prefs.edit()
                    .putBoolean(AeonLabBackupManager.PREF_INCLUDE_SPOOFING, newValue as Boolean)
                    .apply()
                true
            }
        }

        updateSummaries()
    }

    override fun getMetricsCategory(): Int = MetricsEvent.AEONLAB

    private fun launchBackupPicker() {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/json"
            putExtra(Intent.EXTRA_TITLE, "aeonlab_backup_$stamp.json")
        }
        backupLauncher.launch(intent)
    }

    private fun launchRestorePicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("application/json", "text/plain", "*/*"))
        }
        restoreLauncher.launch(intent)
    }

    private fun performBackup(uri: Uri) {
        val appContext = requireContext().applicationContext
        val includeSpoofing = includeSpoofingPref?.isChecked == true
        setBusy(true)

        lifecycleScope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    val export = AeonLabBackupManager.export(appContext, includeSpoofing)
                    if (export.count > 0) {
                        val stream = appContext.contentResolver.openOutputStream(uri, "wt")
                            ?: throw IllegalStateException("Cannot open destination")
                        stream.use { output ->
                            output.write(export.json.toByteArray(StandardCharsets.UTF_8))
                            output.flush()
                        }
                    }
                    export
                }

                if (result.count == 0) {
                    toast(getString(R.string.backup_no_settings))
                    return@launch
                }

                appContext.getSharedPreferences(
                    AeonLabBackupManager.PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putLong(AeonLabBackupManager.PREF_LAST_BACKUP_TIME, System.currentTimeMillis())
                    .putInt(AeonLabBackupManager.PREF_LAST_BACKUP_COUNT, result.count)
                    .apply()

                updateSummaries()
                toast(getString(R.string.backup_success, result.count))
            } catch (e: Exception) {
                Log.e(TAG, "Backup failed", e)
                toast(getString(R.string.backup_failed, e.message ?: ""))
            } finally {
                setBusy(false)
            }
        }
    }

    private fun loadBackupForConfirmation(uri: Uri) {
        val appContext = requireContext().applicationContext
        setBusy(true)

        lifecycleScope.launch {
            val parseResult = try {
                withContext(Dispatchers.IO) {
                    val bytes = appContext.contentResolver.openInputStream(uri)?.use { input ->
                        input.readNBytes(AeonLabBackupManager.MAX_IMPORT_BYTES + 1)
                    } ?: return@withContext AeonLabBackupManager.ParseResult.Error(
                        R.string.restore_invalid_file)
                    AeonLabBackupManager.parse(appContext, bytes)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to read backup", e)
                setBusy(false)
                toast(getString(R.string.restore_failed, e.message ?: ""))
                return@launch
            }

            setBusy(false)

            when (parseResult) {
                is AeonLabBackupManager.ParseResult.Error -> {
                    toast(getString(parseResult.errorRes))
                }
                is AeonLabBackupManager.ParseResult.Success -> {
                    if (isAdded) confirmRestore(parseResult.backup)
                }
            }
        }
    }

    private fun confirmRestore(backup: AeonLabBackupManager.ParsedBackup) {
        val ctx = context ?: return
        val dateText = if (backup.createdAt > 0L) {
            formatTimestamp(ctx, backup.createdAt)
        } else {
            ctx.getString(R.string.backup_unknown_device)
        }
        val deviceText = backup.device.ifBlank { ctx.getString(R.string.backup_unknown_device) }
        val messageRes = if (backup.containsSpoofingKeys) {
            R.string.restore_confirm_message_with_spoofing
        } else {
            R.string.restore_confirm_message
        }
        val message = ctx.getString(messageRes, backup.totalCount, dateText, deviceText)

        val shown = showConfirmDialog(
            context = ctx,
            title = ctx.getString(R.string.restore_confirm_title),
            message = message,
            confirmText = ctx.getString(R.string.restore_confirm_action),
            dismissText = ctx.getString(android.R.string.cancel),
            onConfirm = { performRestore(backup) },
        )
        if (shown != null) return

        AlertDialog.Builder(ctx)
            .setTitle(R.string.restore_confirm_title)
            .setMessage(message)
            .setPositiveButton(R.string.restore_confirm_action) { _, _ -> performRestore(backup) }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun performRestore(backup: AeonLabBackupManager.ParsedBackup) {
        val appContext = requireContext().applicationContext
        setBusy(true)

        lifecycleScope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    AeonLabBackupManager.restore(appContext, backup)
                }

                appContext.getSharedPreferences(
                    AeonLabBackupManager.PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putLong(AeonLabBackupManager.PREF_LAST_RESTORE_TIME, System.currentTimeMillis())
                    .putInt(AeonLabBackupManager.PREF_LAST_RESTORE_COUNT, result.restored)
                    .apply()

                updateSummaries()

                val msg = if (result.failed > 0) {
                    getString(R.string.restore_partial, result.restored, result.failed)
                } else {
                    getString(R.string.restore_success, result.restored)
                }
                toast(msg)

                if (isAdded && result.restored > 0) {
                    SystemUtils.showSystemUiRestartDialog(requireContext())
                }
            } catch (e: Exception) {
                Log.e(TAG, "Restore failed", e)
                toast(getString(R.string.restore_failed, e.message ?: ""))
            } finally {
                setBusy(false)
            }
        }
    }

    private fun setBusy(isBusy: Boolean) {
        busy = isBusy
        backupPref?.isEnabled = !isBusy
        restorePref?.isEnabled = !isBusy
        includeSpoofingPref?.isEnabled = !isBusy
    }

    private fun updateSummaries() {
        val ctx = context ?: return
        val prefs = ctx.getSharedPreferences(AeonLabBackupManager.PREFS_NAME, Context.MODE_PRIVATE)

        val lastBackup = prefs.getLong(AeonLabBackupManager.PREF_LAST_BACKUP_TIME, 0L)
        val lastBackupCount = prefs.getInt(AeonLabBackupManager.PREF_LAST_BACKUP_COUNT, 0)
        backupPref?.summary = if (lastBackup > 0L) {
            ctx.getString(
                R.string.backup_settings_last_summary,
                formatTimestamp(ctx, lastBackup),
                lastBackupCount,
            )
        } else {
            ctx.getString(R.string.backup_settings_summary)
        }

        val lastRestore = prefs.getLong(AeonLabBackupManager.PREF_LAST_RESTORE_TIME, 0L)
        val lastRestoreCount = prefs.getInt(AeonLabBackupManager.PREF_LAST_RESTORE_COUNT, 0)
        restorePref?.summary = if (lastRestore > 0L) {
            ctx.getString(
                R.string.restore_settings_last_summary,
                formatTimestamp(ctx, lastRestore),
                lastRestoreCount,
            )
        } else {
            ctx.getString(R.string.restore_settings_summary)
        }
    }

    private fun formatTimestamp(context: Context, timeMs: Long): String =
        DateUtils.formatDateTime(
            context,
            timeMs,
            DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH,
        )

    private fun toast(message: String) {
        val ctx = context ?: return
        Toast.makeText(ctx, message, Toast.LENGTH_LONG).show()
    }

    companion object {
        private const val TAG = "BackupRestoreFragment"
        private const val KEY_BACKUP = "backup_settings"
        private const val KEY_RESTORE = "restore_settings"
        private const val KEY_INCLUDE_SPOOFING = "include_spoofing"

        @JvmField
        val SEARCH_INDEX_DATA_PROVIDER =
            BaseSearchIndexProvider(R.xml.synkaeon_settings_backup_restore)
    }
}
