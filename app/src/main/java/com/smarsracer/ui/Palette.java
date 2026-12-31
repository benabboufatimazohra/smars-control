package com.smarsracer.ui;

import android.graphics.Color;

/** The colours of the real robot. Red is kept for STOP and for the object to follow. */
final class Palette {
    static final int SKY = Color.rgb(0xDC, 0xE6, 0xFB);
    static final int BLUE = Color.rgb(0x1F, 0x4F, 0xE0);
    static final int BLUE_DARK = Color.rgb(0x16, 0x3A, 0xAB);
    static final int INK = Color.rgb(0x13, 0x1C, 0x3F);
    static final int PINE = Color.rgb(0x0F, 0x4A, 0x4C);
    static final int WHITE = Color.WHITE;
    static final int RED = Color.rgb(0xE0, 0x2B, 0x3C);

    private Palette() {
    }

    /** Same colour, more or less transparent (0..1). */
    static int alpha(int color, float a) {
        return (color & 0x00FFFFFF) | ((int) (Math.max(0f, Math.min(1f, a)) * 255) << 24);
    }
}
