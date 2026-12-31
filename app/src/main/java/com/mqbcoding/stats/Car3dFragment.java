package com.mqbcoding.stats;

import android.annotation.SuppressLint;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.SharedPreferences;
import android.graphics.RectF;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.preference.PreferenceManager;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.ConsoleMessage;
import android.webkit.JavascriptInterface;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.github.martoreto.aauto.vex.CarStatsClient;
import com.github.martoreto.aauto.vex.FieldSchema;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The first page: the car in 3D with the live values around it. It is drawn by assets/live-car.html. */
public class Car3dFragment extends CarFragment {
    private static final String TAG = "Car3dFragment";
    private static final String PAGE = "file:///android_asset/live-car.html";
    private static final String PREF_VIEW = "car3dView";
    static final String PREF_NEON_COLOUR = "car3dNeonColour";
    /** At most about 15 updates a second. The page moves smoothly from one to the next. */
    private static final long UPDATE_MS = 66;
    private static final long START_LIMIT_MS = 20_000;
    private static final long MEASURE_MS = 30_000;
    private static final int MAX_STARTS = 4;
    /** Their units are not documented, so the log says what the car calls them. */
    private static final List<String> LOGGED_UNITS = Arrays.asList("lateralAcceleration",
            "longitudinalAcceleration", "yawRate", "acceleratorPosition", "brakePressure", "wheelAngle",
            "tyrePressures.pressureFrontLeft", "tyreTemperatures.temperatureFrontLeft");

    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final Map<String, Object> mValues = new HashMap<>();
    private Map<String, Object> mSent = Collections.emptyMap();
    private CarStatsClient mStatsClient;
    private WebView mWeb;
    /** Over the page, where it has room for it. */
    private DriveDial mDial;
    private boolean mDriving;
    private boolean mReady;
    private boolean mUpdatePlanned;
    private long mLastUpdate;
    private int mStarts;

    private final Runnable mUpdate = this::update;
    private final Runnable mTooSlow = () -> fail("not ready in time");
    private final Runnable mMeasure = this::measure;
    private final SharedPreferences.OnSharedPreferenceChangeListener mSettingsListener = (preferences, key) -> {
        if (!PREF_VIEW.equals(key)) {
            sendOptions();
            setDialLook();
        }
    };

    private final CarStatsClient.Listener mCarListener = new CarStatsClient.Listener() {
        @Override
        public void onNewMeasurements(String provider, Date timestamp, Map<String, Object> values) {
            mHandler.post(() -> take(values));
        }

        @Override
        public void onSchemaChanged() {
            // Also when the connection to the car starts again: what was sent before no longer counts.
            mHandler.post(Car3dFragment.this::takeAll);
        }
    };

