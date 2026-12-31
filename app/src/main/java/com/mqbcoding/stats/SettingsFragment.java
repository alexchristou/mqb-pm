package com.mqbcoding.stats;

import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.fragment.app.DialogFragment;
import androidx.preference.EditTextPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.SwitchPreferenceCompat;

import com.github.martoreto.aauto.vex.CarStatsClient;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Shows one {@link SettingsScreen}. */
public class SettingsFragment extends PreferenceFragmentCompat
        implements SharedPreferences.OnSharedPreferenceChangeListener {
    private static final String TAG = "SettingsFragment";
    private static final String ARG_SCREEN = "screen";

    static SettingsFragment newInstance(SettingsScreen screen) {
        SettingsFragment fragment = new SettingsFragment();
        Bundle args = new Bundle();
        args.putString(ARG_SCREEN, screen.name());
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreatePreferences(@Nullable Bundle savedInstanceState, @Nullable String rootKey) {
        setPreferencesFromResource(SettingsScreen.valueOf(requireArguments().getString(ARG_SCREEN)).xml, rootKey);

        onClick("ui_notification_access", () -> activity().openNotificationAccess());
        onClick("ui_open_upload", () -> activity().showScreen(SettingsScreen.UPLOAD));
        onClick("accountName", () -> activity().chooseAccount());
        onClick("bigqueryReuploadAll", () -> reupload(true, R.string.bigquery_reupload_all_failed));
        onClick("bigqueryReuploadLast", () -> reupload(false, R.string.pref_bigquery_reupload_last_failed));
        onClick("kickUploads", this::kickUploads);
        onClick("cancelUploads", () -> {
            jobScheduler().cancelAll();
            toast(R.string.cancel_uploads_done);
        });
        onClick(SettingsActivity.PREF_LOCATION, () -> activity().checkLocationPermissions());
        onClick("listProviders", this::listProviders);

        for (String key : new String[]{"performanceTitle1", "performanceTitle2", "performanceTitle3",
                "bigqueryProjectId", "bigqueryDataset", "bigqueryTable"}) {
            EditTextPreference text = findPreference(key);
            if (text != null) {
                text.setSummaryProvider(p -> isEmpty(text.getText()) ? getString(R.string.ui_empty_value) : text.getText());
            }
        }

        NavigationCardPreference card = findPreference("ui_navigation_card");
        if (card != null) {
            card.setActions(() -> activity().openNotificationAccess(), () -> {
                activity().dismissNavigationCard();
                card.setVisible(false);
            });
        }
        CarPreviewPreference preview = findPreference("ui_preview");
        if (preview != null && findPreference("selectedTheme") == null) {
            preview.setGaugeListener(key -> {
                Preference gauge = findPreference(key);
                if (gauge != null && gauge.isEnabled()) {
                    onDisplayPreferenceDialog(gauge);
                }
            });
        }
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        setDivider(null);
        getListView().addItemDecoration(new RowShapes(getPreferenceScreen()));
        getListView().setClipToPadding(false);
        int space = Math.round(16 * getResources().getDisplayMetrics().density);
        getListView().setPadding(0, space / 2, 0, space);
        getListView().setVerticalScrollBarEnabled(false);
    }

    @Override
    public void onResume() {
        super.onResume();
        preferences().registerOnSharedPreferenceChangeListener(this);
        refresh();
    }

    @Override
    public void onPause() {
        preferences().unregisterOnSharedPreferenceChangeListener(this);
        super.onPause();
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (!hidden && isResumed()) {
            refresh();
        }
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences sharedPreferences, @Nullable String key) {
        if (key == null) {
            return;
        }
        // The activity can turn these off again, for example when a permission is refused.
        if (key.equals(SettingsActivity.PREF_LOCATION) || key.equals(LogUploadService.PREF_BIGQUERY_ENABLED)) {
            SwitchPreferenceCompat toggle = findPreference(key);
            if (toggle != null) {
                toggle.setChecked(sharedPreferences.getBoolean(key, false));
            }
        }
        refresh();
    }

    @Override
    public void onDisplayPreferenceDialog(@NonNull Preference preference) {
        if (getChildFragmentManager().isStateSaved()
                || getChildFragmentManager().findFragmentByTag(ChoiceSheet.TAG) != null
                || getChildFragmentManager().findFragmentByTag(TextSettingDialog.TAG) != null) {
            return;
        }
        DialogFragment dialog;
        String tag;
        if (preference instanceof ChoicePreference) {
            dialog = ChoiceSheet.newInstance(preference.getKey());
            tag = ChoiceSheet.TAG;
        } else if (preference instanceof EditTextPreference) {
            dialog = TextSettingDialog.newInstance(preference.getKey());
            tag = TextSettingDialog.TAG;
        } else {
            super.onDisplayPreferenceDialog(preference);
            return;
        }
        dialog.show(getChildFragmentManager(), tag);
    }

    /** Brings everything that depends on other settings or on the system up to date. */
    private void refresh() {
        CarPreviewPreference preview = findPreference("ui_preview");
        if (preview != null) {
            preview.refresh();
        }
        boolean turnsOn = activity().isNotificationServiceEnabled();
        Preference card = findPreference("ui_navigation_card");
        if (card != null) {
            card.setVisible(!turnsOn && !activity().isNavigationCardDismissed());
        }
        Preference turns = findPreference("ui_notification_access");
        if (turns != null) {
            turns.setSummary(turnsOn ? R.string.ui_turns_row_on : R.string.ui_turns_row_off);
        }
        Preference account = findPreference("accountName");
        if (account != null) {
            String name = preferences().getString("accountName", null);
            account.setSummary(isEmpty(name) ? getString(R.string.ui_empty_value) : name);
        }
        SwitchPreferenceCompat upload = findPreference(LogUploadService.PREF_BIGQUERY_ENABLED);
        if (upload != null) {
            boolean logging = preferences().getBoolean(CarStatsLogger.PREF_ENABLED, true);
            upload.setEnabled(logging);
            upload.setSummary(logging ? null : getString(R.string.ui_logging_needed));
        }
        Preference logger = findPreference(CarStatsLogger.PREF_ENABLED);
        if (logger != null) {
            try {
                logger.setSummary(getString(R.string.pref_stats_logging_summary,
                        CarStatsLogger.getLogsDir(requireContext())));
                logger.setEnabled(true);
            } catch (IOException e) {
                logger.setSummary(getString(R.string.pref_stats_logging_not_available, e.toString()));
                logger.setEnabled(false);
            }
        }
    }

    private void reupload(boolean all, @StringRes int failed) {
        try {
            List<File> files = findLogs();
            if (files.isEmpty()) {
                toast(R.string.reupload_last_nothing_to_do);
                return;
            }
            for (File file : all ? files : files.subList(files.size() - 1, files.size())) {
                LogUploadService.schedule(requireContext(), file);
            }
            toast(R.string.bigquery_reupload_ok);
        } catch (Exception e) {
            Log.w(TAG, "Re-upload error", e);
            toast(failed);
        }
    }

    private List<File> findLogs() throws IOException {
        List<File> files = new ArrayList<>();
        File[] all = CarStatsLogger.getLogsDir(requireContext()).listFiles();
        if (all != null) {
            for (File file : all) {
                if (file.getName().endsWith(".log.gz")) {
                    files.add(file);
                }
            }
        }
        Collections.sort(files);
        return files;
    }

    private void kickUploads() {
        List<JobInfo> jobs = jobScheduler().getAllPendingJobs();
        if (jobs.isEmpty()) {
            toast(R.string.kick_uploads_nothing_to_do);
            return;
        }
        for (JobInfo job : jobs) {
            jobScheduler().schedule(new JobInfo.Builder(job.getId(), job.getService())
                    .setPersisted(job.isPersisted())
                    .setExtras(job.getExtras())
                    .setRequiredNetworkType(job.getNetworkType())
                    .setOverrideDeadline(1)
                    .build());
        }
        toast(R.string.kick_uploads_done);
    }

    private void listProviders() {
        PackageManager packages = requireContext().getPackageManager();
        List<CharSequence> names = new ArrayList<>();
        for (ResolveInfo info : CarStatsClient.getProviderInfos(requireContext())) {
            names.add(info.serviceInfo.loadLabel(packages));
        }
        MaterialAlertDialogBuilder dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.pref_providers)
                .setPositiveButton(android.R.string.ok, null);
        if (names.isEmpty()) {
            dialog.setMessage(R.string.ui_no_providers);
        } else {
            dialog.setItems(names.toArray(new CharSequence[0]), null);
        }
        dialog.show();
    }

    private void onClick(String key, Runnable action) {
        Preference preference = findPreference(key);
        if (preference != null) {
            preference.setOnPreferenceClickListener(p -> {
                action.run();
                return true;
            });
        }
    }

    private SettingsActivity activity() {
        return (SettingsActivity) requireActivity();
    }

    private SharedPreferences preferences() {
        return getPreferenceManager().getSharedPreferences();
    }

    private JobScheduler jobScheduler() {
        return (JobScheduler) requireContext().getSystemService(Context.JOB_SCHEDULER_SERVICE);
    }

    private void toast(@StringRes int text) {
        Toast.makeText(requireContext(), text, Toast.LENGTH_SHORT).show();
    }

    private static boolean isEmpty(String text) {
        return text == null || text.isEmpty();
    }
}
