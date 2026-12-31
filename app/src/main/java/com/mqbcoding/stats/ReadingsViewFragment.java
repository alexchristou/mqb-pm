package com.mqbcoding.stats;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.preference.PreferenceManager;

import androidx.annotation.NonNull;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.GridView;
import android.widget.ListView;
import android.widget.TextView;

import com.github.martoreto.aauto.vex.CarStatsClient;
import com.github.martoreto.aauto.vex.FieldSchema;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Timer;
import java.util.TimerTask;

public class ReadingsViewFragment extends CarFragment {
    private final String TAG = "ReadingsViewFragment";
    static final String PREF_TWO_COLUMNS = "statsTwoColumns";
    public static final String PREF_OMIT_EMPTY_ENTRIES = "omitEmptyEntries";
    private CarStatsClient mStatsClient;
    private Map<String, Object> mLastMeasurements = new HashMap<>();
    private HashMap<String, FieldSchema> mSchema = new HashMap<>();
    private Handler mHandler;
    private Runnable updateTimerRunnable;
    private HashMapAdapter adapter = new HashMapAdapter();
    private Timer updateTimer;
    private Map<String, String> mNames;
    private ListView mList;
    private GridView mGrid;
    private boolean mOmitEmptyEntries;
    /** The first line that was seen, for when the views are made again. */
    private int mPlace;

    class HashMapAdapter extends BaseAdapter {
        private LinkedHashMap<String, Object> mData = new LinkedHashMap<>();
        private Map<String, FieldSchema> mSchema = null;
        private String[] mKeys;


        HashMapAdapter() {

        }

        void putAll(final Map<String, Object> values) {
            int before = mData.size();
            mData.putAll(values);
            if (mData.size() != before || mKeys == null) {
                mKeys = sorted();
            }
            notifyDataSetChanged();
        }

        /** By name, so that a value can be found again. A unit goes with its value and has no line of its own. */
        private String[] sorted() {
            List<String> keys = new ArrayList<>();
            for (String key : mData.keySet()) {
                if (!key.endsWith(CarReading.UNIT)
                        || !mData.containsKey(key.substring(0, key.length() - CarReading.UNIT.length()))) {
                    keys.add(key);
                }
            }
            Collections.sort(keys, (a, b) -> name(a).compareToIgnoreCase(name(b)));
            return keys.toArray(new String[0]);
        }

        private String name(String key) {
            String name = mNames == null ? null : mNames.get(key);
            return name == null ? key : name;
        }

        @Override
        public int getCount() {
            return mKeys == null ? 0 : mKeys.length;
        }

        @Override
        public Object getItem(int position) {
            return mData.get(mKeys[position]);
        }

        public String getKey(int position) {
            return mKeys[position];
        }

        @Override
        public long getItemId(int arg0) {
            return arg0;
        }

        @Override
        public View getView(int pos, View convertView, ViewGroup parent) {
            String key = mKeys[pos];
            if (convertView == null) {
                convertView = LayoutInflater.from(getContext()).inflate(parent instanceof GridView
                        ? R.layout.list_readings_tile : R.layout.list_readings_item, parent, false);
            }
            ((TextView) convertView.findViewById(R.id.tvName)).setText(name(key));
            String text = CarReading.text(getContext(), mData.get(key));
            ((TextView) convertView.findViewById(R.id.tvValue)).setText(text.isEmpty() ? "-" : text);
            TextView unit = convertView.findViewById(R.id.tvUnit);
            unit.setText(CarReading.unit(mData.get(key + CarReading.UNIT), mSchema == null ? null : mSchema.get(key)));
            unit.setVisibility(unit.length() == 0 ? View.GONE : View.VISIBLE);
            return convertView;
        }

        public void putSchema(Map<String, FieldSchema> schema) {
            mSchema = schema;
            notifyDataSetChanged();
        }
    }

    public ReadingsViewFragment() {
        // Required empty public constructor
    }

    @Override
    public void onResume() {
        super.onResume();
        Log.i(TAG, "onActivate");

        Intent serviceIntent = new Intent(getContext(), CarStatsService.class);
        getContext().bindService(serviceIntent, mServiceConnection, Context.BIND_AUTO_CREATE);

        createAndStartUpdateTimer();
    }

    @Override
    public void onPause() {
        Log.i(TAG, "onDeactivate");
        // Null when the screen is left before the service has connected.
        if (mStatsClient != null) {
            mStatsClient.unregisterListener(mCarStatsListener);
        }
        getContext().unbindService(mServiceConnection);
        updateTimer.cancel();
        super.onPause();
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        Log.i(TAG, "onCreateView");
        View rootView = inflater.inflate(R.layout.fragment_readings, container, false);
        mHandler = new Handler(Looper.getMainLooper());
        mList = rootView.findViewById(R.id.lvItems);
        mGrid = rootView.findViewById(R.id.gvItems);
        // Nothing is drawn over the round corners.
        mList.setClipToOutline(true);
        View empty = rootView.findViewById(R.id.lvEmpty);
        mHandler.post(() -> {
            if (mList == null) {
                return;
            }
            for (AbsListView view : new AbsListView[]{mList, mGrid}) {
                view.setAdapter(adapter);
                view.setOnItemClickListener(listClickListener);
                view.setSelection(mPlace);
            }
            chooseColumns(empty);
        });

        return rootView;
    }

