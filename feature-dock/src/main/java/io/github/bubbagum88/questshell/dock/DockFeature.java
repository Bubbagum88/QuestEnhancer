package io.github.bubbagum88.questshell.dock;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import io.github.bubbagum88.questshell.core.AppEntry;
import io.github.bubbagum88.questshell.core.ShellFeature;
import io.github.bubbagum88.questshell.core.ShellHost;
import io.github.bubbagum88.questshell.core.Tiles;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Pinned apps in the user's order, then recently used ones (spec 02). */
public final class DockFeature implements ShellFeature {
    private static final int MAX_SLOTS = 8;

    private ShellHost host;
    private LinearLayout row;
    private TextView empty;
    private List<AppEntry> apps = new ArrayList<>();

    @Override public String title() { return "Dock"; }

    @Override public boolean fillsSpace() { return false; }

    @Override
    public View createView(ShellHost host, ViewGroup parent) {
        this.host = host;
        Context context = parent.getContext();
        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);

        HorizontalScrollView scroll = new HorizontalScrollView(context);
        row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        scroll.addView(row);
        root.addView(scroll);

        LinearLayout foot = new LinearLayout(context);
        foot.setOrientation(LinearLayout.HORIZONTAL);
        foot.setGravity(Gravity.CENTER_VERTICAL);
        empty = new TextView(context);
        empty.setText("Nothing pinned. Long-press an app to pin it.");
        empty.setTextColor(0xFFB0B0B0);
        foot.addView(empty, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        foot.addView(slotsSpinner(context));
        root.addView(foot);
        return root;
    }

    private Spinner slotsSpinner(Context context) {
        List<String> labels = new ArrayList<>();
        labels.add("No recent apps");
        for (int i = 1; i <= MAX_SLOTS; i++) labels.add(i + " recent");
        Spinner spinner = new Spinner(context);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(context, android.R.layout.simple_spinner_item, labels);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        spinner.setSelection(Math.min(host.recents().slots(), MAX_SLOTS), false);
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                host.recents().setSlots(position);
                onAppsChanged(apps);
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
        return spinner;
    }

    @Override
    public void onAppsChanged(List<AppEntry> apps) {
        this.apps = apps;
        Map<String, AppEntry> byPackage = new HashMap<>();
        for (AppEntry app : apps) byPackage.put(app.packageName, app);
        row.removeAllViews();
        List<String> pins = host.pins().list();
        int pinned = 0;
        for (String pkg : pins) {
            AppEntry app = byPackage.get(pkg);
            if (app == null) continue;   // not installed now; the pin is kept for a reinstall
            row.addView(tile(app));
            pinned++;
        }
        // A pin stays even if the app is hidden (it was pinned on purpose); recents skip hidden apps.
        Set<String> shownRecents = new HashSet<>();
        for (AppEntry app : apps) if (!app.hidden) shownRecents.add(app.packageName);
        List<String> recent = host.recents().visible(pins, shownRecents);
        if (!recent.isEmpty()) {
            TextView divider = new TextView(row.getContext());
            divider.setText(pinned > 0 ? "  |  Recent  " : "Recent  ");
            divider.setTextColor(0xFFB0B0B0);
            row.addView(divider);
            for (String pkg : recent) row.addView(tile(byPackage.get(pkg)));
        }
        empty.setVisibility(pinned == 0 ? View.VISIBLE : View.INVISIBLE);
    }

    private View tile(AppEntry app) {
        View tile = Tiles.bind(null, row, app);
        tile.setOnClickListener(v -> host.launch(app));
        tile.setOnLongClickListener(v -> {
            host.showAppMenu(v, app);
            return true;
        });
        return tile;
    }
}
