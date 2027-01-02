/*
 * Copyright (C) 2016-2018 crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.preferences;

import androidx.preference.PreferenceViewHolder;
import android.content.Context;
import androidx.preference.ListPreference;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.provider.Settings;

public class SecureSettingListPreference extends ListPreference {
    private ComposeDialogHandle mPickerDialog;
    // The layout of the theme, used when the entries do not fit in the row.
    private int mDialogLayout;

    private boolean mAutoSummary = false;
    private boolean mLoading;

    public SecureSettingListPreference(Context context, AttributeSet attrs, int defStyle) {
        super(context, attrs, defStyle);
        setPreferenceDataStore(new SecureSettingsStore(context.getContentResolver()));
        initLayout();
    }

    public SecureSettingListPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        setPreferenceDataStore(new SecureSettingsStore(context.getContentResolver()));
        initLayout();
    }

    public SecureSettingListPreference(Context context) {
        super(context);
        setPreferenceDataStore(new SecureSettingsStore(context.getContentResolver()));
        initLayout();
    }

    @Override
    public void setValue(String value) {
        super.setValue(value);
        if (mAutoSummary || TextUtils.isEmpty(getSummary())) {
            setSummary(getEntry(), true);
        }
    }

    @Override
    public void setSummary(CharSequence summary) {
        setSummary(summary, false);
    }

    private void setSummary(CharSequence summary, boolean autoSummary) {
        mAutoSummary = autoSummary;
        super.setSummary(summary);
    }

    @Override
    protected void onSetInitialValue(boolean restoreValue, Object defaultValue) {
        // This is what default ListPreference implementation is doing without respecting
        // real default value:
        //setValue(restoreValue ? getPersistedString(mValue) : (String) defaultValue);
        // Instead, we better do
        // Setting it here only shows the value, so the default of an absent setting is not stored.
        mLoading = true;
        setValue(restoreValue ? getPersistedString((String) defaultValue) : (String) defaultValue);
        mLoading = false;
    }

    @Override
    protected boolean persistString(String value) {
        return mLoading || super.persistString(value);
    }

    public int getIntValue(int defValue) {
        return getValue() == null ? defValue : Integer.valueOf(getValue());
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
