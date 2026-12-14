package com.crux.core;

import android.content.Context;

final class AdasNeuralClient {
    AdasNeuralClient(Context c) { }
    static boolean isCompanionInstalled(Context c) { return false; }
    boolean isAvailable() { return false; }
    boolean isConnecting() { return false; }
    void detect(AdasTypes.VisionFrame f, AdasTypes.Calibration cal, float speedKmh, AdasTypes.FrameState out) { }
    String getDiag() { return "disabled"; }
    void release() { }
}
