package com.smarsracer.robot;

/** One motor order. Same convention as motor_control.h: -255..255, positive = forward, 0 = stop. */
public final class Drive {
    public static final Drive STOP = new Drive(0, 0);

    public final int left;
    public final int right;

    public Drive(int left, int right) {
        this.left = left;
        this.right = right;
    }

    public boolean isMoving() {
        return left != 0 || right != 0;
    }

    /** Readable command name, only used by the robot for its Serial Monitor log (max 15 characters). */
    public String name() {
        if (!isMoving()) return "STOP";
        if (left == right) return left > 0 ? "FORWARD" : "BACKWARD";
        if (left == -right) return left < 0 ? "LEFT" : "RIGHT";
        if (left + right > 0) return left < right ? "FORWARD_LEFT" : "FORWARD_RIGHT";
        return left > right ? "BACKWARD_LEFT" : "BACKWARD_RIGHT";
    }

    /** The request that the robot's firmware understands. */
    public String path() {
        return isMoving() ? "/drive?cmd=" + name() + "&left=" + left + "&right=" + right : "/stop";
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Drive && ((Drive) other).left == left && ((Drive) other).right == right;
    }

    @Override
    public int hashCode() {
        return 31 * left + right;
    }

    @Override
    public String toString() {
        return name() + "(" + left + ", " + right + ")";
    }
}
