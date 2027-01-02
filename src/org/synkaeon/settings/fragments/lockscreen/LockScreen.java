/*
 * SPDX-FileCopyrightText: Evolution X
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments.lockscreen;

import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.UserHandle;
import android.provider.Settings;

import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.Preference.OnPreferenceChangeListener;
import androidx.preference.PreferenceCategory;
import androidx.preference.SwitchPreferenceCompat;

import com.android.internal.logging.nano.MetricsProto.MetricsEvent;
import com.android.settings.R;
import com.android.settings.search.BaseSearchIndexProvider;
import com.android.settingslib.search.SearchIndexable;

import java.util.List;

import org.synkaeon.settings.fragments.TilePageFragment;
import org.synkaeon.settings.preferences.SecureSettingSwitchPreference;
import org.synkaeon.settings.utils.DeviceUtils;
import org.synkaeon.settings.utils.PixelAmbientIndicationDetector;
import org.synkaeon.settings.utils.PreferenceUtils;

import org.omnirom.omnijaws.client.OmniJawsClient;

@SearchIndexable
public class LockScreen extends TilePageFragment implements
        Preference.OnPreferenceChangeListener {

    private static final String TAG = "LockScreen";

    private static final String KEY_NOW_PLAYING = "now_playing_enabled";
    private static final String KEY_NOW_PLAYING_ON_DEMAND = "now_playing_on_demand";
    private static final String KEY_NOW_PLAYING_SAVED = "now_playing_saved_songs";
    private static final String KEY_FACE_ANIMATION = "face_unlock_animation";
    private static final String KEY_FP_ERROR = "fp_error_vibrate";
    private static final String KEY_FP_SUCCESS = "fp_success_vibrate";
    private static final String KEY_SMARTSPACE = "lockscreen_smartspace_enabled";
    private static final String KEY_WEATHER = "lockscreen_weather_enabled";
    private static final String LOCKSCREEN_GESTURES_CATEGORY = "lockscreen_gestures_category";
    private static final String KEY_WIDGETS_CATEGORY = "lock_screen_widgets_category";
    private static final String KEY_CREATE_MY_WIDGET = "create_my_widget";

    private static final String KEY_NOTIFICATION_LAYOUT = "lockscreen_notification_layout";
    private static final String LAYOUT_CARDS = "0";
    private static final String LAYOUT_PILE = "1";
    /** The pile as a part of the ColorOS style. */
    private static final String KEY_COLOROS_PILE = "cos_notification_pile";

    private static final String CREATE_MY_WIDGET_PACKAGE = "com.google.android.apps.yourwidget";
    private static final String CREATE_MY_WIDGET_ACTIVITY =
            "com.google.android.apps.ai.llmwidgets.widgetconfighome.LlmWidgetConfigActivity";

    private SwitchPreferenceCompat mFpErrorVib;
    private SwitchPreferenceCompat mFpSuccessVib;
    private SwitchPreferenceCompat mSmartspace;
    private SwitchPreferenceCompat mWeather;
    private ListPreference mNotificationLayout;
    private AodPreferences mAod;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        addPreferencesFromResource(R.xml.synkaeon_settings_lock_screen);

        final Context context = getContext();

        final PreferenceCategory gestCategory = findPreference(LOCKSCREEN_GESTURES_CATEGORY);

        mFpSuccessVib = findPreference(KEY_FP_SUCCESS);
        mFpErrorVib = findPreference(KEY_FP_ERROR);

        boolean hasFingerprint = DeviceUtils.hasFingerprint(context);
        if (!hasFingerprint || !DeviceUtils.hasVibrator(context)) {
            gestCategory.removePreference(mFpSuccessVib);
            gestCategory.removePreference(mFpErrorVib);
        }

        // Pixels with Android System Intelligence provide Now Playing natively
        if (PixelAmbientIndicationDetector.INSTANCE.shouldUseNativeAmbientIndication(context)) {
            final Preference nowPlaying = findPreference(KEY_NOW_PLAYING);
            final Preference onDemand = findPreference(KEY_NOW_PLAYING_ON_DEMAND);
            nowPlaying.setEnabled(false);
            nowPlaying.setSummary(R.string.nowplaying_pixel_native_summary);
            onDemand.setEnabled(false);

            // The saved songs list is only filled by the non-Pixel indication
            final Preference savedSongs = findPreference(KEY_NOW_PLAYING_SAVED);
            if (savedSongs != null) {
                savedSongs.getParent().removePreference(savedSongs);
            }
        }

        if (!DeviceUtils.hasFace(context)) {
            final Preference faceAnim = findPreference(KEY_FACE_ANIMATION);
            if (faceAnim != null) {
                faceAnim.getParent().removePreference(faceAnim);
            }
        }

        updateCreateMyWidget();

        mSmartspace = findPreference(KEY_SMARTSPACE);
        mSmartspace.setOnPreferenceChangeListener(this);

        mWeather = findPreference(KEY_WEATHER);

        mNotificationLayout = findPreference(KEY_NOTIFICATION_LAYOUT);
        mNotificationLayout.setOnPreferenceChangeListener(this);

        mAod = new AodPreferences(context, getPreferenceScreen());

        updateWeatherSettings();
    }

    @Override
    public boolean onPreferenceChange(Preference preference, Object newValue) {
        if (preference == mSmartspace) {
            mSmartspace.setChecked((Boolean) newValue);
            updateWeatherSettings();
            return true;
        } else if (preference == mNotificationLayout) {
            // The pile of the ColorOS style would stay otherwise.
            if (LAYOUT_CARDS.equals(newValue) && isColorOsPileOn()) {
                Settings.Secure.putIntForUser(getContext().getContentResolver(),
                        KEY_COLOROS_PILE, 0, UserHandle.USER_CURRENT);
            }
            return true;
        }
        return false;
    }

    private boolean isColorOsPileOn() {
        return Settings.Secure.getIntForUser(getContext().getContentResolver(),
                KEY_COLOROS_PILE, 0, UserHandle.USER_CURRENT) == 1;
    }

    /** Shows the pile that the ColorOS style turned on, without storing it as a choice here. */
    private void updateNotificationLayout() {
        final String stored = Settings.Secure.getStringForUser(getContext().getContentResolver(),
                KEY_NOTIFICATION_LAYOUT, UserHandle.USER_CURRENT);
        final boolean isCards = stored == null || LAYOUT_CARDS.equals(stored);
        mNotificationLayout.setPersistent(false);
        mNotificationLayout.setValue(isCards
                ? (isColorOsPileOn() ? LAYOUT_PILE : LAYOUT_CARDS) : stored);
        mNotificationLayout.setPersistent(true);
    }

    /**
     * The system image only ships a code-less stub of Create My Widget; the config
     * activity exists once the real app is installed from Play. Show the entry only
     * when that activity resolves, so stubbed or disabled installs stay hidden.
     */
    private static boolean isCreateMyWidgetAvailable(Context context) {
        final Intent intent = new Intent(Intent.ACTION_MAIN)
                .setClassName(CREATE_MY_WIDGET_PACKAGE, CREATE_MY_WIDGET_ACTIVITY);
        return context.getPackageManager().resolveActivity(intent, 0) != null;
    }

    private void updateCreateMyWidget() {
        final PreferenceCategory category = findPreference(KEY_WIDGETS_CATEGORY);
        if (category != null) {
            category.setVisible(isCreateMyWidgetAvailable(getContext()));
        }
    }

    private void updateWeatherSettings() {
        mSmartspace.setEnabled(true);
        mSmartspace.setSummary(R.string.lockscreen_smartspace_summary);

        final boolean weatherEnabled = OmniJawsClient.get().isOmniJawsEnabled(getContext());
        final boolean smartspaceEnabled = mSmartspace.isChecked();
        final boolean weatherAvailable = weatherEnabled && !smartspaceEnabled;
        mWeather.setEnabled(weatherAvailable);
        if (!weatherEnabled) {
            mWeather.setSummary(R.string.lockscreen_weather_enabled_info);
        } else if (smartspaceEnabled) {
            mWeather.setSummary(R.string.lockscreen_weather_smartspace_info);
        } else {
            mWeather.setSummary(R.string.lockscreen_weather_summary);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        updateWeatherSettings();
        updateCreateMyWidget();
        updateNotificationLayout();
        mAod.update();
        PreferenceUtils.reloadCustomPrimarySwitches(getPreferenceScreen());
    }

    @Override
    public int getMetricsCategory() {
        return MetricsEvent.AEONLAB;
    }

    public static final BaseSearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new BaseSearchIndexProvider(R.xml.synkaeon_settings_lock_screen) {

                @Override
                public List<String> getNonIndexableKeys(Context context) {
                    List<String> keys = super.getNonIndexableKeys(context);

                    if (PixelAmbientIndicationDetector.INSTANCE
                            .shouldUseNativeAmbientIndication(context)) {
                        keys.add(KEY_NOW_PLAYING);
                        keys.add(KEY_NOW_PLAYING_ON_DEMAND);
                    }

                    boolean hasFingerprint = DeviceUtils.hasFingerprint(context);
                    if (!hasFingerprint || !DeviceUtils.hasVibrator(context)) {
                        keys.add(KEY_FP_SUCCESS);
                        keys.add(KEY_FP_ERROR);
                    }

                    if (!DeviceUtils.hasFace(context)) {
                        keys.add(KEY_FACE_ANIMATION);
                    }

                    if (!isCreateMyWidgetAvailable(context)) {
                        keys.add(KEY_CREATE_MY_WIDGET);
                    }

                    keys.addAll(AodPreferences.nonIndexableKeys(context));

                    return keys;
                }
            };
}
