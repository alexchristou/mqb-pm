package com.mqbcoding.stats;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceGroup;
import androidx.preference.PreferenceManager;
import androidx.preference.PreferenceScreen;
import androidx.preference.TwoStatePreference;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

/** The car screens read these settings by name, so they must stay what they were in 0.89.0. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, application = android.app.Application.class)
public class SettingsKeptTest {
    private static final class Old {
        String type;
        String defaultValue;
        List<String> values;
    }

    private static final List<String> ADDED = Arrays.asList("threeGauges", "car3dPlate", "car3dCountry", "car3dIndicators",
            "car3dLights", "car3dTyres", "car3dLean", "car3dForce", "car3dMotion", "car3dFlipSteering", "car3dFlipSideways", "car3dFlipForward", "car3dLeft", "car3dMiddle", "car3dRight",
            "carLight", "gaugeColour", "gaugeSpeedMax", "gaugeRpmMax", "firstPage", "statsTwoColumns", "car3dNeon", "car3dNeonColour");

    /** Not used since 0.94.0, which has one dashboard. What is stored stays, for a return to an older version. */
    private static final List<String> RETIRED = Arrays.asList("d2_active", "d3_active", "d4_active", "d5_active",
            "performanceTitle1", "performanceTitle2", "performanceTitle3", "locationSourceData",
            "selectedClockLeft2", "selectedClockCenter2", "selectedClockRight2",
            "selectedClockLeft3", "selectedClockCenter3", "selectedClockRight3",
            "selectedView1_2", "selectedView2_2", "selectedView3_2", "selectedView4_2",
            "selectedView1_3", "selectedView2_3", "selectedView3_3", "selectedView4_3");

    /** Only in 0.93.0, and retired in the same way. */
    private static final List<String> TWO_GAUGES_0_93 = Arrays.asList("performanceTitle6", "selectedClockLeft6",
            "selectedClockRight6", "selectedView1_6", "selectedView2_6", "selectedView3_6", "selectedView4_6");

    private final Map<String, Old> mOld = new TreeMap<>();
    private final Map<String, Preference> mNew = new TreeMap<>();
    private Context mContext;

    @Before
    public void load() throws Exception {
        mContext = RuntimeEnvironment.getApplication();
        mContext.setTheme(R.style.Theme_Settings);
        try (BufferedReader in = new BufferedReader(new InputStreamReader(
                getClass().getResourceAsStream("/settings-0.89.0.tsv"), StandardCharsets.UTF_8))) {
            for (String line; (line = in.readLine()) != null; ) {
                String[] cells = line.split("\t");
                Old old = new Old();
                old.type = cells[1];
                old.defaultValue = cells[2].equals("-") ? null : cells[2];
                old.values = cells[3].equals("-") ? null : Arrays.asList(cells[3].split("\\|"));
                mOld.put(cells[0], old);
            }
        }
        assertEquals(67, mOld.size());
    }

    private void inflateAll() {
        for (SettingsScreen screen : SettingsScreen.values()) {
            PreferenceManager manager = new PreferenceManager(mContext);
            PreferenceScreen root = manager.inflateFromResource(mContext, screen.xml, null);
            collect(root);
        }
    }

    private void collect(PreferenceGroup group) {
        for (int i = 0; i < group.getPreferenceCount(); i++) {
            Preference p = group.getPreference(i);
            if (p instanceof PreferenceGroup) {
                collect((PreferenceGroup) p);
            } else if (p.getKey() != null) {
                assertEquals("shown twice: " + p.getKey(), null, mNew.put(p.getKey(), p));
            }
        }
    }

    private SharedPreferences stored() {
        return PreferenceManager.getDefaultSharedPreferences(mContext);
    }

    private void storeDefaults() {
        for (SettingsScreen screen : SettingsScreen.values()) {
            PreferenceManager.setDefaultValues(mContext, screen.xml, true);
        }
    }

    @Test
    public void everySettingIsStillThereWithTheSameChoices() {
        inflateAll();
        TreeSet<String> names = new TreeSet<>(mNew.keySet());
        names.removeIf(key -> key.startsWith("ui_"));
        assertTrue(names.containsAll(ADDED));
        names.removeAll(ADDED);
        TreeSet<String> expected = new TreeSet<>(mOld.keySet());
        assertTrue(expected.containsAll(RETIRED));
        expected.removeAll(RETIRED);
        // Stored by the one list of dials.
        assertTrue(mNew.get(DialPreference.KEY) instanceof DialPreference);
        assertTrue(expected.remove("selectedTheme"));
        assertEquals(expected, names);
        for (Map.Entry<String, Old> entry : mOld.entrySet()) {
            if (RETIRED.contains(entry.getKey()) || entry.getKey().equals("selectedTheme")) {
                continue;
            }
            Preference now = mNew.get(entry.getKey());
            boolean yesNo = now instanceof TwoStatePreference || now instanceof UnitPreference;
            assertEquals(entry.getKey(), entry.getValue().type.equals("boolean"), yesNo);
            if (entry.getValue().values != null) {
                List<String> values = new ArrayList<>();
                for (CharSequence value : ((ListPreference) now).getEntryValues()) {
                    values.add(value.toString());
                }
                // Only added to since then.
                values.removeAll(GroundArt.NAMES);
                assertEquals(entry.getKey(), entry.getValue().values, values);
            }
        }
    }

    @Test
    public void aFirstStartStoresTheSameDefaults() {
        storeDefaults();
        Map<String, Object> expected = new TreeMap<>();
        for (Map.Entry<String, Old> entry : mOld.entrySet()) {
            Old old = entry.getValue();
            if (old.defaultValue != null) {
                expected.put(entry.getKey(), old.type.equals("boolean")
                        ? (Object) Boolean.valueOf(old.defaultValue) : old.defaultValue);
            }
        }
        Map<String, Object> now = new TreeMap<>(stored().getAll());
        assertEquals(true, now.get("threeGauges"));
        assertEquals("", now.get("car3dPlate"));
        assertEquals("GR", now.get("car3dCountry"));
        now.keySet().removeAll(ADDED);
        expected.keySet().removeAll(RETIRED);
        assertEquals(expected, now);
    }

    @Test
    public void anUpdateLeavesEveryStoredValueAlone() {
        SharedPreferences.Editor edit = stored().edit();
        for (Map.Entry<String, Old> entry : mOld.entrySet()) {
            Old old = entry.getValue();
            if (old.type.equals("boolean")) {
                edit.putBoolean(entry.getKey(), !Boolean.parseBoolean(old.defaultValue));
            } else if (old.type.equals("string")) {
                edit.putString(entry.getKey(), old.values == null ? "77" : old.values.get(old.values.size() - 1));
            }
        }
        for (String key : TWO_GAUGES_0_93) {
            edit.putString(key, "navigation");
        }
        edit.putBoolean("d6_active", true);
        edit.commit();
        Map<String, ?> before = new HashMap<>(stored().getAll());
        storeDefaults();
        inflateAll();
        Map<String, ?> after = new HashMap<>(stored().getAll());
        after.keySet().removeAll(ADDED);
        assertEquals(before, after);
    }

    @Test
    public void everyCarValueHasAHeadingAndEveryFontAFile() throws Exception {
        for (int array : new int[]{R.array.ClockDataElementsValues, R.array.TextDataElementsValues}) {
            for (String value : mContext.getResources().getStringArray(array)) {
                if (!value.equals("test")) {
                    assertNotEquals(value, CarDataGroup.OTHER, CarDataGroup.of(value));
                }
            }
        }
        for (String font : mContext.getResources().getStringArray(R.array.fontValues)) {
            assertNotNull(CarLook.typeface(mContext, font));
        }
        for (String background : mContext.getResources().getStringArray(R.array.backgrounds)) {
            assertTrue(background, GroundArt.NAMES.contains(background) || CarUtils.getDrawableId(mContext, background) != 0);
        }
    }

    @Test
    public void numbersTheCarCannotReadAreRefused() {
        inflateAll();
        NumberPreference tank = (NumberPreference) mNew.get("fueltanksize");
        assertNotNull(tank.validate(""));
        assertNotNull(tank.validate("0"));
        assertNotNull(tank.validate("99999999999"));
        assertEquals(null, tank.validate("55"));
    }
}
