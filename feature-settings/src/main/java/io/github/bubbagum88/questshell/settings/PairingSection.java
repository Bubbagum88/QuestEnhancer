package io.github.bubbagum88.questshell.settings;

import android.content.Context;
import android.widget.Button;
import android.widget.LinearLayout;

import java.util.Map;

/** Pairing a Touch controller with the firmware's {@code pairing_ctl} (spec 06). */
final class PairingSection extends RootSection {
    @Override public String title() { return "Controllers"; }
    @Override String tool() { return "pairing_ctl"; }
    @Override String missingToolText() {
        return "This firmware has no pairing_ctl, so controllers can't be paired from here.";
    }
    @Override String statusCommand() { return "echo ready=1"; }

    @Override
    void fill(Context context, LinearLayout box, Map<String, String> status) {
        box.addView(Ui.text(context, "Put the controller in pairing mode, then press its button. "
                + "Each opens a 15 second pairing window."));
        box.addView(pair(context, "Pair right", true));
        box.addView(pair(context, "Pair left", false));
    }

    private Button pair(Context context, String label, boolean right) {
        Button button = new Button(context);
        button.setText(label);
        button.setAllCaps(false);
        button.setOnClickListener(v -> run(RootOptions.pairCommand(right), 25, true));
        return button;
    }
}
