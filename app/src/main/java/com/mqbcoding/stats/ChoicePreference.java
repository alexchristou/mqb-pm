package com.mqbcoding.stats;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;

import androidx.preference.ListPreference;

/** A list setting that opens {@link ChoiceSheet} instead of a plain dialog. */
public class ChoicePreference extends ListPreference {
    static final int STYLE_LIST = 0;
    static final int STYLE_IMAGES = 1;
    static final int STYLE_FONTS = 2;
    static final int STYLE_CAR_DATA = 3;

    private final int mPickerStyle;
    private final int mImages;
    private final String mUnsetValue;

    public ChoicePreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.ChoicePreference);
        mPickerStyle = a.getInt(R.styleable.ChoicePreference_pickerStyle, STYLE_LIST);
        mImages = a.getResourceId(R.styleable.ChoicePreference_pickerImages, 0);
        mUnsetValue = a.getString(R.styleable.ChoicePreference_unsetValue);
        a.recycle();
        setSummaryProvider(preference -> labelFor(getShownValue()));
    }

    int getPickerStyle() {
        return mPickerStyle;
    }

    int getImages() {
        return mImages;
    }

    /** The stored value, or what the car screen falls back to when nothing usable is stored. */
    String getShownValue() {
        String value = getValue();
        return value != null && findIndexOfValue(value) >= 0 ? value : mUnsetValue;
    }

    private CharSequence labelFor(String value) {
        int index = value == null ? -1 : findIndexOfValue(value);
        return index < 0
                ? getContext().getString(R.string.ui_empty_value)
                : getEntries()[index].toString().trim();
    }
}
