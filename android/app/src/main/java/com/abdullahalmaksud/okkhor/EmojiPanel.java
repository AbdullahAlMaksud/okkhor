package com.abdullahalmaksud.okkhor;

import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.GridView;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static java.nio.charset.StandardCharsets.UTF_8;
import static com.abdullahalmaksud.okkhor.Ui.*;

final class EmojiPanel {
    private static final int[] ICONS = {R.drawable.ic_smile, R.drawable.ic_person, R.drawable.ic_palette,
            R.drawable.ic_paw, R.drawable.ic_apple, R.drawable.ic_car, R.drawable.ic_ball, R.drawable.ic_bulb,
            R.drawable.ic_heart, R.drawable.ic_flag};
    private static final int[] LABELS = {R.string.faces,R.string.people,R.string.tones_hair,R.string.nature,R.string.food,
            R.string.travel,R.string.sports,R.string.objects,R.string.symbols,R.string.flags};
    private final List<List<String[]>> groups = new ArrayList<>();
    private final Ui ui;
    private final Consumer<String> send;
    private final List<String[]> faces = new ArrayList<>();
    private int group, mode;
    private final int[] faceIndex = new int[3];
    private HorizontalScrollView categories;
    private LinearLayout modes, labels;
    private GridView grid;
    private LinearLayout tabs;
    private TextView caption;
    private int previousPosition;

