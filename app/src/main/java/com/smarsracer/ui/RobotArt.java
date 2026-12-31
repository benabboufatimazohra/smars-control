package com.smarsracer.ui;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;

/** Draws our SMARS robot: from the front (first screen) and from above (driving pad). */
class RobotArt {
    enum Mood { LOOKING, HAPPY, ASLEEP }

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();

    RobotArt() {
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        fill.setTypeface(Typeface.create("sans-serif-black", Typeface.NORMAL));
        fill.setTextAlign(Paint.Align.CENTER);
    }

    void box(Canvas c, float left, float top, float right, float bottom, float radius, int color) {
        fill.setColor(color);
        r.set(left, top, right, bottom);
        c.drawRoundRect(r, radius, radius, fill);
    }

    void disc(Canvas c, float x, float y, float radius, int color) {
        fill.setColor(color);
        c.drawCircle(x, y, radius, fill);
    }

    void line(Canvas c, float x1, float y1, float x2, float y2, float width, int color) {
        line.setColor(color);
        line.setStrokeWidth(width);
        c.drawLine(x1, y1, x2, y2, line);
    }

    void arc(Canvas c, float x, float y, float radius, float from, float sweep, float width, int color) {
        line.setColor(color);
        line.setStrokeWidth(width);
        r.set(x - radius, y - radius, x + radius, y + radius);
        c.drawArc(r, from, sweep, false, line);
    }

    /**
     * Front view, about 260 wide and 250 high, centred on 0,0.
     *
     * @param lookX where the eyes look, -1 (left) .. 1 (right)
     * @param blink 0 = eyes open, 1 = closed
     * @param roll  how far the tracks have turned
     */
    void front(Canvas c, Mood mood, float lookX, float blink, float roll) {
        for (int side = -1; side <= 1; side += 2) { // white tracks
            float x = side * 102f;
            box(c, x - 26f, -8f, x + 26f, 122f, 20f, Palette.INK);
            c.save();
            c.clipRect(x - 30f, -8f, x + 30f, 122f);
            float shift = ((roll % 26f) + 26f) % 26f;
            for (int k = -1; k < 6; k++) {
                float y = -6f + k * 26f + shift;
                box(c, x - 28f, y, x + 28f, y + 21f, 6f, Palette.WHITE);
                box(c, x - 7f, y + 5f, x + 7f, y + 16f, 3f, Palette.SKY);
            }
            c.restore();
        }
        // ESP32-CAM board standing on the lid
        box(c, -44f, -124f, 44f, -26f, 7f, Palette.INK);
        for (int k = 0; k < 7; k++) {
            disc(c, -37f, -112f + k * 12f, 2.2f, Palette.SKY);
            disc(c, 37f, -112f + k * 12f, 2.2f, Palette.SKY);
        }
        box(c, -24f, -116f, 24f, -88f, 4f, 0xFF8E9BBF);
        disc(c, 0f, -72f, 19f, 0xFF2C3969);
        disc(c, 0f, -72f, 11f, 0xFF05091C);
        disc(c, -4f, -76f, 3.5f, Palette.WHITE);
        box(c, -56f, -36f, 56f, -16f, 5f, Palette.BLUE_DARK);
        // Blue box and its lid
        box(c, -80f, -20f, 80f, 104f, 14f, Palette.BLUE_DARK);
        box(c, -86f, -20f, 86f, 26f, 14f, Palette.BLUE);
        // Ultrasonic sensor: the eyes
        box(c, -78f, 22f, 78f, 100f, 20f, Palette.PINE);
        for (int side = -1; side <= 1; side += 2) eye(c, side * 38f, 61f, 27f, mood, lookX, blink);
    }

    private void eye(Canvas c, float x, float y, float radius, Mood mood, float lookX, float blink) {
        disc(c, x, y, radius, Palette.WHITE);
        disc(c, x, y, radius - 5f, Palette.INK);
        if (mood == Mood.HAPPY) {
            arc(c, x, y + 7f, 11f, 200f, 140f, 5.5f, Palette.WHITE);
        } else if (mood == Mood.ASLEEP) {
            line(c, x - 10f, y + 2f, x + 10f, y + 2f, 5f, Palette.WHITE);
        } else {
            float open = Math.max(0.12f, 1f - blink);
            r.set(x + lookX * 10f - 9f, y - 9f * open, x + lookX * 10f + 9f, y + 9f * open);
            fill.setColor(Palette.WHITE);
            c.drawOval(r, fill);
        }
    }

    /**
     * View from above, about 110 x 120, centred on 0,0, nose up.
     * Each track rolls with its own motor.
     */
    void above(Canvas c, float leftRoll, float rightRoll) {
        track(c, -43f, leftRoll);
        track(c, 43f, rightRoll);
        box(c, -26f, -60f, 26f, -36f, 9f, Palette.PINE);
        disc(c, -13f, -51f, 8f, Palette.WHITE);
        disc(c, 13f, -51f, 8f, Palette.WHITE);
        disc(c, -13f, -53f, 4.5f, Palette.INK);
        disc(c, 13f, -53f, 4.5f, Palette.INK);
        box(c, -32f, -40f, 32f, 48f, 10f, Palette.BLUE);
        box(c, -21f, -31f, 21f, -22f, 3f, Palette.INK);
        fill.setColor(Palette.WHITE);
        fill.setTextSize(19f);
        c.drawText("MIA", 0f, 27f, fill); // engraved on the real lid
    }

    private void track(Canvas c, float x, float roll) {
        box(c, x - 11f, -50f, x + 11f, 54f, 7f, Palette.INK);
        c.save();
        c.clipRect(x - 12f, -49f, x + 12f, 53f);
        float shift = ((-roll % 15f) + 15f) % 15f; // going forward, the top of the track moves to the nose
        for (int k = -1; k < 8; k++) {
            float y = -50f + k * 15f + shift;
            box(c, x - 12f, y, x + 12f, y + 11.5f, 3.5f, Palette.WHITE);
        }
        c.restore();
    }
}
