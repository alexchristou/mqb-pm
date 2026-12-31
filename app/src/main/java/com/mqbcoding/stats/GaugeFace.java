package com.mqbcoding.stats;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.view.ContextThemeWrapper;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.ColorUtils;

import java.util.Locale;

/**
 * A gauge that the app draws itself, for the styles that do not use the pictures of the theme. The car
 * screen, the preview on the phone and the picker all use this one, so they always look the same.
 */
final class GaugeFace extends Drawable {
    static final String PREF_STYLE = "gaugeStyle";
    static final String PREF_COLOUR = "gaugeColour";
    /** The pictures of the theme, as it always was. */
    static final String THEME = "theme";
    static final String ARC = "arc";
    static final String SEGMENTS = "segments";
    static final String NEEDLE = "needle";
    static final String BAR = "bar";
    static final String DIGITAL = "digital";

    /** Everything is measured in the dp of a dial between two others, and scaled from there. */
    private static final float SIZE = 275;
    private static final float MIDDLE = SIZE / 2;
    private static final float START = 135;
    private static final float SWEEP = 270;
    /** The red part of the theme pictures starts here too. */
    private static final float WARNING_FROM = 0.85f;

    private static final int PANEL = 0xD9101013;
    private static final int EDGE = 0x33FFFFFF;
    private static final int TRACK = 0xFF33383E;
    private static final int TRACK_WARNING = 0xFF8E2F25;
    private static final int WARNING = 0xFFFF5A48;
    private static final int QUIET = 0xFFB9C0C6;

    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF mBox = new RectF();
    private String mStyle = ARC;
    private int mAccent = Color.WHITE;
    private float mMin;
    private float mMax = 100;
    private boolean mWarns;
    private boolean mCompass;
    private String mUnit = "";
    private String mLabel = "";
    private Drawable mIcon;
    private String mFormat = "%.1f";
    /** NaN until the car has sent something. */
    private float mValue = Float.NaN;
    /** Where the pointer is, on its way to the value. */
    private float mShown = Float.NaN;
    private float mPeak = Float.NaN;
    private boolean mPeakOn;
    private boolean mPeakText;
    private boolean mNumbersOn;
    private boolean mOutline;
    private ValueAnimator mMove;

    static String style(SharedPreferences stored) {
        String style = stored.getString(PREF_STYLE, THEME);
        switch (style) {
            case ARC:
            case SEGMENTS:
            case NEEDLE:
            case BAR:
            case DIGITAL:
                return style;
            default:
                return THEME;
        }
    }

    /** The chosen colour, or the needle colour of the theme, light enough to be seen on the dark face. */
    static int accent(Context themed, SharedPreferences stored) {
        switch (stored.getString(PREF_COLOUR, THEME)) {
            case "white":
                return Color.WHITE;
            case "red":
                return 0xFFFF5A48;
            case "amber":
                return 0xFFFFB938;
            case "green":
                return 0xFF5BE07D;
            case "blue":
                return 0xFF5AA9FF;
            default:
                TypedArray a = themed.obtainStyledAttributes(new int[]{R.attr.themedNeedleColor});
                int colour = a.getColor(0, Color.WHITE);
                a.recycle();
                return readable(colour);
        }
    }

    static int readable(int colour) {
        float[] hsl = new float[3];
        ColorUtils.colorToHSL(ColorUtils.setAlphaComponent(colour, 255), hsl);
        // A pure green or yellow is fine for a thin needle and glaring as a wide arc.
        hsl[1] = Math.min(hsl[1], 0.8f);
        int solid = ColorUtils.HSLToColor(hsl);
        for (int i = 0; i < 10 && ColorUtils.calculateContrast(solid, 0xFF101013) < 4.5; i++) {
            solid = ColorUtils.blendARGB(solid, Color.WHITE, 0.12f);
        }
        return solid;
    }

    /** A gauge without numbers, for the preview, where the name of the data is in the middle. */
    static GaugeFace outline(Context context, SharedPreferences stored, String style) {
        GaugeFace face = sample(context, stored, style);
        face.mOutline = true;
        return face;
    }

