package com.smarsracer.robot;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * HTTP commands of the ESP32-CAM firmware (app_httpd.cpp): port 80 = orders, port 81 = video.
 *
 * The robot accepts only 7 open connections on port 80 and never closes the forgotten ones. So all the
 * orders go through ONE connection that stays open; it is also faster than opening one for each order.
 */
public class RobotApi {
    private static final int ORDER_PORT = 80;
    private static final int STREAM_PORT = 81;
    private static final int MAX_ANSWER = 64 * 1024;

    private final String host;
    private final UrlOpener opener;
    private Socket socket;
    private InputStream input;

    public RobotApi(String host, UrlOpener opener) {
        this.host = host;
        this.opener = opener;
    }

    /** Sends a GET on port 80 and returns the answer. Throws IOException if the robot does not answer in time. */
    public synchronized String get(String path, int timeoutMs) throws IOException {
        boolean reused = socket != null;
        try {
            return exchange(path, timeoutMs);
        } catch (IOException e) {
            close();
            // The robot restarted or closed the old connection: try once with a new one.
            if (!reused || e instanceof SocketTimeoutException) throw e;
        }
        try {
            return exchange(path, timeoutMs);
        } catch (IOException e) {
            close();
            throw e;
        }
    }

    private String exchange(String path, int timeoutMs) throws IOException {
        if (socket == null) {
            socket = opener.newSocket();
            socket.setTcpNoDelay(true); // send small orders immediately
            socket.connect(new InetSocketAddress(host, ORDER_PORT), timeoutMs);
            input = new BufferedInputStream(socket.getInputStream());
        }
        socket.setSoTimeout(timeoutMs);
        String request = "GET " + path + " HTTP/1.1\r\nHost: " + host + "\r\n\r\n";
        socket.getOutputStream().write(request.getBytes(StandardCharsets.US_ASCII));

        String status = readLine();
        int length = -1;
        String line;
        while (!(line = readLine()).isEmpty()) {
            if (line.regionMatches(true, 0, "Content-Length:", 0, 15)) {
                try {
                    length = Integer.parseInt(line.substring(15).trim());
                } catch (NumberFormatException e) {
                    throw new IOException("Bad answer: " + line);
                }
            }
        }
        if (length > MAX_ANSWER) throw new IOException("Answer too long");
        String body = readBody(length);
        if (length < 0) close(); // the end of the answer was the end of the connection
        if (!status.contains(" 200")) throw new IOException(status + " for " + path);
        return body;
    }

    private String readLine() throws IOException {
        StringBuilder line = new StringBuilder();
        while (true) {
            int b = input.read();
            if (b < 0) throw new EOFException("Connection closed by the robot");
            if (b == '\n') return line.toString();
            if (b != '\r') line.append((char) b);
            if (line.length() > 1024) throw new IOException("Not an HTTP answer");
        }
    }

    /** Reads length bytes, or everything if the length is unknown (-1). */
    private String readBody(int length) throws IOException {
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        while (length < 0 || body.size() < length) {
            int b = input.read();
            if (b < 0) {
                if (length < 0) break;
                throw new EOFException("Connection closed by the robot");
            }
            body.write(b);
            if (body.size() > MAX_ANSWER) throw new IOException("Answer too long");
        }
        return new String(body.toByteArray(), StandardCharsets.UTF_8);
    }

    /** Closes the connection for the orders. The next get() opens a new one. */
    public synchronized void close() {
        if (socket == null) return;
        try {
            socket.close();
        } catch (IOException e) {
            // Already closed
        }
        socket = null;
        input = null;
    }

    public HttpURLConnection openStream() throws IOException {
        HttpURLConnection c = opener.open(new URL("http://" + host + ":" + STREAM_PORT + "/stream"));
        c.setConnectTimeout(2500);
        c.setReadTimeout(4000);
        c.setUseCaches(false);
        c.setRequestProperty("Accept-Encoding", "identity");
        return c;
    }

    /** True if the device at this address is a SMARS robot and not a printer or a router. */
    public boolean isRobot(int timeoutMs) {
        try {
            return get("/status", timeoutMs).contains("\"motor_enabled\"");
        } catch (Exception e) {
            return false;
        } finally {
            close();
        }
    }
}
