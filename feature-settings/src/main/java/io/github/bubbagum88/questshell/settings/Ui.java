package io.github.bubbagum88.questshell.settings;

import android.content.Context;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;

import java.util.function.Consumer;

/** Small view helpers shared by the sections. */
final class Ui {
    private Ui() {}

    static LinearLayout column(Context context) {
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(16 * context.getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad, pad, pad);
        return box;
    }

    static TextView text(Context context, String text) {
        TextView view = new TextView(context);
        view.setText(text);
        view.setTextIsSelectable(true);
        return view;
    }

    /** A switch showing {@code on}; {@code changed} gets the new value. */
    static Switch toggle(Context context, String label, boolean on, Consumer<Boolean> changed) {
        Switch view = new Switch(context);
        view.setText(label);
        view.setChecked(on);
        view.setOnCheckedChangeListener((button, checked) -> changed.accept(checked));
        return view;
    }

    /**
     * A labelled drop-down of {@code options}, showing the one at
     * {@code selected} (or nothing chosen when -1). {@code picked} gets the
     * value the user picks; picking the shown one again does nothing.
     */
    static View choice(Context context, String label, RootOptions.Option[] options, int selected,
                       Consumer<String> picked) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.addView(text(context, label + "  "));
        String[] labels = new String[options.length + 1];
        labels[0] = selected < 0 ? "(other)" : "-";
        for (int i = 0; i < options.length; i++) labels[i + 1] = options[i].label;
        Spinner spinner = new Spinner(context);
        spinner.setAdapter(new ArrayAdapter<>(context, android.R.layout.simple_spinner_dropdown_item, labels));
        int shown = selected < 0 ? 0 : selected + 1;
        spinner.setSelection(shown, false);
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (position == shown || position == 0) return;
                picked.accept(options[position - 1].value);
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
        row.addView(spinner);
        return row;
    }
}
