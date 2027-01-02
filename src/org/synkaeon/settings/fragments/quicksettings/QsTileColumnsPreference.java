/*
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments.quicksettings;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager.NameNotFoundException;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.Rect;
import android.os.UserHandle;
import android.provider.Settings;
import android.util.AttributeSet;
import android.util.Log;
import android.view.WindowManager;

import com.android.systemui.Flags;

import org.synkaeon.settings.preferences.SystemSettingSeekBarPreference;

/**
 * The columns or rows of the Quick Settings grid in one orientation. The default is the count
 * SystemUI has for this screen in that orientation.
 */
public class QsTileColumnsPreference extends SystemSettingSeekBarPreference {

    private static final String TAG = "QsTileColumnsPreference";
    private static final String SYSTEMUI = "com.android.systemui";

    public QsTileColumnsPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        final int count = getDefaultCount(context, getKey());
        if (count > 0) {
            setMax(Math.max(getMax(), count));
            setDefaultValue(count);
        }
    }

    /** The columns or rows that SystemUI has for {@code key} while it is not set, 0 if unknown. */
    public static int getDefaultCount(Context context, String key) {
        try {
            final boolean isRows = Settings.System.QS_TILES_ROWS.equals(key)
                    || Settings.System.QS_TILES_ROWS_LANDSCAPE.equals(key);
            final Resources res = getSystemUiResources(context,
                    Settings.System.QS_TILES_COLUMNS_LANDSCAPE.equals(key)
                            || Settings.System.QS_TILES_ROWS_LANDSCAPE.equals(key));
            return isRows
                    ? res.getInteger(id(res, "quick_settings_paginated_grid_num_rows", "integer"))
                    : getSystemUiColumns(context, res);
        } catch (NameNotFoundException | Resources.NotFoundException e) {
            Log.w(TAG, "No default count in SystemUI", e);
            return 0;
        }
    }

    private static Resources getSystemUiResources(Context context, boolean landscape)
            throws NameNotFoundException {
        // The whole screen, which this app can have only a part of.
        final Rect screen = context.getSystemService(WindowManager.class)
                .getMaximumWindowMetrics().getBounds();
        final Configuration config = new Configuration(context.getResources().getConfiguration());
        final float density = config.densityDpi / 160f;
        final int shortSide = Math.round(Math.min(screen.width(), screen.height()) / density);
        final int longSide = Math.round(Math.max(screen.width(), screen.height()) / density);
        config.orientation = landscape
                ? Configuration.ORIENTATION_LANDSCAPE : Configuration.ORIENTATION_PORTRAIT;
        config.screenWidthDp = landscape ? longSide : shortSide;
        config.screenHeightDp = landscape ? shortSide : longSide;
        config.smallestScreenWidthDp = shortSide;
        config.screenLayout = Configuration.reduceScreenLayout(
                Configuration.resetScreenLayout(config.screenLayout), longSide, shortSide);
        return context.createPackageContext(SYSTEMUI, 0)
                .createConfigurationContext(config).getResources();
    }

    private static int getSystemUiColumns(Context context, Resources res) {
        final boolean split = res.getBoolean(id(res, "config_use_split_notification_shade", "bool"))
                || res.getBoolean(id(res, "force_config_use_split_notification_shade", "bool"));
        if (isDualShade(context, res, split)) {
            return res.getInteger(id(res, "quick_settings_dual_shade_num_columns", "integer"));
        }
        return res.getInteger(id(res, split ? "quick_settings_split_shade_num_columns"
                : "quick_settings_infinite_grid_num_columns", "integer"));
    }

    /** Whether SystemUI shows separate shades, as its ShadeModeInteractor decides it. */
    private static boolean isDualShade(Context context, Resources res, boolean split) {
        // SystemUI's DualShadeFlag.
        if (!Flags.sceneContainer() || !(Flags.dualShade() || Flags.statusBarPopupChips())) {
            return false;
        }
        // The split shade replaces them, unless Quick Settings can have both of its halves.
        if (split && res.getBoolean(id(res, "config_replaceDualShadeWithSplitShade", "bool"))
                && !usesBothHalves(context, res)) {
            return false;
        }
        final boolean byDefault =
                res.getBoolean(id(res, "config_dualShadeEnabledByDefault", "bool"));
        if (!res.getBoolean(id(res, "config_useDualShadeSetting", "bool"))) {
            return byDefault;
        }
        return Settings.Secure.getIntForUser(context.getContentResolver(),
                Settings.Secure.DUAL_SHADE, byDefault ? 1 : 0, UserHandle.USER_CURRENT) != 0;
    }

    /** Whether Quick Settings have both halves of a phone in landscape. Not every SystemUI can. */
    private static boolean usesBothHalves(Context context, Resources res) {
        final int config = id(res, "config_shadeUsesBothHalves", "bool");
        return config != 0 && res.getBoolean(config) && Settings.Secure.getIntForUser(
                context.getContentResolver(), "dual_shade_full_width_landscape", 1,
                UserHandle.USER_CURRENT) != 0;
    }

    @SuppressLint("DiscouragedApi")
    private static int id(Resources res, String name, String type) {
        return res.getIdentifier(name, type, SYSTEMUI);
    }
}
