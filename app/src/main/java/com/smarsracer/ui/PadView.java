package com.smarsracer.ui;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.os.Build;
import android.util.AttributeSet;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import com.smarsracer.robot.Drive;
import com.smarsracer.robot.DriveMath;
import java.util.Collections;

/**
 * The only driving control: a small robot that you push with the thumb.
 * Push it where you want to go; the further, the faster; let go and it stops.
 */
public class PadView extends View {
    public interface Listener {
        /** The thumb has just touched the robot. */
        void onGrab();

        void onDrive(Drive drive);
    }

    private final RobotArt art = new RobotArt();
    private Listener listener;
    private int finger = -1;
    private float grabX, grabY;

    /** Position of the robot in the pad, -1..1, y up. */
    private float wantedX, wantedY, x, y;
    private Drive drive = Drive.STOP;
    private float angle, leftRoll, rightRoll;
    private long lastDraw = 0;

    public PadView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    /** Lets go of the robot. The thumb must be put down again to restart. */
    public void release() {
        finger = -1;
        push(0f, 0f);
    }

    /** Shows what the autopilot is doing. */
    public void show(Drive d) {
        if (finger >= 0) return;
        drive = d;
        wantedX = (d.left - d.right) / 510f;
        wantedY = (d.left + d.right) / 510f;
        invalidate();
    }

    private float radius() {
        return Math.min(getWidth(), getHeight()) / 2f * 0.96f;
    }

    private float travel() {
        return radius() * 0.5f;
    }

    private void push(float px, float py) {
        float far = (float) Math.hypot(px, py);
        if (far > 1f) {
            px /= far;
            py /= far;
        }
        wantedX = px;
        wantedY = py;
        Drive d = DriveMath.push(px, py);
        if (!d.equals(drive)) {
            drive = d;
            if (listener != null) listener.onDrive(d);
        }
        invalidate();
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (!isEnabled() || Math.hypot(e.getX() - cx, e.getY() - cy) > radius() * 1.1f) return false;
                finger = e.getPointerId(0);
                // A thumb that lands on the robot, a little off centre, must not make it leave at once
                boolean onRobot = Math.hypot(e.getX() - cx, e.getY() - cy) < radius() * 0.45f;
                grabX = onRobot ? e.getX() : cx;
                grabY = onRobot ? e.getY() : cy;
                performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                if (listener != null) listener.onGrab();
                push((e.getX() - grabX) / travel(), (grabY - e.getY()) / travel());
                return true;
            case MotionEvent.ACTION_MOVE:
                int i = finger < 0 ? -1 : e.findPointerIndex(finger);
                if (i >= 0) push((e.getX(i) - grabX) / travel(), (grabY - e.getY(i)) / travel());
                return true;
            case MotionEvent.ACTION_POINTER_UP:
                if (e.getPointerId(e.getActionIndex()) == finger) release();
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                release();
                return true;
            default:
                return true;
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        long now = System.nanoTime();
        float dt = Math.min(0.05f, (now - lastDraw) / 1e9f);
        lastDraw = now;
        boolean busy = animate(dt);

        float radius = radius();
        float dim = isEnabled() ? 1f : 0.5f;
        c.save();
        c.translate(getWidth() / 2f, getHeight() / 2f);
        art.disc(c, 0f, 0f, radius, Palette.alpha(Palette.WHITE, 0.82f * dim));
        art.disc(c, 0f, 0f, radius * 0.93f, Palette.alpha(Palette.SKY, 0.8f * dim));
        for (int k = 0; k < 4; k++) { // where you can push it
            c.save();
            c.rotate(k * 90f);
            float tip = -radius * 0.82f;
            float s = radius * 0.07f;
            int color = Palette.alpha(Palette.BLUE, 0.75f * dim);
            art.line(c, -s, tip + s, 0f, tip, radius * 0.035f, color);
            art.line(c, 0f, tip, s, tip + s, radius * 0.035f, color);
            c.restore();
        }
        // The rim fills with the power sent to the motors
        float power = Math.max(Math.abs(drive.left), Math.abs(drive.right)) / 255f;
        if (power > 0f) {
            float middle = (float) Math.toDegrees(Math.atan2(-y, x));
            art.arc(c, 0f, 0f, radius * 0.965f, middle - 75f * power, 150f * power, radius * 0.07f, Palette.BLUE);
        }
        c.translate(x * travel(), -y * travel());
        c.rotate(angle);
        float k = radius / 145f;
        c.scale(k, k);
        art.box(c, -54f, -44f, 58f, 64f, 14f, Palette.alpha(Palette.INK, 0.18f));
        art.above(c, leftRoll, rightRoll);
        c.restore();
        if (busy) postInvalidateOnAnimation();
    }

    /** Moves the drawing towards the wanted position. False when everything is at rest. */
    private boolean animate(float dt) {
        float follow = Math.min(1f, dt * (finger >= 0 ? 30f : 12f));
        x += (wantedX - x) * follow;
        y += (wantedY - y) * follow;
        leftRoll = (leftRoll + drive.left * dt * 0.3f) % 15f;
        rightRoll = (rightRoll + drive.right * dt * 0.3f) % 15f;
        if (drive.isMoving() && drive.left == -drive.right) {
            angle += Math.signum(drive.left) * 220f * dt; // turns on the spot, like the real one
        } else {
            float turn = drive.isMoving() ? 45f * (drive.left - drive.right) / 255f : 0f;
            angle = (float) Math.IEEEremainder(angle, 360);
            angle += (turn - angle) * Math.min(1f, dt * 10f);
        }
        return drive.isMoving() || Math.abs(x - wantedX) + Math.abs(y - wantedY) > 0.002f || Math.abs(angle) > 0.2f;
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        // The thumb works near the edge: do not let Android read that as "go back"
        if (Build.VERSION.SDK_INT >= 29) {
            setSystemGestureExclusionRects(Collections.singletonList(new Rect(0, 0, r - l, b - t)));
        }
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        if (!enabled) release();
        invalidate();
    }
}