    /** A gauge with a made-up value, for the picker. */
    static GaugeFace sample(Context context, SharedPreferences stored, String style) {
        GaugeFace face = new GaugeFace();
        Context themed = new ContextThemeWrapper(context,
                CarLook.themeStyle(stored.getString("selectedTheme", "VW GTI")));
        face.setLook(style, accent(themed, stored), CarLook.typeface(context, stored.getString("selectedFont", "segments")));
        face.setData(0, 120, false, "°C", "", null, "%.0f");
        face.jump(78);
        return face;
    }

    void setLook(String style, int accent, Typeface typeface) {
        mStyle = style;
        mAccent = accent;
        mText.setTypeface(typeface);
        invalidateSelf();
    }

    void setAccent(int accent) {
        int seen = readable(accent);
        if (seen != mAccent) {
            mAccent = seen;
            invalidateSelf();
        }
    }

    /** Other data: the old value and the old highest value mean nothing any more. */
    void setData(float min, float max, boolean warns, String unit, String label, @Nullable Drawable icon, String format) {
        mMin = min;
        mMax = Math.max(max, min + 0.1f);
        mWarns = warns;
        mCompass = false;
        mUnit = unit;
        mLabel = label;
        mIcon = icon;
        mFormat = format;
        clear();
    }

    /** All the way round, for a direction. */
    void setCompass() {
        mCompass = true;
        invalidateSelf();
    }

    void setUnit(String unit) {
        if (!unit.equals(mUnit)) {
            mUnit = unit;
            invalidateSelf();
        }
    }

    void setOptions(boolean peak, boolean peakText, boolean numbers) {
        mPeakOn = peak;
        mPeakText = peakText;
        mNumbersOn = numbers;
        invalidateSelf();
    }

    void clear() {
        stop();
        mValue = mShown = mPeak = Float.NaN;
        invalidateSelf();
    }

    float value() {
        return mValue;
    }

    /** Moves to a value. The number is right at once, only the pointer takes its time. */
    void show(float value, long millis) {
        if (Float.isNaN(value) || Float.isInfinite(value) || value == mValue) {
            return;
        }
        mValue = value;
        mPeak = Float.isNaN(mPeak) ? value : Math.max(mPeak, value);
        moveTo(value, millis);
    }

    /** The movement when the page opens for the first time. It is not a value. */
    void sweepTo(float part, long millis) {
        moveTo(mMin + part * (mMax - mMin), millis);
    }

    /** Ends the sweep: at the value if one has come by now, and otherwise with no pointer at all. */
    void endSweep(long millis) {
        if (!Float.isNaN(mValue)) {
            moveTo(mValue, millis);
            return;
        }
        moveTo(origin(), millis);
        if (mMove == null) {
            mShown = Float.NaN;
            return;
        }
        mMove.addUpdateListener(a -> {
            if (a.getAnimatedFraction() >= 1) {
                mShown = Float.NaN;
            }
        });
    }

    boolean hasPointer() {
        return !Float.isNaN(mShown);
    }

    private void jump(float value) {
        mValue = mShown = value;
    }

    private void moveTo(float target, long millis) {
        stop();
        float from = Float.isNaN(mShown) ? origin() : mShown;
        // The short way round, through north.
        float to = target;
        if (mCompass && Math.abs(to - from) > 180) {
            from += to > from ? 360 : -360;
        }
        if (millis <= 0) {
            mShown = target;
            invalidateSelf();
            return;
        }
        mMove = ValueAnimator.ofFloat(from, to);
        mMove.setDuration(millis);
        mMove.setInterpolator(new DecelerateInterpolator(1.6f));
        mMove.addUpdateListener(a -> {
            mShown = (float) a.getAnimatedValue();
            invalidateSelf();
        });
        mMove.start();
    }

    private void stop() {
        if (mMove != null) {
            mMove.cancel();
            mMove = null;
        }
    }

    /** Values on both sides of 0 are drawn from 0, the others from the start. */
    private float origin() {
        return mMin < 0 && mMax > 0 ? 0 : mMin;
    }

    private float part(float value) {
        return Math.max(0, Math.min(1, (value - mMin) / (mMax - mMin)));
    }

    private boolean isPanel() {
        return mStyle.equals(BAR) || mStyle.equals(DIGITAL);
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        float scale = Math.min(getBounds().width(), getBounds().height()) / SIZE;
        canvas.save();
        canvas.translate(getBounds().exactCenterX() - MIDDLE * scale, getBounds().exactCenterY() - MIDDLE * scale);
        canvas.scale(scale, scale);
        if (isPanel()) {
            drawPanel(canvas);
        } else {
            drawDial(canvas);
        }
        canvas.restore();
    }

