package io.github.bubbagum88.questshell.settings;

import android.app.AlertDialog;
import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import io.github.bubbagum88.questshell.core.AppEntry;
import io.github.bubbagum88.questshell.core.ShellFeature;
import io.github.bubbagum88.questshell.core.ShellHost;

import java.util.Arrays;
import java.util.List;

/**
 * Settings, batches 1 and 2 (specs 05 and 06): one button per section; each opens on its
 * own. A section can be dropped by removing its line in {@link #SECTIONS}.
 */
public final class SettingsFeature implements ShellFeature {
    private static final List<SettingsSection> SECTIONS = Arrays.asList(
            new BrightnessSection(),
            new StorageSection(),
            new AndroidPagesSection(),
            new LedSection(),
            new BacklightSection(),
            new PairingSection(),
            new AdbSection(),
            new TelemetrySection());

    @Override public String title() { return "Settings"; }

    @Override public boolean fillsSpace() { return false; }

    @Override
    public View createView(ShellHost host, ViewGroup parent) {
        Context context = parent.getContext();
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        for (SettingsSection section : SECTIONS) {
            Button button = new Button(context);
            button.setText(section.title());
            button.setAllCaps(false);
            button.setOnClickListener(v -> open(context, section));
            row.addView(button);
        }
        HorizontalScrollView scroll = new HorizontalScrollView(context);
        scroll.addView(row);
        return scroll;
    }

    private static void open(Context context, SettingsSection section) {
        ScrollView scroll = new ScrollView(context);
        scroll.addView(section.createView(context));
        new AlertDialog.Builder(context)
                .setTitle(section.title())
                .setView(scroll)
                .setPositiveButton("Close", null)
                .show();
    }

    @Override public void onAppsChanged(List<AppEntry> apps) {}
}
