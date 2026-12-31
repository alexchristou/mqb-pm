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

/** The car screens read these settings by name, so 0.90.0 must store exactly what 0.89.0 stored. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, application = android.app.Application.class)
public class SettingsKeptTest {
    private static final class Old {
        String type;
        String defaultValue;
        List<String> values;
    }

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
            } else if (p.getKey() != null && !(p instanceof CarPreviewPreference)) {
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
        assertEquals(mOld.keySet(), names);
        for (Map.Entry<String, Old> entry : mOld.entrySet()) {
            Preference now = mNew.get(entry.getKey());
            boolean yesNo = now instanceof TwoStatePreference || now instanceof UnitPreference;
            assertEquals(entry.getKey(), entry.getValue().type.equals("boolean"), yesNo);
            if (entry.getValue().values != null) {
                List<String> values = new ArrayList<>();
                for (CharSequence value : ((ListPreference) now).getEntryValues()) {
                    values.add(value.toString());
                }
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
        assertEquals(expected, new TreeMap<>(stored().getAll()));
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
        edit.commit();
        Map<String, ?> before = new HashMap<>(stored().getAll());
        storeDefaults();
        inflateAll();
        assertEquals(before, stored().getAll());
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
            assertTrue(background, CarUtils.getDrawableId(mContext, background) != 0);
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
