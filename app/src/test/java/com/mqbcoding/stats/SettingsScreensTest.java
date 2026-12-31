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
        Screens.save("phone-gauges3-" + suffix, window());
        choose(R.id.unit_false);
        Screens.save("phone-gauges2-" + suffix, window());
        Dialog data = openPicker(screen(SettingsScreen.GAUGES), "selectedClockLeft1");
        Screens.save("phone-pick-data-" + suffix, window(), data.getWindow().getDecorView());
        data.dismiss();
        SettingsFragment look = show(SettingsScreen.APPEARANCE);
        Screens.save("phone-appearance-" + suffix, window());
        look.getListView().scrollBy(0, 1450);
        idle();
        Screens.save("phone-appearance-car3d-" + suffix, window());
        for (String key : new String[]{"selectedTheme", "selectedBackground", "selectedFont"}) {
            Dialog sheet = openPicker(look, key);
            Screens.save("phone-pick-" + key + "-" + suffix, window(), sheet.getWindow().getDecorView());
            sheet.dismiss();
            idle();
        }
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
        assertTrue(screen(SettingsScreen.GAUGES).isVisible());
        assertFalse(mActivity.isFinishing());
        mActivity.getOnBackPressedDispatcher().onBackPressed();
        assertTrue(mActivity.isFinishing());
    }

    @Test
    public void tabsKeepTheirPlaceAndSurviveRotation() {
        open();
        BottomNavigationView nav = mActivity.findViewById(R.id.bottom_nav);
        nav.setSelectedItemId(R.id.tab_appearance);
        idle();
        RecyclerView list = screen(SettingsScreen.APPEARANCE).getListView();
        list.scrollBy(0, 400);
        int offset = list.computeVerticalScrollOffset();
        assertTrue(offset > 0);
        nav.setSelectedItemId(R.id.tab_alerts);
        idle();
        nav.setSelectedItemId(R.id.tab_appearance);
        idle();
        assertEquals(offset, list.computeVerticalScrollOffset());

        mController.recreate();
        mActivity = mController.get();
        idle();
        assertTrue(screen(SettingsScreen.APPEARANCE).isVisible());
        assertEquals(R.id.tab_appearance,
                ((BottomNavigationView) mActivity.findViewById(R.id.bottom_nav)).getSelectedItemId());
    }

    @Test
    public void pickingAValueStoresIt() {
        open();
        SettingsFragment first = screen(SettingsScreen.GAUGES);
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
        SettingsFragment look = show(SettingsScreen.APPEARANCE);
        assertEquals("", look.findPreference("car3dPlate").getSummary().toString());
        assertEquals("GR", look.findPreference("car3dCountry").getSummary().toString());
        AlertDialog dialog = (AlertDialog) openPicker(look, "car3dPlate");
        ((TextView) dialog.findViewById(R.id.dialog_text)).setText("ABC 1234");
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        idle();
        assertEquals("ABC 1234", mStored.getString("car3dPlate", null));
        assertEquals("ABC 1234", look.findPreference("car3dPlate").getSummary().toString());
    }

    private void choose(int button) {
        screen(SettingsScreen.GAUGES).requireView().findViewById(button).performClick();
        idle();
    }

    @Test
    public void twoGaugesHideTheCentreOneAndKeepItsChoice() {
        mStored.edit().putString("selectedClockCenter1", "exlap-coolantTemperature").commit();
        open();
        SettingsFragment gauges = screen(SettingsScreen.GAUGES);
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
        assertTrue(screen(SettingsScreen.GAUGES).isVisible());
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
        CarPreviewPreference.keepWordsWhole(view, "Oil temperature");
        org.junit.Assert.assertTrue(view.getPaint().measureText("temperature") <= 60);
    }

    @Test
    @Config(sdk = 30, qualifiers = "+night")
    public void aGaugeStyleIsChosenFromPictures() throws Exception {
        mStored.edit().putString("selectedTheme", "Skoda vRS").putString("selectedFont", "skoda")
                .putString("selectedBackground", "background_incar_skoda").commit();
        open();
        SettingsFragment gauges = screen(SettingsScreen.GAUGES);
        assertFalse(gauges.findPreference("gaugeColour").isEnabled());
        assertEquals("Theme dial", gauges.findPreference("gaugeStyle").getSummary().toString());
        Dialog sheet = openPicker(gauges, "gaugeStyle");
        Screens.save("phone-pick-gaugeStyle", window(), sheet.getWindow().getDecorView());
        row(sheet, "Segments").performClick();
        idle();
        assertEquals("segments", mStored.getString("gaugeStyle", null));
        assertTrue(gauges.findPreference("gaugeColour").isEnabled());
        assertEquals("From the theme", gauges.findPreference("gaugeColour").getSummary().toString());
        Screens.save("phone-gauges-segments", window());
        gauges.getListView().scrollBy(0, 1000);
        idle();
        Screens.save("phone-gauges-style-options", window());
        gauges.getListView().scrollBy(0, -5000);
        idle();
        List<String> three = choices(gauges.getPreferenceScreen());
        choose(R.id.unit_false);
        List<String> two = choices(gauges.getPreferenceScreen());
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
