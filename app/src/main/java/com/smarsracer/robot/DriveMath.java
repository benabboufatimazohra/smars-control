package com.smarsracer.robot;

/** Turns "car" inputs (speed + steering) into left/right motor values. */
public final class DriveMath {
    /** Below about 160 the SMARS motors hum but do not turn (MIN_MOVING_SPEED in the Python script). */
    public static final int MIN_PWM = 160;
    public static final int MAX_PWM = 255;
    public static final int PIVOT_PWM = 190;
    /** Small movements of the thumb around the centre are ignored. */
    private static final float DEAD_ZONE = 0.18f;

    private DriveMath() {
    }

    /**
     * @param speed -1 (full reverse) .. 1 (full forward)
     * @param steer -1 (full left) .. 1 (full right)
     */
    public static Drive mix(float speed, float steer) {
        float amount = Math.min(1f, Math.abs(speed));
        if (amount < 0.01f) return Drive.STOP;

        float s = clamp(steer, -1f, 1f);
        // Precise near the centre, strong at the ends
        float curved = 0.45f * s + 0.55f * s * Math.abs(s);
        float base = MIN_PWM + amount * (MAX_PWM - MIN_PWM);
        float outer = Math.min(MAX_PWM, base + 35f * Math.abs(curved));
        float inner = base * (1f - Math.abs(curved));
        int sign = speed > 0 ? 1 : -1;
        int o = quantize(outer) * sign;
        int i = quantize(inner) * sign;
        return curved < 0 ? new Drive(i, o) : new Drive(o, i);
    }

    /**
     * The driving pad: push the robot where you want to go, the further the faster.
     *
     * @param x -1 (left) .. 1 (right)
     * @param y -1 (backward) .. 1 (forward)
     */
    public static Drive push(float x, float y) {
        float far = Math.min(1f, (float) Math.hypot(x, y));
        if (far < DEAD_ZONE) return Drive.STOP;
        float sideways = x / (float) Math.hypot(x, y);
        float ahead = y / (float) Math.hypot(x, y);
        if (Math.abs(ahead) < 0.35f) return spin(x > 0 ? 1 : -1);
        // Going straight must be easy: a thumb is never perfectly vertical
        float steer = Math.abs(sideways) < 0.12f ? 0f : sideways / 0.94f;
        float speed = Math.max(0.02f, (far - DEAD_ZONE) / (1f - DEAD_ZONE));
        return mix(ahead > 0 ? speed : -speed, steer);
    }

    /** Turns on the spot: -1 left, 1 right. */
    public static Drive spin(int direction) {
        return new Drive(PIVOT_PWM * direction, -PIVOT_PWM * direction);
    }

    public static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    /** Steps of 5, so a tiny thumb movement does not flood the robot with requests. */
    private static int quantize(float v) {
        return Math.max(0, Math.min(MAX_PWM, Math.round(v / 5f) * 5));
    }
}
