/*
 * SPDX-FileCopyrightText: Evolution X
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments.notifications;

import android.content.ContentResolver;
import android.os.Bundle;
import android.os.UserHandle;
import android.provider.Settings;

import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.Preference.OnPreferenceChangeListener;

import com.android.internal.logging.nano.MetricsProto.MetricsEvent;

import com.android.settings.R;
import com.android.settings.search.BaseSearchIndexProvider;
import com.android.settingslib.search.SearchIndexable;
import com.android.settingslib.widget.LayoutPreference;

import org.synkaeon.settings.fragments.AeonLabPageFragment;
import org.synkaeon.settings.utils.PreferenceUtils;

@SearchIndexable
public class Notifications extends AeonLabPageFragment implements
        Preference.OnPreferenceChangeListener {

    private static final String TAG = "Notifications";

    private static final String KEY_CARDS = "notification_card_style";
    private static final String KEY_HEADS_UP = "heads_up_card_style";
    private static final String KEY_TOAST = "toast_style";
    private static final String KEY_SYSTEM_STYLE = "system_style";
    private static final String KEY_LIQUID_GLASS = "liquid_glass";
    private static final String KEY_LOOK_PREVIEW = "notification_look_preview";
    /** The value of a look that follows the style of the whole system. */
    private static final int FOLLOW = -1;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        addPreferencesFromResource(R.xml.synkaeon_settings_notifications);
        for (String key : new String[] {KEY_CARDS, KEY_HEADS_UP, KEY_TOAST}) {
            findPreference(key).setOnPreferenceChangeListener(this);
        }
    }

    private int readStyle(String key, int defaultValue) {
        final ContentResolver resolver = getContext().getContentResolver();
        return Settings.Secure.getIntForUser(resolver, key, defaultValue, UserHandle.USER_CURRENT);
    }

    /** Shows what each look is now, with {@code changed} as it is about to be stored. */
    private void updateLooks(String changed, int value) {
        final int cards = updateLook(KEY_CARDS, changed, value);
        final int headsUp = updateLook(KEY_HEADS_UP, changed, value);
        final int toast = updateLook(KEY_TOAST, changed, value);
        final LayoutPreference preview = findPreference(KEY_LOOK_PREVIEW);
        final NotificationStylePreviewView view =
                preview.findViewById(R.id.notification_style_preview);
        view.setStyles(cards, headsUp, toast);
    }

    /** Sets the summary of a look and returns the style that it has. */
    private int updateLook(String key, String changed, int value) {
        final ListPreference pref = findPreference(key);
        final int own = key.equals(changed) ? value : readStyle(key, FOLLOW);
        final int style = own == FOLLOW
                ? readStyle(KEY_SYSTEM_STYLE, NotificationStylePreviewView.STOCK) : own;
        int index = pref.findIndexOfValue(String.valueOf(style));
        // SystemUI takes an unknown style for the stock one.
        if (index <= 0) {
            index = pref.findIndexOfValue(String.valueOf(NotificationStylePreviewView.STOCK));
        }
        final CharSequence name = pref.getEntries()[index];
        CharSequence summary = own == FOLLOW
                ? getString(R.string.notification_look_follow_summary, name) : name;
        final boolean isStock = Integer.parseInt(pref.getEntryValues()[index].toString())
                == NotificationStylePreviewView.STOCK;
        if (!KEY_TOAST.equals(key) && !isStock && readStyle(KEY_LIQUID_GLASS, 0) != 0) {
            summary = getString(R.string.notification_look_glass_summary, summary);
        }
        pref.setSummary(summary);
        return Integer.parseInt(pref.getEntryValues()[index].toString());
    }

    @Override
    public boolean onPreferenceChange(Preference preference, Object newValue) {
        final String key = preference.getKey();
        if (KEY_CARDS.equals(key) || KEY_HEADS_UP.equals(key) || KEY_TOAST.equals(key)) {
            updateLooks(key, Integer.parseInt((String) newValue));
            return true;
        }
        return false;
    }

    @Override
    public void onResume() {
        super.onResume();
        PreferenceUtils.reloadCustomPrimarySwitches(getPreferenceScreen());
        // The system style and Liquid Glass are set on other pages.
        updateLooks(null, FOLLOW);
    }

    @Override
    public int getMetricsCategory() {
        return MetricsEvent.AEONLAB;
    }

    public static final BaseSearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new BaseSearchIndexProvider(R.xml.synkaeon_settings_notifications);
}
