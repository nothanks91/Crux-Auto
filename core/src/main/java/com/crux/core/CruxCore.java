package com.crux.core;

import android.content.Context;
import android.content.SharedPreferences;

public final class CruxCore {
    private CruxCore() { }

    public static final int MAP_STYLE_CLASSIC = MapStyle.CLASSIC;
    public static final int MAP_STYLE_CLEAN = MapStyle.CLEAN;
    public static final int MAP_STYLE_MIDNIGHT = MapStyle.MIDNIGHT;
    public static final int MAP_STYLE_CONTRAST = MapStyle.CONTRAST;

    private static volatile boolean initialized;

    public static synchronized void init(Context context, boolean isPlayFlavor) {
        Context app = context.getApplicationContext();
        Canal.PLAY = isPlayFlavor;
        Store.init(app);
        SharedPreferences prefs = app.getSharedPreferences("launcher", Context.MODE_PRIVATE);
        if (!prefs.contains("road_limit")) {
            prefs.edit()
                    .putBoolean("road_limit", true)
                    .putBoolean("road_alerts", true)
                    .putBoolean("obd_voice", true)
                    .putBoolean("adas_voice", true)
                    .apply();
        }
        if (!initialized) {
            initialized = true;
            Net.init(app);
            I18n.init(app, prefs);
            LiveMapView.loadFile(app);
        }
    }

    public static void setDarkMode(boolean dark) {
        Main.LIGHT = !dark;
    }

    public static boolean isDarkMode() {
        return !Main.LIGHT;
    }

    public static void setMapStyle(Context context, int style) {
        Main.MAP_STYLE = style & 3;
        if (context != null) {
            SharedPreferences p = context.getSharedPreferences("launcher", Context.MODE_PRIVATE);
            if (Main.LIGHT) p.edit().putInt("map_style_day", Main.MAP_STYLE).apply();
            else p.edit().putInt("map_style_night", Main.MAP_STYLE).apply();
        }
    }

    public static int getMapStyle() {
        return Main.MAP_STYLE & 3;
    }

    public static void setLanguage(Context context, String code) {
        Context app = context.getApplicationContext();
        SharedPreferences p = app.getSharedPreferences("launcher", Context.MODE_PRIVATE);
        p.edit().putString("lang", code).apply();
        I18n.set(app, "auto".equals(code) ? I18n.system() : code);
    }

    public static String getLanguage(Context context) {
        SharedPreferences p = context.getSharedPreferences("launcher", Context.MODE_PRIVATE);
        return I18n.pref(p);
    }

    public static String[] getLanguageCodes() {
        return I18n.CODES;
    }

    public static String[] getLanguageNames() {
        return I18n.NAMES;
    }

    public static String t(String english) {
        return I18n.t(english);
    }

    public static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences("launcher", Context.MODE_PRIVATE);
    }
}
