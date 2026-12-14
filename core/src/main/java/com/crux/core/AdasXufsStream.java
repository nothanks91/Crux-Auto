package com.crux.core;

import android.content.Context;
import android.hardware.usb.UsbDevice;

final class AdasXufsStream {
    AdasXufsStream(Context ctx, AdasFramePool pool, AdasTypes.FrameSink sink) { }
    boolean start(UsbDevice dev) { return false; }
    void stop() { }
    boolean isRunning() { return false; }
    UsbDevice getActiveDevice() { return null; }
}
