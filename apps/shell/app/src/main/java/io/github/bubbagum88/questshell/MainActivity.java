package io.github.bubbagum88.questshell;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.CheckBox;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Library and pins in one 2D window. On stock Quest firmware the shell
 * shows it as a panel like any other 2D app.
 */
public class MainActivity extends Activity {
    private static final int MENU_PIN = 1;
    private static final int MENU_LEFT = 2;
    private static final int MENU_RIGHT = 3;
    private static final int MENU_INFO = 4;
    private static final int MENU_UNINSTALL = 5;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final List<AppEntry> shown = new ArrayList<>();
    private final Map<String, AppEntry> byPackage = new HashMap<>();
    private Pins pins;
    private LinearLayout pinRow;
    private TextView pinsEmpty;
    private TextView libraryTitle;
    private CheckBox showSystem;
    private TileAdapter adapter;
    private List<AppEntry> all = new ArrayList<>();
    private int loadGeneration;

    /** Reloads the Library when an app is installed, updated or removed. */
    private final BroadcastReceiver packagesChanged = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            reload();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        pins = new Pins(this);
        pinRow = findViewById(R.id.pins);
        pinsEmpty = findViewById(R.id.pins_empty);
        libraryTitle = findViewById(R.id.library_title);
        showSystem = findViewById(R.id.show_system);
        showSystem.setOnCheckedChangeListener((button, checked) -> refreshViews());

        GridView grid = findViewById(R.id.grid);
        adapter = new TileAdapter();
        grid.setAdapter(adapter);
        grid.setOnItemClickListener((parent, view, position, id) -> launch(shown.get(position)));
        grid.setOnItemLongClickListener((parent, view, position, id) -> {
            showMenu(view, shown.get(position));
            return true;
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_PACKAGE_ADDED);
        filter.addAction(Intent.ACTION_PACKAGE_REMOVED);
        filter.addAction(Intent.ACTION_PACKAGE_CHANGED);
        filter.addDataScheme("package");
        registerReceiver(packagesChanged, filter);
        reload();
    }

    @Override
    protected void onPause() {
        unregisterReceiver(packagesChanged);
        super.onPause();
    }

    /** Reads the package list off the main thread (icons are slow to load). */
    private void reload() {
        final int generation = ++loadGeneration;
        final Context app = getApplicationContext();
        new Thread(() -> {
            List<AppEntry> loaded = Catalog.load(app);
            main.post(() -> {
                if (generation != loadGeneration || isDestroyed()) return;
                all = loaded;
                byPackage.clear();
                for (AppEntry e : loaded) byPackage.put(e.packageName, e);
                refreshViews();
            });
        }, "catalog").start();
    }

    private void refreshViews() {
        shown.clear();
        for (AppEntry e : all) {
            if (showSystem.isChecked() || !e.system) shown.add(e);
        }
        libraryTitle.setText("Library (" + shown.size() + ")");
        adapter.notifyDataSetChanged();

        pinRow.removeAllViews();
        int count = 0;
        for (String pkg : pins.list()) {
            AppEntry e = byPackage.get(pkg);
            if (e == null) continue;   // not installed now; the pin is kept for a reinstall
            View tile = bindTile(null, pinRow, e);
            tile.setOnClickListener(v -> launch(e));
            tile.setOnLongClickListener(v -> {
                showMenu(v, e);
                return true;
            });
            pinRow.addView(tile);
            count++;
        }
        pinsEmpty.setVisibility(count == 0 ? View.VISIBLE : View.GONE);
    }

    private void launch(AppEntry e) {
        try {
            startActivity(e.launchIntent);
        } catch (ActivityNotFoundException | SecurityException ex) {
            Toast.makeText(this, "Couldn't open " + e.label + ": " + ex.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void showMenu(View anchor, AppEntry e) {
        PopupMenu popup = new PopupMenu(this, anchor);
        Menu menu = popup.getMenu();
        boolean pinned = pins.contains(e.packageName);
        menu.add(Menu.NONE, MENU_PIN, Menu.NONE, pinned ? "Unpin" : "Pin");
        if (pinned) {
            menu.add(Menu.NONE, MENU_LEFT, Menu.NONE, "Move left");
            menu.add(Menu.NONE, MENU_RIGHT, Menu.NONE, "Move right");
        }
        menu.add(Menu.NONE, MENU_INFO, Menu.NONE, "App info");
        if (!e.system) menu.add(Menu.NONE, MENU_UNINSTALL, Menu.NONE, "Uninstall");
        popup.setOnMenuItemClickListener(item -> {
            switch (item.getItemId()) {
                case MENU_PIN:
                    if (pinned) pins.remove(e.packageName); else pins.add(e.packageName);
                    refreshViews();
                    return true;
                case MENU_LEFT:
                    pins.move(e.packageName, -1);
                    refreshViews();
                    return true;
                case MENU_RIGHT:
                    pins.move(e.packageName, 1);
                    refreshViews();
                    return true;
                case MENU_INFO:
                    open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", e.packageName, null)));
                    return true;
                case MENU_UNINSTALL:
                    open(new Intent(Intent.ACTION_DELETE, Uri.fromParts("package", e.packageName, null)));
                    return true;
                default:
                    return false;
            }
        });
        popup.show();
    }

    private void open(Intent intent) {
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException ex) {
            Toast.makeText(this, "Not available on this device: " + intent.getAction(), Toast.LENGTH_LONG).show();
        }
    }

    private View bindTile(View convertView, ViewGroup parent, AppEntry e) {
        View tile = convertView != null ? convertView
                : LayoutInflater.from(this).inflate(R.layout.tile, parent, false);
        ((ImageView) tile.findViewById(R.id.icon)).setImageDrawable(e.icon);
        ((TextView) tile.findViewById(R.id.label)).setText(e.label);
        ((TextView) tile.findViewById(R.id.kind)).setText(e.vr ? "VR" : "2D");
        return tile;
    }

    private final class TileAdapter extends BaseAdapter {
        @Override public int getCount() { return shown.size(); }
        @Override public Object getItem(int position) { return shown.get(position); }
        @Override public long getItemId(int position) { return position; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            return bindTile(convertView, parent, shown.get(position));
        }
    }
}
