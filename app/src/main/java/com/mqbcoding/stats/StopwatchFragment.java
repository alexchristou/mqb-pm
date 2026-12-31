package com.mqbcoding.stats;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.TypedArray;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.preference.PreferenceManager;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.github.anastr.speedviewlib.Speedometer;
import com.github.anastr.speedviewlib.components.Indicators.ImageIndicator;

import java.util.ArrayList;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

public class StopwatchFragment extends CarFragment {
    private String selectedFont;
    private final String TAG = "StopwatchFragment";

    TextView textSwTimer;
    TextView textSeconds;
    TextView textTimer;


    View btnStart, btnPause, btnReset, btnLap;
    private static final String STATE_STARTED = "started";
    private static final String STATE_BEFORE = "before";
    private static final String STATE_LAPS = "laps";

    // Not part of the views, so the time goes on when they are created again.
    /** When it was started, or 0 while it stands still. */
    private long mStarted;
    /** The time from before the last pause. */
    private long mBefore;
    /** Where the needle is, in seconds. */
    private long mNeedle = -1;
    /** The whole time at the end of each lap. */
    private ArrayList<Long> mLaps = new ArrayList<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    ListView listView ;
    private Speedometer mStopwatch;
    /** In place of the picture dial, when the app draws the chosen one. */
    private GaugeFace mFace;
    private ImageView mFaceView;
    private final SharedPreferences.OnSharedPreferenceChangeListener mLookListener = (stored, key) -> {
        if (GaugeFace.PREF_STYLE.equals(key) || GaugeFace.PREF_COLOUR.equals(key) || "selectedFont".equals(key)) {
            setLook(stored);
        }
    };


    private LapAdapter adapter;

    public StopwatchFragment() {
        // Required empty public constructor
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Log.i(TAG, "onCreate");
        if (savedInstanceState != null) {
            mStarted = savedInstanceState.getLong(STATE_STARTED);
            mBefore = savedInstanceState.getLong(STATE_BEFORE);
            long[] laps = savedInstanceState.getLongArray(STATE_LAPS);
            for (int i = 0; laps != null && i < laps.length; i++) {
                mLaps.add(laps[i]);
            }
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle state) {
        super.onSaveInstanceState(state);
        state.putLong(STATE_STARTED, mStarted);
        state.putLong(STATE_BEFORE, mBefore);
        long[] laps = new long[mLaps.size()];
        for (int i = 0; i < laps.length; i++) {
            laps[i] = mLaps.get(i);
        }
        state.putLongArray(STATE_LAPS, laps);
    }

    @Override
    public void onAttach(Context context) {
        super.onAttach(context);
        Log.i(TAG, "onAttach");
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        Log.i(TAG, "onCreateView");
        View rootView = inflater.inflate(R.layout.fragment_stopwatch, container, false);

//Get shared preferences
        SharedPreferences sharedPreferences = PreferenceManager.getDefaultSharedPreferences(getContext());
        selectedFont = sharedPreferences.getString("selectedFont", "segments");


        //set textview to have a custom digital font:
        Typeface typeface = CarLook.typeface(getContext(), selectedFont);


        textSwTimer= rootView.findViewById(R.id.textSwTimer2);
        textSeconds = rootView.findViewById(R.id.textSeconds);
        textTimer = rootView.findViewById(R.id.textTimer);
        btnStart=rootView.findViewById(R.id.imgbtnSwStart);
        btnReset=rootView.findViewById(R.id.imgbtnSwReset);
        btnPause=rootView.findViewById(R.id.imgbtnSwPause);
        btnLap=rootView.findViewById(R.id.imgbtnSwSaveLap);
        listView=rootView.findViewById(R.id.listSwLaps);
        mStopwatch = rootView.findViewById(R.id.dialMeasStopWatch);

        mFace = new GaugeFace();
        mFace.setRound();
        mFaceView = rootView.findViewById(R.id.faceStopWatch);
        mFaceView.setImageDrawable(mFace);
        sharedPreferences.registerOnSharedPreferenceChangeListener(mLookListener);



//todo: make stopwatch clocks identical in styling, to the dashboardfragment

        mStopwatch = rootView.findViewById(R.id.dialMeasStopWatch);
        setLook(sharedPreferences);
        CarLook.lighten(mStopwatch, CarLook.isDay(getContext()));

        mStopwatch.getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
            @Override
            public void onGlobalLayout() {
                mStopwatch.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                int clockSize = mStopwatch.getHeight();
                if (clockSize==0){
                    clockSize=250;
                }
                //this is to enable an image as indicator.
                TypedArray typedArray = getContext().getTheme().obtainStyledAttributes(new int[]{R.attr.themedNeedle});
                int resourceId = typedArray.getResourceId(0, 0);
                typedArray.recycle();

                ImageIndicator imageIndicator = new ImageIndicator(getContext(), resourceId, clockSize, clockSize);

                //give clocks a custom image indicator
                mStopwatch.setIndicator(imageIndicator);
            }

        });

