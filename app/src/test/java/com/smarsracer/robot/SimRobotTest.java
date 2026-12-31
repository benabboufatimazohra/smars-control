package com.smarsracer.robot;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SimRobotTest {
    /** The whole "follow red" chain, from the image to the motors, in the simulated room. */
    @Test
    public void autopilotFindsTheBall() {
        SimRobot robot = new SimRobot(null);
        RedTracker tracker = new RedTracker();
        ChaseController chase = new ChaseController();
        for (int i = 1; i < 1500; i++) {
            Target target = tracker.find(robot.render(), SimRobot.WIDTH, SimRobot.HEIGHT);
            robot.setDrive(chase.step(target, i * 0.04));
            if (chase.getPhase() == ChaseController.Phase.CAUGHT) return;
            robot.step(0.04f);
        }
        assertTrue("The ball was not reached in 60 s", false);
    }
}
