package io.github.bubbagum88.questshell.dock;

import android.app.AlertDialog;
import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.Switch;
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

/**
 * Pinned apps in the user's order, then recently used ones (spec 02), in a
 * layout and style the user picks (spec 07).
 */
public final class DockFeature implements ShellFeature {
    private static final int MAX_SLOTS = 8;

    private ShellHost host;
    private DockPrefs prefs;
    private DockStyle style;
    private FrameLayout holder;
    private TextView empty;
    private List<AppEntry> apps = new ArrayList<>();

    @Override public String title() { return "Dock"; }

    @Override public boolean fillsSpace() { return false; }

    @Override
    public View createView(ShellHost host, ViewGroup parent) {
        this.host = host;
        Context context = parent.getContext();
        prefs = new DockPrefs(context);
        style = prefs.load();
        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);

        holder = new FrameLayout(context);
        root.addView(holder);

        LinearLayout foot = new LinearLayout(context);
        foot.setOrientation(LinearLayout.HORIZONTAL);
        foot.setGravity(Gravity.CENTER_VERTICAL);
        empty = new TextView(context);
        empty.setText("Nothing pinned. Long-press an app to pin it.");
        empty.setTextColor(0xFFB0B0B0);
        foot.addView(empty, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        foot.addView(slotsSpinner(context));
        Button customize = new Button(context);
        customize.setText("Customize");
        customize.setAllCaps(false);
        customize.setOnClickListener(v -> showCustomize(context));
        foot.addView(customize);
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
        Context context = holder.getContext();
        Map<String, AppEntry> byPackage = new HashMap<>();
        for (AppEntry app : apps) byPackage.put(app.packageName, app);
        List<String> pins = host.pins().list();
        List<View> pinTiles = new ArrayList<>();
        for (String pkg : pins) {
            AppEntry app = byPackage.get(pkg);
            if (app == null) continue;   // not installed now; the pin is kept for a reinstall
            pinTiles.add(tile(app));
        }
        // A pin stays even if the app is hidden (it was pinned on purpose); recents skip hidden apps.
        Set<String> shownRecents = new HashSet<>();
        for (AppEntry app : apps) if (!app.hidden) shownRecents.add(app.packageName);
        List<View> recentTiles = new ArrayList<>();
        for (String pkg : host.recents().visible(pins, shownRecents)) recentTiles.add(tile(byPackage.get(pkg)));
        TextView heading = null;
        if (!recentTiles.isEmpty()) {
            heading = new TextView(context);
            heading.setText("Recent  ");
            heading.setTextColor(0xFFB0B0B0);
            heading.setGravity(Gravity.CENTER_VERTICAL);
        }
        holder.removeAllViews();
        holder.addView(DockLayouts.byId(style.layout).build(context, pinTiles, recentTiles, heading));
        empty.setVisibility(pinTiles.isEmpty() ? View.VISIBLE : View.INVISIBLE);
    }

    private View tile(AppEntry app) {
        View tile = Tiles.bind(null, holder, app);
        Tiles.style(tile, style.size.iconDp, style.size.widthDp, style.names, style.badges);
        tile.setOnClickListener(v -> host.launch(app));
        tile.setOnLongClickListener(v -> {
            host.showAppMenu(v, app);
            return true;
        });
        return tile;
    }

    private void apply(DockStyle next) {
        if (next.equals(style)) return;
        style = next;
        prefs.save(style);
        onAppsChanged(apps);
    }

    private void showCustomize(Context context) {
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(16 * context.getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad, pad, pad);

        List<String> layoutLabels = new ArrayList<>();
        for (DockLayout layout : DockLayouts.ALL) layoutLabels.add(layout.label());
        box.addView(choice(context, "Layout", layoutLabels,
                DockLayouts.ids().indexOf(style.layout),
                i -> apply(style.withLayout(DockLayouts.ALL.get(i).id()))));

        List<String> sizeLabels = new ArrayList<>();
        for (DockStyle.Size size : DockStyle.Size.values()) sizeLabels.add(size.label);
        box.addView(choice(context, "Tile size", sizeLabels, style.size.ordinal(),
                i -> apply(style.withSize(DockStyle.Size.values()[i]))));

        Switch names = toggle(context, "App names", style.names, on -> apply(style.withNames(on)));
        Switch badges = toggle(context, "VR/2D badges", style.badges, on -> apply(style.withBadges(on)));
        box.addView(names);
        box.addView(badges);

        AlertDialog dialog = new AlertDialog.Builder(context)
                .setTitle("Customize dock")
                .setView(box)
                .setPositiveButton("Close", null)
                .setNeutralButton("Reset", (d, w) -> apply(DockStyle.defaults()))
                .create();
        dialog.show();
    }

    private interface IntChoice { void picked(int index); }
    private interface BoolChoice { void changed(boolean on); }

    private static View choice(Context context, String label, List<String> labels, int selected, IntChoice picked) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView text = new TextView(context);
        text.setText(label + "  ");
        row.addView(text);
        Spinner spinner = new Spinner(context);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(context, android.R.layout.simple_spinner_item, labels);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        spinner.setSelection(Math.max(0, selected), false);
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                picked.picked(position);
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
        row.addView(spinner);
        return row;
    }

    private static Switch toggle(Context context, String label, boolean on, BoolChoice changed) {
        Switch view = new Switch(context);
        view.setText(label);
        view.setChecked(on);
        view.setOnCheckedChangeListener((button, checked) -> changed.changed(checked));
        return view;
    }
}
