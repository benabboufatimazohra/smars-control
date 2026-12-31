package com.smarsracer;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.SystemClock;
import com.smarsracer.robot.RobotScanner;
import com.smarsracer.robot.UrlOpener;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.Socket;
import java.net.SocketException;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/** Finds where the robot can be: the Wi-Fi the phone has joined, or the hotspot of the phone itself. */
public class WifiNetworks {
    private static final String[] MOBILE_DATA = {"rmnet", "ccmni", "pdp", "ppp", "tun", "clat", "v4-", "seth", "wwan"};

    private final ConnectivityManager manager;
    private Map<String, Network> known = new HashMap<>();
    private long knownAt = 0;

    public WifiNetworks(Context context) {
        manager = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
    }

    /**
     * If the Wi-Fi has no internet, Android sends traffic to mobile data and the robot becomes
     * unreachable. Binding the connection to the Wi-Fi network avoids that.
     */
    public UrlOpener openerFor(String host) {
        return new UrlOpener() {
            @Override
            public HttpURLConnection open(URL url) throws IOException {
                Network wifi = networks().get(prefix(host));
                return (HttpURLConnection) (wifi != null ? wifi.openConnection(url) : url.openConnection());
            }

            @Override
            public Socket newSocket() throws IOException {
                Network wifi = networks().get(prefix(host));
                return wifi != null ? wifi.getSocketFactory().createSocket() : new Socket();
            }
        };
    }

    /** Joined Wi-Fi networks by address prefix. Refreshed often, because it changes after a reconnection. */
    @SuppressWarnings("deprecation") // getAllNetworks: the simplest way to see a Wi-Fi that has no internet
    private synchronized Map<String, Network> networks() {
        long now = SystemClock.elapsedRealtime();
        if (knownAt != 0 && now - knownAt <= 2000) return known;
        Map<String, Network> map = new HashMap<>();
        for (Network n : manager.getAllNetworks()) {
            NetworkCapabilities abilities = manager.getNetworkCapabilities(n);
            LinkProperties properties = manager.getLinkProperties(n);
            if (abilities == null || properties == null) continue;
            if (!abilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) continue;
            for (LinkAddress a : properties.getLinkAddresses()) {
                if (!(a.getAddress() instanceof Inet4Address)) continue;
                String prefix = prefix(a.getAddress().getHostAddress());
                // Each Network object owns its connections. Keep the old object while the network is the same:
                // a new one every 2 s would leave open connections behind.
                Network old = known.get(prefix);
                map.put(prefix, n.equals(old) ? old : n);
            }
        }
        known = map;
        knownAt = now;
        return map;
    }

    /** Addresses to try, most likely first. */
    public List<String> candidates(String lastHost) {
        LinkedHashSet<String> hosts = new LinkedHashSet<>();
        if (lastHost != null) hosts.add(lastHost);
        hosts.add("192.168.4.1");
        try {
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!n.isUp() || n.isLoopback() || isMobileData(n.getName())) continue;
                for (InetAddress a : Collections.list(n.getInetAddresses())) {
                    if (a instanceof Inet4Address && a.isSiteLocalAddress()) {
                        hosts.addAll(RobotScanner.neighbours(a.getHostAddress()));
                    }
                }
            }
        } catch (SocketException | NullPointerException e) {
            // No network at all: only the usual addresses are tried
        }
        return new ArrayList<>(hosts);
    }

    private static boolean isMobileData(String name) {
        for (String start : MOBILE_DATA) {
            if (name.startsWith(start)) return true;
        }
        return false;
    }

    /** "192.168.1.42" gives "192.168.1". */
    private static String prefix(String host) {
        int dot = host.lastIndexOf('.');
        return dot < 0 ? "" : host.substring(0, dot);
    }

    /** Asks the phone not to put its Wi-Fi to sleep between two orders. Call release() on it when leaving. */
    @SuppressWarnings("deprecation") // HIGH_PERF: the equivalent before Android 10
    static WifiManager.WifiLock fastWifi(Context context) {
        WifiManager wifi = (WifiManager) context.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        int mode = Build.VERSION.SDK_INT >= 29 ? WifiManager.WIFI_MODE_FULL_LOW_LATENCY : WifiManager.WIFI_MODE_FULL_HIGH_PERF;
        WifiManager.WifiLock lock = wifi.createWifiLock(mode, "smars:drive");
        lock.setReferenceCounted(false);
        return lock;
    }
}
