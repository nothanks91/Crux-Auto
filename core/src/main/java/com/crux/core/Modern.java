package com.crux.core;

import android.app.Activity;
import android.hardware.usb.UsbDevice;
import android.os.Build;

final class Modern {
    private Modern() { }

    static void requestPermissions(Activity a, int reqCode, String... perms) {
        if (a != null && Build.VERSION.SDK_INT >= 23) {
            a.requestPermissions(perms, reqCode);
        }
    }

    static String usbProductName(UsbDevice d) {
        if (d == null) return "";
        if (Build.VERSION.SDK_INT >= 21) {
            String n = d.getProductName();
            if (n != null && !n.isEmpty()) return n;
        }
        return d.getDeviceName();
    }
}
