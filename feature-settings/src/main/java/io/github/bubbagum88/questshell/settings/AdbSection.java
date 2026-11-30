package io.github.bubbagum88.questshell.settings;

import android.app.AlertDialog;
import android.content.Context;
import android.widget.LinearLayout;

import java.util.Map;

/** adb over Wi-Fi on a fixed port, through {@code persist.adb.tcp.port} (spec 06). */
final class AdbSection extends RootSection {
    @Override public String title() { return "Wireless adb"; }
    @Override String tool() { return null; }
    @Override String missingToolText() { return ""; }
    @Override String statusCommand() { return RootOptions.ADB_STATUS; }

    @Override
    void fill(Context context, LinearLayout box, Map<String, String> s) {
        boolean on = RootOptions.adbPortSet(s);
        box.addView(Ui.toggle(context, "adb over Wi-Fi on port " + RootOptions.ADB_PORT, on, checked -> {
            if (checked) {
                run(RootOptions.ADB_ON);
                return;
            }
            new AlertDialog.Builder(context)
                    .setMessage("After the next restart adb works over USB only. Turn it off?")
                    .setPositiveButton("Turn off", (d, w) -> run(RootOptions.ADB_OFF))
                    .setNegativeButton("Cancel", (d, w) -> run(RootOptions.ADB_STATUS))
                    .setOnCancelListener(d -> run(RootOptions.ADB_STATUS))
                    .show();
        }));
        box.addView(Ui.text(context, "\nTakes effect at the next restart"
                + (on ? " (now set to " + s.get("port") + ")." : ".")
                + "\nThis is a system setting: it stays if Quest Shell is uninstalled."));
    }
}
