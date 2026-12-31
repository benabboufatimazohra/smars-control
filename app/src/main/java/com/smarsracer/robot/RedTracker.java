package com.smarsracer.robot;

/** Finds the biggest compact red object in an image: color_detect_control.py without OpenCV. */
public class RedTracker {
    private static final int GRID = 80;
    private static final float MIN_AREA = 0.006f;
    private static final float MIN_FILL = 0.4f;
    private static final float MAX_ASPECT_ERROR = 0.85f;

    private Target last;

    public void reset() {
        last = null;
    }

    /** Returns the red object, or null if there is none. */
    public Target find(int[] pixels, int width, int height) {
        int step = Math.max(1, width / GRID);
        int cols = width / step;
        int rows = height / step;
        if (cols == 0 || rows == 0) return null;

        // 1. Average each small block (removes noise) and keep the red ones.
        boolean[] red = new boolean[cols * rows];
        for (int cy = 0; cy < rows; cy++) {
            for (int cx = 0; cx < cols; cx++) {
                int r = 0, g = 0, b = 0;
                for (int y = cy * step; y < (cy + 1) * step; y++) {
                    for (int x = cx * step; x < (cx + 1) * step; x++) {
                        int p = pixels[y * width + x];
                        r += (p >> 16) & 0xFF;
                        g += (p >> 8) & 0xFF;
                        b += p & 0xFF;
                    }
                }
                int n = step * step;
                red[cy * cols + cx] = isRed(r / n, g / n, b / n);
            }
        }

        // 2. Group neighbouring red blocks and keep the best group.
        boolean[] seen = new boolean[red.length];
        int[] stack = new int[red.length];
        Target best = null;
        float bestScore = 0f;
        for (int start = 0; start < red.length; start++) {
            if (!red[start] || seen[start]) continue;
            int top = 0;
            stack[top++] = start;
            seen[start] = true;
            int count = 0, minX = cols, maxX = 0, minY = rows, maxY = 0;
            while (top > 0) {
                int i = stack[--top];
                int x = i % cols;
                int y = i / cols;
                count++;
                minX = Math.min(minX, x);
                maxX = Math.max(maxX, x);
                minY = Math.min(minY, y);
                maxY = Math.max(maxY, y);
                if (x > 0) top = push(i - 1, red, seen, stack, top);
                if (x < cols - 1) top = push(i + 1, red, seen, stack, top);
                if (y > 0) top = push(i - cols, red, seen, stack, top);
                if (y < rows - 1) top = push(i + cols, red, seen, stack, top);
            }
            int bw = maxX - minX + 1;
            int bh = maxY - minY + 1;
            float area = (float) count / red.length;
            if (area < MIN_AREA) continue;
            if ((float) count / (bw * bh) < MIN_FILL) continue;
            if (Math.abs(1f - (float) bw / bh) > MAX_ASPECT_ERROR) continue;

            Target t = new Target((float) minX / cols, (float) minY / rows, (float) bw / cols, (float) bh / rows, area);
            float score = area;
            if (last != null) { // small bonus for the object we were already following
                float d = (float) Math.hypot(t.centerX() - last.centerX(), t.centerY() - last.centerY());
                score *= 1f + 0.35f * Math.max(0f, 1f - d / 0.15f);
            }
            if (score > bestScore) {
                bestScore = score;
                best = t;
            }
        }
        last = best;
        return best;
    }

    private static int push(int i, boolean[] red, boolean[] seen, int[] stack, int top) {
        if (!red[i] || seen[i]) return top;
        seen[i] = true;
        stack[top] = i;
        return top + 1;
    }

    /** Bright, saturated and close to pure red: hue within 20 degrees of 0. */
    static boolean isRed(int r, int g, int b) {
        int delta = r - Math.min(g, b);
        return r >= 80 && r >= g && r >= b && delta * 2 >= r && Math.abs(g - b) * 3 <= delta;
    }
}
