package com.mqbcoding.stats;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.Manifest;
import android.app.Dialog;
import android.content.SharedPreferences;
import android.os.Looper;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.Fragment;
import androidx.preference.Preference;
import androidx.preference.PreferenceGroup;
import androidx.preference.PreferenceManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.textfield.TextInputLayout;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 35, qualifiers = "w411dp-h891dp-xhdpi")
public class SettingsScreensTest {
    private ActivityController<SettingsActivity> mController;
    private SettingsActivity mActivity;
    private SharedPreferences mStored;

    @Before
    public void prepare() {
        Shadows.shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(
                Manifest.permission.POST_NOTIFICATIONS, "com.google.android.gms.permission.CAR_VENDOR_EXTENSION");
        mStored = PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
    }

    private void open() {
        mController = Robolectric.buildActivity(SettingsActivity.class).setup();
        mActivity = mController.get();
        idle();
    }

    private static void idle() {
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(1));
    }

    private SettingsFragment screen(SettingsScreen screen) {
        return (SettingsFragment) mActivity.getSupportFragmentManager().findFragmentByTag(screen.name());
    }

    private SettingsFragment show(SettingsScreen screen) {
        mActivity.showScreen(screen);
        idle();
        return screen(screen);
    }

    private View window() {
        return mActivity.getWindow().getDecorView();
    }

    private static Dialog openPicker(SettingsFragment screen, String key) {
        Preference preference = screen.findPreference(key);
        assertNotNull(key, preference);
        screen.onDisplayPreferenceDialog(preference);
        screen.getChildFragmentManager().executePendingTransactions();
        idle();
        for (Fragment fragment : screen.getChildFragmentManager().getFragments()) {
            if (fragment instanceof DialogFragment) {
                return ((DialogFragment) fragment).getDialog();
            }
        }
        throw new AssertionError("no dialog for " + key);
    }

    private static View row(Dialog sheet, String label) {
        RecyclerView list = sheet.findViewById(R.id.sheet_list);
        for (int i = 0; i < list.getChildCount(); i++) {
            TextView text = list.getChildAt(i).findViewById(R.id.choice_label);
            if (label.contentEquals(text.getText()) && list.getChildAt(i).hasOnClickListeners()) {
                return list.getChildAt(i);
            }
        }
        throw new AssertionError("not shown: " + label);
    }

    private void picture(String suffix) throws Exception {
        mStored.edit().putString("selectedTheme", "Skoda vRS").putString("selectedFont", "skoda")
                .putString("selectedBackground", "background_incar_skoda").commit();
        open();
        Screens.save("phone-content3-" + suffix, window());
        choose(R.id.unit_false);
        Screens.save("phone-content2-" + suffix, window());
        Dialog data = openPicker(screen(SettingsScreen.CONTENT), "selectedClockLeft1");
        Screens.save("phone-pick-data-" + suffix, window(), data.getWindow().getDecorView());
        data.dismiss();
        SettingsFragment look = show(SettingsScreen.STYLE);
        Screens.save("phone-style-" + suffix, window());
        look.getListView().scrollBy(0, 1450);
        idle();
        Screens.save("phone-style-car3d-" + suffix, window());
        for (String key : new String[]{DialPreference.KEY, "selectedBackground", "selectedFont"}) {
            Dialog sheet = openPicker(look, key);
            Screens.save("phone-pick-" + key + "-" + suffix, window(), sheet.getWindow().getDecorView());
            sheet.dismiss();
            idle();
        }
        Dialog drawn = openPicker(look, "selectedBackground");
        ((RecyclerView) drawn.findViewById(R.id.sheet_list)).scrollToPosition(0);
        idle();
        assertNotNull(((android.widget.ImageView) row(drawn, "Racing green").findViewById(R.id.choice_image)).getDrawable());
        Screens.save("phone-pick-ground-" + suffix, window(), drawn.getWindow().getDecorView());
        drawn.dismiss();
        idle();
        mStored.edit().putBoolean("car3dNeon", true).commit();
        Dialog neon = openPicker(look, "car3dNeonColour");
        Screens.save("phone-neon-" + suffix, window(), neon.getWindow().getDecorView());
        neon.dismiss();
        idle();
        SettingsFragment alerts = show(SettingsScreen.ALERTS);
        Screens.save("phone-alerts-" + suffix, window());
        Dialog number = openPicker(alerts, "oilTempThreshold");
        Screens.save("phone-number-" + suffix, window(), number.getWindow().getDecorView());
        number.dismiss();
        show(SettingsScreen.MORE);
        Screens.save("phone-more-" + suffix, window());
        show(SettingsScreen.UPLOAD);
        Screens.save("phone-upload-" + suffix, window());
        show(SettingsScreen.ABOUT);
        Screens.save("phone-about-" + suffix, window());
    }

    @Test
    public void theNeonColourIsPicked() {
        open();
        SettingsFragment look = show(SettingsScreen.STYLE);
        androidx.appcompat.app.AlertDialog dialog =
                (androidx.appcompat.app.AlertDialog) openPicker(look, "car3dNeonColour");
        ColourField field = dialog.findViewById(R.id.colour_field);
        android.view.MotionEvent touch = android.view.MotionEvent.obtain(0, 0, android.view.MotionEvent.ACTION_DOWN,
                field.getWidth() / 3f, field.getHeight(), 0);
        field.dispatchTouchEvent(touch);
        touch.recycle();
        dialog.getButton(Dialog.BUTTON_NEGATIVE).performClick();
        idle();
        assertEquals(ColourPreference.USUAL, mStored.getInt("car3dNeonColour", 0));
        dialog = (androidx.appcompat.app.AlertDialog) openPicker(look, "car3dNeonColour");
        ((android.view.ViewGroup) ((android.view.ViewGroup) dialog.findViewById(R.id.colour_named)).getChildAt(1))
                .getChildAt(2).performClick();
        dialog.getButton(Dialog.BUTTON_POSITIVE).performClick();
        idle();
        assertEquals(0xFFFF3DB8, mStored.getInt("car3dNeonColour", 0));
        dialog = (androidx.appcompat.app.AlertDialog) openPicker(look, "car3dNeonColour");
        field = dialog.findViewById(R.id.colour_field);
        touch = android.view.MotionEvent.obtain(0, 0, android.view.MotionEvent.ACTION_DOWN,
                field.getWidth() / 3f, field.getHeight(), 0);
        field.dispatchTouchEvent(touch);
        touch.recycle();
        dialog.getButton(Dialog.BUTTON_POSITIVE).performClick();
        idle();
        assertEquals("#00FF00", ColourPreference.text(mStored.getInt("car3dNeonColour", 0)));
    }

    // Android 11 has no wallpaper colours, so these show the app's own palette.
    @Test
    @Config(sdk = 30)
    public void lightPictures() throws Exception {
        picture("light");
    }

    @Test
    @Config(sdk = 30, qualifiers = "+night")
    public void darkPictures() throws Exception {
        picture("dark");
    }

    @Test
    public void backLeavesSubScreensFirst() {
        open();
        show(SettingsScreen.MORE);
        show(SettingsScreen.UPLOAD);
        mActivity.getOnBackPressedDispatcher().onBackPressed();
        assertTrue(screen(SettingsScreen.MORE).isVisible());
        mActivity.getOnBackPressedDispatcher().onBackPressed();
        assertTrue(screen(SettingsScreen.CONTENT).isVisible());
        assertFalse(mActivity.isFinishing());
        mActivity.getOnBackPressedDispatcher().onBackPressed();
        assertTrue(mActivity.isFinishing());
    }

    @Test
    public void tabsKeepTheirPlaceAndSurviveRotation() {
        open();
        BottomNavigationView nav = mActivity.findViewById(R.id.bottom_nav);
        nav.setSelectedItemId(R.id.tab_style);
        idle();
        RecyclerView list = screen(SettingsScreen.STYLE).getListView();
        list.scrollBy(0, 400);
        int offset = list.computeVerticalScrollOffset();
        assertTrue(offset > 0);
        nav.setSelectedItemId(R.id.tab_alerts);
        idle();
        nav.setSelectedItemId(R.id.tab_style);
        idle();
        assertEquals(offset, list.computeVerticalScrollOffset());

        mController.recreate();
        mActivity = mController.get();
        idle();
        assertTrue(screen(SettingsScreen.STYLE).isVisible());
        assertEquals(R.id.tab_style,
                ((BottomNavigationView) mActivity.findViewById(R.id.bottom_nav)).getSelectedItemId());
    }

    @Test
    public void pickingAValueStoresIt() {
        open();
        SettingsFragment first = screen(SettingsScreen.CONTENT);
        Dialog sheet = openPicker(first, "selectedClockLeft1");
        ((TextView) sheet.findViewById(R.id.sheet_search)).setText("gearbox");
        idle();
        row(sheet, "Gearbox temperature").performClick();
        idle();
        assertEquals("exlap-gearboxOilTemperature", mStored.getString("selectedClockLeft1", null));
        assertEquals("Gearbox temperature", first.findPreference("selectedClockLeft1").getSummary().toString());
    }

    @Test
    public void aWrongNumberKeepsTheDialogOpen() {
        open();
        AlertDialog dialog = (AlertDialog) openPicker(show(SettingsScreen.MORE), "fueltanksize");
        TextView text = dialog.findViewById(R.id.dialog_text);
        text.setText("");
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        idle();
        assertTrue(dialog.isShowing());
        assertNotNull(((TextInputLayout) dialog.findViewById(R.id.dialog_box)).getError());
        assertEquals("50", mStored.getString("fueltanksize", null));
        text.setText("055");
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        idle();
        assertFalse(dialog.isShowing());
        assertEquals("55", mStored.getString("fueltanksize", null));
    }

    @Test
    public void theNumberPlateIsStoredAndShown() {
        open();
        SettingsFragment look = show(SettingsScreen.STYLE);
        assertEquals(mActivity.getString(R.string.ui_empty_value), look.findPreference("car3dPlate").getSummary().toString());
        assertEquals("GR", look.findPreference("car3dCountry").getSummary().toString());
        AlertDialog dialog = (AlertDialog) openPicker(look, "car3dPlate");
        ((TextView) dialog.findViewById(R.id.dialog_text)).setText("ABC 1234");
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        idle();
        assertEquals("ABC 1234", mStored.getString("car3dPlate", null));
        assertEquals("ABC 1234", look.findPreference("car3dPlate").getSummary().toString());
    }

    private void choose(int button) {
        screen(SettingsScreen.CONTENT).requireView().findViewById(button).performClick();
        idle();
    }

    @Test
    public void twoGaugesHideTheCentreOneAndKeepItsChoice() {
        mStored.edit().putString("selectedClockCenter1", "exlap-coolantTemperature").commit();
        open();
        SettingsFragment gauges = screen(SettingsScreen.CONTENT);
        assertTrue(gauges.findPreference("selectedClockCenter1").isVisible());
        assertEquals(View.VISIBLE, window().findViewById(R.id.preview_center).getVisibility());
        choose(R.id.unit_false);
        assertEquals(false, mStored.getAll().get("threeGauges"));
        assertFalse(gauges.findPreference("selectedClockCenter1").isVisible());
        View group = window().findViewById(R.id.preview_center).getRootView().findViewById(R.id.unit_group);
        assertTrue("as wide as the preview", group.getWidth() >= window().getWidth() * 0.9);
        assertEquals(View.GONE, window().findViewById(R.id.preview_center).getVisibility());
        assertEquals("First from the top", gauges.findPreference("selectedView1_1").getTitle().toString());
        assertEquals("exlap-coolantTemperature", mStored.getString("selectedClockCenter1", null));
        choose(R.id.unit_true);
        assertTrue(gauges.findPreference("selectedClockCenter1").isVisible());
        assertEquals("Coolant temperature", gauges.findPreference("selectedClockCenter1").getSummary().toString());
    }

    /** Android can bring back a screen that was open before an update. */
    @Test
    public void aScreenFromAnOlderVersionDoesNotCrash() {
        android.os.Bundle old = new android.os.Bundle();
        old.putString("screen", "TWO_GAUGES");
        mActivity = Robolectric.buildActivity(SettingsActivity.class).setup(old).get();
        idle();
        assertTrue(screen(SettingsScreen.CONTENT).isVisible());
    }

    @Test
    public void unitsStoreTheOldTrueOrFalse() {
        open();
        show(SettingsScreen.MORE);
        assertEquals(true, mStored.getAll().get("selectTemperatureUnit"));
        screen(SettingsScreen.MORE).requireView().findViewById(R.id.unit_false).performClick();
        idle();
        assertEquals(false, mStored.getAll().get("selectTemperatureUnit"));
    }

    @Test
    @Config(sdk = 26)
    public void theOldestAndroidStillOpensEveryTab() {
        open();
        for (SettingsScreen screen : SettingsScreen.values()) {
            assertTrue(show(screen).isVisible());
        }
    }

    @Test
    public void previewLabelsKeepWordsWhole() {
        android.widget.TextView view = new android.widget.TextView(RuntimeEnvironment.getApplication());
        view.setLayoutParams(new android.view.ViewGroup.LayoutParams(60, 100));
        CarPreview.keepWordsWhole(view, "Oil temperature");
        org.junit.Assert.assertTrue(view.getPaint().measureText("temperature") <= 60);
    }

    @Test
    @Config(sdk = 30, qualifiers = "+night")
    public void thePreviewStaysAndShowsEveryChange() throws Exception {
        mStored.edit().putString("selectedFont", "skoda").commit();
        open();
        View preview = window().findViewById(R.id.car_preview);
        int[] at = new int[2];
        for (SettingsScreen screen : new SettingsScreen[]{SettingsScreen.CONTENT, SettingsScreen.STYLE}) {
            show(screen);
            ((com.google.android.material.appbar.AppBarLayout) window().findViewById(R.id.app_bar)).setExpanded(false, false);
            screen(screen).getListView().scrollBy(0, 1200);
            idle();
            assertTrue(preview.isShown());
            preview.getLocationInWindow(at);
            assertTrue("on the screen " + at[1], at[1] > 0);
            Screens.save("phone-scrolled-" + screen.name().toLowerCase(java.util.Locale.ROOT), window());
        }
        android.widget.ImageView dial = window().findViewById(R.id.preview_left_dial);
        mStored.edit().putString("gaugeStyle", "ferrari").putString("selectedBackground", "ground_red").commit();
        idle();
        assertTrue(dial.getDrawable() instanceof GaugeFace);
        assertTrue(((android.widget.ImageView) window().findViewById(R.id.preview_background)).getDrawable() instanceof GroundArt);
        Screens.save("phone-style-ferrari", window());
        window().findViewById(R.id.preview_left).performClick();
        SettingsFragment style = screen(SettingsScreen.STYLE);
        style.getChildFragmentManager().executePendingTransactions();
        assertNotNull(style.getChildFragmentManager().findFragmentByTag(ChoiceSheet.TAG));
        for (SettingsScreen screen : new SettingsScreen[]{SettingsScreen.ALERTS, SettingsScreen.MORE}) {
            show(screen);
            assertFalse(preview.isShown());
        }
    }

    @Test
    @Config(sdk = 30, qualifiers = "w891dp-h411dp-land-xhdpi")
    public void onItsSideTheListHasRoom() throws Exception {
        open();
        Screens.save("phone-content-land", window());
        ((com.google.android.material.appbar.AppBarLayout) window().findViewById(R.id.app_bar)).setExpanded(false, false);
        idle();
        assertTrue(screen(SettingsScreen.CONTENT).requireView().getGlobalVisibleRect(new android.graphics.Rect()));
        Screens.save("phone-content-land-scrolled", window());
    }

    @Test
    @Config(sdk = 30, qualifiers = "+night")
    public void aGaugeStyleIsChosenFromPictures() throws Exception {
        mStored.edit().putString("selectedTheme", "Skoda vRS").putString("selectedFont", "skoda")
                .putString("selectedBackground", "background_incar_skoda").commit();
        open();
        SettingsFragment gauges = show(SettingsScreen.STYLE);
        assertFalse(gauges.findPreference("gaugeColour").isVisible());
        assertTrue(gauges.findPreference("highVisActive").isVisible());
        assertEquals("Skoda vRS", gauges.findPreference(DialPreference.KEY).getSummary().toString());
        Dialog sheet = openPicker(gauges, DialPreference.KEY);
        Screens.save("phone-pick-dial-classic", window(), sheet.getWindow().getDecorView());
        ((RecyclerView) sheet.findViewById(R.id.sheet_list)).scrollToPosition(0);
        idle();
        Screens.save("phone-pick-dial", window(), sheet.getWindow().getDecorView());
        row(sheet, "McLaren").performClick();
        idle();
        assertEquals("mclaren", mStored.getString("gaugeStyle", null));
        assertEquals("McLaren", gauges.findPreference(DialPreference.KEY).getSummary().toString());
        assertFalse("has its own colours", gauges.findPreference("gaugeColour").isVisible());
        assertFalse("only for picture dials", gauges.findPreference("highVisActive").isVisible());
        ((DialPreference) gauges.findPreference(DialPreference.KEY)).setValue("theme:Audi TT");
        idle();
        assertEquals("theme", mStored.getString("gaugeStyle", null));
        assertEquals("Audi TT", mStored.getString("selectedTheme", null));
        assertEquals("Audi TT", gauges.findPreference(DialPreference.KEY).getSummary().toString());
        sheet = openPicker(gauges, DialPreference.KEY);
        ((RecyclerView) sheet.findViewById(R.id.sheet_list)).scrollToPosition(0);
        idle();
        row(sheet, "Segments").performClick();
        idle();
        assertEquals("segments", mStored.getString("gaugeStyle", null));
        assertTrue(gauges.findPreference("gaugeColour").isVisible());
        assertEquals("Automatic", gauges.findPreference("gaugeColour").getSummary().toString());
        mStored.edit().putString("carLight", "light").commit();
        idle();
        Screens.save("phone-style-always-light", window());
        mStored.edit().remove("carLight").commit();
        idle();
        Screens.save("phone-style-segments", window());
        // The group ends with "Light and dark", also after rows have come and gone.
        RecyclerView rows = gauges.getListView();
        androidx.preference.PreferenceGroup.PreferencePositionCallback at =
                (androidx.preference.PreferenceGroup.PreferencePositionCallback) rows.getAdapter();
        for (String key : new String[]{DialPreference.KEY, "gaugeColour", "selectedFont", "carLight"}) {
            Object shape = rows.findViewHolderForAdapterPosition(at.getPreferenceAdapterPosition(gauges.findPreference(key)))
                    .itemView.getTag(R.id.row_shape_kind);
            assertEquals(key, key.equals(DialPreference.KEY) ? 5 : key.equals("carLight") ? 6 : 4, shape);
        }
        gauges.getListView().scrollBy(0, 1000);
        idle();
        Screens.save("phone-style-options", window());
        gauges.getListView().scrollBy(0, -5000);
        idle();
        SettingsFragment content = show(SettingsScreen.CONTENT);
        List<String> three = choices(content.getPreferenceScreen());
        List<String> look = choices(gauges.getPreferenceScreen());
        choose(R.id.unit_false);
        List<String> two = choices(content.getPreferenceScreen());
        assertEquals(look, choices(gauges.getPreferenceScreen()));
        assertEquals("segments", mStored.getString("gaugeStyle", null));
        // Two gauges have no centre one. Everything else is the same choice for both.
        assertTrue(three.removeIf(choice -> choice.startsWith("selectedClockCenter1")));
        assertEquals(three, two);
    }

    /** The settings that can be seen, with the possible values and whether they can be used. */
    private static List<String> choices(PreferenceGroup group) {
        List<String> choices = new ArrayList<>();
        for (int i = 0; i < group.getPreferenceCount(); i++) {
            Preference preference = group.getPreference(i);
            if (preference instanceof PreferenceGroup) {
                choices.addAll(choices((PreferenceGroup) preference));
            } else if (preference.isVisible()) {
                choices.add(preference.getKey() + " " + preference.isEnabled()
                        + (preference instanceof ChoicePreference ? Arrays.toString(((ChoicePreference) preference).getEntryValues()) : ""));
            }
        }
        return choices;
    }
}
