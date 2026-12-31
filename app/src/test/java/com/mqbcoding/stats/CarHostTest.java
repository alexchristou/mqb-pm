package com.mqbcoding.stats;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.os.Parcelable;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentController;
import androidx.fragment.app.FragmentHostCallback;
import androidx.fragment.app.FragmentManager;
import androidx.preference.PreferenceManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.util.List;

/**
 * Runs the real car screens in a host like the one inside the Android Auto SDK: it is not an
 * activity and it uses the old FragmentController calls.
 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 35, application = android.app.Application.class, qualifiers = "w800dp-h480dp-land-mdpi")
public class CarHostTest {
    private static final String[] TAGS = {"dashboard", "readings", "stopwatch", "credits"};

    private Context mContext;
    private FrameLayout mWindow;
    private FragmentController mFragments;
    private SharedPreferences mStored;

    private final class Host extends FragmentHostCallback<Object> {
        Host() {
            super(mContext, new Handler(Looper.getMainLooper()), 0);
        }

        @Override
        public Object onGetHost() {
            return CarHostTest.this;
        }

        @NonNull
        @Override
        public LayoutInflater onGetLayoutInflater() {
            return LayoutInflater.from(mContext).cloneInContext(mContext);
        }

        @Nullable
        @Override
        public View onFindViewById(int id) {
            return mWindow.findViewById(id);
        }

        @Override
        public boolean onHasView() {
            return true;
        }
    }

    @Before
    public void prepare() {
        for (SettingsScreen screen : SettingsScreen.values()) {
            PreferenceManager.setDefaultValues(RuntimeEnvironment.getApplication(), screen.xml, true);
        }
        // No telemetry here: the screens have to cope with a service that has not connected.
        Shadows.shadowOf(RuntimeEnvironment.getApplication()).declareComponentUnbindable(
                new ComponentName(RuntimeEnvironment.getApplication(), CarStatsService.class));
        Shadows.shadowOf(RuntimeEnvironment.getApplication()).setUnbindServiceCallsOnServiceDisconnected(false);
        mStored = PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
        mStored.edit().putString("selectedTheme", "Skoda vRS").putString("selectedFont", "skoda")
                .putString("selectedBackground", "background_incar_skoda").putBoolean("stagingActive", false).commit();
    }

    @After
    public void stop() {
        mFragments.dispatchDestroy();
    }

    @SuppressWarnings("deprecation")
    private void start(Parcelable state) {
        mContext = new ContextThemeWrapper(RuntimeEnvironment.getApplication(), R.style.AppTheme_VolkswagenGTI);
        mContext.getTheme().applyStyle(R.style.AppTheme_SkodavRS, true);
        mWindow = (FrameLayout) LayoutInflater.from(mContext).inflate(R.layout.activity_car_main, null);
        mFragments = FragmentController.createController(new Host());
        mFragments.attachHost(null);
        if (state != null) {
            mFragments.restoreAllState(state, (List<Fragment>) null);
        }
        mFragments.dispatchCreate();
        if (state == null) {
            Fragment[] screens = {new DashboardFragment(), new ReadingsViewFragment(),
                    new StopwatchFragment(), new CreditsFragment()};
            for (int i = 0; i < screens.length; i++) {
                manager().beginTransaction().add(R.id.fragment_container, screens[i], TAGS[i])
                        .detach(screens[i]).commitNow();
            }
            manager().beginTransaction().attach(screens[0]).commitNow();
        }
        mFragments.dispatchActivityCreated();
        mFragments.noteStateNotSaved();
        mFragments.execPendingActions();
        mFragments.dispatchStart();
        mFragments.dispatchResume();
        settle();
    }

    private FragmentManager manager() {
        return mFragments.getSupportFragmentManager();
    }

    private void settle() {
        mFragments.execPendingActions();
        // Lay out before animations run, as a real window does.
        layOut();
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(2));
        layOut();
    }

    private void layOut() {
        mWindow.measure(View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(384, View.MeasureSpec.EXACTLY));
        mWindow.layout(0, 0, 800, 384);
    }

    private void switchTo(String from, String to) {
        manager().beginTransaction().detach(manager().findFragmentByTag(from))
                .attach(manager().findFragmentByTag(to)).commit();
        settle();
        assertTrue(to, manager().findFragmentByTag(to).isResumed());
    }

    @Test
    public void everyScreenOpensAndComesBack() throws Exception {
        start(null);
        switchTo("dashboard", "readings");
        switchTo("readings", "stopwatch");
        Screens.save("host-stopwatch", mWindow);
        switchTo("stopwatch", "credits");
        mStored.edit().putBoolean("d2_active", true).commit();
        switchTo("credits", "dashboard");
        Screens.save("host-dashboard", mWindow);
    }

    @Test
    @SuppressWarnings("deprecation")
    public void screensSurviveARestart() {
        start(null);
        mFragments.dispatchPause();
        mFragments.dispatchStop();
        Parcelable state = mFragments.saveAllState();
        mFragments.dispatchDestroy();
        start(state);
        assertTrue(manager().findFragmentByTag("dashboard").isResumed());
        switchTo("dashboard", "credits");
    }

    @Test
    public void arrowsShowOnlyWhenThereIsSomewhereToGo() {
        start(null);
        View next = mWindow.findViewById(R.id.imageButton3);
        assertEquals(View.INVISIBLE, next.getVisibility());
        mStored.edit().putBoolean("d3_active", true).commit();
        settle();
        assertEquals(View.VISIBLE, next.getVisibility());
        next.performClick();
        settle();
        assertEquals("Performance monitor 3", title());
        // Switched off on the phone while it is on the car screen.
        mStored.edit().putBoolean("d3_active", false).commit();
        settle();
        assertEquals("Performance monitor 1", title());
        assertEquals(View.INVISIBLE, next.getVisibility());
    }

    private String title() {
        return ((android.widget.TextView) mWindow.findViewById(R.id.textTitle)).getText().toString();
    }

    @Test
    public void allThreeGaugesLineUp() {
        start(null);
        View left = mWindow.findViewById(R.id.constraintClockLeft);
        // Below the title, not half off the screen.
        assertEquals(90f, mWindow.findViewById(R.id.include).getY(), 0.5f);
        assertEquals(mWindow.findViewById(R.id.constraintClockCenter).getTop(), left.getTop());
        assertEquals(mWindow.findViewById(R.id.constraintClockRight).getTop(), left.getTop());
    }
}
