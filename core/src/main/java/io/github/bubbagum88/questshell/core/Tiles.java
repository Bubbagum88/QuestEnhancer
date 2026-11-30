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
        tile.setContentDescription(app.label);
        return tile;
    }

    /**
     * Resizes a bound tile and shows or hides its name and VR/2D badge. The
     * tile keeps the app's name as its content description either way.
     */
    public static void style(View tile, int iconDp, int widthDp, boolean showLabel, boolean showKind) {
        float density = tile.getResources().getDisplayMetrics().density;
        ViewGroup.LayoutParams params = tile.getLayoutParams();
        int width = Math.round(widthDp * density);
        if (params == null) params = new ViewGroup.LayoutParams(width, ViewGroup.LayoutParams.WRAP_CONTENT);
        else params.width = width;
        tile.setLayoutParams(params);
        View icon = tile.findViewById(R.id.icon);
        ViewGroup.LayoutParams iconParams = icon.getLayoutParams();
        iconParams.width = iconParams.height = Math.round(iconDp * density);
        icon.setLayoutParams(iconParams);
        tile.findViewById(R.id.label).setVisibility(showLabel ? View.VISIBLE : View.GONE);
        tile.findViewById(R.id.kind).setVisibility(showKind ? View.VISIBLE : View.GONE);
    }
}
