package com.crux.core;

import android.content.Context;
import android.media.AudioManager;
import android.media.ToneGenerator;

final class Beep {
    private Beep() { }
    static final int TWO = 1;
    static final int UP = 2;

    static void play(Context c, int kind, int ms) {
        try {
            ToneGenerator tg = new ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80);
            int tone = (kind == UP) ? ToneGenerator.TONE_PROP_ACK : ToneGenerator.TONE_PROP_BEEP2;
            tg.startTone(tone, Math.max(80, Math.min(500, ms)));
            new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(new Runnable() {
                @Override public void run() {
                    try { tg.release(); } catch (Throwable ignored) { }
                }
            }, Math.max(150, ms + 120));
        } catch (Throwable ignored) { }
    }
}