    private void drawDial(Canvas canvas) {
        fill(PANEL);
        canvas.drawCircle(MIDDLE, MIDDLE, 129, mPaint);
        line(EDGE, 1);
        canvas.drawCircle(MIDDLE, MIDDLE, 129, mPaint);

        if (mCompass) {
            drawCompass(canvas);
        } else if (mStyle.equals(SEGMENTS)) {
            drawSegments(canvas);
        } else if (mStyle.equals(NEEDLE)) {
            drawNeedle(canvas);
        } else {
            drawArc(canvas);
        }
        if (mPeakOn && !mCompass && !Float.isNaN(mPeak)) {
            line(Color.WHITE, 3);
            ray(canvas, START + SWEEP * part(mPeak), 100, 124);
        }
        if (mOutline) {
            return;
        }
        if (!mCompass) {
            if (mNumbersOn || mStyle.equals(NEEDLE)) {
                drawNumbers(canvas);
            } else {
                write(canvas, plain(mMin), MIDDLE - 50, 232, 16, QUIET, Paint.Align.CENTER, 60);
                write(canvas, plain(mMax), MIDDLE + 50, 232, 16, QUIET, Paint.Align.CENTER, 60);
            }
        }
        write(canvas, number(), MIDDLE, 146, 52, numberColour(), Paint.Align.CENTER, 128);
        write(canvas, unit(), MIDDLE, 172, 20, QUIET, Paint.Align.CENTER, 100);
        drawSign(canvas, MIDDLE, 197, Paint.Align.CENTER);
        writePeak(canvas, 251);
    }

    private void drawArc(Canvas canvas) {
        mBox.set(MIDDLE - 112, MIDDLE - 112, MIDDLE + 112, MIDDLE + 112);
        line(TRACK, 13);
        mPaint.setStrokeCap(Paint.Cap.ROUND);
        canvas.drawArc(mBox, START, SWEEP, false, mPaint);
        if (mWarns) {
            mPaint.setColor(TRACK_WARNING);
            canvas.drawArc(mBox, START + SWEEP * WARNING_FROM, SWEEP * (1 - WARNING_FROM), false, mPaint);
        }
        if (!Float.isNaN(mShown)) {
            float from = part(origin());
            float to = part(mShown);
            mPaint.setColor(pointerColour());
            // Never nothing at all, so that a value of 0 is still seen on the scale.
            canvas.drawArc(mBox, START + SWEEP * Math.min(from, to), Math.max(0.5f, SWEEP * Math.abs(to - from)), false, mPaint);
        }
        mPaint.setStrokeCap(Paint.Cap.BUTT);
    }

    private void drawSegments(Canvas canvas) {
        int count = 45;
        float from = part(origin());
        float to = Float.isNaN(mShown) ? from : part(mShown);
        for (int i = 0; i < count; i++) {
            float at = i / (count - 1f);
            boolean lit = !Float.isNaN(mShown) && at >= Math.min(from, to) - 0.011f && at <= Math.max(from, to) + 0.011f;
            boolean red = mWarns && at >= WARNING_FROM;
            line(lit ? red ? WARNING : mAccent : red ? TRACK_WARNING : TRACK, 6);
            ray(canvas, START + SWEEP * at, lit ? 98 : 102, 120);
        }
    }

    private void drawNeedle(Canvas canvas) {
        float step = step();
        int small = 5;
        for (int i = 0; mMin + i * step / small <= mMax + step / 100; i++) {
            float at = part(mMin + i * step / small);
            boolean big = i % small == 0;
            line(mWarns && at >= WARNING_FROM ? WARNING : big ? Color.WHITE : 0xFF7C848B, big ? 3 : 1.5f);
            ray(canvas, START + SWEEP * at, big ? 111 : 116, 123);
        }
        if (!Float.isNaN(mShown)) {
            line(pointerColour(), 8);
            mPaint.setStrokeCap(Paint.Cap.ROUND);
            ray(canvas, START + SWEEP * part(mShown), 103, 124);
            mPaint.setStrokeCap(Paint.Cap.BUTT);
        }
    }

