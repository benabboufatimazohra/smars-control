package com.smarsracer.robot;

import java.io.BufferedInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;

/** Cuts the multipart/x-mixed-replace stream of the ESP32-CAM into JPEG images. */
public class MjpegReader {
    private static final int MAX_FRAME = 2 * 1024 * 1024;
    private static final String LENGTH = "content-length:";

    private final InputStream input;

    public MjpegReader(InputStream input) {
        this.input = new BufferedInputStream(input, 16 * 1024);
    }

    /** Next JPEG image. Blocks until it is complete, throws IOException when the stream ends. */
    public byte[] next() throws IOException {
        int length = -1;
        while (true) {
            String line = readLine();
            if (line.isEmpty()) {
                if (length > 0) return readFully(length);
            } else if (line.regionMatches(true, 0, LENGTH, 0, LENGTH.length())) {
                try {
                    length = Integer.parseInt(line.substring(LENGTH.length()).trim());
                } catch (NumberFormatException e) {
                    length = -1;
                }
                if (length > MAX_FRAME) throw new IOException("Frame too large: " + length);
            }
        }
    }

    private String readLine() throws IOException {
        StringBuilder line = new StringBuilder();
        while (true) {
            int b = input.read();
            if (b < 0) throw new EOFException("Stream closed");
            if (b == '\n') return line.toString();
            if (b != '\r') line.append((char) b);
            if (line.length() > 1024) throw new IOException("Not an MJPEG stream");
        }
    }

    private byte[] readFully(int n) throws IOException {
        byte[] data = new byte[n];
        int done = 0;
        while (done < n) {
            int r = input.read(data, done, n - done);
            if (r < 0) throw new EOFException("Stream closed");
            done += r;
        }
        return data;
    }
}
