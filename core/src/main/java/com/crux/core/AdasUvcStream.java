package com.crux.core;

import android.content.Context;
import android.hardware.usb.UsbDevice;

import java.util.Collections;
import java.util.List;

final class AdasUvcStream {
    interface IsocListener {
        void onIsocOnlyCamera(UsbDevice device);
    }

    AdasUvcStream(Context ctx, AdasFramePool pool, AdasTypes.FrameSink sink) { }
    void setIsocListener(IsocListener l) { }
    boolean start(UsbDevice dev) { return false; }
    void stop() { }
    boolean isRunning() { return false; }
    UsbDevice getActiveDevice() { return null; }

    static List<UsbDevice> findDevices(Context c) { return Collections.emptyList(); }
    static UsbDevice findModeSwitchDvr(Context c) { return null; }
    static List<UsbDevice> listAllUsbDevices(Context c) { return Collections.emptyList(); }
    static String label(UsbDevice d) { return ""; }
    static String debugDescribe(UsbDevice d) { return ""; }
    static boolean isUvcDevice(UsbDevice d) { return false; }
    static boolean isModeSwitchDvr(UsbDevice d) { return false; }
}
