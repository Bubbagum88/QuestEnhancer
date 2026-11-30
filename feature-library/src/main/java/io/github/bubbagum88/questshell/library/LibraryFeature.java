package io.github.bubbagum88.questshell.library;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import io.github.bubbagum88.questshell.core.AppEntry;
import io.github.bubbagum88.questshell.core.MetaShell;
import io.github.bubbagum88.questshell.core.ShellFeature;
import io.github.bubbagum88.questshell.core.ShellHost;
import io.github.bubbagum88.questshell.core.Tiles;
import io.github.bubbagum88.questshell.library.LibraryQuery.Filter;
import io.github.bubbagum88.questshell.library.LibraryQuery.Sort;

import java.util.ArrayList;
import java.util.List;

/** Every launchable app in a grid, with search, filter and sort (spec 01). */
public final class LibraryFeature implements ShellFeature {
    private static final String PREFS = "library";
    private static final String KEY_SORT = "sort";
    private static final String KEY_FILTER = "filter";

    private final List<AppEntry> all = new ArrayList<>();
    private final List<AppEntry> shown = new ArrayList<>();
    private SharedPreferences prefs;
    private Sort sort = Sort.A_TO_Z;
    private Filter filter = Filter.ALL;
    private String search = "";
    private BaseAdapter adapter;
    private TextView empty;

    @Override public String title() { return "Library"; }

    @Override public boolean fillsSpace() { return true; }

    @Override
    public View createView(ShellHost host, ViewGroup parent) {
        Context context = parent.getContext();
        prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        sort = enumOr(Sort.class, prefs.getString(KEY_SORT, null), Sort.A_TO_Z);
        filter = enumOr(Filter.class, prefs.getString(KEY_FILTER, null), Filter.ALL);
        float density = context.getResources().getDisplayMetrics().density;

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);

        LinearLayout bar = new LinearLayout(context);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        EditText searchBox = new EditText(context);
        searchBox.setHint("Search");
        searchBox.setSingleLine(true);
        searchBox.setTextColor(0xFFFFFFFF);
        searchBox.setHintTextColor(0xFF909090);
        searchBox.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {
                search = s.toString();
                update();
            }
        });
        // Enter (or the keyboard's Go) opens the first app shown, as in Lightning Launcher.
        searchBox.setImeOptions(EditorInfo.IME_ACTION_GO);
        searchBox.setOnEditorActionListener((v, actionId, event) -> {
            boolean enter = actionId == EditorInfo.IME_ACTION_GO
                    || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                        && event.getAction() == KeyEvent.ACTION_DOWN);
            if (!enter) return false;
            if (!shown.isEmpty()) host.launch(shown.get(0));
            return true;
        });
        bar.addView(searchBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        bar.addView(spinner(context, Filter.values(), filter.ordinal(), i -> {
            filter = Filter.values()[i];
            prefs.edit().putString(KEY_FILTER, filter.name()).apply();
            update();
        }));
        bar.addView(spinner(context, Sort.values(), sort.ordinal(), i -> {
            sort = Sort.values()[i];
            prefs.edit().putString(KEY_SORT, sort.name()).apply();
            update();
        }));
        // On stock Quest firmware, Meta's own Library stays one click away.
        if (MetaShell.available(context)) {
            Button meta = new Button(context);
            meta.setText("Meta's Library");
            meta.setAllCaps(false);
            meta.setOnClickListener(v -> {
                if (!MetaShell.open(context, MetaShell.LIBRARY)) {
                    Toast.makeText(context, "Couldn't open Meta's Library", Toast.LENGTH_LONG).show();
                }
            });
            bar.addView(meta);
        }
        root.addView(bar);

        empty = new TextView(context);
        empty.setTextColor(0xFFB0B0B0);
        empty.setVisibility(View.GONE);
        root.addView(empty);

        GridView grid = new GridView(context);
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
        root.addView(grid, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return root;
    }

    @Override
    public void onAppsChanged(List<AppEntry> apps) {
        all.clear();
        all.addAll(apps);
        update();
    }

    private void update() {
        if (adapter == null) return;
        shown.clear();
        shown.addAll(LibraryQuery.apply(all, filter, sort, search));
        adapter.notifyDataSetChanged();
        boolean searching = !search.trim().isEmpty();
        empty.setText(searching ? "No app name contains \"" + search.trim() + "\"." : "No apps here.");
        empty.setVisibility(shown.isEmpty() && !all.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private interface OnPick { void picked(int index); }

    private static <E extends Enum<E>> Spinner spinner(Context context, E[] values, int selected, OnPick onPick) {
        List<String> labels = new ArrayList<>();
        for (E v : values) labels.add(v instanceof Sort ? ((Sort) v).label : ((Filter) v).label);
        Spinner spinner = new Spinner(context);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(context, android.R.layout.simple_spinner_item, labels);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        spinner.setSelection(selected, false);
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                onPick.picked(position);
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
        return spinner;
    }

    private static <E extends Enum<E>> E enumOr(Class<E> type, String name, E fallback) {
        if (name == null) return fallback;
        try {
            return Enum.valueOf(type, name);
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }
}
