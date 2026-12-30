/*
 * Copyright (C) 2024-2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.preferences.lunarisbar.colorpicker;

import android.content.Context;
import android.content.ContextWrapper;
import android.util.AttributeSet;

import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;

import org.synkaeon.settings.preferences.colorpicker.ColorPickerPrefDialogFragment;
import org.synkaeon.settings.preferences.colorpicker.ColorPickerPreference;

/** Uses AeonLab's native ColorPickerPreference and lets fragments dismiss active dialogs. */
public class LunarisBarColorPickerPreference extends ColorPickerPreference {
    public LunarisBarColorPickerPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public void dismissDialog() {
        Context context = getContext();
        while (context instanceof ContextWrapper) {
            if (context instanceof FragmentActivity) {
                Fragment fragment = ((FragmentActivity) context)
                        .getSupportFragmentManager()
                        .findFragmentByTag(ColorPickerPrefDialogFragment.TAG);
                if (fragment instanceof DialogFragment) {
                    ((DialogFragment) fragment).dismissAllowingStateLoss();
                }
                return;
            }
            context = ((ContextWrapper) context).getBaseContext();
        }
    }
}
