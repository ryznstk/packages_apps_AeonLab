/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments

import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.widget.Toast
import androidx.annotation.XmlRes
import androidx.lifecycle.lifecycleScope
import com.android.settings.R
import com.android.settings.SettingsPreferenceFragment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.synkaeon.settings.preferences.showConfirmDialog
import org.synkaeon.settings.utils.ChangedOption
import org.synkaeon.settings.utils.DeviceSettingStore
import org.synkaeon.settings.utils.OptionCatalog
import org.synkaeon.settings.utils.OptionPage

/** A page of Aeon Lab whose options can be reset from the menu. */
abstract class AeonLabPageFragment : SettingsPreferenceFragment() {

    private var page: OptionPage? = null

    override fun addPreferencesFromResource(@XmlRes preferencesResId: Int) {
        super.addPreferencesFromResource(preferencesResId)
        page = page ?: OptionPage.of(preferencesResId)
    }

    override fun setPreferencesFromResource(@XmlRes preferencesResId: Int, key: String?) {
        super.setPreferencesFromResource(preferencesResId, key)
        page = page ?: OptionPage.of(preferencesResId)
    }

    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        super.onCreateOptionsMenu(menu, inflater)
        if (page != null) {
            menu.add(Menu.NONE, MENU_RESET_PAGE, Menu.NONE, R.string.reset_page)
                .setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER)
        }
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId != MENU_RESET_PAGE) return super.onOptionsItemSelected(item)
        val context = requireContext()
        val page = page ?: return true
        val catalog = OptionCatalog(context, DeviceSettingStore(context))
        lifecycleScope.launch {
            val changed = withContext(Dispatchers.IO) { catalog.changedOn(page) }
            if (changed.isEmpty()) {
                Toast.makeText(context, R.string.reset_nothing_changed, Toast.LENGTH_SHORT).show()
            } else if (isAdded) {
                ResetDialog.show(this@AeonLabPageFragment, catalog, changed,
                    context.getText(R.string.reset_page_question),
                    this@AeonLabPageFragment::reload)
            }
        }
        return true
    }

    /** Shows the page anew, as a saved state would bring the old values back. */
    private fun reload() {
        if (!isAdded || parentFragmentManager.isStateSaved) return
        val fresh = parentFragmentManager.fragmentFactory
            .instantiate(requireContext().classLoader, javaClass.name)
        fresh.arguments = arguments
        parentFragmentManager.beginTransaction().replace(id, fresh).commit()
    }

    private companion object {
        const val MENU_RESET_PAGE = Menu.FIRST + 50
    }
}

/** Asks before options are reset, and names them. */
internal object ResetDialog {
    private const val MAX_NAMES = 12

    fun show(
        fragment: SettingsPreferenceFragment,
        catalog: OptionCatalog,
        changed: List<ChangedOption>,
        title: CharSequence,
        onReset: () -> Unit,
    ) {
        val context = fragment.requireContext()
        val names = changed.map { it.option.title.toString() }.distinct()
        val message = buildString {
            append(context.resources.getQuantityString(
                R.plurals.reset_changes, changed.size, changed.size))
            append("\n\n")
            append(names.take(MAX_NAMES).joinToString("\n"))
            if (names.size > MAX_NAMES) {
                append("\n")
                append(context.getString(R.string.reset_more, names.size - MAX_NAMES))
            }
            append("\n\n")
            append(context.getText(R.string.reset_keeps))
        }
        showConfirmDialog(
            context = context,
            title = title,
            message = message,
            confirmText = context.getText(R.string.action_reset),
            dismissText = context.getText(android.R.string.cancel),
        ) {
            fragment.lifecycleScope.launch {
                val failed = withContext(Dispatchers.IO) {
                    catalog.reset(changed.map { it.option })
                }
                if (failed > 0) {
                    Toast.makeText(context, R.string.reset_failed, Toast.LENGTH_LONG).show()
                }
                onReset()
            }
        }
    }
}