    private void drawCompass(Canvas canvas) {
        for (int degrees = 0; degrees < 360; degrees += 15) {
            boolean big = degrees % 90 == 0;
            if (!big) {
                line(degrees % 45 == 0 ? Color.WHITE : 0xFF7C848B, 2);
                ray(canvas, degrees - 90, 112, 121);
            }
        }
        if (!mOutline) {
            String[] names = {"N", "E", "S", "W"};
            for (int i = 0; i < 4; i++) {
                double angle = Math.toRadians(i * 90 - 90);
                write(canvas, names[i], MIDDLE + 112 * (float) Math.cos(angle), MIDDLE + 112 * (float) Math.sin(angle) + 7,
                        20, i == 0 ? Color.WHITE : QUIET, Paint.Align.CENTER, 30);
            }
        }
        if (!Float.isNaN(mShown)) {
            line(mAccent, 7);
            mPaint.setStrokeCap(Paint.Cap.ROUND);
            ray(canvas, mShown - 90, 76, 97);
            mPaint.setStrokeCap(Paint.Cap.BUTT);
        }
    }

    private void drawNumbers(Canvas canvas) {
        float step = step();
        float radius = mStyle.equals(NEEDLE) ? 87 : 88;
        for (int i = 0; mMin + i * step <= mMax + step / 100; i++) {
            float value = mMin + i * step;
            double angle = Math.toRadians(START + SWEEP * part(value));
            write(canvas, plain(value), MIDDLE + radius * (float) Math.cos(angle),
                    MIDDLE + radius * (float) Math.sin(angle) + 5, 15, QUIET, Paint.Align.CENTER, 34);
        }
    }

    /** A round distance between numbers that leaves no more than ten of them. */
    private float step() {
        float range = mMax - mMin;
        float power = (float) Math.pow(10, Math.floor(Math.log10(range)) - 1);
        for (int factor : new int[]{1, 2, 5, 10, 20, 50, 100}) {
            if (range / (factor * power) <= 9.01f) {
                return factor * power;
            }
        }
        return range;
    }

    /**
     * Low enough to leave the corners free, because the small values are between the dials there.
     */
    private void drawPanel(Canvas canvas) {
        mBox.set(9, 67, SIZE - 9, 207);
        fill(PANEL);
        canvas.drawRoundRect(mBox, 20, 20, mPaint);
        line(EDGE, 1);
        canvas.drawRoundRect(mBox, 20, 20, mPaint);
        boolean bar = mStyle.equals(BAR);
        if (bar) {
            drawBar(canvas);
        }
        if (mOutline) {
            return;
        }
        if (bar) {
            drawSign(canvas, 27, 91, Paint.Align.LEFT);
            write(canvas, unit(), SIZE - 27, 98, 20, QUIET, Paint.Align.RIGHT, 110);
            write(canvas, number(), MIDDLE, 154, 58, numberColour(), Paint.Align.CENTER, 220);
            write(canvas, plain(mMin), 27, 199, 15, QUIET, Paint.Align.LEFT, 70);
            write(canvas, plain(mMax), SIZE - 27, 199, 15, QUIET, Paint.Align.RIGHT, 70);
            writePeak(canvas, 200);
        } else {
            writePeak(canvas, 84);
            write(canvas, number(), MIDDLE, 153, 80, numberColour(), Paint.Align.CENTER, 226);
            boolean sign = mIcon != null || !mLabel.isEmpty();
            float middle = MIDDLE;
            if (sign && !mUnit.isEmpty()) {
                drawSign(canvas, middle - 8, 183, Paint.Align.RIGHT);
                write(canvas, unit(), middle + 8, 190, 22, QUIET, Paint.Align.LEFT, 100);
            } else if (sign) {
                drawSign(canvas, middle, 183, Paint.Align.CENTER);
            } else {
                write(canvas, unit(), middle, 190, 22, QUIET, Paint.Align.CENTER, 200);
            }
        }
    }

