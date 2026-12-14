package com.crux.core;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.location.Location;
import android.util.LruCache;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class NavBridge {
    private NavBridge() { }

    public static final class PlaceResult {
        public final String name;
        public final String subtitle;
        public final double lat;
        public final double lon;
        public final boolean offline;

        public PlaceResult(String name, String subtitle, double lat, double lon, boolean offline) {
            this.name = name;
            this.subtitle = subtitle;
            this.lat = lat;
            this.lon = lon;
            this.offline = offline;
        }
    }

    public static final class RouteSummary {
        public final String destName;
        public final double destLat;
        public final double destLon;
        public final double totalDistM;
        public final double totalDurS;
        public final int trafficDelayS;
        public final boolean offline;
        public final String source;
        final Nav.Route raw;

        RouteSummary(Nav.Route r) {
            this.raw = r;
            this.destName = r.destName != null ? r.destName : "";
            this.destLat = r.destLat;
            this.destLon = r.destLon;
            this.totalDistM = r.totalDistM;
            this.totalDurS = r.totalDurS;
            this.trafficDelayS = r.trafficDelayS;
            this.offline = r.offline;
            this.source = r.source != null ? r.source : "";
        }
    }

    public static final class NavSnapshot {
        public final boolean active;
        public final String destName;
        public final String instruction;
        public final String currentStreet;
        public final String nextStreet;
        public final int maneuverIcon;
        public final double distToTurnM;
        public final double remDistM;
        public final double remDurS;
        public final int trafficDelayS;
        public final boolean rerouting;
        public final boolean offline;
        public final double[] routePts;

        NavSnapshot(boolean active, String destName, String instruction, String currentStreet,
                    String nextStreet, int maneuverIcon, double distToTurnM, double remDistM,
                    double remDurS, int trafficDelayS, boolean rerouting, boolean offline, double[] routePts) {
            this.active = active;
            this.destName = destName;
            this.instruction = instruction;
            this.currentStreet = currentStreet;
            this.nextStreet = nextStreet;
            this.maneuverIcon = maneuverIcon;
            this.distToTurnM = distToTurnM;
            this.remDistM = remDistM;
            this.remDurS = remDurS;
            this.trafficDelayS = trafficDelayS;
            this.rerouting = rerouting;
            this.offline = offline;
            this.routePts = routePts;
        }
    }

    public interface SearchCallback {
        void onResult(List<PlaceResult> places, String error);
    }

    public interface RouteCallback {
        void onResult(RouteSummary route, String error);
    }

    private static final int TILE_PX = 256;
    private static final LruCache<String, Bitmap> tileCache = new LruCache<String, Bitmap>(64);
    private static final Set<String> inflightTiles = Collections.synchronizedSet(new HashSet<String>());
    private static final ExecutorService tileExec = Executors.newFixedThreadPool(2);

    private static final Paint pBg = new Paint();
    private static final Paint pGrid = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint pBitmap = new Paint(Paint.FILTER_BITMAP_FLAG);
    private static final Paint pRouteShadow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint pRoute = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint pPin = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint pEgo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint pEgoBorder = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Path routePath = new Path();
    private static final Path egoPath = new Path();

    static {
        pGrid.setStrokeWidth(1.5f);
        pRouteShadow.setStyle(Paint.Style.STROKE);
        pRouteShadow.setStrokeCap(Paint.Cap.ROUND);
        pRouteShadow.setStrokeJoin(Paint.Join.ROUND);
        pRoute.setStyle(Paint.Style.STROKE);
        pRoute.setStrokeCap(Paint.Cap.ROUND);
        pRoute.setStrokeJoin(Paint.Join.ROUND);
        pEgo.setStyle(Paint.Style.FILL);
        pEgoBorder.setStyle(Paint.Style.STROKE);
        pEgoBorder.setStrokeWidth(3.5f);
    }

    public static void searchPlaces(Context context, String query, double biasLat, double biasLon,
                                    boolean mph, final SearchCallback cb) {
        Nav.search(context.getApplicationContext(), query, biasLat, biasLon, mph, new Nav.SearchCb() {
            @Override public void onResult(List<Nav.Place> places, String error) {
                if (cb == null) return;
                List<PlaceResult> out = new ArrayList<PlaceResult>();
                if (places != null) {
                    for (Nav.Place p : places) {
                        out.add(new PlaceResult(p.name != null ? p.name : "", p.sub != null ? p.sub : "",
                                p.lat, p.lon, p.offline));
                    }
                }
                cb.onResult(out, error);
            }
        });
    }

    public static void searchCategory(Context context, String category, double biasLat, double biasLon,
                                      boolean mph, final SearchCallback cb) {
        Nav.searchCategory(context.getApplicationContext(), category, biasLat, biasLon, mph, new Nav.SearchCb() {
            @Override public void onResult(List<Nav.Place> places, String error) {
                if (cb == null) return;
                List<PlaceResult> out = new ArrayList<PlaceResult>();
                if (places != null) {
                    for (Nav.Place p : places) {
                        out.add(new PlaceResult(p.name != null ? p.name : "", p.sub != null ? p.sub : "",
                                p.lat, p.lon, p.offline));
                    }
                }
                cb.onResult(out, error);
            }
        });
    }

    public static void computeRoute(Context context, double fromLat, double fromLon,
                                    double toLat, double toLon, String destName,
                                    boolean avoidTolls, boolean avoidHighways,
                                    final RouteCallback cb) {
        Context app = context.getApplicationContext();
        CruxCore.prefs(app).edit()
                .putBoolean("nav_avoid_tolls", avoidTolls)
                .putBoolean("nav_avoid_motorways", avoidHighways)
                .apply();
        Nav.fetchRoute(app, fromLat, fromLon, toLat, toLon, destName, new Nav.RouteCb() {
            @Override public void onRoute(Nav.Route r, String error) {
                if (cb != null) {
                    cb.onResult(r != null ? new RouteSummary(r) : null, error);
                }
            }
        });
    }

    public static void startNavigation(Context context, RouteSummary summary) {
        if (summary == null || summary.raw == null) return;
        Context app = context.getApplicationContext();
        Nav.activate(app, summary.raw);
        Nav.announceStart(app, summary.raw);
    }

    public static void stopNavigation(Context context) {
        Nav.stop(context != null ? context.getApplicationContext() : null);
    }

    public static boolean restoreActiveRoute(Context context) {
        return Nav.restore(context.getApplicationContext());
    }

    public static void setOfflineOnly(boolean offlineOnly) {
        LiveMapView.offline = offlineOnly;
    }

    public static boolean isOfflineOnly() {
        return LiveMapView.offline;
    }

    public static void updateLocation(Context context, Location location, boolean mph, Runnable onUpdate) {
        if (context == null || location == null) return;
        Nav.onLocation(context.getApplicationContext(), location, mph, onUpdate);
    }

    public static NavSnapshot snapshot() {
        Nav.Route r = Nav.active;
        if (r == null) {
            String st = RoadName.current();
            return new NavSnapshot(false, "", "", st != null ? st : "",
                    "", 0, 0, 0, 0, 0, false, false, null);
        }
        Nav.Step step = Nav.currentStep();
        String inst = step != null && step.instruction != null ? step.instruction : "";
        String nextSt = step != null && step.street != null ? step.street : "";
        int icon = step != null ? step.icon : 0;
        String curSt = RoadName.current();
        if (curSt == null) curSt = "";
        return new NavSnapshot(
                true,
                r.destName != null ? r.destName : "",
                inst,
                curSt,
                nextSt,
                icon,
                Nav.distToStepM,
                Nav.remDistM,
                Nav.remDurS,
                Nav.trafficDelayS,
                Nav.rerouting,
                r.offline,
                r.pts
        );
    }

    public static void saveParkedCar(Context context, double lat, double lon) {
        Nav.saveParkedCar(context.getApplicationContext(), lat, lon);
    }

    public static List<PlaceResult> getRecents(Context context) {
        List<Nav.Place> list = Nav.recents(context.getApplicationContext());
        List<PlaceResult> out = new ArrayList<PlaceResult>(list.size());
        for (Nav.Place p : list) {
            out.add(new PlaceResult(p.name != null ? p.name : "", p.sub != null ? p.sub : "",
                    p.lat, p.lon, p.offline));
        }
        return out;
    }

    public static void saveRecent(Context context, PlaceResult place) {
        if (place == null) return;
        Nav.Place p = new Nav.Place();
        p.name = place.name;
        p.sub = place.subtitle;
        p.lat = place.lat;
        p.lon = place.lon;
        p.offline = place.offline;
        Nav.saveRecent(context.getApplicationContext(), p);
    }

    public static double distanceMeters(double lat1, double lon1, double lat2, double lon2) {
        return OfflineMap.distM(lat1, lon1, lat2, lon2);
    }

    public static String formatDistance(double meters, boolean mph) {
        return Nav.fmtStepDist(meters, mph);
    }

    public static String formatEta(Context context, double durSec, double distM, boolean mph) {
        return Nav.fmtEta(context, durSec, distM, mph);
    }

    public static double[] sampleRoutePoints(int maxPoints) {
        Nav.Route r = Nav.active;
        if (r == null || r.pts == null || r.pts.length < 4 || maxPoints <= 0) return new double[0];
        int nPts = r.pts.length / 2;
        int cur = Math.max(0, Math.min(nPts - 1, Nav.curPtIdx));
        int span = nPts - 1 - cur;
        if (span <= 1) return new double[]{r.destLat, r.destLon};
        int count = Math.min(maxPoints, 3);
        double[] out = new double[count * 2];
        for (int i = 0; i < count; i++) {
            float frac = (i + 1f) / (float) count;
            int idx = Math.min(nPts - 1, cur + Math.round(span * frac));
            out[i * 2] = r.pts[idx * 2];
            out[i * 2 + 1] = r.pts[idx * 2 + 1];
        }
        return out;
    }

    public static void clearTileCache() {
        tileCache.evictAll();
    }

    /**
     * Renders map tiles (offline .map via mapsforge or cached OSM raster tiles), active route,
     * destination marker, and ego chevron directly onto an Android Auto Surface Canvas.
     */
    public static void renderMapCanvas(Canvas c, int w, int h, double centerLat, double centerLon,
                                       float bearingDeg, int zoom, boolean darkMode,
                                       boolean headingUp, float density) {
        if (c == null || w <= 0 || h <= 0) return;
        int z = Math.max(4, Math.min(18, zoom));
        boolean light = !darkMode;
        int style = MapStyle.now();

        pBg.setColor(MapStyle.background(light));
        c.drawRect(0, 0, w, h, pBg);

        // Anchor ego slightly lower than center when heading up for better forward visibility
        float anchorX = w * 0.5f;
        float anchorY = headingUp ? h * 0.62f : h * 0.5f;

        double cxTile = OfflineMap.lonX(centerLon, z);
        double cyTile = OfflineMap.latY(centerLat, z);
        double pxScale = TILE_PX * Math.max(1f, density * 0.85f);

        c.save();
        if (headingUp && !Float.isNaN(bearingDeg)) {
            c.rotate(-bearingDeg, anchorX, anchorY);
        }

        // Draw crisp base grid even before tiles finish loading
        pGrid.setColor(light ? 0x16000000 : 0x18FFFFFF);
        float diag = (float) Math.hypot(w, h);
        int gridStep = (int) Math.round(pxScale);
        double fracX = (cxTile - Math.floor(cxTile)) * pxScale;
        double fracY = (cyTile - Math.floor(cyTile)) * pxScale;
        for (float gx = (float) (anchorX - fracX - diag); gx < anchorX + diag; gx += gridStep) {
            c.drawLine(gx, anchorY - diag, gx, anchorY + diag, pGrid);
        }
        for (float gy = (float) (anchorY - fracY - diag); gy < anchorY + diag; gy += gridStep) {
            c.drawLine(anchorX - diag, gy, anchorX + diag, gy, pGrid);
        }

        int rad = Math.max(2, (int) Math.ceil(diag / (2.0 * pxScale)) + 1);
        int baseTx = (int) Math.floor(cxTile);
        int baseTy = (int) Math.floor(cyTile);
        int maxTile = (1 << z) - 1;

        OfflineMap fm = LiveMapView.fileMap;
        for (int dx = -rad; dx <= rad; dx++) {
            int tx = baseTx + dx;
            if (tx < 0 || tx > maxTile) continue;
            for (int dy = -rad; dy <= rad; dy++) {
                int ty = baseTy + dy;
                if (ty < 0 || ty > maxTile) continue;

                float left = (float) (anchorX + (tx - cxTile) * pxScale);
                float top = (float) (anchorY + (ty - cyTile) * pxScale);
                float right = (float) (left + pxScale);
                float bottom = (float) (top + pxScale);
                if (right < -pxScale || left > w + pxScale || bottom < -pxScale || top > h + pxScale) continue;

                String key = (fm != null && fm.coversFast(z, tx, ty) ? "off:" : "on:")
                        + z + "/" + tx + "/" + ty + "/" + (light ? 1 : 0) + "/" + style;
                Bitmap bmp = tileCache.get(key);
                if (bmp != null && !bmp.isRecycled()) {
                    c.drawBitmap(bmp, null, new android.graphics.RectF(left, top, right + 0.6f, bottom + 0.6f), pBitmap);
                } else {
                    requestTileAsync(fm, key, z, tx, ty, light, style);
                }
            }
        }

        // Draw active route polyline
        Nav.Route r = Nav.active;
        if (r != null && r.pts != null && r.pts.length >= 4) {
            routePath.rewind();
            int nPts = r.pts.length / 2;
            int startIdx = Math.max(0, Math.min(nPts - 2, Nav.curPtIdx));
            for (int i = startIdx; i < nPts; i++) {
                float px = (float) (anchorX + (OfflineMap.lonX(r.pts[i * 2 + 1], z) - cxTile) * pxScale);
                float py = (float) (anchorY + (OfflineMap.latY(r.pts[i * 2], z) - cyTile) * pxScale);
                if (i == startIdx) routePath.moveTo(px, py);
                else routePath.lineTo(px, py);
            }
            pRouteShadow.setStrokeWidth(14f * density);
            pRouteShadow.setColor(light ? 0xFF1565C0 : 0xFF0D47A1);
            c.drawPath(routePath, pRouteShadow);

            pRoute.setStrokeWidth(8.5f * density);
            pRoute.setColor(0xFF38BDF8);
            c.drawPath(routePath, pRoute);

            // Destination pin
            float dxPx = (float) (anchorX + (OfflineMap.lonX(r.destLon, z) - cxTile) * pxScale);
            float dyPx = (float) (anchorY + (OfflineMap.latY(r.destLat, z) - cyTile) * pxScale);
            pPin.setColor(0xFFFE3211);
            c.drawCircle(dxPx, dyPx, 9f * density, pPin);
            pPin.setColor(Color.WHITE);
            c.drawCircle(dxPx, dyPx, 4f * density, pPin);
        }
        c.restore();

        // Draw ego vehicle chevron (always pointing up when headingUp, or bearing when northUp)
        c.save();
        if (!headingUp && !Float.isNaN(bearingDeg)) {
            c.rotate(bearingDeg, anchorX, anchorY);
        }
        float sz = 16f * density;
        egoPath.rewind();
        egoPath.moveTo(anchorX, anchorY - sz * 1.15f);
        egoPath.lineTo(anchorX + sz * 0.85f, anchorY + sz * 0.85f);
        egoPath.lineTo(anchorX, anchorY + sz * 0.42f);
        egoPath.lineTo(anchorX - sz * 0.85f, anchorY + sz * 0.85f);
        egoPath.close();

        pEgo.setColor(0xFF2563EB);
        pEgoBorder.setColor(Color.WHITE);
        c.drawPath(egoPath, pEgo);
        c.drawPath(egoPath, pEgoBorder);
        c.restore();
    }

    private static void requestTileAsync(final OfflineMap fm, final String key, final int z, final int x, final int y,
                                         final boolean light, final int style) {
        if (!inflightTiles.add(key)) return;
        tileExec.execute(new Runnable() {
            @Override public void run() {
                try {
                    Bitmap bmp = null;
                    if (fm != null && fm.coversFast(z, x, y)) {
                        bmp = fm.render(z, x, y, TILE_PX, light, 0, style);
                    } else if (!LiveMapView.offline) {
                        String url = "https://tile.openstreetmap.org/" + z + "/" + x + "/" + y + ".png";
                        byte[] data = Net.get(url, 6000);
                        if (data != null && data.length > 0) {
                            Bitmap raw = BitmapFactory.decodeByteArray(data, 0, data.length);
                            if (raw != null) {
                                bmp = MapStyle.apply(raw, light, 0);
                            }
                        }
                    }
                    if (bmp != null) {
                        tileCache.put(key, bmp);
                    }
                } catch (Throwable ignored) {
                } finally {
                    inflightTiles.remove(key);
                }
            }
        });
    }
}
