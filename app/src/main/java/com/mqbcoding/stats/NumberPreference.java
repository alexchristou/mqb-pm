package com.mqbcoding.stats;

import android.content.Context;
import android.content.res.TypedArray;
import android.text.TextUtils;
import android.util.AttributeSet;

import androidx.preference.EditTextPreference;

/** A whole number, stored as text because that is how the car screens read it. */
public class NumberPreference extends EditTextPreference {
    private final String mUnit;
    private final int mMin;
    private final int mMax;

    public NumberPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.NumberPreference);
        mUnit = a.getString(R.styleable.NumberPreference_numberUnit);
        mMin = a.getInt(R.styleable.NumberPreference_numberMin, 0);
        mMax = a.getInt(R.styleable.NumberPreference_numberMax, Integer.MAX_VALUE);
        a.recycle();
        setSummaryProvider(preference -> {
            if (TextUtils.isEmpty(getText())) {
                return getContext().getString(R.string.ui_empty_value);
            }
            return mUnit == null ? getText() : getText() + " " + mUnit;
        });
    }

    String getUnit() {
        return mUnit;
    }

    /** Returns what is wrong with the text, or null if it can be stored. */
    String validate(String text) {
        try {
            int number = Integer.parseInt(text.trim());
            return number >= mMin && number <= mMax
                    ? null
                    : getContext().getString(R.string.ui_error_range, mMin, mMax);
        } catch (NumberFormatException e) {
            return TextUtils.isEmpty(text.trim())
                    ? getContext().getString(R.string.ui_error_number)
                    : getContext().getString(R.string.ui_error_range, mMin, mMax);
        }
    }
}
