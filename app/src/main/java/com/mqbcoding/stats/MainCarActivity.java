package com.mqbcoding.stats;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.preference.PreferenceManager;

import com.google.android.apps.auto.sdk.CarActivity;
import com.google.android.apps.auto.sdk.DrawerCallback;
import com.google.android.apps.auto.sdk.DrawerController;
import com.google.android.apps.auto.sdk.MenuAdapter;
import com.google.android.apps.auto.sdk.MenuItem;

import static android.view.View.SYSTEM_UI_FLAG_FULLSCREEN;
import static android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION;
import static android.view.View.SYSTEM_UI_FLAG_IMMERSIVE;
import static android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY;

public class MainCarActivity extends CarActivity {
    private static final String CURRENT_PAGE_KEY = "app_current_page";
    private static final String VERSION_KEY = "app_version";

    private SharedPreferences preferences;
    private String selectedBackground;
    private String selectedTheme;
    private CarPages mPages;
    private final SharedPreferences.OnSharedPreferenceChangeListener preferenceChangeListener =
            (sharedPreferences, key) -> preferenceChangeHandler();

    @Override
    public void onResume() {
        preferences.registerOnSharedPreferenceChangeListener(preferenceChangeListener);
        preferenceChangeHandler();
    }

    @Override
    public void onPause() {
        preferences.unregisterOnSharedPreferenceChangeListener(preferenceChangeListener);
    }

    private void preferenceChangeHandler() {
        String readedBackground = preferences.getString("selectedBackground", "Black");
        if (!readedBackground.equals(selectedBackground)) {
            selectedBackground = readedBackground;
            findViewById(R.id.car_screen).setBackground(CarLook.background(this, selectedBackground));
        }

        String readedTheme = preferences.getString("selectedTheme", "VW GTI");
        if (!readedTheme.equals(selectedTheme)) {
            selectedTheme = readedTheme;
            setTheme(CarLook.themeStyle(selectedTheme));
            if (mPages != null) {
                mPages.redraw();
            }

            this.c().getDecorView().setSystemUiVisibility(
                    SYSTEM_UI_FLAG_FULLSCREEN |
                            SYSTEM_UI_FLAG_HIDE_NAVIGATION |
                            SYSTEM_UI_FLAG_IMMERSIVE | SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
            setIgnoreConfigChanges(0xFFFF);
        }
    }

    @Override
    public void onCreate(Bundle bundle) {
        // Another version may have had screens that no longer exist.
        if (bundle != null && bundle.getInt(VERSION_KEY) != BuildConfig.VERSION_CODE) {
            bundle = null;
        }
        super.onCreate(bundle);
        setTheme(CarLook.themeStyle("VW GTI"));
        setContentView(R.layout.activity_car_main);
        preferences = PreferenceManager.getDefaultSharedPreferences(this);
        preferenceChangeHandler();
        mPages = new CarPages(getSupportFragmentManager(), findViewById(R.id.car_screen),
                bundle == null ? CarPages.first(preferences) : bundle.getInt(CURRENT_PAGE_KEY));

        getCarUiController().getStatusBarController().hideTitle();
        switchOffMenu();
    }

    /** Everything is on the pages. The library always has a drawer, so it is empty and closes itself. */
    private void switchOffMenu() {
        getCarUiController().getMenuController().setRootMenuAdapter(new MenuAdapter() {
            @Override
            public int getMenuItemCount() {
                return 0;
            }

            @Override
            public MenuItem getMenuItem(int i) {
                throw new IndexOutOfBoundsException();
            }
        });
        getCarUiController().getMenuController().hideMenuButton();
        DrawerController drawer = getCarUiController().getDrawerController();
        drawer.setDrawerCallback(new DrawerCallback() {
            @Override
            public void onDrawerOpening() {
                drawer.closeDrawer();
            }

            @Override
            public void onDrawerOpened() {
                drawer.closeDrawer();
            }
        });
    }

    @Override
    public void onSaveInstanceState(Bundle bundle) {
        bundle.putInt(CURRENT_PAGE_KEY, mPages.page());
        bundle.putInt(VERSION_KEY, BuildConfig.VERSION_CODE);
        super.onSaveInstanceState(bundle);
    }
}
