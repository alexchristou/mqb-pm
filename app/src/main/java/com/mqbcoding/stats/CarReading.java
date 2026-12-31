package com.mqbcoding.stats;

import android.content.Context;

import com.github.martoreto.aauto.vex.FieldSchema;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Names, numbers and units of the car's own values, the same in the list and in the details. */
final class CarReading {
    static final String UNIT = ".unit";

    private CarReading() {
    }

    static Map<String, String> names(Context context) {
        String[] keys = context.getResources().getStringArray(R.array.TextDataElementsValues);
        String[] entries = context.getResources().getStringArray(R.array.TextDataElementsEntries);
        Map<String, String> names = new HashMap<>();
        for (int i = 0; i < keys.length; i++) {
            names.put(keys[i], entries[i].trim());
        }
        return names;
    }

    /** At most two decimals, and none that are zero. */
    static String text(Context context, Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof Boolean) {
            return context.getString((Boolean) value ? R.string.car_yes : R.string.car_no);
        }
        if (!(value instanceof Float) && !(value instanceof Double)) {
            return value.toString();
        }
        double number = ((Number) value).doubleValue();
        if (Double.isNaN(number) || Double.isInfinite(number)) {
            return "-";
        }
        String text = String.format(Locale.US, "%.2f", number).replaceFirst("\\.?0+$", "");
        return text.equals("-0") ? "0" : text;
    }

    /** What the car says about the unit: with the value itself, or else in its list of values. */
    static String unit(Object sent, FieldSchema field) {
        if (sent != null && !sent.toString().isEmpty()) {
            return sent.toString();
        }
        return field == null || field.getUnit() == null ? "" : field.getUnit();
    }
}
