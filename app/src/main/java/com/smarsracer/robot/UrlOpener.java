package com.smarsracer.robot;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.Socket;
import java.net.URL;

/** Opens connections to the robot; on Android they are bound to the Wi-Fi network (see WifiNetworks). */
public interface UrlOpener {
    /** For the video. */
    HttpURLConnection open(URL url) throws IOException;

    /** Not connected yet. For the orders. */
    Socket newSocket() throws IOException;
}
