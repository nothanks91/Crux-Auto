package com.crux.core;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;

import java.io.File;

final class LiveMapView {
    private LiveMapView() { }

    static volatile OfflineMap fileMap;
    static volatile boolean crossLabels = true;
    static volatile boolean screenLabels = true;
    static volatile boolean offline = false;

    static boolean isOffline() {
        return offline;
    }

    static synchronized void loadFile(Context c) {
        if (c == null) return;
        SharedPreferences p = c.getSharedPreferences("launcher", Context.MODE_PRIVATE);
        String path = p.getString("map_file", "");
        if (path == null || path.isEmpty()) return;
        if (fileMap != null) {
            if (path.equals(fileMap.id)) return;
            fileMap.close();
            fileMap = null;
        }
        try {
            if (path.startsWith("content://")) {
                fileMap = OfflineMap.open(Uri.parse(path));
            } else {
                File f = new File(path);
                if (f.isFile()) fileMap = OfflineMap.open(f);
            }
        } catch (Throwable t) {
            Guard.log("Failed to open offline map " + path + ": " + t);
        }
    }

    static synchronized void closeFile() {
        if (fileMap != null) {
            fileMap.close();
            fileMap = null;
        }
    }
}
