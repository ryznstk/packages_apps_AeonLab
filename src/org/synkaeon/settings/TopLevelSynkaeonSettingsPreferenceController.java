/*
 * SPDX-FileCopyrightText: Evolution X
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings;

import android.content.Context;

import androidx.preference.Preference;

import com.android.settings.R;
import com.android.settings.core.BasePreferenceController;

import java.util.Random;

public class TopLevelSynkaeonSettingsPreferenceController extends BasePreferenceController {

    // Static so that a new homepage doesn't start with the last one either
    private static int sLastIndex = -1;

    private final String[] mTaglines;
    private final Random mRandom = new Random();
    private String mTagline;

    public TopLevelSynkaeonSettingsPreferenceController(Context context,
            String preferenceKey) {
        super(context, preferenceKey);
        mTaglines = context.getResources().getStringArray(R.array.aeonlab_dashboard_taglines);
        pickTagline();
    }

    @Override
    public int getAvailabilityStatus() {
        return AVAILABLE;
    }

    @Override
    public void updateState(Preference preference) {
        // Runs whenever the homepage shows, which can stay alive for days in the background
        pickTagline();
        super.updateState(preference);
    }

    @Override
    public CharSequence getSummary() {
        return mTagline;
    }

    /** Picks any tagline but the last one. */
    private void pickTagline() {
        int index = mRandom.nextInt(mTaglines.length);
        if (index == sLastIndex) {
            index = (index + 1) % mTaglines.length;
        }
        sLastIndex = index;
        mTagline = mTaglines[index];
    }
}
