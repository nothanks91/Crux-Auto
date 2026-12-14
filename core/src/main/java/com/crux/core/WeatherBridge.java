package com.crux.core;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

public final class WeatherBridge {
    private WeatherBridge() { }

    public static final class HourForecast {
        public final int hour;
        public final double temp;
        public final int code;
        public final int rainPct;
        public final String description;

        HourForecast(int hour, double temp, int code, int rainPct, String description) {
            this.hour = hour;
            this.temp = temp;
            this.code = code;
            this.rainPct = rainPct;
            this.description = description;
        }
    }

    public static final class DayForecast {
        public final String date;
        public final double hi;
        public final double lo;
        public final int code;
        public final int rainPct;
        public final String description;

        DayForecast(String date, double hi, double lo, int code, int rainPct, String description) {
            this.date = date;
            this.hi = hi;
            this.lo = lo;
            this.code = code;
            this.rainPct = rainPct;
            this.description = description;
        }
    }

    public static final class WeatherSnapshot {
        public final double temp;
        public final double feelsLike;
        public final double wind;
        public final int humidity;
        public final int code;
        public final boolean day;
        public final String city;
        public final String unit;
        public final String windUnit;
        public final String description;
        public final List<HourForecast> hours;
        public final List<DayForecast> days;

        WeatherSnapshot(Weather.Now n) {
            this.temp = n.temp;
            this.feelsLike = n.feels;
            this.wind = n.wind;
            this.humidity = n.humidity;
            this.code = n.code;
            this.day = n.day;
            this.city = n.city != null ? n.city : "";
            this.unit = n.unit;
            this.windUnit = n.windUnit;
            this.description = I18n.t(Weather.describe(n.code));
            this.hours = new ArrayList<HourForecast>(n.hours.size());
            for (Weather.Hour h : n.hours) {
                this.hours.add(new HourForecast(h.hour, h.temp, h.code, h.rain, I18n.t(Weather.describe(h.code))));
            }
            this.days = new ArrayList<DayForecast>(n.days.size());
            for (Weather.Day d : n.days) {
                this.days.add(new DayForecast(d.date, d.hi, d.lo, d.code, d.rain, I18n.t(Weather.describe(d.code))));
            }
        }
    }

    public static final class RouteWeatherPoint {
        public final int progressPct;
        public final String label;
        public final double temp;
        public final String unit;
        public final int code;
        public final String description;
        public final boolean severe;

        RouteWeatherPoint(int progressPct, String label, double temp, String unit, int code, String description, boolean severe) {
            this.progressPct = progressPct;
            this.label = label;
            this.temp = temp;
            this.unit = unit;
            this.code = code;
            this.description = description;
            this.severe = severe;
        }
    }

    public interface WeatherCallback {
        void onResult(WeatherSnapshot snapshot, String error);
    }

    public interface RouteWeatherCallback {
        void onResult(List<RouteWeatherPoint> points);
    }

    public static void fetchCurrent(Context context, double lat, double lon, final WeatherCallback cb) {
        final Handler ui = new Handler(Looper.getMainLooper());
        Weather.fetch(context.getApplicationContext(), lat, lon, new Weather.Listener() {
            @Override public void onWeather(final Weather.Now n, final String error) {
                ui.post(new Runnable() {
                    @Override public void run() {
                        if (cb != null) cb.onResult(n != null ? new WeatherSnapshot(n) : null, error);
                    }
                });
            }
        });
    }

    public static void fetchRouteWeather(Context context, double[] sampleLatLon, final RouteWeatherCallback cb) {
        if (cb == null) return;
        if (sampleLatLon == null || sampleLatLon.length < 2) {
            cb.onResult(new ArrayList<RouteWeatherPoint>());
            return;
        }
        final int count = Math.min(3, sampleLatLon.length / 2);
        final RouteWeatherPoint[] results = new RouteWeatherPoint[count];
        final AtomicInteger remaining = new AtomicInteger(count);
        final Handler ui = new Handler(Looper.getMainLooper());
        final Context app = context.getApplicationContext();
        for (int i = 0; i < count; i++) {
            final int idx = i;
            final int pct = (int) Math.round(((i + 1.0) / count) * 100.0);
            double lat = sampleLatLon[i * 2];
            double lon = sampleLatLon[i * 2 + 1];
            Weather.fetch(app, lat, lon, new Weather.Listener() {
                @Override public void onWeather(Weather.Now n, String error) {
                    if (n != null) {
                        boolean severe = n.code >= 61 || n.code == 45 || n.code == 48;
                        String lbl = (n.city != null && !n.city.isEmpty()) ? n.city : (pct + "%");
                        results[idx] = new RouteWeatherPoint(pct, lbl, n.temp, n.unit, n.code,
                                I18n.t(Weather.describe(n.code)), severe);
                    }
                    if (remaining.decrementAndGet() == 0) {
                        final List<RouteWeatherPoint> list = new ArrayList<RouteWeatherPoint>(count);
                        for (RouteWeatherPoint p : results) if (p != null) list.add(p);
                        ui.post(new Runnable() {
                            @Override public void run() { cb.onResult(list); }
                        });
                    }
                }
            });
        }
    }
}
