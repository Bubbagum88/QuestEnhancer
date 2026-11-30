package io.github.bubbagum88.questshell.quicksettings;

import android.bluetooth.BluetoothAdapter;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.ContentObserver;
import android.media.AudioManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.wifi.WifiManager;
import android.os.BatteryManager;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;

import io.github.bubbagum88.questshell.core.AppEntry;
import io.github.bubbagum88.questshell.core.ShellFeature;
import io.github.bubbagum88.questshell.core.ShellHost;

import java.util.List;

/**
 * Clock, battery, media volume, Wi-Fi and Bluetooth (spec 03, plain-Android
 * parts only). Wi-Fi and Bluetooth are status plus a shortcut: an app
 * targeting Android 10 can't switch them itself.
 */
public final class QuickSettingsFeature implements ShellFeature {
    private Context context;
    private AudioManager audio;
    private TextView battery, wifi, bluetooth;
    private SeekBar volume;
    private boolean userDragging;
    private boolean listening;

    private final BroadcastReceiver changes = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent intent) {
            if (Intent.ACTION_BATTERY_CHANGED.equals(intent.getAction())) showBattery(intent);
            else showRadios();
        }
    };

    /** Volume keys write the new level to Settings.System; follow it there. */
    private final ContentObserver volumeObserver = new ContentObserver(new Handler(Looper.getMainLooper())) {
        @Override
        public void onChange(boolean selfChange) {
            showVolume();
        }
    };

    @Override public String title() { return "Quick settings"; }

    @Override public boolean fillsSpace() { return false; }

    @Override
    public View createView(ShellHost host, ViewGroup parent) {
        context = parent.getContext();
        audio = context.getSystemService(AudioManager.class);
        float density = context.getResources().getDisplayMetrics().density;
        int gap = Math.round(16 * density);

        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        TextClock clock = new TextClock(context);
        clock.setFormat12Hour("h:mm a");
        clock.setFormat24Hour("HH:mm");
        style(clock);
        row.addView(clock);

        battery = label(row, gap);

        TextView volumeLabel = label(row, gap);
        volumeLabel.setText("Volume");
        volume = new SeekBar(context);
        volume.setMax(100);
        volume.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (!fromUser) return;
                int max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
                audio.setStreamVolume(AudioManager.STREAM_MUSIC,
                        StatusText.volumeIndex(progress, max), 0);
            }
            @Override public void onStartTrackingTouch(SeekBar bar) { userDragging = true; }
            @Override public void onStopTrackingTouch(SeekBar bar) { userDragging = false; showVolume(); }
        });
        row.addView(volume, new LinearLayout.LayoutParams(Math.round(200 * density),
                ViewGroup.LayoutParams.WRAP_CONTENT));

        wifi = label(row, gap);
        row.addView(shortcut("Wi-Fi settings", Settings.ACTION_WIFI_SETTINGS));
        bluetooth = label(row, gap);
        row.addView(shortcut("Bluetooth settings", Settings.ACTION_BLUETOOTH_SETTINGS));
        HorizontalScrollView scroll = new HorizontalScrollView(context);
        scroll.addView(row);
        return scroll;
    }

    @Override public void onAppsChanged(List<AppEntry> apps) {}

    @Override
    public void onShow() {
        if (listening || context == null) return;
        listening = true;
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_BATTERY_CHANGED);
        filter.addAction(WifiManager.WIFI_STATE_CHANGED_ACTION);
        filter.addAction(WifiManager.NETWORK_STATE_CHANGED_ACTION);
        filter.addAction(BluetoothAdapter.ACTION_STATE_CHANGED);
        // Battery is a sticky broadcast: registering returns the current state.
        Intent sticky = context.registerReceiver(changes, filter);
        if (sticky != null && Intent.ACTION_BATTERY_CHANGED.equals(sticky.getAction())) showBattery(sticky);
        context.getContentResolver().registerContentObserver(
                Settings.System.CONTENT_URI, true, volumeObserver);
        showVolume();
        showRadios();
    }

    @Override
    public void onHide() {
        if (!listening) return;
        listening = false;
        context.unregisterReceiver(changes);
        context.getContentResolver().unregisterContentObserver(volumeObserver);
    }

    private void showVolume() {
        if (userDragging) return;
        int max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        volume.setProgress(StatusText.volumePercent(audio.getStreamVolume(AudioManager.STREAM_MUSIC), max));
    }

    private void showBattery(Intent intent) {
        int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
        boolean plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;
        battery.setText(StatusText.battery(level, scale, plugged));
    }

    private void showRadios() {
        WifiManager wifiManager = context.getSystemService(WifiManager.class);
        boolean wifiOn = wifiManager != null && wifiManager.isWifiEnabled();
        wifi.setText(StatusText.wifi(wifiOn, wifiConnected()));
        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        bluetooth.setText(StatusText.bluetooth(adapter == null ? null : adapter.isEnabled()));
    }

    private boolean wifiConnected() {
        ConnectivityManager cm = context.getSystemService(ConnectivityManager.class);
        if (cm == null) return false;
        for (Network network : cm.getAllNetworks()) {
            NetworkCapabilities caps = cm.getNetworkCapabilities(network);
            if (caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return true;
        }
        return false;
    }

    private TextView label(LinearLayout row, int gapBefore) {
        TextView view = new TextView(context);
        style(view);
        view.setPadding(gapBefore, 0, gapBefore / 2, 0);
        row.addView(view);
        return view;
    }

    private void style(TextView view) {
        view.setTextColor(0xFFFFFFFF);
        view.setTextSize(15);
    }

    /** On stock Quest firmware VrShell opens Meta's own page for these (not yet tried). */
    private Button shortcut(String text, String action) {
        Button button = new Button(context);
        button.setText(text);
        button.setAllCaps(false);
        button.setOnClickListener(v -> {
            try {
                context.startActivity(new Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (ActivityNotFoundException e) {
                Toast.makeText(context, "No settings page for this here", Toast.LENGTH_LONG).show();
            }
        });
        return button;
    }
}
