package com.smarsracer.robot;

/** Red object seen by the camera. All values are fractions (0..1) of the image. */
public final class Target {
    public final float x;
    public final float y;
    public final float w;
    public final float h;
    public final float area;

    public Target(float x, float y, float w, float h, float area) {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
        this.area = area;
    }

    public float centerX() {
        return x + w / 2;
    }

    public float centerY() {
        return y + h / 2;
    }
}
