package com.mqbcoding.stats;

import androidx.annotation.StringRes;
import androidx.annotation.XmlRes;

/** Every phone settings screen. Together they hold all stored settings. */
enum SettingsScreen {
    DASHBOARD_1(R.xml.settings_dashboard_1, R.id.tab_dashboards, R.string.ui_tab_dashboards),
    DASHBOARD_2(R.xml.settings_dashboard_2, R.id.tab_dashboards, R.string.ui_tab_dashboards),
    DASHBOARD_3(R.xml.settings_dashboard_3, R.id.tab_dashboards, R.string.ui_tab_dashboards),
    DASHBOARD_4(R.xml.settings_dashboard_4, R.id.tab_dashboards, R.string.ui_tab_dashboards),
    DASHBOARD_5(R.xml.settings_dashboard_5, R.id.tab_dashboards, R.string.ui_tab_dashboards),
    APPEARANCE(R.xml.settings_appearance, R.id.tab_appearance, R.string.pref_appearance),
    ALERTS(R.xml.settings_alerts, R.id.tab_alerts, R.string.ui_tab_alerts),
    MORE(R.xml.settings_more, R.id.tab_more, R.string.ui_tab_more),
    UPLOAD(R.xml.settings_upload, R.id.tab_more, R.string.ui_advanced_upload);

    @XmlRes final int xml;
    final int tab;
    @StringRes final int title;

    SettingsScreen(int xml, int tab, int title) {
        this.xml = xml;
        this.tab = tab;
        this.title = title;
    }

    boolean isDashboard() {
        return tab == R.id.tab_dashboards;
    }
}
