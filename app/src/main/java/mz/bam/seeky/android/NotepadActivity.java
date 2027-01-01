package mz.bam.seeky.android;

import android.app.Activity;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.*;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.text.*;
import android.text.method.LinkMovementMethod;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Bloco de notas. List with Notes and Tasks, date sections, list/card/grid views, folders and a
 * floating search bar. Editor with live formatting (H1–H4, bold, italic, underline, strike,
 * highlight, colours, alignment, lists, tasks, indent, tables), pictures, drawings, voice
 * recordings, dictation, paper backgrounds, lock, reminder, home-screen shortcut and export to PDF,
 * Word, Markdown and text. Bible references are recognised and notes link to books and Estudos.
 */
public final class NotepadActivity extends Activity {
    static final int DICTATE = 51, EXPORT = 52, GALLERY = 54, CAMERA = 55, TRANSFER_OUT = 56, TRANSFER_IN = 57;
    Screens s;
    final ExecutorService worker = Executors.newSingleThreadExecutor();
    String screen = "list", tab = "notes", filter = "all", query = "", sort = "updated", view = "card";
    long bookMaterial; String bookUri = "", bookTitle = "";
    List<NotepadStore.Note> notes = new ArrayList<>();
    LinearLayout listBox;
    // Editor
    NotepadStore.Note note;
    EditText title, body;
    TextView reading, info, dateLine;
    LinearLayout passages, formatSheet, editorRoot; ViewGroup contextRow;
    ScrollView editorScroll;
    boolean dirty, readMode, applying;
    final ArrayDeque<String> undo = new ArrayDeque<>(), redo = new ArrayDeque<>();
    String lastSnapshot = "", exportKind = "";
    File cameraShot;
    TextToSpeech voice;
    int ink, muted;
    final Runnable autosave = this::saveNow, refreshPassages = this::scanPassages, restyle = this::styleNow;

