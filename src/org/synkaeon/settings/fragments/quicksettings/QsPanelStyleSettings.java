/*
 * SPDX-FileCopyrightText: Evolution X
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments.quicksettings;

import android.content.ContentResolver;
import android.os.Bundle;
import android.os.UserHandle;
import android.provider.Settings;
import android.view.View;
import android.widget.TextView;

import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.TwoStatePreference;

import com.android.internal.logging.nano.MetricsProto.MetricsEvent;

import com.android.settings.R;
import com.android.settings.search.BaseSearchIndexProvider;
import com.android.settingslib.search.SearchIndexable;
import com.android.settingslib.widget.LayoutPreference;

import org.synkaeon.settings.fragments.AeonLabPageFragment;
import org.synkaeon.settings.fragments.themes.ShadeStyleLock;
import org.synkaeon.settings.widget.StyleThumbs;

import java.util.ArrayList;

import org.synkaeon.settings.utils.PreviewStage;

@SearchIndexable
public class QsPanelStyleSettings extends AeonLabPageFragment implements
        Preference.OnPreferenceChangeListener {

    private static final String KEY_COS_SHADE = "cos_shade";
    private static final String KEY_LIQUID_GLASS = "liquid_glass";
    private static final String KEY_QS_COLOROS_MEDIA_ART_FILL = "qs_coloros_media_art_fill";
    private static final String KEY_QS_NOTHING_COLOR_STYLE = "qs_nothing_color_style";
    private static final String KEY_QS_PANEL_STYLE = "qs_panel_style";
    private static final String KEY_QS_PANEL_STYLE_THUMBS = "qs_panel_style_thumbs";
    private static final String KEY_QS_REMIX_STYLE = "qs_remix_style";
    private static final String KEY_QS_TILE_SHAPE = "qs_tile_shape";

    private static final int PANEL_STYLE_AOSP = 0;
    private static final int PANEL_STYLE_CLASSIC = 1; // Dropped
    private static final int PANEL_STYLE_COLOROS = 2;
    private static final int PANEL_STYLE_NOTHINGOS = 3;
    private static final int PANEL_STYLE_REMIX = 4;
    private static final int PANEL_STYLE_MYUI = 5;
    private static final int PANEL_STYLE_HARMONY = 6;
    private static final int PANEL_STYLE_ONEUI = 7;
    private static final int PANEL_STYLE_HYPEROS = 8;
    private static final int PANEL_STYLE_AXION = 9;

    private ListPreference mQsPanelStyle;
    private QsStylePreviewView mQsStylePreview;
    private final QsStylePreviewView[] mQsStyleThumbs = new QsStylePreviewView[10];
    private Preference mCosShade;
    private Preference mQsColorOSMediaArtFill;
    private Preference mQsColorOSTileColors;
    private Preference mQsNothingColorStyle;
    private Preference mQsRemixStyle;
    private final ArrayList<QsRemixLookPreference> mRemixLooks = new ArrayList<>();
    private Preference mQsTileShape;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        addPreferencesFromResource(R.xml.synkaeon_settings_qs_panel_style);

        final ContentResolver resolver = getContext().getContentResolver();

        mQsPanelStyle = findPreference(KEY_QS_PANEL_STYLE);
        mQsPanelStyle.setOnPreferenceChangeListener(this);
        mQsTileShape = findPreference(KEY_QS_TILE_SHAPE);
        mCosShade = findPreference(KEY_COS_SHADE);
        if (mCosShade != null) {
            mCosShade.setOnPreferenceChangeListener(this);
        }
        mQsColorOSMediaArtFill = findPreference(KEY_QS_COLOROS_MEDIA_ART_FILL);
        mQsColorOSTileColors = findPreference(QsStylePreviewView.KEY_COLOROS_TILE_COLORS);
        if (mQsColorOSTileColors != null) {
            mQsColorOSTileColors.setOnPreferenceChangeListener(this);
        }
        mQsNothingColorStyle = findPreference(KEY_QS_NOTHING_COLOR_STYLE);
        mQsNothingColorStyle.setOnPreferenceChangeListener(this);
        mQsRemixStyle = findPreference(KEY_QS_REMIX_STYLE);
        addRemixLooks(resolver);

        final int panelStyle = getPanelStyle(resolver);
        mQsPanelStyle.setValue(String.valueOf(panelStyle));
        updatePanelStylePrefs(panelStyle);
        bindStyleThumbs(resolver, panelStyle);
    }

    @Override
    public void onResume() {
        super.onResume();
        if (mCosShade instanceof TwoStatePreference) {
            // Shows what SystemUI does while the switch was never set, without setting it
            mCosShade.setPersistent(false);
            ((TwoStatePreference) mCosShade).setChecked(
                    ShadeStyleLock.isCosShadeOn(getContext().getContentResolver()));
            mCosShade.setPersistent(true);
        }
    }

    @Override
    public void onViewCreated(View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        if (!PreviewStage.hasRoomAboveThumbs(getContext())) {
            return;
        }
        // The pinned header sits above the list, so the preview stays in view while the options
        // below it scroll.
        final View header = setPinnedHeaderView(R.layout.qs_panel_style_preview_pinned);
        mQsStylePreview = header.findViewById(R.id.qs_style_preview);

        final ContentResolver resolver = getContext().getContentResolver();
        mQsStylePreview.setNothingColorStyle(Settings.System.getIntForUser(resolver,
                Settings.System.QS_NOTHING_COLOR_STYLE, QsStylePreviewView.NOTHING_COLORS_FLAT,
                UserHandle.USER_CURRENT));
        mQsStylePreview.setRemixLook(Settings.System.getIntForUser(resolver,
                KEY_QS_REMIX_STYLE, QsStylePreviewView.LOOK_STOCK, UserHandle.USER_CURRENT));
        mQsStylePreview.setStyle(getPanelStyle(resolver));
    }

    /** The style in use, which is the AOSP one for those who had Classic. */
    private static int getPanelStyle(ContentResolver resolver) {
        final int style = Settings.System.getIntForUser(resolver, Settings.System.QS_PANEL_STYLE,
                PANEL_STYLE_AOSP, UserHandle.USER_CURRENT);
        return style == PANEL_STYLE_CLASSIC ? PANEL_STYLE_AOSP : style;
    }

    // One row per look, each drawn with its own preview, so a look can be told apart without
    // picking it first.
    private void addRemixLooks(ContentResolver resolver) {
        if (!(mQsRemixStyle instanceof PreferenceCategory)) {
            return;
        }
        final PreferenceCategory category = (PreferenceCategory) mQsRemixStyle;
        final String[] values = getResources().getStringArray(R.array.qs_remix_style_values);
        final String[] entries = getResources().getStringArray(R.array.qs_remix_style_entries);
        final String[] summaries = getResources().getStringArray(R.array.qs_remix_style_summaries);
        final int current = Settings.System.getIntForUser(resolver, KEY_QS_REMIX_STYLE,
                QsStylePreviewView.LOOK_STOCK, UserHandle.USER_CURRENT);
        for (int i = 0; i < values.length && i < entries.length && i < summaries.length; i++) {
            final int look = Integer.parseInt(values[i]);
            final QsRemixLookPreference row = new QsRemixLookPreference(getPrefContext(), look);
            row.setKey("qs_remix_look_" + look);
            row.setTitle(entries[i]);
            row.setSummary(summaries[i]);
            row.setChecked(look == current);
            row.setOnPreferenceClickListener(pref -> {
                selectRemixLook(look);
                return true;
            });
            category.addPreference(row);
            mRemixLooks.add(row);
        }
    }

    private void selectRemixLook(int look) {
        Settings.System.putIntForUser(getContext().getContentResolver(), KEY_QS_REMIX_STYLE,
                look, UserHandle.USER_CURRENT);
        for (QsRemixLookPreference row : mRemixLooks) {
            row.setChecked(row.getLook() == look);
        }
        updatePanelStylePreviewLook(look);
    }

    private void bindStyleThumbs(ContentResolver resolver, int panelStyle) {
        final LayoutPreference thumbsPref = findPreference(KEY_QS_PANEL_STYLE_THUMBS);
        if (thumbsPref == null) {
            return;
        }
        final int nothingColors = Settings.System.getIntForUser(resolver,
                Settings.System.QS_NOTHING_COLOR_STYLE, QsStylePreviewView.NOTHING_COLORS_FLAT,
                UserHandle.USER_CURRENT);
        final int remixLook = Settings.System.getIntForUser(resolver,
                KEY_QS_REMIX_STYLE, QsStylePreviewView.LOOK_STOCK, UserHandle.USER_CURRENT);
        final int[] thumbIds = {
            R.id.qs_style_thumb_card, 0 /* Classic, which is gone */,
            R.id.qs_style_thumb_coloros, R.id.qs_style_thumb_nothingos,
            R.id.qs_style_thumb_remix, R.id.qs_style_thumb_myui, R.id.qs_style_thumb_harmony,
            R.id.qs_style_thumb_oneui, R.id.qs_style_thumb_hyperos, R.id.qs_style_thumb_axion,
        };
        final int[] titleIds = {
            R.id.qs_style_thumb_card_title, 0,
            R.id.qs_style_thumb_coloros_title, R.id.qs_style_thumb_nothingos_title,
            R.id.qs_style_thumb_remix_title, R.id.qs_style_thumb_myui_title,
            R.id.qs_style_thumb_harmony_title, R.id.qs_style_thumb_oneui_title,
            R.id.qs_style_thumb_hyperos_title, R.id.qs_style_thumb_axion_title,
        };
        for (int i = 0; i < mQsStyleThumbs.length; i++) {
            if (thumbIds[i] == 0) {
                continue;
            }
            final int style = i;
            final QsStylePreviewView thumb = thumbsPref.findViewById(thumbIds[i]);
            final TextView title = thumbsPref.findViewById(titleIds[i]);
            thumb.setMini(true);
            thumb.setStyle(style);
            thumb.setNothingColorStyle(nothingColors);
            thumb.setRemixLook(remixLook);
            StyleThumbs.setSelected(thumb, style == panelStyle);
            thumb.setContentDescription(title.getText());
            thumb.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
            thumb.setOnClickListener(v -> selectPanelStyle(style));
            mQsStyleThumbs[i] = thumb;
        }
    }

    private void updatePanelStylePreview(int panelStyle) {
        if (mQsStylePreview != null) {
            mQsStylePreview.setStyle(panelStyle);
        }
        for (int i = 0; i < mQsStyleThumbs.length; i++) {
            if (mQsStyleThumbs[i] != null) {
                StyleThumbs.setSelected(mQsStyleThumbs[i], i == panelStyle);
            }
        }
    }

    private void updatePanelStylePreviewColors(int nothingColors) {
        if (mQsStylePreview != null) {
            mQsStylePreview.setNothingColorStyle(nothingColors);
        }
        for (QsStylePreviewView thumb : mQsStyleThumbs) {
            if (thumb != null) {
                thumb.setNothingColorStyle(nothingColors);
            }
        }
    }

    private void updatePanelStylePreviewLook(int look) {
        if (mQsStylePreview != null) {
            mQsStylePreview.setRemixLook(look);
        }
        for (QsStylePreviewView thumb : mQsStyleThumbs) {
            if (thumb != null) {
                thumb.setRemixLook(look);
            }
        }
    }

    /** Picks a panel style from a thumbnail, as the list preference does. */
    private void selectPanelStyle(int style) {
        final String value = String.valueOf(style);
        if (mQsPanelStyle == null || value.equals(mQsPanelStyle.getValue())) {
            return;
        }
        if (mQsPanelStyle.callChangeListener(value)) {
            mQsPanelStyle.setValue(value);
        }
    }

    private void updatePanelStylePrefs(int panelStyle) {
        final boolean isColorOS = panelStyle == PANEL_STYLE_COLOROS;
        final boolean isNothingOS = panelStyle == PANEL_STYLE_NOTHINGOS;
        final boolean isRemix = panelStyle == PANEL_STYLE_REMIX;

        // The other styles have tile shapes of their own.
        if (mQsTileShape != null) {
            mQsTileShape.setVisible(panelStyle == PANEL_STYLE_AOSP);
        }
        if (mCosShade != null) {
            mCosShade.setVisible(isColorOS || isCosShadeOnLiquidGlass());
        }
        if (mQsColorOSMediaArtFill != null) {
            mQsColorOSMediaArtFill.setVisible(isColorOS);
        }
        if (mQsColorOSTileColors != null) {
            mQsColorOSTileColors.setVisible(isColorOS);
        }
        if (mQsNothingColorStyle != null) {
            mQsNothingColorStyle.setVisible(isNothingOS);
        }
        // The Remix style picks its own tile shapes, so only its look is offered.
        if (mQsRemixStyle != null) {
            mQsRemixStyle.setVisible(isRemix);
        }
    }

    // With Liquid Glass the ColorOS shade is drawn on every panel, so its switch has to stay
    // within reach there while it is on.
    private boolean isCosShadeOnLiquidGlass() {
        final ContentResolver resolver = getContext().getContentResolver();
        return ShadeStyleLock.isCosShadeOn(resolver)
                && Settings.Secure.getIntForUser(resolver, KEY_LIQUID_GLASS, 0,
                        UserHandle.USER_CURRENT) != 0;
    }

    @Override
    public boolean onPreferenceChange(Preference preference, Object newValue) {
        if (preference == mQsPanelStyle) {
            final int value = Integer.parseInt((String) newValue);
            updatePanelStylePrefs(value);
            updatePanelStylePreview(value);
            return true;
        } else if (preference == mQsNothingColorStyle) {
            updatePanelStylePreviewColors(Integer.parseInt((String) newValue));
            return true;
        } else if (preference == mCosShade || preference == mQsColorOSTileColors) {
            // Both previews read the new value on the next draw.
            if (mQsStylePreview != null) {
                mQsStylePreview.invalidate();
            }
            if (mQsStyleThumbs[PANEL_STYLE_COLOROS] != null) {
                mQsStyleThumbs[PANEL_STYLE_COLOROS].invalidate();
            }
            return true;
        }
        return false;
    }

    @Override
    public int getMetricsCategory() {
        return MetricsEvent.AEONLAB;
    }

    public static final BaseSearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new BaseSearchIndexProvider(R.xml.synkaeon_settings_qs_panel_style);
}
