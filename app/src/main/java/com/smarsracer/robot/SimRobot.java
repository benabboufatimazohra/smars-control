package com.smarsracer.robot;

/** A robot that exists only in the phone: a room with a red ball, seen by a simulated camera. */
public class SimRobot implements Robot {
    /** Called from the simulation thread. */
    public interface Listener {
        void onPixels(int[] pixels, int width, int height);
    }

    public static final int WIDTH = 320;
    public static final int HEIGHT = 240;
    private static final float FOCAL = 260f;
    private static final float HORIZON = 92f;
    private static final float CAMERA_HEIGHT = 0.12f;
    private static final float ROOM = 2f; // metres from the centre to each wall
    private static final float BALL = 0.14f; // radius; the tracker ignores objects that look too small
    private static final float[][] BALL_PLACES = {{0.5f, 1.1f}, {-1.2f, 0.6f}, {-0.7f, -1.2f}, {1.2f, -0.8f}};

    private final Listener listener;
    private volatile boolean running = false;
    private volatile Drive drive = Drive.STOP;

    private float x = 0f;
    private float y = -1f;
    private float heading = 0f; // 0 = towards +y, positive = right
    private int ballPlace = 0;
    private float resting = 0f;

    public SimRobot(Listener listener) {
        this.listener = listener;
    }

    @Override
    public void start() {
        running = true;
        new Thread(() -> {
            while (running) {
                step(0.04f);
                listener.onPixels(render(), WIDTH, HEIGHT);
                try {
                    Thread.sleep(40);
                } catch (InterruptedException e) {
                    running = false;
                }
            }
        }, "robot-simulation").start();
    }

    @Override
    public void setDrive(Drive drive) {
        this.drive = drive;
    }

    @Override
    public void close() {
        running = false;
    }

    /** Moves the robot during dt seconds. */
    void step(float dt) {
        float left = motor(drive.left);
        float right = motor(drive.right);
        heading += (left - right) * 1.6f * dt;
        float ahead = (left + right) / 2 * 0.7f * dt;
        x = DriveMath.clamp(x + (float) Math.sin(heading) * ahead, -ROOM + 0.2f, ROOM - 0.2f);
        y = DriveMath.clamp(y + (float) Math.cos(heading) * ahead, -ROOM + 0.2f, ROOM - 0.2f);

        // Once the robot has reached the ball, the ball goes and hides somewhere else
        double gap = Math.hypot(ballX() - x, ballY() - y);
        resting = gap < 0.5 && !drive.isMoving() ? resting + dt : 0f;
        if (resting > 1.5f || gap < 0.24) {
            ballPlace = (ballPlace + 1) % BALL_PLACES.length;
            resting = 0f;
        }
    }

    /** Below 100 the real motors only hum. */
    private static float motor(int pwm) {
        return Math.abs(pwm) < 100 ? 0f : pwm / 255f;
    }

    private float ballX() {
        return BALL_PLACES[ballPlace][0];
    }

    private float ballY() {
        return BALL_PLACES[ballPlace][1];
    }

    /** The image of the camera, one ray per pixel. */
    int[] render() {
        int[] out = new int[WIDTH * HEIGHT];
        float sin = (float) Math.sin(heading);
        float cos = (float) Math.cos(heading);
        for (int col = 0; col < WIDTH; col++) {
            float side = (col - WIDTH / 2f) / FOCAL;
            float dx = sin + cos * side;
            float dy = cos - sin * side;
            float wallX = dx == 0 ? 1e9f : ((dx > 0 ? ROOM : -ROOM) - x) / dx;
            float wallY = dy == 0 ? 1e9f : ((dy > 0 ? ROOM : -ROOM) - y) / dy;
            float wall = Math.min(wallX, wallY);
            float foot = HORIZON + CAMERA_HEIGHT * FOCAL / wall;
            float skirting = foot - 0.07f * FOCAL / wall;
            for (int row = 0; row < HEIGHT; row++) {
                int color;
                if (row < skirting) {
                    color = wallX < wallY ? 0xFFC3D0EC : 0xFFD3DEF5;
                } else if (row < foot) {
                    color = 0xFFF4F7FF;
                } else {
                    float far = CAMERA_HEIGHT * FOCAL / (row + 0.5f - HORIZON);
                    int tile = (int) Math.floor((x + dx * far) / 0.4f) + (int) Math.floor((y + dy * far) / 0.4f);
                    color = (tile & 1) == 0 ? 0xFF93A6D3 : 0xFFA6B7DF;
                }
                out[row * WIDTH + col] = color;
            }
        }
        drawBall(out, sin, cos);
        return out;
    }

    private void drawBall(int[] out, float sin, float cos) {
        float bx = ballX() - x;
        float by = ballY() - y;
        float depth = bx * sin + by * cos;
        if (depth < 0.1f) return;
        float cx = WIDTH / 2f + (bx * cos - by * sin) / depth * FOCAL;
        float cy = HORIZON + (CAMERA_HEIGHT - BALL) / depth * FOCAL;
        float radius = BALL / depth * FOCAL;
        for (int row = Math.max(0, (int) (cy - radius)); row < Math.min(HEIGHT, cy + radius * 1.12f); row++) {
            for (int col = Math.max(0, (int) (cx - radius)); col < Math.min(WIDTH, cx + radius); col++) {
                float u = (col - cx) / radius;
                float v = (row - cy) / radius;
                int i = row * WIDTH + col;
                if (u * u + v * v < 1f) {
                    boolean lit = Math.hypot(u + 0.25f, v + 0.25f) < 0.75f;
                    out[i] = lit ? 0xFFD8283A : 0xFFC01E30;
                } else if (u * u + (v - 1f) * (v - 1f) * 60f < 0.7f) {
                    out[i] = 0xFF7084B5; // shadow on the floor
                }
            }
        }
    }
}
