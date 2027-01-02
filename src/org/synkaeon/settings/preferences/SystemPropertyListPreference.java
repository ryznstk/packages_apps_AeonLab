/*
 * Copyright (C) 2023-2024 the risingOS Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.synkaeon.settings.preferences;

import androidx.preference.PreferenceViewHolder;
import android.content.Context;
import android.os.SystemProperties;
import android.util.AttributeSet;

import com.android.settingslib.development.SystemPropPoker;

import lineageos.preference.SelfRemovingListPreference;

public class SystemPropertyListPreference extends SelfRemovingListPreference {
    private boolean mLoading;
    private ComposeDialogHandle mPickerDialog;
    // The layout of the theme, used when the entries do not fit in the row.
    private int mDialogLayout;

    public SystemPropertyListPreference(Context context, AttributeSet attrs, int defStyle) {
        super(context, attrs, defStyle);
        initLayout();
    }

    public SystemPropertyListPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        initLayout();
    }

    public SystemPropertyListPreference(Context context) {
        super(context);
        initLayout();
    }

    /** Shows the default of an absent setting without storing it. */
    @Override
    protected void onSetInitialValue(boolean restorePersistedValue, Object defaultValue) {
        mLoading = true;
        super.onSetInitialValue(restorePersistedValue, defaultValue);
        mLoading = false;
    }

    @Override
    protected boolean persistString(String value) {
        return mLoading || super.persistString(value);
    }

    @Override
    protected boolean isPersisted() {
        return !SystemProperties.get(getKey(), "").isEmpty();
    }

    @Override
    protected void putString(String key, String value) {
        SystemProperties.set(key, value);
        SystemPropPoker.getInstance().poke();
    }

    @Override
    protected String getString(String key, String defaultValue) {
        return SystemProperties.get(key, defaultValue);
    }

    private void initLayout() {
        mDialogLayout = getLayoutResource();
        ListPreferenceChoices.chooseListLayout(this, mDialogLayout);
    }

    @Override
    public void setEntries(CharSequence[] entries) {
        super.setEntries(entries);
        updateLayout();
    }

    @Override
    public void setEntryValues(CharSequence[] entryValues) {
        super.setEntryValues(entryValues);
        updateLayout();
    }

    private void updateLayout() {
        // 0 while the constructor of the super class runs.
        if (mDialogLayout != 0) ListPreferenceChoices.chooseListLayout(this, mDialogLayout);
    }

    @Override
    public void onBindViewHolder(PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        ListPreferenceChoices.bindListRow(this, holder);
    }

    @Override
    protected void onClick() {
        if (ListPreferenceChoices.showsInlineChoices(this)) return;
        mPickerDialog = ListPreferencePicker.openListPicker(this, mPickerDialog);
    }

    @Override
    public void onDetached() {
        if (mPickerDialog != null) {
            mPickerDialog.dismiss();
            mPickerDialog = null;
        }
        super.onDetached();
    }
}
