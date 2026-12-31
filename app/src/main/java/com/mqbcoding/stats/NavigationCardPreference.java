package com.mqbcoding.stats;

import android.content.Context;
import android.util.AttributeSet;

import androidx.annotation.NonNull;
import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

/** Explains notification access. Replaces the dialog that used to appear on every start. */
public class NavigationCardPreference extends Preference {
    private Runnable mOnAllow;
    private Runnable mOnDismiss;

    public NavigationCardPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        setLayoutResource(R.layout.pref_navigation_card);
        setSelectable(false);
    }

    void setActions(Runnable onAllow, Runnable onDismiss) {
        mOnAllow = onAllow;
        mOnDismiss = onDismiss;
    }

    @Override
    public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        holder.findViewById(R.id.card_allow).setOnClickListener(v -> mOnAllow.run());
        holder.findViewById(R.id.card_dismiss).setOnClickListener(v -> mOnDismiss.run());
    }
}
