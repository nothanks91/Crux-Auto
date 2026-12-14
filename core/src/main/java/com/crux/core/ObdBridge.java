package com.crux.core;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

public final class ObdBridge {
    private ObdBridge() { }

    public static final int STATUS_OFF = Obd.OFF;
    public static final int STATUS_CONNECTING = Obd.CONNECTING;
    public static final int STATUS_LIVE = Obd.LIVE;
    public static final int STATUS_WAITING = Obd.WAITING;
    public static final int STATUS_ERROR = Obd.ERROR;

    public static final int LEVEL_OK = Obd.OK;
    public static final int LEVEL_WARN = Obd.WARN;
    public static final int LEVEL_CRIT = Obd.CRIT;

    public static final class AlertItem {
        public final String key;
        public final String title;
        public final String advice;
        public final String code;
        public final boolean pending;
        public final int level;

        AlertItem(String key, String title, String advice, String code, boolean pending, int level) {
            this.key = key;
            this.title = title;
            this.advice = advice;
            this.code = code;
            this.pending = pending;
            this.level = level;
        }
    }

    public static final class Snapshot {
        public final int status;
        public final String statusText;
        public final String address;
        public final String adapterInfo;
        public final String vin;
        public final float coolantC;
        public final float voltageV;
        public final float rpm;
        public final float speedKmh;
        public final float loadPct;
        public final float throttlePct;
        public final float intakeC;
        public final float stftPct;
        public final float ltftPct;
        public final float consumptionL100;
        public final float fuelLevelPct;
        public final boolean milOn;
        public final List<String> storedDtcs;
        public final List<String> pendingDtcs;
        public final List<AlertItem> alerts;

        Snapshot(int status, String statusText, String address, String adapterInfo, String vin,
                 float coolantC, float voltageV, float rpm, float speedKmh, float loadPct,
                 float throttlePct, float intakeC, float stftPct, float ltftPct,
                 float consumptionL100, float fuelLevelPct, boolean milOn,
                 List<String> storedDtcs, List<String> pendingDtcs, List<AlertItem> alerts) {
            this.status = status;
            this.statusText = statusText;
            this.address = address;
            this.adapterInfo = adapterInfo;
            this.vin = vin;
            this.coolantC = coolantC;
            this.voltageV = voltageV;
            this.rpm = rpm;
            this.speedKmh = speedKmh;
            this.loadPct = loadPct;
            this.throttlePct = throttlePct;
            this.intakeC = intakeC;
            this.stftPct = stftPct;
            this.ltftPct = ltftPct;
            this.consumptionL100 = consumptionL100;
            this.fuelLevelPct = fuelLevelPct;
            this.milOn = milOn;
            this.storedDtcs = storedDtcs;
            this.pendingDtcs = pendingDtcs;
            this.alerts = alerts;
        }
    }

    public static final class DtcDetail {
        public final String code;
        public final String title;
        public final String advice;
        public final String system;
        public final int severity;
        public final String aiText;

        DtcDetail(String code, String title, String advice, String system, int severity, String aiText) {
            this.code = code;
            this.title = title;
            this.advice = advice;
            this.system = system;
            this.severity = severity;
            this.aiText = aiText;
        }
    }

    public static final class PairedDevice {
        public final String name;
        public final String address;

        PairedDevice(String name, String address) {
            this.name = name;
            this.address = address;
        }
    }

    public interface Listener {
        void onSnapshot(Snapshot snapshot);
    }

    public interface AiCallback {
        void onResult(String text, String error);
    }

    private static volatile String activeAddr = "";
    private static final List<Listener> listeners = new ArrayList<Listener>();
    private static final Obd.Listener internalListener = new Obd.Listener() {
        @Override public void onObd() {
            Snapshot snap = snapshot();
            List<Listener> copy;
            synchronized (listeners) {
                copy = new ArrayList<Listener>(listeners);
            }
            for (Listener l : copy) {
                try { l.onSnapshot(snap); } catch (Throwable ignored) { }
            }
        }
    };

    static {
        Obd.addListener(internalListener);
    }

    public static void addListener(Listener l) {
        synchronized (listeners) {
            if (!listeners.contains(l)) listeners.add(l);
        }
    }

