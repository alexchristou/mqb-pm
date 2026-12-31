package com.mqbcoding.stats;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;

import androidx.annotation.NonNull;
import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;

/** Two units side by side. Stored as the same true/false value the old switch used. */
public class UnitPreference extends Preference {
    private final String mWhenTrue;
    private final String mWhenFalse;
    private boolean mValue;

    public UnitPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.UnitPreference);
        mWhenTrue = a.getString(R.styleable.UnitPreference_unitWhenTrue);
        mWhenFalse = a.getString(R.styleable.UnitPreference_unitWhenFalse);
        a.recycle();
        setWidgetLayoutResource(R.layout.pref_widget_unit);
        setSelectable(false);
    }

    @Override
    protected Object onGetDefaultValue(TypedArray a, int index) {
        return a.getBoolean(index, true);
    }

    @Override
    protected void onSetInitialValue(Object defaultValue) {
        boolean fallback = defaultValue == null || (Boolean) defaultValue;
        mValue = getPersistedBoolean(fallback);
        persistBoolean(mValue);
    }

    @Override
    public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        MaterialButtonToggleGroup group = (MaterialButtonToggleGroup) holder.findViewById(R.id.unit_group);
        group.clearOnButtonCheckedListeners();
        ((MaterialButton) group.findViewById(R.id.unit_true)).setText(mWhenTrue);
        ((MaterialButton) group.findViewById(R.id.unit_false)).setText(mWhenFalse);
        group.check(mValue ? R.id.unit_true : R.id.unit_false);
        group.addOnButtonCheckedListener((g, id, checked) -> {
            if (checked) {
                mValue = id == R.id.unit_true;
                persistBoolean(mValue);
            }
        });
    }
}
