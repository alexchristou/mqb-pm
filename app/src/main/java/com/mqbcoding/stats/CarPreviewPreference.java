package com.mqbcoding.stats;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.ContextThemeWrapper;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

import java.util.Arrays;

/**
 * A small picture of one dashboard in the chosen theme, background and font. Tapping a gauge opens
 * the picker for it on screens that have one. Reads settings only.
 */
public class CarPreviewPreference extends Preference {
    interface GaugeListener {
        void onGaugeClick(String key);
    }

    private static final String[] SIDES = {"Left", "Center", "Right"};
    private static final int[] SIDE_NAMES = {
            R.string.pref_leftclock, R.string.pref_centerclock, R.string.pref_rightclock};
    private static final String[] UNSET = {
            "exlap-batteryVoltage", "exlap-oilTemperature", "exlap-engineSpeed"};
    private static final int[] FRAMES = {R.id.preview_left, R.id.preview_center, R.id.preview_right};
    private static final int[] DIALS = {
            R.id.preview_left_dial, R.id.preview_center_dial, R.id.preview_right_dial};
    private static final int[] LABELS = {
            R.id.preview_left_label, R.id.preview_center_label, R.id.preview_right_label};

    private final int mDashboard;
    private GaugeListener mListener;

    public CarPreviewPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        setLayoutResource(R.layout.pref_car_preview);
        TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.CarPreviewPreference);
        mDashboard = a.getInt(R.styleable.CarPreviewPreference_dashboard, 1);
        a.recycle();
    }

    void setGaugeListener(GaugeListener listener) {
        mListener = listener;
    }

    void refresh() {
        notifyChanged();
    }

    @Override
    public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        SharedPreferences prefs = getSharedPreferences();
        if (prefs == null) {
            return;
        }
        Context context = getContext();
        android.graphics.Typeface font = CarLook.typeface(context, prefs.getString("selectedFont", "segments"));

        ImageView background = (ImageView) holder.findViewById(R.id.preview_background);
        background.setImageResource(CarUtils.getDrawableId(context,
                prefs.getString("selectedBackground", "background_incar_black")));

        TextView title = (TextView) holder.findViewById(R.id.preview_title);
        title.setTypeface(font);
        title.setText(prefs.getString("performanceTitle" + mDashboard, "Performance monitor " + mDashboard));

        TypedArray a = new ContextThemeWrapper(context, CarLook.themeStyle(prefs.getString("selectedTheme", "VW GTI")))
                .obtainStyledAttributes(new int[]{R.attr.themedEmptyDialBackground});
        int dial = a.getResourceId(0, 0);
        a.recycle();

        String[] values = context.getResources().getStringArray(R.array.ClockDataElementsValues);
        String[] entries = context.getResources().getStringArray(R.array.ClockDataElementsEntries);
        for (int i = 0; i < SIDES.length; i++) {
            String key = "selectedClock" + SIDES[i] + mDashboard;
            int index = Arrays.asList(values).indexOf(prefs.getString(key, UNSET[i]));
            String label = index < 0 ? context.getString(R.string.ui_empty_value) : entries[index].trim();
            ((ImageView) holder.findViewById(DIALS[i])).setImageResource(dial);
            TextView text = (TextView) holder.findViewById(LABELS[i]);
            text.setText(label);
            keepWordsWhole(text, label);
            View frame = holder.findViewById(FRAMES[i]);
            frame.setContentDescription(context.getString(R.string.ui_preview_gauge,
                    context.getString(SIDE_NAMES[i]), label));
            frame.setOnClickListener(mListener == null ? null : v -> mListener.onGaugeClick(key));
            frame.setClickable(mListener != null);
        }
    }

    /** Makes the text smaller when its longest word is wider than the gauge, instead of splitting it. */
    static void keepWordsWhole(TextView view, String label) {
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        float widest = 0;
        for (String word : label.split("\\s+")) {
            widest = Math.max(widest, view.getPaint().measureText(word));
        }
        float room = view.getLayoutParams().width - 2;
        if (widest > room) {
            view.setTextSize(TypedValue.COMPLEX_UNIT_PX, view.getTextSize() * room / widest);
        }
    }
}
