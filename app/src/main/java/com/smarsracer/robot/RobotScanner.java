package com.smarsracer.robot;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/** Finds the robot on the Wi-Fi, so nobody has to read its IP address in the Serial Monitor. */
public class RobotScanner {
    /** Gives the way to reach an address (Wi-Fi or hotspot). */
    public interface OpenerFor {
        UrlOpener get(String host);
    }

    private final OpenerFor openerFor;
    private volatile boolean cancelled = false;

    public RobotScanner(OpenerFor openerFor) {
        this.openerFor = openerFor;
    }

    public void cancel() {
        cancelled = true;
    }

    /** Address of the first robot that answers, or null. Call it from a background thread. */
    public String scan(List<String> hosts) {
        AtomicReference<String> found = new AtomicReference<>();
        ExecutorService pool = Executors.newFixedThreadPool(48);
        for (String host : hosts) {
            pool.execute(() -> {
                if (cancelled || found.get() != null) return;
                if (new RobotApi(host, openerFor.get(host)).isRobot(1200)) found.compareAndSet(null, host);
            });
        }
        pool.shutdown();
        try {
            while (!pool.awaitTermination(50, TimeUnit.MILLISECONDS)) {
                if (cancelled || found.get() != null) break;
            }
        } catch (InterruptedException e) {
            cancelled = true;
        }
        pool.shutdownNow();
        return cancelled ? null : found.get();
    }

    /** The 253 other addresses that share the first three numbers with ownIp. */
    public static List<String> neighbours(String ownIp) {
        String prefix = ownIp.substring(0, ownIp.lastIndexOf('.') + 1);
        List<String> hosts = new ArrayList<>();
        for (int i = 1; i <= 254; i++) {
            if (!ownIp.equals(prefix + i)) hosts.add(prefix + i);
        }
        return hosts;
    }
}
