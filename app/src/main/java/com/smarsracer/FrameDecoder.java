package com.smarsracer;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

/** Decodes only the newest JPEG: if the phone is late it skips images instead of adding delay. */
class FrameDecoder {
    interface Listener {
        /** Called from the decoder thread. */
        void onFrame(Bitmap image);
    }

    private final Listener listener;
    private final Object lock = new Object();
    private byte[] next; // protected by lock
    private boolean running = true; // protected by lock

    FrameDecoder(Listener listener) {
        this.listener = listener;
    }

    void start() {
        new Thread(this::loop, "robot-decoder").start();
    }

    void offer(byte[] jpeg) {
        synchronized (lock) {
            next = jpeg;
            lock.notifyAll();
        }
    }

    void close() {
        synchronized (lock) {
            running = false;
            lock.notifyAll();
        }
    }

    private void loop() {
        while (true) {
            byte[] jpeg;
            synchronized (lock) {
                try {
                    while (running && next == null) lock.wait();
                } catch (InterruptedException e) {
                    return;
                }
                if (!running) return;
                jpeg = next;
                next = null;
            }
            Bitmap image = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length);
            if (image != null) listener.onFrame(image);
        }
    }
}