        mStopwatch.speedPercentTo(100,5000);





        adapter = new LapAdapter();
        listView.setClipToOutline(true);
        listView.setEmptyView(rootView.findViewById(R.id.textNoLaps));
        listView.setAdapter(adapter);
        btnStart.setOnClickListener(v -> {
            mStarted = SystemClock.elapsedRealtime();
            showButtons();
            runnable.run();
        });
        btnPause.setOnClickListener(v -> {
            mBefore = elapsed();
            mStarted = 0;
            handler.removeCallbacks(runnable);
            showTime();
            showButtons();
        });
        btnReset.setOnClickListener(v -> {
            mBefore = 0;
            mLaps.clear();
            adapter.notifyDataSetChanged();
            showTime();
            showButtons();
        });
        btnLap.setOnClickListener(v -> {
            mLaps.add(elapsed());
            adapter.notifyDataSetChanged();
            listView.setSelection(0);
        });
        showButtons();
        showTime();
        if (mStarted != 0) {
            runnable.run();
        }
        return rootView;
    }

    /** The same dial as on the gauges page. */
    private void setLook(SharedPreferences stored) {
        String style = GaugeFace.style(stored);
        boolean drawn = !style.equals(GaugeFace.THEME);
        boolean day = CarLook.isDay(getContext());
        Typeface typeface = CarLook.typeface(getContext(), stored.getString("selectedFont", "segments"));
        for (TextView text : new TextView[]{textSwTimer, textSeconds, textTimer}) {
            text.setTypeface(typeface);
        }
        mStopwatch.setSpeedTextTypeface(typeface);
        mFace.setDay(day);
        mFace.setLook(style, GaugeFace.accent(getContext(), stored, day), typeface);
        mFaceView.setVisibility(drawn ? View.VISIBLE : View.INVISIBLE);
        for (View part : new View[]{mStopwatch, textSwTimer, textSeconds}) {
            part.setVisibility(drawn ? View.INVISIBLE : View.VISIBLE);
        }
    }

    private static String formatInterval(final long millis) {
        final long hr = TimeUnit.MILLISECONDS.toHours(millis);
        final long min = TimeUnit.MILLISECONDS.toMinutes(millis - TimeUnit.HOURS.toMillis(hr));
        final long sec = TimeUnit.MILLISECONDS.toSeconds(millis - TimeUnit.HOURS.toMillis(hr) - TimeUnit.MINUTES.toMillis(min));
        final long ms = TimeUnit.MILLISECONDS.toMillis(millis - TimeUnit.HOURS.toMillis(hr) - TimeUnit.MINUTES.toMillis(min) - TimeUnit.SECONDS.toMillis(sec));
        return String.format(Locale.US, "%02d:%02d:%02d.%03d", hr, min, sec, ms);
    }

    private long elapsed() {
        return mBefore + (mStarted == 0 ? 0 : SystemClock.elapsedRealtime() - mStarted);
    }

    private void showButtons() {
        boolean running = mStarted != 0;
        btnStart.setVisibility(running ? View.INVISIBLE : View.VISIBLE);
        btnPause.setVisibility(running ? View.VISIBLE : View.INVISIBLE);
        btnReset.setVisibility(running ? View.INVISIBLE : View.VISIBLE);
        btnLap.setVisibility(View.VISIBLE);
        // Before the first start there is nothing to save or to reset.
        boolean used = running || mBefore > 0;
        for (View button : new View[]{btnLap, btnReset}) {
            button.setEnabled(used);
            button.setAlpha(used ? 1 : 0.4f);
        }
    }

    /** The newest lap is first. Each one has its own time and the whole time. */
    private final class LapAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return mLaps.size();
        }

        @Override
        public Long getItem(int position) {
            return mLaps.get(mLaps.size() - 1 - position);
        }

        @Override
        public long getItemId(int position) {
            return mLaps.size() - 1 - position;
        }

        @Override
        public View getView(int position, View view, ViewGroup parent) {
            if (view == null) {
                view = LayoutInflater.from(getContext()).inflate(R.layout.list_lap_item, parent, false);
            }
            int lap = mLaps.size() - 1 - position;
            long before = lap == 0 ? 0 : mLaps.get(lap - 1);
            ((TextView) view.findViewById(R.id.lapNumber)).setText(String.valueOf(lap + 1));
            ((TextView) view.findViewById(R.id.lapTime)).setText(shortInterval(mLaps.get(lap) - before));
            ((TextView) view.findViewById(R.id.lapTotal)).setText(shortInterval(mLaps.get(lap)));
            return view;
        }
    }

    /** Without the hours while there are none. */
    static String shortInterval(long millis) {
        String text = formatInterval(millis);
        return text.startsWith("00:") ? text.substring(3) : text;
    }

    private void showTime() {
        long time = elapsed();
        long seconds = time / 1000;
        textSwTimer.setText(String.format(Locale.US, "%02d:%02d", seconds / 3600, seconds / 60 % 60));
        textSeconds.setText(String.format(Locale.US, "%02d", seconds % 60));
        textTimer.setText(formatInterval(time));
        mFace.setTexts(textSeconds.getText().toString(), textSwTimer.getText().toString());
        // Every call starts the movement again, so only when there is something to move.
        if (mNeedle != seconds % 60) {
            mNeedle = seconds % 60;
            mStopwatch.speedTo(mNeedle);
            if (mNeedle == 0) {
                // Not back over the whole minute.
                mFace.jump(0);
            }
            mFace.show(mNeedle, 150);
        }
    }

    private final Runnable runnable = new Runnable() {
        @Override
        public void run() {
            // Nobody sees it on another page. The time itself does not depend on this.
            if (!isHidden()) {
                showTime();
            }
            handler.removeCallbacks(this);
            handler.postDelayed(this, isHidden() ? 250 : 16);
        }
    };

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (!hidden && textTimer != null) {
            showTime();
        }
    }

    @Override
    public void onStart() {
        super.onStart();
        Log.i(TAG, "onStart");
    }

    @Override
    public void onResume() {
        super.onResume();
        Log.i(TAG, "onResume");
    }

    @Override
    public void onPause() {
        Log.i(TAG, "onPause");
        super.onPause();
    }

    @Override
    public void onDestroyView() {
        Log.i(TAG, "onDestroyView");
        handler.removeCallbacks(runnable);
        PreferenceManager.getDefaultSharedPreferences(getContext()).unregisterOnSharedPreferenceChangeListener(mLookListener);
        mFace.clear();
        textTimer = null;
        mNeedle = -1;
        super.onDestroyView();
    }

    @Override
    public void onStop() {
        Log.i(TAG, "onStop");
        super.onStop();
    }

    @Override
    public void onDetach() {
        Log.i(TAG, "onDetach");
        super.onDetach();
    }

    @Override
    public void onDestroy() {
        Log.i(TAG, "onDestroy");
        super.onDestroy();
    }


}