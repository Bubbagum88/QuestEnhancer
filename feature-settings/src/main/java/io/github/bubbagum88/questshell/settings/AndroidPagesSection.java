package io.github.bubbagum88.questshell.settings;

import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Toast;

/**
 * Android's real settings pages, by explicit component (spec 05). An explicit
 * component skips VrShell's relay of android.settings actions to Meta's pages.
 */
final class AndroidPagesSection implements SettingsSection {
    private static final String SETTINGS = "com.android.settings";
    private static final String[][] PAGES = {
            {"Developer options", "com.android.settings.Settings$DevelopmentSettingsDashboardActivity"},
            {"Apps", "com.android.settings.Settings$ManageApplicationsActivity"},
            {"Date & time", "com.android.settings.Settings$DateTimeSettingsActivity"},
    };

    @Override public String title() { return "Android settings"; }

    @Override
    public View createView(Context context) {
        LinearLayout box = Ui.column(context);
        box.addView(Ui.text(context, "Android's own pages, not Meta's."));
        for (String[] page : PAGES) {
            Button button = new Button(context);
            button.setText(page[0]);
            button.setAllCaps(false);
            button.setOnClickListener(v -> open(context, page[0], page[1]));
            box.addView(button);
        }
        return box;
    }

    private static void open(Context context, String name, String activity) {
        Intent intent = new Intent(Intent.ACTION_MAIN)
                .setComponent(new ComponentName(SETTINGS, activity))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            context.startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(context, "Couldn't open " + name + " here", Toast.LENGTH_LONG).show();
        }
    }
}
