package com.smarsracer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.smarsracer.robot.ChaseController;
import com.smarsracer.robot.Drive;
import com.smarsracer.robot.DriveMath;
import com.smarsracer.robot.RedTracker;
import com.smarsracer.robot.Target;
import org.junit.Test;

public class DriveTest {
    @Test
    public void straightLine() {
        assertEquals(new Drive(255, 255), DriveMath.mix(1f, 0f));
        assertEquals(new Drive(-255, -255), DriveMath.mix(-1f, 0f));
        assertEquals(Drive.STOP, DriveMath.mix(0f, 1f));
    }

    @Test
    public void steeringSlowsTheInsideTrack() {
        Drive right = DriveMath.mix(0.6f, 0.5f);
        assertTrue(right.left > right.right);
        Drive left = DriveMath.mix(0.6f, -0.5f);
        assertEquals(right, new Drive(left.right, left.left));
    }

    @Test
    public void ordersAlwaysFitTheFirmware() {
        for (int v = -10; v <= 10; v++) {
            for (int s = -10; s <= 10; s++) {
                Drive d = DriveMath.mix(v / 10f, s / 10f);
                assertTrue(Math.abs(d.left) <= 255 && Math.abs(d.right) <= 255);
                assertTrue(d.name().length() <= 15); // char commandValue[16] in app_httpd.cpp
            }
        }
    }

    @Test
    public void commandNames() {
        assertEquals("/stop", Drive.STOP.path());
        assertEquals("/drive?cmd=LEFT&left=-190&right=190", DriveMath.spin(-1).path());
        assertEquals("BACKWARD_RIGHT", DriveMath.mix(-0.6f, 0.8f).name());
        assertEquals("FORWARD_LEFT", DriveMath.mix(0.6f, -0.8f).name());
    }

    @Test
    public void padPushesTheRobotWhereTheThumbGoes() {
        assertEquals(Drive.STOP, DriveMath.push(0.1f, 0.1f));
        assertEquals("FORWARD", DriveMath.push(0.05f, 0.9f).name()); // a slightly crooked thumb still goes straight
        assertEquals("BACKWARD", DriveMath.push(0f, -0.9f).name());
        assertEquals(DriveMath.spin(-1), DriveMath.push(-0.8f, 0.1f));
        assertEquals(DriveMath.spin(1), DriveMath.push(0.8f, -0.1f));
        assertEquals("FORWARD_RIGHT", DriveMath.push(0.5f, 0.7f).name());
        assertEquals("BACKWARD_LEFT", DriveMath.push(-0.5f, -0.7f).name());
        assertEquals(new Drive(255, 255), DriveMath.push(0f, 1f));
        assertTrue(DriveMath.push(0f, 0.3f).left < DriveMath.push(0f, 0.8f).left);
        assertTrue(DriveMath.push(0f, 0.2f).left >= DriveMath.MIN_PWM); // the motors never just hum
    }

    /** Grey 320 x 240 image with one coloured disc. */
    private static int[] image(int color, int cx, int cy, int r) {
        int[] pixels = new int[320 * 240];
        for (int i = 0; i < pixels.length; i++) {
            int dx = i % 320 - cx;
            int dy = i / 320 - cy;
            pixels[i] = dx * dx + dy * dy < r * r ? color : 0x9A8C98;
        }
        return pixels;
    }

    @Test
    public void trackerSeesRedOnly() {
        Target t = new RedTracker().find(image(0xCC2030, 240, 120, 30), 320, 240);
        assertNotNull(t);
        assertEquals(0.75f, t.centerX(), 0.02f);
        assertNull(new RedTracker().find(image(0x2030CC, 240, 120, 30), 320, 240));
        assertNull(new RedTracker().find(image(0xC9A080, 240, 120, 30), 320, 240)); // skin, wood
    }

    @Test
    public void autopilotTurnsTowardsTheTargetAndStopsOnIt() {
        ChaseController chase = new ChaseController();
        RedTracker tracker = new RedTracker();
        Drive d = Drive.STOP;
        for (int i = 1; i <= 10; i++) {
            d = chase.step(tracker.find(image(0xCC2030, 250, 120, 25), 320, 240), i * 0.04);
        }
        assertTrue(d.left > d.right);
        d = chase.step(tracker.find(image(0xCC2030, 160, 120, 118), 320, 240), 0.5);
        assertEquals(Drive.STOP, d);
        assertEquals(ChaseController.Phase.CAUGHT, chase.getPhase());
    }

    @Test
    public void addresses() {
        assertEquals("192.168.1.42", MainActivity.cleanAddress(" http://192.168.1.42/ "));
        assertEquals("192.168.1.42", MainActivity.cleanAddress("192.168.1.42:81/stream"));
        assertNull(MainActivity.cleanAddress("192.168.1"));
        assertNull(MainActivity.cleanAddress("192.168.1.300"));
        assertNull(MainActivity.cleanAddress(""));
    }
}
