package com.mqbcoding.stats;

import android.content.ComponentName;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.View;

import androidx.fragment.app.FragmentActivity;

/** The car pages in an ordinary window, for tests without Android Auto. Not in release builds. */
public class TestCarActivity extends FragmentActivity {
    private CarPages mPages;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getTheme().applyStyle(CarLook.themeStyle("Skoda vRS"), true);
        setContentView(R.layout.activity_car_main);
        TestCarData.scene = getIntent().getStringExtra("scene");
        // Off until this window needs it, so that nothing else in a debug build gets made-up data.
        getPackageManager().setComponentEnabledSetting(new ComponentName(this, TestCarData.class),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP);
        View screen = findViewById(R.id.car_screen);
        screen.setBackground(CarLook.background(this, "background_incar_skoda"));
        mPages = new CarPages(getSupportFragmentManager(), screen, state == null ? CarPages.CAR : state.getInt("page"));
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        state.putInt("page", mPages.page());
        super.onSaveInstanceState(state);
    }
}
