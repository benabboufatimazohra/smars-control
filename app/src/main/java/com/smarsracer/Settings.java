package com.smarsracer;

import android.content.Context;
import android.content.SharedPreferences;

/** Small choices remembered between two drives. */
public class Settings {
    private final SharedPreferences prefs;

    public Settings(Context context) {
        prefs = context.getSharedPreferences("smars", Context.MODE_PRIVATE);
    }

    /** Last address that worked, or null. */
    public String getLastHost() {
        return prefs.getString("host", null);
    }

    public void setLastHost(String host) {
        prefs.edit().putString("host", host).apply();
    }

    public boolean isWholeImage() {
        return prefs.getBoolean("whole", false);
    }

    public boolean isFlipCamera() {
        return prefs.getBoolean("flip", false);
    }

    public boolean isReverseMotors() {
        return prefs.getBoolean("reverse", false);
    }

    public boolean isSwapMotors() {
        return prefs.getBoolean("swap", false);
    }

    public void setWholeImage(boolean on) {
        save("whole", on);
    }

    public void setFlipCamera(boolean on) {
        save("flip", on);
    }

    public void setReverseMotors(boolean on) {
        save("reverse", on);
    }

    public void setSwapMotors(boolean on) {
        save("swap", on);
    }

    private void save(String name, boolean on) {
        prefs.edit().putBoolean(name, on).apply();
    }
}
