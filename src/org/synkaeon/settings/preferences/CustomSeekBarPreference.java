/*
 * Copyright (C) 2016-2025 crDroid Android Project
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

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.TypedArray;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

import com.android.settings.R;
import com.android.settingslib.widget.SliderPreference;

import com.google.android.material.slider.LabelFormatter;
import com.google.android.material.slider.Slider;

import org.synkaeon.settings.utils.AeonLabStyle;

import java.util.function.IntConsumer;

public class CustomSeekBarPreference extends SliderPreference {

    private static final String SETTINGS_NS = "http://schemas.android.com/apk/res/com.android.settings";
    private static final String ANDROIDNS = "http://schemas.android.com/apk/res/android";

    private static final float DISABLED_ALPHA = .38f;

    private boolean mShowSign;
    @Nullable
    private String mUnits = "";
    @Nullable
    private String mDefaultValueText;
    private boolean mDefaultValueTextExists;
    private boolean mDefaultValueExists;
    private int mDefaultValue;

    private CharSequence mUserSummary;  

    private boolean mInUserDrag = false;
    private boolean mExpressive;
    private boolean mLoading;

    @Nullable private IntConsumer mOnDragListener;
    @Nullable private Runnable mOnDragEndListener;

    public CustomSeekBarPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        readLegacyAttrs(context, attrs);
        initDefaults();
        mUserSummary = super.getSummary();
        updateSummaryNow();
    }

    public CustomSeekBarPreference(Context context) {
        super(context, null);
        initDefaults();
        mUserSummary = super.getSummary();
        updateSummaryNow();
    }

    private void initDefaults() {
        mExpressive = AeonLabStyle.isExpressive(getContext());
        if (mExpressive) setLayoutResource(R.layout.expressive_preference_slider);
        setShowSliderValue(true);
        setHapticFeedbackMode(HAPTIC_FEEDBACK_MODE_ON_TICKS);
        setLabelFormater(new LabelFormatter() {
            @Override public String getFormattedValue(float value) {
                return formatValueForSummary((int) value);
            }
        });
    }

    private void readLegacyAttrs(Context c, AttributeSet attrs) {
        if (attrs == null) return;
        final TypedArray a = c.obtainStyledAttributes(attrs, R.styleable.CustomSeekBarPreference);
        try {
            mShowSign = a.getBoolean(R.styleable.CustomSeekBarPreference_showSign, false);
            final String units = a.getString(R.styleable.CustomSeekBarPreference_units);
            if (units != null) mUnits = units;

            final boolean continuous = a.getBoolean(
                    R.styleable.CustomSeekBarPreference_continuousUpdates, false);
            setUpdatesContinuously(continuous);

            mDefaultValueText = a.getString(
                    R.styleable.CustomSeekBarPreference_defaultValueText);
            mDefaultValueTextExists = mDefaultValueText != null && !mDefaultValueText.isEmpty();

            String defaultValue = attrs.getAttributeValue(ANDROIDNS, "defaultValue");
            if (defaultValue == null) {
                defaultValue = attrs.getAttributeValue(SETTINGS_NS, "defaultValue");
            }
            if (defaultValue != null && !defaultValue.isEmpty()) {
                try {
                    mDefaultValue = Integer.parseInt(defaultValue);
                    mDefaultValueExists = true;
                } catch (NumberFormatException ignored) {
                    mDefaultValueExists = false;
                }
            }

            int interval = attrs.getAttributeIntValue(SETTINGS_NS, "interval", 0);
            if (interval == 0) {
                interval = attrs.getAttributeIntValue(ANDROIDNS, "interval", 0);
            }
            if (interval > 0) setSliderIncrement(interval);

            // SliderPreference only reads the minimum from the namespace of the app
            setMin(attrs.getAttributeIntValue(ANDROIDNS, "min", getMin()));

            // Guard against improper slider increment
            int min = getMin();
            int max = getMax();
            int span = Math.max(0, max - min);

            int step = getSliderIncrement();
            if (step <= 0 || span == 0) {
                setSliderIncrement(1); // Always use discrete steps for CustomSeekBarPreference
            } else if ((span % step) != 0) {
                int gcd = gcd(span, step);
                if (gcd <= 0) gcd = 1;
                setSliderIncrement(gcd);
            }
        } catch (Throwable ignored) {
            // keep safe defaults
        } finally {
            a.recycle();
        }
    }

    @Override
    public void setSummary(CharSequence summary) {
        mUserSummary = summary;
        updateSummaryNow();
    }

    /** Shows the default of an absent setting without storing it. */
    @Override
    protected void onSetInitialValue(@Nullable Object defaultValue) {
        mLoading = true;
        super.onSetInitialValue(defaultValue);
        mLoading = false;
    }

    @Override
    protected boolean persistInt(int value) {
        return mLoading || super.persistInt(value);
    }

    /**
     * Material's slider throws on a value between its steps, which a page whose steps changed,
     * or adb, can leave saved. Hand the slider the step nearest the saved value instead.
     */
    @Override
    protected int getPersistedInt(int defaultReturnValue) {
        return snapToStep(super.getPersistedInt(defaultReturnValue));
    }

    private int snapToStep(int value) {
        int step = getSliderIncrement();
        int min = getMin();
        if (step <= 1 || value <= min || value >= getMax()) {
            return value;
        }
        return min + Math.round((value - min) / (float) step) * step;
    }

    @Override
    public void setValue(int sliderValue) {
        super.setValue(sliderValue);
        if (!mInUserDrag) updateSummaryNow();
    }

    private void updateSummaryNow() {
        // The value has its own view in the expressive style, see bindValue.
        super.setSummary(mExpressive ? mUserSummary : composeSummary(getValue()));
    }

    private String formatValueForSummary(int v) {
        if (mDefaultValueExists && mDefaultValueTextExists && v == mDefaultValue) {
            return mDefaultValueText;
        }
        String s = String.valueOf(v);
        if (mShowSign && v > 0) s = "+" + s;
        if (mUnits != null && !mUnits.isEmpty()) s = s + " " + mUnits;
        return s;
    }

    private CharSequence composeSummary(int value) {
        final String text = formatValueForSummary(value);
        return mUserSummary == null || mUserSummary.length() == 0
                ? text : text + " \u2022 " + mUserSummary;
    }

    /** Shows {@code value} in its pill, and the reset button when it is not the default. */
    private void bindValue(PreferenceViewHolder holder, int value) {
        if (!mExpressive) {
            final TextView summary = (TextView) holder.findViewById(android.R.id.summary);
            if (summary != null) summary.setText(composeSummary(value));
            return;
        }
        final TextView valueView = (TextView) holder.findViewById(R.id.slider_value);
        if (valueView != null) {
            valueView.setText(formatValueForSummary(value));
        }
        final View reset = holder.findViewById(R.id.slider_reset);
        if (reset != null) {
            reset.setVisibility(isEnabled() && mDefaultValueExists && value != mDefaultValue
                    ? View.VISIBLE : View.GONE);
        }
    }

    @Override
    public void setDefaultValue(Object defaultValue) {
        if (defaultValue instanceof Integer) {
            mDefaultValueExists = true;
            mDefaultValue = (Integer) defaultValue;
        }
        super.setDefaultValue(defaultValue);
        updateSummaryNow();
    }

    @Override
    public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);

        bindValue(holder, getValue());
        final View reset = holder.findViewById(R.id.slider_reset);
        if (reset != null) {
            reset.setOnClickListener(v -> performReset());
        }

        ViewGroup minusFrame = (ViewGroup) holder.findViewById(
                com.android.settingslib.widget.preference.slider.R.id.icon_start_frame);
        ImageView minusIcon = (ImageView) holder.findViewById(
                com.android.settingslib.widget.preference.slider.R.id.icon_start);

        ViewGroup plusFrame = (ViewGroup) holder.findViewById(
                com.android.settingslib.widget.preference.slider.R.id.icon_end_frame);
        ImageView plusIcon = (ImageView) holder.findViewById(
                com.android.settingslib.widget.preference.slider.R.id.icon_end);

        final Slider slider = (Slider) holder.findViewById(
                com.android.settingslib.widget.preference.slider.R.id.slider);

        int stepForClicks = Math.max(1, getSliderIncrement());

        if (minusFrame != null && minusIcon != null) {
            minusFrame.setVisibility(View.VISIBLE);
            minusIcon.setImageResource(R.drawable.ic_slider_minus);
            minusFrame.setOnClickListener(v -> {
                if (!isEnabled()) return;
                int base = slider != null ? Math.round(slider.getValue()) : getValue();
                int newVal = Math.max(getMin(), base - stepForClicks);
                applyUserValue(newVal, slider);
                updatePlusMinusEnabledStates(holder);
            });
        }

        if (plusFrame != null && plusIcon != null) {
            plusFrame.setVisibility(View.VISIBLE);
            plusIcon.setImageResource(R.drawable.ic_slider_plus);
            plusFrame.setOnClickListener(v -> {
                if (!isEnabled()) return;
                int base = slider != null ? Math.round(slider.getValue()) : getValue();
                int newVal = Math.min(getMax(), base + stepForClicks);
                applyUserValue(newVal, slider);
                updatePlusMinusEnabledStates(holder);
            });
        }

        if (!mExpressive) {
            bindResetIcon(holder);
            // The expressive layout tints these itself.
            final ColorStateList tint = getContext().getColorStateList(
                    com.android.settingslib.widget.theme.R.color
                            .settingslib_materialColorOnSurfaceVariant);
            if (minusIcon != null) minusIcon.setImageTintList(tint);
            if (plusIcon != null) plusIcon.setImageTintList(tint);
        }

        updatePlusMinusEnabledStates(holder);

        if (slider != null) {
            slider.addOnChangeListener((s, value, fromUser) -> {
                if (fromUser) {
                    if (mInUserDrag && mOnDragListener != null) {
                        mOnDragListener.accept((int) value);
                    }
                    bindValue(holder, (int) value);
                    updatePlusMinusEnabledStates(holder);
                }
            });
            slider.addOnSliderTouchListener(new Slider.OnSliderTouchListener() {
                @Override
                public void onStartTrackingTouch(@NonNull Slider s) {
                    mInUserDrag = true;
                }

                @Override
                public void onStopTrackingTouch(@NonNull Slider s) {
                    mInUserDrag = false;
                    applyUserValue(Math.round(s.getValue()), s);
                    if (mOnDragEndListener != null) mOnDragEndListener.run();
                    updatePlusMinusEnabledStates(holder);
                }
            });
        }
    }

    @Override
    public void onDependencyChanged(@NonNull Preference dependency, boolean disableDependent) {
        super.onDependencyChanged(dependency, disableDependent);
        notifyChanged();
    }

    /**
     * Sets what gets the values that the slider passes while it is dragged, which are not stored,
     * and what is called after the drag, once the value it ended at is stored or refused.
     */
    public void setOnDragListener(@Nullable IntConsumer onDrag, @Nullable Runnable onEnd) {
        mOnDragListener = onDrag;
        mOnDragEndListener = onEnd;
    }

    private void applyUserValue(int newVal, @Nullable Slider slider) {
        if (newVal == getValue()) return;
        if (!callChangeListener(newVal)) {
            if (slider != null) slider.setValue(getValue());
            return;
        }
        setValue(newVal);
        updateSummaryNow();
        notifyChanged();
    }

    private static int gcd(int a, int b) {
        a = Math.abs(a); b = Math.abs(b);
        if (a == 0) return b;
        if (b == 0) return a;
        while (b != 0) {
            int t = b; b = a % b; a = t;
        }
        return a;
    }

    private void updatePlusMinusEnabledStates(PreferenceViewHolder holder) {
        View minusFrame = holder.findViewById(
                com.android.settingslib.widget.preference.slider.R.id.icon_start_frame);
        ImageView minusIcon = (ImageView) holder.findViewById(
                com.android.settingslib.widget.preference.slider.R.id.icon_start);
        View plusFrame = holder.findViewById(
                com.android.settingslib.widget.preference.slider.R.id.icon_end_frame);
        ImageView plusIcon = (ImageView) holder.findViewById(
                com.android.settingslib.widget.preference.slider.R.id.icon_end);
        boolean enabled = isEnabled();
        int value = getValue();

        if (minusFrame != null && minusIcon != null) {
            int min = getMin();
            minusFrame.setEnabled(enabled && (value > min));
            minusIcon.setAlpha(minusFrame.isEnabled() ? 1f : DISABLED_ALPHA);
        }
        if (plusFrame  != null && plusIcon != null) {
            int max = getMax();
            plusFrame.setEnabled(enabled && (value < max));
            plusIcon.setAlpha(plusFrame.isEnabled() ? 1f : DISABLED_ALPHA);
        }
    }

    /** The plain style resets with an icon at the end of the line below the slider. */
    private void bindResetIcon(PreferenceViewHolder holder) {
        final TextView end = (TextView) holder.findViewById(android.R.id.text2);
        final View frame = holder.findViewById(
                com.android.settingslib.widget.preference.slider.R.id.label_frame);
        if (end == null || !mDefaultValueExists) return;
        if (frame != null) frame.setVisibility(View.VISIBLE);
        final Drawable icon = end.getContext().getDrawable(R.drawable.ic_custom_seekbar_reset);
        final float density = end.getResources().getDisplayMetrics().density;
        end.setVisibility(View.VISIBLE);
        end.setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, icon, null);
        end.setCompoundDrawablePadding(Math.round(6 * density));
        end.setClickable(isEnabled());
        end.setFocusable(isEnabled());
        end.setOnTouchListener((v, event) -> {
            if (!isEnabled() || event.getAction() != MotionEvent.ACTION_UP) return false;
            final float reach = end.getPaddingEnd() + icon.getIntrinsicWidth() + 8 * density;
            final boolean rtl = end.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
            if (rtl ? event.getX() > reach : event.getX() < end.getWidth() - reach) return false;
            performReset();
            return true;
        });
    }

    private void performReset() {
        if (mDefaultValueExists) {
            applyUserValue(mDefaultValue, null);
        }
    }
}
