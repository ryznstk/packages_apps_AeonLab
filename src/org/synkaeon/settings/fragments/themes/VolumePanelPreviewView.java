/*
 * SPDX-FileCopyrightText: Evolution X
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments.themes;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.util.SparseArray;
import android.view.View;
import android.view.ViewOutlineProvider;

import com.android.settings.R;

/**
 * The SystemUI volume panel in one of its styles, the values of the volume_panel_style secure
 * setting. Every style is drawn at rest, the way the volume keys bring it up and before it is
 * expanded. Sizes are SystemUI dp, drawn on a 160 by 420 dp area and scaled to the view. Mini mode
 * drops the margins for thumbnails. The drawing follows volume_dialog, StyledVolumePanelLook and
 * the volume_panel_* resources in SystemUI, its axion/volume and volume/plasma packages for
 * NothingOS, Motorola and Plasma, CosVolumePanel for ColorOS and HyperOsVolumePanelLook for
 * HyperOS, keep them in step.
 */
public class VolumePanelPreviewView extends View {
    public static final int STOCK = 0;
    public static final int EXPANDABLE = 1;
    public static final int ONE_UI = 2;
    public static final int MYUI = 3;
    public static final int COLOR_OS = 4;
    public static final int NOTHING_OS = 5;
    public static final int MOTOROLA = 6;
    public static final int PLASMA = 7;
    public static final int HYPER_OS = 8;

    private static final float AREA_WIDTH = 160f;
    private static final float AREA_HEIGHT = 420f;
    private static final float CENTER = AREA_WIDTH / 2f;
    // How full each slider is, shared by every style so the looks are easy to compare.
    private static final float LEVEL = .7f;

    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path mPath = new Path();
    private final RectF mRect = new RectF();
    private final SparseArray<Drawable> mGlyphs = new SparseArray<>();
    private final boolean mNight;
    private final int mPrimary;
    private final int mOnPrimary;
    private final int mOnSurface;
    private final int mSurface;
    private final int mSurfaceContainer;
    private final int mSurfaceContainerHighest;
    private final int mSelection;
    private final int mAccent500;
    private final float mDensity;
    private final float mCardRadius;
    private int mStyle = STOCK;
    private boolean mMini;
    private float mScale;

    public VolumePanelPreviewView(Context context) {
        this(context, null);
    }

    public VolumePanelPreviewView(Context context, AttributeSet attrs) {
        super(context, attrs);
        mDensity = getResources().getDisplayMetrics().density;
        mCardRadius = getResources().getDimension(R.dimen.preview_card_corner_radius);
        mNight = getResources().getConfiguration().isNightModeActive();
        mPrimary = context.getColor(com.android.internal.R.color.materialColorPrimary);
        mOnPrimary = context.getColor(com.android.internal.R.color.materialColorOnPrimary);
        mOnSurface = context.getColor(com.android.internal.R.color.materialColorOnSurface);
        mSurface = context.getColor(com.android.internal.R.color.materialColorSurface);
        mSurfaceContainer =
                context.getColor(com.android.internal.R.color.materialColorSurfaceContainer);
        mSurfaceContainerHighest =
                context.getColor(com.android.internal.R.color.materialColorSurfaceContainerHighest);
        mSelection = context.getColor(android.R.color.system_accent1_200);
        mAccent500 = context.getColor(android.R.color.system_accent1_500);
        mPaint.setTextAlign(Paint.Align.CENTER);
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

        final float pad = (mMini ? 8 : 16) * mDensity;
        mScale = Math.min((w - pad * 2) / AREA_WIDTH, (h - pad * 2) / AREA_HEIGHT);
        if (mStyle == PLASMA) {
            drawPlasma(canvas, w, h);
        } else {
            canvas.save();
            canvas.translate((w - AREA_WIDTH * mScale) / 2f, (h - panelHeight() * mScale) / 2f);
            switch (mStyle) {
                case EXPANDABLE:
                    drawExpandable(canvas);
                    break;
                case ONE_UI:
                    drawOneUi(canvas);
                    break;
                case MYUI:
                    drawMyUi(canvas);
                    break;
                case COLOR_OS:
                    drawColorOs(canvas);
                    break;
                case NOTHING_OS:
                    drawNothingOs(canvas);
                    break;
                case MOTOROLA:
                    drawMotorola(canvas);
                    break;
                case HYPER_OS:
                    drawHyperOs(canvas);
                    break;
                default:
                    drawStock(canvas);
                    break;
            }
            canvas.restore();
        }

        if (isSelected()) {
            mPaint.setShader(null);
            mPaint.setStyle(Paint.Style.STROKE);
            mPaint.setStrokeWidth(2.5f * mDensity);
            mPaint.setColor(mSelection);
            mRect.set(0, 0, w, h);
            mRect.inset(1.25f * mDensity, 1.25f * mDensity);
            final float r = mCardRadius - mDensity;
            canvas.drawRoundRect(mRect, r, r, mPaint);
            mPaint.setStyle(Paint.Style.FILL);
        }
    }

