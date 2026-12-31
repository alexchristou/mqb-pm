package com.mqbcoding.stats;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.TypedArray;
import android.graphics.drawable.Drawable;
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
 * A small picture of the gauges in the chosen theme, background and font. Tapping a gauge opens
 * the picker for it on screens that have one. Reads settings only.
 */
public class CarPreviewPreference extends Preference {
    interface GaugeListener {
        void onGaugeClick(String key);
    }

    private static final String[] SIDES = {"Left", "Center", "Right"};
    private static final int[] SIDE_NAMES = {
            R.string.pref_leftclock, R.string.pref_centerclock, R.string.pref_rightclock};
    private static final int[] FRAMES = {R.id.preview_left, R.id.preview_center, R.id.preview_right};
    private static final int[] DIALS = {
            R.id.preview_left_dial, R.id.preview_center_dial, R.id.preview_right_dial};
    private static final int[] LABELS = {
            R.id.preview_left_label, R.id.preview_center_label, R.id.preview_right_label};

    private GaugeListener mListener;

    public CarPreviewPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        setLayoutResource(R.layout.pref_car_preview);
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

        ImageView background = (ImageView) holder.findViewById(R.id.preview_background);
        background.setImageDrawable(CarLook.background(context,
                prefs.getString("selectedBackground", "background_incar_black")));

        String[] values = context.getResources().getStringArray(R.array.ClockDataElementsValues);
        String[] entries = context.getResources().getStringArray(R.array.ClockDataElementsEntries);
        for (int i = 0; i < SIDES.length; i++) {
            String key = "selectedClock" + SIDES[i] + "1";
            boolean shown = i != 1 || prefs.getBoolean("threeGauges", true);
            holder.findViewById(FRAMES[i]).setVisibility(shown ? View.VISIBLE : View.GONE);
            String value = DashboardFragment.gaugeData(prefs, i);
            int index = Arrays.asList(values).indexOf(value);
            String label = index < 0 ? context.getString(R.string.ui_empty_value) : entries[index].trim();
            ((ImageView) holder.findViewById(DIALS[i])).setImageDrawable(
                    dial(context, prefs, GaugeFace.style(prefs), true));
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

    /** The empty dial of the theme, or the gauge that the app draws. */
    static Drawable dial(Context context, SharedPreferences prefs, String style, boolean outline) {
        if (!style.equals(GaugeFace.THEME)) {
            return outline ? GaugeFace.outline(context, prefs, style) : GaugeFace.sample(context, prefs, style);
        }
        TypedArray a = new ContextThemeWrapper(context, CarLook.themeStyle(prefs.getString("selectedTheme", "VW GTI")))
                .obtainStyledAttributes(new int[]{R.attr.themedEmptyDialBackground});
        int dial = a.getResourceId(0, 0);
        a.recycle();
        return dial == 0 ? null : context.getDrawable(dial);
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
