/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-FileCopyrightText: Evolution X
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments.quicksettings;

import android.content.Context;
import android.content.pm.PackageManager.NameNotFoundException;
import android.content.res.Configuration;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.AnimatedVectorDrawable;
import android.graphics.drawable.Drawable;
import android.os.UserHandle;
import android.provider.Settings;
import android.text.TextPaint;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewOutlineProvider;

import com.android.settings.R;

import org.synkaeon.settings.fragments.lockscreen.chargingstyles.OneUiFont;

import java.util.Arrays;

/**
 * A Quick settings mock in one of the SystemUI QS panel styles, the values of
 * Settings.System.QS_PANEL_STYLE. Sizes are SystemUI dp, scaled to the view. Mini mode drops
 * the text for thumbnails. The icons and names of the tiles are those of SystemUI. The drawing
 * follows the looks in ModularQsTheme.kt and the tile code in RemixTile.kt there, keep them in
 * step.
 *
 * Based on Remixer's QsStylePreviewView.
 */
public class QsStylePreviewView extends View {
    public static final int CARD = 0;
    public static final int COLOROS = 2;
    public static final int NOTHING = 3;
    public static final int REMIX = 4;
    public static final int MYUI = 5;
    public static final int HARMONY = 6;
    public static final int ONEUI = 7;
    public static final int HYPEROS = 8;
    public static final int AXION = 9;

    // The Remix looks, the values of "qs_remix_style" and QsStyle in SystemUI.
    // 7 belonged to RR's Catalyxx glass, which Liquid Glass replaces.
    public static final int LOOK_STOCK = 0;
    public static final int LOOK_REMIX = 1;
    public static final int LOOK_COMPACT = 2;
    public static final int LOOK_GLASS = 3;
    public static final int LOOK_CIRCLES = 4;
    public static final int LOOK_CLASSIC = 5;
    public static final int LOOK_CARDS = 6;
    public static final int LOOK_NEON = 8;
    public static final int LOOK_BENTO = 9;
    public static final int LOOK_SHAPES = 10;
    public static final int LOOK_BLUEPRINT = 11;
    public static final int LOOK_DUO = 12;
    public static final int LOOK_SOFT = 13;
    public static final int LOOK_ORIGIN = 14;

    // Values of Settings.System.QS_NOTHING_COLOR_STYLE.
    public static final int NOTHING_COLORS_CLASSIC = 0;
    public static final int NOTHING_COLORS_FLAT = 1;
    public static final int NOTHING_COLORS_TRANSLUCENT = 2;

    /** The tile colors of ColorOS in Settings.System, the values of ColorOsTileColors. */
    static final String KEY_COLOROS_TILE_COLORS = "qs_coloros_tile_colors";
    private static final int COLOROS_COLORS_FOLLOW_SHADE = 0;
    private static final int COLOROS_COLORS_BLUE = 1;
    private static final int COLOROS_COLORS_COLORFUL = 2;

    // The width of the tiles in the Card and Remix panels, and what the slider leaves for the
    // button beside it.
    private static final float WIDTH = 380f;
    private static final float SLIDER_WIDTH = WIDTH - 62f;
    // The width of the panels of the other styles, with the space at their sides.
    private static final float PANEL_WIDTH = 412f;
    // How much of a panel there is to see, as its height by its width.
    private static final float PANEL_ASPECT = 1.1f;
    private static final float TILES_ASPECT = 1f;
    // The tiles fade out over this much dp at the bottom instead of being cut off.
    private static final float FADE = 36f;

    private static final String SYSTEMUI = "com.android.systemui";
    // The tiles, by their icons and names in SystemUI, then the icons of other controls.
    private static final int WIFI = 0;
    private static final int BLUETOOTH = 1;
    private static final int MODES = 2;
    private static final int CAST = 3;
    private static final int AIRPLANE = 4;
    private static final int ROTATE = 5;
    private static final int FLASHLIGHT = 6;
    private static final int BATTERY = 7;
    private static final int ALARM = 8;
    private static final int RECORD = 9;
    private static final int HOTSPOT = 10;
    private static final int DARK = 11;
    private static final int BRIGHTNESS = 12;
    private static final int VOLUME = 13;
    private static final int COLOROS_BRIGHTNESS = 14;
    private static final int COLOROS_VOLUME = 15;
    private static final int RING = 16;
    private static final int VIBRATE = 17;
    private static final int SILENT = 18;
    private static final int NOTE = 19;
    private static final String[] ICONS = {
        null, "qs_bluetooth_icon_on", "qs_dnd_icon_off", "ic_cast", "qs_airplane_icon_off",
        "qs_auto_rotate_icon_on", "qs_flashlight_icon_off", "qs_battery_saver_icon_off",
        "ic_alarm", "qs_screen_record_icon_off", "qs_hotspot_icon_off",
        "qs_light_dark_theme_icon_off", "ic_qs_brightness_auto_on", "ic_volume_media",
        null, null, "ic_speaker_on",
        "ic_volume_ringer_vibrate", "ic_speaker_mute", "ic_music_note",
    };
    private static final String[] LABELS = {
        "quick_settings_wifi_label", "quick_settings_bluetooth_label",
        "quick_settings_modes_label", "quick_settings_cast_title", "airplane_mode",
        "quick_settings_rotation_unlocked_label", "quick_settings_flashlight_label",
        "battery_detail_switch_title", "status_bar_alarm", "quick_settings_screen_record_label",
        "quick_settings_hotspot_label", "quick_settings_ui_mode_night_label",
    };
    private static final int TILES = LABELS.length;
    private static final boolean[] ON = {
        true, true, false, false, false, true, false, false, false, false, false, false,
    };
    // These are the wide tiles of the Card style and of most Remix looks.
    private static final int WIDE = 4;

    private static final Typeface MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    private static final int SURFACE = 0x1AFFFFFF;
    private static final int ON_SURFACE = 0xFFEDEEF0;
    private static final int MUTED = 0xFFB4B8BE;
    private static final int ORIGIN_ON = 0xF2FFFFFF;
    private static final int ORIGIN_VEIL = 0x40EBEBEB;
    // Lobes an on tile grows in Shapes, and how deep, as SystemUI picks them.
    private static final int[] LOBES = {8, 4, 6, 12, 5};
    private static final float[] DEPTHS = {.07f, .13f, .09f, .045f, .1f};

    private static final int SHADE_PLAIN = 0;
    private static final int SHADE_GLASS = 1;
    private static final int SHADE_GLASS_COLOROS = 2;
    private static final int SHADE_COLOROS = 3;
    private static final int COLOROS_BLUE = 0xFF0066FF;
    private static final int COLOROS_WHITE = 0xCCFFFFFF;
    private static final int COLOROS_RED = 0xFFDB382C;
    private static final int HARMONY_BLUE = 0xFF0A59F7;
    private static final int HYPEROS_BLUE = 0xFF3482FF;
    private static final int HYPEROS_ORANGE = 0xFFFF9F05;
    private static final int DARK_INK = 0xFF1A1A1A;

    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mFade = new Paint();
    private final TextPaint mText = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Typeface mOneUiBold;
    private final Typeface mOneUiRegular;
    private final RectF mRect = new RectF();
    private final Path mPath = new Path();
    private final Drawable[] mIcons = new Drawable[ICONS.length];
    private final boolean[] mIconsLoaded = new boolean[ICONS.length];
    private final String[] mLabels = new String[TILES];
    private final Context mSystemUi;
    private final int mPrimary;
    private final int mOnPrimary;
    private final int mAccent500;
    private final int mAccent600;
    private final int mAccent700;
    private final int mAccent900;
    private final int mSoftSurface;
    private final int mSoftLight;
    private final int mShadeLight;
    private final int mShadeDark;
    // The bright accent the newer Remix looks fill with, and the ink on it.
    private final int mVivid;
    private final int mVividInk;
    // The text of HyperOS, null where the user has picked a font of their own.
    private final Typeface mHyperOsText;
    private final Typeface mHyperOsTitle;
    private final float mDensity;
    // The corner radius of the thumbnails.
    private final float mCardRadius;
    private int mStyle = CARD;
    private int mNothingColors = NOTHING_COLORS_FLAT;
    private int mRemixLook = LOOK_STOCK;
    private boolean mMini;
    private float mScale;

    // The colors of a panel that is not Card or Remix, set by setPanelColors().
    private int mSurface;
    private int mRim;
    private int mActive;
    private int mInk;
    private int mInkOff;
    private int mInkOnActive;
    private boolean mColorOSAccents;
    private boolean mWhiteCircles;
    private int mChip;
    private int mTrack;
    private int mFill;
    private int mFillInk;

    public QsStylePreviewView(Context context) {
        this(context, null);
    }

