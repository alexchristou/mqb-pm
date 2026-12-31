package com.mqbcoding.stats;

import android.Manifest;
import android.accounts.AccountManager;
import android.app.Activity;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;
import androidx.preference.PreferenceManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.appcompat.app.AppCompatActivity;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;

import android.widget.Toast;

import com.github.martoreto.aauto.vex.CarStatsClient;
import com.google.android.gms.common.GoogleApiAvailability;
import com.google.android.material.appbar.AppBarLayout;
import com.google.android.material.appbar.CollapsingToolbarLayout;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.color.DynamicColors;
import com.google.android.material.tabs.TabLayout;
import com.google.api.client.googleapis.extensions.android.gms.auth.GoogleAccountCredential;

import java.util.ArrayList;
import java.util.List;

public class SettingsActivity extends AppCompatActivity {
    private static final String TAG = "SettingsActivity";

    private static final int REQUEST_PERMISSIONS = 0;
    private static final int REQUEST_ACCOUNTS_PERMISSION = 1;
    private static final int REQUEST_GOOGLE_PLAY_SERVICES = 2;
    private static final int REQUEST_AUTHORIZATION = 3;
    private static final int REQUEST_ACCOUNT_PICKER = 4;
    private static final int REQUEST_LOCATION_PERMISSION = 5;

    static final String EXTRA_AUTHORIZATION_INTENT = "authorizationRequest";

    private static final String PERMISSION_CAR_VENDOR_EXTENSION = "com.google.android.gms.permission.CAR_VENDOR_EXTENSION";
    public static final String PREF_LOCATION = "useGoogleGeocoding";

    private GoogleAccountCredential mCredential;
    private Intent mCurrentAuthorizationIntent;
    private boolean mPermissionsRequested;

    private static final String STATE_SCREEN = "screen";
    private static final String STATE_DASHBOARD = "dashboard";
    private static final String UI_STATE = "ui_state";
    private static final String NAVIGATION_CARD_DISMISSED = "navigationCardDismissed";

    private AppBarLayout mAppBar;
    private CollapsingToolbarLayout mCollapsingBar;
    private MaterialToolbar mToolbar;
    private TabLayout mTabs;
    private BottomNavigationView mBottomNav;
    private OnBackPressedCallback mBack;
    private SettingsScreen mScreen;
    private SettingsScreen mDashboard = SettingsScreen.DASHBOARD_1;

    private final SharedPreferences.OnSharedPreferenceChangeListener mUploadListener = (preferences, key) -> {
        if (LogUploadService.PREF_BIGQUERY_ENABLED.equals(key)) {
            chooseAccountIfNeeded();
        }
    };

    @Override
    public void onCreate(Bundle savedInstanceState) {
        DynamicColors.applyToActivityIfAvailable(this);
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_settings);
        setUpScreens(savedInstanceState);

        App app = (App) getApplication();
        mCredential = app.getGoogleCredential();
        PreferenceManager.getDefaultSharedPreferences(this)
                .registerOnSharedPreferenceChangeListener(mUploadListener);

