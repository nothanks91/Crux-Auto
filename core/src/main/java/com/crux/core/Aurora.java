package com.crux.core;

final class Aurora {
    private Aurora() { }
    static int a(int color, float alpha) {
        int a = Math.max(0, Math.min(255, Math.round(alpha * 255f)));
        return (color & 0x00FFFFFF) | (a << 24);
    }
}