    public QsStylePreviewView(Context context, AttributeSet attrs) {
        super(context, attrs);
        mOneUiBold = OneUiFont.typeface(context, 600);
        mOneUiRegular = OneUiFont.typeface(context, 400);
        mDensity = getResources().getDisplayMetrics().density;
        mCardRadius = getResources().getDimension(R.dimen.preview_card_corner_radius);
        mFade.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        mPrimary = context.getColor(android.R.color.system_accent1_200);
        mOnPrimary = context.getColor(android.R.color.system_accent1_800);
        mAccent500 = context.getColor(android.R.color.system_accent1_500);
        mAccent600 = context.getColor(android.R.color.system_accent1_600);
        mAccent700 = context.getColor(android.R.color.system_accent1_700);
        mAccent900 = context.getColor(android.R.color.system_accent1_900);
        mVivid = context.getColor(android.R.color.system_primary_dark);
        mVividInk = context.getColor(android.R.color.system_on_primary_dark);
        mSoftSurface = context.getColor(android.R.color.system_neutral1_900);
        mSoftLight = context.getColor(android.R.color.system_neutral1_800);
        mShadeLight = context.getColor(android.R.color.system_accent2_200);
        mShadeDark = context.getColor(android.R.color.system_accent2_800);
        mHyperOsText = hyperOsFont(400);
        mHyperOsTitle = hyperOsFont(500);
        Context systemUi = null;
        try {
            systemUi = context.createPackageContext(SYSTEMUI, 0);
        } catch (NameNotFoundException e) {
            // The tiles go without icons and names.
        }
        mSystemUi = systemUi;
        // The thumbnails round themselves; the full preview is clipped by its PreviewStage.
        setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), mCardRadius);
            }
        });
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    public void setStyle(int style) {
        if (mStyle != style) {
            mStyle = style;
            // Some styles have icons of their own.
            Arrays.fill(mIconsLoaded, false);
            invalidate();
        }
    }

    /** The Nothing color style, as the values of Settings.System.QS_NOTHING_COLOR_STYLE. */
    public void setNothingColorStyle(int colors) {
        if (mNothingColors != colors) {
            mNothingColors = colors;
            invalidate();
        }
    }

    /** The Remix look, as the values of "qs_remix_style". */
    public void setRemixLook(int look) {
        if (mRemixLook != look) {
            mRemixLook = look;
            invalidate();
        }
    }

    public void setMini(boolean mini) {
        mMini = mini;
        setClipToOutline(mini);
        invalidateOutline();
        invalidate();
    }

    private float d(float value) {
        return value * mScale;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        final int w = getWidth();
        final int h = getHeight();
        drawBackdrop(canvas, w, h);

        final float pad = (mMini ? 6 : 14) * mDensity;
        final boolean isPanel = mStyle != CARD && mStyle != REMIX;
        final float side = isPanel ? panelSide() : 0;
        // The thumbnails fill their width instead.
        final float room = mMini ? w - pad * 2 : Math.min(w - pad * 2,
                (h - pad) / (isPanel ? PANEL_ASPECT : TILES_ASPECT));
        mScale = room / (isPanel ? PANEL_WIDTH - side * 2 : WIDTH);
        if (!mMini) {
            canvas.saveLayer(0, 0, w, h, null);
        }
        canvas.save();
        canvas.translate((w - room) / 2 - d(side), pad);
        if (isPanel) {
            drawPanel(canvas);
        } else {
            final float top = drawRemixSlider(canvas) + 14;
            drawRemixTiles(canvas, top, (h - pad) / mScale);
        }
        canvas.restore();
        if (!mMini) {
            // Tiles fade out at the bottom instead of being cut off.
            final float fade = h - FADE * mDensity;
            mFade.setShader(new LinearGradient(0, fade, 0, h, Color.BLACK,
                    Color.TRANSPARENT, Shader.TileMode.CLAMP));
            canvas.drawRect(0, fade, w, h, mFade);
            canvas.restore();
        }
        if (isSelected()) {
            mPaint.setShader(null);
            mPaint.setStyle(Paint.Style.STROKE);
            mPaint.setStrokeWidth(2.5f * mDensity);
            mPaint.setColor(mPrimary);
            mRect.set(0, 0, w, h);
            mRect.inset(1.25f * mDensity, 1.25f * mDensity);
            // Just inside the thumbnail's own corners.
            final float r = mCardRadius - mDensity;
            canvas.drawRoundRect(mRect, r, r, mPaint);
            mPaint.setStyle(Paint.Style.FILL);
        }
    }

    /** The look of the tiles of Card, which is the one that Remix starts from, or of Remix. */
    private int look() {
        return mStyle == REMIX ? mRemixLook : LOOK_STOCK;
    }

    private boolean isNight() {
        return (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }

    /** What is behind the panel of ColorOS: its own shade if that is on, or the one in use. */
    private int colorOSShade() {
        if (secure("cos_shade", secure("cos_experience", 0)) == 1) return SHADE_COLOROS;
        if (secure("liquid_glass", 0) == 0) return SHADE_PLAIN;
        return secure("liquid_glass_style", 0) == 1 ? SHADE_GLASS_COLOROS : SHADE_GLASS;
    }

    /** The panel of ColorOS is light in the light theme only without the glass of ColorOS. */
    private boolean isColorOSLight() {
        final int shade = colorOSShade();
        return !isNight() && (shade == SHADE_PLAIN || shade == SHADE_GLASS);
    }

    private int colorOSScrim() {
        final boolean night = isNight();
        switch (colorOSShade()) {
            case SHADE_COLOROS: return night ? 0xA2000000 : 0x8A000000;
            case SHADE_GLASS_COLOROS: return 0xD9000000;
            case SHADE_GLASS: return night ? 0x96000000 : 0xAFF5F6F9;
            default: return alpha(night ? mShadeDark : mShadeLight, night ? .83f : .87f);
        }
    }

    private int secure(String key, int def) {
        return Settings.Secure.getIntForUser(getContext().getContentResolver(), key, def,
                UserHandle.USER_CURRENT);
    }

    /** What is behind the panel: the wallpaper under its scrim, or the color of the panel. */
    private void drawBackdrop(Canvas canvas, int w, int h) {
        mPaint.setStyle(Paint.Style.FILL);
        mPaint.setShader(null);
        mPaint.setColor(Color.BLACK);
        if (mStyle == NOTHING && mNothingColors == NOTHING_COLORS_FLAT) {
            canvas.drawColor(isNight() ? 0xFF0D0D0D : 0xFFE2E2E2);
            return;
        }
        if (mStyle == CARD || mStyle == REMIX) {
            // Soft stays flat; its tiles need the panel's own color around them.
            canvas.drawColor(look() == LOOK_SOFT ? mSoftSurface : 0xFF0A0B0D);
            if (look() != LOOK_SOFT) {
                mPaint.setShader(new RadialGradient(w * .2f, h * .08f, Math.max(w, h) * .7f,
                        alpha(mAccent500, .4f), Color.TRANSPARENT, Shader.TileMode.CLAMP));
                canvas.drawRect(0, 0, w, h, mPaint);
                mPaint.setShader(null);
            }
            return;
        }
        // Light enough for ColorOS to tell its glass from the panels that cover the wallpaper.
        final boolean isColorOS = mStyle == COLOROS;
        mPaint.setShader(new LinearGradient(0, 0, w * .4f, h, isColorOS ? 0xFFD9A9C4 : 0xFF3B2440,
                isColorOS ? 0xFF8FA6E8 : 0xFF101527, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, mPaint);
        mPaint.setShader(new RadialGradient(w * .25f, h * .15f, Math.max(w, h) * .8f,
                alpha(mAccent500, .75f), Color.TRANSPARENT, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, mPaint);
        mPaint.setShader(new RadialGradient(w * .85f, h * .9f, Math.max(w, h) * .7f,
                0xCC2E5BD8, Color.TRANSPARENT, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, mPaint);
        mPaint.setShader(null);
        canvas.drawColor(isColorOS ? colorOSScrim() : 0x66000000);
    }

    /** The space beside the tiles of a panel, which its picture leaves out as the header above. */
    private float panelSide() {
        switch (mStyle) {
            case COLOROS: return 24.7f;
            case NOTHING: return 32;
            case MYUI: return 20.6f;
            case HARMONY: return 18.5f;
            case HYPEROS: return 33.8f;
            default: return 16.5f;
        }
    }

    private void drawPanel(Canvas canvas) {
        setPanelColors();
        switch (mStyle) {
            case COLOROS:
                drawColorOS(canvas);
                break;
            case AXION:
                drawAxion(canvas);
                break;
            case NOTHING:
                drawNothing(canvas);
                break;
            case MYUI:
                drawMyUi(canvas);
                break;
            case HARMONY:
                drawHarmony(canvas);
                break;
            case HYPEROS:
                drawHyperOs(canvas);
                break;
            default:
                drawOneUi(canvas);
                break;
        }
    }

    // Axion: two wide pills on top, a 2x2 media card beside two vertical sliders,
    // then round icon tiles below.
    private void drawAxion(Canvas canvas) {
        final float side = panelSide();
        final float cell = 77.9f;
        final float step = cell + 17;
        final float wide = cell + step;
        final float right = side + step * 2;

        wideTile(canvas, WIFI, side, 0, wide, cell, 53, 30);
        wideTile(canvas, BLUETOOTH, right, 0, wide, cell, 53, 30);

        float y = step;
        mediaCard(canvas, side, y, wide, 28);
        slider(canvas, BRIGHTNESS, right, y, cell, wide, .70f, mFillInk);
        slider(canvas, VOLUME, right + step, y, cell, wide, .55f, mFillInk);

        y += step * 2;
        for (int k = 0; k < 8; k++) {
            final int i = MODES + k;
            final float x = side + (k % 4) * step;
            final float cy = y + (k / 4) * step;
            roundTile(canvas, i, x + cell / 2, cy + cell / 2, cell / 2, 32);
        }
    }

    private void setPanelColors() {
        final boolean night = isNight();
        mSurface = 0x29FFFFFF;
        mRim = 0x4DFFFFFF;
        mActive = Color.WHITE;
        mInk = ON_SURFACE;
        mInkOnActive = DARK_INK;
        mChip = 0x26FFFFFF;
        mTrack = 0x29FFFFFF;
        mFill = 0xF2FFFFFF;
        mFillInk = DARK_INK;
        switch (mStyle) {
            case COLOROS:
                final int shade = colorOSShade();
                final boolean light = isColorOSLight();
                final int tileColors = Settings.System.getIntForUser(
                        getContext().getContentResolver(), KEY_COLOROS_TILE_COLORS,
                        COLOROS_COLORS_FOLLOW_SHADE, UserHandle.USER_CURRENT);
                // Unknown values follow the shade, as in SystemUI.
                mColorOSAccents = tileColors == COLOROS_COLORS_COLORFUL
                        || (tileColors != COLOROS_COLORS_BLUE
                                && secure(Settings.Secure.DUAL_SHADE, 1) != 0);
                mWhiteCircles = mColorOSAccents && !light;
                mFill = COLOROS_WHITE;
                mActive = mWhiteCircles ? COLOROS_WHITE : COLOROS_BLUE;
                mInkOnActive = mWhiteCircles ? COLOROS_BLUE : Color.WHITE;
                if (light) {
                    mSurface = 0x8CFFFFFF;
                    mRim = 0x80FFFFFF;
                    mInk = DARK_INK;
                    mChip = 0x1A000000;
                    mTrack = 0x59FFFFFF;
                    if (shade == SHADE_GLASS) mRim = 0x40000000;
                } else if (shade == SHADE_GLASS_COLOROS) {
                    mSurface = 0x0AFFFFFF;
                    mRim = 0x1FFFFFFF;
                    mTrack = mSurface;
                } else if (shade == SHADE_GLASS) {
                    mSurface = 0xAB555555;
                    mTrack = mSurface;
                } else if (shade == SHADE_COLOROS) {
                    mSurface = 0x1AFFFFFF;
                    mTrack = mSurface;
                } else {
                    mRim = 0x33FFFFFF;
                }
                break;
            case NOTHING:
                setNothingColors(night);
                break;
            case MYUI:
                mInkOnActive = mAccent600;
                mFillInk = mAccent600;
                break;
            case HARMONY:
                mActive = HARMONY_BLUE;
                mInkOnActive = Color.WHITE;
                mFill = HARMONY_BLUE;
                mFillInk = Color.WHITE;
                break;
            case HYPEROS:
                mSurface = night ? 0x66000000 : 0x80000000;
                mRim = Color.TRANSPARENT;
                mActive = 0xEBFFFFFF;
                mInk = Color.WHITE;
                mInkOnActive = HYPEROS_BLUE;
                mTrack = mSurface;
                mFill = 0xEBFFFFFF;
                break;
            default:
                mActive = night ? 0xFFD5D5D5 : 0xFFFCFCFF;
                mInkOnActive = 0xD9252528;
                mChip = night ? 0x40FFFFFF : 0x40000000;
                mFill = night ? 0xFFE5E5E5 : Color.WHITE;
                mFillInk = 0xFF252525;
                break;
        }
        mInkOff = mStyle == ONEUI ? 0x80FCFCFF : mInk;
    }

    /** The palettes of NothingQsColors.kt. */
    private void setNothingColors(boolean night) {
        mRim = Color.TRANSPARENT;
        if (mNothingColors == NOTHING_COLORS_CLASSIC) {
            mSurface = 0xFF262626;
            mChip = 0xFF383838;
            mTrack = 0xFF262626;
            mFill = 0xFFE2E2E2;
            mFillInk = 0xFF1E1E1E;
            return;
        }
        mSurface = night ? 0xFF1B1B1B : 0xFFD1D1D1;
        mActive = night ? 0xFFE1E1E1 : Color.WHITE;
        mInk = night ? Color.WHITE : DARK_INK;
        mChip = night ? 0xFF303030 : 0xFFE2E2E2;
        mTrack = night ? 0xFF1B1B1B : 0xFFF1F1F1;
        mFill = night ? 0xFFE2E2E2 : Color.WHITE;
        if (mNothingColors == NOTHING_COLORS_TRANSLUCENT) {
            mSurface = alpha(mSurface, .7f);
            mTrack = alpha(mTrack, .7f);
        }
    }

    // ColorOS: the network pills, the media card beside two tall sliders, the devices and the
    // sound mode, then round tiles with their names below.
    private void drawColorOS(Canvas canvas) {
        final float side = panelSide();
        final float cell = 77.9f;
        final float step = cell + 17;
        final float wide = cell + step;
        final float right = side + step * 2;

        wideTile(canvas, WIFI, side, 0, wide, cell, 53, 30);
        wideTile(canvas, BLUETOOTH, right, 0, wide, cell, 53, 30);

        float y = step;
        mediaCard(canvas, side, y, wide, 32);
        slider(canvas, COLOROS_BRIGHTNESS, right, y, cell, wide, .73f, 0xFF4D4D4D);
        slider(canvas, COLOROS_VOLUME, right + step, y, cell, wide, .66f, COLOROS_BLUE);

        y += step * 2;
        surface(canvas, side, y, wide, cell, cell / 2);
        mPaint.setColor(mChip);
        canvas.drawCircle(d(side + 39), d(y + cell / 2), d(26.5f), mPaint);
        ring(canvas, side + 39, y + cell / 2, 13, mInk);
        ring(canvas, side + 39, y + cell / 2, 6, mInk);
        label(canvas, text("modular_qs_devices"), side + 75, y + cell / 2 + 5, wide - 85, 14, true,
                mInk, false);
        surface(canvas, right, y, wide, cell, cell / 2);
        mPaint.setColor(mActive);
        canvas.drawCircle(d(right + wide / 2), d(y + cell / 2), d(31), mPaint);
        icon(canvas, RING, right + 38, y + cell / 2, 26, mInk);
        icon(canvas, VIBRATE, right + wide / 2, y + cell / 2, 26,
                mWhiteCircles ? COLOROS_RED : Color.WHITE);
        icon(canvas, SILENT, right + wide - 38, y + cell / 2, 26, mInk);

        y += step;
        for (int k = 0; k < 8; k++) {
            final int i = MODES + k;
            final float x = side + (k % 4) * step;
            final float cy = y + (k / 4) * 110;
            if (i == ROTATE && mColorOSAccents) {
                if (mWhiteCircles) mInkOnActive = COLOROS_RED; else mActive = COLOROS_RED;
            }
            roundTile(canvas, i, x + cell / 2, cy + cell / 2, cell / 2, 35);
            label(canvas, label(i), x + cell / 2, cy + cell + 16, step - 4, 12, false, mInk, true);
        }
    }

    // Nothing: a grid of circles, pills and one square card, with tall sliders and the sound mode
    // among them.
    private void drawNothing(Canvas canvas) {
        final float side = panelSide();
        final float cell = 70.5f;
        final float step = cell + 22;
        final float wide = cell + step;
        final float right = side + step * 2;

        wideTile(canvas, WIFI, side, 0, wide, cell, 55, 26);
        wideTile(canvas, MODES, side, step, wide, cell, 55, 26);
        surface(canvas, right, 0, wide, wide, 20);
        chip(canvas, BLUETOOTH, right + 38, 38, 24, 28);
        label(canvas, label(BLUETOOTH), right + 14, wide - 18, wide - 28, 14, true, mInk,
                false);

        final int[] tiles = {FLASHLIGHT, ROTATE, AIRPLANE, RECORD, BATTERY, CAST, ALARM, HOTSPOT};
        for (int k = 0; k < tiles.length; k++) {
            roundTile(canvas, tiles[k], side + (k % 2) * step + cell / 2,
                    (2 + k / 2) * step + cell / 2, cell / 2, 26);
        }
        slider(canvas, VOLUME, right, step * 2, cell, wide, .67f, mFillInk);
        slider(canvas, BRIGHTNESS, right + step, step * 2, cell, wide, .73f, mFillInk);
        float y = step * 4;
        surface(canvas, right, y, wide, cell, cell / 2);
        mPaint.setColor(alpha(mInk, .5f));
        canvas.drawCircle(d(right + 36), d(y + cell / 2), d(3.5f), mPaint);
        canvas.drawCircle(d(right + wide - 36), d(y + cell / 2), d(3.5f), mPaint);
        mPaint.setColor(mActive);
        canvas.drawCircle(d(right + wide / 2), d(y + cell / 2), d(27.5f), mPaint);
        icon(canvas, VIBRATE, right + wide / 2, y + cell / 2, 26, mInkOnActive);
        y += step;
        roundTile(canvas, DARK, right + cell / 2, y + cell / 2, cell / 2, 26);
    }

    // MyUI: the connectivity card next to two tall sliders, the media card, then upright tiles
    // with their names inside.
    private void drawMyUi(Canvas canvas) {
        final float side = panelSide();
        final float cell = 79.2f;
        final float height = 89.7f;
        final float step = cell + 18;
        final float wide = cell + step;
        final float tall = height * 2 + 18;
        final float right = side + step * 2;
        float y = 0;

        surface(canvas, side, y, wide, tall, 22);
        for (int i = WIFI; i <= BLUETOOTH; i++) {
            final float cy = y + 52 + i * 93;
            chip(canvas, i, side + 31, cy, 20, 24);
            label(canvas, label(i), side + 64, cy + 5, wide - 74, 14, true, mInk, false);
        }
        slider(canvas, VOLUME, right, y, cell, tall, .67f, mFillInk);
        slider(canvas, BRIGHTNESS, right + step, y, cell, tall, .73f, mFillInk);

        y += tall + 18;
        final float width = step * 3 + cell;
        mediaRow(canvas, side, y, width, height, 22);

        y += height + 18;
        for (int k = 0; k < 8; k++) {
            final int i = MODES + k;
            final float x = side + (k % 4) * step;
            final float ty = y + (k / 4) * (height + 18);
            tileSurface(canvas, x, ty, cell, height, 22, ON[i]);
            final int ink = ON[i] ? mInkOnActive : mInk;
            icon(canvas, i, x + cell / 2, ty + 34, 24, ink);
            label(canvas, label(i), x + cell / 2, ty + 66, cell - 8, 11.5f, true, ink, true);
        }
    }

    // Harmony: the media card beside the two network pills, two more pills beside the sliders,
    // then a card of round tiles.
    private void drawHarmony(Canvas canvas) {
        final float side = panelSide();
        final float cell = 84.7f;
        final float step = cell + 12;
        final float wide = cell + step;
        final float right = side + step * 2;
        float y = 0;

        mediaCard(canvas, side, y, wide, 24);
        wideTile(canvas, WIFI, right, y, wide, cell, 55, 33);
        wideTile(canvas, BLUETOOTH, right, y + step, wide, cell, 55, 33);

        y += step * 2;
        wideTile(canvas, MODES, side, y, wide, cell, 55, 33);
        wideTile(canvas, FLASHLIGHT, side, y + step, wide, cell, 55, 33);
        slider(canvas, BRIGHTNESS, right, y, cell, wide, .73f, mFillInk);
        slider(canvas, VOLUME, right + step, y, cell, wide, .67f, mFillInk);

        y += step * 2;
        final int[] tiles = {AIRPLANE, ROTATE, BATTERY, ALARM, CAST, RECORD, HOTSPOT, DARK};
        surface(canvas, side, y, step * 3 + cell, wide, 24);
        for (int k = 0; k < tiles.length; k++) {
            roundTile(canvas, tiles[k], side + 43.5f + (k % 5) * 72, y + 55 + (k / 5) * 71, 24.5f,
                    29);
        }
    }

    // One UI: the network pills, a card of round tiles, the brightness and volume
    // sliders with a round button each, then the media pill.
    private void drawOneUi(Canvas canvas) {
        final float side = panelSide();
        final float gap = 8;
        final float cell = 88.9f;
        final float height = 71.1f;
        final float wide = cell * 2 + gap;
        final float width = wide * 2 + gap;
        final float card = height * 2 + gap;
        float y = 0;

        for (int i = WIFI; i <= BLUETOOTH; i++) {
            wideTile(canvas, i, side + i * (wide + gap), y, wide, height, 47, 28);
        }
        y += height + gap;
        surface(canvas, side, y, width, card, 34);
        for (int k = 0; k < 8; k++) {
            roundTile(canvas, MODES + k, side + width * (k % 4 + .5f) / 4,
                    y + card / 2 + (k < 4 ? -33 : 33), 22, 26);
        }
        mPaint.setColor(alpha(mInk, .5f));
        round(canvas, side + width / 2 - 15, y + card - 10, side + width / 2 + 15, y + card - 7,
                1.5f);

        y += card + gap;
        final float sliderWidth = cell * 3 + gap * 2;
        final float sliderHeight = 58.6f;
        final float button = side + width - cell / 2;
        final float buttonRadius = 31.1f;
        for (int k = 0; k < 2; k++) {
            final float middle = y + height / 2;
            final float top = middle - sliderHeight / 2;
            surface(canvas, side, top, sliderWidth, sliderHeight, sliderHeight / 2);
            mPaint.setColor(mFill);
            round(canvas, side, top, side + sliderWidth * (k == 0 ? .73f : .67f),
                    top + sliderHeight, sliderHeight / 2);
            icon(canvas, k == 0 ? BRIGHTNESS : VOLUME, side + sliderHeight / 2, middle, 28,
                    mFillInk);
            // Dark mode shows its state, and the sound mode is on unless it is silent.
            final boolean on = k == 1 || isNight();
            tileSurface(canvas, button - buttonRadius, middle - buttonRadius, buttonRadius * 2,
                    buttonRadius * 2, buttonRadius, on);
            icon(canvas, k == 1 ? VIBRATE : DARK, button, middle, 36, on ? mInkOnActive : mInk);
            y += height + gap;
        }

        mediaRow(canvas, side, y, width, height, height / 2);
    }

    // HyperOS: two network cards, the media card beside two tall sliders, then round tiles with
    // their names below. What is on is white, with the color in its icon.
    private void drawHyperOs(Canvas canvas) {
        final float side = panelSide();
        final float cell = 75f;
        final float step = cell + 14.8f;
        final float wide = cell + step;
        final float right = side + step * 2;

        litTile(canvas, WIFI, side, 0, wide, cell);
        litTile(canvas, BLUETOOTH, right, 0, wide, cell);

        float y = step;
        mediaCard(canvas, side, y, wide, 24);
        slider(canvas, BRIGHTNESS, right, y, cell, wide, .73f, HYPEROS_ORANGE);
        slider(canvas, VOLUME, right + step, y, cell, wide, .66f, HYPEROS_BLUE);

        y += step * 2;
        for (int k = 0; k < 8; k++) {
            final int i = MODES + k;
            final float x = side + (k % 4) * step;
            final float cy = y + (k / 4) * 121;
            roundTile(canvas, i, x + cell / 2, cy + cell / 2, cell * .475f, 35);
            label(canvas, label(i), x + cell / 2, cy + cell + 16, step - 4, 12, false, mInk, true);
        }
    }

    /** A wide tile that is lit as a whole, without a circle behind its icon. */
    private void litTile(Canvas canvas, int i, float x, float y, float w, float h) {
        tileSurface(canvas, x, y, w, h, 24, ON[i]);
        icon(canvas, i, x + 35, y + h / 2, 35, ON[i] ? mInkOnActive : mInk);
        label(canvas, label(i), x + 59, y + h / 2 + 5, w - 71, 15, true,
                ON[i] ? Color.BLACK : mInk, false);
    }

    /** The square media card: the art and the output at the top, the title, then the controls. */
    private void mediaCard(Canvas canvas, float x, float y, float size, float r) {
        surface(canvas, x, y, size, size, r);
        mPaint.setColor(mChip);
        round(canvas, x + 14, y + 14, x + 56, y + 56, 11);
        icon(canvas, NOTE, x + 35, y + 35, 22, mInk);
        output(canvas, x + size - 27, y + 26, mInk);
        label(canvas, text("qs_media_tile_idle"), x + 14, y + size / 2 + 15, size - 28, 14, false,
                alpha(mInk, .6f), false);
        mediaButtons(canvas, x + 26, x + size / 2, x + size - 26, y + size - 24,
                alpha(mInk, .7f));
    }

    /** The low media card while nothing plays: the title and the button for the output. */
    private void mediaRow(Canvas canvas, float x, float y, float w, float h, float r) {
        surface(canvas, x, y, w, h, r);
        icon(canvas, NOTE, x + 36, y + h / 2, 18, mInk);
        label(canvas, text("qs_media_tile_idle"), x + 52, y + h / 2 + 5, 180, 14, true, mInk,
                false);
        final float right = x + w - 26;
        mPaint.setColor(mChip);
        round(canvas, right - 76, y + h / 2 - 13, right, y + h / 2 + 13, 13);
        label(canvas, text("ax_dynamic_bar_media_output"), right - 38, y + h / 2 + 4, 66, 11.5f,
                true, mInk, true);
    }

    private void surface(Canvas canvas, float x, float y, float w, float h, float r) {
        tileSurface(canvas, x, y, w, h, r, false);
    }

    private void tileSurface(Canvas canvas, float x, float y, float w, float h, float r,
            boolean on) {
        mPaint.setColor(on ? mActive : mSurface);
        round(canvas, x, y, x + w, y + h, r);
        if (!on && mRim != Color.TRANSPARENT) {
            outline(canvas, x, y, w, h, r, mRim);
        }
    }

    /** A pill of the panel: the icon in a circle that shows the state, then the name. */
    private void wideTile(Canvas canvas, int i, float x, float y, float w, float h, float chipSize,
            float iconSize) {
        surface(canvas, x, y, w, h, h / 2);
        final float cx = x + h / 2;
        chip(canvas, i, cx, y + h / 2, chipSize / 2, iconSize);
        final float left = cx + chipSize / 2 + 9;
        label(canvas, label(i), left, y + h / 2 + 5, x + w - left - 12, mStyle == ONEUI ? 13 : 14,
                true, mInk, false);
    }

    private void chip(Canvas canvas, int i, float cx, float cy, float r, float iconSize) {
        mPaint.setColor(ON[i] ? mActive : mChip);
        canvas.drawCircle(d(cx), d(cy), d(r), mPaint);
        icon(canvas, i, cx, cy, iconSize, ON[i] ? mInkOnActive : mInkOff);
    }

    private void roundTile(Canvas canvas, int i, float cx, float cy, float r, float iconSize) {
        if (mStyle == ONEUI) {
            chip(canvas, i, cx, cy, r, iconSize);
            return;
        }
        tileSurface(canvas, cx - r, cy - r, r * 2, r * 2, r, ON[i]);
        icon(canvas, i, cx, cy, iconSize, ON[i] ? mInkOnActive : mInk);
    }

    /** A tall slider, filled from the bottom. */
    private void slider(Canvas canvas, int i, float x, float y, float w, float h, float level,
            int ink) {
        final float r = mStyle == MYUI ? 22 : mStyle == HYPEROS ? 24 : w / 2;
        mRect.set(d(x), d(y), d(x + w), d(y + h));
        canvas.save();
        mPath.reset();
        mPath.addRoundRect(mRect, d(r), d(r), Path.Direction.CW);
        canvas.clipPath(mPath);
        mPaint.setColor(mTrack);
        canvas.drawRect(mRect, mPaint);
        mRect.top = d(y + h * (1 - level));
        mPaint.setColor(mFill);
        canvas.drawRect(mRect, mPaint);
        canvas.restore();
        if (mRim != Color.TRANSPARENT) {
            outline(canvas, x, y, w, h, r, mRim);
        }
        icon(canvas, i, x + w / 2, y + h - w / 2, mStyle == HYPEROS ? 34 : 25, ink);
    }

    /** The previous, play and next buttons of a media card. */
    private void mediaButtons(Canvas canvas, float prev, float play, float next, float cy,
            int color) {
        mPaint.setColor(color);
        triangle(canvas, prev + 6, cy, -10, 6);
        round(canvas, prev - 6, cy - 6, prev - 4, cy + 6, 0);
        triangle(canvas, play - 5, cy, 12, 8);
        triangle(canvas, next - 6, cy, 10, 6);
        round(canvas, next + 4, cy - 6, next + 6, cy + 6, 0);
    }

    private void triangle(Canvas canvas, float x, float cy, float length, float half) {
        mPath.reset();
        mPath.moveTo(d(x), d(cy - half));
        mPath.lineTo(d(x + length), d(cy));
        mPath.lineTo(d(x), d(cy + half));
        mPath.close();
        canvas.drawPath(mPath, mPaint);
    }

    /** The device that plays the media. */
    private void output(Canvas canvas, float cx, float cy, int color) {
        mPaint.setColor(color);
        mPaint.setStyle(Paint.Style.STROKE);
        mPaint.setStrokeWidth(d(1.8f));
        round(canvas, cx - 7, cy - 11, cx + 7, cy + 11, 3);
        mPaint.setStyle(Paint.Style.FILL);
    }

    private void ring(Canvas canvas, float cx, float cy, float r, int color) {
        mPaint.setColor(color);
        mPaint.setStyle(Paint.Style.STROKE);
        mPaint.setStrokeWidth(d(2));
        canvas.drawCircle(d(cx), d(cy), d(r), mPaint);
        mPaint.setStyle(Paint.Style.FILL);
    }

    // Remix: the looks of the ResurrectedRemixOS tiles, as RemixTile in SystemUI draws them.
    private void remixSlider(Canvas canvas) {
        switch (look()) {
            case LOOK_REMIX:
                pill(canvas, 0, 0, SLIDER_WIDTH, 44, 22, 0x29FFFFFF, Color.WHITE);
                return;
            case LOOK_COMPACT:
                stockSlider(canvas, 36, 28);
                return;
            case LOOK_GLASS:
                pill(canvas, 0, 0, SLIDER_WIDTH, 40, 20, 0x0DFFFFFF, alpha(mPrimary, .55f));
                outline(canvas, 0, 0, SLIDER_WIDTH, 40, 20, 0x29FFFFFF);
                return;
            case LOOK_CLASSIC: {
                mPaint.setColor(mPrimary);
                mPaint.setStyle(Paint.Style.STROKE);
                mPaint.setStrokeWidth(d(2.2f));
                canvas.drawCircle(d(12), d(12), d(5), mPaint);
                mPaint.setStyle(Paint.Style.FILL);
                pill(canvas, 34, 10, SLIDER_WIDTH - 34, 4, 2, 0x2EFFFFFF, mPrimary);
                canvas.drawCircle(d(34 + (SLIDER_WIDTH - 34) * .62f), d(12), d(10), mPaint);
                return;
            }
            case LOOK_NEON: {
                final float knob = 34 + (SLIDER_WIDTH - 34) * .62f;
                sun(canvas, 12, 12, mVivid);
                pill(canvas, 34, 9, SLIDER_WIDTH - 34, 6, 3, 0x1AFFFFFF, mVivid);
                mGlow.setColor(alpha(mVivid, .6f));
                mGlow.setMaskFilter(new BlurMaskFilter(d(5), BlurMaskFilter.Blur.NORMAL));
                mRect.set(d(34), d(9), d(knob), d(15));
                canvas.drawRoundRect(mRect, d(3), d(3), mGlow);
                mPaint.setColor(0xFF050307);
                canvas.drawCircle(d(knob), d(12), d(10), mPaint);
                mPaint.setStyle(Paint.Style.STROKE);
                mPaint.setStrokeWidth(d(2));
                mPaint.setColor(mVivid);
                canvas.drawCircle(d(knob), d(12), d(10), mPaint);
                mPaint.setStyle(Paint.Style.FILL);
                return;
            }
            case LOOK_BENTO:
                pill(canvas, 0, 0, SLIDER_WIDTH, 52, 22, 0x1AFFFFFF, mVivid);
                return;
            case LOOK_SHAPES: {
                final float split = SLIDER_WIDTH * .62f;
                mPaint.setColor(mVivid);
                round(canvas, 0, 2, split - 6, 52, 18);
                round(canvas, split - 2, 0, split + 2, 54, 2);
                mPaint.setColor(0x2EFFFFFF);
                round(canvas, split + 6, 2, SLIDER_WIDTH, 52, 18);
                return;
            }
            case LOOK_BLUEPRINT: {
                mPaint.setColor(0x40FFFFFF);
                for (int i = 0; i <= 10; i++) {
                    final float x = SLIDER_WIDTH * i / 10f;
                    round(canvas, x - .5f, i % 5 == 0 ? 10 : 16, x + .5f, 24, 0);
                }
                round(canvas, 0, 23.5f, SLIDER_WIDTH, 24.5f, 0);
                mPaint.setColor(mVivid);
                round(canvas, 0, 23, SLIDER_WIDTH * .62f, 25, 0);
                round(canvas, SLIDER_WIDTH * .62f - 1, 0, SLIDER_WIDTH * .62f + 1, 24, 0);
                return;
            }
            case LOOK_DUO: {
                mPaint.setColor(mVivid);
                segment(canvas, 0, 0, 44, 44, 14, 5);
                sun(canvas, 22, 22, mVividInk);
                final float split = 47 + (SLIDER_WIDTH - 47) * .62f;
                mPaint.setColor(0x12FFFFFF);
                segment(canvas, 47, 0, SLIDER_WIDTH, 44, 5, 14);
                mPaint.setColor(alpha(mVivid, .45f));
                segment(canvas, 47, 0, split, 44, 5, 0);
                mPaint.setColor(mVivid);
                round(canvas, split - 2, 10, split + 2, 34, 2);
                return;
            }
            case LOOK_SOFT: {
                final float knob = 34 + (SLIDER_WIDTH - 34) * .62f;
                sun(canvas, 12, 15, 0xB3EDEEF0);
                mPaint.setColor(blend(mSoftSurface, .4f));
                round(canvas, 34, 6, SLIDER_WIDTH, 24, 9);
                mPaint.setColor(mVivid);
                round(canvas, 36, 8, knob, 22, 7);
                mGlow.setColor(alpha(blend(mSoftSurface, .6f), .9f));
                mGlow.setMaskFilter(new BlurMaskFilter(d(5), BlurMaskFilter.Blur.NORMAL));
                canvas.drawCircle(d(knob + 3), d(18), d(15), mGlow);
                mPaint.setColor(mSoftLight);
                canvas.drawCircle(d(knob), d(15), d(15), mPaint);
                mPaint.setColor(mVivid);
                canvas.drawCircle(d(knob), d(15), d(4), mPaint);
                return;
            }
            case LOOK_ORIGIN:
                pill(canvas, 0, 0, SLIDER_WIDTH, 48, 18, ORIGIN_VEIL, ORIGIN_ON);
                return;
            default:
                stockSlider(canvas, 52, 40);
                return;
        }
    }

    /** The slider of SystemUI: two pieces of a track and the thumb between them. */
    private void stockSlider(Canvas canvas, float height, float track) {
        final float split = SLIDER_WIDTH * .73f;
        final float inset = (height - track) / 2;
        mPaint.setColor(mPrimary);
        segment(canvas, 0, inset, split - 8, height - inset, 12, 2);
        round(canvas, split - 2, 0, split + 2, height, 2);
        mPaint.setColor(0x33FFFFFF);
        segment(canvas, split + 8, inset, SLIDER_WIDTH, height - inset, 2, 12);
        icon(canvas, BRIGHTNESS, SLIDER_WIDTH - 22, height / 2, 24, ON_SURFACE);
    }

    /** The slider of the look with the button for automatic brightness, and its height in dp. */
    private float drawRemixSlider(Canvas canvas) {
        final boolean framed = look() == LOOK_REMIX;
        final float height = framed ? 80 : 52;
        final float slider = remixSliderHeight();
        if (framed) {
            mPaint.setColor(Color.BLACK);
            mPaint.setShader(new LinearGradient(0, 0, d(WIDTH), d(height), mAccent600, mAccent900,
                    Shader.TileMode.CLAMP));
            round(canvas, 0, 0, WIDTH, height, 28);
            mPaint.setShader(null);
        }
        canvas.save();
        canvas.translate(d(framed ? 14 : 0), d((height - slider) / 2));
        if (framed) {
            canvas.scale(.92f, 1);
        }
        remixSlider(canvas);
        canvas.restore();
        final float end = framed ? WIDTH - 14 : WIDTH;
        mPaint.setColor(mPrimary);
        round(canvas, end - 52, (height - 52) / 2, end, (height + 52) / 2, 12);
        icon(canvas, BRIGHTNESS, end - 26, height / 2, 24, mOnPrimary);
        return height;
    }

    private float remixSliderHeight() {
        switch (look()) {
            case LOOK_REMIX: return 44;
            case LOOK_COMPACT: return 36;
            case LOOK_GLASS: return 40;
            case LOOK_CLASSIC:
            case LOOK_NEON: return 24;
            case LOOK_SHAPES: return 54;
            case LOOK_BLUEPRINT: return 26;
            case LOOK_DUO: return 44;
            case LOOK_SOFT: return 30;
            case LOOK_ORIGIN: return 48;
            default: return 52;
        }
    }

    private void drawRemixTiles(Canvas canvas, float top, float bottom) {
        final boolean uniform = look() == LOOK_CLASSIC || look() == LOOK_CARDS
                || look() == LOOK_SHAPES || look() == LOOK_ORIGIN;
        final int cols = (look() == LOOK_CLASSIC || look() == LOOK_SHAPES) ? 5
                : look() == LOOK_CARDS ? 3 : 4;
        final float gap;
        switch (look()) {
            case LOOK_CLASSIC: gap = 4; break;
            case LOOK_SHAPES: gap = 6; break;
            case LOOK_SOFT: gap = 14; break;
            case LOOK_ORIGIN: gap = 20; break;
            case LOOK_CARDS:
            case LOOK_GLASS:
            case LOOK_NEON:
            case LOOK_BENTO: gap = 10; break;
            default: gap = 8; break;
        }
        final float height = remixTileHeight();
        final float colWidth = (WIDTH - gap * (cols - 1)) / cols;
        float y = top;
        int col = 0;
        for (int i = 0; i < TILES; i++) {
            final int span = !uniform && i < WIDE ? 2 : 1;
            if (col + span > cols) {
                col = 0;
                y += height + gap;
            }
            if (y >= bottom) {
                return;
            }
            final float x = col * (colWidth + gap);
            drawRemixTile(canvas, i, x, y, span * colWidth + (span - 1) * gap, height, span > 1);
            col += span;
        }
    }

    private float remixTileHeight() {
        switch (look()) {
            case LOOK_REMIX: return 60;
            case LOOK_COMPACT: return 48;
            case LOOK_GLASS: return 64;
            case LOOK_CIRCLES: return 80;
            case LOOK_CLASSIC: return 78;
            case LOOK_CARDS: return 104;
            case LOOK_NEON:
            case LOOK_SOFT: return 64;
            case LOOK_BENTO: return 80;
            case LOOK_SHAPES: return 88;
            case LOOK_BLUEPRINT: return 56;
            case LOOK_DUO: return 60;
            case LOOK_ORIGIN: return 78;
            default: return 72;
        }
    }

    private void drawRemixTile(Canvas canvas, int i, float x, float y, float w, float h,
            boolean wide) {
        final boolean on = ON[i];
        mRect.set(d(x), d(y), d(x + w), d(y + h));
        switch (look()) {
            case LOOK_CLASSIC: {
                icon(canvas, i, x + w / 2, y + h / 2 - 10, 26,
                        on ? mPrimary : 0x8CEDEEF0);
                label(canvas, label(i), x + w / 2, y + h / 2 + 22, w - 4, 11.5f, false,
                        on ? ON_SURFACE : MUTED, true);
                return;
            }
            case LOOK_CIRCLES:
                if (!wide) {
                    mPaint.setColor(on ? mPrimary : SURFACE);
                    canvas.drawCircle(d(x + w / 2), d(y + 30), d(28), mPaint);
                    icon(canvas, i, x + w / 2, y + 30, 24, on ? mOnPrimary : ON_SURFACE);
                    label(canvas, label(i), x + w / 2, y + 74, w, 11.5f, true, ON_SURFACE,
                            true);
                    return;
                }
                break;
            case LOOK_ORIGIN:
                mPaint.setColor(on ? ORIGIN_ON : ORIGIN_VEIL);
                canvas.drawCircle(d(x + w / 2), d(y + 28), d(28), mPaint);
                icon(canvas, i, x + w / 2, y + 28, 24, on ? mAccent600 : ON_SURFACE);
                label(canvas, label(i), x + w / 2, y + 71, w, 11.5f, true, ON_SURFACE, true);
                return;
            case LOOK_CARDS: {
                fill(canvas, on ? mPrimary : SURFACE, 26);
                mPaint.setColor(on ? alpha(mOnPrimary, .14f) : SURFACE);
                canvas.drawCircle(d(x + 14 + 19), d(y + 14 + 19), d(19), mPaint);
                icon(canvas, i, x + 33, y + 33, 20, on ? mOnPrimary : ON_SURFACE);
                label(canvas, label(i), x + 14, y + h - 18, w - 28, 14, true,
                        on ? mOnPrimary : ON_SURFACE, false);
                return;
            }
            case LOOK_SHAPES: {
                final float cx = x + w / 2;
                final float cy = y + 31;
                blob(cx, cy, 29, LOBES[i % LOBES.length], on ? DEPTHS[i % DEPTHS.length] : 0);
                mPaint.setColor(on ? mVivid : SURFACE);
                canvas.drawPath(mPath, mPaint);
                icon(canvas, i, cx, cy, 24, on ? mVividInk : ON_SURFACE);
                label(canvas, label(i), cx, y + 80, w, 11.5f, true, ON_SURFACE, true);
                return;
            }
            case LOOK_BENTO:
                if (!wide) {
                    final int ink = on ? mVividInk : ON_SURFACE;
                    fill(canvas, on ? mVivid : SURFACE, 22);
                    icon(canvas, i, x + w / 2, y + h / 2 - 9, 22, ink);
                    label(canvas, label(i), x + w / 2, y + h / 2 + 20, w - 6, 11, true, ink,
                            true);
                    return;
                }
                fill(canvas, on ? mVivid : SURFACE, 26);
                remixWideLabels(canvas, i, x, y, w, h, 8, 46,
                        on ? alpha(mVividInk, .14f) : 0x14FFFFFF, on ? mVividInk : ON_SURFACE,
                        false);
                return;
            case LOOK_NEON:
                if (on) {
                    mGlow.setColor(alpha(mVivid, .55f));
                    mGlow.setMaskFilter(new BlurMaskFilter(d(10), BlurMaskFilter.Blur.NORMAL));
                    canvas.drawRoundRect(mRect, d(20), d(20), mGlow);
                }
                fill(canvas, on ? alpha(mVivid, .1f) : 0x08FFFFFF, 20);
                outline(canvas, x, y, w, h, 20, on ? mVivid : 0x1FFFFFFF);
                if (!wide) {
                    icon(canvas, i, x + w / 2, y + h / 2, 22, on ? mVivid : 0xB3EDEEF0);
                    return;
                }
                remixWideLabels(canvas, i, x, y, w, h, 2, 40, Color.TRANSPARENT,
                        on ? mVivid : 0xB3EDEEF0, false);
                return;
            case LOOK_BLUEPRINT: {
                if (on) {
                    fill(canvas, alpha(mVivid, .08f), 10);
                }
                mPaint.setStyle(Paint.Style.STROKE);
                mPaint.setStrokeWidth(d(1));
                mPaint.setColor(on ? mVivid : 0x2EFFFFFF);
                mRect.inset(d(.5f), d(.5f));
                canvas.drawRoundRect(mRect, d(10), d(10), mPaint);
                mPaint.setStyle(Paint.Style.FILL);
                final int ink = on ? mVivid : 0xB3EDEEF0;
                if (!wide) {
                    icon(canvas, i, x + w / 2, y + h / 2, 20, ink);
                    return;
                }
                remixWideLabels(canvas, i, x, y, w, h, 2, 36, Color.TRANSPARENT, ink, true);
                return;
            }
            case LOOK_DUO: {
                final int segment = on ? mVivid : 0x1AFFFFFF;
                final int ink = on ? mVividInk : ON_SURFACE;
                mPaint.setColor(segment);
                if (!wide) {
                    round(canvas, x, y, x + w, y + h, 20);
                    icon(canvas, i, x + w / 2, y + h / 2, 22, ink);
                    return;
                }
                segment(canvas, x, y, x + h, y + h, 20, 6);
                icon(canvas, i, x + h / 2, y + h / 2, 22, ink);
                mPaint.setColor(0x12FFFFFF);
                segment(canvas, x + h + 3, y, x + w, y + h, 6, 20);
                final float textLeft = x + h + 15;
                final float textWidth = x + w - textLeft - 10;
                label(canvas, label(i), textLeft, y + h / 2 + 5, textWidth, 14, true,
                        ON_SURFACE, false);
                return;
            }
            case LOOK_SOFT: {
                if (on) {
                    // Pressed in: darker, shaded at the top left edge.
                    fill(canvas, blend(mSoftSurface, .25f), 22);
                    mPaint.setStyle(Paint.Style.STROKE);
                    mPaint.setStrokeWidth(d(3));
                    mPaint.setColor(Color.BLACK);
                    mPaint.setShader(new LinearGradient(mRect.left, mRect.top, mRect.right,
                            mRect.bottom, alpha(blend(mSoftSurface, .6f), .8f),
                            alpha(mSoftLight, .25f), Shader.TileMode.CLAMP));
                    canvas.drawRoundRect(mRect, d(22), d(22), mPaint);
                    mPaint.setShader(null);
                    mPaint.setStyle(Paint.Style.FILL);
                } else {
                    mGlow.setMaskFilter(new BlurMaskFilter(d(7), BlurMaskFilter.Blur.NORMAL));
                    mGlow.setColor(alpha(blend(mSoftSurface, .6f), .9f));
                    canvas.save();
                    canvas.translate(d(4), d(4));
                    canvas.drawRoundRect(mRect, d(22), d(22), mGlow);
                    canvas.restore();
                    mGlow.setColor(mSoftLight);
                    canvas.save();
                    canvas.translate(-d(3), -d(3));
                    canvas.drawRoundRect(mRect, d(22), d(22), mGlow);
                    canvas.restore();
                    fill(canvas, mSoftSurface, 22);
                }
                final int ink = on ? mVivid : 0xBFEDEEF0;
                if (!wide) {
                    icon(canvas, i, x + w / 2, y + h / 2, 22, ink);
                    return;
                }
                remixWideLabels(canvas, i, x, y, w, h, 4, 40, Color.TRANSPARENT, ink, false);
                return;
            }
            default:
                break;
        }

        int bg;
        int chip = Color.TRANSPARENT;
        int ink;
        float r;
        float chipSize;
        float chipRadius;
        float labelSize = 14;
        switch (look()) {
            case LOOK_REMIX:
                r = 20;
                bg = on ? Color.TRANSPARENT : 0xFF1E2024;
                if (on) {
                    mPaint.setColor(Color.BLACK);
                    mPaint.setShader(new LinearGradient(mRect.left, mRect.top, mRect.right,
                            mRect.bottom, mAccent500, mAccent700, Shader.TileMode.CLAMP));
                    canvas.drawRoundRect(mRect, d(r), d(r), mPaint);
                    mPaint.setShader(null);
                }
                chip = on ? 0x38FFFFFF : 0xFF2B2E33;
                ink = on ? Color.WHITE : 0xFFE9EAEC;
                chipSize = 40;
                chipRadius = 20;
                break;
            case LOOK_COMPACT:
                r = 24;
                bg = on ? mPrimary : 0x17FFFFFF;
                chip = on ? alpha(mOnPrimary, .14f) : SURFACE;
                ink = on ? mOnPrimary : ON_SURFACE;
                chipSize = 36;
                chipRadius = 18;
                labelSize = 13;
                break;
            case LOOK_GLASS:
                r = 22;
                if (on) {
                    mGlow.setColor(alpha(mAccent500, .45f));
                    mGlow.setMaskFilter(new BlurMaskFilter(d(14), BlurMaskFilter.Blur.NORMAL));
                    canvas.drawRoundRect(mRect, d(r), d(r), mGlow);
                }
                bg = on ? alpha(mPrimary, .2f) : 0x09FFFFFF;
                ink = on ? mPrimary : ON_SURFACE;
                chipSize = 44;
                chipRadius = 22;
                break;
            case LOOK_CIRCLES:
                r = 26;
                bg = on ? mPrimary : SURFACE;
                chip = on ? alpha(mOnPrimary, .14f) : SURFACE;
                ink = on ? mOnPrimary : ON_SURFACE;
                chipSize = 48;
                chipRadius = 24;
                break;
            default:
                r = on ? 24 : h / 2;
                bg = wide ? SURFACE : (on ? mPrimary : SURFACE);
                chip = on ? mPrimary : 0x1FFFFFFF;
                ink = on ? mOnPrimary : ON_SURFACE;
                chipSize = 56;
                chipRadius = on ? 16 : 28;
                break;
        }
        fill(canvas, bg, r);
        if (look() == LOOK_GLASS) {
            outline(canvas, x, y, w, h, r, on ? alpha(mPrimary, .95f) : 0x21FFFFFF);
        }
        if (!wide) {
            icon(canvas, i, x + w / 2, y + h / 2, look() == LOOK_COMPACT ? 20 : 24, ink);
            return;
        }
        final float chipLeft = x + 8;
        final float cy = y + h / 2;
        if (chip != Color.TRANSPARENT) {
            mPaint.setColor(chip);
            mRect.set(d(chipLeft), d(cy - chipSize / 2), d(chipLeft + chipSize),
                    d(cy + chipSize / 2));
            canvas.drawRoundRect(mRect, d(chipRadius), d(chipRadius), mPaint);
        }
        int chipInk = ink;
        if (look() == LOOK_STOCK) {
            chipInk = on ? mOnPrimary : ON_SURFACE;
        }
        icon(canvas, i, chipLeft + chipSize / 2, cy, look() == LOOK_COMPACT ? 18 : 22, chipInk);
        final int labelInk = look() == LOOK_STOCK ? ON_SURFACE : ink;
        final float textLeft = chipLeft + chipSize + 8;
        final float textWidth = x + w - textLeft - (look() == LOOK_CIRCLES ? 26 : 10);
        label(canvas, label(i), textLeft, cy + 5, textWidth, labelSize, true, labelInk, false);
        if (look() == LOOK_CIRCLES && !mMini) {
            mPaint.setStyle(Paint.Style.STROKE);
            mPaint.setStrokeWidth(d(2.2f));
            mPaint.setStrokeCap(Paint.Cap.ROUND);
            mPaint.setColor(alpha(ink, .6f));
            final float cx = x + w - 16;
            canvas.drawLine(d(cx - 3), d(cy - 6), d(cx + 3), d(cy), mPaint);
            canvas.drawLine(d(cx + 3), d(cy), d(cx - 3), d(cy + 6), mPaint);
            mPaint.setStyle(Paint.Style.FILL);
        }
    }

    /** A wide tile's icon in an optional chip, then its name. */
    private void remixWideLabels(Canvas canvas, int i, float x, float y, float w, float h,
            float chipLeftPad, float chipSize, int chip, int ink, boolean caps) {
        final float chipLeft = x + chipLeftPad + 6;
        final float cy = y + h / 2;
        if (chip != Color.TRANSPARENT) {
            mPaint.setColor(chip);
            canvas.drawCircle(d(chipLeft + chipSize / 2), d(cy), d(chipSize / 2), mPaint);
        }
        icon(canvas, i, chipLeft + chipSize / 2, cy, 22, ink);
        final float textLeft = chipLeft + chipSize + 6;
        final float textWidth = x + w - textLeft - 10;
        final String name = caps ? label(i).toUpperCase() : label(i);
        if (caps) {
            mono(canvas, name, textLeft, cy + 4, textWidth, 11, ON_SURFACE);
        } else {
            label(canvas, name, textLeft, cy + 5, textWidth, 14, true,
                    look() == LOOK_BENTO ? ink : ON_SURFACE, false);
        }
    }

    /** Blueprint's monospace caps. */
    private void mono(Canvas canvas, String text, float x, float baseline, float width,
            float size, int color) {
        if (mMini || text == null) {
            return;
        }
        mText.setTextSize(d(size));
        mText.setTypeface(Typeface.MONOSPACE);
        mText.setLetterSpacing(.06f);
        mText.setColor(color);
        final CharSequence fitted = TextUtils.ellipsize(text, mText, d(width),
                TextUtils.TruncateAt.END);
        canvas.drawText(fitted, 0, fitted.length(), d(x), d(baseline), mText);
        mText.setLetterSpacing(0);
    }

    /** Fills a rounded rect in the current paint color. */
    private void round(Canvas canvas, float left, float top, float right, float bottom, float r) {
        mRect.set(d(left), d(top), d(right), d(bottom));
        canvas.drawRoundRect(mRect, d(r), d(r), mPaint);
    }

    /** Fills a Duo segment: radius start on the left corners, end on the right ones. */
    private void segment(Canvas canvas, float left, float top, float right, float bottom,
            float start, float end) {
        mRect.set(d(left), d(top), d(right), d(bottom));
        mPath.reset();
        mPath.addRoundRect(mRect, new float[] {d(start), d(start), d(end), d(end), d(end),
                d(end), d(start), d(start)}, Path.Direction.CW);
        canvas.drawPath(mPath, mPaint);
    }

    /** Sets mPath to a circle growing lobes, like a Shapes tile. */
    private void blob(float cx, float cy, float radius, int lobes, float depth) {
        mPath.reset();
        final float base = radius / (1 + depth);
        for (int i = 0; i < 96; i++) {
            final double angle = i * 2 * Math.PI / 96;
            final float r = (float) (base * (1 + depth * Math.cos(lobes * angle)));
            final float x = d(cx + r * (float) Math.sin(angle));
            final float y = d(cy - r * (float) Math.cos(angle));
            if (i == 0) {
                mPath.moveTo(x, y);
            } else {
                mPath.lineTo(x, y);
            }
        }
        mPath.close();
    }

    /** A sun: a ring. */
    private void sun(Canvas canvas, float cx, float cy, int color) {
        mPaint.setColor(color);
        mPaint.setStyle(Paint.Style.STROKE);
        mPaint.setStrokeWidth(d(2.2f));
        canvas.drawCircle(d(cx), d(cy), d(5), mPaint);
        mPaint.setStyle(Paint.Style.FILL);
    }

    /** A slider track at 62%. */
    private void pill(Canvas canvas, float x, float y, float width, float height, float r,
            int track, int fill) {
        mPaint.setColor(track);
        mRect.set(d(x), d(y), d(x + width), d(y + height));
        canvas.drawRoundRect(mRect, d(r), d(r), mPaint);
        mPaint.setColor(fill);
        mRect.set(d(x), d(y), d(x + width * .62f), d(y + height));
        canvas.drawRoundRect(mRect, d(r), d(r), mPaint);
    }

    private void outline(Canvas canvas, float x, float y, float width, float height, float r,
            int color) {
        mPaint.setStyle(Paint.Style.STROKE);
        mPaint.setStrokeWidth(d(1.5f));
        mPaint.setColor(color);
        mRect.set(d(x), d(y), d(x + width), d(y + height));
        mRect.inset(d(.75f), d(.75f));
        canvas.drawRoundRect(mRect, d(r), d(r), mPaint);
        mPaint.setStyle(Paint.Style.FILL);
    }

    /** Fills the tile rect in mRect. */
    private void fill(Canvas canvas, int color, float r) {
        if (color == Color.TRANSPARENT) {
            return;
        }
        mPaint.setColor(color);
        canvas.drawRoundRect(mRect, d(r), d(r), mPaint);
    }

    /** The icon at i of ICONS, loaded when it is first drawn as a style shows only some. */
    private Drawable icon(int i) {
        if (!mIconsLoaded[i]) {
            mIconsLoaded[i] = true;
            Drawable icon = null;
            final String name = iconName(i);
            final int ownIcon = ownIcon(i);
            if (ownIcon != 0) {
                icon = getContext().getDrawable(ownIcon);
            } else if (mSystemUi != null && name != null) {
                int id = mSystemUi.getResources().getIdentifier(name, "drawable", SYSTEMUI);
                // A SystemUI without icons of its own for a style uses the common ones.
                if (id == 0 && ICONS[i] != null) {
                    id = mSystemUi.getResources().getIdentifier(ICONS[i], "drawable", SYSTEMUI);
                }
                icon = id != 0 ? mSystemUi.getDrawable(id) : null;
            }
            if (icon == null && i == WIFI) {
                icon = getContext().getDrawable(R.drawable.qs_style_preview_wifi);
            }
            mIcons[i] = icon != null ? icon.mutate() : null;
            if (mIcons[i] instanceof AnimatedVectorDrawable) {
                // It is named after the state at its end.
                final AnimatedVectorDrawable animated = (AnimatedVectorDrawable) mIcons[i];
                animated.forceAnimationOnUI();
                animated.start();
                animated.stop();
            }
        }
        return mIcons[i];
    }

    /**
     * The icon at i that is not one of SystemUI, 0 if there is none. The tiles of ColorOS play
     * clips there, so these are how the clips end.
     */
    private int ownIcon(int i) {
        if (mStyle == COLOROS) {
            switch (i) {
                case WIFI: return R.drawable.qs_style_preview_coloros_wifi;
                case BLUETOOTH: return R.drawable.qs_style_preview_coloros_bluetooth;
                case AIRPLANE: return R.drawable.qs_style_preview_coloros_airplane;
                case ROTATE: return R.drawable.qs_style_preview_coloros_rotation;
                case FLASHLIGHT: return R.drawable.qs_style_preview_coloros_flashlight;
                case HOTSPOT: return R.drawable.qs_style_preview_coloros_hotspot;
                // SystemUI draws these two in code.
                case COLOROS_BRIGHTNESS: return R.drawable.qs_style_preview_coloros_brightness;
                case COLOROS_VOLUME: return R.drawable.qs_style_preview_coloros_volume;
            }
        } else if (i == MODES) {
            return R.drawable.qs_style_preview_modes;
        } else if (i == WIFI && mStyle != ONEUI) {
            return R.drawable.qs_style_preview_wifi;
        }
        return 0;
    }

    /** The name of the icon at i of ICONS in SystemUI, which some styles have their own of. */
    private String iconName(int i) {
        if (mStyle == COLOROS) {
            switch (i) {
                case MODES: return "lg_glyph_moon_fill";
                case CAST: return "ic_coloros_tile_cast";
                case BATTERY: return "ic_coloros_tile_battery";
                case RECORD: return "ic_coloros_tile_screenrecord";
                case RING: return "ic_coloros_tile_sound";
                case VIBRATE: return "ic_coloros_tile_sound_vibrate";
                case SILENT: return "ic_coloros_tile_sound_mute";
            }
        } else if (mStyle == ONEUI) {
            switch (i) {
                case WIFI: return "ic_oneui_tile_wifi";
                case BLUETOOTH: return "ic_oneui_tile_bluetooth";
                case AIRPLANE: return "ic_oneui_tile_airplane";
                case ROTATE: return "ic_oneui_tile_rotation_on";
                case FLASHLIGHT: return "ic_oneui_tile_flashlight";
                case BATTERY: return "ic_oneui_tile_battery";
                case RECORD: return "ic_oneui_tile_screenrecord";
                case HOTSPOT: return "ic_oneui_tile_hotspot";
                case VIBRATE: return "ic_oneui_tile_sound_vibrate";
                case DARK: return "lg_glyph_moon_fill";
            }
        }
        return ICONS[i];
    }

    /** The name of a tile. */
    private String label(int i) {
        if (!mMini && mLabels[i] == null) {
            mLabels[i] = text(LABELS[i]);
        }
        return mLabels[i] != null ? mLabels[i] : "";
    }

    /** A string of SystemUI, empty where the text is not drawn or not there. */
    private String text(String name) {
        if (mMini || mSystemUi == null) {
            return "";
        }
        final int id = mSystemUi.getResources().getIdentifier(name, "string", SYSTEMUI);
        return id != 0 ? mSystemUi.getString(id) : "";
    }

    private void icon(Canvas canvas, int i, float cx, float cy, float size, int color) {
        final Drawable icon = icon(i);
        if (icon == null) {
            return;
        }
        final float half = d(size) / 2;
        icon.setBounds(Math.round(d(cx) - half), Math.round(d(cy) - half),
                Math.round(d(cx) + half), Math.round(d(cy) + half));
        icon.setTint(color);
        icon.draw(canvas);
    }

    /** Google Sans Flex as wide as the font of HyperOS, as in HyperOsQs.kt of SystemUI. */
    private static Typeface hyperOsFont(int weight) {
        final Typeface flex = Typeface.create("google-sans-flex", Typeface.NORMAL);
        if (flex != Typeface.getSystemTypeface("google-sans-flex")) {
            return null;
        }
        final Paint paint = new Paint();
        paint.setTypeface(Typeface.create(flex, weight, false));
        paint.setFontVariationSettings("'wght' " + weight + ", 'wdth' 105");
        return paint.getTypeface();
    }

    /** One line of text starting at x, or centered on it. */
    private void label(Canvas canvas, String text, float x, float baseline, float width,
            float size, boolean bold, int color, boolean centered) {
        if (mMini || text == null) {
            return;
        }
        mText.setTextSize(d(size));
        if (mStyle == HYPEROS && mHyperOsText != null) {
            mText.setTextSize(d(size * 1.03f));
            mText.setTypeface(bold ? mHyperOsTitle : mHyperOsText);
        } else if (mStyle == ONEUI) {
            mText.setTypeface(bold ? mOneUiBold : mOneUiRegular);
        } else {
            mText.setTypeface(bold ? MEDIUM : Typeface.DEFAULT);
        }
        mText.setColor(color);
        final CharSequence fitted = TextUtils.ellipsize(text, mText, d(width),
                TextUtils.TruncateAt.END);
        final float textWidth = mText.measureText(fitted, 0, fitted.length());
        final float start = centered ? d(x) - textWidth / 2 : d(x);
        canvas.drawText(fitted, 0, fitted.length(), start, d(baseline), mText);
    }

    /** The color with this much black in it. */
    private static int blend(int color, float black) {
        final float keep = 1 - black;
        return Color.rgb(Math.round(Color.red(color) * keep),
                Math.round(Color.green(color) * keep), Math.round(Color.blue(color) * keep));
    }

    private static int alpha(int color, float alpha) {
        return (color & 0x00FFFFFF) | (Math.round(alpha * 255) << 24);
    }
}
