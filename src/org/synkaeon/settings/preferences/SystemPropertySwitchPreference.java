/*
 * Copyright (C) 2022 crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.preferences;

import android.content.Context;
import android.os.SystemProperties;
import android.util.AttributeSet;

import com.android.settingslib.development.SystemPropPoker;

import lineageos.preference.SelfRemovingSwitchPreference;

public class SystemPropertySwitchPreference extends SelfRemovingSwitchPreference {

    private boolean mLoading;

    public SystemPropertySwitchPreference(Context context, AttributeSet attrs, int defStyle) {
        super(context, attrs, defStyle);
    }

    public SystemPropertySwitchPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public SystemPropertySwitchPreference(Context context) {
        super(context);
    }

    /** Shows the default of an absent setting without storing it. */
    @Override
    protected void onSetInitialValue(boolean restorePersistedValue, Object defaultValue) {
        mLoading = true;
        super.onSetInitialValue(restorePersistedValue, defaultValue);
        mLoading = false;
    }

    @Override
    protected boolean persistBoolean(boolean value) {
        return mLoading || super.persistBoolean(value);
    }

    @Override
    protected boolean isPersisted() {
        return !SystemProperties.get(getKey(), "").isEmpty();
    }

    @Override
    protected void putBoolean(String key, boolean value) {
        SystemProperties.set(key, Boolean.toString(value));
        SystemPropPoker.getInstance().poke();
    }

    @Override
    protected boolean getBoolean(String key, boolean defaultValue) {
        return SystemProperties.getBoolean(key, defaultValue);
    }
}
