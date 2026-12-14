package com.crux.core;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;

public final class AdasBridge {
    private AdasBridge() { }

    public static final String SOURCE_AUTO = AdasTypes.SRC_AUTO;
    public static final String SOURCE_CAM2 = AdasTypes.SRC_CAM2;
    public static final String SOURCE_DEMO = AdasTypes.SRC_DEMO;

    public static final int FCW_NONE = AdasTypes.FCW_NONE;
    public static final int FCW_WARN = AdasTypes.FCW_WARN;
    public static final int FCW_CRITICAL = AdasTypes.FCW_CRITICAL;

    public static final int LDW_NONE = AdasTypes.LDW_NONE;
    public static final int LDW_LEFT = AdasTypes.LDW_LEFT;
    public static final int LDW_RIGHT = AdasTypes.LDW_RIGHT;

    public static final class AdasSnapshot {
        public final boolean running;
        public final String source;
        public final float fps;
        public final int fcwLevel;
        public final int ldwSide;
        public final boolean lvdaDeparted;
        public final boolean pedestrianAlert;
        public final float leadDistanceM;
        public final float leadTtcSec;
        public final String statusText;
        public final boolean thermalPaused;
        public final int objectCount;

        AdasSnapshot(boolean running, String source, float fps, int fcwLevel, int ldwSide,
                     boolean lvdaDeparted, boolean pedestrianAlert, float leadDistanceM,
                     float leadTtcSec, String statusText, boolean thermalPaused, int objectCount) {
            this.running = running;
            this.source = source;
            this.fps = fps;
            this.fcwLevel = fcwLevel;
            this.ldwSide = ldwSide;
            this.lvdaDeparted = lvdaDeparted;
            this.pedestrianAlert = pedestrianAlert;
            this.leadDistanceM = leadDistanceM;
            this.leadTtcSec = leadTtcSec;
            this.statusText = statusText;
            this.thermalPaused = thermalPaused;
            this.objectCount = objectCount;
        }
    }

    public interface Listener {
        void onState(AdasSnapshot snapshot);
        void onStatus(String status, boolean error);
    }

    private static AdasCameraSource cameraSource;
    private static AdasWorker worker;
    private static Adas3dRoadView roadRenderer;
    private static volatile AdasTypes.FrameState latestFrameState;
    private static volatile Listener listener;
    private static volatile String activeSource = "";

    public static synchronized void start(Context context, String source) {
        Context app = context.getApplicationContext();
        stop();
        String chosen = (source == null || source.isEmpty()) ? SOURCE_DEMO : source;
        activeSource = chosen;

        if (roadRenderer == null) {
            roadRenderer = new Adas3dRoadView(app);
        }
        worker = new AdasWorker(app);
        worker.setListener(new AdasWorker.Listener() {
            @Override public void onFrameState(AdasTypes.FrameState state) {
                latestFrameState = state;
                if (roadRenderer != null) roadRenderer.setFrameState(state);
                Listener l = listener;
                if (l != null) l.onState(toSnapshot(state));
            }

            @Override public void onPreviewBitmap(android.graphics.Bitmap bmp) {
                // Headless/Canvas mode does not require bitmap preview forwarding
            }

            @Override public void onCameraStatus(String status, boolean error) {
                Listener l = listener;
                if (l != null) l.onStatus(status != null ? status : "", error);
            }
        });

        cameraSource = new AdasCameraSource(app);
        cameraSource.setFrameSink(worker);
        cameraSource.start(chosen);
    }

    public static synchronized void stop() {
        if (cameraSource != null) {
            cameraSource.release();
            cameraSource = null;
        }
        if (worker != null) {
            worker.release();
            worker = null;
        }
        latestFrameState = null;
        activeSource = "";
    }

    public static boolean isRunning() {
        return cameraSource != null && cameraSource.isRunning();
    }

    public static void setListener(Listener l) {
        listener = l;
    }

    public static void updateVehicleState(float speedKmh, int speedLimitKmh) {
        if (worker != null) worker.setContextData(speedKmh, speedLimitKmh);
    }

    public static void reloadSettings(Context context) {
        if (worker != null) {
            worker.reloadCalibration();
            worker.reloadDetector();
        }
        if (roadRenderer != null) roadRenderer.refreshTranslations();
    }

    public static void saveConfig(Context context, boolean fcw, boolean ldw, boolean ped, boolean lvda,
                                  boolean voice, boolean mute, float horizonY, float hoodY, int fovDeg) {
        SharedPreferences.Editor ed = CruxCore.prefs(context).edit();
        ed.putBoolean("adas_fcw", fcw)
                .putBoolean("adas_ldw", ldw)
                .putBoolean("adas_ped", ped)
                .putBoolean("adas_lvda", lvda)
                .putBoolean("adas_voice", voice)
                .putBoolean("adas_mute", mute)
                .putFloat("adas_horizon_y", horizonY)
                .putFloat("adas_hood_y", hoodY)
                .putInt("adas_fov_deg", fovDeg)
                .apply();
        reloadSettings(context);
    }

    public static AdasSnapshot currentSnapshot() {
        return toSnapshot(latestFrameState);
    }

    public static void draw3dRoad(Context context, Canvas canvas, int w, int h, boolean darkMode, boolean mph) {
        if (canvas == null || w <= 0 || h <= 0) return;
        Main.LIGHT = !darkMode;
        if (roadRenderer == null && context != null) {
            roadRenderer = new Adas3dRoadView(context.getApplicationContext());
        }
        if (roadRenderer != null) {
            roadRenderer.setMph(mph);
            roadRenderer.renderToCanvas(canvas, w, h);
        }
    }

    private static AdasSnapshot toSnapshot(AdasTypes.FrameState st) {
        boolean running = isRunning();
        if (st == null) {
            return new AdasSnapshot(running, activeSource, 0f, FCW_NONE, LDW_NONE,
                    false, false, Float.NaN, Float.NaN,
                    running ? I18n.t("Running") : I18n.t("Stopped"), false, 0);
        }
        boolean ped = AdasTracker.hasPedestrianCorridorAlert(st);
        String note = st.statusNote != null && !st.statusNote.isEmpty() ? st.statusNote
                : (st.fcwLevel == FCW_CRITICAL ? I18n.t("BRAKE! Vehicle ahead")
                : st.lvdaDeparted ? I18n.t("Lead vehicle moving")
                : ped ? I18n.t("Pedestrian ahead")
                : I18n.t("Monitoring road"));
        return new AdasSnapshot(
                running,
                activeSource,
                st.fps,
                st.fcwLevel,
                st.ldwSide,
                st.lvdaDeparted,
                ped,
                st.leadDistM,
                st.leadTtcS,
                note,
                st.thermalPaused,
                st.objects != null ? st.objects.length : 0
        );
    }
}
