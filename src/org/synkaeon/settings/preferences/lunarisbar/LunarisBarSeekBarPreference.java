/*
 * Copyright (C) 2024-2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.preferences.lunarisbar;

import android.content.Context;
import android.util.AttributeSet;

import com.google.android.material.slider.LabelFormatter;

import org.synkaeon.settings.preferences.CustomSeekBarPreference;

/** Uses AeonLab's native CustomSeekBarPreference with Lunaris Bar value formatting. */
public class LunarisBarSeekBarPreference extends CustomSeekBarPreference {
    public LunarisBarSeekBarPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        setLabelFormater(new LabelFormatter() {
            @Override
            public String getFormattedValue(float value) {
                return formatLunarisValue((int) value);
            }
        });
    }

    public void setDefaultValue(int defaultValue, boolean update) {
        setDefaultValue(Integer.valueOf(defaultValue));
        if (update) {
            setValue(defaultValue);
        }
    }

    @Override
    public void setValue(int value) {
        super.setValue(value);
        notifyChanged();
    }

    protected String formatLunarisValue(int value) {
        String key = getKey();
        if (key == null) return Integer.toString(value);
        if (key.equals("animation_speed")) return (value / 100f) + "×";
        if (key.equals("outline_width")) return (value / 10f) + " dp";
        if (key.contains("scale") || key.contains("opacity")) return value + "%";
        if (key.endsWith("delay") || key.equals("hide_after")) return value + " s";
        if (key.equals("minutes")) return getContext().getString(
                com.android.settings.R.string.lunaris_bar_minutes_value, value);
        if (key.equals("columns")) return Integer.toString(value);
        return value + " dp";
    }
}
