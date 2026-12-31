package com.smarsracer.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.util.AttributeSet;
import android.view.View;

/** The robot on the first screen. Its face tells the state of the search. */
public class BuddyView extends View {
    public enum State { SEARCHING, FOUND, MISSING }

    private final RobotArt art = new RobotArt();
    private final long start = System.nanoTime();
    private State state = State.SEARCHING;
    private float stateSince = 0f;

    public BuddyView(Context context, AttributeSet attrs) {
        super(context, attrs);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); // the text beside says the same
    }

    public void setState(State state) {
        this.state = state;
        stateSince = seconds();
        invalidate();
    }

    private float seconds() {
        return (System.nanoTime() - start) / 1e9f;
    }

    @Override
    protected void onDraw(Canvas c) {
        boolean animated = ValueAnimator.areAnimatorsEnabled();
        float t = animated ? seconds() : 0f;
        float since = animated ? t - stateSince : 10f;
        float k = Math.min(getWidth() / 310f, getHeight() / 310f);
        c.save();
        c.translate(getWidth() / 2f, getHeight() / 2f);
        c.scale(k, k);

        // Searching: waves leave the camera, like a Wi-Fi signal
        if (state == State.SEARCHING) {
            for (int i = 0; i < 3; i++) {
                float p = (t * 0.6f + i / 3f) % 1f;
                art.arc(c, 0f, -72f, 60f + p * 80f, 205f, 130f, 5f, Palette.alpha(Palette.BLUE, 0.7f * (1f - p)));
            }
        }
        float jump = 0f;
        if (state == State.FOUND && since < 0.9f) {
            jump = (float) Math.abs(Math.sin(since / 0.45f * Math.PI)) * 26f * (1f - since / 0.9f);
        }
        art.box(c, -122f + jump, 116f, 122f - jump, 130f, 7f, Palette.alpha(Palette.INK, 0.14f));
        c.translate(0f, -jump);

        float look = 0f;
        float blink = 0f;
        RobotArt.Mood mood = RobotArt.Mood.LOOKING;
        if (state == State.SEARCHING) {
            look = (float) Math.sin(t * 2.2f);
            blink = t % 3.4f > 3.25f ? 1f : 0f;
        } else {
            mood = state == State.FOUND ? RobotArt.Mood.HAPPY : RobotArt.Mood.ASLEEP;
            if (state == State.MISSING) c.scale(1f, 1f + 0.012f * (float) Math.sin(t * 1.6f), 0f, 120f);
        }
        art.front(c, mood, look, blink, 0f);
        c.restore();
        if (animated) postInvalidateOnAnimation();
    }
}
