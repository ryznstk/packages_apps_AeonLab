/*
 * SPDX-FileCopyrightText: Evolution X
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.preferences

import android.content.Context
import android.util.AttributeSet
import com.android.settingslib.widget.LayoutPreference
import org.synkaeon.settings.utils.WholeScreen

/** A [LayoutPreference] with a picture of the device, laid out with the resources of its screen. */
class DevicePicturePreference(context: Context, attrs: AttributeSet?) :
    LayoutPreference(WholeScreen.wrap(context), attrs)
