package io.github.bubbagum88.questshell.dock;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** The dock layouts in this build (spec 07). Add a new one to {@link #ALL}. */
final class DockLayouts {
    private DockLayouts() {}

    static final List<DockLayout> ALL = Arrays.asList(new Row(), new Wrap(), new TwoRows());

    static List<String> ids() {
        List<String> ids = new ArrayList<>();
        for (DockLayout layout : ALL) ids.add(layout.id());
        return ids;
    }

    static DockLayout byId(String id) {
        for (DockLayout layout : ALL) if (layout.id().equals(id)) return layout;
        return ALL.get(0);
    }

    /** One scrolling row: pins, then recents. */
    static final class Row implements DockLayout {
        @Override public String id() { return "row"; }
        @Override public String label() { return "Row"; }
        @Override
        public View build(Context context, List<View> pins, List<View> recents, View recentHeading) {
            List<View> all = new ArrayList<>(pins);
            if (recentHeading != null) all.add(recentHeading);
            all.addAll(recents);
            return scrollingRow(context, all);
        }
    }

    /** Tiles wrap onto as many lines as they need. */
    static final class Wrap implements DockLayout {
        @Override public String id() { return "wrap"; }
        @Override public String label() { return "Wrap"; }
        @Override
        public View build(Context context, List<View> pins, List<View> recents, View recentHeading) {
            FlowLayout flow = new FlowLayout(context);
            for (View v : pins) flow.addView(v);
            if (recentHeading != null) flow.addView(recentHeading);
            for (View v : recents) flow.addView(v);
            return flow;
        }
    }

    /** Pins on one row, recents on a second row beneath it. */
    static final class TwoRows implements DockLayout {
        @Override public String id() { return "two_rows"; }
        @Override public String label() { return "Two rows"; }
        @Override
        public View build(Context context, List<View> pins, List<View> recents, View recentHeading) {
            LinearLayout column = new LinearLayout(context);
            column.setOrientation(LinearLayout.VERTICAL);
            if (!pins.isEmpty()) column.addView(scrollingRow(context, pins));
            if (!recents.isEmpty()) {
                List<View> row = new ArrayList<>();
                if (recentHeading != null) row.add(recentHeading);
                row.addAll(recents);
                column.addView(scrollingRow(context, row));
            }
            return column;
        }
    }

    static View scrollingRow(Context context, List<View> views) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        for (View v : views) row.addView(v);
        HorizontalScrollView scroll = new HorizontalScrollView(context);
        scroll.addView(row);
        return scroll;
    }
}
