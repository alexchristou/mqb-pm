package com.mqbcoding.stats;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Build;
import android.util.AttributeSet;
import android.view.View;
import android.widget.LinearLayout;

/**
 * One dot for each page. They can be tapped and chosen with a rotary knob, for cars that do not
 * pass on swipes. The band keeps them visible on every background.
 */
public class PageDots extends LinearLayout {
    interface Listener {
        void onDot(int page);
    }

    static final int HEIGHT_DP = 74;
    private static final int WIDTH_DP = 44;
    private static final int[] NAMES = {
            R.string.car3d_title, R.string.ui_tab_gauges, R.string.car_stats, R.string.activity_stopwatch_title};

    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float mDensity = getResources().getDisplayMetrics().density;
    private Listener mListener;
    private boolean mLow;
    private boolean mDay;

    public PageDots(Context context, AttributeSet attrs) {
        super(context, attrs);
        setWillNotDraw(false);
        for (int i = 0; i < NAMES.length; i++) {
            int page = i;
            Dot dot = new Dot(context);
            dot.setContentDescription(context.getString(NAMES[i]));
            dot.setOnClickListener(v -> {
                if (mListener != null) {
                    mListener.onDot(page);
                }
            });
            addView(dot, new LayoutParams(Math.round(WIDTH_DP * mDensity), Math.round(HEIGHT_DP * mDensity)));
        }
    }

    void setListener(Listener listener) {
        mListener = listener;
    }

    void select(int page) {
        for (int i = 0; i < getChildCount(); i++) {
            getChildAt(i).setSelected(i == page);
        }
    }

    /** The 3D page has readings where the dots are on other pages, and only a narrow strip below them. */
    void setLow(boolean low) {
        mLow = low;
        drawAgain();
    }

    void setDay(boolean day) {
        mDay = day;
        drawAgain();
    }

    private void drawAgain() {
        invalidate();
        for (int i = 0; i < getChildCount(); i++) {
            getChildAt(i).invalidate();
        }
    }

    private float middle() {
        return mLow ? getHeight() - 11 * mDensity : getHeight() / 2f;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float half = (mLow ? 10 : 16) * mDensity;
        float middle = middle();
        mPaint.setColor(mDay ? 0xE6FFFFFF : 0xCC16161A);
        canvas.drawRoundRect(4 * mDensity, middle - half, getWidth() - 4 * mDensity, middle + half, half, half, mPaint);
    }

    private final class Dot extends View {
        private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float mDensity = getResources().getDisplayMetrics().density;

        Dot(Context context) {
            super(context);
            setFocusable(true);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                setDefaultFocusHighlightEnabled(false);
            }
        }

        @Override
        protected void drawableStateChanged() {
            super.drawableStateChanged();
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float x = getWidth() / 2f;
            float y = middle();
            if (isPressed()) {
                mPaint.setStyle(Paint.Style.FILL);
                mPaint.setColor(mDay ? 0xFFB4BEC5 : 0xFF6A6E78);
                canvas.drawCircle(x, y, (mLow ? 10 : 16) * mDensity, mPaint);
            }
            if (isFocused()) {
                mPaint.setStyle(Paint.Style.STROKE);
                mPaint.setStrokeWidth((mLow ? 2 : 3) * mDensity);
                mPaint.setColor(mDay ? 0xFF14181B : 0xFFFFFFFF);
                canvas.drawCircle(x, y, (mLow ? 9 : 14) * mDensity, mPaint);
            }
            mPaint.setStyle(Paint.Style.FILL);
            mPaint.setColor(isSelected() ? (mDay ? 0xFF14181B : 0xFFFFFFFF) : (mDay ? 0xFF77828A : 0xFFA6A6AE));
            canvas.drawCircle(x, y, (isSelected() ? (mLow ? 6 : 7) : 4.5f) * mDensity, mPaint);
        }
    }
}
