package com.mqbcoding.stats;

import android.content.res.TypedArray;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.preference.PreferenceFragmentCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The picker for a {@link ChoicePreference}: picture tiles, font samples or a searchable list. */
public class ChoiceSheet extends BottomSheetDialogFragment {
    static final String TAG = "choice";
    private static final String ARG_KEY = "key";

    private static final int TYPE_HEADER = 0;
    private static final int TYPE_ROW = 1;
    private static final int TYPE_TILE = 2;

    static ChoiceSheet newInstance(String key) {
        ChoiceSheet sheet = new ChoiceSheet();
        Bundle args = new Bundle();
        args.putString(ARG_KEY, key);
        sheet.setArguments(args);
        return sheet;
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle state) {
        return inflater.inflate(R.layout.sheet_choices, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        PreferenceFragmentCompat owner = (PreferenceFragmentCompat) requireParentFragment();
        ChoicePreference preference = owner.findPreference(requireArguments().getString(ARG_KEY));
        if (preference == null) {
            dismiss();
            return;
        }

        TextView title = view.findViewById(R.id.sheet_title);
        title.setText(preference.getTitle());

        ChoiceAdapter adapter = new ChoiceAdapter(preference);
        RecyclerView list = view.findViewById(R.id.sheet_list);
        int columns = preference.getPickerStyle() == ChoicePreference.STYLE_IMAGES
                ? Math.max(2, getResources().getConfiguration().screenWidthDp / 125) : 1;
        GridLayoutManager grid = new GridLayoutManager(requireContext(), columns);
        grid.setSpanSizeLookup(new GridLayoutManager.SpanSizeLookup() {
            @Override
            public int getSpanSize(int position) {
                return adapter.getItemViewType(position) == TYPE_HEADER ? columns : 1;
            }
        });
        list.setLayoutManager(grid);
        if (columns > 1) {
            int side = Math.round(12 * getResources().getDisplayMetrics().density);
            list.setPadding(side, 0, side, list.getPaddingBottom());
        }
        list.setAdapter(adapter);
        // The sheet keeps clear of the system bars itself, but not of the keyboard.
        int bottom = list.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(list, (v, insets) -> {
            int keyboard = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
                    - insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom;
            v.setPadding(v.getPaddingLeft(), 0, v.getPaddingRight(), bottom + Math.max(0, keyboard));
            return insets;
        });
        list.scrollToPosition(Math.max(0, adapter.selectedPosition() - columns));

        View searchBox = view.findViewById(R.id.sheet_search_box);
        View empty = view.findViewById(R.id.sheet_empty);
        boolean searchable = preference.getPickerStyle() == ChoicePreference.STYLE_CAR_DATA;
        searchBox.setVisibility(searchable ? View.VISIBLE : View.GONE);
        if (searchable) {
            // Keeps the sheet from jumping while the list gets shorter.
            view.setMinimumHeight(getResources().getDisplayMetrics().heightPixels);
            ((TextView) view.findViewById(R.id.sheet_search)).addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                }

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    adapter.filter(s.toString());
                    empty.setVisibility(adapter.getItemCount() == 0 ? View.VISIBLE : View.GONE);
                }

                @Override
                public void afterTextChanged(Editable s) {
                }
            });
        }
    }

    @Override
    public void onStart() {
        super.onStart();
        BottomSheetDialog dialog = (BottomSheetDialog) requireDialog();
        dialog.getBehavior().setSkipCollapsed(true);
        dialog.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
    }

    private static final class Item {
        final int type;
        final CharSequence label;
        final int index;

        Item(int type, CharSequence label, int index) {
            this.type = type;
            this.label = label;
            this.index = index;
        }
    }

    private final class ChoiceAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        private final ChoicePreference mPreference;
        private final int mSelected;
        private final int[] mImages;
        private final List<Item> mItems = new ArrayList<>();

        ChoiceAdapter(ChoicePreference preference) {
            mPreference = preference;
            mSelected = preference.findIndexOfValue(preference.getShownValue());
            mImages = new int[preference.getEntries().length];
            if (preference.getImages() != 0) {
                TypedArray images = getResources().obtainTypedArray(preference.getImages());
                for (int i = 0; i < mImages.length; i++) {
                    mImages[i] = images.getResourceId(i, 0);
                }
                images.recycle();
            }
            fill("");
        }

        void filter(String text) {
            fill(text);
            notifyDataSetChanged();
        }

        private void fill(String text) {
            String wanted = text.trim().toLowerCase(Locale.getDefault());
            CharSequence[] entries = mPreference.getEntries();
            CharSequence[] values = mPreference.getEntryValues();
            mItems.clear();
            if (mPreference.getPickerStyle() != ChoicePreference.STYLE_CAR_DATA) {
                int type = mPreference.getPickerStyle() == ChoicePreference.STYLE_IMAGES ? TYPE_TILE : TYPE_ROW;
                for (int i = 0; i < entries.length; i++) {
                    int heading = mPreference instanceof DialPreference ? ((DialPreference) mPreference).headingAt(i) : 0;
                    if (heading != 0) {
                        mItems.add(new Item(TYPE_HEADER, getString(heading), -1));
                    }
                    mItems.add(new Item(type, entries[i].toString().trim(), i));
                }
                return;
            }
            for (CarDataGroup group : CarDataGroup.values()) {
                int start = mItems.size();
                for (int i = 0; i < entries.length; i++) {
                    String label = entries[i].toString().trim();
                    if (CarDataGroup.of(values[i].toString()) == group
                            && label.toLowerCase(Locale.getDefault()).contains(wanted)) {
                        mItems.add(new Item(TYPE_ROW, label, i));
                    }
                }
                if (mItems.size() > start && group.title != 0) {
                    mItems.add(start, new Item(TYPE_HEADER, getString(group.title), -1));
                }
            }
        }

        int selectedPosition() {
            for (int i = 0; i < mItems.size(); i++) {
                if (mItems.get(i).index == mSelected && mSelected >= 0) {
                    return i;
                }
            }
            return 0;
        }

        @Override
        public int getItemCount() {
            return mItems.size();
        }

        @Override
        public int getItemViewType(int position) {
            return mItems.get(position).type;
        }

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
            int layout = type == TYPE_HEADER ? R.layout.choice_header
                    : type == TYPE_TILE ? R.layout.choice_tile : R.layout.choice_row;
            return new RecyclerView.ViewHolder(
                    LayoutInflater.from(parent.getContext()).inflate(layout, parent, false)) {
            };
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            Item item = mItems.get(position);
            View view = holder.itemView;
            ((TextView) view.findViewById(R.id.choice_label)).setText(item.label);
            if (item.type == TYPE_HEADER) {
                return;
            }
            boolean selected = item.index == mSelected;
            ViewCompat.setStateDescription(view, selected ? getString(R.string.ui_selected) : null);
            view.setOnClickListener(v -> choose(item.index));

            ImageView image = view.findViewById(R.id.choice_image);
            if (item.type == TYPE_TILE) {
                boolean day = CarLook.isDay(view.getContext());
                String choice = mPreference.getEntryValues()[item.index].toString();
                image.setBackgroundColor(day ? CarLook.DAY_GROUND : 0xFF101012);
                image.clearColorFilter();
                // Round gauges are shown whole, backgrounds fill the tile.
                if (mPreference instanceof DialPreference) {
                    image.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    int picture = DialPreference.picture(view.getContext(), choice);
                    if (picture == 0) {
                        image.setImageDrawable(GaugeFace.sample(view.getContext(), mPreference.getSharedPreferences(), choice));
                    } else {
                        image.setImageResource(picture);
                        image.setColorFilter(day ? CarLook.dayFilter() : null);
                    }
                } else {
                    image.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    if (mImages[item.index] == 0) {
                        image.setImageDrawable(CarLook.ground(view.getContext(), choice));
                    } else {
                        image.setImageResource(mImages[item.index]);
                        image.setColorFilter(CarLook.lightened(view.getContext(), choice) ? CarLook.dayFilter() : null);
                    }
                }
                ((MaterialCardView) view).setChecked(selected);
                return;
            }
            view.setActivated(selected);
            view.findViewById(R.id.choice_check).setVisibility(selected ? View.VISIBLE : View.INVISIBLE);
            String value = mPreference.getEntryValues()[item.index].toString();
            boolean fonts = mPreference.getPickerStyle() == ChoicePreference.STYLE_FONTS;
            TextView sample = view.findViewById(R.id.choice_sample);
            sample.setVisibility(fonts ? View.VISIBLE : View.GONE);
            if (fonts) {
                sample.setTypeface(CarLook.typeface(view.getContext(), value));
            }
            boolean data = mPreference.getPickerStyle() == ChoicePreference.STYLE_CAR_DATA;
            image.setVisibility(data ? View.VISIBLE : View.GONE);
            if (data) {
                image.setImageResource(CarDataGroup.of(value).icon);
            }
        }

        private void choose(int index) {
            String value = mPreference.getEntryValues()[index].toString();
            if (mPreference.callChangeListener(value)) {
                mPreference.setValue(value);
            }
            dismiss();
        }
    }
}
