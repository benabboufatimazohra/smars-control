package com.smarsracer.robot;

/** Autopilot that follows the red object. Same PID and same speeds as the Python script. */
public class ChaseController {
    public enum Phase { SEARCHING, TRACKING, CAUGHT }

    private static final float BASE_SPEED = 205f;
    private static final float MAX_SPEED = 225f;
    private static final int SEARCH_SPEED = 175;
    private static final float SLOW_RATIO = 0.5f;
    private static final float STOP_RATIO = 0.8f;
    private static final float STOP_AREA = 0.45f;
    private static final double LOST_PAUSE = 0.8;
    private static final double SEARCH_CYCLE = 2.35;

    private Phase phase = Phase.SEARCHING;
    private float lastError = 0f;
    private float integral = 0f;
    private float pidError = 0f;
    private double pidTime = 0;
    private double lastSeen = -1;
    private double searchStart = -1;
    private Drive previous = Drive.STOP;

    public Phase getPhase() {
        return phase;
    }

    public void reset() {
        phase = Phase.SEARCHING;
        lastError = 0f;
        lastSeen = -1;
        searchStart = -1;
        previous = Drive.STOP;
        resetPid();
    }

    /**
     * Call it for each camera image.
     *
     * @param target the red object, or null
     * @param now    time in seconds
     */
    public Drive step(Target target, double now) {
        previous = decide(target, now);
        return previous;
    }

    private Drive decide(Target target, double now) {
        if (phase == Phase.CAUGHT) return Drive.STOP;
        if (target == null) {
            resetPid();
            phase = Phase.SEARCHING;
            if (lastSeen >= 0 && now - lastSeen <= LOST_PAUSE) return Drive.STOP;
            if (searchStart < 0) searchStart = now;
            return search((now - searchStart) % SEARCH_CYCLE);
        }

        lastSeen = now;
        searchStart = -1;
        if (target.w >= STOP_RATIO || target.h >= STOP_RATIO || target.area >= STOP_AREA) {
            phase = Phase.CAUGHT;
            return Drive.STOP;
        }
        phase = Phase.TRACKING;
        float error = (target.centerX() - 0.5f) * 2f;
        lastError = error;
        float turn = pid(error, now);
        float centered = Math.max(0.38f, 1f - Math.abs(error) * 0.75f);
        float near = target.w <= SLOW_RATIO ? 1f
                : 1f - (target.w - SLOW_RATIO) / (STOP_RATIO - SLOW_RATIO) * 0.78f;
        float base = BASE_SPEED * centered * near;
        return smooth(wheel(base + turn), wheel(base - turn));
    }

    /** Turn, look, move a little, look again. */
    private Drive search(double t) {
        if (t < 0.65) {
            int dir = lastError >= 0 ? 1 : -1;
            return smooth(dir * SEARCH_SPEED, -dir * SEARCH_SPEED);
        }
        if (t >= 1.20 && t < 1.55) return smooth(DriveMath.MIN_PWM, DriveMath.MIN_PWM);
        return Drive.STOP;
    }

    private static int wheel(float v) {
        return v <= 0f ? 0 : Math.round(DriveMath.clamp(v, DriveMath.MIN_PWM, MAX_SPEED));
    }

    private Drive smooth(int left, int right) {
        return new Drive(
                Math.round(previous.left + (left - previous.left) * 0.6f),
                Math.round(previous.right + (right - previous.right) * 0.6f));
    }

    private float pid(float error, double now) {
        float dt = pidTime == 0 ? 0f : (float) (now - pidTime);
        float derivative = 0f;
        if (dt > 0.001f) {
            integral = DriveMath.clamp(integral + error * dt, -0.4f, 0.4f);
            derivative = (error - pidError) / dt;
        }
        pidError = error;
        pidTime = now;
        return DriveMath.clamp(105f * error + 5f * integral + 18f * derivative, -150f, 150f);
    }

    private void resetPid() {
        integral = 0f;
        pidError = 0f;
        pidTime = 0;
    }
}
