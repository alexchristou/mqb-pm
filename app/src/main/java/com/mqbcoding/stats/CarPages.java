package com.mqbcoding.stats;

import android.view.View;

import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;
import androidx.lifecycle.Lifecycle;

/**
 * The three pages of the car screen, side by side and round again at the ends. They stay loaded, so
 * the stopwatch, the highest values and the graphs go on while another page is open.
 */
final class CarPages {
    private static final String[] TAGS = {"dashboard", "readings", "stopwatch"};
    static final int GAUGES = 0;
    static final int STATS = 1;
    static final int STOPWATCH = 2;

    private final FragmentManager mFragments;
    private final PageDots mDots;
    private int mPage;

    CarPages(FragmentManager fragments, View screen, int page) {
        mFragments = fragments;
        mDots = screen.findViewById(R.id.pageDots);
        SwipeLayout swipe = screen.findViewById(R.id.car_screen);
        swipe.setPage(screen.findViewById(R.id.fragment_container));
        swipe.setListener(step -> open((mPage + step + TAGS.length) % TAGS.length));
        mDots.setListener(to -> {
            if (to != mPage || hasDetails()) {
                swipe.slide(to < mPage ? -1 : 1, () -> open(to));
            }
        });

        Fragment[] pages = {new DashboardFragment(), new ReadingsViewFragment(), new StopwatchFragment()};
        FragmentTransaction change = mFragments.beginTransaction();
        for (int i = 0; i < TAGS.length; i++) {
            // After a restart the fragment manager brings its own back.
            if (mFragments.findFragmentByTag(TAGS[i]) == null) {
                change.add(R.id.fragment_container, pages[i], TAGS[i]);
            }
        }
        change.commitNow();
        open(page >= 0 && page < TAGS.length ? page : GAUGES);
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
            if (i == STATS) {
                // The list is built again four times a second, which nobody sees while it is hidden.
                change.setMaxLifecycle(fragment, i == page ? Lifecycle.State.RESUMED : Lifecycle.State.STARTED);
            }
        }
        change.commitNow();
        mDots.select(page);
    }

    /** Creates the views again, for another theme. */
    void redraw() {
        if (mFragments.isStateSaved()) {
            return;
        }
        if (hasDetails()) {
            mFragments.popBackStackImmediate();
        }
        FragmentTransaction off = mFragments.beginTransaction();
        FragmentTransaction on = mFragments.beginTransaction();
        for (String tag : TAGS) {
            off.detach(mFragments.findFragmentByTag(tag));
            on.attach(mFragments.findFragmentByTag(tag));
        }
        off.commitNow();
        on.commitNow();
    }
}
