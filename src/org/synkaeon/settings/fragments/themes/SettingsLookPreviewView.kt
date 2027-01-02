/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments.themes

import android.content.Context
import android.graphics.Outline
import android.graphics.Rect
import android.util.AttributeSet
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.CompoundButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.android.settings.R
import com.android.settings.widget.HomepageBadge
import com.android.settingslib.look.R as LookR
import com.android.settingslib.look.SettingsLook
import com.android.settingslib.look.SettingsLookChoice
import com.android.settingslib.widget.DrawableStateLayout
import com.android.settingslib.widget.SettingsLookRows
import com.android.settingslib.widget.theme.R as ThemeR

/**
 * A small page of Settings in a look. It is made of the real rows with the theme of that look, so
 * it has the same sizes and colors as the pages.
 */
class SettingsLookPreviewView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : LinearLayout(context, attrs) {

    private var choice: SettingsLookChoice? = null

    init {
        orientation = VERTICAL
        val radius = resources.getDimension(R.dimen.preview_card_corner_radius)
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, radius)
            }
        }
        clipToOutline = true
        // The row below names what is picked.
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        descendantFocusability = FOCUS_BLOCK_DESCENDANTS
    }

    /** Shows the page as it will be with [choice]. */
    fun show(choice: SettingsLookChoice) {
        if (this.choice == choice) return
        this.choice = choice
        removeAllViews()

        // The theme of the activity has the look of now, that of the application has none.
        val themed = ContextThemeWrapper(
            context.applicationContext, R.style.Theme_SubSettings_Expressive)
        choice.applyTo(themed.theme, ThemeR.style.ThemeOverlay_SettingsLook_Widgets)
        themed.theme.applyStyle(R.style.SettingsPreferenceTheme_Expressive, false)
        setBackgroundColor(
            themed.obtainStyledAttributes(intArrayOf(android.R.attr.colorBackground)).use {
                it.getColor(0, 0)
            })

        val stockGap =
            resources.getDimensionPixelSize(ThemeR.dimen.settingslib_expressive_space_extrasmall1)
        val rowGap = if (choice.look == SettingsLook.STOCK) stockGap else 0
        val cardGap = SettingsLook.sizeOf(
            themed, LookR.attr.settingsLookGroupGap,
            resources.getDimensionPixelSize(ThemeR.dimen.settingslib_expressive_space_small1))
        setPadding(0, cardGap, 0, cardGap)

        addRow(themed, android.R.attr.state_first, R.string.display_settings, rowGap,
            icon = R.drawable.ic_homepage_display)
        addRow(themed, android.R.attr.state_last, R.string.sound_settings, cardGap,
            icon = R.drawable.ic_homepage_sound)
        addRow(themed, android.R.attr.state_first, R.string.dark_ui_mode, rowGap, isOn = true)
        addRow(themed, android.R.attr.state_last, R.string.accelerometer_title, 0, isOn = false)
    }

    private fun addRow(
        themed: Context,
        position: Int,
        @StringRes title: Int,
        gapBelow: Int,
        @DrawableRes icon: Int = 0,
        isOn: Boolean? = null,
    ) {
        val inflater = LayoutInflater.from(themed)
        val row = inflater.inflate(ThemeR.layout.settingslib_expressive_preference, this, false)
        SettingsLookRows.adapt(row)
        // The list does this for its rows, see SettingsPreferenceGroupAdapter.
        val padding = Rect()
        row.background.getPadding(padding)
        row.setPadding(padding.left, padding.top, padding.right, padding.bottom)
        row.requireViewById<TextView>(android.R.id.title).text = context.getText(title)
        row.requireViewById<View>(android.R.id.summary).visibility = View.GONE

        if (icon == 0) {
            row.requireViewById<View>(androidx.preference.R.id.icon_frame).visibility = View.GONE
        } else {
            val drawable = themed.getDrawable(icon)
            row.requireViewById<ImageView>(android.R.id.icon)
                .setImageDrawable(HomepageBadge.from(themed, drawable) ?: drawable)
        }
        if (isOn != null) {
            val frame = row.requireViewById<ViewGroup>(android.R.id.widget_frame)
            inflater.inflate(ThemeR.layout.settingslib_expressive_preference_switch, frame, true)
            (frame.getChildAt(0) as CompoundButton).isChecked = isOn
        }
        (row as DrawableStateLayout).extraDrawableState =
            if (icon == 0) intArrayOf(position)
            else intArrayOf(position, ThemeR.attr.state_has_icon_space)

        (row.layoutParams as LayoutParams).bottomMargin = gapBelow
        addView(row)
    }

    override fun onInterceptTouchEvent(event: MotionEvent): Boolean = true
}
