package com.mqbcoding.stats;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.graphics.Typeface;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ListView;
import android.widget.SimpleAdapter;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Draws the car layouts with the car themes, the way the Android Auto SDK creates them. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 35, application = android.app.Application.class, qualifiers = "w800dp-h480dp-land-mdpi")
public class CarScreensTest {
    // Android Auto keeps the rest of an 800x480 screen for its own bar.
    private static final int WIDTH = 800;
    private static final int HEIGHT = 384;

    private static FrameLayout car(String theme, int layout) {
        // MainCarActivity starts with GTI and puts the chosen theme on top.
        Context context = new ContextThemeWrapper(RuntimeEnvironment.getApplication(), R.style.AppTheme_VolkswagenGTI);
        context.getTheme().applyStyle(CarLook.themeStyle(theme), true);
        LayoutInflater inflater = LayoutInflater.from(context);
        FrameLayout container = (FrameLayout) inflater.inflate(R.layout.activity_car_main, null);
        inflater.inflate(layout, container, true);
        if (layout == R.layout.fragment_dashboard) {
            container.findViewById(R.id.include_consumption).setVisibility(View.GONE);
        }
        return container;
    }

    private static void place(View view, int width, int height) {
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, width, height);
    }

    private static void font(View view, Typeface font) {
        if (view instanceof TextView) {
            ((TextView) view).setTypeface(font);
        } else if (view instanceof ViewGroup) {
            for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++) {
                font(((ViewGroup) view).getChildAt(i), font);
            }
        }
    }

    @Test
    public void everyThemeDrawsTheControls() {
        for (String theme : RuntimeEnvironment.getApplication().getResources().getStringArray(R.array.Themes)) {
            for (int layout : new int[]{R.layout.fragment_dashboard, R.layout.fragment_stopwatch,
                    R.layout.fragment_readings, R.layout.fragment_credits}) {
                place(car(theme, layout), WIDTH, HEIGHT);
            }
        }
    }

    @Test
    public void buttonsAreLargeAndDoNotOverlapTheName() throws Exception {
        for (int width : new int[]{800, 960, 1280}) {
            FrameLayout view = car("Skoda vRS", R.layout.fragment_dashboard);
            TextView title = view.findViewById(R.id.textTitle);
            title.setText("Performance monitor 1");
            font(view, CarLook.typeface(view.getContext(), "skoda"));
            place(view, width, HEIGHT);
            View left = view.findViewById(R.id.imageButton2);
            View right = view.findViewById(R.id.imageButton3);
            assertEquals(76, left.getHeight());
            assertEquals(76, right.getWidth());
            assertTrue(title.getLeft() >= left.getRight() && title.getRight() <= right.getLeft());
            if (width == WIDTH) {
                Screens.save("car-dashboard", view);
            }
        }
    }

    @Test
    public void stopwatchButtonsFit() throws Exception {
        FrameLayout view = car("Skoda vRS", R.layout.fragment_stopwatch);
        List<String> laps = new ArrayList<>(List.of("1: 00:00:12.481", "2: 00:00:24.977", "3: 00:00:37.302"));
        ((ListView) view.findViewById(R.id.listSwLaps)).setAdapter(new android.widget.ArrayAdapter<>(
                view.getContext(), R.layout.list_lap_item, laps));
        for (int id : new int[]{R.id.textSwTimer2, R.id.textSeconds, R.id.textTimer}) {
            ((TextView) view.findViewById(id)).setTypeface(CarLook.typeface(view.getContext(), "skoda"));
        }
        place(view, WIDTH, HEIGHT);
        View start = view.findViewById(R.id.imgbtnSwStart);
        View lap = view.findViewById(R.id.imgbtnSwSaveLap);
        View reset = view.findViewById(R.id.imgbtnSwReset);
        assertTrue(start.getBottom() <= lap.getTop() && lap.getBottom() <= reset.getTop());
        Screens.save("car-stopwatch", view);
        start.setPressed(true);
        Screens.save("car-stopwatch-pressed", view);
    }

    @Test
    public void readingsAndCreditsFit() throws Exception {
        FrameLayout view = car("Skoda vRS", R.layout.fragment_readings);
        view.findViewById(R.id.lvEmpty).setVisibility(View.VISIBLE);
        view.findViewById(R.id.lvItems).setVisibility(View.GONE);
        place(view, WIDTH, HEIGHT);
        Screens.save("car-readings-empty", view);
        view.findViewById(R.id.lvEmpty).setVisibility(View.GONE);
        ListView list = view.findViewById(R.id.lvItems);
        list.setVisibility(View.VISIBLE);
        list.setAdapter(new SimpleAdapter(view.getContext(), List.of(
                Map.of("n", "Battery voltage", "v", "14.2", "u", "V"),
                Map.of("n", "Coolant temperature", "v", "89", "u", "°C"),
                Map.of("n", "Consumption, secondary fuel (since refuelling)", "v", "6.4", "u", "l/100km"),
                Map.of("n", "Oil temperature", "v", "94", "u", "°C")),
                R.layout.list_readings_item, new String[]{"n", "v", "u"},
                new int[]{R.id.tvName, R.id.tvValue, R.id.tvUnit}));
        place(view, WIDTH, HEIGHT);
        Screens.save("car-readings", view);

        view = car("Skoda vRS", R.layout.fragment_credits);
        place(view, WIDTH, HEIGHT);
        Screens.save("car-credits", view);
        View names = view.findViewById(R.id.textView7);
        assertTrue(((TextView) names).getLayout().getHeight() <= names.getHeight());
    }
}
