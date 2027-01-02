/*
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.preferences;

import android.content.Context;
import android.util.AttributeSet;

import androidx.preference.DropDownPreference;
import androidx.preference.ListPreference;

/** A drop-down menu for a value in Settings.System, with the current entry as its summary. */
public class SystemSettingDropDownPreference extends DropDownPreference {

    private boolean mLoading;

    public SystemSettingDropDownPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        setPreferenceDataStore(new SystemSettingsStore(context.getContentResolver()));
        setSummaryProvider(ListPreference.SimpleSummaryProvider.getInstance());
    }

    @Override
    protected void onSetInitialValue(Object defaultValue) {
        // Shows the default for a missing or unknown value, without storing it
        mLoading = true;
        try {
            super.onSetInitialValue(defaultValue);
            if (defaultValue != null && findIndexOfValue(getValue()) < 0) {
                setValue((String) defaultValue);
            }
        } finally {
            mLoading = false;
        }
    }

    @Override
    protected boolean persistString(String value) {
        return !mLoading && super.persistString(value);
    }
}
