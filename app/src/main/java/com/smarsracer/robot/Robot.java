package com.smarsracer.robot;

/** What the driving screen needs: the real robot (HttpRobot) or the simulated one (SimRobot). */
public interface Robot {
    void start();

    void setDrive(Drive drive);

    /** Stops the motors and releases everything. */
    void close();
}