    private void drawBar(Canvas canvas) {
        float left = 27;
        float width = SIZE - 2 * left;
        float top = 168;
        float bottom = 180;
        fill(TRACK);
        canvas.drawRoundRect(left, top, left + width, bottom, 6, 6, mPaint);
        if (mWarns) {
            fill(TRACK_WARNING);
            canvas.save();
            canvas.clipRect(left + width * WARNING_FROM, top, left + width, bottom);
            canvas.drawRoundRect(left, top, left + width, bottom, 6, 6, mPaint);
            canvas.restore();
        }
        if (!Float.isNaN(mShown)) {
            float a = left + width * part(origin());
            float b = left + width * part(mShown);
            // The end keeps its round shape near 0.
            float from = Math.max(left, Math.min(a, b) - (Math.abs(b - a) < 12 ? 6 : 0));
            fill(pointerColour());
            canvas.drawRoundRect(from, top, Math.min(left + width, Math.max(from + 12, Math.max(a, b))), bottom, 6, 6, mPaint);
        }
        if (mPeakOn && !Float.isNaN(mPeak)) {
            float at = left + width * part(mPeak);
            line(Color.WHITE, 3);
            canvas.drawLine(at, top - 5, at, bottom + 5, mPaint);
        }
    }

    /** The picture or the short name of the data. The tyres have both, with the name on the picture. */
    private void drawSign(Canvas canvas, float x, float y, Paint.Align align) {
        if (mIcon == null) {
            write(canvas, mLabel, x, y + 7, 20, Color.WHITE, align, 110);
            return;
        }
        float size = 34;
        float left = align == Paint.Align.LEFT ? x : align == Paint.Align.RIGHT ? x - size : x - size / 2;
        mIcon.setBounds(Math.round(left), Math.round(y - size / 2), Math.round(left + size), Math.round(y + size / 2));
        mIcon.setTint(Color.WHITE);
        mIcon.draw(canvas);
        write(canvas, mLabel, left + size / 2, y + 5, 15, Color.WHITE, Paint.Align.CENTER, 40);
    }

    private void writePeak(Canvas canvas, float baseline) {
        if (mPeakText && !Float.isNaN(mPeak)) {
            write(canvas, "max " + format(mPeak), MIDDLE, baseline, 16, Color.WHITE, Paint.Align.CENTER, 100);
        }
    }

    /** A direction has its name there. */
    private String unit() {
        if (!mCompass || Float.isNaN(mValue)) {
            return mUnit;
        }
        return new String[]{"N", "NE", "E", "SE", "S", "SW", "W", "NW"}[Math.floorMod(Math.round(mValue / 45), 8)];
    }

    private String number() {
        return Float.isNaN(mValue) ? "-" : format(mValue);
    }

    /** Without "-0". */
    private String format(float value) {
        return String.format(Locale.US, mFormat, value).replaceFirst("^-(0(\\.0+)?)$", "$1");
    }

    private static String plain(float value) {
        return value == Math.rint(value) ? String.format(Locale.US, "%.0f", value) : String.format(Locale.US, "%.1f", value);
    }

    private boolean isHigh(float value) {
        return mWarns && !Float.isNaN(value) && part(value) >= WARNING_FROM;
    }

    private int pointerColour() {
        return isHigh(mShown) ? WARNING : mAccent;
    }

    private int numberColour() {
        return isHigh(mValue) ? WARNING : Color.WHITE;
    }

    private void ray(Canvas canvas, float degrees, float from, float to) {
        double angle = Math.toRadians(degrees);
        float x = (float) Math.cos(angle);
        float y = (float) Math.sin(angle);
        canvas.drawLine(MIDDLE + from * x, MIDDLE + from * y, MIDDLE + to * x, MIDDLE + to * y, mPaint);
    }

    /** Smaller when it would not fit. */
    private void write(Canvas canvas, String text, float x, float baseline, float size, int colour, Paint.Align align, float room) {
        if (text.isEmpty()) {
            return;
        }
        mText.setTextSize(size);
        mText.setTextAlign(align);
        mText.setColor(colour);
        float wide = mText.measureText(text);
        if (wide > room) {
            mText.setTextSize(size * room / wide);
        }
        canvas.drawText(text, x, baseline, mText);
    }

    private void fill(int colour) {
        mPaint.setStyle(Paint.Style.FILL);
        mPaint.setColor(colour);
    }

    private void line(int colour, float width) {
        mPaint.setStyle(Paint.Style.STROKE);
        mPaint.setStrokeWidth(width);
        mPaint.setColor(colour);
    }

    @Override
    public void setAlpha(int alpha) {
        // The views around it fade.
    }

    @Override
    public void setColorFilter(@Nullable ColorFilter filter) {
        // Not used.
    }

    @Override
    @SuppressWarnings("deprecation")
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
