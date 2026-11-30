package io.github.bubbagum88.questshell;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import io.github.bubbagum88.questshell.core.AppCustom;
import io.github.bubbagum88.questshell.core.AppEntry;
import io.github.bubbagum88.questshell.core.AppMenu;
import io.github.bubbagum88.questshell.core.Catalog;
import io.github.bubbagum88.questshell.core.Pins;
import io.github.bubbagum88.questshell.core.Recents;
import io.github.bubbagum88.questshell.core.ShellFeature;
import io.github.bubbagum88.questshell.core.ShellHost;
import io.github.bubbagum88.questshell.core.WindowLaunch;
import io.github.bubbagum88.questshell.core.WindowSize;

import java.util.ArrayList;
import java.util.List;

/**
 * The shell window: stacks the features from {@link Features} and feeds
 * them the app list. On stock Quest firmware it opens as a 2D panel.
 */
public class MainActivity extends Activity implements ShellHost {
    private final Handler main = new Handler(Looper.getMainLooper());
    private List<ShellFeature> features;
    private List<AppEntry> apps = new ArrayList<>();
    private Pins pins;
    private Recents recents;
    private AppCustom custom;
    private int loadGeneration;

    /** Reloads the apps when one is installed, updated or removed. */
    private final BroadcastReceiver packagesChanged = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            reload();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        pins = new Pins(this);
        recents = new Recents(this);
        custom = new AppCustom(this);
        float density = getResources().getDisplayMetrics().density;
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF1E1E1E);
        int pad = Math.round(16 * density);
        root.setPadding(pad, pad, pad, pad);

        features = Features.create();
        for (ShellFeature feature : features) {
            TextView heading = new TextView(this);
            heading.setText(feature.title());
            heading.setTextColor(0xFFFFFFFF);
            heading.setTextSize(18);
            heading.setPadding(0, Math.round(8 * density), 0, Math.round(8 * density));
            root.addView(heading);
            View view = feature.createView(this, root);
            root.addView(view, feature.fillsSpace()
                    ? new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
                    : new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        setContentView(root);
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
        for (ShellFeature feature : features) feature.onShow();
        reload();
    }

    @Override
    protected void onPause() {
        unregisterReceiver(packagesChanged);
        for (ShellFeature feature : features) feature.onHide();
        super.onPause();
    }

    /** Reads the package list off the main thread (icons are slow to load). */
    private void reload() {
        final int generation = ++loadGeneration;
        final Context app = getApplicationContext();
        new Thread(() -> {
            recents.syncFromUsage(app, app.getPackageName());
            List<AppEntry> loaded = Catalog.load(app);
            main.post(() -> {
                if (generation != loadGeneration || isDestroyed()) return;
                apps = loaded;
                refresh();
            });
        }, "catalog").start();
    }

    @Override public Context context() { return this; }

    @Override public Pins pins() { return pins; }

    @Override public Recents recents() { return recents; }

    @Override public AppCustom custom() { return custom; }

    @Override
    public void launch(AppEntry app) {
        try {
            WindowSize size = app.vr ? WindowSize.OWN : custom.windowSize(app.packageName);
            if (size == WindowSize.OWN) startActivity(app.launchIntent);
            else WindowLaunch.open(this, size, app.launchIntent);
            recents.touch(app.packageName);
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, "Couldn't open " + app.label + ": " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void showAppMenu(View anchor, AppEntry app) {
        AppMenu.show(this, anchor, app);
    }

    @Override
    public void refresh() {
        for (ShellFeature feature : features) feature.onAppsChanged(apps);
    }
}