        handleIntent();
    }

    @Override
    protected void onDestroy() {
        PreferenceManager.getDefaultSharedPreferences(this)
                .unregisterOnSharedPreferenceChangeListener(mUploadListener);
        super.onDestroy();
    }

    private void setUpScreens(@Nullable Bundle state) {
        mAppBar = findViewById(R.id.app_bar);
        mCollapsingBar = findViewById(R.id.collapsing_bar);
        mToolbar = findViewById(R.id.toolbar);
        mTabs = findViewById(R.id.dashboard_tabs);
        mBottomNav = findViewById(R.id.bottom_nav);

        // The bars look after top and bottom themselves. This keeps the sides clear of cut-outs.
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.settings_root), (view, insets) -> {
            Insets sides = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(sides.left, 0, sides.right, 0);
            return insets;
        });

        for (int i = 1; i <= 3; i++) {
            mTabs.addTab(mTabs.newTab().setText(getString(R.string.ui_dashboard_n, i)), false);
        }
        mTabs.addTab(mTabs.newTab().setText(R.string.pref_title_performance_4), false);
        mTabs.addTab(mTabs.newTab().setText(R.string.pref_title_performance_5), false);

        if (state != null) {
            mDashboard = SettingsScreen.valueOf(state.getString(STATE_DASHBOARD, mDashboard.name()));
        }
        mBack = new OnBackPressedCallback(false) {
            @Override
            public void handleOnBackPressed() {
                showScreen(mScreen == SettingsScreen.UPLOAD ? SettingsScreen.MORE : mDashboard);
            }
        };
        getOnBackPressedDispatcher().addCallback(this, mBack);
        showScreen(state == null ? mDashboard
                : SettingsScreen.valueOf(state.getString(STATE_SCREEN, mDashboard.name())));

        mTabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                showScreen(SettingsScreen.values()[tab.getPosition()]);
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {
            }

            @Override
            public void onTabReselected(TabLayout.Tab tab) {
                scrollToTop();
            }
        });
        mBottomNav.setOnItemSelectedListener(item -> {
            if (item.getItemId() == mScreen.tab) {
                return true;
            }
            if (item.getItemId() == R.id.tab_dashboards) {
                showScreen(mDashboard);
            } else if (item.getItemId() == R.id.tab_appearance) {
                showScreen(SettingsScreen.APPEARANCE);
            } else if (item.getItemId() == R.id.tab_alerts) {
                showScreen(SettingsScreen.ALERTS);
            } else {
                showScreen(SettingsScreen.MORE);
            }
            return true;
        });
        mBottomNav.setOnItemReselectedListener(item -> {
            if (mScreen == SettingsScreen.UPLOAD) {
                showScreen(SettingsScreen.MORE);
            } else {
                scrollToTop();
            }
        });
    }

    /** Screens are hidden rather than removed, so each one keeps its scroll position. */
    void showScreen(SettingsScreen screen) {
        FragmentManager fragments = getSupportFragmentManager();
        if (fragments.isStateSaved() || screen == mScreen) {
            return;
        }
        mScreen = screen;
        if (screen.isDashboard()) {
            mDashboard = screen;
        }
        FragmentTransaction change = fragments.beginTransaction();
        for (Fragment other : fragments.getFragments()) {
            if (other instanceof SettingsFragment && !screen.name().equals(other.getTag())) {
                change.hide(other);
            }
        }
        Fragment shown = fragments.findFragmentByTag(screen.name());
        if (shown == null) {
            change.add(R.id.settings_container, SettingsFragment.newInstance(screen), screen.name());
        } else {
            change.show(shown);
        }
        change.commitNow();

        mCollapsingBar.setTitle(getString(screen.title));
        mTabs.setVisibility(screen.isDashboard() ? View.VISIBLE : View.GONE);
        if (screen.isDashboard()) {
            mTabs.selectTab(mTabs.getTabAt(screen.ordinal()));
        }
        mBottomNav.getMenu().findItem(screen.tab).setChecked(true);
        boolean inside = screen == SettingsScreen.UPLOAD;
        mToolbar.setNavigationIcon(inside ? AppCompatResources.getDrawable(this, R.drawable.ui_ic_back) : null);
        mToolbar.setNavigationContentDescription(inside ? getString(R.string.ui_back) : null);
        mToolbar.setNavigationOnClickListener(inside ? v -> showScreen(SettingsScreen.MORE) : null);
        mBack.setEnabled(!screen.isDashboard());

        RecyclerView list = currentList();
        mAppBar.setLiftOnScrollTargetView(list);
        mAppBar.setExpanded(list == null || !list.canScrollVertically(-1), false);
    }

    @Nullable
    private RecyclerView currentList() {
        Fragment shown = getSupportFragmentManager().findFragmentByTag(mScreen.name());
        return shown == null || shown.getView() == null ? null : ((SettingsFragment) shown).getListView();
    }

    private void scrollToTop() {
        RecyclerView list = currentList();
        if (list != null) {
            list.smoothScrollToPosition(0);
            mAppBar.setExpanded(true);
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle state) {
        super.onSaveInstanceState(state);
        state.putString(STATE_SCREEN, mScreen.name());
        state.putString(STATE_DASHBOARD, mDashboard.name());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent();
    }

    void openNotificationAccess() {
        try {
            startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
        } catch (ActivityNotFoundException e) {
            Log.w(TAG, "No notification access settings on this device", e);
        }
    }

    // Kept out of the settings file, which holds only what the car screens read.
    boolean isNavigationCardDismissed() {
        return getSharedPreferences(UI_STATE, MODE_PRIVATE).getBoolean(NAVIGATION_CARD_DISMISSED, false);
    }

    void dismissNavigationCard() {
        getSharedPreferences(UI_STATE, MODE_PRIVATE).edit().putBoolean(NAVIGATION_CARD_DISMISSED, true).apply();
    }

    boolean isNotificationServiceEnabled() {
        String pkgName = getPackageName();
        final String flat = Settings.Secure.getString(getContentResolver(),
                "enabled_notification_listeners");
        if (!TextUtils.isEmpty(flat)) {
            final String[] names = flat.split(":");
            for (String name : names) {
                final ComponentName cn = ComponentName.unflattenFromString(name);
                if (cn != null) {
                    if (TextUtils.equals(pkgName, cn.getPackageName())) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private void handleIntent() {
        Intent intent = getIntent();
        if (intent.hasExtra(EXTRA_AUTHORIZATION_INTENT) && mCurrentAuthorizationIntent == null) {
            mCurrentAuthorizationIntent = intent.getParcelableExtra(EXTRA_AUTHORIZATION_INTENT);
            startActivityForResult(mCurrentAuthorizationIntent, REQUEST_AUTHORIZATION);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();

        List<String> permissionsToRequest = new ArrayList<>();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            permissionsToRequest.add(Manifest.permission.POST_NOTIFICATIONS);
        }
        if (ContextCompat.checkSelfPermission(this, PERMISSION_CAR_VENDOR_EXTENSION)
                != PackageManager.PERMISSION_GRANTED) {
            permissionsToRequest.add(PERMISSION_CAR_VENDOR_EXTENSION);
        }
        // Ask once per visit. The answer triggers onResume again, so asking every time would
        // never end once a permission has been refused for good.
        if (!permissionsToRequest.isEmpty() && !mPermissionsRequested) {
            mPermissionsRequested = true;
            ActivityCompat.requestPermissions(this,
                    permissionsToRequest.toArray(new String[0]),
                    REQUEST_PERMISSIONS);
            return;
        }

        CarStatsClient.requestPermissions(this);

        if (checkGooglePlayServicesAvailable()) {
            haveGooglePlayServices();
        }
        checkLocationPermissions();
    }

    void showGooglePlayServicesAvailabilityErrorDialog(final int connectionStatusCode) {
        runOnUiThread(new Runnable() {
            public void run() {
                Dialog dialog = GoogleApiAvailability.getInstance().getErrorDialog(
                        SettingsActivity.this, connectionStatusCode, REQUEST_GOOGLE_PLAY_SERVICES);
                dialog.show();
            }
        });
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        switch (requestCode) {
            case REQUEST_GOOGLE_PLAY_SERVICES:
                if (resultCode == Activity.RESULT_OK) {
                    haveGooglePlayServices();
                } else {
                    checkGooglePlayServicesAvailable();
                }
                break;

            case REQUEST_AUTHORIZATION:
                mCurrentAuthorizationIntent = null;
                if (resultCode != Activity.RESULT_OK) {
                    chooseAccountIfNeeded();
                }
                break;

            case REQUEST_ACCOUNT_PICKER:
                if (resultCode == Activity.RESULT_OK && data != null && data.getExtras() != null) {
                    String accountName = data.getExtras().getString(AccountManager.KEY_ACCOUNT_NAME);
                    if (accountName != null) {
                        mCredential.setSelectedAccountName(accountName);
                        SharedPreferences settings = PreferenceManager.getDefaultSharedPreferences(this);
                        SharedPreferences.Editor editor = settings.edit();
                        editor.putString(App.PREF_ACCOUNT_NAME, accountName);
                        editor.apply();
                    }
                }
                break;
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        switch (requestCode) {
            case REQUEST_ACCOUNTS_PERMISSION:
                if (grantResults.length == 1 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                    chooseAccountIfNeeded();
                } else {
                    SharedPreferences settings = PreferenceManager.getDefaultSharedPreferences(this);
                    SharedPreferences.Editor editor = settings.edit();
                    editor.putBoolean(LogUploadService.PREF_BIGQUERY_ENABLED, false);
                    editor.apply();
                }
                break;
            case REQUEST_LOCATION_PERMISSION:
                if (grantResults.length > 0 && grantResults[0] != PackageManager.PERMISSION_GRANTED) {
                    Toast.makeText(getApplicationContext(),
                            R.string.location_permission_denied_toast, Toast.LENGTH_LONG).show();
                    SharedPreferences settings = PreferenceManager.getDefaultSharedPreferences(this);
                    SharedPreferences.Editor editor = settings.edit();
                    editor.putBoolean(PREF_LOCATION, false);
                    editor.apply();
                    editor.commit();
                }
                break;
        }
    }

    /** Check that Google Play services APK is installed and up to date. */
    private boolean checkGooglePlayServicesAvailable() {
        GoogleApiAvailability availability = GoogleApiAvailability.getInstance();
        final int connectionStatusCode = availability.isGooglePlayServicesAvailable(this);
        if (availability.isUserResolvableError(connectionStatusCode)) {
            showGooglePlayServicesAvailabilityErrorDialog(connectionStatusCode);
            return false;
        }
        return true;
    }

    private void haveGooglePlayServices() {
        chooseAccountIfNeeded();
    }

    void checkLocationPermissions() {
        SharedPreferences preferences = PreferenceManager.getDefaultSharedPreferences(this);
        if (preferences.getBoolean(PREF_LOCATION, false)) {
            List<String> permissionsToRequest = new ArrayList<>();
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                    != PackageManager.PERMISSION_GRANTED) {
                // Android 12 and later ignore a request for precise location on its own.
                permissionsToRequest.add(Manifest.permission.ACCESS_FINE_LOCATION);
                permissionsToRequest.add(Manifest.permission.ACCESS_COARSE_LOCATION);
            }
            if (!permissionsToRequest.isEmpty()) {
                ActivityCompat.requestPermissions(this,
                        permissionsToRequest.toArray(new String[0]),
                        REQUEST_LOCATION_PERMISSION);
            }
        }
    }

    void chooseAccount() {
        if (!checkAccountsPermission()) {
            return;
        }
        startActivityForResult(mCredential.newChooseAccountIntent(), REQUEST_ACCOUNT_PICKER);
    }

    void chooseAccountIfNeeded() {
        SharedPreferences preferences = PreferenceManager.getDefaultSharedPreferences(this);
        if (!preferences.getBoolean(LogUploadService.PREF_BIGQUERY_ENABLED, false)) {
            return;
        }
        if (!checkAccountsPermission()) {
            return;
        }
        if (mCredential.getSelectedAccountName() == null) {
            chooseAccount();
        }
    }

    private boolean checkAccountsPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.GET_ACCOUNTS)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(SettingsActivity.this,
                    new String[] {Manifest.permission.GET_ACCOUNTS},
                    REQUEST_ACCOUNTS_PERMISSION);
            return false;
        }
        return true;
    }

}
