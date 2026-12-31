package com.mqbcoding.stats;

import android.content.SharedPreferences;
import android.view.View;

import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;
import androidx.lifecycle.Lifecycle;

import java.util.Arrays;

/**
 * The four pages of the car screen, side by side and round again at the ends. They stay loaded, so
 * the stopwatch, the highest values and the graphs go on while another page is open.
 */
final class CarPages {
    private static final String[] TAGS = {"car", "dashboard", "readings", "stopwatch"};
    static final int CAR = 0;
    static final int GAUGES = 1;
    static final int STATS = 2;
    static final int STOPWATCH = 3;

    private final FragmentManager mFragments;
    private final PageDots mDots;
    private int mPage;

    CarPages(FragmentManager fragments, View screen, int page) {
        mFragments = fragments;
        mDots = screen.findViewById(R.id.pageDots);
        SwipeLayout swipe = screen.findViewById(R.id.car_screen);
        swipe.setPage(screen.findViewById(R.id.fragment_container));
        swipe.setListener(step -> open((mPage + step + TAGS.length) % TAGS.length));
        swipe.setKeeper((x, y) -> mPage == CAR
                && ((Car3dFragment) mFragments.findFragmentByTag(TAGS[CAR])).turnsCar(x, y));
        mDots.setListener(to -> {
            if (to != mPage || hasDetails()) {
                swipe.slide(to < mPage ? -1 : 1, () -> open(to));
            }
        });

        Fragment[] pages = {new Car3dFragment(), new DashboardFragment(), new ReadingsViewFragment(), new StopwatchFragment()};
        FragmentTransaction change = mFragments.beginTransaction();
        for (int i = 0; i < TAGS.length; i++) {
            // After a restart the fragment manager brings its own back.
            if (mFragments.findFragmentByTag(TAGS[i]) == null) {
                change.add(R.id.fragment_container, pages[i], TAGS[i]);
            }
        }
        change.commitNow();
        mDots.setDay(CarLook.isDay(screen.getContext()));
        open(page >= 0 && page < TAGS.length ? page : CAR);
    }

    /** The page that opens first, as chosen on the phone. */
    static int first(SharedPreferences stored) {
        return Math.max(CAR, Arrays.asList(TAGS).indexOf(stored.getString("firstPage", TAGS[CAR])));
    }

    int page() {
        return mPage;
    }

    /** The details of one reading are on top of the stats. */
    private boolean hasDetails() {
        return mFragments.getBackStackEntryCount() > 0;
    }

    void open(int page) {
        if (mFragments.isStateSaved()) {
            return;
        }
        if (hasDetails()) {
            mFragments.popBackStackImmediate();
        }
        mPage = page;
        FragmentTransaction change = mFragments.beginTransaction();
        for (int i = 0; i < TAGS.length; i++) {
            Fragment fragment = mFragments.findFragmentByTag(TAGS[i]);
            if (i == page) {
                change.show(fragment);
            } else {
                change.hide(fragment);
            }
            if (i == STATS || i == CAR) {
                // One builds its list again four times a second and the other draws in 3D, which nobody
                // sees while they are hidden.
                change.setMaxLifecycle(fragment, i == page ? Lifecycle.State.RESUMED : Lifecycle.State.STARTED);
            }
        }
        change.commitNow();
        mDots.select(page);
        mDots.setLow(page == CAR);
    }

    /**
     * Creates the views again, for another theme or for light and dark. The 3D page has nothing of the
     * theme and takes seconds to load, so it only changes its colours.
     */
    void redraw() {
        if (mFragments.isStateSaved()) {
            return;
        }
        if (hasDetails()) {
            mFragments.popBackStackImmediate();
        }
        FragmentTransaction off = mFragments.beginTransaction();
        FragmentTransaction on = mFragments.beginTransaction();
        for (int i = CAR + 1; i < TAGS.length; i++) {
            off.detach(mFragments.findFragmentByTag(TAGS[i]));
            on.attach(mFragments.findFragmentByTag(TAGS[i]));
        }
        off.commitNow();
        on.commitNow();
        ((Car3dFragment) mFragments.findFragmentByTag(TAGS[CAR])).showLook();
        mDots.setDay(CarLook.isDay(mDots.getContext()));
    }
}
