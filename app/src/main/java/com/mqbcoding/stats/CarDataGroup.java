package com.mqbcoding.stats;

import androidx.annotation.DrawableRes;
import androidx.annotation.StringRes;

import java.util.Locale;

/** Headings for the long lists of car data, worked out from the stored value names. */
enum CarDataGroup {
    NONE(0, R.drawable.ui_ic_block),
    ENGINE(R.string.ui_data_engine, R.drawable.ui_ic_dashboards),
    TEMPERATURES(R.string.ui_data_temperatures, R.drawable.ui_ic_temperature),
    DRIVING(R.string.ui_data_driving, R.drawable.ui_ic_car),
    FUEL(R.string.ui_data_fuel, R.drawable.ui_ic_fuel),
    TYRES(R.string.ui_data_tyres, R.drawable.ui_ic_tyre),
    NAVIGATION(R.string.ui_data_navigation, R.drawable.ui_ic_navigation),
    TORQUE(R.string.ui_data_torque, R.drawable.ui_ic_plug),
    OTHER(R.string.ui_data_other, R.drawable.ui_ic_more);

    @StringRes final int title;
    @DrawableRes final int icon;

    CarDataGroup(int title, int icon) {
        this.title = title;
        this.icon = icon;
    }

    static CarDataGroup of(String value) {
        if (value.equals("none")) {
            return NONE;
        }
        if (value.startsWith("torque-")) {
            return TORQUE;
        }
        String name = value.startsWith("exlap-") ? value.substring(6) : value;
        String lower = name.toLowerCase(Locale.ROOT);
        if (lower.startsWith("tyre")) {
            return TYRES;
        }
        if (lower.contains("temperature")) {
            return TEMPERATURES;
        }
        if (lower.contains("consumption") || lower.startsWith("tanklevel") || lower.startsWith("ecohmi")) {
            return FUEL;
        }
        if (lower.contains("acceleration") || lower.contains("yaw") || lower.contains("wheelangle")
                || lower.contains("acceleratorposition") || lower.contains("brakepressure")
                || lower.contains("vehiclespeed")) {
            return DRIVING;
        }
        if (lower.startsWith("nav_") || lower.startsWith("blinking") || lower.startsWith("sound_")
                || lower.startsWith("totaldistance") || lower.startsWith("vehicleidentic")) {
            return NAVIGATION;
        }
        if (lower.contains("airpressure") || lower.contains("batteryvoltage") || lower.contains("enginespeed")
                || lower.contains("powermeter") || lower.contains("torque") || lower.contains("outputpower")
                || lower.contains("gear")) {
            return ENGINE;
        }
        return OTHER;
    }
}
