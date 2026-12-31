package com.mqbcoding.stats;

import androidx.annotation.StringRes;
import androidx.annotation.XmlRes;

/** Every phone settings screen. Together they hold all settings that are in use. */
enum SettingsScreen {
    /** What the car screen shows. */
    CONTENT(R.xml.settings_content, R.id.tab_content, R.string.ui_title_content),
    /** How it looks. */
    STYLE(R.xml.settings_style, R.id.tab_style, R.string.ui_title_style),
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

    /** The preview of the car screen stays above these. */
    boolean hasPreview() {
        return this == CONTENT || this == STYLE;
    }

    /** Opened from the More tab. */
    boolean isInsideMore() {
        return this == UPLOAD || this == ABOUT;
    }
}
