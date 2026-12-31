package com.smarsracer;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;
import com.smarsracer.robot.RobotScanner;
import com.smarsracer.ui.BuddyView;

/** First screen: finds the robot by itself, then one tap to drive. */
public class MainActivity extends Activity {
    private Settings settings;
    private RobotScanner scanner;
    /** Address of the robot, or null while it is not found. */
    private String host;

    private BuddyView buddy;
    private TextView title;
    private TextView hint;
    private Button main;
    private Button address;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        FullScreen.apply(this);
        FullScreen.avoidCameraHole(findViewById(R.id.content));
        settings = new Settings(this);
        buddy = findViewById(R.id.buddy);
        title = findViewById(R.id.title);
        hint = findViewById(R.id.hint);
        main = findViewById(R.id.main);
        address = findViewById(R.id.address);

        main.setOnClickListener(v -> {
            if (host != null) drive(host);
            else search();
        });
        address.setOnClickListener(v -> askAddress());
        findViewById(R.id.simulation).setOnClickListener(v -> drive(null));
        findViewById(R.id.settings).setOnClickListener(v -> showSettings());
    }

    @Override
    protected void onStart() {
        super.onStart();
        search();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (scanner != null) scanner.cancel();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) FullScreen.apply(this);
    }

    private void search() {
        if (scanner != null) scanner.cancel();
        show(BuddyView.State.SEARCHING, null);
        WifiNetworks networks = new WifiNetworks(this);
        RobotScanner current = new RobotScanner(networks::openerFor);
        scanner = current;
        new Thread(() -> {
            String found = current.scan(networks.candidates(settings.getLastHost()));
            runOnUiThread(() -> {
                if (scanner != current || isDestroyed()) return;
                if (found != null) settings.setLastHost(found);
                show(found != null ? BuddyView.State.FOUND : BuddyView.State.MISSING, found);
            });
        }, "robot-search").start();
    }

    private void show(BuddyView.State state, String found) {
        host = found;
        buddy.setState(state);
        boolean missing = state == BuddyView.State.MISSING;
        boolean searching = state == BuddyView.State.SEARCHING;
        title.setText(searching ? R.string.searching : missing ? R.string.missing : R.string.found);
        hint.setText(searching ? R.string.searching_hint : missing ? R.string.missing_hint : R.string.found_hint);
        main.setText(missing ? R.string.search_again : R.string.drive);
        main.setEnabled(!searching);
        address.setVisibility(missing ? View.VISIBLE : View.GONE);
    }

    /** Corrections for the way this particular robot was assembled. */
    private void showSettings() {
        String[] labels = {
                getString(R.string.set_reverse), getString(R.string.set_swap),
                getString(R.string.set_flip), getString(R.string.set_whole),
        };
        boolean[] values = {
                settings.isReverseMotors(), settings.isSwapMotors(), settings.isFlipCamera(), settings.isWholeImage(),
        };
        new AlertDialog.Builder(this)
                .setTitle(R.string.settings)
                .setMultiChoiceItems(labels, values, (dialog, which, on) -> {
                    if (which == 0) settings.setReverseMotors(on);
                    else if (which == 1) settings.setSwapMotors(on);
                    else if (which == 2) settings.setFlipCamera(on);
                    else settings.setWholeImage(on);
                })
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }

    @SuppressWarnings("deprecation") // SOFT_INPUT_ADJUST_RESIZE: still needed before Android 11
    private void askAddress() {
        EditText field = new EditText(this);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        field.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_ACTION_DONE);
        field.setHint("192.168.1.42");
        field.setSingleLine();
        if (settings.getLastHost() != null) field.setText(settings.getLastHost());
        field.setSelection(field.length());

        int margin = (int) (24 * getResources().getDisplayMetrics().density);
        FrameLayout box = new FrameLayout(this);
        box.setPadding(margin, 0, margin, 0);
        box.addView(field);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.type_address)
                .setMessage(R.string.address_help)
                .setView(box)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.drive, (d, which) -> {
                    String typed = cleanAddress(field.getText().toString());
                    if (typed == null) {
                        Toast.makeText(this, R.string.bad_address, Toast.LENGTH_LONG).show();
                    } else {
                        settings.setLastHost(typed);
                        drive(typed);
                    }
                })
                .create();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        dialog.show();
    }

    /** @param robot address of the robot, or null for the simulation */
    private void drive(String robot) {
        if (scanner != null) scanner.cancel();
        startActivity(new Intent(this, DriveActivity.class).putExtra(DriveActivity.HOST, robot));
    }

    /** Accepts "192.168.1.42", " http://192.168.1.42/ ", "192.168.1.42:81/stream"; null if it is not an address. */
    static String cleanAddress(String typed) {
        String host = typed.trim();
        if (host.startsWith("http://")) host = host.substring(7);
        host = host.split("[/:]", 2)[0];
        String[] parts = host.split("\\.", -1);
        if (parts.length != 4) return null;
        for (String part : parts) {
            if (!part.matches("[0-9]{1,3}") || Integer.parseInt(part) > 255) return null;
        }
        return host;
    }
}
