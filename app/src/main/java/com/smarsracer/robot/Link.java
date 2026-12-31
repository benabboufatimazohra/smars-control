package com.smarsracer.robot;

/** State of the link with the robot, shown on the dashboard. */
public final class Link {
    public static final Link OFFLINE = new Link(false, 0, true);

    public final boolean online;
    public final int latencyMs;
    public final boolean motorsEnabled;

    public Link(boolean online, int latencyMs, boolean motorsEnabled) {
        this.online = online;
        this.latencyMs = latencyMs;
        this.motorsEnabled = motorsEnabled;
    }

    public boolean sameAs(Link other) {
        return online == other.online && latencyMs == other.latencyMs && motorsEnabled == other.motorsEnabled;
    }
}
