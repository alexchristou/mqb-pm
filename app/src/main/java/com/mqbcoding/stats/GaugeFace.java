package com.mqbcoding.stats;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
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
    /** Where the scale starts and how far it goes. A stopwatch goes all the way round from the top. */
    private float mStart = 135;
    private float mSweep = 270;
    private boolean mRound;
    /** The red part of the theme pictures starts here too. */
    private static final float WARNING_FROM = 0.85f;

    /** The colours of everything but the pointer, for the dark and for the light. */
    private static final class Shades {
        final int panel, edge, track, trackWarning, warning, quiet, text, tick;

        Shades(int panel, int edge, int track, int trackWarning, int warning, int quiet, int text, int tick) {
            this.panel = panel;
            this.edge = edge;
            this.track = track;
            this.trackWarning = trackWarning;
            this.warning = warning;
            this.quiet = quiet;
            this.text = text;
            this.tick = tick;
        }
    }

    private static final Shades NIGHT = new Shades(0xD9101013, 0x33FFFFFF, 0xFF33383E, 0xFF8E2F25,
            0xFFFF5A48, 0xFFB9C0C6, Color.WHITE, 0xFF7C848B);
    private static final Shades DAY = new Shades(0xF2FFFFFF, 0x26000000, 0xFFCCD3D8, 0xFFEBA79F,
            0xFFC92A1A, 0xFF465057, 0xFF14181B, 0xFF77828A);

    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF mBox = new RectF();
    private Shades mShades = NIGHT;
    private String mStyle = ARC;
    private BrandDial mBrand;
    /** The numbers round a dial in the manner of another make. */
    private final Paint mFigures = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Shader mFaceShade;
    private Shader mRimShade;
    /** On the 3D page the pointer is the engine speed and the number is the speed. */
    private String mOwnNumber;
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
    private boolean mDay;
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
                return BrandDial.of(style) != null ? style : THEME;
        }
    }

    /** The chosen colour, or the needle colour of the theme, made to be seen on the face. */
    static int accent(Context themed, SharedPreferences stored, boolean day) {
        BrandDial brand = BrandDial.of(style(stored));
        if (brand != null) {
            return readable((day ? brand.day : brand.night).pointer, day);
        }
        switch (stored.getString(PREF_COLOUR, THEME)) {
            case "white":
                return day ? DAY.text : Color.WHITE;
            case "red":
                return day ? 0xFFC92A1A : 0xFFFF5A48;
            case "amber":
                return day ? 0xFFB06A00 : 0xFFFFB938;
            case "green":
                return day ? 0xFF16803B : 0xFF5BE07D;
            case "blue":
                return day ? 0xFF1466C4 : 0xFF5AA9FF;
            default:
                TypedArray a = themed.obtainStyledAttributes(new int[]{R.attr.themedNeedleColor});
                int colour = a.getColor(0, Color.WHITE);
                a.recycle();
                return readable(colour, day);
        }
    }

    static int readable(int colour, boolean day) {
        float[] hsl = new float[3];
        ColorUtils.colorToHSL(ColorUtils.setAlphaComponent(colour, 255), hsl);
        // A pure green or yellow is fine for a thin needle and glaring as a wide arc.
        hsl[1] = Math.min(hsl[1], 0.8f);
        int solid = ColorUtils.HSLToColor(hsl);
        int face = (day ? DAY : NIGHT).panel | 0xFF000000;
        for (int i = 0; i < 20 && ColorUtils.calculateContrast(solid, face) < (day ? 3.5 : 4.5); i++) {
            solid = ColorUtils.blendARGB(solid, day ? Color.BLACK : Color.WHITE, 0.12f);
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
        boolean day = CarLook.isDay(context);
        face.setDay(day);
        face.setLook(style, accent(themed, stored, day), CarLook.typeface(context, stored.getString("selectedFont", "segments")));
        face.setData(0, 120, false, "°C", "", null, "%.0f");
        face.jump(78);
        return face;
    }

    void setLook(String style, int accent, Typeface typeface) {
        mStyle = style;
        mAccent = accent;
        mBrand = BrandDial.of(style);
        chooseShades();
        mText.setTypeface(typeface);
        invalidateSelf();
    }

    /** Seconds, all the way round. */
    void setRound() {
        mRound = true;
        mStart = 270;
        mSweep = 360;
        setData(0, 60, false, "", "", null, "%02.0f");
        jump(0);
    }

    /** The number and what is below it, when they are not the value itself. */
    void setTexts(String number, String unit) {
        mOwnNumber = number;
        mUnit = unit;
        invalidateSelf();
    }

    void setDay(boolean day) {
        mDay = day;
        chooseShades();
        invalidateSelf();
    }

    private void chooseShades() {
        mShades = mDay ? DAY : NIGHT;
        if (mBrand == null) {
            return;
        }
        BrandDial.Colours own = mDay ? mBrand.day : mBrand.night;
        mShades = new Shades(own.edge, mShades.edge, own.tick, own.red, own.red, own.ink, own.ink, own.tick);
        mAccent = own.pointer;
        mFaceShade = new RadialGradient(MIDDLE, MIDDLE, 127, own.middle, own.edge, Shader.TileMode.CLAMP);
        mRimShade = new LinearGradient(0, 10, 0, SIZE - 10, new int[]{0xFFF4F6F7, 0xFF7F878D, 0xFFD9DDE0, 0xFF5F676D},
                new float[]{0, 0.42f, 0.6f, 1}, Shader.TileMode.CLAMP);
        mFigures.setTypeface(Typeface.create(mBrand.bold ? "sans-serif-condensed" : "sans-serif",
                mBrand.bold ? mBrand.italic ? Typeface.BOLD_ITALIC : Typeface.BOLD : mBrand.italic ? Typeface.ITALIC : Typeface.NORMAL));
    }

    /** With a null number the value itself is shown, as on the gauges page. */
    void setNumber(@Nullable String number, String label) {
        if (!java.util.Objects.equals(number, mOwnNumber) || !label.equals(mLabel)) {
            mOwnNumber = number;
            mLabel = label;
            invalidateSelf();
        }
    }

    void setAccent(int accent) {
        if (mBrand != null) {
            return;
        }
        int seen = readable(accent, mDay);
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

    float peak() {
        return mPeak;
    }

    /** The highest value from before the page was made again. */
    void setPeak(float peak) {
        mPeak = peak;
        invalidateSelf();
    }

    String label() {
        return mLabel;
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

    void jump(float value) {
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
        if (mStyle.equals(THEME)) {
            writeTheme(canvas);
        } else if (mBrand != null) {
            drawBrand(canvas);
        } else if (isPanel()) {
            drawPanel(canvas);
        } else {
            drawDial(canvas);
        }
        canvas.restore();
    }

    private void drawDial(Canvas canvas) {
        fill(mShades.panel);
        canvas.drawCircle(MIDDLE, MIDDLE, 129, mPaint);
        line(mShades.edge, 1);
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
            line(mShades.text, 3);
            ray(canvas, mStart + mSweep * part(mPeak), 100, 124);
        }
        if (mOutline) {
            return;
        }
        if (!mCompass) {
            if (mNumbersOn || mRound || mStyle.equals(NEEDLE)) {
                drawNumbers(canvas);
            } else {
                write(canvas, plain(mMin), MIDDLE - 50, 232, 16, mShades.quiet, Paint.Align.CENTER, 60);
                write(canvas, plain(mMax), MIDDLE + 50, 232, 16, mShades.quiet, Paint.Align.CENTER, 60);
            }
        }
        write(canvas, number(), MIDDLE, 146, 52, numberColour(), Paint.Align.CENTER, 128);
        write(canvas, unit(), MIDDLE, 172, 20, mShades.quiet, Paint.Align.CENTER, 100);
        drawSign(canvas, MIDDLE, 197, Paint.Align.CENTER);
        writePeak(canvas, 251);
    }

    /** Only the texts, where SpeedView has them, for a dial with the pictures of the theme. */
    private void writeTheme(Canvas canvas) {
        write(canvas, number(), MIDDLE, 134, 36, Color.WHITE, Paint.Align.CENTER, 120);
        write(canvas, unit(), MIDDLE, 161, 20, Color.WHITE, Paint.Align.CENTER, 100);
        write(canvas, mLabel, MIDDLE, 196, 28, Color.WHITE, Paint.Align.CENTER, 60);
    }

    private void drawBrand(Canvas canvas) {
        BrandDial.Colours own = mDay ? mBrand.day : mBrand.night;
        float rim = mBrand.rim;
        fill(Color.BLACK);
        mPaint.setShader(mFaceShade);
        canvas.drawCircle(MIDDLE, MIDDLE, 128, mPaint);
        mPaint.setShader(null);
        line(own.ring, rim);
        if (mBrand.chrome) {
            mPaint.setShader(mRimShade);
        }
        canvas.drawCircle(MIDDLE, MIDDLE, 129 - rim / 2, mPaint);
        mPaint.setShader(null);
        if (mBrand.chrome) {
            line(0x66000000, 1);
            canvas.drawCircle(MIDDLE, MIDDLE, 129 - rim, mPaint);
        }
        if (mCompass) {
            drawCompass(canvas);
            if (!mOutline) {
                write(canvas, number(), MIDDLE, 146, 44, own.ink, Paint.Align.CENTER, 110);
                write(canvas, unit(), MIDDLE, 172, 20, own.ink, Paint.Align.CENTER, 100);
            }
            return;
        }
        float out = 125 - rim;
        switch (mBrand.pointer) {
            case SEGMENTS:
                drawBlocks(canvas, own, out);
                break;
            case ARC:
                drawSweep(canvas, own, out);
                break;
            default:
                drawTicks(canvas, own, out);
        }
        if (mPeakOn && !Float.isNaN(mPeak)) {
            line(own.ink, 3);
            ray(canvas, mStart + mSweep * part(mPeak), out - 20, out);
        }
        if (!mOutline) {
            drawFigures(canvas, own, out - 31);
        }
        if (mBrand.pointer == BrandDial.Pointer.NEEDLE && !Float.isNaN(mShown)) {
            drawHand(canvas, own, out - 3);
        }
        drawHub(canvas, own);
        if (mOutline) {
            return;
        }
        write(canvas, number(), MIDDLE, 143, 42, isHigh(mValue) && mOwnNumber == null ? readable(own.red, mDay) : own.hubText,
                Paint.Align.CENTER, 92);
        write(canvas, unit(), MIDDLE, 162, 16, own.hubQuiet, Paint.Align.CENTER, 70);
        if (mOwnNumber != null) {
            write(canvas, mLabel, MIDDLE, 225, 32, own.ink, Paint.Align.CENTER, 50);
        } else {
            drawSign(canvas, MIDDLE, 213, Paint.Align.CENTER);
            writePeak(canvas, 244);
        }
    }

    /** Lines with a red part at the end. */
    private void drawTicks(Canvas canvas, BrandDial.Colours own, float out) {
        float step = step();
        int small = 5;
        for (int i = 0; mMin + i * step / small <= mMax + step / 100; i++) {
            float at = part(mMin + i * step / small);
            boolean big = i % small == 0;
            line(mWarns && at >= WARNING_FROM ? own.red : big ? own.ink : own.tick, big ? mBrand.bold ? 4 : 3 : 1.5f);
            ray(canvas, mStart + mSweep * at, big ? out - 14 : out - 8, out);
        }
        if (mWarns) {
            mBox.set(MIDDLE - out + 2, MIDDLE - out + 2, MIDDLE + out - 2, MIDDLE + out - 2);
            line(own.red, 4);
            canvas.drawArc(mBox, mStart + mSweep * WARNING_FROM, mSweep * (1 - WARNING_FROM), false, mPaint);
        }
    }

    /** Leaning blocks that light up. */
    private void drawBlocks(Canvas canvas, BrandDial.Colours own, float out) {
        int count = 27;
        float from = part(origin());
        float to = Float.isNaN(mShown) ? from : part(mShown);
        for (int i = 0; i < count; i++) {
            float at = i / (count - 1f);
            boolean lit = !Float.isNaN(mShown) && at >= Math.min(from, to) - 0.019f && at <= Math.max(from, to) + 0.019f;
            boolean red = mWarns && at >= WARNING_FROM;
            fill(lit ? red ? own.red : own.pointer : red ? ColorUtils.setAlphaComponent(own.red, 90) : own.tick);
            float angle = mStart + mSweep * at;
            Path block = new Path();
            corner(block, angle - 3.6f, out, true);
            corner(block, angle + 3.6f, out, false);
            corner(block, angle + 1.6f, out - 17, false);
            corner(block, angle - 5.6f, out - 17, false);
            block.close();
            canvas.drawPath(block, mPaint);
        }
    }

    private static void corner(Path path, float degrees, float radius, boolean first) {
        float x = MIDDLE + radius * (float) Math.cos(Math.toRadians(degrees));
        float y = MIDDLE + radius * (float) Math.sin(Math.toRadians(degrees));
        if (first) {
            path.moveTo(x, y);
        } else {
            path.lineTo(x, y);
        }
    }

    /** A thin band with a bright line at its end. */
    private void drawSweep(Canvas canvas, BrandDial.Colours own, float out) {
        float middle = out - 7;
        mBox.set(MIDDLE - middle, MIDDLE - middle, MIDDLE + middle, MIDDLE + middle);
        line(own.tick, 5);
        canvas.drawArc(mBox, mStart, mSweep, false, mPaint);
        if (mWarns) {
            mPaint.setColor(own.red);
            canvas.drawArc(mBox, mStart + mSweep * WARNING_FROM, mSweep * (1 - WARNING_FROM), false, mPaint);
        }
        if (Float.isNaN(mShown)) {
            return;
        }
        float from = part(origin());
        float to = part(mShown);
        line(isHigh(mShown) ? own.red : own.pointer, 14);
        canvas.drawArc(mBox, mStart + mSweep * Math.min(from, to), Math.max(0.5f, mSweep * Math.abs(to - from)), false, mPaint);
        line(own.ink, 4);
        ray(canvas, mStart + mSweep * to, out - 24, out);
    }

    private void drawFigures(Canvas canvas, BrandDial.Colours own, float radius) {
        float step = step();
        mFigures.setTextAlign(Paint.Align.CENTER);
        // All the way round, the first and the last number are in the same place.
        for (int i = mRound ? 1 : 0; mMin + i * step <= mMax + step / 100; i++) {
            String text = plain(mMin + i * step);
            float at = part(mMin + i * step);
            double angle = Math.toRadians(mStart + mSweep * at);
            mFigures.setTextSize(text.length() > 2 ? 16 : 21);
            mFigures.setColor(mWarns && at >= WARNING_FROM ? own.red : own.ink);
            canvas.drawText(text, MIDDLE + radius * (float) Math.cos(angle),
                    MIDDLE + radius * (float) Math.sin(angle) + mFigures.getTextSize() * 0.36f, mFigures);
        }
    }

    /** Wide at the hub and pointed at the scale. */
    private void drawHand(Canvas canvas, BrandDial.Colours own, float tip) {
        canvas.save();
        canvas.rotate(mStart + mSweep * part(mShown), MIDDLE, MIDDLE);
        float half = mBrand.bold ? 5 : 3.2f;
        Path hand = new Path();
        hand.moveTo(MIDDLE + 40, MIDDLE - half);
        hand.lineTo(MIDDLE + tip, MIDDLE - 1);
        hand.lineTo(MIDDLE + tip, MIDDLE + 1);
        hand.lineTo(MIDDLE + 40, MIDDLE + half);
        hand.close();
        // A dark edge, so that it is seen when it is over a number.
        line(ColorUtils.setAlphaComponent(own.edge, 200), 3);
        canvas.drawPath(hand, mPaint);
        fill(own.pointer);
        canvas.drawPath(hand, mPaint);
        canvas.restore();
    }

    private void drawHub(Canvas canvas, BrandDial.Colours own) {
        float radius = 54;
        fill(own.hub);
        if (mBrand.hub == BrandDial.Hub.HEXAGON) {
            Path six = new Path();
            for (int i = 0; i < 6; i++) {
                corner(six, i * 60, radius + 6, i == 0);
            }
            six.close();
            canvas.drawPath(six, mPaint);
            line(own.ring, 3);
            canvas.drawPath(six, mPaint);
            return;
        }
        canvas.drawCircle(MIDDLE, MIDDLE, radius, mPaint);
        if (mBrand.hub == BrandDial.Hub.ROUND) {
            line(own.ring, 3);
            if (mBrand.rim > 8) {
                mPaint.setShader(mRimShade);
            }
            canvas.drawCircle(MIDDLE, MIDDLE, radius, mPaint);
            mPaint.setShader(null);
        }
    }

    private void drawArc(Canvas canvas) {
        mBox.set(MIDDLE - 112, MIDDLE - 112, MIDDLE + 112, MIDDLE + 112);
        line(mShades.track, 13);
        mPaint.setStrokeCap(Paint.Cap.ROUND);
        canvas.drawArc(mBox, mStart, mSweep, false, mPaint);
        if (mWarns) {
            mPaint.setColor(mShades.trackWarning);
            canvas.drawArc(mBox, mStart + mSweep * WARNING_FROM, mSweep * (1 - WARNING_FROM), false, mPaint);
        }
        if (!Float.isNaN(mShown)) {
            float from = part(origin());
            float to = part(mShown);
            mPaint.setColor(pointerColour());
            // Never nothing at all, so that a value of 0 is still seen on the scale.
            canvas.drawArc(mBox, mStart + mSweep * Math.min(from, to), Math.max(0.5f, mSweep * Math.abs(to - from)), false, mPaint);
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
            line(lit ? red ? mShades.warning : mAccent : red ? mShades.trackWarning : mShades.track, 6);
            ray(canvas, mStart + mSweep * at, lit ? 98 : 102, 120);
        }
    }

    private void drawNeedle(Canvas canvas) {
        float step = step();
        int small = 5;
        for (int i = 0; mMin + i * step / small <= mMax + step / 100; i++) {
            float at = part(mMin + i * step / small);
            boolean big = i % small == 0;
            line(mWarns && at >= WARNING_FROM ? mShades.warning : big ? mShades.text : mShades.tick, big ? 3 : 1.5f);
            ray(canvas, mStart + mSweep * at, big ? 111 : 116, 123);
        }
        if (!Float.isNaN(mShown)) {
            line(pointerColour(), 8);
            mPaint.setStrokeCap(Paint.Cap.ROUND);
            ray(canvas, mStart + mSweep * part(mShown), 103, 124);
            mPaint.setStrokeCap(Paint.Cap.BUTT);
        }
    }

    private void drawCompass(Canvas canvas) {
        for (int degrees = 0; degrees < 360; degrees += 15) {
            boolean big = degrees % 90 == 0;
            if (!big) {
                line(degrees % 45 == 0 ? mShades.text : mShades.tick, 2);
                ray(canvas, degrees - 90, 112, 121);
            }
        }
        if (!mOutline) {
            String[] names = {"N", "E", "S", "W"};
            for (int i = 0; i < 4; i++) {
                double angle = Math.toRadians(i * 90 - 90);
                write(canvas, names[i], MIDDLE + 112 * (float) Math.cos(angle), MIDDLE + 112 * (float) Math.sin(angle) + 7,
                        20, i == 0 ? mShades.text : mShades.quiet, Paint.Align.CENTER, 30);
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
        for (int i = mRound ? 1 : 0; mMin + i * step <= mMax + step / 100; i++) {
            float value = mMin + i * step;
            double angle = Math.toRadians(mStart + mSweep * part(value));
            write(canvas, plain(value), MIDDLE + radius * (float) Math.cos(angle),
                    MIDDLE + radius * (float) Math.sin(angle) + 5, 15, mShades.quiet, Paint.Align.CENTER, 34);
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
        fill(mShades.panel);
        canvas.drawRoundRect(mBox, 20, 20, mPaint);
        line(mShades.edge, 1);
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
            write(canvas, unit(), SIZE - 27, 98, 20, mShades.quiet, Paint.Align.RIGHT, 110);
            write(canvas, number(), MIDDLE, 154, 58, numberColour(), Paint.Align.CENTER, 220);
            write(canvas, plain(mMin), 27, 199, 15, mShades.quiet, Paint.Align.LEFT, 70);
            write(canvas, plain(mMax), SIZE - 27, 199, 15, mShades.quiet, Paint.Align.RIGHT, 70);
            writePeak(canvas, 200);
        } else {
            writePeak(canvas, 84);
            write(canvas, number(), MIDDLE, 153, 80, numberColour(), Paint.Align.CENTER, 226);
            boolean sign = mIcon != null || !mLabel.isEmpty();
            float middle = MIDDLE;
            if (sign && !mUnit.isEmpty()) {
                drawSign(canvas, middle - 8, 183, Paint.Align.RIGHT);
                write(canvas, unit(), middle + 8, 190, 22, mShades.quiet, Paint.Align.LEFT, 100);
            } else if (sign) {
                drawSign(canvas, middle, 183, Paint.Align.CENTER);
            } else {
                write(canvas, unit(), middle, 190, 22, mShades.quiet, Paint.Align.CENTER, 200);
            }
        }
    }

    private void drawBar(Canvas canvas) {
        float left = 27;
        float width = SIZE - 2 * left;
        float top = 168;
        float bottom = 180;
        fill(mShades.track);
        canvas.drawRoundRect(left, top, left + width, bottom, 6, 6, mPaint);
        if (mWarns) {
            fill(mShades.trackWarning);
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
            line(mShades.text, 3);
            canvas.drawLine(at, top - 5, at, bottom + 5, mPaint);
        }
    }

    /** The picture or the short name of the data. The tyres have both, with the name on the picture. */
    private void drawSign(Canvas canvas, float x, float y, Paint.Align align) {
        if (mIcon == null) {
            // The gear on the 3D page is larger than the name of a value.
            write(canvas, mLabel, x, mOwnNumber != null ? y + 11 : y + 7, mOwnNumber != null ? 32 : 20, mShades.text, align, 110);
            return;
        }
        float size = 34;
        float left = align == Paint.Align.LEFT ? x : align == Paint.Align.RIGHT ? x - size : x - size / 2;
        mIcon.setBounds(Math.round(left), Math.round(y - size / 2), Math.round(left + size), Math.round(y + size / 2));
        mIcon.setTint(mShades.text);
        mIcon.draw(canvas);
        write(canvas, mLabel, left + size / 2, y + 5, 15, mShades.text, Paint.Align.CENTER, 40);
    }

    private void writePeak(Canvas canvas, float baseline) {
        if (mPeakText && !Float.isNaN(mPeak)) {
            write(canvas, "max " + format(mPeak), MIDDLE, baseline, 16, mShades.text, Paint.Align.CENTER, 100);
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
        return mOwnNumber != null ? mOwnNumber : Float.isNaN(mValue) ? "-" : format(mValue);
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
        return isHigh(mShown) ? mShades.warning : mAccent;
    }

    private int numberColour() {
        return isHigh(mValue) && mOwnNumber == null ? mShades.warning : mShades.text;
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
