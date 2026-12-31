package com.mqbcoding.stats;

import androidx.annotation.StringRes;
import androidx.annotation.XmlRes;

/** Every phone settings screen. Together they hold all settings that are in use. */
enum SettingsScreen {
    GAUGES(R.xml.settings_gauges, R.id.tab_gauges, R.string.ui_tab_gauges),
    APPEARANCE(R.xml.settings_appearance, R.id.tab_appearance, R.string.pref_appearance),
    ALERTS(R.xml.settings_alerts, R.id.tab_alerts, R.string.ui_tab_alerts),
    MORE(R.xml.settings_more, R.id.tab_more, R.string.ui_tab_more),
    UPLOAD(R.xml.settings_upload, R.id.tab_more, R.string.ui_advanced_upload),
    ABOUT(R.xml.settings_about, R.id.tab_more, R.string.ui_about);

    @XmlRes final int xml;
    final int tab;
    @StringRes final int title;

    SettingsScreen(int xml, int tab, int title) {
        this.xml = xml;
        this.tab = tab;
        this.title = title;
    }

    /** Opened from the More tab. */
    boolean isInsideMore() {
        return this == UPLOAD || this == ABOUT;
    }
}