    /** One wide list, or two columns that show more at once. */
    private void chooseColumns(View empty) {
        boolean two = PreferenceManager.getDefaultSharedPreferences(getContext()).getBoolean(PREF_TWO_COLUMNS, false);
        AbsListView used = two ? mGrid : mList;
        AbsListView other = two ? mList : mGrid;
        other.setEmptyView(null);
        other.setVisibility(View.GONE);
        used.setEmptyView(empty);
    }

    @Override
    public void onDestroyView() {
        mPlace = Math.max(mList.getFirstVisiblePosition(), mGrid.getFirstVisiblePosition());
        mList = null;
        mGrid = null;
        super.onDestroyView();
    }

    @Override
    public void onDetach() {
        PreferenceManager.getDefaultSharedPreferences(getContext())
                .unregisterOnSharedPreferenceChangeListener(mPreferencesListener);
        super.onDetach();
    }

    @Override
    public void onAttach(Context context) {
        super.onAttach(context);
        Log.i(TAG, "onAttach");

        mNames = CarReading.names(context);
        SharedPreferences sharedPreferences = PreferenceManager.getDefaultSharedPreferences(context);
        sharedPreferences.registerOnSharedPreferenceChangeListener(mPreferencesListener);
        readPreferences(sharedPreferences);
    }

    private void createAndStartUpdateTimer() {
        updateTimer = new Timer();
        updateTimer.schedule(new TimerTask() {

            @Override
            public void run() {
                updateTimerRunnable = new Runnable() {
                    public void run() {
                        adapter.putAll(mLastMeasurements);
                        adapter.putSchema(mSchema);
                    }
                };
                //experimental delay
                if (mHandler != null)
                    mHandler.postDelayed(updateTimerRunnable, 1);
            }

        }, 0, 250);//Update display 0,25 second
    }

    private final SharedPreferences.OnSharedPreferenceChangeListener mPreferencesListener = new SharedPreferences.OnSharedPreferenceChangeListener() {
        @Override
        public void onSharedPreferenceChanged(SharedPreferences sharedPreferences, String s) {
            readPreferences(sharedPreferences);
            if (PREF_TWO_COLUMNS.equals(s) && mList != null) {
                chooseColumns(getView().findViewById(R.id.lvEmpty));
            }
        }
    };

    private void readPreferences(SharedPreferences preferences) {
        mOmitEmptyEntries = preferences.getBoolean(PREF_OMIT_EMPTY_ENTRIES, true);
    }

    private final CarStatsClient.Listener mCarStatsListener = new CarStatsClient.Listener() {
        @Override
        public void onNewMeasurements(String provider, Date timestamp, final Map<String, Object> values) {
            if (mOmitEmptyEntries) {
                for (Map.Entry<String, Object> item : values.entrySet()) {
                    if (item.getValue() != null && !item.getValue().toString().isEmpty()) {
                        mLastMeasurements.put(item.getKey(), item.getValue());
                    }
                }
            } else {
                mLastMeasurements.putAll(values);
            }
        }

        @Override
        public void onSchemaChanged() {
            mSchema.putAll(mStatsClient.getSchema());
        }
    };


    private final ServiceConnection mServiceConnection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName componentName, IBinder iBinder) {
            Log.i(TAG, "ServiceConnected");
            CarStatsService.CarStatsBinder carStatsBinder = (CarStatsService.CarStatsBinder) iBinder;
            mStatsClient = carStatsBinder.getStatsClient();
            mLastMeasurements.putAll(mStatsClient.getMergedMeasurements());
            Map<String, FieldSchema> schema = mStatsClient.getSchema();
            if (schema != null) {
                mSchema.putAll(schema);
            }
            mStatsClient.registerListener(mCarStatsListener);
        }

        @Override
        public void onServiceDisconnected(ComponentName componentName) {
            Log.i(TAG, "ServiceDisconnected");
            mStatsClient.unregisterListener(mCarStatsListener);
        }
    };

    private AdapterView.OnItemClickListener listClickListener = new AdapterView.OnItemClickListener() {
        public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
            if (!mSchema.isEmpty()) {
                Bundle bundle = new Bundle();
                bundle.putSerializable(ExlapItemDetailsFragment.ARG_SCHEMA, mSchema);
                String itemKey = adapter.getKey(position);
                bundle.putString(ExlapItemDetailsFragment.ARG_SELECTED_KEY, itemKey);

                ExlapItemDetailsFragment detailsFragment = new ExlapItemDetailsFragment();
                detailsFragment.setArguments(bundle);

                FragmentManager fragmentManager = getFragmentManager();
                FragmentTransaction fragmentTransaction = fragmentManager.beginTransaction();
                // Not replace, which would also take away the other pages.
                fragmentTransaction.hide(ReadingsViewFragment.this);
                fragmentTransaction.add(R.id.fragment_container, detailsFragment);
                fragmentTransaction.addToBackStack(null);
                fragmentTransaction.commit();
            }
        }
    };
}
