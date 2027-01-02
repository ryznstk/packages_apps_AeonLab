/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments.lockscreen.editor

import androidx.annotation.StringRes
import com.android.settings.R
import org.synkaeon.settings.fragments.lockscreen.ClockUtils

/** Sorts the clocks for the editor. A clock that no group names is a simple one. */
enum class ClockGroup(@StringRes val title: Int, private val ids: Set<Int>) {
    SIMPLE(R.string.lock_editor_clocks_simple, emptySet()),
    BIG(
        R.string.lock_editor_clocks_big,
        setOf(23, 64, 65, 66, 67, 72, 73, 74, 79, 80, 81, 92, 93, 99, 102, 103),
    ),
    MAGAZINE(
        R.string.lock_editor_clocks_magazine,
        (8..17).toSet() + setOf(28, 94, 95, 96, 97, 104),
    ),
    ANALOG(R.string.lock_editor_clocks_analog, setOf(25)),
    FUN(
        R.string.lock_editor_clocks_fun,
        (34..44).toSet() +
            setOf(24, 27, 68, 70, 71, 75, 76, 77, 78, 82, 83, 86, 87, 88, 89, 90, 91),
    );

    val clocks: List<ClockUtils.ClockDef>
        get() = ClockUtils.CLOCKS.filter { of(it.id) == this }

    companion object {
        fun of(id: Int): ClockGroup = entries.firstOrNull { id in it.ids } ?: SIMPLE
    }
}