    EmojiPanel(Ui ui, Consumer<String> send) {
        this.ui = ui;
        this.send = send;
        for (int i = 0; i < LABELS.length; i++) groups.add(new ArrayList<>());
        try (BufferedReader in = new BufferedReader(new InputStreamReader(
                ui.context.getAssets().open("emoji.tsv"), UTF_8))) {
            String line;
            while ((line = in.readLine()) != null) {
                String[] fields = line.split("\t");
                groups.get(Integer.parseInt(fields[0])).add(fields);
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        try (BufferedReader in = new BufferedReader(new InputStreamReader(
                ui.context.getAssets().open("faces.tsv"), UTF_8))) {
            String line;
            while ((line = in.readLine()) != null) faces.add(line.split("\t"));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    void attach(LinearLayout parent, int height) {
        LinearLayout root = ui.box(true);
        if (ui.photo) root.setBackgroundColor((ui.t.base & 0xffffff) | 0xd9000000);
        parent.addView(root, MATCH, ui.dp(height));
        modes = ui.box(false);
        for (String text : new String[]{ui.str(R.string.emoji), "ASCII", ui.str(R.string.kaomoji)}) {
            int index = modes.getChildCount();
            View tab = index == 0 ? ui.icon(R.drawable.ic_smile, text) : ui.text(text, 15, ui.t.ink, true);
            tab.setOnClickListener(v -> switchMode(index));
            ui.slot(modes, tab, 1, 38, 1);
        }
        root.addView(modes, MATCH, ui.dp(40));
        HorizontalScrollView bar = new HorizontalScrollView(ui.context);
        bar.setHorizontalScrollBarEnabled(false);
        tabs = ui.box(false);
        for (int i = 0; i < LABELS.length; i++) {
            final int index = i;
            View tab = ui.icon(ICONS[i], ui.str(LABELS[i]));
            tab.setOnClickListener(v -> select(index));
            tabs.addView(tab, ui.dp(47), MATCH);
        }
        categories = bar;
        root.addView(bar, MATCH, ui.dp(40));
        caption = ui.text("", 13, ui.t.ink, true);
        labels = ui.box(false);
        labels.addView(caption, MATCH, MATCH);
        root.addView(labels, MATCH, ui.dp(24));
        grid = new GridView(ui.context);
        grid.setNumColumns(GridView.AUTO_FIT);
        grid.setColumnWidth(ui.dp(45));
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        root.addView(grid, new LinearLayout.LayoutParams(MATCH, 0, 1));
        switchMode(mode);
    }

    private void switchMode(int next) {
        mode = next;
        for (int i = 0; i < modes.getChildCount(); i++)
            ui.surface(modes.getChildAt(i), mode == i ? ui.t.alt : ui.t.base, 10);
        labels.setVisibility(mode == 0 ? View.VISIBLE : View.GONE);
        categories.removeAllViews();
        if (mode == 0) {
            categories.addView(tabs, WRAP, MATCH);
            grid.setNumColumns(GridView.AUTO_FIT);
            grid.setColumnWidth(ui.dp(45));
            select(group);
            categories.post(() -> categories.scrollTo(ui.dp(47) * group - categories.getWidth() / 2, 0));
            return;
        }
        LinearLayout row = ui.box(false);
        categories.addView(row, WRAP, MATCH);
        String filter = mode == 1 ? "ASCII" : "কাওমোজি";
        for (String[] section : faces) {
            if (!filter.equals(section[0])) continue;
            String category = ui.englishUi ? switch (section[1]) {
                case "হাসি" -> "Smiles";
                case "দুষ্টুমি" -> "Playful";
                case "ভালোবাসা", "প্রেম" -> "Love";
                case "দুঃখ" -> "Sad";
                case "অবাক" -> "Surprised";
                case "রাগ" -> "Angry";
                case "জনপ্রিয়" -> "Popular";
                case "আনন্দ" -> "Happy";
                case "প্রাণী" -> "Animals";
                default -> section[1];
            } : section[1];
            TextView tab = ui.text(category, 14, ui.t.ink, true);
            tab.setPadding(ui.dp(12), 0, ui.dp(12), 0);
            final int pos = row.getChildCount();
            tab.setOnClickListener(v -> {
                faceIndex[mode] = pos;
                for (int i = 0; i < row.getChildCount(); i++)
                    ui.surface(row.getChildAt(i), pos == i ? ui.t.alt : ui.t.base, 10);
                List<String[]> items = new ArrayList<>();
                for (int i = 2; i < section.length; i++)
                    items.add(new String[]{"", category, section[i]});
                grid.setNumColumns(mode == 1 ? 4 : 2);
                grid.setAdapter(new Cells(items));
                grid.setOnItemLongClickListener(null);
                grid.setOnItemClickListener((parent, cell, n, id) -> send.accept(items.get(n)[2]));
            });
            row.addView(tab, WRAP, MATCH);
        }
        View selected = row.getChildAt(faceIndex[mode]);
        selected.performClick();
        categories.post(() -> categories.scrollTo(selected.getLeft() - categories.getWidth() / 3, 0));
    }

    private void select(int index) {
        group = index;
        for (int i = 0; i < tabs.getChildCount(); i++)
            ui.surface(tabs.getChildAt(i), group == i ? ui.t.alt : ui.t.base, 12);
        caption.setText(index == 1 ? ui.strings.getString(R.string.tones, ui.str(LABELS[index])) : ui.str(LABELS[index]));
        caption.setOnClickListener(null);
        List<String[]> items = groups.get(index);
        grid.setAdapter(new Cells(items));
        grid.setOnItemClickListener((parent, v, pos, id) -> send.accept(items.get(pos)[2]));
        grid.setOnItemLongClickListener((parent, v, pos, id) -> {
            String[] item = items.get(pos);
            if (item.length <= 3) return false;
            previousPosition = grid.getFirstVisiblePosition();
            List<String[]> tones = new ArrayList<>();
            for (int i = 2; i < item.length; i++) tones.add(new String[]{"", item[1], item[i]});
            caption.setText(ui.strings.getString(R.string.back, item[1]));
            caption.setOnClickListener(view -> back());
            grid.setAdapter(new Cells(tones));
            grid.setOnItemLongClickListener(null);
            grid.setOnItemClickListener((p, cell, n, row) -> {
                send.accept(tones.get(n)[2]);
                back();
            });
            return true;
        });
    }

    private void back() {
        select(group);
        grid.setSelection(previousPosition);
    }

    private final class Cells extends BaseAdapter {
        private final List<String[]> entries;
        Cells(List<String[]> entries) { this.entries = entries; }
        @Override public int getCount() { return entries.size(); }
        @Override public String[] getItem(int i) { return entries.get(i); }
        @Override public long getItemId(int i) { return i; }
        @Override public View getView(int i, View recycled, ViewGroup parent) {
            TextView cell = (TextView) recycled;
            if (cell == null) {
                cell = ui.text("", 26, ui.t.ink, false);
                cell.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 27);
                cell.setSingleLine();
                if (mode != 0) {
                    cell.setHorizontallyScrolling(false);
                    cell.setAutoSizeTextTypeUniformWithConfiguration(9, 18, 1, TypedValue.COMPLEX_UNIT_DIP);
                    cell.setTextDirection(View.TEXT_DIRECTION_LTR);
                    cell.setPadding(ui.dp(4), 0, ui.dp(4), 0);
                }
                cell.setLayoutParams(new GridView.LayoutParams(MATCH, ui.dp(47)));
            }
            String[] row = getItem(i);
            cell.setText(row[2]);
            cell.setContentDescription(row[1] + " " + row[2]);
            return cell;
        }
    }
}
