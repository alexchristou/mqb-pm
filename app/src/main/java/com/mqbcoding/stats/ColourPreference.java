package com.mqbcoding.stats;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.util.AttributeSet;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.preference.DialogPreference;
import androidx.preference.PreferenceViewHolder;

import java.util.Locale;

/** A colour that {@link ColourDialog} lets you pick. */
public class ColourPreference extends DialogPreference {
    static final int USUAL = 0xFF2F7BFF;
    static final int[] COLOURS = {USUAL, 0xFF00D5FF, 0xFF29E65A, 0xFFFFD400,
            0xFFFF7A1A, 0xFFFF2D2D, 0xFFFF3DB8, 0xFF9B4DFF};
    static final int[] NAMES = {R.string.ui_gauge_colour_blue, R.string.ui_colour_cyan, R.string.ui_gauge_colour_green,
            R.string.ui_colour_yellow, R.string.ui_colour_orange, R.string.ui_gauge_colour_red,
            R.string.ui_colour_pink, R.string.ui_colour_purple};

    private int mColour = USUAL;

    public ColourPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        setWidgetLayoutResource(R.layout.pref_widget_colour);
        setSummaryProvider(preference -> name(getContext(), mColour));
    }

    /** As in HTML. */
    static String text(int colour) {
        return String.format(Locale.ROOT, "#%06X", colour & 0xFFFFFF);
    }

    static String name(Context context, int colour) {
        for (int i = 0; i < COLOURS.length; i++) {
            if (COLOURS[i] == colour) {
                return context.getString(NAMES[i]);
            }
        }
        return text(colour);
    }

    int getColour() {
        return mColour;
    }

    void setColour(int colour) {
        mColour = colour | 0xFF000000;
        persistInt(mColour);
        notifyChanged();
    }

    @Override
    protected Object onGetDefaultValue(@NonNull TypedArray a, int index) {
        return Color.parseColor(a.getString(index));
    }

    @Override
    protected void onSetInitialValue(Object defaultValue) {
        setColour(getPersistedInt(defaultValue == null ? USUAL : (Integer) defaultValue));
    }

    @Override
    public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        ImageView dot = (ImageView) holder.findViewById(R.id.colour_dot);
        dot.setImageDrawable(dot(getContext(), mColour, false));
        dot.setAlpha(isEnabled() ? 1f : 0.38f);
    }

    static GradientDrawable dot(Context context, int colour, boolean chosen) {
        float density = context.getResources().getDisplayMetrics().density;
        GradientDrawable dot = new GradientDrawable();
        dot.setShape(GradientDrawable.OVAL);
        dot.setColor(colour);
        // Round in a view of any width.
        dot.setSize(Math.round(36 * density), Math.round(36 * density));
        dot.setStroke(Math.round((chosen ? 3 : 1) * density),
                context.getColor(chosen ? R.color.ui_row_title : R.color.ui_row_summary));
        return dot;
    }
}
