/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments.lockscreen.editor

import androidx.annotation.StringRes
import com.android.settings.R
import org.synkaeon.settings.utils.SettingKey

/** A place for a widget. Each setting has the widgets of its places with a comma between them. */
enum class WidgetSlot(
    @StringRes val title: Int,
    val setting: SettingKey,
    private val index: Int,
    private val count: Int,
) {
    BIG_1(R.string.main_custom_widgets1, EditorOptions.BIG_WIDGETS, 0, 2),
    BIG_2(R.string.main_custom_widgets2, EditorOptions.BIG_WIDGETS, 1, 2),
    SMALL_1(R.string.custom_widgets1, EditorOptions.SMALL_WIDGETS, 0, 4),
    SMALL_2(R.string.custom_widgets2, EditorOptions.SMALL_WIDGETS, 1, 4),
    SMALL_3(R.string.custom_widgets3, EditorOptions.SMALL_WIDGETS, 2, 4),
    SMALL_4(R.string.custom_widgets4, EditorOptions.SMALL_WIDGETS, 3, 4);

    /** The widget of this place in the value [stored]. */
    fun read(stored: String?): String = split(stored)[index]

    /** The value [stored] with [widget] in this place. */
    fun write(stored: String?, widget: String): String =
        split(stored).toMutableList().also { it[index] = widget }.joinToString(",")

    private fun split(stored: String?): List<String> {
        val widgets = stored.orEmpty().split(",").map { it.trim().ifEmpty { NONE } }
        return List(count) { widgets.getOrElse(it) { NONE } }
    }

    private companion object {
        const val NONE = "none"
    }
}
