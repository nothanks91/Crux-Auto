package com.crux.core;

import android.content.Context;
import android.location.Location;

public final class RoadInfoBridge {
    private RoadInfoBridge() { }

    public static final int HAZARD_NONE = 0;
    public static final int HAZARD_CAMERA = RoadInfo.CAM;
    public static final int HAZARD_RAIL = RoadInfo.RAIL;
    public static final int HAZARD_BUMP = RoadInfo.BUMP;
    public static final int HAZARD_TOLL = RoadInfo.TOLL;
    public static final int HAZARD_TUNNEL = RoadInfo.TUNNEL;

    public static final class RoadAlert {
        public final int speedLimitKmh;
        public final int hazardType;
        public final int hazardLimitKmh;
        public final double hazardDistanceM;
        public final String roadName;
        public final boolean overspeed;

        RoadAlert(int speedLimitKmh, int hazardType, int hazardLimitKmh, double hazardDistanceM,
                  String roadName, boolean overspeed) {
            this.speedLimitKmh = speedLimitKmh;
            this.hazardType = hazardType;
            this.hazardLimitKmh = hazardLimitKmh;
            this.hazardDistanceM = hazardDistanceM;
            this.roadName = roadName;
            this.overspeed = overspeed;
        }
    }

    public static RoadAlert update(Context context, Location location) {
        if (context != null && location != null) {
            RoadInfo.update(context.getApplicationContext(), location);
            RoadName.update(context.getApplicationContext(), location.getLatitude(), location.getLongitude(),
                    location.hasBearing() ? location.getBearing() : Float.NaN);
        }
        int lim = RoadInfo.limit();
        if (lim <= 0 && Nav.curSpeedLimitKmh > 0) {
            lim = Nav.curSpeedLimitKmh;
        }
        RoadInfo.Poi poi = RoadInfo.current();
        int hType = poi != null ? poi.type : HAZARD_NONE;
        int hSp = poi != null ? poi.sp : 0;
        double hDist = poi != null ? RoadInfo.alertDist : 0.0;
        if (hType == HAZARD_NONE && Nav.nearbyCamera != null) {
            hType = HAZARD_CAMERA;
            hSp = Nav.nearbyCamera.maxSpeedKmh;
            hDist = Nav.nearbyCameraDistM;
        }
        float speedKmh = location != null && location.hasSpeed() ? location.getSpeed() * 3.6f : 0f;
        boolean over = lim > 0 && speedKmh > lim + 4f;
        String rn = RoadName.current();
        if (rn == null) rn = "";
        return new RoadAlert(lim, hType, hSp, hDist, rn, over);
    }

    public static String hazardLabel(int type, int limitKmh) {
        switch (type) {
            case HAZARD_CAMERA:
                return limitKmh > 0 ? I18n.t("Speed camera") + " · " + limitKmh + " km/h" : I18n.t("Speed camera");
            case HAZARD_RAIL:
                return I18n.t("Rail crossing");
            case HAZARD_BUMP:
                return I18n.t("Speed bump");
            case HAZARD_TOLL:
                return I18n.t("Toll booth");
            case HAZARD_TUNNEL:
                return I18n.t("Tunnel ahead");
            default:
                return "";
        }
    }
}
