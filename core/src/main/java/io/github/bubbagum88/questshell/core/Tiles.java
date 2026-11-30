package io.github.bubbagum88.questshell.core;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

/** The app tile (icon, name, VR/2D) shared by every feature. */
public final class Tiles {
    private Tiles() {}

    public static View bind(View convertView, ViewGroup parent, AppEntry app) {
        View tile = convertView != null ? convertView
                : LayoutInflater.from(parent.getContext()).inflate(R.layout.tile, parent, false);
        ((ImageView) tile.findViewById(R.id.icon)).setImageDrawable(app.icon);
        ((TextView) tile.findViewById(R.id.label)).setText(app.label);
        ((TextView) tile.findViewById(R.id.kind)).setText(app.vr ? "VR" : "2D");
        return tile;
    }
}
