package mz.bam.seeky.android;

import android.graphics.Typeface;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.util.*;

/** 5.90 · Editor de uma tabela da nota: células para escrever, com linhas e colunas a mais ou a menos. */
final class TableSheet {
    static final int MAX_COLUMNS = 8, MAX_ROWS = 60;
    final NotepadActivity a; final int[] range; final List<List<String>> rows; final boolean fresh;
    final LinearLayout grid; final List<List<EditText>> fields = new ArrayList<>();
    UiDialog dialog;

    static TableSheet show(NotepadActivity a, int[] range, boolean fresh) {
        TableSheet t = new TableSheet(a, range, fresh);
        t.open();
        return t;
    }
    private TableSheet(NotepadActivity a, int[] range, boolean fresh) {
        this.a = a; this.range = range; this.fresh = fresh;
        rows = NotepadText.cells(a.body.getText().toString(), range);
        grid = a.s.column();
    }
    private void open() {
        LinearLayout box = a.s.column();
        HorizontalScrollView wide = a.s.scroller(grid);
        wide.setFillViewport(true);
        box.addView(wide, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout tools = a.s.row();
        String[][] items = {{"add", "Linha"}, {"minus", "Linha"}, {"add", "Coluna"}, {"minus", "Coluna"}};
        for (int i = 0; i < items.length; i++) {
            final int which = i;
            LinearLayout chip = a.s.row(); chip.setGravity(Gravity.CENTER); chip.setBaselineAligned(false); chip.setBackground(new GlassDrawable(a, false, false, -1).well(a));
            chip.addView(new Icons(a, items[i][0], a.s.p.glyph()), new LinearLayout.LayoutParams(a.dp(16), a.dp(16)));
            TextView name = a.s.text(items[i][1], 12.5f, a.s.p.ink, false); name.setSingleLine(true); name.setPadding(a.dp(4), 0, 0, 0); chip.addView(name);
            chip.setContentDescription(a.tr(new String[]{"Juntar linha", "Tirar a última linha", "Juntar coluna", "Tirar a última coluna"}[i]));
            chip.setOnClickListener(v -> resize(which)); Motion.touch(chip);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, a.dp(40), 1); if (i > 0) lp.leftMargin = a.dp(6); tools.addView(chip, lp);
        }
        box.addView(tools, a.s.gap(12));
        draw();
        UiDialog.Builder b = new UiDialog.Builder(a);
        b.setTitle(fresh ? "Nova tabela" : "Tabela").setView(box).setPositiveButton("Guardar", (d, w) -> save()).setNegativeButton("Cancelar", (d, w) -> { if (fresh) a.tool("undo"); });
        if (!fresh) b.setNeutralButton("Apagar", (d, w) -> remove());
        dialog = (UiDialog) b.create();
        dialog.show();
    }
    private int columns() { int n = 1; for (List<String> r : rows) n = Math.max(n, r.size()); return n; }
    private void read() {
        for (int r = 0; r < fields.size(); r++) { List<String> row = new ArrayList<>(); for (EditText f : fields.get(r)) row.add(f.getText().toString()); rows.set(r, row); }
    }
    void resize(int which) {
        read(); int cols = columns();
        if (which == 0 && rows.size() < MAX_ROWS) rows.add(new ArrayList<>(Collections.nCopies(cols, "")));
        else if (which == 1 && rows.size() > 1) rows.remove(rows.size() - 1);
        else if (which == 2 && cols < MAX_COLUMNS) for (List<String> r : rows) { while (r.size() < cols) r.add(""); r.add(""); }
        else if (which == 3 && cols > 1) for (List<String> r : rows) { if (r.size() == cols) r.remove(cols - 1); }
        else return;
        draw(); if (dialog != null) dialog.refit();
    }
    private void draw() {
        grid.removeAllViews(); fields.clear(); int cols = columns();
        int room = Math.min(a.getResources().getDisplayMetrics().widthPixels - a.dp(58), a.dp(506)), gap = a.dp(6);
        int cell = Math.max(a.dp(96), (room - gap * (cols - 1)) / cols);
        for (int r = 0; r < rows.size(); r++) {
            LinearLayout line = a.s.row(); List<EditText> made = new ArrayList<>();
            for (int k = 0; k < cols; k++) {
                EditText f = new EditText(a);
                f.setText(k < rows.get(r).size() ? rows.get(r).get(k) : "");
                f.setTextSize(14); f.setTextColor(a.s.p.ink); f.setHintTextColor(a.s.p.muted); f.setMaxLines(3); f.setMinHeight(a.dp(44)); f.setPadding(a.dp(10), a.dp(8), a.dp(10), a.dp(8));
                f.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
                f.setBackground(a.s.round(r == 0 ? a.s.p.tint : GlassDrawable.wellColor(a.s.p), 10));
                if (r == 0) { f.setHint(a.tr("Coluna") + " " + (k + 1)); f.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL)); }
                f.setContentDescription(a.tr("Linha") + " " + (r + 1) + ", " + a.tr("Coluna") + " " + (k + 1));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(cell, -2); if (k > 0) lp.leftMargin = gap; line.addView(f, lp); made.add(f);
            }
            fields.add(made); LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2); if (r > 0) lp.topMargin = gap; grid.addView(line, lp);
        }
    }
    void save() {
        read();
        replace(NotepadText.tableText(rows));
    }
    void remove() { replace(""); }
    private void replace(String table) {
        String text = a.body.getText().toString();
        if (range[1] > text.length()) return;
        String after = text.substring(range[1]);
        if (table.isEmpty()) { if (after.startsWith("\n")) after = after.substring(1); }
        else if (after.isEmpty()) after = "\n"; // há sempre uma linha por baixo, para continuar a escrever
        int caret = range[0] + table.length() + (table.isEmpty() ? 0 : 1);
        if (!fresh) a.undo.push(text);
        a.setBody(text.substring(0, range[0]) + table + after, caret, caret);
    }
}
