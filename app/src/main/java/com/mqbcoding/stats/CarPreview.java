package com.mqbcoding.stats;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.TypedArray;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.util.TypedValue;
import android.view.ContextThemeWrapper;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.Arrays;

/**
 * A small picture of the gauges page that stays above the settings for it. For what is shown it has the names
 * of the data, for how it looks it has made-up numbers in the chosen font. Reads settings only.
 */
final class CarPreview {
    interface Listener {
        /** With the key of the setting for what was tapped. */
        void onPreviewClick(String key);
    }

    private static final String[] SIDES = {"Left", "Center", "Right"};
    private static final int[] SIDE_NAMES = {
            R.string.pref_leftclock, R.string.pref_centerclock, R.string.pref_rightclock};
    private static final int[] FRAMES = {R.id.preview_left, R.id.preview_center, R.id.preview_right};
    private static final int[] DIALS = {
            R.id.preview_left_dial, R.id.preview_center_dial, R.id.preview_right_dial};
    private static final int[] LABELS = {
            R.id.preview_left_label, R.id.preview_center_label, R.id.preview_right_label};
    /** On a scale to 120. */
    private static final int[] NUMBERS = {36, 78, 102};

    private final View mView;
    private final Listener mListener;

    CarPreview(View view, Listener listener) {
        mView = view;
        mListener = listener;
    }

    void show(SharedPreferences prefs, SettingsScreen screen) {
        mView.setVisibility(screen.hasPreview() ? View.VISIBLE : View.GONE);
        if (!screen.hasPreview()) {
            return;
        }
        Context context = mView.getContext();
        ((ImageView) mView.findViewById(R.id.preview_background)).setImageDrawable(CarLook.ground(context,
                prefs.getString("selectedBackground", "background_incar_black")));
        boolean day = CarLook.isDay(context);
        boolean look = screen == SettingsScreen.STYLE;
        String style = GaugeFace.style(prefs);
        String[] values = context.getResources().getStringArray(R.array.ClockDataElementsValues);
        String[] entries = context.getResources().getStringArray(R.array.ClockDataElementsEntries);
        for (int i = 0; i < SIDES.length; i++) {
            View frame = mView.findViewById(FRAMES[i]);
            frame.setVisibility(i != 1 || prefs.getBoolean("threeGauges", true) ? View.VISIBLE : View.GONE);
            int index = Arrays.asList(values).indexOf(DashboardFragment.gaugeData(prefs, i));
            String label = index < 0 ? context.getString(R.string.ui_empty_value) : entries[index].trim();
            Drawable dial = dial(context, prefs, style, !look);
            TextView text = mView.findViewById(LABELS[i]);
            if (look) {
                boolean drawn = dial instanceof GaugeFace;
                if (drawn) {
                    ((GaugeFace) dial).setData(0, 120, true, "", "", null, "%.0f");
                    ((GaugeFace) dial).setOptions(false, false, prefs.getBoolean("ticksActive", false));
                    ((GaugeFace) dial).jump(NUMBERS[i]);
                }
                text.setText(drawn ? "" : String.valueOf(NUMBERS[i]));
                text.setTypeface(CarLook.typeface(context, prefs.getString("selectedFont", "segments")));
                text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
            } else {
                text.setText(label);
                text.setTypeface(Typeface.DEFAULT);
                keepWordsWhole(text, label);
            }
            text.setTextColor(day ? 0xFF14181B : 0xFFFFFFFF);
            ImageView at = mView.findViewById(DIALS[i]);
            at.setImageDrawable(dial);
            at.setColorFilter(day && !(dial instanceof GaugeFace) ? CarLook.dayFilter() : null);
            String key = look ? DialPreference.KEY : "selectedClock" + SIDES[i] + "1";
            frame.setContentDescription(context.getString(R.string.ui_preview_gauge,
                    context.getString(look ? R.string.ui_dial_style : SIDE_NAMES[i]), look ? name(context, prefs, style) : label));
            frame.setOnClickListener(v -> mListener.onPreviewClick(key));
        }
    }

    private static String name(Context context, SharedPreferences prefs, String style) {
        if (style.equals(GaugeFace.THEME)) {
            return prefs.getString("selectedTheme", "VW GTI");
        }
        return context.getResources().getStringArray(R.array.gaugeStyleEntries)[
                Arrays.asList(context.getResources().getStringArray(R.array.gaugeStyleValues)).indexOf(style)];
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
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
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
