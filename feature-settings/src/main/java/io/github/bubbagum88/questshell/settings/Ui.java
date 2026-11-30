package io.github.bubbagum88.questshell.settings;

import android.content.Context;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Small view helpers shared by the sections. */
final class Ui {
    private Ui() {}

    static LinearLayout column(Context context) {
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(16 * context.getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad, pad, pad);
        return box;
    }

    static TextView text(Context context, String text) {
        TextView view = new TextView(context);
        view.setText(text);
        view.setTextIsSelectable(true);
        return view;
    }
}
