package com.mqbcoding.stats;

import android.app.Dialog;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;
import androidx.preference.PreferenceFragmentCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/** Picks any colour in a field, or one of a few by name. */
public class ColourDialog extends DialogFragment {
    static final String TAG = "colour";
    private static final String ARG_KEY = "key";
    private static final String STATE_COLOUR = "colour";

    private int mColour;

    static ColourDialog newInstance(String key) {
        ColourDialog dialog = new ColourDialog();
        Bundle args = new Bundle();
        args.putString(ARG_KEY, key);
        dialog.setArguments(args);
        return dialog;
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle state) {
        ColourPreference preference = ((PreferenceFragmentCompat) requireParentFragment())
                .findPreference(requireArguments().getString(ARG_KEY));
        View view = getLayoutInflater().inflate(R.layout.dialog_colour, null);
        ColourField field = view.findViewById(R.id.colour_field);
        mColour = state != null ? state.getInt(STATE_COLOUR)
                : preference == null ? ColourPreference.USUAL : preference.getColour();
        field.setColour(mColour);
        field.setListener(colour -> {
            mColour = colour;
            show(view);
        });
        ViewGroup named = view.findViewById(R.id.colour_named);
        for (int i = 0; i < ColourPreference.COLOURS.length; i++) {
            int colour = ColourPreference.COLOURS[i];
            View button = button(named, i);
            button.setContentDescription(getString(ColourPreference.NAMES[i]));
            button.setOnClickListener(v -> {
                mColour = colour;
                field.setColour(colour);
                show(view);
            });
        }
        show(view);
        return new MaterialAlertDialogBuilder(requireContext())
                .setTitle(preference == null ? null : preference.getTitle())
                .setView(view)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> {
                    if (preference != null && preference.callChangeListener(mColour)) {
                        preference.setColour(mColour);
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .create();
    }

    /** Two rows of four. */
    private static ImageView button(ViewGroup named, int index) {
        return (ImageView) ((ViewGroup) named.getChildAt(index / 4)).getChildAt(index % 4);
    }

    private void show(View view) {
        ((ImageView) view.findViewById(R.id.colour_now)).setImageDrawable(
                ColourPreference.dot(requireContext(), mColour, false));
        ((TextView) view.findViewById(R.id.colour_name)).setText(ColourPreference.name(requireContext(), mColour));
        ViewGroup named = view.findViewById(R.id.colour_named);
        for (int i = 0; i < ColourPreference.COLOURS.length; i++) {
            boolean chosen = ColourPreference.COLOURS[i] == mColour;
            ImageView button = button(named, i);
            button.setImageDrawable(ColourPreference.dot(requireContext(), ColourPreference.COLOURS[i], chosen));
            button.setSelected(chosen);
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle state) {
        super.onSaveInstanceState(state);
        state.putInt(STATE_COLOUR, mColour);
    }
}
