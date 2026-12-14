package com.crux.core;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class FaithBridge {
    private FaithBridge() { }

    public static final class FaithRow {
        public final String label;
        public final String note;
        public final String time;
        public final boolean active;

        FaithRow(String label, String note, String time, boolean active) {
            this.label = label;
            this.note = note;
            this.time = time;
            this.active = active;
        }
    }

    public static final class StationInfo {
        public final String name;
        public final String subtitle;
        public final String url;

        public StationInfo(String name, String subtitle, String url) {
            this.name = name;
            this.subtitle = subtitle;
            this.url = url;
        }
    }

    public static final class FaithSnapshot {
        public final String mode;
        public final String modeDisplayName;
        public final String badge;
        public final String nextTitle;
        public final String countdown;
        public final String calendarLine;
        public final boolean hasCompass;
        public final String compassTitle;
        public final String compassTargetName;
        public final double compassDeg;
        public final double compassDistKm;
        public final String worshipCategory;
        public final String worshipLabel;
        public final String prayerTitle;
        public final String prayerScript;
        public final String prayerTranslit;
        public final String prayerTranslation;
        public final String footerNote;
        public final List<FaithRow> rows;

        FaithSnapshot(String mode, String modeDisplayName, String badge, String nextTitle,
                      String countdown, String calendarLine, boolean hasCompass, String compassTitle,
                      String compassTargetName, double compassDeg, double compassDistKm,
                      String worshipCategory, String worshipLabel, String prayerTitle,
                      String prayerScript, String prayerTranslit, String prayerTranslation,
                      String footerNote, List<FaithRow> rows) {
            this.mode = mode;
            this.modeDisplayName = modeDisplayName;
            this.badge = badge;
            this.nextTitle = nextTitle;
            this.countdown = countdown;
            this.calendarLine = calendarLine;
            this.hasCompass = hasCompass;
            this.compassTitle = compassTitle;
            this.compassTargetName = compassTargetName;
            this.compassDeg = compassDeg;
            this.compassDistKm = compassDistKm;
            this.worshipCategory = worshipCategory;
            this.worshipLabel = worshipLabel;
            this.prayerTitle = prayerTitle;
            this.prayerScript = prayerScript;
            this.prayerTranslit = prayerTranslit;
            this.prayerTranslation = prayerTranslation;
            this.footerNote = footerNote;
            this.rows = rows;
        }
    }

    public static String[] getModeKeys() {
        return Faith.MODE_KEYS;
    }

    public static String[] getModeNames() {
        String[] out = new String[Faith.MODE_NAMES.length];
        for (int i = 0; i < out.length; i++) out[i] = I18n.t(Faith.MODE_NAMES[i]);
        return out;
    }

    public static String getMode(Context context) {
        return Faith.mode(CruxCore.prefs(context));
    }

    public static void setMode(Context context, String modeKey) {
        SharedPreferences p = CruxCore.prefs(context);
        p.edit().putString("companion_mode", modeKey)
                .putBoolean("islamic_on", Faith.ISLAM.equals(modeKey))
                .apply();
    }

    public static FaithSnapshot getSnapshot(Context context, double lat, double lon) {
        Context app = context.getApplicationContext();
        SharedPreferences p = CruxCore.prefs(app);
        Faith.Snapshot s = Faith.snapshot(app, p, lat, lon);
        if (s == null) {
            return new FaithSnapshot(
                    Faith.OFF, Faith.modeDisplayName(Faith.OFF), "", "", "--:--:--", "",
                    false, "", "", 0, 0, "", "", "", "", "", "", "",
                    Collections.<FaithRow>emptyList()
            );
        }
        List<FaithRow> rows = new ArrayList<FaithRow>(s.rows.size());
        for (Faith.Row r : s.rows) {
            rows.add(new FaithRow(r.label, r.note != null ? r.note : "", r.time, r.active));
        }
        return new FaithSnapshot(
                s.mode,
                Faith.modeDisplayName(s.mode),
                s.badge != null ? s.badge : "",
                s.nextTitle != null ? s.nextTitle : "",
                s.countdown != null ? s.countdown : "--:--:--",
                s.calendarLine != null ? s.calendarLine : "",
                s.hasCompass,
                s.compassTitle != null ? I18n.t(s.compassTitle) : "",
                s.compassTargetName != null ? I18n.t(s.compassTargetName) : "",
                s.compassDeg,
                s.compassDistKm,
                s.worshipCat != null ? s.worshipCat : "masjid",
                s.worshipLabel != null ? I18n.t(s.worshipLabel) : I18n.t("Nearest Place of Worship"),
                s.prayerTitle != null ? I18n.t(s.prayerTitle) : "",
                s.prayerScript != null ? s.prayerScript : "",
                s.prayerTranslit != null ? s.prayerTranslit : "",
                s.prayerTranslation != null ? s.prayerTranslation : "",
                s.footerNote != null ? s.footerNote : "",
                rows
        );
    }

    public static List<StationInfo> getStations(String modeKey) {
        String effective = (modeKey == null || Faith.OFF.equals(modeKey)) ? Faith.ISLAM : modeKey;
        FaithRadio.Station[] raw = FaithRadio.stationsFor(effective);
        List<StationInfo> out = new ArrayList<StationInfo>(raw.length);
        for (FaithRadio.Station st : raw) {
            out.add(new StationInfo(st.name, st.subtitle, st.url));
        }
        return out;
    }

    public static String getRadioTitle(String modeKey) {
        return I18n.t(FaithRadio.radioTitle(modeKey));
    }

    /** Returns seconds until the next prayer if Islam mode is active and coordinates are valid, or -1. */
    public static int secondsUntilNextPrayer(Context context, double lat, double lon) {
        if (Double.isNaN(lat) || Double.isNaN(lon)) return -1;
        SharedPreferences p = CruxCore.prefs(context);
        if (!Faith.ISLAM.equals(Faith.mode(p))) return -1;
        java.util.Calendar now = java.util.Calendar.getInstance();
        Prayer.HijriDate hd = Prayer.hijriDate(now, p.getInt("hijri_adj", 0));
        Prayer.DayTimes dt = Prayer.today(p, lat, lon);
        Prayer.NextInfo ni = Prayer.nextPrayer(dt, now, hd);
        return ni != null ? (int) ni.remSec : -1;
    }
}