    public static void removeListener(Listener l) {
        synchronized (listeners) {
            listeners.remove(l);
        }
    }

    public static void start(Context context, String address) {
        Context app = context.getApplicationContext();
        SharedPreferences p = Obd.prefs(app);
        if (address != null && !address.isEmpty()) {
            activeAddr = address;
            p.edit().putString("obd_addr", address).apply();
        } else {
            activeAddr = p.getString("obd_addr", "demo");
        }
        Obd.stop();
        Obd.start(app);
    }

    public static void setDemoMode(Context context) {
        start(context, "demo");
    }

    public static void stop() {
        Obd.stop();
    }

    public static boolean isRunning() {
        return Obd.running();
    }

    public static void setVoiceAlertsEnabled(Context context, boolean enabled) {
        Obd.prefs(context.getApplicationContext()).edit().putBoolean("obd_voice", enabled).apply();
    }

    public static void clearDtcs() {
        Obd.requestClear();
    }

    public static void scanVehicle() {
        Obd.requestScan();
    }

    public static Snapshot snapshot() {
        List<AlertItem> alertList = new ArrayList<AlertItem>();
        synchronized (Obd.alerts) {
            for (Obd.Alert a : Obd.alerts) {
                alertList.add(new AlertItem(a.key, a.title(), a.advice(), a.code, a.pending, a.level));
            }
        }
        List<String> stored = Obd.dtcs != null ? new ArrayList<String>(Obd.dtcs) : Collections.<String>emptyList();
        List<String> pending = Obd.pending != null ? new ArrayList<String>(Obd.pending) : Collections.<String>emptyList();
        return new Snapshot(
                Obd.status,
                I18n.t(Obd.statusMsg),
                activeAddr != null ? activeAddr : "",
                Obd.adapterInfo != null ? Obd.adapterInfo : "",
                Obd.vin != null ? Obd.vin : "",
                Obd.COOLANT.value,
                Obd.VOLT.value,
                Obd.RPM.value,
                Obd.SPEED.value,
                Obd.LOAD.value,
                Obd.THROTTLE.value,
                Obd.INTAKE.value,
                Obd.STFT.value,
                Obd.LTFT.value,
                Obd.CONSUMPTION.value,
                Obd.FUEL.value,
                Obd.mil,
                stored,
                pending,
                alertList
        );
    }

    public static DtcDetail lookupDtc(Context context, String code) {
        DtcInfo.Entry e = DtcInfo.get(context.getApplicationContext(), code);
        String title = e.es != null ? e.es : (e.en != null ? e.en : DtcInfo.system(code));
        String advice = e.advice != null ? e.advice : "";
        return new DtcDetail(code, title, advice, DtcInfo.system(code), e.severity, e.ai);
    }

    public static void explainDtcWithAi(Context context, String code, final AiCallback cb) {
        DtcInfo.explain(context.getApplicationContext(), code, new DtcInfo.AiCb() {
            @Override public void on(String text, String error) {
                if (cb != null) cb.onResult(text, error);
            }
        });
    }

    public static void configureAi(Context context, String apiKey, String provider, String model, String vehicleName) {
        SharedPreferences.Editor ed = Obd.prefs(context.getApplicationContext()).edit();
        if (apiKey != null) ed.putString("obd_ai_key", apiKey.trim());
        if (provider != null) ed.putString("obd_ai_prov", provider);
        if (model != null) ed.putString("obd_ai_model", model.trim());
        if (vehicleName != null) ed.putString("obd_vehicle", vehicleName.trim());
        ed.apply();
    }

    public static List<PairedDevice> listPairedBluetooth() {
        List<PairedDevice> out = new ArrayList<PairedDevice>();
        try {
            BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
            if (adapter != null && adapter.isEnabled()) {
                Set<BluetoothDevice> bonded = adapter.getBondedDevices();
                if (bonded != null) {
                    for (BluetoothDevice d : bonded) {
                        String n = d.getName();
                        out.add(new PairedDevice(n != null && !n.isEmpty() ? n : d.getAddress(), "bt:" + d.getAddress()));
                    }
                }
            }
        } catch (SecurityException ignored) {
        } catch (Throwable ignored) { }
        return out;
    }
}
