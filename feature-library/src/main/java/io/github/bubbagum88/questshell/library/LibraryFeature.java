package io.github.bubbagum88.questshell.library;

import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.CheckBox;
import android.widget.GridView;
import android.widget.LinearLayout;

import io.github.bubbagum88.questshell.core.AppEntry;
import io.github.bubbagum88.questshell.core.ShellFeature;
import io.github.bubbagum88.questshell.core.ShellHost;
import io.github.bubbagum88.questshell.core.Tiles;

import java.util.ArrayList;
import java.util.List;

/** Every launchable app in a grid; system apps only when ticked. */
public final class LibraryFeature implements ShellFeature {
    private final List<AppEntry> all = new ArrayList<>();
    private final List<AppEntry> shown = new ArrayList<>();
    private CheckBox showSystem;
    private BaseAdapter adapter;

    @Override public String title() { return "Library"; }

    @Override public boolean fillsSpace() { return true; }

    @Override
    public View createView(ShellHost host, ViewGroup parent) {
        LinearLayout root = new LinearLayout(parent.getContext());
        root.setOrientation(LinearLayout.VERTICAL);

        showSystem = new CheckBox(parent.getContext());
        showSystem.setText("System apps");
        showSystem.setTextColor(0xFFFFFFFF);
        showSystem.setOnCheckedChangeListener((button, checked) -> filter());
        root.addView(showSystem);

        GridView grid = new GridView(parent.getContext());
        float density = parent.getResources().getDisplayMetrics().density;
        grid.setColumnWidth(Math.round(120 * density));
        grid.setNumColumns(GridView.AUTO_FIT);
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        grid.setVerticalSpacing(Math.round(8 * density));
        adapter = new BaseAdapter() {
            @Override public int getCount() { return shown.size(); }
            @Override public Object getItem(int position) { return shown.get(position); }
            @Override public long getItemId(int position) { return position; }
            @Override public View getView(int position, View convertView, ViewGroup p) {
                return Tiles.bind(convertView, p, shown.get(position));
            }
        };
        grid.setAdapter(adapter);
        grid.setOnItemClickListener((p, view, position, id) -> host.launch(shown.get(position)));
        grid.setOnItemLongClickListener((p, view, position, id) -> {
            host.showAppMenu(view, shown.get(position));
            return true;
        });
        root.addView(grid, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return root;
    }

    @Override
    public void onAppsChanged(List<AppEntry> apps) {
        all.clear();
        all.addAll(apps);
        filter();
    }

    private void filter() {
        shown.clear();
        for (AppEntry app : all) {
            if (showSystem.isChecked() || !app.system) shown.add(app);
        }
        adapter.notifyDataSetChanged();
    }
}