    private final ServiceConnection mConnection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder binder) {
            mStatsClient = ((CarStatsService.CarStatsBinder) binder).getStatsClient();
            if (mStatsClient == null) {
                return;
            }
            mStatsClient.registerListener(mCarListener);
            takeAll();
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            leaveCar();
            mValues.clear();
            mSent = Collections.emptyMap();
            run("LiveCar.reset()");
            showDial();
        }
    };

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle state) {
        return inflater.inflate(R.layout.fragment_car3d, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, Bundle state) {
        super.onViewCreated(view, state);
        view.addOnLayoutChangeListener((v, left, top, right, bottom, a, b, c, d) -> {
            if (mDial != null) {
                mDial.fit(right - left, bottom - top);
            }
        });
        showLook();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (mWeb == null && mStarts < MAX_STARTS) {
            open();
        }
        if (mWeb != null) {
            mWeb.onResume();
            run("LiveCar.pause(false)");
            mHandler.postDelayed(mReady ? mMeasure : mTooSlow, mReady ? MEASURE_MS : START_LIMIT_MS);
        }
        preferences().registerOnSharedPreferenceChangeListener(mSettingsListener);
        sendOptions();
        requireContext().bindService(new Intent(requireContext(), CarStatsService.class), mConnection,
                Context.BIND_AUTO_CREATE);
    }

    @Override
    public void onPause() {
        preferences().unregisterOnSharedPreferenceChangeListener(mSettingsListener);
        leaveCar();
        requireContext().unbindService(mConnection);
        mHandler.removeCallbacks(mUpdate);
        mHandler.removeCallbacks(mTooSlow);
        mHandler.removeCallbacks(mMeasure);
        mUpdatePlanned = false;
        if (mWeb != null) {
            run("LiveCar.pause(true)");
            mWeb.onPause();
        }
        super.onPause();
    }

    @Override
    public void onDestroyView() {
        close();
        mDial = null;
        mStarts = 0;
        super.onDestroyView();
    }

    private void leaveCar() {
        if (mStatsClient != null) {
            mStatsClient.unregisterListener(mCarListener);
            mStatsClient = null;
        }
    }

    // ---- the page

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    private void open() {
        FrameLayout frame = (FrameLayout) requireView();
        mStarts++;
        mReady = false;
        mSent = Collections.emptyMap();
        try {
            mWeb = new WebView(requireContext());
        } catch (RuntimeException e) {
            // The phone has no WebView, or it is being updated.
            Log.w(TAG, "No WebView", e);
            showMessage(true);
            return;
        }
        WebSettings settings = mWeb.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setBlockNetworkLoads(true);
        settings.setGeolocationEnabled(false);
        settings.setTextZoom(100);
        mWeb.setFocusable(false);
        mWeb.setHapticFeedbackEnabled(false);
        mWeb.setVerticalScrollBarEnabled(false);
        mWeb.setHorizontalScrollBarEnabled(false);
        mWeb.setOverScrollMode(View.OVER_SCROLL_NEVER);
        mWeb.setWebViewClient(new Client());
        mWeb.setWebChromeClient(new Console());
        mWeb.addJavascriptInterface(new Page(mWeb), "Android");
        frame.addView(mWeb, 0);
        showLook();
        showMessage(false);
        mWeb.loadUrl(PAGE);
    }

    /** Light or dark, as Android Auto is now. */
    void showLook() {
        View view = getView();
        if (view == null) {
            return;
        }
        boolean day = CarLook.isDay(requireContext());
        int ground = day ? CarLook.DAY_GROUND : CarLook.NIGHT_GROUND;
        view.setBackgroundColor(ground);
        ((TextView) view.findViewById(R.id.car3d_message)).setTextColor(CarLook.colour(requireContext(), R.attr.carText));
        if (mWeb != null) {
            // Seen until the page has drawn itself.
            mWeb.setBackgroundColor(ground);
        }
        makeDial();
        sendOptions();
    }

    /** Again for every change of theme, because its pictures come from there. */
    private void makeDial() {
        FrameLayout frame = (FrameLayout) requireView();
        if (mDial != null) {
            frame.removeView(mDial);
        }
        mDial = new DriveDial(requireContext());
        frame.addView(mDial, DriveDial.place(frame));
        mDial.fit(frame.getWidth(), frame.getHeight());
        setDialLook();
        showDial();
    }

    private void setDialLook() {
        if (mDial != null) {
            mDial.setLook(preferences(), CarLook.isDay(requireContext()));
        }
    }

    private void showDial() {
        if (mDial == null) {
            return;
        }
        mDial.setVisibility(mWeb != null && mReady && mDriving ? View.VISIBLE : View.INVISIBLE);
        Map<String, Object> now = CarPageData.from(mValues);
        Object gear = now.get("gear");
        mDial.show((Double) now.get("speed"), (Double) now.get("rpm"), Boolean.TRUE.equals(now.get("reverse")) ? "R"
                : gear == null ? "" : gear.equals(0) ? "N" : gear.toString());
    }

    private void close() {
        mHandler.removeCallbacks(mTooSlow);
        mHandler.removeCallbacks(mMeasure);
        mReady = false;
        if (mWeb != null) {
            WebView web = mWeb;
            mWeb = null;
            ((ViewGroup) web.getParent()).removeView(web);
            web.destroy();
        }
        mDriving = false;
        showDial();
    }

    /** Shows the message. The next time that this page is opened it tries again. */
    private void fail(String reason) {
        Log.w(TAG, "3D page failed: " + reason);
        if (mWeb != null) {
            close();
            showMessage(true);
        }
    }

    private void showMessage(boolean show) {
        requireView().findViewById(R.id.car3d_message).setVisibility(show ? View.VISIBLE : View.GONE);
    }

    private void ready() {
        mReady = true;
        mHandler.removeCallbacks(mTooSlow);
        sendOptions();
        mSent = Collections.emptyMap();
        update();
        mHandler.postDelayed(mMeasure, MEASURE_MS);
        Log.i(TAG, "3D page ready, hardware accelerated: " + mWeb.isHardwareAccelerated());
    }

    private void run(String script) {
        if (mWeb != null && mReady) {
            mWeb.evaluateJavascript(script, null);
        }
    }

    private void measure() {
        if (mWeb != null && mReady) {
            mWeb.evaluateJavascript("LiveCar.stats()", stats -> Log.i(TAG, "3D page: " + stats));
        }
    }

    /** Dragging here turns the car. Anywhere else it changes the page. */
    boolean turnsCar(float x, float y) {
        View view = getView();
        return mReady && view != null && inCarArea(x, y, view.getWidth(), view.getHeight());
    }

    /** The #hit element of the page: an ellipse on a stage that is always 480 units high. */
    static boolean inCarArea(float x, float y, int width, int height) {
        if (width <= 0 || height <= 0) {
            return false;
        }
        float stage = Math.max(800, Math.round(480f * width / height));
        float scale = Math.min(width / stage, height / 480f);
        float unitX = (x - (width - stage * scale) / 2) / scale;
        float unitY = (y - (height - 480 * scale) / 2) / scale;
        RectF area = new RectF(stage / 2 - 175, 95, stage / 2 + 225, 360);
        float dx = (unitX - area.centerX()) / (area.width() / 2);
        float dy = (unitY - area.centerY()) / (area.height() / 2);
        return dx * dx + dy * dy <= 1;
    }

    // ---- what it shows

    private void takeAll() {
        if (mStatsClient == null) {
            return;
        }
        mValues.clear();
        StringBuilder units = new StringBuilder();
        for (Map.Entry<String, FieldSchema> field : mStatsClient.getSchema().entrySet()) {
            String unit = field.getValue().getUnit();
            if (unit != null && !unit.isEmpty()) {
                mValues.put(field.getKey() + ".unit", unit);
                if (LOGGED_UNITS.contains(field.getKey())) {
                    units.append(' ').append(field.getKey()).append('=').append(unit);
                }
            }
        }
        if (units.length() > 0) {
            Log.i(TAG, "Units named by the car:" + units);
        }
        take(mStatsClient.getMergedMeasurements());
    }

    private void take(Map<String, Object> values) {
        mValues.putAll(values);
        if (!mUpdatePlanned && isResumed()) {
            mUpdatePlanned = true;
            mHandler.postDelayed(mUpdate, Math.max(0, mLastUpdate + UPDATE_MS - SystemClock.uptimeMillis()));
        }
    }

    private void update() {
        mUpdatePlanned = false;
        if (!mReady) {
            return;
        }
        Map<String, Object> now = CarPageData.from(mValues);
        Map<String, Object> changes = CarPageData.changes(mSent, now);
        if (!changes.isEmpty()) {
            mSent = now;
            mLastUpdate = SystemClock.uptimeMillis();
            run("LiveCar.data(" + json(changes) + ")");
            showDial();
        }
    }

    private void sendOptions() {
        run("LiveCar.options(" + options(preferences(), CarLook.isDay(requireContext())) + ")");
    }

    static JSONObject options(SharedPreferences settings, boolean day) {
        Map<String, Object> options = new HashMap<>();
        options.put("day", day);
        options.put("ownDial", true);
        options.put("neon", settings.getBoolean("car3dNeon", false)
                ? ColourPreference.text(settings.getInt(PREF_NEON_COLOUR, ColourPreference.USUAL)) : null);
        options.put("blink", settings.getBoolean("car3dIndicators", true));
        options.put("lights", settings.getBoolean("car3dLights", true));
        options.put("tyres", settings.getBoolean("car3dTyres", true));
        options.put("lean", settings.getBoolean("car3dLean", true));
        options.put("gm", settings.getBoolean("car3dForce", true));
        options.put("mo", settings.getBoolean("car3dMotion", true));
        options.put("flipSteering", settings.getBoolean("car3dFlipSteering", false));
        options.put("flipLat", settings.getBoolean("car3dFlipSideways", false));
        options.put("flipLon", settings.getBoolean("car3dFlipForward", false));
        options.put("g0", settings.getBoolean("car3dLeft", true));
        options.put("g1", settings.getBoolean("car3dMiddle", true));
        options.put("g2", settings.getBoolean("car3dRight", true));
        // The same setting as the power gauge
        options.put("kw", settings.getBoolean("selectPowerUnit", true));
        options.put("plate", shorten(settings.getString("car3dPlate", ""), 12));
        options.put("country", shorten(settings.getString("car3dCountry", "GR"), 3));
        JSONObject json = json(options);
        try {
            json.put("view", new JSONObject(settings.getString(PREF_VIEW, "{}")));
        } catch (JSONException e) {
            Log.w(TAG, "Stored view ignored");
        }
        return json;
    }

    private static String shorten(String text, int length) {
        String trimmed = text.trim();
        return trimmed.length() > length ? trimmed.substring(0, length) : trimmed;
    }

    /** Unlike the constructor of JSONObject this keeps values that are null. */
    @SuppressWarnings("unchecked")
    static JSONObject json(Map<String, Object> values) {
        JSONObject json = new JSONObject();
        try {
            for (Map.Entry<String, Object> entry : values.entrySet()) {
                Object value = entry.getValue();
                json.put(entry.getKey(), value == null ? JSONObject.NULL
                        : value instanceof Map ? json((Map<String, Object>) value) : value);
            }
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        return json;
    }

    private SharedPreferences preferences() {
        return PreferenceManager.getDefaultSharedPreferences(requireContext());
    }

    /** All that the page can call. The calls arrive on another thread. */
    private final class Page {
        private final WebView mOwner;

        Page(WebView owner) {
            mOwner = owner;
        }

        private void post(Runnable action) {
            mHandler.post(() -> {
                if (mWeb == mOwner) {
                    action.run();
                }
            });
        }

        @JavascriptInterface
        public void ready() {
            post(Car3dFragment.this::ready);
        }

        @JavascriptInterface
        public void failed(String message) {
            post(() -> fail(message));
        }

        /** The page knows best when the car drives, and leaves the place free only then. */
        @JavascriptInterface
        public void dial(boolean shown) {
            post(() -> {
                mDriving = shown;
                showDial();
            });
        }

        @JavascriptInterface
        public void viewChanged(String view) {
            if (view != null && view.length() < 400) {
                post(() -> preferences().edit().putString(PREF_VIEW, view).apply());
            }
        }
    }

    private final class Console extends WebChromeClient {
        @Override
        public boolean onConsoleMessage(ConsoleMessage message) {
            if (message.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                Log.w(TAG, "Page: " + message.message());
                // Without WebGL the page cannot start, and it only says so here.
                if (!mReady && message.message().startsWith("model")) {
                    mHandler.post(() -> fail("could not start"));
                }
            }
            return true;
        }
    }

    private final class Client extends WebViewClient {
        @Override
        public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            return true;
        }

        @Override
        public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
            String scheme = request.getUrl().getScheme();
            if (PAGE.equals(request.getUrl().toString()) || "blob".equals(scheme) || "data".equals(scheme)) {
                return null;
            }
            return new WebResourceResponse("text/plain", "utf-8", new ByteArrayInputStream(new byte[0]));
        }

        @Override
        public boolean onRenderProcessGone(@NonNull WebView view, @NonNull RenderProcessGoneDetail detail) {
            if (view == mWeb) {
                fail("the renderer has stopped");
            }
            return true;
        }
    }
}
