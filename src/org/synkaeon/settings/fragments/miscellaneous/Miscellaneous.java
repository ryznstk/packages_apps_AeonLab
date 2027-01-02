/*
 * SPDX-FileCopyrightText: Evolution X
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments.miscellaneous;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.Context;
import android.content.res.Resources;
import android.os.Bundle;
import android.os.UserHandle;
import android.provider.Settings;

import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.Preference.OnPreferenceChangeListener;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;
import androidx.preference.SwitchPreferenceCompat;

import com.android.internal.logging.nano.MetricsProto.MetricsEvent;
import com.android.internal.util.synkaeon.Utils;
import com.android.settings.R;
import com.android.settings.search.BaseSearchIndexProvider;
import com.android.settingslib.search.SearchIndexable;

import java.util.List;

import lineageos.providers.LineageSettings;

import org.synkaeon.settings.fragments.TilePageFragment;
import org.synkaeon.settings.preferences.CustomSeekBarPreference;
import org.synkaeon.settings.preferences.SystemSettingSwitchPreference;
import org.synkaeon.settings.utils.PreferenceUtils;

import static org.lineageos.internal.util.DeviceKeysConstants.*;

@SearchIndexable
public class Miscellaneous extends TilePageFragment implements
        Preference.OnPreferenceChangeListener {

    private static final String TAG = "Miscellaneous";

    private static final String KEY_THREE_FINGERS_SWIPE = "three_fingers_swipe";
    private static final String KEY_SHAKE_ACTION =
            LineageSettings.System.KEY_SHAKE_GESTURE_ACTION;
    private static final String FLASHLIGHT_CALL_PREF = "flashlight_on_call";
    private static final String FLASHLIGHT_DND_PREF = "flashlight_on_call_ignore_dnd";
    private static final String FLASHLIGHT_RATE_PREF = "flashlight_on_call_rate";

    private ListPreference mThreeFingersSwipeAction;
    private ListPreference mShakeAction;
    private ListPreference mFlashOnCall;
    private SwitchPreferenceCompat mFlashOnCallIgnoreDND;
    private CustomSeekBarPreference mFlashOnCallRate;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        addPreferencesFromResource(R.xml.synkaeon_settings_miscellaneous);

        Context mContext = getActivity().getApplicationContext();
        final ContentResolver resolver = mContext.getContentResolver();
        final PreferenceScreen prefScreen = getPreferenceScreen();
        final Resources res = mContext.getResources();

        Action threeFingersSwipeAction = Action.fromSettings(getContentResolver(),
                LineageSettings.System.KEY_THREE_FINGERS_SWIPE_ACTION,
                Action.NOTHING);
        mThreeFingersSwipeAction = initList(KEY_THREE_FINGERS_SWIPE, threeFingersSwipeAction);

        mShakeAction = findPreference(KEY_SHAKE_ACTION);
        mShakeAction.setOnPreferenceChangeListener(this);

        if (!Utils.deviceHasFlashlight(mContext)) {
            prefScreen.removePreference(prefScreen.findPreference(FLASHLIGHT_CALL_PREF));
            prefScreen.removePreference(prefScreen.findPreference(FLASHLIGHT_DND_PREF));
            prefScreen.removePreference(prefScreen.findPreference(FLASHLIGHT_RATE_PREF));
        } else {
            mFlashOnCall = (ListPreference)
                    prefScreen.findPreference(FLASHLIGHT_CALL_PREF);
            mFlashOnCall.setOnPreferenceChangeListener(this);

            mFlashOnCallIgnoreDND = (SwitchPreferenceCompat)
                    prefScreen.findPreference(FLASHLIGHT_DND_PREF);
            int value = Settings.System.getInt(resolver,
                    Settings.System.FLASHLIGHT_ON_CALL, 0);

            mFlashOnCallRate = (CustomSeekBarPreference)
                    prefScreen.findPreference(FLASHLIGHT_RATE_PREF);

            mFlashOnCallIgnoreDND.setEnabled(value > 1);
            mFlashOnCallRate.setEnabled(value > 0);
        }
    }

    private ListPreference initList(String key, Action value) {
        return initList(key, value.ordinal());
    }

    private ListPreference initList(String key, int value) {
        ListPreference list = (ListPreference) getPreferenceScreen().findPreference(key);
        if (list == null) return null;
        list.setValue(Integer.toString(value));
        list.setSummary(list.getEntry());
        list.setOnPreferenceChangeListener(this);
        return list;
    }

    private boolean handleListChange(ListPreference pref, Object newValue, String setting) {
        if (!(newValue instanceof String)) {
            return false;
        }
        if (LaunchAppAction.isLaunchApp(newValue)) {
            // The picker sets the action once an app is picked.
            LaunchAppAction.openPicker(getContext(), setting, pref.getTitle(),
                    getMetricsCategory());
            return false;
        }
        String value = (String) newValue;
        int index = pref.findIndexOfValue(value);
        if (index < 0) {
            return false;
        }
        final int intValue;
        try {
            intValue = Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return false;
        }
        pref.setSummary(pref.getEntries()[index]);
        LineageSettings.System.putIntForUser(
                getContentResolver(), setting, intValue, UserHandle.USER_CURRENT);
        return true;
    }

    @Override
    public boolean onPreferenceChange(Preference preference, Object newValue) {
        final Context context = getContext();
        final ContentResolver resolver = context.getContentResolver();
        if (preference == mThreeFingersSwipeAction) {
            return handleListChange((ListPreference) preference, newValue,
                    LineageSettings.System.KEY_THREE_FINGERS_SWIPE_ACTION);
        } else if (preference == mShakeAction) {
            if (LaunchAppAction.isLaunchApp(newValue)) {
                // The picker sets the action once an app is picked.
                LaunchAppAction.openPicker(context, KEY_SHAKE_ACTION, mShakeAction.getTitle(),
                        getMetricsCategory());
                return false;
            }
            mShakeAction.setSummary("%s");
            return true;
        } else if (preference == mFlashOnCall) {
            int value = Integer.parseInt((String) newValue);
            mFlashOnCallIgnoreDND.setEnabled(value > 1);
            mFlashOnCallRate.setEnabled(value > 0);
            return true;
        }
        return false;
    }

    @Override
    public void onResume() {
        super.onResume();
        PreferenceUtils.reloadCustomPrimarySwitches(getPreferenceScreen());

        // An app picked for "Open app" changes the action setting, so reload the list.
        if (mThreeFingersSwipeAction != null) {
            final String setting = LineageSettings.System.KEY_THREE_FINGERS_SWIPE_ACTION;
            mThreeFingersSwipeAction.setValue(Integer.toString(Action.fromSettings(
                    getContentResolver(), setting, Action.NOTHING).ordinal()));
            if (LaunchAppAction.isLaunchApp(mThreeFingersSwipeAction.getValue())) {
                mThreeFingersSwipeAction.setSummary(getLaunchAppSummary(setting));
            } else {
                mThreeFingersSwipeAction.setSummary(mThreeFingersSwipeAction.getEntry());
            }
        }
        if (mShakeAction != null) {
            mShakeAction.setValue(Integer.toString(Action.fromSettings(
                    getContentResolver(), KEY_SHAKE_ACTION, Action.NOTHING).ordinal()));
            mShakeAction.setSummary(LaunchAppAction.isLaunchApp(mShakeAction.getValue())
                    ? getLaunchAppSummary(KEY_SHAKE_ACTION) : "%s");
        }
    }

    /** A list preference takes its summary as a format, which the name of an app is not. */
    private String getLaunchAppSummary(String setting) {
        return LaunchAppAction.getSummary(getContext(), setting).toString().replace("%", "%%");
    }

    @Override
    public int getMetricsCategory() {
        return MetricsEvent.AEONLAB;
    }

    public static final BaseSearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new BaseSearchIndexProvider(R.xml.synkaeon_settings_miscellaneous) {

                @Override
                public List<String> getNonIndexableKeys(Context context) {
                    List<String> keys = super.getNonIndexableKeys(context);
                    final Resources res = context.getResources();

                    if (!Utils.deviceHasFlashlight(context)) {
                        keys.add(FLASHLIGHT_CALL_PREF);
                        keys.add(FLASHLIGHT_DND_PREF);
                        keys.add(FLASHLIGHT_RATE_PREF);
                    }

                    return keys;
                }
            };
}
