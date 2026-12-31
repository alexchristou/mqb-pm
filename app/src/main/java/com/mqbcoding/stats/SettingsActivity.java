package com.mqbcoding.stats;

import android.Manifest;
import android.accounts.AccountManager;
import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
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
    private static final String STATE_VERSION = "version";

    private AppBarLayout mAppBar;
    private CollapsingToolbarLayout mCollapsingBar;
    private MaterialToolbar mToolbar;
    private BottomNavigationView mBottomNav;
    private OnBackPressedCallback mBack;
    private SettingsScreen mScreen;

    private final SharedPreferences.OnSharedPreferenceChangeListener mUploadListener = (preferences, key) -> {
        if (LogUploadService.PREF_BIGQUERY_ENABLED.equals(key)) {
            chooseAccountIfNeeded();
        }
    };

    private CarPreview mPreview;
    private final SharedPreferences.OnSharedPreferenceChangeListener mPreviewListener =
            (preferences, key) -> mPreview.show(preferences, mScreen);

    @Override
    public void onCreate(Bundle savedInstanceState) {
        DynamicColors.applyToActivityIfAvailable(this);
        EdgeToEdge.enable(this);
        // Another version may have had screens that no longer exist.
        if (savedInstanceState != null && savedInstanceState.getInt(STATE_VERSION) != BuildConfig.VERSION_CODE) {
            savedInstanceState = null;
        }
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_settings);
        setUpScreens(savedInstanceState);

        App app = (App) getApplication();
        mCredential = app.getGoogleCredential();
        PreferenceManager.getDefaultSharedPreferences(this)
                .registerOnSharedPreferenceChangeListener(mUploadListener);
        PreferenceManager.getDefaultSharedPreferences(this)
                .registerOnSharedPreferenceChangeListener(mPreviewListener);

        handleIntent();
    }

    @Override
    protected void onDestroy() {
        PreferenceManager.getDefaultSharedPreferences(this)
                .unregisterOnSharedPreferenceChangeListener(mUploadListener);
        PreferenceManager.getDefaultSharedPreferences(this)
                .unregisterOnSharedPreferenceChangeListener(mPreviewListener);
        super.onDestroy();
    }

    private void setUpScreens(@Nullable Bundle state) {
        mAppBar = findViewById(R.id.app_bar);
        mCollapsingBar = findViewById(R.id.collapsing_bar);
        mToolbar = findViewById(R.id.toolbar);
        mBottomNav = findViewById(R.id.bottom_nav);
        View preview = findViewById(R.id.car_preview);
        mPreview = new CarPreview(preview, key ->
                ((SettingsFragment) getSupportFragmentManager().findFragmentByTag(mScreen.name())).pick(key));
        if (getResources().getConfiguration().screenHeightDp < 480) {
            // On its side a phone has no room for both, so there it scrolls away and comes back.
            ((AppBarLayout.LayoutParams) preview.getLayoutParams()).setScrollFlags(
                    AppBarLayout.LayoutParams.SCROLL_FLAG_SCROLL | AppBarLayout.LayoutParams.SCROLL_FLAG_ENTER_ALWAYS);
            ((AppBarLayout.LayoutParams) mCollapsingBar.getLayoutParams()).setScrollFlags(
                    AppBarLayout.LayoutParams.SCROLL_FLAG_SCROLL);
        }

        // The bars look after top and bottom themselves. This keeps the sides clear of cut-outs.
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.settings_root), (view, insets) -> {
            Insets sides = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(sides.left, 0, sides.right, 0);
            return insets;
        });

        mBack = new OnBackPressedCallback(false) {
            @Override
            public void handleOnBackPressed() {
                showScreen(mScreen.isInsideMore() ? SettingsScreen.MORE : SettingsScreen.CONTENT);
            }
        };
        getOnBackPressedDispatcher().addCallback(this, mBack);
        showScreen(state == null ? SettingsScreen.CONTENT
                : SettingsScreen.valueOf(state.getString(STATE_SCREEN, SettingsScreen.CONTENT.name())));

        mBottomNav.setOnItemSelectedListener(item -> {
            if (item.getItemId() == mScreen.tab) {
                return true;
            }
            if (item.getItemId() == R.id.tab_content) {
                showScreen(SettingsScreen.CONTENT);
            } else if (item.getItemId() == R.id.tab_style) {
                showScreen(SettingsScreen.STYLE);
            } else if (item.getItemId() == R.id.tab_alerts) {
                showScreen(SettingsScreen.ALERTS);
            } else {
                showScreen(SettingsScreen.MORE);
            }
            return true;
        });
        mBottomNav.setOnItemReselectedListener(item -> {
            if (mScreen.isInsideMore()) {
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
        mPreview.show(PreferenceManager.getDefaultSharedPreferences(this), screen);
        mBottomNav.getMenu().findItem(screen.tab).setChecked(true);
        boolean inside = screen.isInsideMore();
        mToolbar.setNavigationIcon(inside ? AppCompatResources.getDrawable(this, R.drawable.ui_ic_back) : null);
        mToolbar.setNavigationContentDescription(inside ? getString(R.string.ui_back) : null);
        mToolbar.setNavigationOnClickListener(inside ? v -> showScreen(SettingsScreen.MORE) : null);
        mBack.setEnabled(screen != SettingsScreen.CONTENT);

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
        state.putInt(STATE_VERSION, BuildConfig.VERSION_CODE);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent();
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
