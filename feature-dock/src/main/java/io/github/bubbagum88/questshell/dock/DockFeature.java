package io.github.bubbagum88.questshell.dock;

import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import io.github.bubbagum88.questshell.core.AppEntry;
import io.github.bubbagum88.questshell.core.ShellFeature;
import io.github.bubbagum88.questshell.core.ShellHost;
import io.github.bubbagum88.questshell.core.Tiles;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The pinned apps in a row, in the user's order. */
public final class DockFeature implements ShellFeature {
    private ShellHost host;
    private LinearLayout row;
    private TextView empty;

    @Override public String title() { return "Pinned"; }

    @Override public boolean fillsSpace() { return false; }

    @Override
    public View createView(ShellHost host, ViewGroup parent) {
        this.host = host;
        LinearLayout root = new LinearLayout(parent.getContext());
        root.setOrientation(LinearLayout.VERTICAL);
        HorizontalScrollView scroll = new HorizontalScrollView(parent.getContext());
        row = new LinearLayout(parent.getContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        scroll.addView(row);
        root.addView(scroll);
        empty = new TextView(parent.getContext());
        empty.setText("Nothing pinned. Long-press an app to pin it.");
        empty.setTextColor(0xFFB0B0B0);
        root.addView(empty);
        return root;
    }

    @Override
    public void onAppsChanged(List<AppEntry> apps) {
        Map<String, AppEntry> byPackage = new HashMap<>();
        for (AppEntry app : apps) byPackage.put(app.packageName, app);
        row.removeAllViews();
        for (String pkg : host.pins().list()) {
            AppEntry app = byPackage.get(pkg);
            if (app == null) continue;   // not installed now; the pin is kept for a reinstall
            View tile = Tiles.bind(null, row, app);
            tile.setOnClickListener(v -> host.launch(app));
            tile.setOnLongClickListener(v -> {
                host.showAppMenu(v, app);
                return true;
            });
            row.addView(tile);
        }
        empty.setVisibility(row.getChildCount() == 0 ? View.VISIBLE : View.GONE);
    }
}