    /** The height of the whole panel, which the draw methods lay out from the top. */
    private float panelHeight() {
        switch (mStyle) {
            case EXPANDABLE:
                return 348;
            case ONE_UI:
                return 210;
            case MYUI:
                return 379;
            case COLOR_OS:
                return 220;
            case NOTHING_OS:
                return 378;
            case MOTOROLA:
                return 377;
            case HYPER_OS:
                return 272;
            default:
                return 418;
        }
    }

    /** A wallpaper, which every style but the stock panel is drawn straight on or over. */
    private void drawBackdrop(Canvas canvas, int w, int h) {
        mPaint.setStyle(Paint.Style.FILL);
        // The alpha of the last color drawn would fade the gradients.
        mPaint.setColor(Color.BLACK);
        mPaint.setShader(new LinearGradient(0, 0, w * .4f, h, 0xFF3B2440, 0xFF101527,
                Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, mPaint);
        mPaint.setShader(new RadialGradient(w * .25f, h * .15f, Math.max(w, h) * .8f,
                alpha(mAccent500, .75f), Color.TRANSPARENT, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, mPaint);
        mPaint.setShader(new RadialGradient(w * .85f, h * .9f, Math.max(w, h) * .7f,
                0xCC2E5BD8, Color.TRANSPARENT, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, mPaint);
        mPaint.setShader(null);
    }

    // The stock panel: a card with the ringer, a split slider with a bar for a thumb, and the
    // captions and settings buttons.
    private void drawStock(Canvas canvas) {
        round(canvas, CENTER - 30, 0, 60, 418, 30, mSurface);
        circle(canvas, CENTER, 30, 20, mPrimary);
        glyph(canvas, R.drawable.volume_preview_ringer, CENTER, 30, 24, mOnPrimary);

        // The track leaves room for half of the 4 dp thumb at both ends of the 254 dp slider.
        final float top = 58 + 2;
        final float bottom = top + 250;
        final float thumb = bottom - 250 * LEVEL;
        final float gap = 6 + 2;
        track(canvas, top, thumb - gap, 12, 2, mSurfaceContainerHighest);
        round(canvas, CENTER - 26, thumb - 2, 52, 4, 2, mPrimary);
        track(canvas, thumb + gap, bottom, 2, 12, mPrimary);
        glyph(canvas, R.drawable.ic_music_note, CENTER, thumb + 6 + 20, 20,
                mSurfaceContainerHighest);

        glyph(canvas, R.drawable.ic_volume_odi_captions_disabled, CENTER, 340, 24, mOnSurface);
        glyph(canvas, R.drawable.volume_preview_tuner, CENTER, 388, 24, mPrimary);
    }

    /** One part of the stock slider, with its own corners at the top and at the bottom. */
    private void track(Canvas canvas, float top, float bottom, float topRadius, float bottomRadius,
            int color) {
        final float t = d(topRadius);
        final float b = d(bottomRadius);
        mRect.set(d(CENTER - 20), d(top), d(CENTER + 20), d(bottom));
        mPath.rewind();
        mPath.addRoundRect(mRect, new float[] {t, t, t, t, b, b, b, b}, Path.Direction.CW);
        mPaint.setColor(color);
        canvas.drawPath(mPath, mPaint);
    }

    // Expandable: a pill and round buttons drawn on the wallpaper with no card. The arrow opens a
    // pill per stream.
    private void drawExpandable(Canvas canvas) {
        circle(canvas, CENTER, 24, 20, 0xFFFFFFFF);
        glyph(canvas, R.drawable.volume_preview_ringer, CENTER, 24, 24, 0xFF1B1B1F);
        pill(canvas, 52, 44, 148, 0x99787880, 0xFFFFFFFF);
        edge(canvas, 52, 44, 148, 0x26000000);
        glyph(canvas, R.drawable.ic_music_note, CENTER, 178, 20, 0xFF1B1B1F);
        circle(canvas, CENTER, 228, 20, 0x59000000);
        glyph(canvas, R.drawable.keyboard_arrow_left, CENTER, 228, 40, 0xFFFFFFFF);
        circle(canvas, CENTER, 276, 20, 0x59000000);
        glyph(canvas, R.drawable.ic_volume_odi_captions_disabled, CENTER, 276, 24, 0xFFFFFFFF);
        circle(canvas, CENTER, 324, 20, 0x59000000);
        glyph(canvas, R.drawable.volume_preview_tuner, CENTER, 324, 24, 0xFFFFFFFF);
    }

    // One UI: a single pill with the dots that expand the panel on top of it. Its fill has a round
    // end and is faint at the bottom.
    private void drawOneUi(Canvas canvas) {
        final float height = 210;
        final float left = d(CENTER - 21);
        final float right = d(CENTER + 21);
        final float top = d(height * (1 - LEVEL));
        final float r = d(21);
        round(canvas, CENTER - 21, 0, 42, height, 21, 0x80C9C9CC);
        final int fill = 0xE6FFFFFF;
        mPaint.setColor(Color.BLACK);
        mPaint.setShader(new LinearGradient(0, top, 0, d(height), fill, alpha(fill, .5f),
                Shader.TileMode.CLAMP));
        mRect.set(left, top, right, d(height));
        canvas.drawRoundRect(mRect, r, r, mPaint);
        mPaint.setShader(null);
        edge(canvas, 0, 42, height, mNight ? 0x26000000 : 0x1A000000);
        dots(canvas, 19, 24, 2, 0xFF252525);
        glyph(canvas, R.drawable.ic_music_note, CENTER, height - 21, 24, 0xFF252525);
    }

    // MyUI: a narrow glass column with a thin track that has no thumb, the dots that expand it
    // under a divider, and the captions button on its own below.
    private void drawMyUi(Canvas canvas) {
        final int icon = mNight ? 0xFFFFFFFF : 0xFF1F1F1F;
        round(canvas, CENTER - 31, 0, 62, 323, 31, mNight ? 0xB31E2126 : 0xB3F4F5F8);
        glyph(canvas, R.drawable.ic_volume_up_filled, CENTER, 31, 22, icon);
        pill(canvas, 60, 5, 160, mNight ? 0xFF060708 : 0xFFDADEE4,
                mNight ? 0xFFA8C7FA : 0xFF1A73E8);
        glyph(canvas, R.drawable.ic_music_note, CENTER, 244, 24, icon);
        round(canvas, CENTER - 11, 270, 22, 1, 0, mNight ? 0x33FFFFFF : 0x26000000);
        dots(canvas, 294, 18, 2, icon);
        round(canvas, CENTER - 31, 333, 62, 46, 23, mNight ? 0xF21E2126 : 0xF2F4F5F8);
        glyph(canvas, R.drawable.ic_volume_odi_captions_disabled, CENTER, 356, 22, icon);
    }

    // ColorOS: a tall glass pill with a bright fill that catches the light along its rim, and the
    // button that opens the other streams under it.
    private void drawColorOs(Canvas canvas) {
        final float height = 180;
        final float left = d(CENTER - 23);
        final float right = d(CENTER + 23);
        final float top = d(height * (1 - LEVEL));
        final float r = d(23);
        round(canvas, CENTER - 23, 0, 46, height, 23, 0x4D595959);

        mRect.set(left, 0, right, d(height));
        mPath.rewind();
        mPath.addRoundRect(mRect, r, r, Path.Direction.CW);
        canvas.save();
        canvas.clipPath(mPath);
        canvas.clipRect(left, top, right, d(height));
        mPaint.setColor(0x8CFFFFFF);
        canvas.drawRect(mRect, mPaint);
        mPaint.setColor(Color.BLACK);
        mPaint.setShader(new LinearGradient(left, 0, right, d(height),
                new int[] {0xB3FFFFFF, 0x21FFFFFF, 0x80FFFFFF}, null, Shader.TileMode.CLAMP));
        mPaint.setStyle(Paint.Style.STROKE);
        mPaint.setStrokeWidth(d(2));
        canvas.drawRoundRect(mRect, r, r, mPaint);
        mPaint.setShader(null);
        mPaint.setStyle(Paint.Style.FILL);
        mPaint.setColor(0x99FFFFFF);
        canvas.drawRect(left, top, right, top + d(1), mPaint);
        canvas.restore();
        edge(canvas, 0, 46, height, 0x33FFFFFF);
        glyph(canvas, R.drawable.ic_music_note, CENTER, 156, 24, 0xB3000000);

        round(canvas, CENTER - 23, 186, 46, 34, 17, 0x4D595959);
        dots(canvas, 203, 20, 1.5f, 0xE6FFFFFF);
    }

    // NothingOS: a round ringer button over a card with one slim pill, a line of dots where it is
    // empty, and an arrow that opens the other streams.
    private void drawNothingOs(Canvas canvas) {
        circle(canvas, CENTER, 28, 28, mSurfaceContainer);
        glyph(canvas, R.drawable.ic_notifications, CENTER, 28, 24, mOnSurface);
        round(canvas, CENTER - 28, 64, 56, 314, 28, mSurfaceContainer);

        final float top = 96;
        final float height = 172;
        // A full pill is left at zero, and the level grows from there.
        final float fill = 16 + (height - 16) * LEVEL;
        // SystemUI places the dots in pixels.
        final float px = 1 / mDensity;
        for (float y = 6 * px; y < height - fill; y += 16 * px) {
            circle(canvas, CENTER, top + y, 4 * px, alpha(mOnSurface, .2f));
        }
        round(canvas, CENTER - 8, top + height - fill, 16, fill, 8, mPrimary);
        glyph(canvas, R.drawable.ic_music_note, CENTER, 298, 20, mOnSurface);
        glyph(canvas, R.drawable.keyboard_arrow_left, CENTER, 340, 20, mOnSurface);
    }

    // Motorola: a card with the ringer, a thin track that has no thumb and the more button under a
    // divider, and the captions button below it.
    private void drawMotorola(Canvas canvas) {
        round(canvas, CENTER - 28, 0, 56, 313, 28, mSurfaceContainer);
        glyph(canvas, R.drawable.ic_volume_up_24dp, CENTER, 30, 24, mOnSurface);
        final float fill = 136 * LEVEL;
        round(canvas, CENTER - 3, 62, 6, 136, 3, 0xCC000000);
        round(canvas, CENTER - 3, 62 + 136 - fill, 6, fill, 3, mPrimary);
        glyph(canvas, R.drawable.ic_music_note, CENTER, 226, 20, mOnSurface);
        round(canvas, CENTER - 12, 254, 24, 1, 0, alpha(mOnSurface, .16f));
        dots(canvas, 283, 24, 2, mOnSurface);
        circle(canvas, CENTER, 349, 28, mSurfaceContainer);
        glyph(canvas, R.drawable.ic_volume_odi_captions_disabled, CENTER, 349, 24, mOnSurface);
    }

    // HyperOS: a wide column with the dots that open the other streams in it, over the buttons for
    // silent mode and do not disturb.
    private void drawHyperOs(Canvas canvas) {
        final int grey = mNight ? 0x99343333 : 0x996C7074;
        final float x = CENTER - 29;
        round(canvas, x, 0, 58, 172, 20, grey);
        canvas.save();
        mRect.set(d(x), 0, d(x + 58), d(172));
        mPath.rewind();
        mPath.addRoundRect(mRect, d(20), d(20), Path.Direction.CW);
        canvas.clipPath(mPath);
        mPaint.setColor(Color.WHITE);
        canvas.drawRect(d(x), d(172 * (1 - LEVEL)), d(x + 58), d(172), mPaint);
        canvas.restore();
        dots(canvas, 20, 24, 2, 0x99FFFFFF);
        glyph(canvas, R.drawable.ic_music_note, CENTER, 146, 28, 0xFF3482FF);
        round(canvas, x, 182, 58, 40, 20, grey);
        glyph(canvas, R.drawable.volume_preview_ringer_mute, CENTER, 202, 28, Color.WHITE);
        round(canvas, x, 232, 58, 40, 20, grey);
        glyph(canvas, R.drawable.volume_preview_dnd, CENTER, 252, 28, Color.WHITE);
    }

    // Plasma: thick black liquid flowing inward from the right edge with a glass tube inside.
    private void drawPlasma(Canvas canvas, int w, int h) {
        final float tubeWidth = 42f * mScale;
        final float tubeHeight = 196f * mScale;
        final float gap = 9f * mScale;
        final float pad = 19f * mScale;
        final float depth = gap * 2f + tubeWidth;
        final float flare = Math.min(42f * mScale, (h - tubeHeight - pad * 2f) * 0.5f);
        final float midY = h * 0.5f;
        final float from = midY - tubeHeight * 0.5f - pad;
        final float to = midY + tubeHeight * 0.5f + pad;
        final float round = 0.6f;
        // The corner is a share of the depth at rest, and only opens up to its 36 dp from there.
        final float corner = 0.62f * depth;
        final float across = corner;
        final float along = Math.min(corner, (to - from) * 0.5f);
        final float open = Math.min(flare, depth - across);
        final float slope = 0.5f;
        final float fall = slope * (depth - across - open);
        final float beyond = 4f * mScale;

        // Build contour flowing out from the left edge, then mirror onto the actual right edge.
        mPath.rewind();
        mPath.moveTo(-beyond, from - flare);
        mPath.lineTo(0f, from - flare);
        mPath.cubicTo(0f, from - flare + round * flare,
                open - round * open, from - slope * round * open, open, from);
        mPath.lineTo(depth - across, from + fall);
        mPath.cubicTo(depth - across + round * across, from + fall + slope * round * across,
                depth, from + along - round * along, depth, from + along);
        mPath.lineTo(depth, to - along);
        mPath.cubicTo(depth, to - along + round * along,
                depth - across + round * across, to - fall - slope * round * across,
                depth - across, to - fall);
        mPath.lineTo(open, to);
        mPath.cubicTo(open - round * open, to + slope * round * open,
                0f, to + flare - round * flare, 0f, to + flare);
        mPath.lineTo(-beyond, to + flare);
        mPath.close();

        canvas.save();
        canvas.translate(w, 0f);
        canvas.scale(-1f, 1f);
        mPaint.setShader(null);
        mPaint.setStyle(Paint.Style.FILL);
        mPaint.setColor(Color.BLACK);
        canvas.drawPath(mPath, mPaint);

        // Subtle lit edge clipped to the inside of the liquid contour.
        canvas.save();
        canvas.clipPath(mPath);
        mPaint.setStyle(Paint.Style.STROKE);
        mPaint.setStrokeWidth(Math.max(1f, 1.5f * mScale));
        mPaint.setShader(new LinearGradient(0f, from, 0f, to,
                new int[]{0x73FFFFFF, 0x1AFFFFFF, 0x33FFFFFF},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawPath(mPath, mPaint);
        mPaint.setShader(null);
        mPaint.setStyle(Paint.Style.FILL);
        canvas.restore();
        canvas.restore();

        // Glass tube with dark empty track, white liquid fill, the level and the speaker.
        final float tubeLeft = w - gap - tubeWidth;
        final float tubeTop = midY - tubeHeight * 0.5f;
        final float r = tubeWidth * 0.5f;
        mPaint.setColor(0xFF2E2E2E);
        mRect.set(tubeLeft, tubeTop, tubeLeft + tubeWidth, tubeTop + tubeHeight);
        canvas.drawRoundRect(mRect, r, r, mPaint);

        canvas.save();
        canvas.clipRect(tubeLeft, tubeTop + tubeHeight * (1f - LEVEL),
                tubeLeft + tubeWidth, tubeTop + tubeHeight);
        mPaint.setColor(Color.WHITE);
        canvas.drawRoundRect(mRect, r, r, mPaint);
        canvas.restore();

        canvas.save();
        canvas.translate(tubeLeft + r, tubeTop);
        mPaint.setColor(Color.WHITE);
        mPaint.setTextSize(d(14));
        canvas.drawText(String.valueOf(Math.round(LEVEL * 100)), 0,
                d(21) - (mPaint.ascent() + mPaint.descent()) / 2f, mPaint);
        glyph(canvas, R.drawable.ic_volume_up_filled, 0, 196 - 21, 20, Color.BLACK);
        canvas.restore();
    }

    /** A centered pill with its fill rising from the bottom to the level. */
    private void pill(Canvas canvas, float y, float width, float height, int track, int fill) {
        final float x = CENTER - width / 2;
        round(canvas, x, y, width, height, width / 2, track);
        canvas.save();
        canvas.clipRect(d(x), d(y + height * (1 - LEVEL)), d(x + width), d(y + height));
        round(canvas, x, y, width, height, width / 2, fill);
        canvas.restore();
    }

    /** A 1 dp line just inside the edge of a centered pill. */
    private void edge(Canvas canvas, float y, float width, float height, int color) {
        final float x = CENTER - width / 2;
        final float stroke = Math.max(1f, d(1));
        mPaint.setStyle(Paint.Style.STROKE);
        mPaint.setStrokeWidth(stroke);
        mPaint.setColor(color);
        mRect.set(d(x), d(y), d(x + width), d(y + height));
        mRect.inset(stroke / 2, stroke / 2);
        final float r = mRect.width() / 2;
        canvas.drawRoundRect(mRect, r, r, mPaint);
        mPaint.setStyle(Paint.Style.FILL);
    }

    private void round(Canvas canvas, float x, float y, float width, float height, float radius,
            int color) {
        mPaint.setColor(color);
        mRect.set(d(x), d(y), d(x + width), d(y + height));
        canvas.drawRoundRect(mRect, d(radius), d(radius), mPaint);
    }

    private void circle(Canvas canvas, float cx, float cy, float radius, int color) {
        mPaint.setColor(color);
        canvas.drawCircle(d(cx), d(cy), d(radius), mPaint);
    }

    /** The three dots of a more icon, with the radius they have on its 24 unit grid. */
    private void dots(Canvas canvas, float cy, float size, float radius, int color) {
        for (int i = -1; i <= 1; i++) {
            circle(canvas, CENTER + i * size / 4, cy, radius * size / 24, color);
        }
    }

    private void glyph(Canvas canvas, int icon, float cx, float cy, float size, int color) {
        Drawable drawable = mGlyphs.get(icon);
        if (drawable == null) {
            drawable = getContext().getDrawable(icon).mutate();
            mGlyphs.put(icon, drawable);
        }
        final int side = Math.max(1, Math.round(d(size)));
        drawable.setTint(color);
        drawable.setBounds(0, 0, side, side);
        canvas.save();
        canvas.translate(d(cx) - side / 2f, d(cy) - side / 2f);
        drawable.draw(canvas);
        canvas.restore();
    }

    private static int alpha(int color, float alpha) {
        return Color.argb(Math.round(Color.alpha(color) * alpha), Color.red(color),
                Color.green(color), Color.blue(color));
    }
}
