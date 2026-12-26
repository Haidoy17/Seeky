package mz.bam.seeky.android;

import android.app.Activity;
import android.content.ClipData;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.*;
import android.text.style.*;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONArray;

/**
 * 5.82 · Consultar passagem, for the service: type "Jo 3:16", "Sl 23" or a few words and the passage shows at once,
 * from the Bible imported on the phone (no internet). From the Seeky, the Flash bubble or a note. When a note is
 * being written it can go straight into it ("Guardar na nota «…»"); closing without saving asks first.
 * Everything else is one touch away: copy, share, whole chapter, versions, listen, memorise, keep, new note.
 */
final class PassageLookup {
    static final ExecutorService WORK = Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "seeky-consulta"); t.setDaemon(true); return t; });
    static final String RECENT = "lookup_recent";

    final Activity a; final AppPalette p; final Runnable onClosed;
    /** Set when the lookup belongs to an open note (its "Passagem" button): the passage goes in at the cursor. */
    final NotepadActivity host;
    UiDialog dialog; EditText input; TextView noteLine, title, meta, body, empty; LinearLayout recents, hits, versions, actions, result; Button toNote;
    NotepadActivity.InUse note;
    BibleReferences.Reference ref; String text = "", version = ""; long source; List<StudyStore.Row> sources = new ArrayList<>();
    boolean savedToNote, closing; int serial;

    PassageLookup(Activity a, NotepadActivity host, Runnable onClosed) { this.a = a; this.host = host; this.onClosed = onClosed; p = AppPalette.of(a); source = a.getSharedPreferences(BibleLinks.PREFS, 0).getLong("bible_quick_source", -1); }
    static void show(Activity a, String typed, Runnable onClosed) { new PassageLookup(a, null, onClosed).open(typed); }
    static void forNote(NotepadActivity n) { new PassageLookup(n, n, null).open(""); }
    int dp(float n) { return PlusUi.dp(a, n); }
    String tr(String s) { return AppLanguage.text(a, s); }
    GradientDrawable round(int color, float r) { GradientDrawable g = new GradientDrawable(); g.setColor(color); g.setCornerRadius(dp(r)); return g; }
    TextView label(String s, float size, int color, boolean bold) { TextView t = new TextView(a); t.setText(s); t.setTextSize(size); t.setTextColor(color); if (bold) t.setTypeface(ThemeStyle.BOLD); return t; }

    void open(String typed) {
        note = host != null && host.note != null ? new NotepadActivity.InUse(host.note.id, host.currentTitle()) : NotepadActivity.inUse(a);
        LinearLayout root = new LinearLayout(a); root.setOrientation(LinearLayout.VERTICAL);
        // the note the passage can go into
        noteLine = label("", 13, p.accent, true); noteLine.setCompoundDrawablePadding(dp(6)); noteLine.setPadding(dp(16), dp(9), dp(16), dp(9)); noteLine.setBackground(round((p.accent & 0xffffff) | 0x1f000000, 12));
        if (note != null) { noteLine.setText(tr("Nota em uso") + ": " + (note.title.isEmpty() ? tr("Sem título") : note.title)); LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.bottomMargin = dp(10); root.addView(noteLine, lp); }
        // the field
        LinearLayout field = new LinearLayout(a); field.setGravity(Gravity.CENTER_VERTICAL); field.setBackground(round(p.tint, 16)); field.setPadding(dp(12), 0, dp(4), 0);
        field.addView(new Icons(a, "search", p.accent), new LinearLayout.LayoutParams(dp(20), dp(20)));
        input = new EditText(a); input.setHint(tr("Jo 3:16 · Sl 23 · Rm 8:28-39 · ou um trecho")); input.setSingleLine(true); input.setTextSize(17); input.setTextColor(p.ink); input.setHintTextColor(p.muted); input.setBackground(null); input.setPadding(dp(10), 0, dp(4), 0);
        input.setImeOptions(EditorInfo.IME_ACTION_SEARCH); input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        field.addView(input, new LinearLayout.LayoutParams(0, dp(54), 1));
        FrameLayout clear = new FrameLayout(a); clear.addView(new Icons(a, "close", p.muted), new FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)); clear.setContentDescription(tr("Limpar")); clear.setOnClickListener(v -> input.setText("")); Motion.touch(clear);
        field.addView(clear, new LinearLayout.LayoutParams(dp(44), dp(44)));
        root.addView(field, new LinearLayout.LayoutParams(-1, dp(54)));
        // recent lookups and saved passages (while nothing is typed)
        recents = new LinearLayout(a); recents.setGravity(Gravity.CENTER_VERTICAL);
        HorizontalScrollView rs = PlusUi.fade(new HorizontalScrollView(a)); rs.addView(recents); LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2); rp.topMargin = dp(10); root.addView(rs, rp);
        empty = label(tr("Escreva o livro, o capítulo e os versículos (Jo 3:16, Salmo 23, 1 Co 13:4-7) ou umas palavras do versículo. Funciona sem internet, com a Bíblia importada."), 13.5f, p.muted, false); empty.setPadding(dp(2), dp(12), dp(2), dp(4)); root.addView(empty);
        hits = new LinearLayout(a); hits.setOrientation(LinearLayout.VERTICAL); root.addView(hits, new LinearLayout.LayoutParams(-1, -2));
        // the passage
        result = new LinearLayout(a); result.setOrientation(LinearLayout.VERTICAL); result.setVisibility(View.GONE);
        title = label("", 20, p.ink, true); ThemeStyle.title(title, 20); LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-1, -2); tp.topMargin = dp(14); result.addView(title, tp);
        meta = label("", 13, p.muted, false); result.addView(meta);
        versions = new LinearLayout(a); versions.setGravity(Gravity.CENTER_VERTICAL); HorizontalScrollView vs = PlusUi.fade(new HorizontalScrollView(a)); vs.addView(versions); LinearLayout.LayoutParams vp = new LinearLayout.LayoutParams(-1, -2); vp.topMargin = dp(8); result.addView(vs, vp);
        body = label("", a.getSharedPreferences(BibleLinks.PREFS, 0).getFloat("bible_quick_size", 17), p.ink, false); body.setLineSpacing(dp(4), 1.12f); body.setTextIsSelectable(true); body.setPadding(dp(14), dp(12), dp(14), dp(12)); body.setBackground(round(p.tint, 16));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, -2); bp.topMargin = dp(10); result.addView(body, bp);
        toNote = new Button(a); toNote.setAllCaps(false); toNote.setTextSize(15); toNote.setTypeface(ThemeStyle.BOLD); toNote.setTextColor(p.onAccent); toNote.setBackground(round(p.accent, 16)); toNote.setMinHeight(dp(50));
        toNote.setOnClickListener(v -> saveToNote(null)); Motion.touch(toNote);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(-1, -2); np.topMargin = dp(12); result.addView(toNote, np);
        actions = new LinearLayout(a); actions.setGravity(Gravity.CENTER_VERTICAL); HorizontalScrollView as = PlusUi.fade(new HorizontalScrollView(a)); as.addView(actions); LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(-1, -2); ap.topMargin = dp(10); result.addView(as, ap);
        root.addView(result, new LinearLayout.LayoutParams(-1, -2));
        fillRecents();
        dialog = new UiDialog.Builder(a).setTitle(tr(host != null ? "Inserir passagem" : "Consultar passagem")).setView(root).setOnDismissListener(d -> closed()).create();
        // typing shows the passage straight away (a short pause so each key does not query the Bible)
        Runnable later = this::lookup;
        input.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int x, int y, int z) {} public void onTextChanged(CharSequence s, int x, int y, int z) {}
            public void afterTextChanged(Editable e) { clear.setVisibility(e.length() == 0 ? View.INVISIBLE : View.VISIBLE); PlusUi.MAIN.removeCallbacks(later); PlusUi.MAIN.postDelayed(later, 140); }
        });
        input.setOnEditorActionListener((v, id, e) -> { PlusUi.MAIN.removeCallbacks(later); lookup(); hideKeyboard(); return true; });
        clear.setVisibility(View.INVISIBLE);
        dialog.show();
        // the dialog gives every text box its own frame; this one already sits in the rounded field
        input.setBackground(null); input.setMinHeight(0); input.setTextSize(17); input.setPadding(dp(10), 0, dp(4), 0); input.setOnFocusChangeListener(null);
        if (typed != null && !typed.trim().isEmpty()) { input.setText(typed.trim()); input.setSelection(input.length()); }
        input.requestFocus(); input.postDelayed(() -> { InputMethodManager im = (InputMethodManager) a.getSystemService(Context.INPUT_METHOD_SERVICE); if (im != null) im.showSoftInput(input, 0); }, 150);
    }
    void hideKeyboard() { InputMethodManager im = (InputMethodManager) a.getSystemService(Context.INPUT_METHOD_SERVICE); if (im != null) im.hideSoftInputFromWindow(input.getWindowToken(), 0); }

    View chip(LinearLayout row, String icon, String text, boolean on, Runnable click) {
        LinearLayout c = new LinearLayout(a); c.setGravity(Gravity.CENTER_VERTICAL); c.setPadding(dp(icon == null ? 14 : 11), 0, dp(14), 0); c.setBackground(round(on ? p.accent : p.tint, 19));
        if (icon != null) c.addView(new Icons(a, icon, on ? p.onAccent : p.accent), new LinearLayout.LayoutParams(dp(18), dp(18)));
        TextView t = label(tr(text), 14, on ? p.onAccent : p.ink, true); t.setSingleLine(true); t.setPadding(icon == null ? 0 : dp(7), 0, 0, 0); c.addView(t);
        c.setContentDescription(tr(text)); c.setOnClickListener(v -> click.run()); Motion.touch(c);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, dp(40)); lp.rightMargin = dp(8); row.addView(c, lp); return c;
    }
    void fillRecents() {
        recents.removeAllViews();
        if (!BibleLinks.savedItems(a).isEmpty()) chip(recents, "bookmark", "Guardadas", false, () -> BibleLinks.saved(a));
        for (String r : recent(a)) chip(recents, "clock", r, false, () -> { input.setText(r); input.setSelection(input.length()); });
        ((View) recents.getParent()).setVisibility(recents.getChildCount() == 0 ? View.GONE : View.VISIBLE);
    }
    static List<String> recent(Context c) {
        List<String> out = new ArrayList<>();
        try { JSONArray all = new JSONArray(c.getSharedPreferences(BibleLinks.PREFS, 0).getString(RECENT, "[]")); for (int i = 0; i < all.length() && out.size() < 10; i++) out.add(all.getString(i)); } catch (Exception ignored) {}
        return out;
    }
    static void remember(Context c, String title) {
        List<String> now = recent(c); now.remove(title); now.add(0, title); JSONArray out = new JSONArray(); for (String s : now.subList(0, Math.min(10, now.size()))) out.put(s);
        c.getSharedPreferences(BibleLinks.PREFS, 0).edit().putString(RECENT, out.toString()).apply();
    }

    /** What is typed: a reference shows its verses; words show the verses they come from (both from the phone). */
    void lookup() {
        if (dialog == null || !dialog.isShowing()) return;
        String q = input.getText().toString().trim(); int token = ++serial;
        BibleReferences.Reference r = q.isEmpty() ? null : BibleReferences.lookup(q);
        hits.removeAllViews();
        if (q.isEmpty()) { result.setVisibility(View.GONE); empty.setVisibility(View.VISIBLE); ((View) recents.getParent()).setVisibility(recents.getChildCount() == 0 ? View.GONE : View.VISIBLE); ref = null; dialog.refit(); return; }
        ((View) recents.getParent()).setVisibility(View.GONE); empty.setVisibility(View.GONE);
        if (r != null) { load(r, token); return; }
        result.setVisibility(View.GONE); ref = null;
        if (!BibleFinder.looksLikeWords(q)) { TextView t = label(tr("Continue a escrever: livro, capítulo e versículo (ex.: Jo 3:16)."), 13.5f, p.muted, false); t.setPadding(dp(2), dp(12), 0, 0); hits.addView(t); dialog.refit(); return; }
        TextView wait = label(tr("A procurar o trecho…"), 13.5f, p.muted, false); wait.setPadding(dp(2), dp(12), 0, 0); hits.addView(wait);
        Context app = a.getApplicationContext();
        WORK.execute(() -> {
            List<BibleFinder.Hit> found = BibleFind.local(app, q, 5);
            PlusUi.post(a, () -> {
                if (token != serial) return; hits.removeAllViews();
                if (found.isEmpty()) { TextView t = label(tr("Nenhum versículo com essas palavras na Bíblia importada."), 13.5f, p.muted, false); t.setPadding(dp(2), dp(12), 0, 0); hits.addView(t); }
                for (BibleFinder.Hit h : found) {
                    SpannableStringBuilder s = new SpannableStringBuilder(h.title()); s.setSpan(new StyleSpan(Typeface.BOLD), 0, s.length(), 0); s.setSpan(new ForegroundColorSpan(p.accent), 0, s.length(), 0);
                    int at = s.length(); s.append('\n').append(h.text.length() > 140 ? h.text.substring(0, 140) + "…" : h.text); s.setSpan(new ForegroundColorSpan(p.ink), at, s.length(), 0);
                    TextView row = label("", 14.5f, p.ink, false); row.setText(s); row.setPadding(dp(12), dp(10), dp(12), dp(10)); row.setBackground(round(p.surface, 14));
                    row.setOnClickListener(v -> { input.setText(h.title()); input.setSelection(input.length()); }); Motion.touch(row);
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.topMargin = dp(8); hits.addView(row, lp);
                }
                dialog.refit();
            });
        });
    }
    void load(BibleReferences.Reference r, int token) {
        final long wanted = source;
        WORK.execute(() -> {
            List<StudyStore.Row> found = new ArrayList<>(); List<StudyStore.Row> verses = Collections.emptyList(); long chosen = 0;
            try (PlusStore db = new PlusStore(a)) {
                found = db.rows("bible_sources", null, null, "title COLLATE NOCASE", 200);
                for (StudyStore.Row s : found) if (s.id() == wanted) chosen = wanted;
                if (chosen == 0 && !found.isEmpty()) chosen = found.get(0).id();
                if (chosen > 0) verses = BibleLinks.Passage.verses(db, chosen, r.book, r.ranges.isEmpty() ? Collections.singletonList(new int[]{r.chapter, 1, r.chapter, BibleReferences.WHOLE}) : r.ranges);
            } catch (RuntimeException ignored) {}
            final List<StudyStore.Row> all = found, rows = verses; final long picked = chosen;
            PlusUi.post(a, () -> { if (token == serial) show(r, all, picked, rows); });
        });
    }
    void show(BibleReferences.Reference r, List<StudyStore.Row> all, long picked, List<StudyStore.Row> rows) {
        boolean changed = ref == null || !ref.title.equals(r.title); ref = r; sources = all; source = picked; version = "";
        for (StudyStore.Row s : all) if (s.id() == picked) version = s.s("title");
        if (changed) savedToNote = false;
        title.setText(r.title);
        SpannableStringBuilder out = new SpannableStringBuilder(); StringBuilder plain = new StringBuilder(); int count = 0;
        boolean chapters = !rows.isEmpty() && rows.get(0).n("chapter") != rows.get(rows.size() - 1).n("chapter");
        for (StudyStore.Row row : rows.subList(0, Math.min(rows.size(), 200))) {
            int c = (int) row.n("chapter"), v = (int) row.n("verse"); String value = row.s("value").trim();
            if (out.length() > 0) out.append(' ');
            int at = out.length(); out.append(chapters ? c + ":" + v : String.valueOf(v)); out.setSpan(new StyleSpan(Typeface.BOLD), at, out.length(), 0); out.setSpan(new ForegroundColorSpan(p.accent), at, out.length(), 0); out.setSpan(new RelativeSizeSpan(.75f), at, out.length(), 0); out.setSpan(new SuperscriptSpan(), at, out.length(), 0);
            out.append(' ').append(value); if (plain.length() > 0) plain.append(' '); plain.append(value); count++;
        }
        text = plain.toString();
        if (all.isEmpty()) { meta.setText(tr("Sem Bíblia importada")); body.setText(tr("Importe uma Bíblia uma vez (Estudo bíblico → Descarregar uma Bíblia) para ver aqui as palavras, sem internet.")); }
        else if (rows.isEmpty()) { meta.setText(version); body.setText(tr("Esta passagem não consta desta Bíblia.")); }
        else { meta.setText(version + " · " + count + " " + tr(count == 1 ? "versículo" : "versículos")); body.setText(out); }
        versions.removeAllViews(); ((View) versions.getParent()).setVisibility(all.size() > 1 ? View.VISIBLE : View.GONE);
        if (all.size() > 1) for (StudyStore.Row s : all) { long id = s.id(); chip(versions, id == picked ? "check" : null, s.s("title"), id == picked, () -> { source = id; a.getSharedPreferences(BibleLinks.PREFS, 0).edit().putLong("bible_quick_source", id).apply(); load(ref, ++serial); }); }
        boolean words = !text.isEmpty();
        toNote.setVisibility(words || all.isEmpty() ? View.VISIBLE : View.GONE);
        toNote.setText(note != null ? (savedToNote ? tr("Guardada na nota") : tr("Guardar na nota") + " «" + clip(note.title.isEmpty() ? tr("Sem título") : note.title, 22) + "»") : tr("Nova nota com a passagem"));
        toNote.setAlpha(savedToNote ? .6f : 1f);
        actions.removeAllViews();
        if (words) { chip(actions, "copy", "Copiar", false, this::copy); chip(actions, "share", "Partilhar", false, () -> ShareTools.text(a, block(true))); }
        chip(actions, "book", "Capítulo inteiro", false, () -> BibleLinks.readChapter(a, r.book, r.chapter, null));
        chip(actions, "collection", "Mais opções", false, () -> BibleLinks.open(a, r)); // versions side by side, listen, comments, A− / A+
        if (words) {
            chip(actions, "cards", "Decorar", false, this::memorise);
            chip(actions, "bookmark", "Guardar", false, () -> { BibleLinks.save(a, r, version, text); PlusUi.toast(a, "Passagem guardada."); fillRecents(); });
            if (note != null) chip(actions, "note", "Nova nota", false, () -> NotepadActivity.withPassage(a, r.title, text, version));
        }
        chip(actions, "edit", "Ler na Bíblia", false, () -> { dialog.dismiss(); BibleReaderActivity.open(a, r.book, r.ranges.isEmpty() ? r.chapter : r.ranges.get(0)[0], r.explicit && !r.ranges.isEmpty() ? r.ranges.get(0)[1] : 0); });
        result.setVisibility(View.VISIBLE);
        if (changed) remember(a, r.title);
        dialog.refit();
    }
    static String clip(String s, int n) { return s.length() > n ? s.substring(0, n - 1) + "…" : s; }
    /** The passage as the note keeps it ("> Hebreus 10:25 (ACF)\n> words"), or as plain text to share. */
    String block(boolean share) { return share ? ref.title + (version.isEmpty() ? "" : " (" + version + ")") + "\n" + text : text.isEmpty() ? "> " + ref.title : NotepadText.passage(ref.title, text, version); }
    void copy() { ((android.content.ClipboardManager) a.getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText(ref.title, block(true))); PlusUi.toast(a, "Passagem copiada."); }
    void memorise() { BibleReferences.Reference r = ref; String t = text, v = version; if (t.length() > 1500) { PlusUi.toast(a, "Para decorar, escolha uma passagem mais curta."); return; }
        WORK.execute(() -> { boolean added; try (BibleStudyStore st = new BibleStudyStore(a)) { added = st.addCard(r, t, v, System.currentTimeMillis()); } PlusUi.post(a, () -> PlusUi.toast(a, added ? "Adicionada aos cartões para decorar." : "Esta passagem já está nos cartões.")); }); }

    /** Into the note in use (at the cursor when the note is open), or a new note when no note is being written. */
    void saveToNote(Runnable after) {
        if (ref == null) return;
        if (note == null) { dialog.dismiss(); NotepadActivity.withPassage(a, ref.title, text, version); return; }
        if (savedToNote) { PlusUi.toast(a, "Esta passagem já está na nota."); return; }
        String b = block(false); savedToNote = true;
        if (host != null) { host.insertBlock(b); PlusUi.toast(a, "Passagem inserida na nota."); if (dialog.isShowing()) dialog.dismiss(); if (after != null) after.run(); return; }
        NotepadActivity.addToNote(a, note.id, b, ok -> {
            PlusUi.toast(a, ok ? AppLanguage.text(a, "Guardada na nota") + " «" + note.title + "»." : AppLanguage.text(a, "Não foi possível guardar na nota."));
            if (!ok) savedToNote = false;
            if (dialog.isShowing() && ref != null) toNote.setText(savedToNote ? tr("Guardada na nota") : tr("Guardar na nota")); toNote.setAlpha(savedToNote ? .6f : 1f);
            if (after != null) after.run();
        });
    }
    /** Closing with a passage on screen that did not go into the note in use: asks. */
    void closed() {
        if (closing) return; closing = true; PlusUi.MAIN.removeCallbacks(this::lookup);
        if (note != null && ref != null && !savedToNote && !text.isEmpty() && !a.isFinishing()) {
            new UiDialog.Builder(a).setTitle(tr("Guardar na nota?")).setMessage(ref.title + " → «" + (note.title.isEmpty() ? tr("Sem título") : note.title) + "»")
                .setPositiveButton("Guardar", (d, w) -> saveToNote(this::finish)).setNegativeButton("Não guardar", (d, w) -> finish()).setOnCancelListener(d -> finish()).show();
        } else finish();
    }
    void finish() { if (onClosed != null) PlusUi.MAIN.postDelayed(onClosed, 250); }
}
