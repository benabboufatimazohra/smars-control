package com.smarsracer;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.net.wifi.WifiManager;
import android.os.Bundle;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.TextView;
import com.smarsracer.robot.ChaseController;
import com.smarsracer.robot.Drive;
import com.smarsracer.robot.HttpRobot;
import com.smarsracer.robot.Link;
import com.smarsracer.robot.RedTracker;
import com.smarsracer.robot.Robot;
import com.smarsracer.robot.RobotApi;
import com.smarsracer.robot.SimRobot;
import com.smarsracer.robot.Target;
import com.smarsracer.ui.CameraView;
import com.smarsracer.ui.PadView;

/** Driving screen: the camera, the robot to push, STOP, and the "follow red" mode. */
public class DriveActivity extends Activity implements PadView.Listener {
    /** Address of the robot; absent for the simulation. */
    public static final String HOST = "host";
    /** Without a new image for this long the autopilot is blind, so it stops. */
    private static final long BLIND_MS = 600;
    private static final long CAUGHT_MS = 3000;

    private Settings settings;
    private String host;
    private Robot robot;
    private FrameDecoder decoder;
    private WifiManager.WifiLock fastWifi;
    private Link link = Link.OFFLINE;
    private boolean everOnline = false;
    private boolean drivenOnce = false;
    private boolean caught = false;

    private CameraView camera;
    private PadView pad;
    private TextView status;
    private TextView tip;
    private Button follow;

    private final RedTracker tracker = new RedTracker();
    private final ChaseController chase = new ChaseController();
    private int[] pixels = new int[0];
    private volatile boolean chaseOn = false;
    private volatile boolean flip = false;

    private final Runnable blind = () -> {
        if (chaseOn) autopilot(Drive.STOP);
    };
    private final Runnable forgetCaught = () -> {
        caught = false;
        showStatus();
    };

