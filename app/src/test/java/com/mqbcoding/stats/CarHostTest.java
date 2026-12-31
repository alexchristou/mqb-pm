package com.mqbcoding.stats;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.os.Parcelable;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentController;
import androidx.fragment.app.FragmentHostCallback;
import androidx.fragment.app.FragmentManager;
import androidx.preference.PreferenceManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.util.List;

/**
 * Runs the real car screens in a host like the one inside the Android Auto SDK: it is not an
 * activity and it uses the old FragmentController calls.
 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 35, application = android.app.Application.class, qualifiers = "w800dp-h480dp-land-night-mdpi")
public class CarHostTest {
    private static final String[] TAGS = {"car", "dashboard", "readings", "stopwatch"};

    private Context mContext;
    private FrameLayout mWindow;
    private int mHeight = 384;
    private ActivityController<android.app.Activity> mActivity;
    private FragmentController mFragments;
    private CarPages mPages;
    private int mSavedPage;
    private SharedPreferences mStored;

    private final class Host extends FragmentHostCallback<Object> {
        Host() {
            super(mContext, new Handler(Looper.getMainLooper()), 0);
        }

        @Override
        public Object onGetHost() {
            return CarHostTest.this;
        }

        @NonNull
        @Override
        public LayoutInflater onGetLayoutInflater() {
            return LayoutInflater.from(mContext).cloneInContext(mContext);
        }

        @Nullable
        @Override
        public View onFindViewById(int id) {
            return mWindow.findViewById(id);
        }

        @Override
        public boolean onHasView() {
            return true;
        }
    }

    @Before
    public void prepare() {
        // Frames follow the clock. Otherwise every frame moves the clock on, and a wait never ends while
        // something keeps moving, such as the needle of the stopwatch.
        org.robolectric.shadows.ShadowChoreographer.setPaused(true);
        org.robolectric.shadows.ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(16));
        for (SettingsScreen screen : SettingsScreen.values()) {
            PreferenceManager.setDefaultValues(RuntimeEnvironment.getApplication(), screen.xml, true);
        }
        // No telemetry here: the screens have to cope with a service that has not connected.
        Shadows.shadowOf(RuntimeEnvironment.getApplication()).declareComponentUnbindable(
                new ComponentName(RuntimeEnvironment.getApplication(), CarStatsService.class));
        Shadows.shadowOf(RuntimeEnvironment.getApplication()).setUnbindServiceCallsOnServiceDisconnected(false);
        mStored = PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
        mStored.edit().putString("selectedTheme", "Skoda vRS").putString("selectedFont", "skoda")
                .putString("selectedBackground", "background_incar_skoda").putBoolean("stagingActive", false).commit();
    }

    @After
    public void stop() {
        if (mFragments != null) {
            mFragments.dispatchDestroy();
        }
    }

    @SuppressWarnings("deprecation")
    private void start(Parcelable state) {
        mContext = new ContextThemeWrapper(RuntimeEnvironment.getApplication(), R.style.AppTheme_VolkswagenGTI);
        mContext.getTheme().applyStyle(CarLook.themeStyle(mStored.getString("selectedTheme", "")), true);
        CarLook.wear(mContext);
        mWindow = (FrameLayout) LayoutInflater.from(mContext).inflate(R.layout.activity_car_main, null);
        // Animations only run in a window.
        mActivity = Robolectric.buildActivity(android.app.Activity.class);
        mActivity.get().setTheme(android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        mActivity.create();
        mActivity.get().setContentView(mWindow, new FrameLayout.LayoutParams(800, mHeight));
        mActivity.start().resume().visible();
        mFragments = FragmentController.createController(new Host());
        mFragments.attachHost(null);
        if (state != null) {
            mFragments.restoreAllState(state, (List<Fragment>) null);
        }
        mFragments.dispatchCreate();
        mPages = new CarPages(manager(), mWindow, state == null ? CarPages.CAR : mSavedPage);
        mFragments.dispatchActivityCreated();
        mFragments.noteStateNotSaved();
        mFragments.execPendingActions();
        mFragments.dispatchStart();
        mFragments.dispatchResume();
        settle();
    }

    private FragmentManager manager() {
        return mFragments.getSupportFragmentManager();
    }

    /** Frame by frame, as on a screen, so that everything that moves gets there. */
    private static void pass(long millis) {
        for (long at = 0; at < millis; at += 16) {
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(16));
        }
    }

    private void settle() {
        mFragments.execPendingActions();
        // Lay out before animations run, as a real window does.
        layOut();
        pass(2000);
        layOut();
    }

    private void layOut() {
        mWindow.measure(View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(mHeight, View.MeasureSpec.EXACTLY));
        mWindow.layout(0, 0, 800, mHeight);
    }

    private void open(int page) {
        mPages.open(page);
        settle();
        for (int i = 0; i < TAGS.length; i++) {
            assertEquals(TAGS[i], i == page, page(i).isVisible());
        }
    }

    private Fragment page(int page) {
        return manager().findFragmentByTag(TAGS[page]);
    }

    @Test
    @SuppressWarnings("deprecation")
    public void aRestartComesBackToTheSamePage() {
        start(null);
        open(CarPages.STATS);
        restart();
        assertEquals(CarPages.STATS, mPages.page());
        assertTrue(page(CarPages.STATS).isVisible() && page(CarPages.STATS).isResumed());
        assertFalse(page(CarPages.GAUGES).isVisible());
        assertEquals("nothing twice", 4, manager().getFragments().size());
        open(CarPages.GAUGES);
    }

    @SuppressWarnings("deprecation")
    private void restart() {
        mFragments.dispatchPause();
        mFragments.dispatchStop();
        mSavedPage = mPages.page();
        Parcelable state = mFragments.saveAllState();
        mFragments.dispatchDestroy();
        start(state);
    }

    private void touch(int action, long at, float x, float y) {
        MotionEvent event = MotionEvent.obtain(1000, 1000 + at, action, x, y, 0);
        mWindow.dispatchTouchEvent(event);
        event.recycle();
    }

    private void drag(float fromX, float fromY, float toX, float toY, long millis) {
        touch(MotionEvent.ACTION_DOWN, 0, fromX, fromY);
        for (int i = 1; i <= 10; i++) {
            touch(MotionEvent.ACTION_MOVE, millis * i / 10, fromX + (toX - fromX) * i / 10, fromY + (toY - fromY) * i / 10);
        }
        touch(MotionEvent.ACTION_UP, millis, toX, toY);
        settle();
    }

    private void swipeLeft() {
        drag(600, 200, 250, 210, 200);
    }

    private void swipeRight() {
        drag(250, 200, 600, 210, 200);
    }

    private View dot(int page) {
        return ((PageDots) mWindow.findViewById(R.id.pageDots)).getChildAt(page);
    }

    private void isOpen(int page) {
        assertEquals(page, mPages.page());
        for (int i = 0; i < TAGS.length; i++) {
            assertEquals(TAGS[i], i == page, page(i).isVisible());
            assertEquals(TAGS[i], i == page, dot(i).isSelected());
        }
        View moving = mWindow.findViewById(R.id.fragment_container);
        assertEquals(0f, moving.getTranslationX(), 0.01f);
        assertEquals(1f, moving.getAlpha(), 0.01f);
    }

    @Test
    public void swipesGoRoundTheFourPagesInOrder() {
        start(null);
        isOpen(CarPages.CAR);
        swipeLeft();
        isOpen(CarPages.GAUGES);
        swipeLeft();
        isOpen(CarPages.STATS);
        swipeLeft();
        isOpen(CarPages.STOPWATCH);
        swipeLeft();
        isOpen(CarPages.CAR);
        swipeRight();
        isOpen(CarPages.STOPWATCH);
        swipeRight();
        isOpen(CarPages.STATS);
    }

    @Test
    public void onlyAClearSidewaysDragChangesThePage() {
        start(null);
        open(CarPages.GAUGES);
        drag(400, 100, 430, 330, 200);
        isOpen(CarPages.GAUGES);
        drag(400, 200, 340, 200, 900);
        isOpen(CarPages.GAUGES);
    }

    @Test
    public void aTapStillReachesTheGaugeAndASwipeDoesNot() {
        start(null);
        open(CarPages.GAUGES);
        int[] taps = {0};
        mWindow.findViewById(R.id.constraintClockCenter).setOnClickListener(v -> taps[0]++);
        touch(MotionEvent.ACTION_DOWN, 0, 400, 200);
        touch(MotionEvent.ACTION_MOVE, 20, 403, 201);
        touch(MotionEvent.ACTION_UP, 60, 403, 201);
        settle();
        assertEquals(1, taps[0]);
        isOpen(CarPages.GAUGES);
        swipeLeft();
        assertEquals(1, taps[0]);
        isOpen(CarPages.STATS);
    }

    private void tap(float x, float y) {
        touch(MotionEvent.ACTION_DOWN, 0, x, y);
        touch(MotionEvent.ACTION_UP, 60, x, y);
        settle();
    }

    @Test
    public void dotsOpenPagesByTapAndByKnob() {
        // A knob takes the screen out of touch mode, in which nothing can have focus.
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().setInTouchMode(false);
        start(null);
        java.util.ArrayList<View> found = mWindow.getFocusables(View.FOCUS_FORWARD);
        for (int i = 0; i < 4; i++) {
            Rect at = where(dot(i));
            assertTrue(at + "", at.height() >= 74 && at.width() >= 44 && at.bottom <= mHeight);
            assertTrue(found.contains(dot(i)));
            assertTrue(dot(i).getContentDescription().length() > 0);
        }
        for (int i : new int[]{3, 2, 1, 0, 1}) {
            Rect at = where(dot(i));
            tap(at.centerX(), at.centerY());
            isOpen(i);
        }
        assertTrue(mWindow.getFocusables(View.FOCUS_FORWARD).contains(mWindow.findViewById(R.id.constraintClockLeft)));
        assertTrue(dot(3).requestFocus());
        dot(3).dispatchKeyEvent(new android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_DPAD_CENTER));
        dot(3).dispatchKeyEvent(new android.view.KeyEvent(android.view.KeyEvent.ACTION_UP, android.view.KeyEvent.KEYCODE_DPAD_CENTER));
        settle();
        isOpen(CarPages.STOPWATCH);
    }

    /** Puts readings in the list, as the car would. */
    @SuppressWarnings("unchecked")
    private android.widget.ListView fillStats() throws Exception {
        Object stats = page(CarPages.STATS);
        java.lang.reflect.Field field = ReadingsViewFragment.class.getDeclaredField("mLastMeasurements");
        field.setAccessible(true);
        java.util.Map<String, Object> values = (java.util.Map<String, Object>) field.get(stats);
        String[] names = {"batteryVoltage", "coolantTemperature", "oilTemperature", "engineSpeed", "vehicleSpeed",
                "outsideTemperature", "tankLevelPrimary", "wheelAngle", "yawRate", "currentTorque"};
        for (int i = 0; i < names.length; i++) {
            values.put(names[i], 12.5f * (i + 1));
        }
        field = ReadingsViewFragment.class.getDeclaredField("adapter");
        field.setAccessible(true);
        ((ReadingsViewFragment.HashMapAdapter) field.get(stats)).putAll(values);
        settle();
        return mWindow.findViewById(R.id.lvItems);
    }

    @Test
    public void statsScrollUpAndDownAndKeepTheirPlace() throws Exception {
        start(null);
        open(CarPages.STATS);
        android.widget.ListView list = fillStats();
        assertTrue("above the dots", where(list).bottom - 1 <= where(dot(0)).top + 1);
        drag(400, 280, 420, 60, 400);
        isOpen(CarPages.STATS);
        int first = list.getFirstVisiblePosition();
        assertTrue("" + first, first > 0);
        swipeLeft();
        isOpen(CarPages.STOPWATCH);
        swipeRight();
        isOpen(CarPages.STATS);
        assertEquals(first, list.getFirstVisiblePosition());
    }

    private void openDetails() throws Exception {
        java.util.HashMap<String, com.github.martoreto.aauto.vex.FieldSchema> schema = new java.util.HashMap<>();
        schema.put("test", null); // Any entry: an empty one means that the car has not sent it yet.
        java.lang.reflect.Field field = ReadingsViewFragment.class.getDeclaredField("mSchema");
        field.setAccessible(true);
        field.set(page(CarPages.STATS), schema);
        android.widget.ListView list = fillStats();
        list.performItemClick(list.getChildAt(0), 0, 0);
        settle();
        assertTrue(mWindow.findViewById(R.id.items_fragment_back_btn).isShown());
        assertFalse(list.isShown());
    }

    @Test
    public void detailsHaveAWayBackAndSwipesLeaveThem() throws Exception {
        start(null);
        mWindow.setBackground(CarLook.background(mContext, "background_incar_skoda"));
        open(CarPages.STATS);
        openDetails();
        android.widget.TextView name = mWindow.findViewById(R.id.fragment_item_details_tv_itemName_value);
        name.setText("Coolant temperature");
        for (int[] text : new int[][]{{R.id.fragment_item_details_tv_currentValue_value, R.string.item_details_current},
                {R.id.fragment_item_details_tv_minVal_value, 0}, {R.id.fragment_item_details_tv_maxVal_value, 0}}) {
            ((android.widget.TextView) mWindow.findViewById(text[0])).setText("89.0");
        }
        layOut();
        Screens.save("page-details", mWindow);
        Rect back = where(R.id.items_fragment_back_btn);
        assertTrue(back.height() >= 76);
        tap(back.centerX(), back.centerY());
        assertEquals(null, mWindow.findViewById(R.id.items_fragment_back_btn));
        isOpen(CarPages.STATS);
        openDetails();
        swipeLeft();
        isOpen(CarPages.STOPWATCH);
        assertEquals(null, mWindow.findViewById(R.id.items_fragment_back_btn));
        swipeRight();
        openDetails();
        Rect gauges = where(dot(CarPages.GAUGES));
        tap(gauges.centerX(), gauges.centerY());
        isOpen(CarPages.GAUGES);
    }

    @Test
    public void theStopwatchGoesOnBehindOtherPages() {
        start(null);
        open(CarPages.STOPWATCH);
        tap(where(R.id.imgbtnSwStart).centerX(), where(R.id.imgbtnSwStart).centerY());
        tap(where(R.id.imgbtnSwSaveLap).centerX(), where(R.id.imgbtnSwSaveLap).centerY());
        long before = shownTime();
        assertTrue("" + before, before > 0);
        swipeLeft();
        isOpen(CarPages.CAR);
        pass(65000);
        swipeRight();
        isOpen(CarPages.STOPWATCH);
        assertTrue(shownTime() + " after " + before, shownTime() >= before + 69_000 - 16);
        assertEquals(1, laps().getCount());
        restart();
        isOpen(CarPages.STOPWATCH);
        assertTrue(shownTime() >= before + 69_000 - 16);
        assertEquals(1, laps().getCount());
        assertEquals(View.VISIBLE, mWindow.findViewById(R.id.imgbtnSwPause).getVisibility());
        tap(where(R.id.imgbtnSwPause).centerX(), where(R.id.imgbtnSwPause).centerY());
        long stopped = shownTime();
        settle();
        assertEquals(stopped, shownTime());
        tap(where(R.id.imgbtnSwReset).centerX(), where(R.id.imgbtnSwReset).centerY());
        assertEquals(0, shownTime());
        assertEquals(0, laps().getCount());
    }

    private android.widget.ListView laps() {
        return mWindow.findViewById(R.id.listSwLaps);
    }

    private long shownTime() {
        String[] parts = ((android.widget.TextView) mWindow.findViewById(R.id.textTimer)).getText().toString().split("[:.]");
        return ((Long.parseLong(parts[0]) * 60 + Long.parseLong(parts[1])) * 60 + Long.parseLong(parts[2])) * 1000
                + Long.parseLong(parts[3]);
    }

    /** Another theme creates the views again, also of the pages that are not open. */
    @Test
    public void anotherThemeKeepsThePageAndTheTime() {
        start(null);
        open(CarPages.STOPWATCH);
        tap(where(R.id.imgbtnSwStart).centerX(), where(R.id.imgbtnSwStart).centerY());
        View old = mWindow.findViewById(R.id.textTimer);
        mPages.redraw();
        settle();
        assertTrue(old != mWindow.findViewById(R.id.textTimer));
        isOpen(CarPages.STOPWATCH);
        assertTrue(shownTime() > 2000);
        swipeLeft();
        isOpen(CarPages.CAR);
    }

    private Car3dFragment car() {
        return (Car3dFragment) page(CarPages.CAR);
    }

    private android.webkit.WebView web() {
        android.view.ViewGroup frame = (android.view.ViewGroup) car().requireView();
        return frame.getChildAt(0) instanceof android.webkit.WebView ? (android.webkit.WebView) frame.getChildAt(0) : null;
    }

    private org.robolectric.shadows.ShadowWebView shadow() {
        return Shadows.shadowOf(web());
    }

    /** Calls what the page calls. */
    private void page(String method, String... text) throws Exception {
        Object bridge = shadow().getJavascriptInterface("Android");
        java.lang.reflect.Method call = text.length == 0 ? bridge.getClass().getMethod(method)
                : bridge.getClass().getMethod(method, String.class);
        call.setAccessible(true);
        call.invoke(bridge, (Object[]) text);
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private boolean message() {
        return mWindow.findViewById(R.id.car3d_message).getVisibility() == View.VISIBLE;
    }

    @Test
    public void aDragOnTheCarTurnsItAndElsewhereChangesThePage() throws Exception {
        start(null);
        assertFalse("not before it is there", car().turnsCar(400, 180));
        page("ready");
        drag(480, 180, 330, 185, 200);
        isOpen(CarPages.CAR);
        drag(700, 60, 350, 65, 200);
        isOpen(CarPages.GAUGES);
        drag(480, 180, 130, 185, 200);
        isOpen(CarPages.STATS);
    }

    @Test
    public void theCarAreaIsWhereThePageHasIt() {
        for (int[] size : new int[][]{{800, 480}, {800, 384}, {1280, 720}}) {
            float scale = size[1] / 480f;
            float middle = size[0] / 2f + 25 * scale;
            assertTrue(Car3dFragment.inCarArea(middle, 227 * scale, size[0], size[1]));
            assertTrue(Car3dFragment.inCarArea(middle - 195 * scale, 227 * scale, size[0], size[1]));
            assertFalse(Car3dFragment.inCarArea(middle - 205 * scale, 227 * scale, size[0], size[1]));
            assertFalse("corner", Car3dFragment.inCarArea(middle - 190 * scale, 100 * scale, size[0], size[1]));
            assertFalse("readings", Car3dFragment.inCarArea(middle, 400 * scale, size[0], size[1]));
        }
    }

    @Test
    public void thePageIsLocalAndStopsWhenItIsNotOpen() throws Exception {
        start(null);
        android.webkit.WebSettings settings = web().getSettings();
        assertEquals("file:///android_asset/live-car.html", shadow().getLastLoadedUrl());
        assertTrue(settings.getBlockNetworkLoads());
        assertFalse(settings.getAllowFileAccess());
        assertFalse(settings.getAllowContentAccess());
        page("ready");
        assertTrue(shadow().wasOnResumeCalled());
        android.webkit.WebView web = web();
        open(CarPages.GAUGES);
        assertFalse(car().isResumed());
        assertTrue(shadow().wasOnPauseCalled());
        open(CarPages.CAR);
        assertTrue(car().isResumed());
        assertEquals("the same one", web, web());
        mPages.redraw();
        settle();
        assertEquals("only its colours change", web, web());
        assertFalse(shadow().wasDestroyCalled());
    }

    @Test
    public void aFailureShowsAMessageAndTheOtherPagesGoOn() throws Exception {
        start(null);
        page("failed", "no WebGL");
        assertTrue(message());
        assertEquals(null, web());
        swipeLeft();
        isOpen(CarPages.GAUGES);
        swipeRight();
        isOpen(CarPages.CAR);
        assertFalse("tries again", message());
        page("ready");
        pass(25_000);
        assertFalse(message());
        shadow().getWebViewClient().onRenderProcessGone(web(), null);
        assertTrue(message());
    }

    @Test
    public void aPageThatNeverStartsShowsTheMessage() {
        start(null);
        assertFalse(message());
        pass(21_000);
        assertTrue(message());
    }

    @Test
    public void theViewIsKeptAndSentBack() throws Exception {
        start(null);
        page("ready");
        page("viewChanged", "{\"view\":[30,5]}");
        assertEquals(30, Car3dFragment.options(mStored, false).getJSONObject("view").getJSONArray("view").getInt(0));
        mStored.edit().putString("car3dView", "nonsense").commit();
        assertFalse(Car3dFragment.options(mStored, false).has("view"));
        mStored.edit().putString("car3dPlate", " \"); alert(1); (\" ").putBoolean("car3dLights", false).commit();
        assertEquals("\"); alert(1)", Car3dFragment.options(mStored, false).getString("plate"));
        assertTrue(Car3dFragment.options(mStored, false).toString().contains("\\\""));
        assertFalse(Car3dFragment.options(mStored, false).getBoolean("lights"));
        assertTrue(Car3dFragment.options(mStored, false).getBoolean("tyres"));
    }

    @Test
    public void theNeonColourIsSentOnlyWhenItIsOn() {
        assertTrue(Car3dFragment.options(mStored, true).optBoolean("day"));
        assertTrue("sent as nothing", Car3dFragment.options(mStored, false).isNull("neon"));
        mStored.edit().putBoolean("car3dNeon", true).commit();
        assertEquals("#2F7BFF", Car3dFragment.options(mStored, false).optString("neon"));
        mStored.edit().putInt("car3dNeonColour", 0xFFFF3DB8).commit();
        assertEquals("#FF3DB8", Car3dFragment.options(mStored, false).optString("neon"));
    }

    /** Android Auto changes to light and back while a gauge is shown as a graph. */
    @Test
    public void lightAndDarkKeepEverythingInPlace() throws Exception {
        start(null);
        android.webkit.WebView web = web();
        open(CarPages.GAUGES);
        sample();
        View graph = mWindow.findViewById(R.id.constraintGraphLeft);
        assertEquals(View.INVISIBLE, graph.getVisibility());
        tap(where(R.id.constraintClockLeft).centerX(), where(R.id.constraintClockLeft).centerY());
        assertEquals(View.VISIBLE, graph.getVisibility());
        int dark = ((android.widget.TextView) mWindow.findViewById(R.id.value_Element1)).getCurrentTextColor();
        for (boolean day : new boolean[]{true, false}) {
            light(day);
            isOpen(CarPages.GAUGES);
            assertTrue("another view", graph != mWindow.findViewById(R.id.constraintGraphLeft));
            graph = mWindow.findViewById(R.id.constraintGraphLeft);
            assertEquals(View.VISIBLE, graph.getVisibility());
            assertEquals(0f, mWindow.findViewById(R.id.constraintClockLeft).getAlpha(), 0f);
            int text = ((android.widget.TextView) mWindow.findViewById(R.id.value_Element1)).getCurrentTextColor();
            assertEquals(day, text != dark);
            assertEquals(web, web());
        }
    }

    @SuppressWarnings("deprecation")
    private void light(boolean day) {
        android.content.res.Configuration now =
                new android.content.res.Configuration(mContext.getResources().getConfiguration());
        now.uiMode = now.uiMode & ~android.content.res.Configuration.UI_MODE_NIGHT_MASK
                | (day ? android.content.res.Configuration.UI_MODE_NIGHT_NO : android.content.res.Configuration.UI_MODE_NIGHT_YES);
        mContext.getResources().updateConfiguration(now, mContext.getResources().getDisplayMetrics());
        CarLook.wear(mContext);
        mPages.redraw();
        mWindow.setBackground(CarLook.ground(mContext, mStored.getString("selectedBackground", "")));
        settle();
    }

    /** All pages by day, with a drawn dial and with the dials of the themes. */
    @Test
    public void picturesByDay() throws Exception {
        mStored.edit().putString("selectedView1_1", "batteryVoltage").putString("selectedView2_1", "coolantTemperature")
                .putString("selectedView3_1", "outsideTemperature").putString("selectedView4_1", "tankLevelPrimary").commit();
        start(null);
        light(true);
        open(CarPages.GAUGES);
        ((android.widget.TextView) mWindow.findViewById(R.id.textTitleElementLeft)).setText("Example street, Town");
        mWindow.findViewById(R.id.titleIcon2).setVisibility(View.VISIBLE);
        for (String style : new String[]{"arc", "theme"}) {
            mStored.edit().putString("gaugeStyle", style).commit();
            settle();
            sample();
            Screens.save("day-gauges-" + style, mWindow);
        }
        tap(where(R.id.constraintClockLeft).centerX(), where(R.id.constraintClockLeft).centerY());
        Screens.save("day-graph", mWindow);
        open(CarPages.STATS);
        fillStats();
        Screens.save("day-stats", mWindow);
        open(CarPages.STOPWATCH);
        dot(2).setPressed(true);
        Screens.save("day-stopwatch", mWindow);
    }

    @Test
    public void motionAndDirectionsCanBeSet() throws Exception {
        start(null);
        String[][] switches = {{"mo", "car3dMotion", "true"}, {"flipSteering", "car3dFlipSteering", "false"},
                {"flipLat", "car3dFlipSideways", "false"}, {"flipLon", "car3dFlipForward", "false"},
                {"kw", "selectPowerUnit", "true"}};
        for (String[] item : switches) {
            boolean usual = Boolean.parseBoolean(item[2]);
            assertEquals(item[0], usual, Car3dFragment.options(mStored, false).getBoolean(item[0]));
            mStored.edit().putBoolean(item[1], !usual).commit();
            assertEquals(item[0], !usual, Car3dFragment.options(mStored, false).getBoolean(item[0]));
        }
    }

    /** Nothing is cut off, and the dots cover no dial, value, list or button. */
    @Test
    public void everythingFits() {
        for (int height : new int[]{384, 480}) {
            mHeight = height;
            start(null);
            open(CarPages.GAUGES);
            Rect dots = where(R.id.pageDots);
            for (int id : new int[]{R.id.dial_Left, R.id.dial_Center, R.id.dial_Right, R.id.value_Element1,
                    R.id.value_Element2, R.id.value_Element3, R.id.value_Element4, R.id.icon_Element3, R.id.icon_Element4}) {
                Rect at = where(id);
                String name = mContext.getResources().getResourceEntryName(id) + " " + at + " at " + height;
                assertTrue(name, at.top >= 34 && at.bottom <= height);
                assertTrue(name + dots, !Rect.intersects(at, new Rect(dots.left, dots.top + 1, dots.right, dots.bottom)));
            }
            assertEquals(where(R.id.dial_Center).top, where(R.id.dial_Left).top);
            assertEquals(where(R.id.dial_Right).top, where(R.id.dial_Left).top);
            open(CarPages.STOPWATCH);
            for (int id : new int[]{R.id.dialMeasStopWatch, R.id.textTimer, R.id.imgbtnSwReset, R.id.listSwLaps}) {
                Rect at = where(id);
                assertTrue(at + " " + dots, at.top >= 0 && at.bottom <= dots.top + 1);
            }
            if (height == 384) {
                mFragments.dispatchDestroy();
            }
        }
    }

    private Rect where(int id) {
        return where(mWindow.findViewById(id));
    }

    private static Rect where(View view) {
        int[] at = new int[2];
        view.getLocationInWindow(at);
        return new Rect(at[0], at[1], at[0] + view.getWidth(), at[1] + view.getHeight());
    }

    /** All pages at both sizes and in both layouts, on a dark and on a light background. */
    @Test
    public void pictures() throws Exception {
        String[] looks = {"Skoda vRS", "background_incar_skoda", "VW GTI", "background_incar_gte"};
        for (int height : new int[]{384, 480}) {
            for (int look = 0; look < looks.length; look += 2) {
                mHeight = height;
                mStored.edit().putString("selectedTheme", looks[look]).putString("selectedBackground", looks[look + 1])
                        .putBoolean("threeGauges", true).putString("selectedView1_1", "batteryVoltage")
                        .putString("selectedView2_1", "coolantTemperature").putString("selectedView3_1", "outsideTemperature")
                        .putString("selectedView4_1", "tankLevelPrimary").commit();
                start(null);
                open(CarPages.GAUGES);
                mWindow.setBackground(CarLook.background(mContext, looks[look + 1]));
                String name = height + (look == 0 ? "-dark" : "-light");
                sample();
                ((android.widget.TextView) mWindow.findViewById(R.id.textTitleElementLeft)).setText("Example street, Town");
                mWindow.findViewById(R.id.titleIcon2).setVisibility(View.VISIBLE);
                layOut();
                assertTrue("uses the corner", where(R.id.titleIcon2).left < 20);
                Screens.save("page-gauges3-" + name, mWindow);
                mStored.edit().putBoolean("threeGauges", false).commit();
                settle();
                sample();
                Screens.save("page-gauges2-" + name, mWindow);
                open(CarPages.STATS);
                fillStats();
                Screens.save("page-stats-" + name, mWindow);
                open(CarPages.STOPWATCH);
                dot(2).setPressed(true);
                Screens.save("page-stopwatch-" + name, mWindow);
                if (height == 384 || look == 0) {
                    mFragments.dispatchDestroy();
                }
            }
        }
    }

    private void two(boolean two, String... values) {
        SharedPreferences.Editor edit = mStored.edit().putBoolean("threeGauges", !two);
        for (int i = 0; i < values.length; i++) {
            edit.putString("selectedView" + (i + 1) + "_1", values[i]);
        }
        edit.commit();
        settle();
    }

    /** Sample values, for the pictures. */
    @SuppressWarnings("unchecked")
    private void sample() throws Exception {
        java.lang.reflect.Field field = DashboardFragment.class.getDeclaredField("mLastMeasurements");
        field.setAccessible(true);
        java.util.Map<String, Object> values =
                (java.util.Map<String, Object>) field.get(manager().findFragmentByTag("dashboard"));
        values.put("oilTemperature", 94f);
        values.put("engineSpeed", 2100f);
        values.put("batteryVoltage", 14.2f);
        values.put("coolantTemperature", 89f);
        values.put("outsideTemperature", 11.5f);
        values.put("tankLevelPrimary", 0.6f);
        values.put("unitTemperature.temperatureUnit", "C");
        refresh();
    }

    @Test
    @SuppressWarnings("unchecked")
    public void theGaugeTextsShowZeroAndColdTemperatures() throws Exception {
        mStored.edit().putString("selectedView1_1", "coolantTemperature").putString("selectedView2_1", "oilTemperature")
                .putString("selectedView3_1", "gearboxOilTemperature").commit();
        start(null);
        open(CarPages.GAUGES);
        java.lang.reflect.Field field = DashboardFragment.class.getDeclaredField("mLastMeasurements");
        field.setAccessible(true);
        java.util.Map<String, Object> values =
                (java.util.Map<String, Object>) field.get(manager().findFragmentByTag("dashboard"));
        int[] texts = {R.id.value_Element1, R.id.value_Element2, R.id.value_Element3};
        String[] keys = {"coolantTemperature", "oilTemperature", "gearboxOilTemperature"};
        refresh();
        for (int id : texts) {
            assertEquals("-,-°", ((android.widget.TextView) mWindow.findViewById(id)).getText().toString());
        }
        for (float temperature : new float[]{89f, 0f, -6.5f}) {
            for (String key : keys) {
                values.put(key, temperature);
            }
            refresh();
            for (int id : texts) {
                assertEquals(String.format(java.util.Locale.US, "%.1f°", temperature),
                        ((android.widget.TextView) mWindow.findViewById(id)).getText().toString());
            }
        }
    }

    /** The timer that does this in the car does not run in a test. */
    private void refresh() throws Exception {
        java.lang.reflect.Method update = DashboardFragment.class.getDeclaredMethod("doUpdate");
        update.setAccessible(true);
        for (int i = 0; i < 2; i++) {
            update.invoke(manager().findFragmentByTag("dashboard"));
            settle();
        }
    }

    /** Where a view is drawn, with its size on the screen. */
    private android.graphics.RectF drawn(int id) {
        View view = mWindow.findViewById(id);
        android.graphics.RectF at = new android.graphics.RectF(0, 0, view.getWidth(), view.getHeight());
        for (View v = view; v != mWindow; v = (View) v.getParent()) {
            v.getMatrix().mapRect(at);
            at.offset(v.getLeft(), v.getTop());
        }
        return at;
    }

    private static final String[] FOUR = {"batteryVoltage", "coolantTemperature",
            "outsideTemperature", "tankLevelPrimary"};

    @Test
    public void twoGaugesAreLargerAndNothingOverlaps() throws Exception {
        for (int height : new int[]{384, 480}) {
            for (boolean values : new boolean[]{false, true}) {
                mHeight = height;
                start(null);
                open(CarPages.GAUGES);
                two(true, values ? FOUR : new String[]{"none", "1", "none", "none"});
                android.graphics.RectF left = drawn(R.id.dial_Left);
                android.graphics.RectF right = drawn(R.id.dial_Right);
                assertTrue(left + " " + height, left.width() > 1.2f * 275);
                assertEquals(left.width(), right.width(), 1);
                assertTrue(left + " " + right, left.left >= 0 && left.right <= right.left + 1 && right.right <= 800.5f);
                assertTrue(left.top >= 33 && left.bottom <= height);
                assertTrue(drawn(R.id.dial_Center).right < 0);
                // The dials are round, so the corner of the dots can be inside the square but not on the dial.
                // What is drawn of the dots is a band in the middle, 32 high.
                Rect dots = where(R.id.pageDots);
                dots.inset(4, (dots.height() - 32) / 2);
                double corner = Math.hypot(dots.left - left.centerX(), dots.top - left.centerY());
                assertTrue(corner + " " + left, corner >= left.width() / 2 - 1);
                if (values) {
                    float last = 0;
                    int[][] rows = {{R.id.icon_Element1, R.id.value_Element1}, {R.id.icon_Element2, R.id.value_Element2},
                            {R.id.icon_Element3, R.id.value_Element3}, {R.id.icon_Element4, R.id.value_Element4}};
                    for (int[] row : rows) {
                        for (int id : row) {
                            android.graphics.RectF at = drawn(id);
                            assertTrue(at + " after " + last, at.top >= last - 9);
                            assertTrue(at + " " + left + " " + right, at.left >= left.right - 1 && at.right <= right.left + 1);
                            last = at.bottom;
                        }
                    }
                    assertTrue("" + last, last <= where(R.id.pageDots).top + 1);
                }
                mFragments.dispatchDestroy();
            }
        }
        start(null);
    }

    @Test
    public void threeGaugesLookTheSameAfterTwo() {
        start(null);
        open(CarPages.GAUGES);
        int[] ids = {R.id.dial_Left, R.id.dial_Center, R.id.dial_Right, R.id.value_Element1, R.id.icon_Element4};
        android.graphics.RectF[] before = new android.graphics.RectF[ids.length];
        for (int i = 0; i < ids.length; i++) {
            before[i] = drawn(ids[i]);
        }
        two(true);
        assertTrue(drawn(R.id.dial_Center).right < 0);
        two(false);
        for (int i = 0; i < ids.length; i++) {
            assertEquals(before[i], drawn(ids[i]));
        }
    }

    @Test
    public void theNeedlesFitAlthoughTheGaugesWereMadeBehindTheCarPage() throws Exception {
        // One of the themes with a picture as needle
        mStored.edit().putString("selectedTheme", "VW GTI").commit();
        start(null);
        com.github.anastr.speedviewlib.Speedometer dial = mWindow.findViewById(R.id.dial_Left);
        assertEquals(0, dial.getHeight());
        open(CarPages.GAUGES);
        java.lang.reflect.Field needle = com.github.anastr.speedviewlib.Speedometer.class.getDeclaredField("indicator");
        needle.setAccessible(true);
        Object indicator = needle.get(dial);
        assertTrue(indicator instanceof com.github.anastr.speedviewlib.components.Indicators.ImageIndicator);
        java.lang.reflect.Field height = indicator.getClass().getDeclaredField("height");
        height.setAccessible(true);
        assertEquals(dial.getHeight(), ((Number) height.get(indicator)).intValue());
    }

    /** The gauges are made while the 3D page is open. */
    @Test
    public void aLayoutChosenBehindTheCarPageIsThereWhenTheGaugesOpen() throws Exception {
        start(null);
        open(CarPages.GAUGES);
        two(true);
        android.graphics.RectF expected = drawn(R.id.dial_Left);
        two(false);
        android.graphics.RectF three = drawn(R.id.dial_Left);
        open(CarPages.CAR);
        two(true);
        open(CarPages.GAUGES);
        assertEquals(expected, drawn(R.id.dial_Left));
        assertTrue(drawn(R.id.dial_Center).right < 0);
        open(CarPages.CAR);
        two(false);
        open(CarPages.GAUGES);
        assertEquals(three, drawn(R.id.dial_Left));
        Screens.save("gauges-after-hidden", mWindow);
    }

    @Test
    public void aTapOnALargeGaugeShowsItsGraphUntilTheNextTap() {
        start(null);
        open(CarPages.GAUGES);
        two(true);
        android.graphics.RectF dial = drawn(R.id.dial_Right);
        tap(dial.centerX(), dial.bottom - 15);
        View graph = mWindow.findViewById(R.id.constraintGraphRight);
        assertEquals(View.VISIBLE, graph.getVisibility());
        assertEquals(1f, graph.getAlpha(), 0.01f);
        assertEquals(dial.centerX(), drawn(R.id.constraintGraphRight).centerX(), 2);
        swipeLeft();
        swipeRight();
        assertEquals("still the graph", 1f, mWindow.findViewById(R.id.constraintGraphRight).getAlpha(), 0.01f);
    }

    /** Settings as 0.93.0 left them, with the navigation instructions in a gauge and a value missing. */
    @Test
    public void settingsFromTheLastVersionStillWork() throws Exception {
        mStored.edit().putBoolean("d6_active", true).putString("selectedClockRight6", "navigation")
                .putString("selectedClockLeft1", "navigation").putString("selectedClockRight1", "exlap-oilTemperature")
                .remove("selectedClockCenter1").putString("selectedView1_1", "1").remove("threeGauges").commit();
        start(null);
        open(CarPages.GAUGES);
        sample();
        assertEquals("three gauges", View.VISIBLE, mWindow.findViewById(R.id.constraintClockCenter).getVisibility());
        assertTrue(drawn(R.id.dial_Center).left > 200);
        assertEquals("exlap-batteryVoltage", DashboardFragment.gaugeData(mStored, 0));
        assertEquals(14.2f, speed(R.id.dial_Left), 0.2f);
        assertEquals("the usual one", 94f, speed(R.id.dial_Center), 1f);
        assertEquals(94f, speed(R.id.dial_Right), 1f);
        assertEquals("no dash for a value that was never chosen", null, shown(R.id.value_Element1));
        assertEquals("left alone", "navigation", mStored.getString("selectedClockRight6", null));
    }

    private float speed(int id) {
        return ((com.github.anastr.speedviewlib.Speedometer) mWindow.findViewById(id)).getSpeed();
    }

    @Test
    public void highestValuesStayUntilTheGaugeChanges() throws Exception {
        mStored.edit().putBoolean("maxValuesActive", true).commit();
        start(null);
        open(CarPages.GAUGES);
        sample();
        assertEquals("2.1", shown(R.id.textMaxRight));
        swipeLeft();
        swipeRight();
        assertEquals("2.1", shown(R.id.textMaxRight));
        mStored.edit().putString("selectedClockRight1", "exlap-coolantTemperature").commit();
        settle();
        assertEquals("0.0", shown(R.id.textMaxRight));
    }

    private String shown(int id) {
        android.widget.TextView view = mWindow.findViewById(id);
        return view.getVisibility() == View.VISIBLE ? view.getText().toString() : null;
    }

    private GaugeFace face(int id) {
        return (GaugeFace) ((android.widget.ImageView) mWindow.findViewById(id)).getDrawable();
    }

    private static final int[] DIALS = {R.id.dial_Left, R.id.dial_Center, R.id.dial_Right};
    private static final int[] FACES = {R.id.face_Left, R.id.face_Center, R.id.face_Right};

    private void values(String... keys) {
        SharedPreferences.Editor edit = mStored.edit();
        for (int i = 0; i < keys.length; i++) {
            edit.putString("selectedView" + (i + 1) + "_1", keys[i]);
        }
        edit.commit();
    }

    /** Every style in every layout, with the values the car sent. */
    @Test
    public void drawnStylesShowTheSameValuesInPlaceOfTheDials() throws Exception {
        values(FOUR);
        for (int height : new int[]{384, 480}) {
            mHeight = height;
            start(null);
            open(CarPages.GAUGES);
            mWindow.setBackground(CarLook.background(mContext, height == 384 ? "background_incar_gte" : "background_incar_skoda"));
            for (String style : new String[]{"arc", "segments", "needle", "bar", "digital"}) {
                mStored.edit().putString("gaugeStyle", style).putBoolean("threeGauges", true)
                        .putBoolean("maxValuesActive", height == 480).putBoolean("maxMarksActive", height == 480).commit();
                sample();
                for (int i = 0; i < 3; i++) {
                    assertTrue(mWindow.findViewById(FACES[i]).isShown());
                    assertFalse(mWindow.findViewById(DIALS[i]).isShown());
                    assertEquals(speed(DIALS[i]), face(FACES[i]).value(), 0.1f);
                }
                assertFalse(mWindow.findViewById(R.id.textMaxLeft).isShown());
                Screens.save("style-" + style + "-3-" + height, mWindow);
                mStored.edit().putBoolean("threeGauges", false).commit();
                settle();
                Screens.save("style-" + style + "-2-" + height, mWindow);
            }
            mStored.edit().putString("gaugeStyle", "theme").commit();
            settle();
            assertTrue(mWindow.findViewById(R.id.dial_Left).isShown());
            assertFalse(mWindow.findViewById(R.id.face_Left).isShown());
            if (height == 384) {
                mFragments.dispatchDestroy();
            }
        }
    }

    private static final String[] BRANDS = {"ferrari", "porsche", "lamborghini", "amg", "bentley", "alfa", "mclaren", "typer"};

    /** All of them in both layouts, by night and by day, with a scale, a direction and no value at all. */
    @Test
    public void theDialsOfOtherMakesAreDrawn() throws Exception {
        values(FOUR);
        start(null);
        open(CarPages.GAUGES);
        for (boolean day : new boolean[]{false, true}) {
            light(day);
            for (String style : BRANDS) {
                mStored.edit().putString("gaugeStyle", style).putBoolean("threeGauges", true).commit();
                settle();
                sample();
                assertEquals(speed(R.id.dial_Left), face(R.id.face_Left).value(), 0.1f);
                assertFalse(mWindow.findViewById(R.id.dial_Left).isShown());
                Screens.save("brand-" + style + (day ? "-day" : "-night"), mWindow);
            }
            mStored.edit().putBoolean("threeGauges", false).commit();
            settle();
            Screens.save("brand-two" + (day ? "-day" : "-night"), mWindow);
        }
        mStored.edit().putString("gaugeStyle", "bentley").putBoolean("threeGauges", true).putBoolean("maxValuesActive", true)
                .putBoolean("maxMarksActive", true).putString("selectedClockLeft1", "exlap-Nav_Heading")
                .putString("selectedClockCenter1", "exlap-vehicleSpeed").putString("selectedClockRight1", "exlap-yawRate").commit();
        light(false);
        measured().put("Nav_Heading", 225f);
        measured().put("vehicleSpeed", 280f);
        refresh();
        Screens.save("brand-unusual", mWindow);
    }

    /** Every drawn background behind the gauges, with the dials of the theme and drawn ones. */
    @Test
    public void theDrawnBackgroundsAreBehindTheGauges() throws Exception {
        values(FOUR);
        start(null);
        open(CarPages.GAUGES);
        for (boolean day : new boolean[]{false, true}) {
            for (int i = 0; i < GroundArt.NAMES.size(); i++) {
                String name = GroundArt.NAMES.get(i);
                mStored.edit().putString("selectedBackground", name).putString("gaugeStyle", i % 2 == 0 ? "theme" : BRANDS[i / 2]).commit();
                light(day);
                sample();
                assertTrue(name, mWindow.getBackground() instanceof GroundArt);
                Screens.save(name + (day ? "-day" : "-night"), mWindow);
            }
        }
    }

    /** The stopwatch has the dial of the gauges too, and it changes at once. */
    @Test
    public void theStopwatchHasTheChosenDial() throws Exception {
        start(null);
        open(CarPages.STOPWATCH);
        java.util.List<String> styles = new java.util.ArrayList<>(java.util.Arrays.asList("arc", "segments", "needle", "bar", "digital"));
        styles.addAll(java.util.Arrays.asList(BRANDS));
        for (boolean day : new boolean[]{false, true}) {
            light(day);
            for (String style : styles) {
                mStored.edit().putString("gaugeStyle", style).commit();
                settle();
                assertTrue(style, mWindow.findViewById(R.id.faceStopWatch).isShown());
                assertFalse(style, mWindow.findViewById(R.id.dialMeasStopWatch).isShown());
                assertFalse(style, mWindow.findViewById(R.id.textSeconds).isShown());
                Screens.save("stopwatch-" + style + (day ? "-day" : "-night"), mWindow);
            }
            mStored.edit().putString("gaugeStyle", "theme").commit();
            settle();
            assertFalse(mWindow.findViewById(R.id.faceStopWatch).isShown());
            assertTrue(mWindow.findViewById(R.id.dialMeasStopWatch).isShown());
        }
        mStored.edit().putString("gaugeStyle", "ferrari").commit();
        mWindow.findViewById(R.id.imgbtnSwStart).performClick();
        pass(23000);
        assertEquals("23", ((android.widget.TextView) mWindow.findViewById(R.id.textSeconds)).getText().toString());
        assertEquals(23, face(R.id.faceStopWatch).value(), 0.1f);
        Screens.save("stopwatch-running", mWindow);
    }

    /** Automatic follows Android Auto. The other two do not. */
    @Test
    public void lightAndDarkCanBeFixed() {
        start(null);
        for (boolean day : new boolean[]{false, true}) {
            light(day);
            assertEquals(day, CarLook.isDay(mContext));
            mStored.edit().putString("carLight", "light").commit();
            assertTrue(CarLook.isDay(mContext));
            mStored.edit().putString("carLight", "dark").commit();
            assertFalse(CarLook.isDay(mContext));
            mStored.edit().remove("carLight").commit();
        }
    }

    /** The pictures have a light version as well. */
    @Test
    public void everyPictureBackgroundTurnsLight() throws Exception {
        values(FOUR);
        start(null);
        open(CarPages.GAUGES);
        for (String name : mContext.getResources().getStringArray(R.array.backgrounds)) {
            if (GroundArt.NAMES.contains(name)) {
                continue;
            }
            mStored.edit().putString("selectedBackground", name).commit();
            light(true);
            sample();
            Screens.save("ground-picture-" + name + "-day", mWindow);
        }
    }

    /** Puts what the car sends into the 3D page. */
    private void drive(String key, Object value) throws Exception {
        java.lang.reflect.Method take = Car3dFragment.class.getDeclaredMethod("take", java.util.Map.class);
        take.setAccessible(true);
        take.invoke(car(), java.util.Collections.singletonMap(key, value));
        pass(1000);
    }

    private DriveDial driveDial() {
        android.view.ViewGroup frame = (android.view.ViewGroup) car().requireView();
        for (int i = 0; i < frame.getChildCount(); i++) {
            if (frame.getChildAt(i) instanceof DriveDial) {
                return (DriveDial) frame.getChildAt(i);
            }
        }
        throw new AssertionError("no dial");
    }

    /** The 3D page has the dial that is chosen for the gauges, and only while the car drives. */
    @Test
    public void the3dPageHasTheChosenDial() throws Exception {
        start(null);
        assertEquals(View.INVISIBLE, driveDial().getVisibility());
        page("ready");
        drive("engineSpeed", 2400f);
        drive("vehicleSpeed", 48f);
        drive("currentGear", "Gear3");
        assertEquals("the page has not asked for it", View.INVISIBLE, driveDial().getVisibility());
        drivingIs(true);
        assertEquals(View.VISIBLE, driveDial().getVisibility());
        com.github.anastr.speedviewlib.SpeedView pictures = driveDial().findViewById(R.id.drive_dial);
        GaugeFace drawn = (GaugeFace) ((android.widget.ImageView) driveDial().findViewById(R.id.drive_face)).getDrawable();
        assertEquals(View.VISIBLE, pictures.getVisibility());
        assertEquals(2.4f, pictures.getSpeed(), 0.05f);
        assertEquals(2.4f, drawn.value(), 0.01f);
        java.util.List<String> styles = new java.util.ArrayList<>(java.util.Arrays.asList("theme", "arc", "segments", "needle", "bar", "digital"));
        styles.addAll(java.util.Arrays.asList(BRANDS));
        for (boolean day : new boolean[]{false, true}) {
            light(day);
            for (String style : styles) {
                mStored.edit().putString("gaugeStyle", style).commit();
                settle();
                assertEquals("the gear stays when a setting changes", "3", drawn().label());
                assertEquals(style, style.equals("theme"), driveDial().findViewById(R.id.drive_dial).getVisibility() == View.VISIBLE);
                Screens.save("drive-" + style + (day ? "-day" : "-night"), driveDial());
            }
        }
        assertEquals("a square of 209 on a stage of 480", 209 * 0.8f, driveDial().getWidth() * driveDial().getScaleX(), 0.5f);
        drivingIs(false);
        assertEquals(View.INVISIBLE, driveDial().getVisibility());
        drivingIs(true);
        page("failed", "test");
        assertEquals("not over the message", View.INVISIBLE, driveDial().getVisibility());
    }

    private GaugeFace drawn() {
        return (GaugeFace) ((android.widget.ImageView) driveDial().findViewById(R.id.drive_face)).getDrawable();
    }

    private void drivingIs(boolean on) throws Exception {
        Object bridge = shadow().getJavascriptInterface("Android");
        java.lang.reflect.Method call = bridge.getClass().getMethod("dial", boolean.class);
        call.setAccessible(true);
        call.invoke(bridge, on);
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    @Test
    public void coloursNumbersAndUnusualDataAreDrawn() throws Exception {
        mStored.edit().putString("gaugeStyle", "arc").putString("gaugeColour", "blue").putBoolean("ticksActive", true)
                .putString("selectedClockLeft1", "exlap-Nav_Heading").putString("selectedClockCenter1", "exlap-lateralAcceleration")
                .putString("selectedClockRight1", "exlap-tyrePressures.pressureFrontLeft").commit();
        start(null);
        open(CarPages.GAUGES);
        Screens.save("style-waiting", mWindow);
        assertTrue("nothing sent, nothing shown", Float.isNaN(face(R.id.face_Left).value()));
        measured().put("Nav_Heading", 225f);
        measured().put("lateralAcceleration", -1.2f);
        measured().put("tyrePressures.pressureFrontLeft", 23f);
        refresh();
        assertEquals(2.3f, face(R.id.face_Right).value(), 0.01f);
        for (String style : new String[]{"arc", "segments", "needle", "bar"}) {
            mStored.edit().putString("gaugeStyle", style).commit();
            settle();
            Screens.save("style-unusual-" + style, mWindow);
        }
    }

    @SuppressWarnings("unchecked")
    private java.util.Map<String, Object> measured() throws Exception {
        java.lang.reflect.Field field = DashboardFragment.class.getDeclaredField("mLastMeasurements");
        field.setAccessible(true);
        return (java.util.Map<String, Object>) field.get(manager().findFragmentByTag("dashboard"));
    }

    /** The accelerator depended on the size of the tank, and steering had no gauge of its own. */
    @Test
    public void percentagesSteeringAndUnitsAreRight() throws Exception {
        mStored.edit().putString("gaugeStyle", "arc").putString("selectedClockLeft1", "exlap-acceleratorPosition")
                .putString("selectedClockCenter1", "exlap-wheelAngle").putString("selectedClockRight1", "exlap-tankLevelPrimary")
                .putString("selectedView1_1", "tankLevelPrimary").commit();
        start(null);
        open(CarPages.GAUGES);
        measured().put("acceleratorPosition", 0.34f);
        measured().put("wheelAngle", 80f);
        measured().put("tankLevelPrimary", 0.6f);
        refresh();
        assertEquals(34, speed(R.id.dial_Left), 0.2f);
        assertEquals(-80, speed(R.id.dial_Center), 0.5f);
        assertEquals("litres of a tank of 50", 30, speed(R.id.dial_Right), 0.2f);
        assertEquals("60%", shown(R.id.value_Element1));
        com.github.anastr.speedviewlib.Speedometer steering = mWindow.findViewById(R.id.dial_Center);
        assertEquals(-180, steering.getMinSpeed(), 0);
        assertEquals(180, steering.getMaxSpeed(), 0);
    }

    /** A pointer at the end of the scale would look like a value. */
    @Test
    public void afterTheSweepADrawnGaugeWithoutDataHasNoPointer() throws Exception {
        mStored.edit().putString("gaugeStyle", "needle").putString("selectedClockLeft1", "exlap-lateralAcceleration")
                .putString("selectedClockCenter1", "exlap-batteryVoltage").commit();
        start(null);
        open(CarPages.GAUGES);
        pass(500);
        face(R.id.face_Center).show(12.5f, 0);
        pass(6000);
        assertFalse(face(R.id.face_Left).hasPointer());
        assertTrue(face(R.id.face_Center).hasPointer());
        face(R.id.face_Center).endSweep(0);
        assertEquals(12.5f, face(R.id.face_Center).value(), 0);
        face(R.id.face_Left).show(0.4f, 0);
        assertTrue(face(R.id.face_Left).hasPointer());
    }

    /** Choosing it used to end the page. */
    @Test
    public void theSmallPowerValueFollowsTheUnit() throws Exception {
        mStored.edit().putString("selectedView1_1", "currentOutputPower").putBoolean("selectPowerUnit", false).commit();
        start(null);
        open(CarPages.GAUGES);
        measured().put("currentOutputPower", 80f);
        refresh();
        assertEquals("108.8", shown(R.id.value_Element1));
        assertEquals(mContext.getString(R.string.unit_hp), shown(R.id.icon_Element1));
        mStored.edit().putBoolean("selectPowerUnit", true).commit();
        refresh();
        assertEquals("80.0", shown(R.id.value_Element1));
        assertEquals(mContext.getString(R.string.unit_kw), shown(R.id.icon_Element1));
    }

    @Test
    public void theScaleOfSpeedAndRpmCanBeChosen() {
        mStored.edit().putString("selectedClockLeft1", "exlap-vehicleSpeed").commit();
        start(null);
        open(CarPages.GAUGES);
        com.github.anastr.speedviewlib.Speedometer speed = mWindow.findViewById(R.id.dial_Left);
        com.github.anastr.speedviewlib.Speedometer rpm = mWindow.findViewById(R.id.dial_Right);
        assertEquals(300, speed.getMaxSpeed(), 0);
        assertEquals(9, rpm.getMaxSpeed(), 0);
        mStored.edit().putString("gaugeSpeedMax", "200").putString("gaugeRpmMax", "7").commit();
        settle();
        assertEquals(200, speed.getMaxSpeed(), 0);
        assertEquals(7, rpm.getMaxSpeed(), 0);
        mStored.edit().putString("gaugeSpeedMax", "nonsense").commit();
        settle();
        assertEquals(300, speed.getMaxSpeed(), 0);
    }

    @Test
    public void statsInTwoColumnsShowMoreAndOpenDetails() throws Exception {
        mStored.edit().putBoolean("statsTwoColumns", true).commit();
        start(null);
        open(CarPages.STATS);
        fillStats();
        android.widget.GridView grid = mWindow.findViewById(R.id.gvItems);
        assertTrue(grid.isShown() && !mWindow.findViewById(R.id.lvItems).isShown());
        assertTrue("" + grid.getChildCount(), grid.getChildCount() >= 6);
        Screens.save("page-stats-columns", mWindow);
        mStored.edit().putBoolean("statsTwoColumns", false).commit();
        settle();
        assertTrue(!grid.isShown() && mWindow.findViewById(R.id.lvItems).isShown());
    }

    /** In order of name, and a unit that the car sends is part of its value. */
    @Test
    public void statsAreInOrderAndHaveTheirUnits() throws Exception {
        start(null);
        open(CarPages.STATS);
        java.lang.reflect.Field field = ReadingsViewFragment.class.getDeclaredField("adapter");
        field.setAccessible(true);
        ReadingsViewFragment.HashMapAdapter adapter = (ReadingsViewFragment.HashMapAdapter) field.get(page(CarPages.STATS));
        java.util.Map<String, Object> sent = new java.util.HashMap<>();
        sent.put("vehicleSpeed", 42f);
        sent.put("vehicleSpeed.unit", "kmh");
        sent.put("batteryVoltage", 14.2f);
        sent.put("reverseGear.engaged", false);
        adapter.putAll(sent);
        assertEquals(3, adapter.getCount());
        assertEquals("batteryVoltage", adapter.getKey(0));
        android.widget.ListView list = mWindow.findViewById(R.id.lvItems);
        for (int i = 0; i < 3; i++) {
            View row = adapter.getView(i, null, list);
            String value = ((android.widget.TextView) row.findViewById(R.id.tvValue)).getText().toString();
            String unit = ((android.widget.TextView) row.findViewById(R.id.tvUnit)).getText().toString();
            assertEquals(adapter.getKey(i).equals("batteryVoltage") ? "14.2" : adapter.getKey(i).equals("vehicleSpeed")
                    ? "42kmh" : "No", value + unit);
        }
    }

    @Test
    public void lapsHaveTheirOwnTimeAndTheNewestIsFirst() throws Exception {
        start(null);
        open(CarPages.STOPWATCH);
        assertFalse(mWindow.findViewById(R.id.imgbtnSwSaveLap).isEnabled());
        assertFalse(mWindow.findViewById(R.id.imgbtnSwReset).isEnabled());
        assertTrue(mWindow.findViewById(R.id.textNoLaps).isShown());
        tap(where(R.id.imgbtnSwStart).centerX(), where(R.id.imgbtnSwStart).centerY());
        for (int i = 0; i < 6; i++) {
            pass(3000 + 700 * i);
            tap(where(R.id.imgbtnSwSaveLap).centerX(), where(R.id.imgbtnSwSaveLap).centerY());
        }
        assertFalse(mWindow.findViewById(R.id.textNoLaps).isShown());
        assertEquals(6, laps().getCount());
        assertTrue((Long) laps().getItemAtPosition(0) > (Long) laps().getItemAtPosition(1));
        assertEquals("6", ((android.widget.TextView) laps().getChildAt(0).findViewById(R.id.lapNumber)).getText().toString());
        Screens.save("page-stopwatch-laps", mWindow);
        assertEquals("01:05.250", StopwatchFragment.shortInterval(65_250));
        assertEquals("01:00:00.000", StopwatchFragment.shortInterval(3_600_000));
    }

    @Test
    public void theFirstPageCanBeChosen() {
        assertEquals(CarPages.CAR, CarPages.first(mStored));
        mStored.edit().putString("firstPage", "readings").commit();
        assertEquals(CarPages.STATS, CarPages.first(mStored));
        mStored.edit().putString("firstPage", "gone").commit();
        assertEquals(CarPages.CAR, CarPages.first(mStored));
    }

    @Test
    public void aTapShowsTheGraphOfADrawnGauge() throws Exception {
        mStored.edit().putString("gaugeStyle", "arc").commit();
        start(null);
        open(CarPages.GAUGES);
        for (int i = 0; i < 12; i++) {
            measured().put("engineSpeed", 1500f + 400 * (i % 5));
            measured().put("batteryVoltage", 14.2f);
            measured().put("oilTemperature", 94f);
            refresh();
        }
        android.graphics.RectF dial = drawn(R.id.face_Right);
        tap(dial.centerX(), dial.centerY());
        assertEquals(View.VISIBLE, mWindow.findViewById(R.id.constraintGraphRight).getVisibility());
        Screens.save("gauges-graph", mWindow);
    }

    /** The frame around a graph used to be round, which cut the numbers in its corners. */
    @Test
    public void theScaleOfAGraphIsNotCutOff() throws Exception {
        mStored.edit().putString("selectedClockLeft1", "exlap-vehicleSpeed").putString("selectedClockCenter1", "exlap-oilTemperature")
                .putString("selectedClockRight1", "exlap-lateralAcceleration").commit();
        for (String style : new String[]{"theme", "needle"}) {
            mStored.edit().putString("gaugeStyle", style).commit();
            start(null);
            open(CarPages.GAUGES);
            for (int i = 0; i < 12; i++) {
                measured().put("vehicleSpeed", 100f + 10 * i);
                measured().put("oilTemperature", 94f);
                measured().put("lateralAcceleration", 0.1f * i - 0.5f);
                refresh();
            }
            for (int id : style.equals("theme") ? DIALS : FACES) {
                android.graphics.RectF dial = drawn(id);
                tap(dial.centerX(), dial.centerY());
            }
            for (int id : new int[]{R.id.left_layout, R.id.center_layout, R.id.right_layout}) {
                androidx.cardview.widget.CardView frame = mWindow.findViewById(id);
                assertTrue(frame.isShown());
                assertEquals(0, frame.getRadius(), 0);
            }
            Screens.save("graphs-" + style, mWindow);
            if (style.equals("theme")) {
                mFragments.dispatchDestroy();
            }
        }
    }
}
