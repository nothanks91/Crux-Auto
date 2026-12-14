package com.crux.core;

import android.util.Log;

final class Guard {
    private Guard() { }
    static void log(String msg) {
        if (msg != null) Log.d("CruxCore", msg);
    }
}
