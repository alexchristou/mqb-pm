package com.mqbcoding.stats;

import android.app.Dialog;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;
import androidx.preference.EditTextPreference;
import androidx.preference.PreferenceFragmentCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputLayout;

/** Edits a text or number setting and refuses numbers the car screens could not use. */
public class TextSettingDialog extends DialogFragment {
    static final String TAG = "text";
    private static final String ARG_KEY = "key";

    static TextSettingDialog newInstance(String key) {
        TextSettingDialog dialog = new TextSettingDialog();
        Bundle args = new Bundle();
        args.putString(ARG_KEY, key);
        dialog.setArguments(args);
        return dialog;
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle state) {
        PreferenceFragmentCompat owner = (PreferenceFragmentCompat) requireParentFragment();
        EditTextPreference preference = owner.findPreference(requireArguments().getString(ARG_KEY));
        View view = getLayoutInflater().inflate(R.layout.dialog_text, null);
        TextInputLayout box = view.findViewById(R.id.dialog_box);
        EditText text = view.findViewById(R.id.dialog_text);
        NumberPreference number = preference instanceof NumberPreference ? (NumberPreference) preference : null;
        if (number != null) {
            text.setInputType(InputType.TYPE_CLASS_NUMBER);
            box.setSuffixText(number.getUnit());
        } else {
            text.setInputType(InputType.TYPE_CLASS_TEXT);
        }
        if (state == null && preference != null) {
            text.setText(preference.getText());
            text.selectAll();
        }

        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(preference == null ? null : preference.getTitle())
                .setView(view)
                .setPositiveButton(android.R.string.ok, null)
                .setNegativeButton(android.R.string.cancel, null)
                .create();
        Runnable save = () -> {
            if (preference == null) {
                dismiss();
                return;
            }
            String value = text.getText().toString();
            String error = number == null ? null : number.validate(value);
            box.setError(error);
            if (error == null) {
                // "070" and "70" are the same number, so store it the short way.
                String clean = number == null ? value : String.valueOf(Integer.parseInt(value.trim()));
                if (preference.callChangeListener(clean)) {
                    preference.setText(clean);
                }
                dismiss();
            }
        };
        text.setOnEditorActionListener((v, action, event) -> {
            if (action == EditorInfo.IME_ACTION_DONE) {
                save.run();
                return true;
            }
            return false;
        });
        // Set here so that a wrong number keeps the dialog open.
        dialog.setOnShowListener(d ->
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> save.run()));
        if (dialog.getWindow() != null) {
            dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        }
        text.requestFocus();
        return dialog;
    }
}
