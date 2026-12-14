package com.crux.core;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.FileInputStream;
import java.io.FileNotFoundException;

final class Store {
    private Store() { }
    private static volatile Context appCtx;

    static void init(Context c) {
        if (c != null) appCtx = c.getApplicationContext();
    }

    static boolean saf() {
        return Build.VERSION.SDK_INT >= 30;
    }

    static FileInputStream open(Uri u) throws FileNotFoundException {
        Context c = appCtx;
        if (c == null || u == null) throw new FileNotFoundException("No context or URI");
        ParcelFileDescriptor pfd = c.getContentResolver().openFileDescriptor(u, "r");
        if (pfd == null) throw new FileNotFoundException("Unable to open URI");
        return new FileInputStream(pfd.getFileDescriptor());
    }

    static String name(Uri u) {
        Context c = appCtx;
        if (c == null || u == null) return "offline.map";
        try (Cursor cur = c.getContentResolver().query(u, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cur != null && cur.moveToFirst()) {
                String n = cur.getString(0);
                if (n != null && !n.isEmpty()) return n;
            }
        } catch (Throwable ignored) { }
        String last = u.getLastPathSegment();
        return last != null ? last : "offline.map";
    }
}
