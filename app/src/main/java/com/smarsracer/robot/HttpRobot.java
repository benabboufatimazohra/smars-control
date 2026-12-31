package com.smarsracer.robot;

import java.net.HttpURLConnection;

/**
 * The link with the robot. Two threads:
 * - orders: always sends the LATEST order and repeats it, because the firmware cuts the motors
 *   when it hears nothing for 600 ms (MOTOR_COMMAND_TIMEOUT_MS);
 * - video: reads the camera stream and reconnects by itself.
 */
public class HttpRobot implements Robot {
    /** Called from background threads. */
    public interface Listener {
        void onJpeg(byte[] jpeg);

        void onLink(Link link);
    }

    private static final long MIN_GAP_MS = 40;
    private static final long REPEAT_MS = 110;
    private static final long IDLE_MS = 200;
    private static final long STATUS_PERIOD_MS = 1000;
    /** A Wi-Fi hiccup is not a lost link: wait this long without any answer before saying so. */
    private static final long LOST_MS = 3000;

    private final RobotApi api;
    private final Listener listener;
    private final Object lock = new Object();
    private Drive target = Drive.STOP; // protected by lock

    private volatile boolean running = false;
    private volatile HttpURLConnection stream;

    public HttpRobot(RobotApi api, Listener listener) {
        this.api = api;
        this.listener = listener;
    }

    @Override
    public void start() {
        if (running) return;
        running = true;
        new Thread(this::orderLoop, "robot-orders").start();
        new Thread(this::videoLoop, "robot-video").start();
    }

    @Override
    public void setDrive(Drive drive) {
        synchronized (lock) {
            if (!drive.equals(target)) {
                target = drive;
                lock.notifyAll();
            }
        }
    }

    /** Stops the motors and releases the connection. */
    @Override
    public void close() {
        running = false;
        synchronized (lock) {
            target = Drive.STOP;
            lock.notifyAll();
        }
        // disconnect() can touch the network, which Android forbids on the UI thread
        final HttpURLConnection s = stream;
        if (s == null) return;
        new Thread(() -> {
            try {
                s.disconnect();
            } catch (Exception e) {
                // Already closed
            }
        }).start();
    }

    private void orderLoop() {
        Drive lastSent = null;
        int stopsToSend = 2;
        int failures = 0;
        Link link = Link.OFFLINE;
        float latency = 0f;
        long lastTalk = 0;

        while (running) {
            Drive drive;
            synchronized (lock) {
                drive = target;
            }
            if (drive.isMoving()) stopsToSend = 2;

            long t0 = System.nanoTime();
            boolean talked = false;
            boolean motors = link.motorsEnabled;
            try {
                int timeout = link.online ? 1000 : 1500;
                if (drive.isMoving() || stopsToSend > 0) {
                    api.get(drive.path(), timeout);
                    talked = true;
                    if (!drive.isMoving()) stopsToSend--;
                } else if (millis() - lastTalk >= STATUS_PERIOD_MS || !link.online) {
                    motors = !api.get("/status", timeout).contains("\"motor_enabled\":false");
                    talked = true;
                }
                lastSent = drive;
                if (talked) {
                    float ms = (System.nanoTime() - t0) / 1_000_000f;
                    latency = latency == 0f ? ms : latency * 0.8f + ms * 0.2f;
                    lastTalk = millis();
                    failures = 0;
                }
            } catch (Exception e) { // whatever goes wrong with the network, never crash while driving
                failures++;
                lastSent = null;
            }

            Link newLink = link;
            if (talked) newLink = new Link(true, Math.max(1, (int) latency), motors);
            else if (failures > 0 && millis() - lastTalk > LOST_MS) newLink = new Link(false, 0, link.motorsEnabled);
            if (!newLink.sameAs(link) && running) {
                link = newLink;
                listener.onLink(newLink);
            }

            sleep(failures > 0 ? 150 : MIN_GAP_MS);
            synchronized (lock) {
                if (running && target.equals(lastSent)) {
                    try {
                        lock.wait(target.isMoving() ? REPEAT_MS : IDLE_MS);
                    } catch (InterruptedException e) {
                        running = false;
                    }
                }
            }
        }

        // Leaving: motors off, whatever happened before.
        for (int i = 0; i < 2; i++) {
            try {
                api.get("/stop", 600);
            } catch (Exception e) {
                // The robot's own 600 ms safety takes over.
            }
        }
        api.close();
    }

    private void videoLoop() {
        while (running) {
            HttpURLConnection c = null;
            try {
                c = api.openStream();
                stream = c;
                MjpegReader reader = new MjpegReader(c.getInputStream());
                while (running) listener.onJpeg(reader.next());
            } catch (Exception e) {
                // Camera not ready or Wi-Fi lost: try again below. disconnect() from close()
                // may surface as something other than an IOException.
            } finally {
                stream = null;
                if (c != null) c.disconnect();
            }
            if (running) sleep(700);
        }
    }

    private static long millis() {
        return System.nanoTime() / 1_000_000;
    }

    private void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            running = false;
        }
    }
}
