/*
 * SPDX-FileCopyrightText: Evolution X
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.preferences;

import androidx.preference.PreferenceViewHolder;
import android.content.Context;
import android.util.AttributeSet;

import lineageos.preference.LineageSecureSettingListPreference;

/**
 * A {@link LineageSecureSettingListPreference} that opens its entries in the Expressive picker
 * instead of the stock list dialog.
 */
public class LineageSecureSettingPickerListPreference extends LineageSecureSettingListPreference {
    private boolean mLoading;
    private ComposeDialogHandle mPickerDialog;
    // The layout of the theme, used when the entries do not fit in the row.
    private int mDialogLayout;

    public LineageSecureSettingPickerListPreference(Context context, AttributeSet attrs, int defStyle) {
        super(context, attrs, defStyle);
        initLayout();
    }

    public LineageSecureSettingPickerListPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        initLayout();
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
