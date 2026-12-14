package com.crux.core;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public final class MapDownloadBridge {
    private MapDownloadBridge() { }

    public static final class MapEntry {
        public final String path;
        public final String name;
        public final boolean isDir;
        public final long sizeBytes;
        public final String date;

        MapEntry(String path, String name, boolean isDir, long sizeBytes, String date) {
            this.path = path;
            this.name = name;
            this.isDir = isDir;
            this.sizeBytes = sizeBytes;
            this.date = date;
        }
    }

    public static final class Progress {
        public final boolean running;
        public final boolean paused;
        public final long doneBytes;
        public final long totalBytes;
        public final long speedBytesPerSec;
        public final int percent;
        public final String name;
        public final String error;
        public final boolean finishedOk;

        Progress(boolean running, boolean paused, long doneBytes, long totalBytes,
                 long speedBytesPerSec, int percent, String name, String error, boolean finishedOk) {
            this.running = running;
            this.paused = paused;
            this.doneBytes = doneBytes;
            this.totalBytes = totalBytes;
            this.speedBytesPerSec = speedBytesPerSec;
            this.percent = percent;
            this.name = name;
            this.error = error;
            this.finishedOk = finishedOk;
        }
    }

    public interface ListCallback {
        void onResult(List<MapEntry> entries, String error);
    }

    public static void listIndex(final Context context, final String folder, final ListCallback cb) {
        final Handler ui = new Handler(Looper.getMainLooper());
        new Thread(new Runnable() {
            @Override public void run() {
                Net.init(context.getApplicationContext());
                try {
                    ArrayList<MapDownload.Entry> raw = MapDownload.list(folder == null ? "" : folder);
                    final List<MapEntry> out = new ArrayList<MapEntry>(raw.size());
                    for (MapDownload.Entry e : raw) {
                        out.add(new MapEntry(e.path, e.name, e.dir, e.size, e.date));
                    }
                    ui.post(new Runnable() {
                        @Override public void run() { cb.onResult(out, null); }
                    });
                } catch (final Throwable t) {
                    ui.post(new Runnable() {
                        @Override public void run() { cb.onResult(null, t.getMessage() != null ? t.getMessage() : t.toString()); }
                    });
                }
            }
        }, "CruxMapIndex").start();
    }

    public static void startDownload(Context context, String path, String displayName) {
        MapDownload.start(context.getApplicationContext(), path, displayName);
    }

    public static void resumeDownload(Context context) {
        MapDownload.resume(context.getApplicationContext());
    }

    public static void stopDownload(boolean cancel) {
        MapDownload.stop(cancel);
    }

    public static Progress getProgress(Context context) {
        return new Progress(
                MapDownload.running,
                MapDownload.paused(context.getApplicationContext()),
                MapDownload.done,
                MapDownload.total,
                MapDownload.speed,
                MapDownload.percent(),
                MapDownload.name != null ? MapDownload.name : "",
                MapDownload.error,
                MapDownload.finishedOk
        );
    }

    public static File getMapsFolder(Context context) {
        return MapDownload.folder(context.getApplicationContext());
    }

    public static List<File> listDownloadedMaps(Context context) {
        List<File> out = new ArrayList<File>();
        File dir = MapDownload.folder(context.getApplicationContext());
        if (dir != null && dir.isDirectory()) {
            File[] files = dir.listFiles();
            if (files != null) {
                for (File f : files) {
                    if (f.isFile() && f.getName().endsWith(".map")) {
                        out.add(f);
                    }
                }
            }
        }
        return out;
    }

    public static String getActiveMapPath(Context context) {
        return CruxCore.prefs(context).getString("map_file", "");
    }

    public static String getActiveMapName() {
        return LiveMapView.fileMap != null ? LiveMapView.fileMap.name : "";
    }

    public static boolean selectMapFile(Context context, File file) {
        if (file == null || !file.isFile()) return false;
        CruxCore.prefs(context).edit().putString("map_file", file.getAbsolutePath()).apply();
        LiveMapView.closeFile();
        LiveMapView.loadFile(context.getApplicationContext());
        return LiveMapView.fileMap != null;
    }
}
