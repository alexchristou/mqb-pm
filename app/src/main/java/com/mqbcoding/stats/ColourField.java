package com.mqbcoding.stats;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;

/** All bright colours: from side to side the colour, from top to bottom from pale to full. */
public class ColourField extends View {
    interface Listener {
        void onColour(int colour);
    }

    private final Paint mAcross = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mDown = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mMark = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float mDensity = getResources().getDisplayMetrics().density;
    private final float[] mHsv = {0, 1, 1};
    private Listener mListener;

    public ColourField(Context context, AttributeSet attrs) {
        super(context, attrs);
        setFocusable(true);
        mMark.setStyle(Paint.Style.STROKE);
    }

    void setListener(Listener listener) {
        mListener = listener;
    }

    void setColour(int colour) {
        Color.colorToHSV(colour, mHsv);
        mHsv[2] = 1;
        invalidate();
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        int[] hues = new int[7];
        for (int i = 0; i < hues.length; i++) {
            hues[i] = Color.HSVToColor(new float[]{i * 60 % 360, 1, 1});
        }
        mAcross.setShader(new LinearGradient(0, 0, width, 0, hues, null, Shader.TileMode.CLAMP));
        mDown.setShader(new LinearGradient(0, 0, 0, height, Color.WHITE, 0x00FFFFFF, Shader.TileMode.CLAMP));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float corner = 12 * mDensity;
        canvas.drawRoundRect(0, 0, getWidth(), getHeight(), corner, corner, mAcross);
        canvas.drawRoundRect(0, 0, getWidth(), getHeight(), corner, corner, mDown);
        float radius = 12 * mDensity;
        float x = Math.max(radius, Math.min(getWidth() - radius, mHsv[0] / 360 * getWidth()));
        float y = Math.max(radius, Math.min(getHeight() - radius, mHsv[1] * getHeight()));
        mMark.setColor(Color.BLACK);
        mMark.setStrokeWidth((isFocused() ? 7 : 5) * mDensity);
        canvas.drawCircle(x, y, radius - 3 * mDensity, mMark);
        mMark.setColor(Color.WHITE);
        mMark.setStrokeWidth(3 * mDensity);
        canvas.drawCircle(x, y, radius - 3 * mDensity, mMark);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            getParent().requestDisallowInterceptTouchEvent(true);
        } else if (event.getActionMasked() == MotionEvent.ACTION_UP) {
            performClick();
        }
        move(event.getX() / getWidth() * 360, event.getY() / getHeight());
        return true;
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    @Override
    public boolean onKeyDown(int key, KeyEvent event) {
        switch (key) {
            case KeyEvent.KEYCODE_DPAD_LEFT:
                move(mHsv[0] - 5, mHsv[1]);
                return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                move(mHsv[0] + 5, mHsv[1]);
                return true;
            default:
                return super.onKeyDown(key, event);
        }
    }

    private void move(float hue, float strength) {
        // 360 is red again and would jump to the other side.
        mHsv[0] = Math.max(0, Math.min(359, hue));
        mHsv[1] = Math.max(0, Math.min(1, strength));
        invalidate();
        if (mListener != null) {
            mListener.onColour(Color.HSVToColor(mHsv));
        }
    }
}
