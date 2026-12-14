package com.crux.core;

import android.graphics.SurfaceTexture;
import android.view.SurfaceHolder;

final class AdasCam1Source {
    AdasCam1Source(AdasTypes.FrameSink sink) { }
    static boolean hasAnyCamera() { return false; }
    void setSurface(SurfaceTexture st, SurfaceHolder sh) { }
    boolean start() { return false; }
    void stop() { }
    boolean isRunning() { return false; }
}