    static void open(Context c) { start(c, new Intent(c, NotepadActivity.class)); }
    static void open(Context c, long note) { start(c, new Intent(c, NotepadActivity.class).putExtra("note", note)); }
    // ---- 5.82 · a nota em uso: Consultar passagem (também no botão Flash) pode guardar a passagem nela ----
    static java.lang.ref.WeakReference<NotepadActivity> live = new java.lang.ref.WeakReference<>(null);
    static final class InUse { final long id; final String title; InUse(long id, String title) { this.id = id; this.title = title == null ? "" : title; } }
    /** The note being written (in the last 12 hours), or null. */
    static InUse inUse(Context c) {
        android.content.SharedPreferences p = c.getSharedPreferences("notepad", 0); long id = p.getLong("in_use_id", 0), at = p.getLong("in_use_at", 0);
        return id > 0 && System.currentTimeMillis() - at < 12 * 3600_000L ? new InUse(id, p.getString("in_use_title", "")) : null;
    }
    static void markInUse(Context c, long id, String title) { if (id > 0) c.getSharedPreferences("notepad", 0).edit().putLong("in_use_id", id).putString("in_use_title", title == null ? "" : title).putLong("in_use_at", System.currentTimeMillis()).apply(); }
    static void clearInUse(Context c) { c.getSharedPreferences("notepad", 0).edit().remove("in_use_id").remove("in_use_title").remove("in_use_at").apply(); }
    /** A passage block into note {@code id}: into the open editor when it shows that note (at the cursor while writing,
     *  else at the end), otherwise into the saved note. {@code done} gets whether it went in. */
    static void addToNote(Context c, long id, String block, java.util.function.Consumer<Boolean> done) {
        NotepadActivity n = live.get();
        if (n != null && !n.isFinishing() && "edit".equals(n.screen) && n.note != null && n.note.id == id) { PlusUi.MAIN.post(() -> { n.insertBlock(block); done.accept(true); }); return; }
        Context app = c.getApplicationContext();
        PlusUi.WORK.execute(() -> {
            boolean ok = false;
            try { NotepadStore.Note note = NotepadStore.load(app, id); if (note != null && !note.locked) { String b = note.body == null ? "" : note.body.replaceAll("\\s+$", ""); note.body = (b.isEmpty() ? "" : b + "\n\n") + block + "\n"; NotepadStore.save(app, note); ok = true; } } catch (RuntimeException ignored) {}
            boolean r = ok; PlusUi.MAIN.post(() -> done.accept(r));
        });
    }
    /** Puts a block in the open note: at the cursor while writing, at the end while reading; saved at once. */
    void insertBlock(String block) {
        if (body == null) return; String current = body.getText().toString();
        int at = typing && body.getSelectionEnd() >= 0 ? body.getSelectionEnd() : current.length();
        applyEdit(NotepadText.insert(current, at, block, true)); dirty = true; saveNow();
    }
    static void start(Context c, Intent i) { if (!(c instanceof Activity)) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); c.startActivity(i); }
    static void withPassage(Context c, String reference, String text, String version) { start(c, new Intent(c, NotepadActivity.class).putExtra("passage_title", reference).putExtra("passage_text", text).putExtra("passage_version", version)); }
    /** A new note linked to a book (library id, or the file's address and title) with the selected words. */
    static void forBook(Context c, long material, int part, String text) { forBook(c, material, "", "", part, text); }
    static void forBook(Context c, long material, String uri, String bookTitle, int part, String text) { start(c, new Intent(c, NotepadActivity.class).putExtra("material", material).putExtra("book_uri", uri == null ? "" : uri).putExtra("book_title", bookTitle == null ? "" : bookTitle).putExtra("segment", part).putExtra("text", text == null ? "" : text).putExtra("new", true)); }
    /** The notes of one book. */
    static void bookNotes(Context c, long material, String uri, String bookTitle) { start(c, new Intent(c, NotepadActivity.class).putExtra("material", material).putExtra("book_uri", uri == null ? "" : uri).putExtra("book_title", bookTitle == null ? "" : bookTitle)); }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        s = new Screens(this);
        android.content.SharedPreferences p = getSharedPreferences("notepad", 0);
        sort = p.getString("sort", "updated"); view = p.getString("view", "card");
        Intent i = getIntent();
        bookMaterial = i.getLongExtra("material", 0); bookUri = i.getStringExtra("book_uri") == null ? "" : i.getStringExtra("book_uri"); bookTitle = i.getStringExtra("book_title") == null ? "" : i.getStringExtra("book_title");
        if (bookMaterial > 0 || !bookUri.isEmpty()) filter = "book";
        long id = i.getLongExtra("note", 0);
        if (i.getBooleanExtra("tasks", false)) tab = "tasks"; // 5.63: the task's notification opens the Tarefas
        if (id > 0) edit(id);
        else if (i.hasExtra("passage_title") || i.getBooleanExtra("new", false)) {
            NotepadStore.Note n = blank();
            if (i.hasExtra("passage_title")) { n.title = i.getStringExtra("passage_title"); n.body = NotepadText.passage(i.getStringExtra("passage_title"), i.getStringExtra("passage_text") == null ? "" : i.getStringExtra("passage_text"), i.getStringExtra("passage_version")) + "\n\n"; n.folder = tr("Estudo bíblico"); }
            n.segment = i.getIntExtra("segment", 0);
            String text = i.getStringExtra("text"); if (text != null && !text.trim().isEmpty()) n.body = "> " + text.trim().replace("\n", "\n> ") + "\n\n";
            if (i.getStringExtra("body") != null) n.body = i.getStringExtra("body") + "\n";
            editor(n);
        } else list();
    }
    NotepadStore.Note blank() { NotepadStore.Note n = new NotepadStore.Note(); n.material = bookMaterial; if (bookMaterial <= 0) { n.source = bookUri; n.sourceTitle = bookTitle; } else n.bookTitle = bookTitle; return n; }
    @Override protected void onPause() { super.onPause(); if (screen.equals("edit")) saveNow(); NotepadMedia.stop(); }
    /** 5.108: a locked note asks again after a while away (not when a picture, a file or the voice was being chosen), and stays out of the recent apps. */
    static final long AWAY = 30000; long left; boolean asked;
    @Override protected void onStop() { super.onStop(); left = android.os.SystemClock.elapsedRealtime(); }
    @Override public void startActivityForResult(Intent i, int request, Bundle options) { asked = true; super.startActivityForResult(i, request, options); }
    boolean relock() {
        boolean waiting = asked; asked = false;
        if (waiting || !screen.equals("edit") || note == null || !note.locked || note.id <= 0 || left == 0 || android.os.SystemClock.elapsedRealtime() - left < AWAY) return false;
        long id = note.id; saveNow(); list(); edit(id); return true;
    }
    void secure() { boolean on = screen.equals("edit") && note != null && note.locked; if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE); else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE); }
    /** 5.65: coming back to a note shows it to read again; a double touch writes. */
    @Override protected void onRestart() { super.onRestart(); if (relock()) return; if (screen.equals("edit") && body != null && body.length() > 0) stopTyping(); }
    @Override protected void onDestroy() { if (isFinishing() && "edit".equals(screen) && live.get() == this) clearInUse(this); PlusUi.MAIN.removeCallbacks(autosave); PlusUi.MAIN.removeCallbacks(restyle); if (voice != null) voice.shutdown(); worker.shutdown(); super.onDestroy(); }
    @Override public void onBackPressed() { if (screen.equals("edit") && formatSheet != null && formatSheet.getVisibility() == View.VISIBLE) { showFormat(false); return; } if (screen.equals("edit") || screen.equals("trash")) { if (screen.equals("edit")) saveNow(); list(); } else super.onBackPressed(); }
    void toast(String t) { PlusUi.toast(this, t); }
    String tr(String t) { return AppLanguage.text(this, t); }
    int dp(float n) { return s.dp(n); }
    FrameLayout circle(String icon, String label, Runnable action) {
        FrameLayout f = new FrameLayout(this); /* 5.87: botão redondo de vidro */f.setBackground(new GlassDrawable(this, false, false, -1));
        f.addView(NoteIcons.of(this, icon, s.p.glyph()), new FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER));
        f.setContentDescription(tr(label)); f.setOnClickListener(v -> action.run()); Motion.touch(f); return f;
    }

    // ================================================================ list
    void list() {
        if ("edit".equals(screen)) clearInUse(this);
        screen = "list"; secure();
        FrameLayout root = new FrameLayout(this); root.setBackground(GlassBackdrop.of(this));
        ScrollView scroll = new ScrollView(this); scroll.setFillViewport(true);
        LinearLayout content = s.column(); content.setPadding(dp(16), dp(10), dp(16), dp(120));
        scroll.addView(content); root.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root); SystemBars.paint(this,s.p.bg,s.p.bg);
        // Top: folders · Notas | Tarefas · view
        LinearLayout top = s.row();
        top.addView(circle(filter.equals("book") ? "back" : "folder", filter.equals("book") ? "Voltar" : "Pastas", () -> { if (filter.equals("book") && !isTaskRoot()) finish(); else if (filter.equals("book")) { filter = "all"; bookMaterial = 0; bookUri = ""; list(); } else folders(); }), new LinearLayout.LayoutParams(dp(48), dp(48)));
        /* 5.87: Notas/Tarefas em vidro líquido */GlassNav seg = GlassNav.tabs(this, "notepad", new String[]{tr("Notas"), tr("Tarefas")}, tab.equals("tasks") ? 1 : 0, false, i -> { tab = i == 1 ? "tasks" : "notes"; list(); });
        FrameLayout segWrap = new FrameLayout(this); segWrap.addView(seg, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        top.addView(segWrap, new LinearLayout.LayoutParams(0, -2, 1));
        top.addView(circle(view.equals("grid") ? "grid" : view.equals("list") ? "list" : "cards", "Visualização", this::viewMenu), new LinearLayout.LayoutParams(dp(48), dp(48)));
        content.addView(top);
        TextView big = s.text(heading(), 27, s.p.ink, true); big.setTypeface(Screens.serif()); big.setPadding(dp(4), dp(10), 0, 0); big.setMaxLines(2); big.setEllipsize(TextUtils.TruncateAt.END);
        content.addView(big);
        heading = big; filterBox = new FrameLayout(this); content.addView(filterBox, s.gap(4)); filtersDrawn = "";
        listBox = s.column(); content.addView(listBox, s.gap(6));
        // Floating bar: search · templates · new
        LinearLayout bar = s.row(); bar.setPadding(dp(14), dp(26), dp(14), dp(14));
        /* 5.99: doca de vidro solta; a lista passa por trás e desvanece-se só junto à borda */bar.setBackground(new LiquidShape(android.graphics.drawable.GradientDrawable.Orientation.BOTTOM_TOP, new int[]{s.p.bg, s.p.bg & 0xffffff | 0xb0000000, s.p.bg & 0xffffff}));
        LinearLayout pill = s.row(); pill.setBackground(new GlassDrawable(this, false, false, -1)); pill.setPadding(dp(18), 0, dp(6), 0);
        pill.addView(NoteIcons.of(this, "search", s.p.muted), new LinearLayout.LayoutParams(dp(20), dp(20)));
        EditText search = new EditText(this); search.setHint(tr(tab.equals("tasks") ? "Procurar tarefas" : "Pesquisar")); search.setText(query); search.setSingleLine(true); search.setBackground(null); search.setTextColor(s.p.ink); search.setHintTextColor(s.p.muted); search.setTextSize(16); search.setPadding(dp(10), 0, 0, 0);
        search.addTextChangedListener(new SimpleWatcher(t -> { query = t; drawList(); }));
        pill.addView(search, new LinearLayout.LayoutParams(0, -1, 1));
        FrameLayout templates = circle("templates", "Modelos", this::newNote); templates.setBackground(null); pill.addView(templates, new LinearLayout.LayoutParams(dp(48), dp(48)));
        bar.addView(pill, new LinearLayout.LayoutParams(0, dp(58), 1));
        FrameLayout add = new FrameLayout(this); add.setBackground(GlassDrawable.tinted(this, s.p.accent, -1)); add.addView(NoteIcons.of(this, "compose", s.p.onAccent), new FrameLayout.LayoutParams(dp(26), dp(26), Gravity.CENTER)); add.setContentDescription(tr(tab.equals("tasks") ? "Nova tarefa" : "Nova nota")); add.setOnClickListener(v -> { if (tab.equals("tasks")) newTask(); else editor(blank()); }); Motion.touch(add);
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(dp(58), dp(58)); ap.leftMargin = dp(10); bar.addView(add, ap);
        root.addView(bar, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        worker.execute(() -> { List<NotepadStore.Note> all = NotepadStore.all(this); PlusUi.post(this, () -> { if (!screen.equals("list")) return; notes = all; drawList(); }); });
    }
    String heading() {
        if (tab.equals("tasks")) return tr("Tarefas");
        switch (filter) {
            case "book": return bookTitle.isEmpty() ? tr("Notas do livro") : bookTitle;
            case "pinned": return tr("Fixadas"); case "tasks": return tr("Com tarefas"); case "bible": return tr("Com passagens"); case "books": return tr("Notas de livros");
            default: return filter.startsWith("folder:") ? filter.substring(7) : tr("Todas as notas");
        }
    }
    void viewMenu() {
        UiPanel p = new UiPanel(this, "Visualização", null, "grid");
        String[][] views = {{"list", "Visualização em lista", "queue"}, {"card", "Visualização em cartão", "collection"}, {"grid", "Visualização em grelha", "grid"}};
        for (String[] v : views) p.action(view.equals(v[0]) ? "check" : v[2], v[1], null, false, () -> { view = v[0]; getSharedPreferences("notepad", 0).edit().putString("view", view).apply(); list(); });
        String[][] sorts = {{"updated", "Ordenar por edição"}, {"created", "Ordenar por criação"}, {"title", "Ordenar por título (A–Z)"}};
        for (String[] v : sorts) p.action(sort.equals(v[0]) ? "check" : "filters", v[1], null, false, () -> { sort = v[0]; getSharedPreferences("notepad", 0).edit().putString("sort", sort).apply(); list(); });
        p.show();
    }
    void folders() {
        worker.execute(() -> {
            List<String> folders; try (NotepadStore pad = new NotepadStore(this)) { folders = pad.folders(); }
            int bin = NotepadStore.trashed(this).size();
            PlusUi.post(this, () -> {
                UiPanel p = new UiPanel(this, "Pastas", notes.size() + " " + tr(notes.size() == 1 ? "nota" : "notas"), "folder");
                String[][] base = {{"all", "Todas as notas", "note"}, {"pinned", "Fixadas", "pin"}, {"tasks", "Com tarefas", "check"}, {"bible", "Com passagens", "book"}, {"books", "Notas de livros", "pdfbook"}};
                for (String[] f : base) p.action(filter.equals(f[0]) ? "check" : f[2], f[1], null, false, () -> { filter = f[0]; tab = "notes"; list(); });
                for (String f : folders) p.action(filter.equals("folder:" + f) ? "check" : "folder", f, count(f) + "", false, () -> { filter = "folder:" + f; tab = "notes"; list(); });
                p.action("add", "Nova pasta…", null, false, () -> ask("Nova pasta", "Nome da pasta", "", name -> { filter = "folder:" + name; toast("Pasta criada: guarde uma nota nela."); NotepadStore.Note n = blank(); n.folder = name; editor(n); }));
                p.action("trash", "Lixo", bin + "", false, this::trash);
                p.action("share", "Enviar notas para o computador", tr("Ficheiro .seekynotes para o Seeky no Windows"), false, this::sendToComputer);
                p.action("import", "Importar notas do computador", tr("Ficheiro .seekynotes do Seeky no Windows"), false, this::importFromComputer);
                p.show();
            });
        });
    }
    // ---- notas entre o telemóvel e o computador (.seekynotes) ----
    void sendToComputer() {
        UiPanel p = new UiPanel(this, "Enviar notas para o computador", tr("Abra o ficheiro no Seeky para Windows: Bloco de notas → Telemóvel → Importar"), "share");
        p.action("share", "Partilhar", tr("Email, Drive, WhatsApp, Bluetooth…"), false, () -> worker.execute(() -> {
            try {
                NotepadTransfer.Result r = new NotepadTransfer.Result(); byte[] data = NotepadTransfer.export(this, r);
                File f = ShareTools.temp(this, NotesTransfer.fileName()); java.nio.file.Files.write(f.toPath(), data);
                PlusUi.post(this, () -> { if (r.locked > 0) toast(r.locked + " " + tr(r.locked == 1 ? "nota bloqueada ficou só no telemóvel." : "notas bloqueadas ficaram só no telemóvel.")); ShareTools.send(this, ShareTools.tempUri(this, f), f.getName(), NotesTransfer.MIME); });
            } catch (Exception e) { AppDiagnostics.record(this, "notes-transfer", e); PlusUi.post(this, () -> toast("Não foi possível preparar as notas.")); }
        }));
        p.action("folder", "Guardar num ficheiro", tr("Escolha a pasta (por exemplo, Transferências ou Drive)"), false, () -> { try { startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(NotesTransfer.MIME).putExtra(Intent.EXTRA_TITLE, NotesTransfer.fileName()), TRANSFER_OUT); } catch (Exception e) { toast("Não há onde guardar ficheiros neste telefone."); } });
        p.show();
    }
    void importFromComputer() { try { startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), TRANSFER_IN); } catch (Exception e) { toast("Não há onde escolher ficheiros neste telefone."); } }
    void transferResult(int request, Uri uri) {
        worker.execute(() -> {
            try {
                if (request == TRANSFER_OUT) {
                    NotepadTransfer.Result r = new NotepadTransfer.Result(); byte[] data = NotepadTransfer.export(this, r);
                    try (OutputStream out = getContentResolver().openOutputStream(uri)) { if (out == null) throw new IOException(); out.write(data); }
                    PlusUi.post(this, () -> toast(r.added + " " + tr(r.added == 1 ? "nota guardada para o computador." : "notas guardadas para o computador.")));
                } else {
                    byte[] data; try (InputStream in = getContentResolver().openInputStream(uri)) { if (in == null) throw new IOException(); data = ContentText.read(in, NotesTransfer.MAX_FILE + 1); }
                    NotepadTransfer.Result r = NotepadTransfer.restore(this, data);
                    PlusUi.post(this, () -> { toast(r.added + " " + tr(r.added == 1 ? "nota importada" : "notas importadas") + (r.skipped > 0 ? " · " + r.skipped + " " + tr("já existiam") : "")); list(); });
                }
            } catch (Exception e) { AppDiagnostics.record(this, "notes-transfer", e); String m = e.getMessage(); PlusUi.post(this, () -> toast(m == null || m.isEmpty() ? tr("Não foi possível concluir.") : m)); }
        });
    }
    int count(String folder) { int n = 0; for (NotepadStore.Note x : notes) if (x.folder.equals(folder)) n++; return n; }
    boolean matches(NotepadStore.Note n) {
        if (filter.equals("pinned") && !n.pinned) return false;
        if (filter.equals("tasks") && NotepadText.tasks(n.body)[1] == 0) return false;
        if (filter.equals("bible") && BibleReferences.references(n.title + "\n" + n.body).isEmpty()) return false;
        if (filter.equals("books") && n.material <= 0 && n.source.isEmpty()) return false;
        if (filter.equals("book") && !(bookMaterial > 0 && n.material == bookMaterial || !bookUri.isEmpty() && bookUri.equals(n.source))) return false;
        if (filter.startsWith("folder:") && !n.folder.equals(filter.substring(7))) return false;
        if (!query.trim().isEmpty()) { String q = BibleGame.plain(query); String all = BibleGame.plain(n.title + " " + (n.locked ? "" : n.body) + " " + n.tags + " " + n.folder + " " + n.book()); for (String w : q.split(" ")) if (!all.contains(w)) return false; }
        return true;
    }
    TextView heading; FrameLayout filterBox; String filtersDrawn = "";
    /** 5.99: as pastas e os filtros à vista, numa faixa que desliza, com quantas notas tem cada um. */
    void drawFilters() {
        if (filterBox == null) return;
        boolean show = tab.equals("notes") && !filter.equals("book") && !notes.isEmpty();
        TreeMap<String, Integer> folders = new TreeMap<>(String.CASE_INSENSITIVE_ORDER); int pinned = 0, tasks = 0;
        if (show) for (NotepadStore.Note n : notes) { if (!n.folder.isEmpty()) folders.merge(n.folder, 1, Integer::sum); if (n.pinned) pinned++; if (NotepadText.tasks(n.body)[1] > 0) tasks++; }
        List<Object[]> chips = new ArrayList<>(); chips.add(new Object[]{"all", tr("Todas"), notes.size()});
        if (pinned > 0) chips.add(new Object[]{"pinned", tr("Fixadas"), pinned});
        for (Map.Entry<String, Integer> f : folders.entrySet()) chips.add(new Object[]{"folder:" + f.getKey(), f.getKey(), f.getValue()});
        if (tasks > 0) chips.add(new Object[]{"tasks", tr("Com tarefas"), tasks});
        show &= chips.size() > 1;
        StringBuilder now = new StringBuilder(filter).append(show); for (Object[] c : chips) now.append('|').append(c[0]).append(c[2]);
        if (now.toString().equals(filtersDrawn)) return;
        filtersDrawn = now.toString();
        int before = filterBox.getChildCount() > 0 ? filterBox.getChildAt(0).getScrollX() : 0;
        filterBox.removeAllViews(); filterBox.setVisibility(show ? View.VISIBLE : View.GONE); if (!show) return;
        LinearLayout row = s.row(); row.setPadding(dp(2), dp(4), dp(2), dp(2));
        for (Object[] c : chips) {
            String key = (String) c[0]; boolean on = filter.equals(key);
            LinearLayout chip = s.row(); chip.setPadding(dp(14), 0, dp(12), 0); chip.setBackground(on ? GlassDrawable.tinted(this, s.p.accent, -1) : new GlassDrawable(this, false, false, -1));
            TextView name = s.text((String) c[1], 14, on ? s.p.onAccent : s.p.ink, true); name.setSingleLine(true); name.setMaxWidth(dp(180)); name.setEllipsize(TextUtils.TruncateAt.END); chip.addView(name);
            TextView many = s.text(String.valueOf(c[2]), 12.5f, on ? s.p.onAccent : s.p.muted, false); many.setPadding(dp(7), 0, 0, 0); chip.addView(many);
            chip.setSelected(on); chip.setContentDescription(c[1] + ", " + c[2] + " " + tr((Integer) c[2] == 1 ? "nota" : "notas"));
            chip.setOnClickListener(v -> { filter = on ? "all" : key; heading.setText(heading()); drawList(); }); Motion.touch(chip);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, dp(40)); lp.rightMargin = dp(8); row.addView(chip, lp);
        }
        HorizontalScrollView strip = s.scroller(row); filterBox.addView(strip, new FrameLayout.LayoutParams(-1, -2)); strip.post(() -> strip.scrollTo(before, 0));
    }
    void drawList() {
        if (listBox == null) return;
        listBox.removeAllViews();
        drawFilters();
        if (tab.equals("tasks")) { drawTasks(); return; }
        List<NotepadStore.Note> shown = new ArrayList<>();
        for (NotepadStore.Note n : notes) if (matches(n)) shown.add(n);
        Comparator<NotepadStore.Note> order = sort.equals("title") ? (x, y) -> x.shownTitle().compareToIgnoreCase(y.shownTitle()) : sort.equals("created") ? (x, y) -> Long.compare(y.created, x.created) : (x, y) -> Long.compare(y.updated, x.updated);
        shown.sort(order);
        if (shown.isEmpty()) {
            LinearLayout empty = s.card(); empty.setPadding(dp(18), dp(18), dp(18), dp(18));
            empty.addView(s.text(notes.isEmpty() ? "Comece o seu bloco de notas" : filter.equals("book") ? "Ainda não há notas deste livro" : "Nenhuma nota encontrada", 18, s.p.ink, true));
            empty.addView(s.text(notes.isEmpty() ? "Escreva ideias, sermões, estudos e tarefas, com títulos, cores, listas, imagens, desenhos e gravações. Passagens como \"João 3:16\" são reconhecidas: toque para as ler." : filter.equals("book") ? "Escreva aqui as notas da leitura; também pode criá-las no leitor (ferramenta Notas) sem sair do livro." : "Tente outra palavra ou outra pasta.", 14, s.p.muted, false));
            empty.addView(s.button("Nova nota", true, () -> editor(blank())), s.gap(12));
            listBox.addView(empty, s.gap(8));
            return;
        }
        LinkedHashMap<String, List<NotepadStore.Note>> sections = new LinkedHashMap<>();
        List<NotepadStore.Note> pinned = new ArrayList<>();
        for (NotepadStore.Note n : shown) if (n.pinned && !filter.equals("pinned")) pinned.add(n);
        if (!pinned.isEmpty()) sections.put(tr("Fixadas"), pinned);
        long now = System.currentTimeMillis();
        for (NotepadStore.Note n : shown) { if (pinned.contains(n)) continue; String key = sort.equals("title") ? tr("Notas") : section(sort.equals("created") ? n.created : n.updated, now); sections.computeIfAbsent(key, k -> new ArrayList<>()).add(n); }
        for (Map.Entry<String, List<NotepadStore.Note>> e : sections.entrySet()) {
            TextView h = s.text(e.getKey(), 15, s.p.muted, true); h.setPadding(dp(4), dp(14), 0, dp(7)); listBox.addView(h);
            if (view.equals("list")) {
                LinearLayout group = s.column(); group.setBackground(new GlassDrawable(this, false, false, 22)); group.setPadding(dp(16), dp(4), dp(16), dp(4));
                for (int i = 0; i < e.getValue().size(); i++) { if (i > 0) { View line = new View(this); line.setBackgroundColor(s.p.line); group.addView(line, new LinearLayout.LayoutParams(-1, Math.max(1, dp(.7f)))); } group.addView(row(e.getValue().get(i))); }
                listBox.addView(group);
            } else if (view.equals("grid")) {
                List<NotepadStore.Note> items = e.getValue();
                for (int i = 0; i < items.size(); i += 2) {
                    LinearLayout r = s.row(); r.setGravity(Gravity.TOP);
                    for (int k = 0; k < 2; k++) { LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1); if (k == 0) lp.rightMargin = dp(10); if (i + k < items.size()) r.addView(tile(items.get(i + k)), lp); else { lp.height = 0; r.addView(new View(this), lp); } }
                    listBox.addView(r, s.gap(i == 0 ? 0 : 10));
                }
            } else for (int i = 0; i < e.getValue().size(); i++) listBox.addView(card(e.getValue().get(i)), s.gap(i == 0 ? 0 : 10));
        }
    }
    static String section(long t, long now) {
        Calendar c = Calendar.getInstance(); c.setTimeInMillis(now); c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
        long today = c.getTimeInMillis(), day = 86400000L;
        if (t >= today) return "Hoje"; if (t >= today - day) return "Ontem"; if (t >= today - 7 * day) return "7 dias anteriores"; if (t >= today - 30 * day) return "30 dias anteriores";
        String m = new SimpleDateFormat("LLLL 'de' yyyy", new Locale("pt", "PT")).format(new Date(t));
        return Character.toUpperCase(m.charAt(0)) + m.substring(1);
    }
    String when(long t) { return android.text.format.DateUtils.isToday(t) ? DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date(t)) : new SimpleDateFormat("dd/MM", Locale.ROOT).format(new Date(t)); }
    String preview(NotepadStore.Note n) {
        if (n.locked) return tr("Nota bloqueada");
        // polish: lines joined with " · " and the task boxes left out (they showed as ☐ ☑ in the list)
        String p = NotepadText.plain(n.body.replaceAll("!\\[[^\\]]*\\]\\(note-img:[^)]*\\)", "")).replaceAll("(?m)^[☐☑]\\s*", "").replaceAll("\\s*\\n+\\s*", " · ").replaceAll("\\s+", " ").trim();
        String t = n.shownTitle(); if (n.title.trim().isEmpty() && p.startsWith(t)) p = p.substring(t.length()).replaceFirst("^\\s*·\\s*", "").trim();
        int[] table = p.isEmpty() ? NotepadText.tableSize(n.body) : null;
        /* 5.101: uma tabela ainda por preencher diz o que é, em vez de mostrar barras */
        if (table != null) return tr("Tabela") + " · " + UiRows.count(this, table[0], "linha", "linhas") + " × " + UiRows.count(this, table[1], "coluna", "colunas");
        return p;
    }
    /** Small icons for what a note holds: tasks done/total, passages, pictures, recordings, reminder, lock. */
    View markRow(NotepadStore.Note n) {
        LinearLayout row = s.row(); int[] tasks = NotepadText.tasks(n.body); long now = System.currentTimeMillis();
        Object[][] marks = {{"checklist", tasks[1] > 0 ? tasks[0] + "/" + tasks[1] : null, tasks[1] > 0, "Tarefas feitas"}, {"passage", null, !n.locked && !BibleReferences.references(n.body).isEmpty(), "Com passagens bíblicas"}, {"image", null, !n.locked && n.body.contains("note-img:"), "Com imagens"}, {"wave", null, !n.locked && n.body.contains("note-audio:"), "Com gravações"}, {"clock", null, n.reminder > now, "Com lembrete"}, {"lock", null, n.locked, "Bloqueada"}};
        for (Object[] m : marks) {
            if (!(Boolean) m[2]) continue;
            LinearLayout one = s.row(); one.setPadding(dp(5), 0, 0, 0);
            one.addView(NoteIcons.of(this, (String) m[0], s.p.muted), new LinearLayout.LayoutParams(dp(15), dp(15)));
            if (m[1] != null) { TextView t = s.text((String) m[1], 12, s.p.muted, false); t.setPadding(dp(3), 0, 0, 0); one.addView(t); }
            one.setContentDescription(tr((String) m[3]) + (m[1] == null ? "" : " " + m[1])); one.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
            row.addView(one);
        }
        return row.getChildCount() == 0 ? null : row;
    }
    TextView chip(String text) { TextView t = s.text(text, 12.5f, s.p.muted, false); t.setPadding(dp(7), dp(2), dp(7), dp(2)); t.setBackground(s.round(s.p.tint, 6)); return t; }
    View folderLine(NotepadStore.Note n) {
        LinearLayout r = s.row(); r.setPadding(0, dp(6), 0, 0);
        boolean list = view.equals("list"), place = !n.book().isEmpty() || !n.folder.isEmpty(); // 5.90: sem "Sem pasta" repetido em cada nota
        if (!list) { TextView at = s.text(when(n.updated), 12.5f, s.p.muted, false); at.setPadding(0, 0, dp(10), 0); r.addView(at); }
        if (place) r.addView(NoteIcons.of(this, !n.book().isEmpty() ? "book" : "folder", s.p.muted), new LinearLayout.LayoutParams(dp(15), dp(15)));
        TextView f = s.text(place ? !n.book().isEmpty() ? n.book() : n.folder : "", 12.5f, s.p.muted, false); f.setSingleLine(true); f.setEllipsize(TextUtils.TruncateAt.END); f.setPadding(dp(5), 0, dp(6), 0);
        r.addView(f, new LinearLayout.LayoutParams(0, -2, 1));
        if (list && !place && markRow(n) == null) r.setVisibility(View.GONE);
        View m = markRow(n); if (m != null) r.addView(m);
        return r;
    }
    void bind(View v, NotepadStore.Note n) { v.setContentDescription(n.shownTitle()); v.setOnClickListener(x -> edit(n.id)); v.setOnLongClickListener(x -> { noteMenu(n); return true; }); Motion.touch(v); }
    View row(NotepadStore.Note n) {
        LinearLayout r = s.column(); r.setPadding(0, dp(12), 0, dp(12));
        TextView t = s.text(n.shownTitle(), 17, s.p.ink, true); t.setSingleLine(true); t.setEllipsize(TextUtils.TruncateAt.END); r.addView(t);
        LinearLayout second = s.row(); second.setPadding(0, dp(5), 0, 0);
        second.addView(chip(when(n.updated)));
        TextView p = s.text(preview(n), 14, s.p.muted, false); p.setSingleLine(true); p.setEllipsize(TextUtils.TruncateAt.END); p.setPadding(dp(8), 0, 0, 0);
        second.addView(p, new LinearLayout.LayoutParams(0, -2, 1));
        r.addView(second); r.addView(folderLine(n));
        bind(r, n); return r;
    }
    /** polish: a drawn check box (rounded square, filled with a tick when done) instead of the ☐ ☑ characters. */
    View taskBox(boolean done) {
        FrameLayout f = new FrameLayout(this); FrameLayout box = new FrameLayout(this);
        android.graphics.drawable.GradientDrawable g = new LiquidShape(); g.setCornerRadius(dp(6)); g.setColor(done ? s.p.accent : 0); g.setStroke(dp(2), done ? s.p.accent : s.p.muted); box.setBackground(g);
        if (done) box.addView(new Icons(this, "check", s.p.onAccent), new FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER));
        f.addView(box, new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.START | Gravity.TOP)); ((FrameLayout.LayoutParams) box.getLayoutParams()).topMargin = dp(1);
        f.setClickable(true); return f;
    }
    int tint(NotepadStore.Note n) { return n.color == 0 ? s.p.surface : blend(s.p.surface, n.color, s.p.light ? .5f : .22f); }
    /** 5.91: cartões de vidro; a cor escolhida para a nota tinge o vidro. */
    GlassDrawable glass(NotepadStore.Note n, int radius) { GlassDrawable g = new GlassDrawable(this, false, false, radius); if (n.color != 0) g.base = tint(n) | 0xff000000; return g; }
    View card(NotepadStore.Note n) {
        LinearLayout whole = s.column(); whole.setBackground(glass(n, 22)); whole.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout c = s.column(); Bitmap picture = firstImage(n);
        if (picture == null) whole.addView(c); else {
            // 5.99: a primeira fotografia da nota ao lado do texto, de cantos redondos
            LinearLayout side = s.row(); side.setGravity(Gravity.TOP); side.addView(c, new LinearLayout.LayoutParams(0, -2, 1));
            ScanImage iv = new ScanImage(this, 14); iv.setScaleType(ImageView.ScaleType.CENTER_CROP); iv.setImageBitmap(picture); LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(74), dp(74)); ip.leftMargin = dp(12); side.addView(iv, ip); whole.addView(side);
        }
        LinearLayout top = s.row();
        TextView t = s.text(n.shownTitle(), 18, s.p.ink, true); t.setMaxLines(2); t.setEllipsize(TextUtils.TruncateAt.END); top.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        if (n.pinned) top.addView(NoteIcons.of(this, "pin", s.p.accent), new LinearLayout.LayoutParams(dp(18), dp(18)));
        c.addView(top);
        String pv = preview(n); if (!pv.isEmpty()) { TextView p = s.text(pv, 14, s.p.muted, false); p.setMaxLines(2); p.setEllipsize(TextUtils.TruncateAt.END); p.setPadding(0, dp(4), 0, 0); c.addView(p); }
        whole.addView(folderLine(n));
        int[] done = NotepadText.tasks(n.body); if (done[1] > 0 && !n.locked) { LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, dp(4)); bp.topMargin = dp(10); whole.addView(progress(done[0], done[1]), bp); }
        bind(whole, n); return whole;
    }
    /** 5.99: quanto falta das tarefas da nota. */
    View progress(int done, int all) {
        LinearLayout bar = s.row(); bar.setBackground(s.round(s.p.ink & 0xffffff | 0x18000000, 2)); bar.setClipToOutline(true); bar.setWeightSum(all);
        View fill = new View(this); fill.setBackground(s.round(s.p.accent, 2)); bar.addView(fill, new LinearLayout.LayoutParams(0, -1, done)); return bar;
    }
    View tile(NotepadStore.Note n) {
        FrameLayout f = new FrameLayout(this);
        LinearLayout c = s.column(); c.setBackground(glass(n, 20)); c.setPadding(dp(14), dp(14), dp(14), dp(12)); c.setMinimumHeight(dp(130));
        TextView t = s.text(n.shownTitle(), 17, s.p.ink, true); t.setMaxLines(3); t.setEllipsize(TextUtils.TruncateAt.END); t.setPadding(0, 0, n.pinned ? dp(18) : 0, 0); c.addView(t);
        String pv = preview(n); if (!pv.isEmpty()) { TextView p = s.text(pv, 13.5f, s.p.muted, false); p.setMaxLines(3); p.setEllipsize(TextUtils.TruncateAt.END); p.setPadding(0, dp(4), 0, 0); c.addView(p); }
        Bitmap thumb = firstImage(n); if (thumb != null) { ScanImage iv = new ScanImage(this, 14); iv.setScaleType(ImageView.ScaleType.CENTER_CROP); iv.setImageBitmap(thumb); LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(96)); lp.topMargin = dp(8); c.addView(iv, lp); }
        LinearLayout foot = s.row(); foot.setPadding(0, dp(10), 0, 0); foot.addView(chip(when(n.updated))); View m = markRow(n); if (m != null) { m.setPadding(dp(6), 0, 0, 0); foot.addView(m); } c.addView(foot);
        f.addView(c, new FrameLayout.LayoutParams(-1, -2));
        if (n.pinned) { View pin = NoteIcons.of(this, "pin", s.p.accent); FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(18), dp(18), Gravity.TOP | Gravity.END); lp.rightMargin = dp(12); lp.topMargin = dp(14); f.addView(pin, lp); } // polish: the same pin as in the other views
        bind(f, n); return f;
    }
    Bitmap firstImage(NotepadStore.Note n) { if (n.locked) return null; for (NotepadDoc.Block b : NotepadDoc.parse(n.body)) if (b.kind.equals("image")) return NotepadRender.bitmap(this, b.ref, dp(160)); return null; }
    static int blend(int a, int b, float t) { return Color.rgb((int) (Color.red(a) + (Color.red(b) - Color.red(a)) * t), (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * t), (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t)); }

    // ---- tasks tab: every task of every note (5.63: with a reminder that rings, sorting and a folding "Concluídas") ----
    static final int ALARM = 0xffd64545;
    static final class Task { NotepadStore.Note note; int line; String text; boolean done; TaskAlarms.Alarm alarm; }
    List<Task> tasks() {
        List<Task> out = new ArrayList<>(); Map<String, TaskAlarms.Alarm> alarms = new HashMap<>();
        for (TaskAlarms.Alarm a : TaskAlarms.all(this)) alarms.put(a.note + "\n" + a.text, a);
        for (NotepadStore.Note n : notes) {
            if (n.locked || !matches(n)) continue;
            String[] lines = n.body.split("\n", -1);
            for (int i = 0; i < lines.length; i++) {
                String l = lines[i].trim().replaceFirst("^\\[[cd]\\] ", "");
                if (!l.matches("^\\[[ xX]\\].*") || l.length() <= 3) continue; // 5.90: uma caixa ainda sem texto não é uma tarefa
                String text = NotepadText.strip(l).trim(); if (text.isEmpty()) continue;
                if (!query.trim().isEmpty() && !BibleGame.plain(text).contains(BibleGame.plain(query))) continue;
                Task t = new Task(); t.note = n; t.line = i; t.text = text; t.done = l.charAt(1) != ' '; t.alarm = alarms.get(n.id + "\n" + TaskAlarms.key(text)); out.add(t);
            }
        }
        boolean byAlarm = "alarm".equals(getSharedPreferences("notepad", 0).getString("task_sort", "recent"));
        long now = System.currentTimeMillis();
        Collections.sort(out, (x, y) -> {
            if (byAlarm) { long a = when(x, now), b = when(y, now); if (a != b) return a < 0 ? 1 : b < 0 ? -1 : Long.compare(a, b); }
            if (x.note.updated != y.note.updated) return Long.compare(y.note.updated, x.note.updated);
            return Integer.compare(y.line, x.line); // the newest task is the last one written
        });
        return out;
    }
    static long when(Task t, long now) { return t.alarm == null ? -1 : Math.max(0, TaskTime.next(t.alarm.at, t.alarm.repeat, now, TimeZone.getDefault())); }
    String alarmLabel(TaskAlarms.Alarm a) {
        long next = TaskTime.next(a.at, a.repeat, System.currentTimeMillis(), TimeZone.getDefault());
        return TaskTime.label(next > 0 ? next : a.at, a.repeat, TimeZone.getDefault(), AppLanguage.english(this) ? Locale.ENGLISH : new Locale("pt", "PT")).replace(" · " + TaskTime.name(a.repeat), " · " + tr(TaskTime.name(a.repeat)));
    }
    void drawTasks() {
        List<Task> all = tasks(); List<View> open = new ArrayList<>(), done = new ArrayList<>();
        for (Task task : all) {
            LinearLayout r = s.row(); r.setPadding(dp(4), dp(10), dp(4), dp(10)); r.setGravity(Gravity.TOP);
            View box = taskBox(task.done); box.setContentDescription(tr(task.done ? "Desmarcar" : "Marcar como feita")); box.setOnClickListener(v -> toggleTask(task)); r.addView(box, new LinearLayout.LayoutParams(dp(40), dp(32)));
            LinearLayout col = s.column(); TextView t = s.text(task.text, 16, task.done ? s.p.muted : s.p.ink, false); if (task.done) t.setPaintFlags(t.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG); col.addView(t);
            if (task.alarm != null && !task.done) {
                LinearLayout when = s.row(); when.setPadding(0, dp(3), 0, dp(1));
                when.addView(NoteIcons.of(this, "clock", ALARM), new LinearLayout.LayoutParams(dp(14), dp(14)));
                TextView at = s.text(alarmLabel(task.alarm), 12.5f, ALARM, false); at.setPadding(dp(5), 0, 0, 0); when.addView(at); col.addView(when);
            }
            TextView from = s.text(task.note.shownTitle(), 12.5f, s.p.muted, false); from.setSingleLine(true); from.setEllipsize(TextUtils.TruncateAt.END); col.addView(from);
            r.addView(col, new LinearLayout.LayoutParams(0, -2, 1)); r.setOnClickListener(v -> taskSheet(task)); Motion.touch(r);
            (task.done ? done : open).add(r);
        }
        if (open.isEmpty() && done.isEmpty()) { LinearLayout e = s.card(); e.addView(s.text("Sem tarefas", 18, s.p.ink, true)); e.addView(s.text("Toque no lápis para criar uma tarefa com lembrete, ou escreva \"[ ] \" numa nota. Todas as tarefas das notas aparecem aqui.", 14, s.p.muted, false)); listBox.addView(e, s.gap(8)); return; }
        boolean byAlarm = "alarm".equals(getSharedPreferences("notepad", 0).getString("task_sort", "recent"));
        LinearLayout sortRow = s.row(); sortRow.setPadding(dp(4), dp(6), dp(4), 0);
        TextView sortBy = s.text(tr(byAlarm ? "Ordenar por hora do lembrete" : "Ordenar por mais recente") + "  ▾", 13.5f, s.p.accent, true); sortBy.setContentDescription(tr("Ordenar")); sortBy.setOnClickListener(v -> taskSort()); Motion.touch(sortBy);
        sortRow.addView(sortBy); listBox.addView(sortRow);
        boolean foldDone = getSharedPreferences("notepad", 0).getBoolean("tasks_done_folded", false);
        for (int part = 0; part < 2; part++) {
            List<View> rows = part == 0 ? open : done; if (rows.isEmpty()) continue;
            boolean folded = part == 1 && foldDone;
            TextView h = s.text((part == 0 ? tr("Por fazer") : tr("Concluídas")) + " · " + rows.size(), 19, s.p.ink, true);
            // polish: a drawn chevron (it was a text symbol) that turns when the finished tasks fold away
            LinearLayout headRow = s.row(); headRow.setPadding(dp(4), dp(18), 0, dp(8)); headRow.addView(h);
            if (part == 1) {
                Icons chevron = new Icons(this, "chevron", s.p.muted); chevron.setRotation(folded ? 0 : 90); LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(dp(18), dp(18)); cp.leftMargin = dp(10); headRow.addView(chevron, cp);
                headRow.setContentDescription(tr(folded ? "Mostrar as concluídas" : "Esconder as concluídas")); headRow.setOnClickListener(v -> { getSharedPreferences("notepad", 0).edit().putBoolean("tasks_done_folded", !folded).apply(); drawList(); }); headRow.setMinimumHeight(dp(48));
            }
            listBox.addView(headRow); if (folded) continue;
            LinearLayout group = s.column(); group.setBackground(new GlassDrawable(this, false, false, 22)); group.setPadding(dp(12), dp(2), dp(12), dp(2));
            for (int i = 0; i < Math.min(rows.size(), part == 0 ? 500 : 50); i++) { if (i > 0) { View line = new View(this); line.setBackgroundColor(s.p.line); group.addView(line, new LinearLayout.LayoutParams(-1, Math.max(1, dp(.7f)))); } group.addView(rows.get(i)); }
            listBox.addView(group);
        }
    }
    void taskSort() {
        android.content.SharedPreferences p = getSharedPreferences("notepad", 0); String now = p.getString("task_sort", "recent");
        UiPanel panel = new UiPanel(this, "Ordenar tarefas", null, "filters");
        panel.action(now.equals("recent") ? "check" : "clock", "Ordenar por mais recente", null, false, () -> { p.edit().putString("task_sort", "recent").apply(); drawList(); });
        panel.action(now.equals("alarm") ? "check" : "timer", "Ordenar por hora do lembrete", null, false, () -> { p.edit().putString("task_sort", "alarm").apply(); drawList(); });
        panel.show();
    }
    void refreshTasks() { List<NotepadStore.Note> all = NotepadStore.all(this); PlusUi.post(this, () -> { notes = all; drawList(); }); }
    void toggleTask(NotepadStore.Note n, int line) { for (Task t : tasks()) if (t.note.id == n.id && t.line == line) { toggleTask(t); return; } }
    void toggleTask(Task t) {
        worker.execute(() -> {
            NotepadStore.Note fresh = NotepadStore.load(this, t.note.id); if (fresh == null) return;
            fresh.body = NotepadText.toggle(fresh.body, t.line); NotepadStore.save(this, fresh);
            if (!t.done && t.alarm != null && !TaskTime.repeats(t.alarm.repeat)) TaskAlarms.remove(this, t.note.id, t.text); // done: a one-off alarm no longer rings
            refreshTasks();
        });
    }
    /** Touching a task: change its text or its reminder, open its note, or delete it. */
    void taskSheet(Task t) {
        UiPanel p = new UiPanel(this, t.text, t.note.shownTitle(), "tasks");
        p.action("edit", "Editar a tarefa", null, false, () -> ask("Editar a tarefa", "O que precisa de fazer?", t.text, text -> worker.execute(() -> {
            NotepadStore.Note fresh = NotepadStore.load(this, t.note.id); if (fresh == null) return;
            String[] lines = fresh.body.split("\n", -1); if (t.line >= lines.length) return;
            String old = lines[t.line]; int at = old.indexOf(']'); if (at < 0) return;
            lines[t.line] = old.substring(0, at + 1) + " " + text.replace("\n", " "); fresh.body = String.join("\n", lines); NotepadStore.save(this, fresh);
            TaskAlarms.rename(this, t.note.id, t.text, text); refreshTasks();
        })));
        p.action("clock", t.alarm == null ? "Adicionar lembrete" : "Mudar o lembrete", t.alarm == null ? tr("Uma notificação à hora que escolher") : alarmLabel(t.alarm), false, () -> chooseAlarm(t.alarm == null ? 0 : TaskTime.next(t.alarm.at, t.alarm.repeat, System.currentTimeMillis(), TimeZone.getDefault()), t.alarm == null ? TaskTime.ONCE : t.alarm.repeat, (at, repeat) -> worker.execute(() -> { TaskAlarms.set(this, t.note.id, t.text, at, repeat); refreshTasks(); })));
        if (t.alarm != null) p.action("close", "Tirar o lembrete", null, false, () -> worker.execute(() -> { TaskAlarms.remove(this, t.note.id, t.text); refreshTasks(); }));
        p.action("note", "Abrir a nota", t.note.shownTitle(), false, () -> edit(t.note.id));
        p.danger("Apagar a tarefa", () -> worker.execute(() -> {
            NotepadStore.Note fresh = NotepadStore.load(this, t.note.id); if (fresh == null) return;
            List<String> lines = new ArrayList<>(Arrays.asList(fresh.body.split("\n", -1))); if (t.line >= lines.size()) return;
            lines.remove(t.line); fresh.body = String.join("\n", lines); NotepadStore.save(this, fresh);
            TaskAlarms.remove(this, t.note.id, t.text); refreshTasks();
        }));
        p.show();
    }
    interface AlarmChosen { void take(long at, String repeat); }
    /** Date, then hour, then how often: the reminder of a task. */
    void chooseAlarm(long start, String repeat, AlarmChosen done) {
        Calendar c = Calendar.getInstance(); if (start > 0) c.setTimeInMillis(start); else { c.add(Calendar.HOUR_OF_DAY, 1); c.set(Calendar.MINUTE, 0); }
        new DatePickerDialog(this, (v, y, m, d) -> new TimePickerDialog(this, (tv, h, min) -> {
            Calendar t = Calendar.getInstance(); t.set(y, m, d, h, min, 0); t.set(Calendar.MILLISECOND, 0); long at = t.getTimeInMillis();
            String[] names = TaskTime.REPEAT_NAMES.clone();
            int chosen = Math.max(0, Arrays.asList(TaskTime.REPEATS).indexOf(repeat));
            new UiDialog.Builder(this).setTitle("Repetir").setSingleChoiceItems(names, chosen, (dialog, i) -> {
                dialog.dismiss(); String r = TaskTime.REPEATS[i];
                if (!TaskTime.repeats(r) && at <= System.currentTimeMillis()) { toast("Escolha uma hora no futuro."); return; }
                Notify.ask(this); askExact(); done.take(at, r);
                toast(tr("Lembrete para") + " " + TaskTime.label(TaskTime.next(at, r, System.currentTimeMillis(), TimeZone.getDefault()), r, TimeZone.getDefault(), new Locale("pt", "PT")));
            }).setNegativeButton("Cancelar", null).show();
        }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), true).show(), c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
    }
    /** Android 12+ may only ring "about" the time unless "Alarmes e lembretes" is allowed: ask once. */
    void askExact() {
        if (TaskAlarms.exact(this) || android.os.Build.VERSION.SDK_INT < 31) return;
        android.content.SharedPreferences p = getSharedPreferences("notepad", 0); if (p.getBoolean("asked_exact", false)) return; p.edit().putBoolean("asked_exact", true).apply();
        new UiDialog.Builder(this).setTitle("Lembretes à hora certa").setMessage("Para a notificação chegar exatamente à hora marcada, permita \"Alarmes e lembretes\" ao Seeky.")
            .setPositiveButton("Permitir", (d, w) -> { try { startActivity(new Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, android.net.Uri.parse("package:" + getPackageName()))); } catch (Exception e) { toast("Abra Definições › Apps › Seeky › Alarmes e lembretes."); } })
            .setNegativeButton("Agora não", null).show();
    }
    /** A new task with, if wanted, the hour of its reminder (a notification rings then, even with the Seeky closed). */
    void newTask() {
        LinearLayout form = PlusUi.column(this);
        EditText input = PlusUi.input(this, "O que precisa de fazer?", "", 200); form.addView(input);
        long[] at = {0}; String[] repeat = {TaskTime.ONCE};
        TextView when = s.text("", 14, s.p.accent, true); when.setPadding(dp(4), dp(14), dp(4), dp(6)); Motion.touch(when);
        Runnable show = () -> when.setText(at[0] <= 0 ? "⏰  " + tr("Adicionar lembrete (data e hora)") : "⏰  " + TaskTime.label(at[0], repeat[0], TimeZone.getDefault(), new Locale("pt", "PT")));
        show.run(); when.setTextColor(at[0] <= 0 ? s.p.accent : ALARM);
        when.setOnClickListener(v -> chooseAlarm(at[0], repeat[0], (t, r) -> { at[0] = t; repeat[0] = r; show.run(); when.setTextColor(ALARM); }));
        form.addView(when);
        new UiDialog.Builder(this).setTitle("Nova tarefa").setView(form).setPositiveButton("Guardar", (d, w) -> {
            String text = input.getText().toString().trim().replace("\n", " "); if (text.isEmpty()) return;
            worker.execute(() -> {
                NotepadStore.Note target = null;
                for (NotepadStore.Note n : NotepadStore.all(this)) if (n.title.equals(tr("Tarefas")) && !n.locked) { target = n; break; }
                if (target == null) { target = new NotepadStore.Note(); target.title = tr("Tarefas"); target.body = ""; }
                target.body = (target.body.isEmpty() || target.body.endsWith("\n") ? target.body : target.body + "\n") + "[ ] " + text;
                long id = NotepadStore.save(this, target);
                if (at[0] > 0) TaskAlarms.set(this, id, text, at[0], repeat[0]);
                refreshTasks();
            });
        }).setNegativeButton("Cancelar", null).show();
    }
    interface Chosen<T> { void take(T value); }
    void ask(String title, String hint, String value, Chosen<String> done) {
        EditText input = PlusUi.input(this, hint, value, 200);
        new UiDialog.Builder(this).setTitle(title).setView(input).setPositiveButton("Guardar", (d, w) -> { String t = input.getText().toString().trim(); if (!t.isEmpty()) done.take(t); }).setNegativeButton("Cancelar", null).show();
    }

    void noteMenu(NotepadStore.Note n) {
        UiPanel p = new UiPanel(this, n.shownTitle(), null, "note");
        p.action("edit", "Abrir", null, false, () -> edit(n.id));
        p.action("pin", n.pinned ? "Desafixar" : "Fixar no topo", null, false, () -> update(n, () -> n.pinned = !n.pinned));
        p.action("palette", "Cor do cartão", NotepadStore.COLOR_NAMES[colorIndex(n.color)], false, () -> chooseColor(n.color, c -> update(n, () -> n.color = c)));
        p.action("folder", "Mover para pasta", n.folder.isEmpty() ? tr("Sem pasta") : n.folder, false, () -> chooseFolder(n.folder, f -> update(n, () -> n.folder = f)));
        p.action("copy", "Duplicar", null, false, () -> worker.execute(() -> { NotepadStore.Note copy = NotepadStore.load(this, n.id); if (copy == null) return; copy.id = 0; copy.created = 0; copy.reminder = 0; copy.title = n.shownTitle() + " (" + tr("cópia") + ")"; NotepadStore.save(this, copy); PlusUi.post(this, this::list); }));
        if (!n.locked) p.action("share", "Partilhar", null, false, () -> share(n.shownTitle(), n.body));
        p.danger("Mover para o lixo", () -> worker.execute(() -> { try { NotepadStore.trash(this, n.id); } catch (Exception e) { AppDiagnostics.record(this, "notepad-trash", e); } PlusUi.post(this, () -> { toast("Nota movida para o lixo."); list(); }); }));
        p.show();
    }
    static int colorIndex(int color) { for (int i = 0; i < NotepadStore.COLORS.length; i++) if (NotepadStore.COLORS[i] == color) return i; return 0; }
    void update(NotepadStore.Note n, Runnable change) { change.run(); worker.execute(() -> { NotepadStore.Note fresh = NotepadStore.load(this, n.id); if (fresh == null) return; fresh.pinned = n.pinned; fresh.color = n.color; fresh.folder = n.folder; NotepadStore.save(this, fresh); PlusUi.post(this, this::list); }); }
    void chooseColor(int current, Chosen<Integer> done) {
        UiPanel p = new UiPanel(this, "Cor do cartão", null, "palette");
        for (int i = 0; i < NotepadStore.COLORS.length; i++) { final int c = NotepadStore.COLORS[i]; p.action(c == current ? "check" : "palette", NotepadStore.COLOR_NAMES[i], null, false, () -> done.take(c)); }
        p.show();
    }
    void chooseFolder(String current, Chosen<String> done) {
        worker.execute(() -> {
            List<String> folders; try (NotepadStore pad = new NotepadStore(this)) { folders = pad.folders(); }
            for (String d : new String[]{tr("Estudo bíblico"), tr("Sermões"), tr("Pessoal"), tr("Trabalho")}) if (!folders.contains(d)) folders.add(d);
            PlusUi.post(this, () -> {
                UiPanel p = new UiPanel(this, "Mover para pasta", null, "folder");
                p.action("close", "Sem pasta", null, false, () -> done.take(""));
                for (String f : folders) p.action(f.equals(current) ? "check" : "folder", f, null, false, () -> done.take(f));
                p.action("add", "Nova pasta…", null, false, () -> ask("Nova pasta", "Nome da pasta", "", done::take));
                p.show();
            });
        });
    }
    void newNote() {
        UiPanel p = new UiPanel(this, "Modelos", tr("Comece mais depressa"), "cards");
        p.action("note", "Nota em branco", null, false, () -> editor(blank()));
        p.action("check", "Lista de tarefas", null, false, () -> { NotepadStore.Note n = blank(); n.body = "[ ] \n"; editor(n); });
        for (String[] t : NotepadText.TEMPLATES) if (!t[0].startsWith("Lista")) p.action(t[0].contains("bíblico") || t[0].contains("Devocional") ? "book" : t[0].contains("Sermão") ? "speaker" : "note", t[0], null, false, () -> { NotepadStore.Note n = blank(); n.body = t[1]; if (t[0].contains("bíblico") || t[0].contains("Devocional") || t[0].contains("Sermão")) n.folder = tr(t[0].contains("Sermão") ? "Sermões" : "Estudo bíblico"); editor(n); });
        p.action("speaker", "Nota de voz", tr("Grave e guarde a gravação na nota"), false, () -> { NotepadStore.Note n = blank(); n.title = tr("Nota de voz"); editor(n); PlusUi.MAIN.postDelayed(() -> tool("record"), 300); });
        p.action("edit", "Desenho", null, false, () -> { NotepadStore.Note n = blank(); n.title = tr("Desenho"); editor(n); PlusUi.MAIN.postDelayed(() -> tool("draw"), 300); });
        p.show();
    }

    // ================================================================ trash
    void trash() {
        screen = "trash"; secure();
        LinearLayout content = s.page();
        content.addView(s.header("Lixo", "As notas ficam aqui até as restaurar ou esvaziar o lixo", this::list));
        LinearLayout box = s.column(); content.addView(box);
        worker.execute(() -> {
            List<NotepadStore.Trashed> items = NotepadStore.trashed(this);
            PlusUi.post(this, () -> {
                if (!screen.equals("trash")) return;
                if (items.isEmpty()) { box.addView(s.text("O lixo está vazio.", 15, s.p.muted, false)); return; }
                for (NotepadStore.Trashed t : items) box.addView(s.entry("note", t.title, DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(new Date(t.deleted)), () -> {
                    UiPanel p = new UiPanel(this, t.title, null, "trash");
                    p.action("restore", "Restaurar", null, false, () -> worker.execute(() -> { try { NotepadStore.restore(this, t.id); } catch (Exception e) { AppDiagnostics.record(this, "notepad-restore", e); } PlusUi.post(this, () -> { toast("Nota restaurada."); trash(); }); }));
                    p.danger("Apagar para sempre", () -> worker.execute(() -> { NotepadStore.forget(this, t.id); PlusUi.post(this, this::trash); }));
                    p.show();
                }), s.gap(8));
                box.addView(s.button("Esvaziar o lixo", false, () -> new UiDialog.Builder(this).setTitle("Esvaziar o lixo?").setMessage("As notas do lixo serão apagadas para sempre.").setPositiveButton("Esvaziar", (d, w) -> worker.execute(() -> { NotepadStore.forget(this, 0); PlusUi.post(this, this::trash); })).setNegativeButton("Cancelar", null).show()), s.gap(16));
            });
        });
    }

    // ================================================================ editor
    void edit(long id) {
        worker.execute(() -> { NotepadStore.Note n = NotepadStore.load(this, id); PlusUi.post(this, () -> {
            if (n == null) { toast("Esta nota já não existe."); list(); return; }
            if (n.locked) Auth.confirm(this, "Abrir nota bloqueada", () -> editor(n)); else editor(n);
        }); });
    }
    static final String[][] PAPERS = {{"", "Sem fundo"}, {"papel", "Papel"}, {"linhas", "Linhas"}, {"grelha", "Quadriculado"}, {"pontos", "Pontos"}, {"amarelo", "Amarelo"}, {"lilas", "Lilás"}, {"ceu", "Céu"}, {"menta", "Menta"}, {"noite", "Noite"}};
    /** {top colour, bottom colour, ink, muted, pattern colour} of a paper. */
    int[] paper(String kind) {
        switch (kind) {
            case "papel": return new int[]{0xfff2eadb, 0xffece1cc, 0xff2a2520, 0xff7a6f60, 0};
            case "linhas": return new int[]{0xfffdfdfb, 0xfffdfdfb, 0xff1f2328, 0xff6b7078, 0xffcfd8e6};
            case "grelha": return new int[]{0xffffffff, 0xffffffff, 0xff1f2328, 0xff6b7078, 0xffe0e4ea};
            case "pontos": return new int[]{0xfffafafa, 0xfffafafa, 0xff1f2328, 0xff6b7078, 0xffb9bec6};
            case "amarelo": return new int[]{0xfffff6cf, 0xfffff1b8, 0xff2b2610, 0xff7a6d2e, 0};
            case "lilas": return new int[]{0xffe7dcf7, 0xfffbe3ef, 0xff2a2340, 0xff6d6280, 0};
            case "ceu": return new int[]{0xffd6e8f6, 0xfff6fbff, 0xff1d2a36, 0xff5d6c78, 0};
            case "menta": return new int[]{0xffd5f3e3, 0xfff3fbf6, 0xff1d3328, 0xff5c7466, 0};
            case "noite": return new int[]{0xff232526, 0xff3b3e41, 0xfff2f2f2, 0xffb8b8b8, 0};
            default: return new int[]{s.p.bg, s.p.bg, s.p.ink, s.p.muted, 0};
        }
    }
    /** Lines, squares or dots that follow the text lines of the note. */
    static final class Pattern extends Drawable {
        final String kind; final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); final TextView owner;
        Pattern(String kind, int color, TextView owner) { this.kind = kind; this.owner = owner; p.setColor(color); p.setStrokeWidth(Math.max(1, owner.getResources().getDisplayMetrics().density)); }
        @Override public void draw(Canvas c) {
            Rect b = getBounds(); int step = Math.max(8, owner.getLineHeight()), top = owner.getPaddingTop() + (int) (step * .88f);
            if (kind.equals("linhas")) for (int y = top; y < b.bottom + step * 20; y += step) c.drawLine(b.left, y, b.right, y, p);
            else if (kind.equals("grelha")) { for (int y = top % step; y < b.bottom + step * 20; y += step) c.drawLine(b.left, y, b.right, y, p); for (int x = b.left; x < b.right; x += step) c.drawLine(x, b.top, x, b.bottom + step * 20, p); }
            else if (kind.equals("pontos")) { float r = p.getStrokeWidth() * 1.2f; for (int y = top % step; y < b.bottom + step * 20; y += step) for (int x = b.left + step / 2; x < b.right; x += step) c.drawCircle(x, y, r, p); }
        }
        @Override public void setAlpha(int a) {} @Override public void setColorFilter(ColorFilter f) {} @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
    void editor(NotepadStore.Note n) {
        screen = "edit"; note = n; dirty = false; readMode = false; undo.clear(); redo.clear(); lastSnapshot = n.body;
        live = new java.lang.ref.WeakReference<>(this); markInUse(this, n.id, n.locked ? tr(NoteVault.TITLE) : n.shownTitle()); secure();
        int[] pp = paper(n.paper); ink = pp[2]; muted = pp[3];
        editorRoot = s.column();
        GradientDrawable bg = new LiquidShape(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{pp[0], pp[1]}); editorRoot.setBackground(pp[0] == s.p.bg ? GlassBackdrop.of(this) : bg);
        setContentView(editorRoot); SystemBars.paint(this,pp[0],pp[1]);
        // Top bar: back · undo/redo · read/edit · more
        LinearLayout top = s.row(); top.setPadding(dp(14), dp(10), dp(14), dp(6));
        top.addView(circle("back", "Voltar", () -> { saveNow(); if (getIntent().getLongExtra("note", 0) > 0 && isTaskRoot()) list(); else if (getIntent().getLongExtra("note", 0) > 0 || getIntent().getBooleanExtra("new", false) || getIntent().hasExtra("passage_title")) finish(); else list(); }), new LinearLayout.LayoutParams(dp(48), dp(48)));
        top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        LinearLayout history = s.row(); history.setBackground(new GlassDrawable(this, false, false, -1));
        for (String[] h : new String[][]{{"undo", "Desfazer", "undo"}, {"redo", "Refazer", "redo"}}) { FrameLayout b = new FrameLayout(this); b.addView(NoteIcons.of(this, h[0], s.p.glyph()), new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER)); b.setContentDescription(tr(h[1])); b.setOnClickListener(v -> tool(h[2])); Motion.touch(b); history.addView(b, new LinearLayout.LayoutParams(dp(48), dp(48))); }
        top.addView(history);
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(dp(48), dp(48)); gp.leftMargin = dp(8);
        // 5.62: no second look ("Ver / editar"): the note is written in its final form.
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(dp(48), dp(48)); mp.leftMargin = dp(8);
        top.addView(circle("more", "Mais opções", this::editorMenu), mp);
        // 5.83: while writing, a round ✓ accepts and keeps everything written (keyboard away, note saved);
        // a double touch on the page writes again
        FrameLayout done = new FrameLayout(this); done.setBackground(GlassDrawable.tinted(this, s.p.accent, -1));
        done.addView(new Icons(this, "check", s.p.onAccent), new FrameLayout.LayoutParams(dp(26), dp(26), Gravity.CENTER));
        done.setContentDescription(tr("Concluir e guardar")); done.setOnClickListener(v -> finishTyping()); Motion.touch(done);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(48), dp(48)); dlp.leftMargin = dp(10); top.addView(done, dlp); doneButton = done;
        editorRoot.addView(top);
        editorScroll = new ScrollView(this); editorScroll.setFillViewport(true);
        LinearLayout page = s.column(); page.setPadding(dp(20), dp(6), dp(20), dp(24)); editorScroll.addView(page);
        editorRoot.addView(editorScroll, new LinearLayout.LayoutParams(-1, 0, 1));
        dateLine = s.text(DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(new Date(n.updated > 0 ? n.updated : System.currentTimeMillis())), 13, muted, false); page.addView(dateLine);
        // 5.82: the folder, book, reminder and pin chips wrap onto a second line instead of being cut (and the title
        // no longer sits over them)
        contextRow = new UiFlow(this, dp(6), dp(6)); LinearLayout.LayoutParams crp = new LinearLayout.LayoutParams(-1, -2); crp.topMargin = dp(8); crp.bottomMargin = dp(6); page.addView(contextRow, crp);
        title = new EditText(this); title.setHint(tr("Título")); title.setText(n.title); title.setTextSize(28); title.setTypeface(ThemeStyle.BOLD); title.setTextColor(ink); title.setHintTextColor((muted & 0xffffff) | 0xaa000000); title.setBackground(null); title.setPadding(0, dp(8), 0, dp(4));
        title.addTextChangedListener(new SimpleWatcher(t -> changed()));
        title.setOnFocusChangeListener((v, focused) -> showDone());
        page.addView(title);
        body = new NoteField(this); body.setText(NotepadText.clean(n.body)); body.setHint(tr("Escreva aqui… Passagens como João 3:16 são reconhecidas.")); body.setGravity(Gravity.TOP); body.setMinLines(12); body.setTextSize(17); body.setTextColor(ink); body.setHintTextColor((muted & 0xffffff) | 0xaa000000);
        body.setPadding(0, dp(6), 0, dp(40)); body.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        body.setBackground(pp[4] != 0 ? new Pattern(n.paper, pp[4], body) : null);
        body.addTextChangedListener(new SimpleWatcher(t -> { if (!applying) { remember(); changed(); PlusUi.MAIN.removeCallbacks(restyle); PlusUi.MAIN.postDelayed(restyle, 160); } }));
        body.addTextChangedListener(NotepadRender.eraser());
        body.addTextChangedListener(NotepadRender.tableGuard());
        body.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> { if (r - l != or - ol && r > l) v.post(this::styleNow); });
        // A touch on a task box ticks it; on a recording plays it; on a passage shows it (the marks are hidden).
        final float[] down = new float[2];
        // 5.65: an existing note opens to be read and worked on (select, format, tick) without the keyboard;
        // a double touch anywhere starts writing there.
        typing = n.id == 0 && n.body.trim().isEmpty(); body.setShowSoftInputOnFocus(typing); showDone();
        final android.view.GestureDetector taps = new android.view.GestureDetector(this, new android.view.GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDoubleTap(android.view.MotionEvent e) { if (!typing) { startTyping(body.getOffsetForPosition(e.getX(), e.getY())); return true; } return false; }
        });
        body.setOnTouchListener((v, ev) -> {
            if (taps.onTouchEvent(ev)) return true;
            if (ev.getActionMasked() == android.view.MotionEvent.ACTION_DOWN) { down[0] = ev.getX(); down[1] = ev.getY(); return false; }
            if (ev.getActionMasked() != android.view.MotionEvent.ACTION_UP || Math.abs(ev.getX() - down[0]) > dp(10) || Math.abs(ev.getY() - down[1]) > dp(10) || ev.getEventTime() - ev.getDownTime() > 450) return false;
            Object hit = NotepadRender.touched(body.getText(), body.getOffsetForPosition(ev.getX(), ev.getY()));
            if (hit instanceof NotepadRender.TableRow) { editTable(((Spanned) body.getText()).getSpanStart(hit), false); return true; }
            if (hit instanceof NotepadRender.Glyph) { String t = NotepadText.toggle(body.getText().toString(), ((NotepadRender.Glyph) hit).line); int sel = Math.min(body.getSelectionStart(), t.length()); undo.push(body.getText().toString()); setBody(t, sel, sel); return true; }
            if (hit instanceof NotepadRender.Recording) { NotepadMedia.play(this, ((NotepadRender.Recording) hit).ref); return true; }
            if (hit instanceof NotepadRender.Passage) { PlusUi.MAIN.postDelayed(() -> passageMenu(((NotepadRender.Passage) hit).ref), 120); return false; }
            return false;
        });
        page.addView(body, new LinearLayout.LayoutParams(-1, -2));
        reading = s.text("", 17, ink, false); applySpacing(); reading.setPadding(0, dp(6), 0, dp(40)); reading.setVisibility(View.GONE);
        page.addView(reading);
        passages = s.column(); page.addView(passages);
        info = s.text("", 12, muted, false); info.setPadding(0, dp(10), 0, 0); page.addView(info);
        // Format sheet and floating toolbar
        formatSheet = formatPanel(); formatSheet.setVisibility(View.GONE);
        editorRoot.addView(formatSheet);
        LinearLayout tools = s.row(); tools.setPadding(dp(6), 0, dp(6), 0);
        String[][] buttons = {{"sparkle", "Seeky IA", "ai"}, {"format", "Formatar", "format"}, {"image", "Imagem", "image"}, {"camera", "Câmara", "camera"}, {"draw", "Desenho", "draw"}, {"checklist", "Tarefa", "task"}, {"passage", "Passagem", "passage"}, {"table", "Tabela", "table"}, {"wave", "Gravar voz", "record"}, {"mic", "Ditar", "dictate"}, {"calendar", "Data", "date"}};
        for (String[] b : buttons) { FrameLayout f = new FrameLayout(this); f.addView(NoteIcons.of(this, b[0], s.p.glyph()), new FrameLayout.LayoutParams(dp(25), dp(25), Gravity.CENTER)); f.setContentDescription(tr(b[1])); f.setOnClickListener(v -> tool(b[2])); Motion.touch(f); tools.addView(f, new LinearLayout.LayoutParams(dp(44), dp(52))); }
        HorizontalScrollView hs = s.scroller(tools); hs.setBackground(new GlassDrawable(this, false, false, -1)); hs.setPadding(dp(8), 0, dp(8), 0);
        FrameLayout bar = new FrameLayout(this); bar.setPadding(dp(14), dp(6), dp(14), dp(12)); bar.addView(hs, new FrameLayout.LayoutParams(-2, dp(56), Gravity.CENTER));
        editorRoot.addView(bar);
        styleNow(); updateContext(); updateInfo();
        PlusUi.MAIN.post(refreshPassages);
        if (typing) body.requestFocus();
        else { hideKeyboard(); body.setCustomInsertionActionModeCallback(null); if (getSharedPreferences("notepad", 0).getInt("double_tap_hint", 0) < 3) { getSharedPreferences("notepad", 0).edit().putInt("double_tap_hint", getSharedPreferences("notepad", 0).getInt("double_tap_hint", 0) + 1).apply(); toast("Toque duas vezes no texto para escrever."); } }
        body.setCustomSelectionActionModeCallback(selectionBar());
    }
    boolean typing;
    void startTyping(int at) {
        typing = true; body.setShowSoftInputOnFocus(true); body.requestFocus();
        body.setSelection(Math.max(0, Math.min(at, body.length())));
        InputMethodManager im = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE); if (im != null) im.showSoftInput(body, InputMethodManager.SHOW_IMPLICIT);
        showDone();
    }
    View doneButton;
    /** 5.84: while the format panel (headings, colours, lists…) is open the keyboard steps aside so nothing is
     *  hidden under it; the selection stays, and the keyboard comes back when the panel closes (if writing). */
    void showFormat(boolean show) {
        if (formatSheet == null) return;
        formatSheet.setVisibility(show ? View.VISIBLE : View.GONE);
        if (body == null) return;
        if (show) { body.setShowSoftInputOnFocus(false); hideKeyboard(); }
        else if (typing) { body.setShowSoftInputOnFocus(true); body.requestFocus(); InputMethodManager im = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE); if (im != null) im.showSoftInput(body, InputMethodManager.SHOW_IMPLICIT); }
    }
    /** The ✓ shows only while something is being written (the text or the title). */
    void showDone() { if (doneButton != null) doneButton.setVisibility(typing || (title != null && title.hasFocus()) ? View.VISIBLE : View.GONE); }
    /** ✓: everything written is kept (saved now), the keyboard goes away and the note is read; double touch to write again. */
    void finishTyping() {
        dirty = true; saveNow(); if (formatSheet != null) formatSheet.setVisibility(View.GONE); stopTyping();
        if (title != null) title.clearFocus(); if (body != null) body.clearFocus(); if (editorRoot != null) { editorRoot.setFocusableInTouchMode(true); editorRoot.requestFocus(); }
        showDone();
        android.content.SharedPreferences pr = getSharedPreferences("notepad", 0); int told = pr.getInt("done_hint", 0); // the hint the first 3 times only
        if (told < 3) { pr.edit().putInt("done_hint", told + 1).apply(); toast("Guardado. Toque duas vezes no texto para voltar a escrever."); }
    }
    void stopTyping() { typing = false; if (body != null) { body.setShowSoftInputOnFocus(false); hideKeyboard(); } showDone(); }
    void hideKeyboard() { InputMethodManager im = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE); if (im != null && body != null) im.hideSoftInputFromWindow(body.getWindowToken(), 0); }
    /** 5.65 · More in the bar over a selection: formats, colour, quote, task, list, passage, look up, read aloud, to-do. */
    android.view.ActionMode.Callback selectionBar() {
        String[][] items = {{"bold", "Negrito"}, {"italic", "Itálico"}, {"under", "Sublinhar"}, {"mark", "Realçar"}, {"color", "Cor…"}, {"strike", "Riscar"}, {"quote", "Citação"}, {"task", "Tarefa"}, {"list", "Lista"}, {"h2", "Título"}, {"nocolor", "Limpar formato"}, {"find", "Encontrar passagem"}, {"search", "Procurar na nota"}, {"speak", "Ler em voz alta"}, {"newtask", "Criar tarefa"}};
        return new android.view.ActionMode.Callback() {
            public boolean onCreateActionMode(android.view.ActionMode m, android.view.Menu menu) { for (int i = 0; i < items.length; i++) menu.add(0, 9000 + i, 100 + i, tr(items[i][1])); return true; }
            public boolean onPrepareActionMode(android.view.ActionMode m, android.view.Menu menu) { return false; }
            public boolean onActionItemClicked(android.view.ActionMode m, android.view.MenuItem item) {
                int i = item.getItemId() - 9000; if (i < 0 || i >= items.length) return false;
                selectionAction(items[i][0]); m.finish(); return true;
            }
            public void onDestroyActionMode(android.view.ActionMode m) {}
        };
    }
    void selectionAction(String what) {
        int[] r = range(); String text = body.getText().toString(); String chosen = text.substring(Math.min(r[0], text.length()), Math.min(r[1], text.length()));
        String plain = NotepadText.strip(chosen).replaceAll("\\{/?cor(:[a-z]+)?\\}|\\*\\*|__|~~|==", "").trim();
        switch (what) {
            case "color": {
                String[] names = new String[NotepadDoc.COLOR_KEYS.length]; for (int i = 0; i < names.length; i++) names[i] = NotepadDoc.COLOR_NAMES[i];
                new UiDialog.Builder(this).setTitle("Cor do texto").setItems(names, (d, i) -> applyEdit(NotepadText.color(body.getText().toString(), r[0], r[1], NotepadDoc.COLOR_KEYS[i]))).setNegativeButton("Cancelar", null).show(); return;
            }
            case "nocolor": { String t = text.substring(0, r[0]) + chosen.replaceAll("\\{/?cor(:[a-z]+)?\\}|\\*\\*|(?<![*])\\*(?![*])|__|~~|==", "") + text.substring(r[1]); undo.push(text); setBody(t, r[0], r[0] + chosen.replaceAll("\\{/?cor(:[a-z]+)?\\}|\\*\\*|(?<![*])\\*(?![*])|__|~~|==", "").length()); return; }
            case "find": if (!plain.isEmpty()) BibleFind.find(this, plain, false, null); return;
            case "search": if (!plain.isEmpty()) { int next = text.indexOf(chosen, r[1]); if (next < 0) next = text.indexOf(chosen); if (next >= 0 && next != r[0]) { body.requestFocus(); body.setSelection(next, next + chosen.length()); } else toast("Só aparece uma vez nesta nota."); } return;
            case "speak": if (!plain.isEmpty()) { if (voice != null) voice.shutdown(); voice = SpeechEngines.create(this, st -> { if (st == TextToSpeech.SUCCESS && voice != null) voice.speak(plain, TextToSpeech.QUEUE_FLUSH, null, "sel"); }, null); } return;
            case "newtask": if (!plain.isEmpty()) worker.execute(() -> { NotepadStore.Note target = null; for (NotepadStore.Note x : NotepadStore.all(this)) if (x.title.equals(tr("Tarefas")) && !x.locked) { target = x; break; } if (target == null) { target = new NotepadStore.Note(); target.title = tr("Tarefas"); target.body = ""; } target.body = (target.body.isEmpty() || target.body.endsWith("\n") ? target.body : target.body + "\n") + "[ ] " + plain.replace("\n", " "); NotepadStore.save(this, target); PlusUi.post(this, () -> toast("Tarefa criada em Tarefas.")); }); return;
            default: tool(what);
        }
    }
    LinearLayout formatPanel() {
        LinearLayout sheet = s.column(); sheet.setBackground(new GlassDrawable(this, false, false, 28)); sheet.setPadding(dp(12), dp(12), dp(12), dp(12));
        String[][][] rows = {
            {{"H1", "h1"}, {"H2", "h2"}, {"H3", "h3"}, {"H4", "h4"}, {"Corpo", "h0"}},
            {{"B", "bold"}, {"I", "italic"}, {"U", "under"}, {"S", "strike"}, {"@marker", "mark"}, {"@nocolor", "nocolor"}},
            {{"@numbers", "number"}, {"@bullets", "list"}, {"@checklist", "task"}, {"@quote", "quote"}, {"@rule", "rule"}},
            {{"@align-l", "left"}, {"@align-c", "center"}, {"@align-r", "right"}, {"@outdent", "outdent"}, {"@indent", "indent"}}};
        for (String[][] row : rows) {
            LinearLayout r = s.row(); r.setBackground(new GlassDrawable(this, false, false, -1).well(this));
            for (String[] b : row) {
                if (b[0].startsWith("@")) { FrameLayout f = new FrameLayout(this); f.addView(NoteIcons.of(this, b[0].substring(1), s.p.glyph()), new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER)); f.setContentDescription(tr(label(b[1]))); f.setOnClickListener(v -> tool(b[1])); Motion.touch(f); r.addView(f, new LinearLayout.LayoutParams(0, dp(40), 1)); continue; }
                TextView t = s.text(b[0], b[0].length() > 2 ? 13 : 16, s.p.glyph(), true); t.setGravity(Gravity.CENTER);
                if (b[1].equals("italic")) t.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC)); if (b[1].equals("under")) t.setPaintFlags(t.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG); if (b[1].equals("strike")) t.setPaintFlags(t.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
                t.setContentDescription(tr(label(b[1]))); t.setOnClickListener(v -> tool(b[1])); Motion.touch(t);
                r.addView(t, new LinearLayout.LayoutParams(0, dp(40), 1));
            }
            sheet.addView(r, s.gap(sheet.getChildCount() == 0 ? 0 : 6));
        }
        LinearLayout colors = s.row(); colors.setPadding(0, dp(10), 0, 0);
        for (int i = 0; i < NotepadDoc.COLOR_KEYS.length; i++) {
            final String key = NotepadDoc.COLOR_KEYS[i]; TextView a = s.text("A", 18, NotepadDoc.COLOR_VALUES[i], true); a.setGravity(Gravity.CENTER); GlassDrawable drop = new GlassDrawable(this, false, false, -1); drop.base = (NotepadDoc.COLOR_VALUES[i] & 0xffffff) | 0x30000000; a.setBackground(drop); a.setContentDescription(tr("Cor") + " " + tr(NotepadDoc.COLOR_NAMES[i]));
            a.setOnClickListener(v -> { int[] r = range(); applyEdit(NotepadText.color(body.getText().toString(), r[0], r[1], key)); }); Motion.touch(a);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(36), 1); if (i > 0) lp.leftMargin = dp(6); colors.addView(a, lp);
        }
        sheet.addView(colors);
        LinearLayout spacing = s.column(); spacing.setPadding(0, dp(8), 0, 0);
        TextView sl = s.text("Espaçamento entre linhas", 12.5f, s.p.muted, true); sl.setPadding(dp(4), 0, 0, dp(6)); spacing.addView(sl);
        LinearLayout opts = s.row(); opts.setBackground(new GlassDrawable(this, false, false, -1).well(this));
        for (int[] o : SPACINGS) {
            TextView t = s.text(o[0] == 0 ? tr("Normal") : String.format(Locale.ROOT, o[0] % 10 == 0 ? "%.1f" : "%.2f", o[0] / 100f).replace('.', ','), 12.5f, note.spacing == o[0] ? s.p.onAccent : s.p.ink, true);
            t.setGravity(Gravity.CENTER); if (note.spacing == o[0]) t.setBackground(GlassDrawable.tinted(this, s.p.accent, -1));
            t.setContentDescription(tr("Espaçamento entre linhas") + " " + t.getText());
            t.setOnClickListener(v -> { note.spacing = o[0]; dirty = true; saveNow(); applySpacing(); for (int k = 0; k < opts.getChildCount(); k++) { TextView x = (TextView) opts.getChildAt(k); boolean on = SPACINGS[k][0] == note.spacing; x.setTextColor(on ? s.p.onAccent : s.p.ink); x.setBackground(on ? GlassDrawable.tinted(this, s.p.accent, -1) : null); } });
            Motion.touch(t); t.setSingleLine(true); opts.addView(t, new LinearLayout.LayoutParams(0, dp(36), 1));
        }
        spacing.addView(opts, new LinearLayout.LayoutParams(-1, -2));
        sheet.addView(spacing);
        FrameLayout wrap = new FrameLayout(this); wrap.setPadding(dp(10), 0, dp(10), dp(4)); wrap.addView(sheet, new FrameLayout.LayoutParams(-1, -2));
        LinearLayout holder = s.column(); holder.addView(wrap); return holder;
    }
    static String label(String what) {
        switch (what) {
            case "h1": return "Título 1"; case "h2": return "Título 2"; case "h3": return "Título 3"; case "h4": return "Título 4"; case "h0": return "Texto normal";
            case "bold": return "Negrito"; case "italic": return "Itálico"; case "under": return "Sublinhado"; case "strike": return "Riscado"; case "indent": return "Aumentar recuo"; case "outdent": return "Diminuir recuo";
            case "number": return "Lista numerada"; case "list": return "Lista com marcas"; case "task": return "Lista de tarefas"; case "left": return "Alinhar à esquerda"; case "center": return "Centrar"; case "right": return "Alinhar à direita";
            case "quote": return "Citação"; case "mark": return "Destacar"; case "rule": return "Linha divisória"; case "nocolor": return "Tirar a cor"; default: return what;
        }
    }
    static final int[][] SPACINGS = {{0}, {100}, {115}, {150}, {200}};
    /** Line spacing of the note in the editor and the reading view. */
    void applySpacing() {
        int sp = note == null ? 0 : note.spacing;
        float mult = sp == 0 ? 1.06f : sp / 100f; int extra = sp == 0 ? dp(4) : dp(1);
        if (body != null) { body.setLineSpacing(extra, mult); body.invalidate(); }
        if (reading != null) reading.setLineSpacing(extra, sp == 0 ? 1.08f : mult);
    }
    /** Largura do texto da nota: muda ao virar o telemóvel e com o recorte da câmara. */
    int pageWidth() { return body != null && body.getWidth() > dp(80) ? body.getWidth() - body.getPaddingLeft() - body.getPaddingRight() - dp(2) : getResources().getDisplayMetrics().widthPixels - dp(48); }
    void styleNow() { if (body == null) return; NotepadRender.style(this, body.getText(), s.p, ink, muted, Math.max(dp(120), pageWidth())); }
    void updateContext() {
        if (contextRow == null) return;
        contextRow.removeAllViews();
        List<Object[]> chips = new ArrayList<>();
        chips.add(new Object[]{"folder", note.folder.isEmpty() ? tr("Sem pasta") : note.folder, (Runnable) () -> chooseFolder(note.folder, f -> { note.folder = f; changed(); updateContext(); })});
        if (!note.book().isEmpty()) chips.add(new Object[]{"book", note.book(), (Runnable) this::openBook});
        if (!note.subjectTitle.isEmpty()) chips.add(new Object[]{"course", note.subjectTitle, (Runnable) this::chooseSubject});
        if (note.reminder > System.currentTimeMillis()) chips.add(new Object[]{"clock", DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(new Date(note.reminder)), (Runnable) this::reminder});
        if (note.locked) chips.add(new Object[]{"lock", tr("Bloqueada"), (Runnable) this::toggleLock});
        if (note.pinned) chips.add(new Object[]{"pin", tr("Fixada"), (Runnable) () -> { note.pinned = false; changed(); updateContext(); }});
        headings = outline(body == null ? "" : body.getText().toString()).size();
        if (headings > 1) chips.add(new Object[]{"list", tr("Índice") + " · " + headings, (Runnable) this::showOutline});
        for (Object[] c : chips) {
            LinearLayout chip = s.row(); chip.setPadding(dp(10), 0, dp(12), 0); chip.setMinimumHeight(dp(34)); GlassDrawable drop = new GlassDrawable(this, SystemBars.bright(ink), false, -1); drop.base = (ink & 0xffffff) | 0x12000000; chip.setBackground(drop);
            chip.addView(NoteIcons.of(this, (String) c[0], muted), new LinearLayout.LayoutParams(dp(16), dp(16)));
            TextView t = s.text((String) c[1], 13, muted, false); t.setSingleLine(true); t.setEllipsize(TextUtils.TruncateAt.END); t.setMaxWidth(dp(220)); t.setIncludeFontPadding(false); t.setPadding(dp(6), 0, 0, 0); chip.addView(t);
            final Runnable r = (Runnable) c[2]; chip.setOnClickListener(v -> r.run()); Motion.touch(chip);
            contextRow.addView(chip, new ViewGroup.LayoutParams(-2, dp(34)));
        }
    }
    int headings;
    static final java.util.regex.Pattern HEADING = java.util.regex.Pattern.compile("(?m)^(?:\\[[cd]\\]\\s+)?(#{1,4})\\s+(\\S.*)$");
    /** 5.99: os títulos da nota, por ordem: onde começa, nível e texto limpo. */
    static List<Object[]> outline(String text) {
        List<Object[]> out = new ArrayList<>(); java.util.regex.Matcher m = HEADING.matcher(text);
        while (m.find()) { String name = NotepadText.plain(m.group(2)).trim(); if (!name.isEmpty()) out.add(new Object[]{m.start(), m.group(1).length(), name}); }
        return out;
    }
    /** 5.99 · Índice da nota: um toque leva ao título. */
    void showOutline() {
        List<Object[]> all = outline(body.getText().toString()); UiPanel p = new UiPanel(this, "Índice da nota", currentTitle(), "contents"); int top = 4;
        for (Object[] h : all) top = Math.min(top, (Integer) h[1]);
        for (Object[] h : all) {
            int depth = (Integer) h[1] - top; TextView t = s.text((String) h[2], depth == 0 ? 17 : 15, depth == 0 ? s.p.ink : s.p.muted, depth == 0);
            t.setGravity(Gravity.CENTER_VERTICAL); t.setMinHeight(dp(48)); t.setPadding(dp(8 + depth * 18), dp(6), dp(8), dp(6)); t.setMaxLines(2); t.setEllipsize(TextUtils.TruncateAt.END);
            t.setOnClickListener(v -> { p.dialog.dismiss(); goTo((Integer) h[0]); }); Motion.touch(t); p.content.addView(t);
        }
        p.show();
    }
    void goTo(int offset) {
        android.text.Layout l = body.getLayout(); if (l == null) return;
        int y = l.getLineTop(l.getLineForOffset(Math.min(offset, body.length()))) + body.getTotalPaddingTop() + body.getTop() - dp(10);
        editorScroll.smoothScrollTo(0, Math.max(0, y)); if (typing) body.setSelection(Math.min(offset, body.length()));
    }
    String currentTitle() { return NotepadText.title(title.getText().toString(), body.getText().toString()); }
    void changed() { dirty = true; PlusUi.MAIN.removeCallbacks(autosave); PlusUi.MAIN.postDelayed(autosave, 1500); PlusUi.MAIN.removeCallbacks(refreshPassages); PlusUi.MAIN.postDelayed(refreshPassages, 700); updateInfo(); }
    void updateInfo() {
        if (info == null || body == null) return;
        String text = body.getText().toString(); int[] tasks = NotepadText.tasks(text);
        List<String> bits = new ArrayList<>();
        bits.add(NotepadText.words(text) + " " + tr("palavras")); bits.add("~" + NotepadText.minutes(text) + " min");
        if (tasks[1] > 0) bits.add("☑ " + tasks[0] + "/" + tasks[1]);
        if (note.updated > 0) bits.add(tr(dirty ? "a guardar…" : "guardada") + " " + DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date(note.updated)));
        info.setText(String.join(" · ", bits));
        if (contextRow != null && headings != outline(text).size()) updateContext();
    }
    void saveNow() {
        PlusUi.MAIN.removeCallbacks(autosave);
        if (note == null || title == null || body == null) return;
        String t = title.getText().toString(), b = body.getText().toString();
        if (!dirty && note.id > 0) return;
        if (note.id == 0 && t.trim().isEmpty() && b.trim().isEmpty()) return;
        note.title = t; note.body = b;
        final NotepadStore.Note n = note; dirty = false;
        worker.execute(() -> { NotepadStore.save(this, n); if ("edit".equals(screen) && note == n) markInUse(this, n.id, n.locked ? tr(NoteVault.TITLE) : NotepadText.title(n.title, n.body)); PlusUi.post(this, this::updateInfo); });
    }
    void remember() { String now = body.getText().toString(); if (now.equals(lastSnapshot)) return; undo.push(lastSnapshot); if (undo.size() > 150) undo.removeLast(); redo.clear(); lastSnapshot = now; }
    void setBody(String text, int start, int end) {
        applying = true; body.setText(text); body.setSelection(Math.max(0, Math.min(start, text.length())), Math.max(0, Math.min(end, text.length()))); applying = false; lastSnapshot = text; styleNow(); changed(); if (readMode) render();
    }
    // ---- 5.65: the selection is kept when a format button is touched (before, the colour / bold went in empty)
    int selA = -1, selB = -1; String selText = "";
    final class NoteField extends EditText {
        NoteField(Context c) { super(c); }
        @Override protected void onSelectionChanged(int a, int b) { super.onSelectionChanged(a, b); if (a != b && a >= 0) { selA = Math.min(a, b); selB = Math.max(a, b); selText = getText().toString(); } }
    }
    /** The selection to format: the current one, the last one if it was lost on the way, or the word under the cursor. */
    int[] range() {
        String text = body.getText().toString(); int a = Math.max(0, body.getSelectionStart()), b = Math.max(0, body.getSelectionEnd());
        if (a == b && selA >= 0 && selB <= text.length() && text.equals(selText)) { a = selA; b = selB; }
        return new int[]{Math.min(a, b), Math.max(a, b)};
    }
    void applyEdit(NotepadText.Edit e) { if (e == null) { toast("Seleccione o texto (ou toque numa palavra) para o formatar."); return; } undo.push(body.getText().toString()); redo.clear(); if (readMode) { readMode = false; showMode(); } setBody(e.text, e.start, e.end); body.requestFocus(); }
    void tool(String what) {
        if (body == null) return;
        String text = body.getText().toString();
        int[] sel = range(); int a = sel[0], b = sel[1];
        switch (what) {
            case "read": readMode = !readMode; showMode(); return;
            case "format": showFormat(formatSheet.getVisibility() != View.VISIBLE); if (readMode) { readMode = false; showMode(); } return;
            case "bold": applyEdit(NotepadText.wrap(text, a, b, "**")); return;
            case "italic": applyEdit(NotepadText.wrap(text, a, b, "*")); return;
            case "under": applyEdit(NotepadText.wrap(text, a, b, "__")); return;
            case "strike": applyEdit(NotepadText.wrap(text, a, b, "~~")); return;
            case "mark": applyEdit(NotepadText.wrap(text, a, b, "==")); return;
            case "h1": case "h2": case "h3": case "h4": case "h0": applyEdit(NotepadText.heading(text, a, b, what.charAt(1) - '0')); return;
            case "list": applyEdit(NotepadText.prefix(text, a, b, "- ")); return;
            case "number": applyEdit(NotepadText.prefix(text, a, b, "1. ")); return;
            case "task": applyEdit(NotepadText.prefix(text, a, b, "[ ] ")); return;
            case "quote": applyEdit(NotepadText.prefix(text, a, b, "> ")); return;
            case "indent": applyEdit(NotepadText.indent(text, a, b, 1)); return;
            case "outdent": applyEdit(NotepadText.indent(text, a, b, -1)); return;
            case "left": applyEdit(NotepadText.align(text, a, b, 'l')); return;
            case "center": applyEdit(NotepadText.align(text, a, b, 'c')); return;
            case "right": applyEdit(NotepadText.align(text, a, b, 'r')); return;
            case "nocolor": applyEdit(NotepadText.color(text, a, b, null)); return;
            case "rule": applyEdit(NotepadText.insert(text, b, "---", true)); return;
            case "table": { if (NotepadText.tableAt(text, b) != null) { editTable(b, false); return; } NotepadText.Edit e = NotepadText.insert(text, b, NotepadText.tableText(blankTable(3, 3)), true); String t = e.text; if (e.end >= t.length()) t += "\n"; applyEdit(new NotepadText.Edit(t, e.start, e.end)); editTable(e.end, true); return; }
            case "date": applyEdit(NotepadText.insert(text, b, DateFormat.getDateTimeInstance(DateFormat.FULL, DateFormat.SHORT).format(new Date()), false)); return;
            case "passage": askPassage(); return;
            case "ai": saveNow(); NotepadAi.menu(this); return;
            case "dictate": dictate(); return;
            case "listen": listen(); return;
            case "image": try { startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE), GALLERY); } catch (Exception e) { toast("Não há galeria neste telefone."); } return;
            case "camera": camera(); return;
            case "draw": NotepadMedia.draw(this, name -> insertMedia("![" + tr("Desenho") + "](note-img:" + name + ")")); return;
            case "record": NotepadMedia.record(this, (name, ms) -> insertMedia("[🎙 " + tr("Gravação") + " " + ms / 60000 + ":" + String.format(Locale.ROOT, "%02d", (ms / 1000) % 60) + "](note-audio:" + name + ")")); return;
            case "undo": if (undo.isEmpty()) { toast("Nada para desfazer."); return; } redo.push(text); String u = undo.pop(); setBody(u, u.length(), u.length()); return;
            case "redo": if (redo.isEmpty()) { toast("Nada para refazer."); return; } undo.push(text); String r = redo.pop(); setBody(r, r.length(), r.length()); return;
            default: break;
        }
    }
    TableSheet tableSheet;
    static List<List<String>> blankTable(int columns, int rows) { List<List<String>> out = new ArrayList<>(); for (int i = 0; i < rows; i++) out.add(new ArrayList<>(Collections.nCopies(columns, ""))); return out; }
    /** 5.90: as células da tabela que está nesta posição, para escrever, juntar ou tirar linhas e colunas. */
    void editTable(int offset, boolean fresh) { int[] range = NotepadText.tableAt(body.getText().toString(), offset); if (range == null) return; hideKeyboard(); tableSheet = TableSheet.show(this, range, fresh); }
    void insertMedia(String token) { String current = body.getText().toString(); int at = Math.max(0, body.getSelectionEnd()); applyEdit(NotepadText.insert(current, at, token, true)); }
    void camera() {
        try {
            java.io.File dir = ScanProvider.dir(this); dir.mkdirs();
            cameraShot = new java.io.File(dir, "shot_" + (900000 + new Random().nextInt(99999)) + ".jpg");
            Uri out = ScanProvider.uri(this, cameraShot.getName());
            Intent i = new Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT, out).addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            i.setClipData(ClipData.newRawUri("", out));
            startActivityForResult(i, CAMERA);
        } catch (Exception e) { toast("Não há aplicação de câmara. Escolha da galeria."); tool("image"); }
    }
    void showMode() {
        if (body == null) return;
        body.setVisibility(readMode ? View.GONE : View.VISIBLE);
        reading.setVisibility(readMode ? View.VISIBLE : View.GONE);
        title.setEnabled(!readMode);
        if (readMode) { formatSheet.setVisibility(View.GONE); InputMethodManager im = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE); if (im != null) im.hideSoftInputFromWindow(body.getWindowToken(), 0); render(); }
    }
    /** Reading view: styles applied, tasks to tick, recordings to play, pictures and Bible passages to tap. */
    void render() {
        SpannableStringBuilder out = NotepadRender.render(this, body.getText().toString(), ink, muted, s.p.accent, getResources().getDisplayMetrics().density, Math.max(dp(120), pageWidth()), new NotepadRender.Actions() {
            public void toggle(int line) { String t = NotepadText.toggle(body.getText().toString(), line); undo.push(body.getText().toString()); setBody(t, t.length(), t.length()); }
            public void play(String ref) { NotepadMedia.play(NotepadActivity.this, ref); }
        });
        if (out.length() == 0) { out.append(tr("Nota vazia. Toque no olho para escrever.")); }
        reading.setText(out, TextView.BufferType.SPANNABLE);
        reading.setMovementMethod(LinkMovementMethod.getInstance());
        reading.setOnClickListener(null);
        BibleLinks.linkify(this, reading, s.p.accent, worker, true);
    }
    /** Passages written in the note: read, bring the text in, keep in the Bible study. */
    void scanPassages() {
        if (passages == null || body == null) return;
        final String text = title.getText().toString() + "\n" + body.getText().toString();
        worker.execute(() -> {
            List<BibleReferences.Reference> refs = BibleReferences.references(text);
            PlusUi.post(this, () -> {
                if (!screen.equals("edit")) return;
                passages.removeAllViews();
                if (refs.isEmpty()) return;
                TextView h = s.text("Passagens nesta nota", 13, muted, true); h.setAllCaps(true); h.setLetterSpacing(.05f); h.setPadding(0, dp(14), 0, dp(6)); passages.addView(h);
                LinkedHashMap<String, BibleReferences.Reference> unique = new LinkedHashMap<>();
                for (BibleReferences.Reference r : refs) unique.putIfAbsent(r.title, r);
                LinearLayout row = s.row();
                for (BibleReferences.Reference r : unique.values()) s.addChip(row, s.chip("book", r.title, false, () -> passageMenu(r)));
                passages.addView(s.scroller(row));
            });
        });
    }
    void passageMenu(BibleReferences.Reference r) {
        UiPanel p = new UiPanel(this, r.title, null, "book");
        p.action("book", "Ler a passagem", tr("Leitura rápida, capítulo, versões"), false, () -> BibleLinks.open(this, r));
        p.action("add", "Trazer o texto para a nota", tr("Da Bíblia importada"), false, () -> insertPassage(r));
        p.action("bookmark", "Guardar no estudo bíblico", tr("Passagens guardadas e decorar"), false, () -> worker.execute(() -> { BibleStudyStore.Verses v = new BibleStudyStore.Verses(this); String t = v.text(r); BibleLinks.save(this, r, v.version(), t); PlusUi.post(this, () -> toast(t.isEmpty() ? "Guardada (importe uma Bíblia para ver o texto)." : "Guardada no estudo bíblico.")); }));
        p.action("calendar", "Abrir o estudo bíblico", null, false, () -> BibleStudyActivity.open(this));
        p.show();
    }
    /** 5.82: "Passagem" opens Consultar passagem: the verses show as they are typed and go in at the cursor. */
    void askPassage() { PassageLookup.forNote(this); }
    void insertPassage(BibleReferences.Reference r) {
        worker.execute(() -> {
            BibleStudyStore.Verses v = new BibleStudyStore.Verses(this); String text = v.text(r), version = v.version();
            PlusUi.post(this, () -> {
                if (!screen.equals("edit")) return;
                String block = text.isEmpty() ? "> " + r.title : NotepadText.passage(r.title, text, version);
                String current = body.getText().toString(); int at = body.getSelectionEnd() < 0 ? current.length() : body.getSelectionEnd();
                applyEdit(NotepadText.insert(current, at, block, true));
                if (text.isEmpty()) toast("Importe uma Bíblia (Estudo bíblico) para trazer o texto dos versículos.");
            });
        });
    }
    void dictate() {
        try { startActivityForResult(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE, AppLanguage.english(this) ? "en-US" : "pt-PT").putExtra(RecognizerIntent.EXTRA_PROMPT, tr("Fale; o texto entra na nota")), DICTATE); }
        catch (Exception e) { toast("Este telefone não tem reconhecimento de voz."); }
    }
    void listen() {
        String text = NotepadText.plain(currentTitle() + "\n" + body.getText().toString());
        if (voice != null && voice.isSpeaking()) { voice.stop(); return; }
        if (voice == null) voice = new TextToSpeech(this, status -> { if (status == TextToSpeech.SUCCESS) { voice.setLanguage(AppLanguage.english(this) ? Locale.US : new Locale("pt", "PT")); speak(text); } else toast("A voz do telefone não está disponível."); });
        else speak(text);
    }
    void speak(String text) { voice.speak(text.length() > 3900 ? text.substring(0, 3900) : text, TextToSpeech.QUEUE_FLUSH, null, "notepad"); toast("A ler a nota. Escolha Ouvir outra vez para parar."); }

    // ---- ⋮ menu ----
    void editorMenu() {
        saveNow();
        UiPanel p = new UiPanel(this, currentTitle(), tr("Criada") + " " + DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(new Date(note.created > 0 ? note.created : System.currentTimeMillis())) + (note.updated > 0 ? " · " + tr("editada") + " " + DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(new Date(note.updated)) : ""), "note");
        p.action("sparkle", "Seeky IA", tr("Resumir, corrigir, organizar, perguntas, passagens"), false, () -> NotepadAi.menu(this));
        if (outline(body.getText().toString()).size() > 1) p.action("contents", "Índice da nota", tr("Ir directamente a um título"), false, this::showOutline);
        p.section(tr("Esta nota"));
        p.action("pin", note.pinned ? "Desafixar" : "Fixar no topo", null, false, () -> { note.pinned = !note.pinned; changed(); updateContext(); });
        p.action("lock", note.locked ? "Desbloquear" : "Bloquear", tr("Abre com impressão digital, rosto ou PIN do telefone"), false, this::toggleLock);
        p.action("palette", "Fundo da nota", tr("Papel, linhas, quadriculado, pontos, cores"), false, this::chooseBackground);
        p.action("clock", note.reminder > System.currentTimeMillis() ? "Lembrete: " + DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(new Date(note.reminder)) : "Lembrete", null, false, this::reminder);
        p.action("widget", "Adicionar ao ecrã inicial", null, false, this::homeScreen);
        p.section(tr("Organizar"));
        p.action("folder", "Mover para pasta", note.folder.isEmpty() ? tr("Sem pasta") : note.folder, false, () -> chooseFolder(note.folder, f -> { note.folder = f; changed(); updateContext(); }));
        p.action("pdfbook", note.book().isEmpty() ? "Ligar a um livro" : "Livro: " + note.book(), tr("Toque no livro da nota para o abrir"), false, this::chooseBook);
        p.action("course", note.subjectTitle.isEmpty() ? "Ligar a um módulo de estudo" : "Módulo: " + note.subjectTitle, tr("Também fica em Estudos → Anotações"), false, this::chooseSubject);
        p.action("collection", note.tags.isEmpty() ? "Etiquetas" : "Etiquetas: " + note.tags, null, false, this::editTags);
        p.section(tr("Exportar e partilhar"));
        p.action("pdf", "Exportar PDF", null, false, () -> export("pdf"));
        p.action("word", "Exportar Word (.docx)", null, false, () -> export("docx"));
        p.action("document", "Exportar Markdown ou texto", null, false, () -> { UiPanel q = new UiPanel(this, "Exportar", null, "document"); q.action("document", "Markdown (.md)", null, false, () -> export("md")); q.action("type", "Texto (.txt)", null, false, () -> export("txt")); q.show(); });
        p.action("share", "Partilhar", tr("Texto, PDF ou Word"), false, this::shareMenu);
        p.action("speaker", "Ouvir a nota", null, false, this::listen);
        p.action("copy", "Copiar texto", null, false, () -> { ((android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText(currentTitle(), NotepadText.plain(body.getText().toString()))); toast("Nota copiada."); });
        p.danger("Apagar", this::trashCurrent);
        p.show();
    }
    void toggleLock() {
        if (!note.locked && !AppLock.deviceSecure(this)) { toast("Defina primeiro um bloqueio de ecrã no telefone (PIN, padrão ou impressão digital)."); return; }
        Auth.confirm(this, note.locked ? "Desbloquear a nota" : "Bloquear a nota", () -> { note.locked = !note.locked; dirty = true; saveNow(); secure(); updateContext(); toast(note.locked ? "Nota bloqueada: abre só com a sua confirmação." : "Nota desbloqueada."); });
    }
    void chooseBackground() {
        UiPanel p = new UiPanel(this, "Fundo da nota", null, "palette");
        for (String[] k : PAPERS) p.action(k[0].equals(note.paper) ? "check" : "palette", k[1], null, false, () -> { note.paper = k[0]; dirty = true; saveNow(); NotepadStore.Note n = note; boolean read = readMode; String t = title.getText().toString(), b = body.getText().toString(); n.title = t; n.body = b; editor(n); if (read) { readMode = true; showMode(); } });
        p.show();
    }
    void reminder() {
        Calendar c = Calendar.getInstance(); if (note.reminder > 0) c.setTimeInMillis(note.reminder); else c.add(Calendar.HOUR_OF_DAY, 1);
        UiPanel p = new UiPanel(this, "Lembrete", note.reminder > System.currentTimeMillis() ? DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(new Date(note.reminder)) : tr("Receba uma notificação com esta nota"), "clock");
        p.action("clock", "Daqui a 1 hora", null, false, () -> setReminder(System.currentTimeMillis() + 3600000L));
        p.action("calendar", "Amanhã às 8:00", null, false, () -> { Calendar t = Calendar.getInstance(); t.add(Calendar.DAY_OF_YEAR, 1); t.set(Calendar.HOUR_OF_DAY, 8); t.set(Calendar.MINUTE, 0); setReminder(t.getTimeInMillis()); });
        p.action("edit", "Escolher data e hora…", null, false, () -> new DatePickerDialog(this, (v, y, m, d) -> new TimePickerDialog(this, (tv, h, min) -> { Calendar t = Calendar.getInstance(); t.set(y, m, d, h, min, 0); setReminder(t.getTimeInMillis()); }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), true).show(), c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show());
        if (note.reminder > 0) p.danger("Tirar o lembrete", () -> setReminder(0));
        p.show();
    }
    void setReminder(long when) {
        if (when > 0 && when <= System.currentTimeMillis()) { toast("Escolha uma hora no futuro."); return; }
        note.reminder = when; dirty = true; Notify.ask(this); saveNow(); updateContext();
        if (when > 0) toast(tr("Lembrete para") + " " + DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(new Date(when)));
    }
    void homeScreen() {
        saveNow();
        PlusUi.MAIN.postDelayed(() -> {
            if (note.id <= 0) { toast("Escreva alguma coisa antes de a pôr no ecrã inicial."); return; }
            try {
                ShortcutManager sm = getSystemService(ShortcutManager.class);
                if (sm == null || !sm.isRequestPinShortcutSupported()) { toast("O ecrã inicial deste telefone não aceita atalhos."); return; }
                String name = currentTitle();
                ShortcutInfo info = new ShortcutInfo.Builder(this, "note-" + note.id).setShortLabel(name.length() > 12 ? name.substring(0, 11) + "…" : name).setLongLabel(name.length() > 25 ? name.substring(0, 24) + "…" : name).setIcon(Icon.createWithAdaptiveBitmap(AppShortcuts.icon(this, "note"))).setIntent(new Intent(Intent.ACTION_VIEW).setClass(this, NotepadActivity.class).putExtra("note", note.id)).build();
                sm.requestPinShortcut(info, null);
            } catch (Exception e) { toast("Não foi possível criar o atalho."); }
        }, 400);
    }
    void editTags() { EditText input = PlusUi.input(this, "Etiquetas separadas por vírgulas", note.tags, 200); new UiDialog.Builder(this).setTitle("Etiquetas").setView(input).setPositiveButton("Guardar", (d, w) -> { note.tags = String.join(", ", NotepadText.tags(input.getText().toString())); changed(); }).setNegativeButton("Cancelar", null).show(); }
    void chooseBook() {
        PagedPicker.show(this, "Ligar a um livro", (q, offset, limit) -> {
            List<PagedPicker.Entry> rows = new ArrayList<>(); long total;
            try (StudyStore db = new StudyStore(this)) { String where = "(title LIKE ? ESCAPE '\\' OR name LIKE ? ESCAPE '\\')"; String like = StudySchedule.like(q); total = db.count("materials", where, new String[]{like, like}); for (StudyStore.Row r : db.page("materials", where, new String[]{like, like}, "updated DESC", limit, offset)) rows.add(new PagedPicker.Entry("" + r.id(), r.s("title"), r.s("author"))); }
            return new PagedPicker.Page(rows, total);
        }, e -> { note.material = Long.parseLong(e.id); note.bookTitle = e.label; note.source = ""; note.sourceTitle = ""; changed(); updateContext(); });
    }
    void openBook() {
        final long id = note.material; final int part = note.segment; final String uri = note.source;
        if (id <= 0 && !uri.isEmpty()) { try { startActivity(new Intent(this, ReaderActivity.class).setData(Uri.parse(uri)).putExtra("name", note.sourceTitle)); } catch (Exception e) { toast("O livro já não está disponível."); } return; }
        worker.execute(() -> {
            StudyStore.Row r; try (StudyStore db = new StudyStore(this)) { r = db.get("materials", id); }
            PlusUi.post(this, () -> {
                if (r == null) { toast("O livro já não está disponível."); return; }
                Intent i = new Intent(this, ReaderActivity.class).setDataAndType(StudyFileProvider.uri(this, id), r.s("mime")).putExtra("name", r.s("name")).putExtra("study_title", r.s("title")).putExtra("study_material", id).putExtra("full_screen", true);
                if (part > 0) i.putExtra("study_segment", part);
                startActivity(i);
            });
        });
    }
    void chooseSubject() {
        worker.execute(() -> {
            List<StudyStore.Row> subjects; try (StudyStore db = new StudyStore(this)) { subjects = db.rows("subjects", null, null, "title COLLATE NOCASE", 200); }
            PlusUi.post(this, () -> {
                UiPanel p = new UiPanel(this, "Módulo de estudo", tr("A nota aparece nas Anotações deste módulo"), "course");
                p.action("close", "Sem módulo", null, false, () -> { note.subject = 0; note.subjectTitle = ""; changed(); updateContext(); });
                for (StudyStore.Row r : subjects) p.action(r.id() == note.subject ? "check" : "course", r.s("title"), null, false, () -> { note.subject = r.id(); note.subjectTitle = r.s("title"); changed(); updateContext(); });
                if (subjects.isEmpty()) p.note(tr("Ainda não há módulos. Crie um em Estudos."));
                p.show();
            });
        });
    }
    // ---- export and share ----
    String fileName(String ext) { return currentTitle().replaceAll("[\\\\/:*?\"<>|]", " ").replaceAll("\\s+", " ").trim() + "." + ext; }
    static String mime(String kind) { switch (kind) { case "pdf": return "application/pdf"; case "docx": return "application/vnd.openxmlformats-officedocument.wordprocessingml.document"; case "md": return "text/markdown"; default: return "text/plain"; } }
    void export(String kind) { saveNow(); exportKind = kind; try { startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(mime(kind)).putExtra(Intent.EXTRA_TITLE, fileName(kind)), EXPORT); } catch (Exception e) { toast("Não há onde guardar ficheiros neste telefone."); } }
    void write(String kind, OutputStream out) throws IOException {
        String t = title.getText().toString(), b = body.getText().toString();
        switch (kind) {
            case "pdf": NotepadRender.pdf(this, NotepadText.title(t, b), b, out, note == null ? 0 : note.spacing); break;
            case "docx": out.write(NotepadExport.docx(NotepadText.title(t, b), b, ref -> NotepadMedia.forExport(this, ref), note == null ? 0 : note.spacing)); break;
            case "md": out.write(NotepadText.markdown(t, b).getBytes(StandardCharsets.UTF_8)); break;
            default: out.write((NotepadText.title(t, b) + "\n\n" + NotepadText.plain(b)).getBytes(StandardCharsets.UTF_8));
        }
    }
    void shareMenu() {
        UiPanel p = new UiPanel(this, "Partilhar", null, "share");
        p.action("type", "Como texto", null, false, () -> share(currentTitle(), body.getText().toString()));
        p.action("pdf", "Como PDF", null, false, () -> shareFile("pdf"));
        p.action("word", "Como Word (.docx)", null, false, () -> shareFile("docx"));
        p.show();
    }
    void shareFile(String kind) {
        worker.execute(() -> {
            try {
                File f = ShareTools.temp(this, fileName(kind));
                try (OutputStream out = new FileOutputStream(f)) { PlusUi.post(this, () -> {}); write(kind, out); }
                PlusUi.post(this, () -> ShareTools.send(this, ShareTools.tempUri(this, f), f.getName(), mime(kind)));
            } catch (Exception e) { PlusUi.post(this, () -> toast("Não foi possível preparar o ficheiro.")); }
        });
    }
    void share(String name, String text) { try { startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_SUBJECT, name).putExtra(Intent.EXTRA_TEXT, name + "\n\n" + NotepadText.plain(text)), tr("Partilhar nota"))); } catch (Exception e) { toast("Não há aplicações para partilhar."); } }
    void trashCurrent() {
        new UiDialog.Builder(this).setTitle("Mover para o lixo?").setMessage("Pode restaurá-la depois em Pastas → Lixo.").setPositiveButton("Mover", (d, w) -> {
            final long id = note.id; dirty = false; PlusUi.MAIN.removeCallbacks(autosave);
            worker.execute(() -> { try { if (id > 0) NotepadStore.trash(this, id); } catch (Exception e) { AppDiagnostics.record(this, "notepad-trash", e); } PlusUi.post(this, () -> { toast("Nota movida para o lixo."); note = null; list(); }); });
        }).setNegativeButton("Cancelar", null).show();
    }
    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (Auth.result(request, result)) return;
        if (request == DICTATE && result == RESULT_OK && data != null && body != null) {
            ArrayList<String> heard = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (heard == null || heard.isEmpty()) return;
            String current = body.getText().toString(); int at = Math.max(0, body.getSelectionEnd());
            applyEdit(NotepadText.insert(current, at, (at > 0 && !Character.isWhitespace(current.charAt(at - 1)) ? " " : "") + heard.get(0), false));
        }
        if ((request == TRANSFER_OUT || request == TRANSFER_IN) && result == RESULT_OK && data != null && data.getData() != null) { transferResult(request, data.getData()); return; }
        if (request == EXPORT && result == RESULT_OK && data != null && data.getData() != null) {
            Uri target = data.getData(); final String kind = exportKind;
            worker.execute(() -> { try (OutputStream out = getContentResolver().openOutputStream(target)) { if (out == null) throw new IOException(); write(kind, out); PlusUi.post(this, () -> toast("Nota exportada.")); } catch (Exception e) { AppDiagnostics.record(this, "notepad-export", e); PlusUi.post(this, () -> toast("Não foi possível exportar a nota.")); } });
        }
        if ((request == GALLERY && result == RESULT_OK && data != null && data.getData() != null) || (request == CAMERA && result == RESULT_OK && cameraShot != null)) {
            final Uri source = request == GALLERY ? data.getData() : Uri.fromFile(cameraShot); final File shot = request == CAMERA ? cameraShot : null;
            worker.execute(() -> { try { String name = NotepadMedia.image(this, source); PlusUi.post(this, () -> insertMedia("![" + tr("Imagem") + "](note-img:" + name + ")")); } catch (Exception e) { PlusUi.post(this, () -> toast("Não foi possível usar esta imagem.")); } finally { if (shot != null) shot.delete(); } });
        }
    }

    static final class SimpleWatcher implements TextWatcher {
        interface Change { void on(String text); }
        final Change change;
        SimpleWatcher(Change change) { this.change = change; }
        public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
        public void onTextChanged(CharSequence s, int a, int b, int c) {}
        public void afterTextChanged(Editable e) { change.on(e.toString()); }
    }
}
