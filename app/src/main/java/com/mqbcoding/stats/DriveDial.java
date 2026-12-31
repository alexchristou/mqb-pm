package com.mqbcoding.stats;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.TypedArray;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;

import com.github.anastr.speedviewlib.RaySpeedometer;
import com.github.anastr.speedviewlib.SpeedView;
import com.github.anastr.speedviewlib.components.Indicators.ImageIndicator;
import com.github.anastr.speedviewlib.components.Indicators.Indicator;

import java.util.Objects;

/**
 * The dial of the 3D page: the one that is chosen for the gauges page, made of the same parts. The pointer
 * is the engine speed, the number is the speed, and the gear is below.
 */
final class DriveDial extends FrameLayout {
    /** The sizes in the layout, as on the gauges page. */
    private static final int SIZE_DP = 275;
    /** On the stage of the page, which is 480 high, the round part is where #dial of the page is. */
    private static final float LEFT = 10.5f, TOP = 7.5f, SIZE = 209;
    /** A picture as needle, as DashboardFragment has it for the themes with this colour. */
    private static final int COLOUR_FOR_PICTURE = 0x7700AEEF, COLOUR_UNSET = 0xFF2196F3;

    private final SpeedView mDial;
    private final RaySpeedometer mRay;
    private final GaugeFace mFace = new GaugeFace();
    private boolean mTheme;
    private boolean mRays;
    private long mMillis;
    private Double mRpm;
    private String mGear = "";

    DriveDial(Context context) {
        super(context);
        LayoutInflater.from(context).inflate(R.layout.layout_drive_dial, this, true);
        mDial = findViewById(R.id.drive_dial);
        mRay = findViewById(R.id.drive_ray);
        ((ImageView) findViewById(R.id.drive_face)).setImageDrawable(mFace);
        setPivotX(0);
        setPivotY(0);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
    }

    /** Takes over the choices for the gauges page. */
    void setLook(SharedPreferences stored, boolean day) {
        String style = GaugeFace.style(stored);
        mTheme = style.equals(GaugeFace.THEME);
        mRays = mTheme && stored.getBoolean("highVisActive", false);
        mMillis = stored.getBoolean("accurateActive", false) ? 0 : 300;
        boolean numbers = stored.getBoolean("ticksActive", false);
        int most = DashboardFragment.number(stored, "gaugeRpmMax", 9);
        mDial.setVisibility(mTheme ? VISIBLE : GONE);
        mRay.setVisibility(mRays ? VISIBLE : GONE);
        mDial.setMinMaxSpeed(0, most);
        mRay.setMinMaxSpeed(0, most);
        mDial.setTickTextFormat(0);
        mDial.setTickNumber(numbers ? 9 : 0);
        mDial.setTextColor(Color.WHITE);
        mDial.setSpeedTextTypeface(CarLook.typeface(getContext(), stored.getString("selectedFont", "segments")));
        mFace.setDay(day);
        mFace.setLook(style, GaugeFace.accent(getContext(), stored, day),
                CarLook.typeface(getContext(), stored.getString("selectedFont", "segments")));
        mFace.setData(0, most, true, "km/h", mGear, null, "%.1f");
        mFace.setOptions(false, false, numbers);
        CarLook.lighten(this, day && mTheme);
        setNeedle();
        Double rpm = mRpm;
        mRpm = null;
        showRpm(rpm);
    }

    private void setNeedle() {
        TypedArray a = getContext().obtainStyledAttributes(new int[]{R.attr.themedNeedle});
        int picture = a.getResourceId(0, 0);
        a.recycle();
        int colour = mDial.getIndicatorColor();
        mRay.setIndicator(Indicator.Indicators.NoIndicator);
        mRay.setIndicatorLightColor(Color.TRANSPARENT);
        if (mRays) {
            mDial.setIndicator(Indicator.Indicators.NoIndicator);
            mDial.setIndicatorLightColor(Color.TRANSPARENT);
        } else if (picture != 0 && (colour == COLOUR_FOR_PICTURE || colour == COLOUR_UNSET)) {
            int size = dp(SIZE_DP);
            mDial.setIndicator(new ImageIndicator(getContext(), picture, size, size));
            mDial.setIndicatorLightColor(Color.TRANSPARENT);
        }
    }

    /** What the car has not sent is null. */
    void show(Double speed, Double rpm, String gear) {
        mGear = gear;
        mFace.setNumber(speed == null ? "-" : String.valueOf(Math.round(speed)), gear);
        if (!Objects.equals(rpm, mRpm)) {
            showRpm(rpm);
        }
    }

    private void showRpm(Double rpm) {
        mRpm = rpm;
        if (rpm == null) {
            mFace.clear();
            mDial.speedTo(0, mMillis);
            return;
        }
        float value = (float) (rpm / 1000);
        mFace.show(value, mMillis);
        if (mTheme) {
            mDial.speedTo(value, Math.max(1, mMillis));
            if (mRays) {
                mRay.speedTo(value, Math.max(1, mMillis));
            }
        }
    }

    /** The page fits its stage of 480 units in the same way. */
    void fit(int width, int height) {
        if (width <= 0 || height <= 0) {
            return;
        }
        float stage = Math.max(800, Math.round(480f * width / height));
        float scale = Math.min(width / stage, height / 480f);
        setTranslationX((width - stage * scale) / 2 + LEFT * scale);
        setTranslationY((height - 480 * scale) / 2 + TOP * scale);
        setScaleX(SIZE * scale / dp(SIZE_DP));
        setScaleY(SIZE * scale / dp(SIZE_DP));
    }

    private int dp(int size) {
        return Math.round(size * getResources().getDisplayMetrics().density);
    }

    static LayoutParams place(View parent) {
        int size = Math.round(SIZE_DP * parent.getResources().getDisplayMetrics().density);
        return new LayoutParams(size, size);
    }
}