    @SuppressLint("ClickableViewAccessibility") // STOP also has a click listener for TalkBack
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_drive);
        FullScreen.apply(this);
        FullScreen.avoidCameraHole(findViewById(R.id.controls));
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        host = getIntent().getStringExtra(HOST);
        settings = new Settings(this);
        camera = findViewById(R.id.camera);
        pad = findViewById(R.id.pad);
        status = findViewById(R.id.status);
        tip = findViewById(R.id.tip);
        follow = findViewById(R.id.follow);

        camera.setWhole(settings.isWholeImage() && !simulated());
        flip = settings.isFlipCamera() && !simulated();
        pad.setListener(this);
        findViewById(R.id.back).setOnClickListener(v -> finish());
        follow.setOnClickListener(v -> setChase(!chaseOn));
        View stop = findViewById(R.id.stop);
        stop.setOnClickListener(v -> halt());
        stop.setOnTouchListener((v, e) -> { // STOP acts as soon as it is touched, not when the finger leaves
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                halt();
            }
            return false;
        });
    }

    private boolean simulated() {
        return host == null;
    }

    @Override
    protected void onResume() {
        super.onResume();
        everOnline = false;
        camera.setImage(null);
        if (simulated()) {
            robot = new SimRobot((px, w, h) -> onFrame(Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)));
            showLink(new Link(true, 1, true));
        } else {
            showLink(Link.OFFLINE);
            fastWifi = WifiNetworks.fastWifi(this);
            fastWifi.acquire();
            FrameDecoder d = new FrameDecoder(this::onFrame);
            d.start();
            decoder = d;
            RobotApi api = new RobotApi(host, new WifiNetworks(this).openerFor(host));
            robot = new HttpRobot(api, new HttpRobot.Listener() {
                @Override
                public void onJpeg(byte[] jpeg) {
                    d.offer(jpeg);
                }

                @Override
                public void onLink(Link link) {
                    runOnUiThread(() -> showLink(link));
                }
            });
        }
        robot.start();
    }

    @Override
    protected void onPause() {
        super.onPause();
        halt();
        robot.close();
        robot = null;
        if (decoder != null) decoder.close();
        decoder = null;
        if (fastWifi != null) fastWifi.release();
        fastWifi = null;
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) FullScreen.apply(this);
        else halt();
    }

    // ---- orders ----

    /** Motors off; the thumb must be lifted before driving again. */
    private void halt() {
        setChase(false);
        pad.release();
        send(Drive.STOP);
    }

    @Override
    public void onGrab() {
        // Touching the robot always gives the control back to the driver.
        if (chaseOn) setChase(false);
        if (!drivenOnce) {
            drivenOnce = true;
            tip.animate().alpha(0f).setDuration(250).withEndAction(() -> tip.setVisibility(View.INVISIBLE));
        }
    }

    @Override
    public void onDrive(Drive drive) {
        if (!chaseOn) send(drive);
    }

    private void autopilot(Drive drive) {
        pad.show(drive);
        send(drive);
    }

    private void send(Drive d) {
        if (robot == null) return;
        if (simulated()) {
            robot.setDrive(d);
            return;
        }
        // Corrects the wiring of this particular robot (settings)
        int k = settings.isReverseMotors() ? -1 : 1;
        robot.setDrive(settings.isSwapMotors() ? new Drive(d.right * k, d.left * k) : new Drive(d.left * k, d.right * k));
    }

    private void setChase(boolean on) {
        boolean before = chaseOn;
        synchronized (chase) {
            chaseOn = on;
            chase.reset();
            tracker.reset();
        }
        camera.removeCallbacks(blind);
        camera.setTarget(null);
        if (on) {
            caught = false;
            pad.release();
        }
        if (on || before) autopilot(Drive.STOP);
        follow.setText(on ? R.string.follow_stop : R.string.follow);
        follow.setSelected(on);
        showStatus();
    }

    // ---- from the robot ----

    private void showLink(Link newLink) {
        if (newLink.online) everOnline = true;
        link = newLink;
        if (!link.online && chaseOn) setChase(false);
        // Without a link the pad lets go, so the robot cannot jump when the Wi-Fi comes back.
        if (pad.isEnabled() != link.online) pad.setEnabled(link.online);
        follow.setEnabled(link.online);
        camera.setFaded(!link.online);
        showStatus();
    }

    /** One short sentence that says what is happening. */
    private void showStatus() {
        int text;
        if (!link.online) text = everOnline ? R.string.link_lost : R.string.connecting;
        else if (!link.motorsEnabled) text = R.string.motors_off;
        else if (!camera.hasImage()) text = R.string.waiting_camera;
        else if (caught) text = R.string.chase_caught;
        else if (chaseOn) {
            text = chase.getPhase() == ChaseController.Phase.TRACKING ? R.string.chase_tracking : R.string.chase_searching;
        } else text = simulated() ? R.string.simulation_on : R.string.ready;
        String sentence = getString(text);
        if (!sentence.contentEquals(status.getText())) status.setText(sentence);
    }

    /** One camera image, on a background thread. */
    private void onFrame(Bitmap received) {
        Bitmap image = received;
        if (flip) {
            Matrix half = new Matrix();
            half.postRotate(180f);
            image = Bitmap.createBitmap(received, 0, 0, received.getWidth(), received.getHeight(), half, false);
        }
        if (chaseOn) chaseTarget(image);
        final Bitmap shown = image;
        runOnUiThread(() -> {
            if (robot == null) return;
            boolean first = !camera.hasImage();
            camera.setImage(shown);
            if (first) showStatus();
        });
    }

    /** Looks for the red object and asks the autopilot what to do. */
    private void chaseTarget(Bitmap image) {
        synchronized (chase) {
            if (!chaseOn) return;
            int w = image.getWidth();
            int h = image.getHeight();
            if (pixels.length != w * h) pixels = new int[w * h];
            image.getPixels(pixels, 0, w, 0, 0, w, h);
            Target target = tracker.find(pixels, w, h);
            Drive drive = chase.step(target, System.nanoTime() / 1e9);
            ChaseController.Phase phase = chase.getPhase();
            runOnUiThread(() -> showChase(target, phase, drive));
        }
    }

    private void showChase(Target target, ChaseController.Phase phase, Drive drive) {
        if (!chaseOn) return;
        if (phase == ChaseController.Phase.CAUGHT) {
            caught = true;
            setChase(false);
            camera.removeCallbacks(forgetCaught);
            camera.postDelayed(forgetCaught, CAUGHT_MS);
            return;
        }
        camera.setTarget(target);
        autopilot(drive);
        camera.removeCallbacks(blind);
        camera.postDelayed(blind, BLIND_MS);
        showStatus();
    }
}
