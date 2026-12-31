package com.mqbcoding.stats;

import android.content.res.ColorStateList;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.RippleDrawable;
import android.util.SparseIntArray;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceGroup;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.color.MaterialColors;
import com.google.android.material.shape.MaterialShapeDrawable;
import com.google.android.material.shape.ShapeAppearanceModel;

/** Draws the settings of one group as a single rounded block, the way current Android settings do. */
class RowShapes extends RecyclerView.ItemDecoration {
    private static final int FIRST = 1;
    private static final int LAST = 2;
    private static final int ROW = 4;

    private final PreferenceGroup mScreen;
    private final SparseIntArray mShapes = new SparseIntArray();
    private int mKnownCount = -1;

    private RowShapes(PreferenceGroup screen) {
        mScreen = screen;
    }

    /** One row can come while another goes, so the number of rows does not tell that the groups are different. */
    static void on(RecyclerView list, PreferenceGroup screen) {
        RowShapes shapes = new RowShapes(screen);
        list.addItemDecoration(shapes);
        list.getAdapter().registerAdapterDataObserver(new RecyclerView.AdapterDataObserver() {
            @Override
            public void onChanged() {
                shapes.mKnownCount = -1;
                list.post(list::invalidateItemDecorations);
            }

            @Override
            public void onItemRangeInserted(int start, int count) {
                onChanged();
            }

            @Override
            public void onItemRangeRemoved(int start, int count) {
                onChanged();
            }

            @Override
            public void onItemRangeMoved(int from, int to, int count) {
                onChanged();
            }
        });
    }

    @Override
    public void getItemOffsets(@NonNull Rect out, @NonNull View view, @NonNull RecyclerView parent,
                               @NonNull RecyclerView.State state) {
        RecyclerView.Adapter<?> adapter = parent.getAdapter();
        int position = parent.getChildAdapterPosition(view);
        if (!(adapter instanceof PreferenceGroup.PreferencePositionCallback) || position < 0) {
            return;
        }
        if (mKnownCount != adapter.getItemCount()) {
            mShapes.clear();
            collect(mScreen, (PreferenceGroup.PreferencePositionCallback) adapter);
            mKnownCount = adapter.getItemCount();
        }
        int shape = mShapes.get(position);
        if ((shape & ROW) == 0) {
            return;
        }
        float density = view.getResources().getDisplayMetrics().density;
        out.top = (shape & FIRST) != 0 ? 0 : Math.round(2 * density);
        if (!(view.getTag(R.id.row_shape) instanceof Drawable)
                || view.getBackground() != view.getTag(R.id.row_shape)
                || !Integer.valueOf(shape).equals(view.getTag(R.id.row_shape_kind))) {
            Drawable background = background(view, shape, density);
            view.setBackground(background);
            view.setTag(R.id.row_shape, background);
            view.setTag(R.id.row_shape_kind, shape);
        }
    }

    private void collect(PreferenceGroup group, PreferenceGroup.PreferencePositionCallback positions) {
        int previous = -1;
        for (int i = 0; i <= group.getPreferenceCount(); i++) {
            Preference preference = i < group.getPreferenceCount() ? group.getPreference(i) : null;
            if (preference != null && !preference.isVisible()) {
                // The rows around it belong together.
                continue;
            }
            boolean row = preference != null
                    && !(preference instanceof PreferenceGroup)
                    && !"threeGauges".equals(preference.getKey());
            if (row) {
                int position = positions.getPreferenceAdapterPosition(preference);
                mShapes.put(position, ROW | (previous < 0 ? FIRST : 0));
                previous = position;
            } else {
                if (previous >= 0) {
                    mShapes.put(previous, mShapes.get(previous) | LAST);
                    previous = -1;
                }
                if (preference instanceof PreferenceCategory) {
                    collect((PreferenceGroup) preference, positions);
                }
            }
        }
    }

    private static Drawable background(View view, int shape, float density) {
        float top = ((shape & FIRST) != 0 ? 20 : 4) * density;
        float bottom = ((shape & LAST) != 0 ? 20 : 4) * density;
        ShapeAppearanceModel corners = ShapeAppearanceModel.builder()
                .setTopLeftCornerSize(top).setTopRightCornerSize(top)
                .setBottomLeftCornerSize(bottom).setBottomRightCornerSize(bottom)
                .build();
        MaterialShapeDrawable fill = new MaterialShapeDrawable(corners);
        fill.setFillColor(ColorStateList.valueOf(MaterialColors.getColor(view,
                com.google.android.material.R.attr.colorSurfaceContainer)));
        ColorStateList ripple = ColorStateList.valueOf(MaterialColors.getColor(view,
                androidx.appcompat.R.attr.colorControlHighlight));
        return new RippleDrawable(ripple, fill, null);
    }
}
