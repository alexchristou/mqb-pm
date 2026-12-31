package com.mqbcoding.stats;

import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;


/** Lets the driver swipe left and right between pages. Taps and scrolling up and down still reach the page. */
public class SwipeLayout extends FrameLayout {
    interface Listener {
        /** @param step 1 for the next page, -1 for the previous one */
        void onSwipe(int step);
    }

    interface Keeper {
        /** @return whether the page itself uses a drag that starts here */
        boolean keeps(float x, float y);
    }

    private static final int MIN_FLING_DP = 400;

    private final int mSlop;
    private Listener mListener;
    private Keeper mKeeper = (x, y) -> false;
    private View mPage;
    private VelocityTracker mVelocity;
    private float mDownX;
    private float mDownY;
    private boolean mDragging;
    private boolean mRejected;
    private boolean mChanging;

    public SwipeLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
        mSlop = ViewConfiguration.get(context).getScaledTouchSlop();
    }

    /** What moves. The background and the dots stay where they are. */
    void setPage(View page) {
        mPage = page;
    }

    void setListener(Listener listener) {
        mListener = listener;
    }

    void setKeeper(Keeper keeper) {
        mKeeper = keeper;
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent event) {
        return track(event) && mDragging;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        // A finger that comes down on an empty part of the page arrives here without being intercepted.
        return track(event) || super.onTouchEvent(event);
    }

    private boolean track(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            mDragging = false;
            mRejected = mListener == null || mChanging || mKeeper.keeps(event.getX(), event.getY());
            mDownX = event.getX();
            mDownY = event.getY();
            forgetVelocity();
            mVelocity = VelocityTracker.obtain();
        }
        if (mRejected || mVelocity == null) {
            return false;
        }
        mVelocity.addMovement(event);
        float dx = event.getX() - mDownX;
        float dy = event.getY() - mDownY;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_MOVE:
                follow(dx, dy);
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                mRejected = true;
                settle();
                break;
            case MotionEvent.ACTION_UP:
                follow(dx, dy);
                if (mDragging) {
                    finish(dx);
                }
                forgetVelocity();
                break;
            case MotionEvent.ACTION_CANCEL:
                settle();
                forgetVelocity();
                break;
        }
        return true;
    }

    private void follow(float dx, float dy) {
        if (!mDragging) {
            if (Math.abs(dy) > mSlop && Math.abs(dy) >= Math.abs(dx)) {
                mRejected = true;
                return;
            }
            if (Math.abs(dx) <= mSlop || Math.abs(dx) < 1.5f * Math.abs(dy)) {
                return;
            }
            mDragging = true;
            if (getParent() != null) {
                getParent().requestDisallowInterceptTouchEvent(true);
            }
        }
        mPage.setTranslationX(dx);
    }

    private void finish(float dx) {
        mVelocity.computeCurrentVelocity(1000);
        float speed = mVelocity.getXVelocity();
        boolean flung = Math.abs(speed) > MIN_FLING_DP * getResources().getDisplayMetrics().density
                && speed * dx > 0;
        if (flung || Math.abs(dx) > getWidth() / 6f) {
            int step = dx < 0 ? 1 : -1;
            slide(step, () -> mListener.onSwipe(step));
        } else {
            settle();
        }
    }

    /** Moves the page out, changes it and moves the new one in from the other side. */
    void slide(int step, Runnable change) {
        if (mChanging) {
            return;
        }
        mChanging = true;
        float away = getWidth() / 2f * step;
        mPage.animate().translationX(-away).alpha(0).setDuration(110).withEndAction(() -> {
            change.run();
            mPage.setTranslationX(away);
            mPage.animate().translationX(0).alpha(1).setDuration(150).withEndAction(() -> mChanging = false);
        });
    }

    private void settle() {
        mDragging = false;
        mPage.animate().translationX(0).alpha(1).setDuration(120).withEndAction(null);
    }

    private void forgetVelocity() {
        if (mVelocity != null) {
            mVelocity.recycle();
            mVelocity = null;
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        mPage.animate().withEndAction(null).cancel();
        mPage.setTranslationX(0);
        mPage.setAlpha(1);
        mChanging = false;
        forgetVelocity();
        super.onDetachedFromWindow();
    }
}
