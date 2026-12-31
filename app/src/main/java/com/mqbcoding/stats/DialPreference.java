package com.mqbcoding.stats;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.AttributeSet;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * One list of all dials: those that {@link GaugeFace} draws and those made of pictures, which are themes.
 * It stores what the car screens have always read, "gaugeStyle" and for a picture dial "selectedTheme".
 */
public class DialPreference extends ChoicePreference {
    static final String KEY = "ui_dial_style";
    static final String PICTURE = "theme:";
    private static final String PREF_THEME = "selectedTheme", USUAL_THEME = "VW GTI", TEST_THEME = "Test";

    public DialPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        List<String> entries = new ArrayList<>(), values = new ArrayList<>();
        String[] names = context.getResources().getStringArray(R.array.gaugeStyleEntries);
        String[] styles = context.getResources().getStringArray(R.array.gaugeStyleValues);
        for (int i = 0; i < styles.length; i++) {
            if (!styles[i].equals(GaugeFace.THEME)) {
                entries.add(names[i]);
                values.add(styles[i]);
            }
        }
        for (String theme : context.getResources().getStringArray(R.array.Themes)) {
            if (!theme.equals(TEST_THEME)) {
                entries.add(theme);
                values.add(PICTURE + theme);
            }
        }
        setEntries(entries.toArray(new String[0]));
        setEntryValues(values.toArray(new String[0]));
    }

    @Override
    String getShownValue() {
        SharedPreferences stored = getSharedPreferences();
        if (stored == null) {
            return null;
        }
        String style = GaugeFace.style(stored);
        return style.equals(GaugeFace.THEME) ? PICTURE + stored.getString(PREF_THEME, USUAL_THEME) : style;
    }

    @Override
    public void setValue(String value) {
        SharedPreferences stored = getSharedPreferences();
        if (value == null || stored == null) {
            return;
        }
        SharedPreferences.Editor edit = stored.edit();
        if (value.startsWith(PICTURE)) {
            edit.putString(PREF_THEME, value.substring(PICTURE.length())).putString(GaugeFace.PREF_STYLE, GaugeFace.THEME);
        } else {
            edit.putString(GaugeFace.PREF_STYLE, value);
        }
        edit.apply();
        notifyChanged();
    }

    /** What is stored may have been changed elsewhere. */
    void update() {
        notifyChanged();
    }

    /** The heading above a choice, or 0. */
    int headingAt(int index) {
        String value = getEntryValues()[index].toString();
        if (index == 0) {
            return R.string.ui_dials_simple;
        }
        String before = getEntryValues()[index - 1].toString();
        if (BrandDial.of(value) != null && BrandDial.of(before) == null) {
            return R.string.ui_dials_cars;
        }
        return value.startsWith(PICTURE) && !before.startsWith(PICTURE) ? R.string.ui_dials_classic : 0;
    }

    /** The picture of a theme, or 0 for a dial that is drawn. */
    static int picture(Context context, String value) {
        if (!value.startsWith(PICTURE)) {
            return 0;
        }
        int index = Arrays.asList(context.getResources().getStringArray(R.array.Themes)).indexOf(value.substring(PICTURE.length()));
        android.content.res.TypedArray pictures = context.getResources().obtainTypedArray(R.array.ThemesThumbs);
        int picture = index < 0 ? 0 : pictures.getResourceId(index, 0);
        pictures.recycle();
        return picture;
    }
}
