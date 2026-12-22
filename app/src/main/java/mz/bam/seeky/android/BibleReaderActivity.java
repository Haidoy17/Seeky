package mz.bam.seeky.android;

import android.app.Activity;
import android.content.*;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.text.*;
import android.text.method.LinkMovementMethod;
import android.text.style.*;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.util.*;
import org.json.JSONObject;

/**
 * 5.63 · Ler a Bíblia: the chosen Bible chapter by chapter, as in a Bible app. On top: the book, the chapter and the
 * version (each one a chip that opens its list), "Ouvir" and ⋮ (Opções · Ativar 2 versões). The text has its section
 * titles; a verse touched can be highlighted in a colour, copied, shared or noted. Opções: letter size, alignment
 * (justified too), type of letter, verse by verse or classic paragraphs, night mode and the page colour. With two
 * versions, the screen is split in two, the second version below. ‹ › change chapter; the place is remembered.
 */
public final class BibleReaderActivity extends Activity {
    static final String PREFS = "bible_reader";
    static final int[] PAPERS = {0xffffffff, 0xfff6efdf, 0xffeaf3e6, 0xffe8eef8, 0xfff0f0f0, 0xff1e1e1e};
    static final String[] PAPER_NAMES = {"Branco", "Sépia", "Verde", "Azul", "Cinzento", "Escuro"};
    static final int[] MARKS = {0xfffff176, 0xffa5d6a7, 0xff90caf9, 0xfff8bbd0, 0xffffcc80};
    static final String[] MARK_NAMES = {"Amarelo", "Verde", "Azul", "Rosa", "Laranja"};
    static final String[] FONTS = {"Normal", "Serifa", "Monoespaçada", "Sans"};
    static final String[] ALIGNS = {"align-l", "align-c", "align-r", "justify"};
    static final String[] ALIGN_NAMES = {"À esquerda", "Ao centro", "À direita", "Justificado"};

    static void open(Context c, String book, int chapter, int verse) {
        Intent i = new Intent(c, BibleReaderActivity.class);
        if (book != null) i.putExtra("book", book).putExtra("chapter", chapter).putExtra("verse", verse);
        if (!(c instanceof Activity)) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        c.startActivity(i);
    }
    static void open(Context c, BibleReferences.Reference r) {
        if (r == null) { open(c, null, 0, 0); return; }
        int chapter = r.ranges.isEmpty() ? r.chapter : r.ranges.get(0)[0], verse = r.explicit && !r.ranges.isEmpty() ? r.ranges.get(0)[1] : 0;
        Intent i = new Intent(c, BibleReaderActivity.class).putExtra("book", r.book).putExtra("chapter", chapter).putExtra("verse", verse);
        if (r.explicit && !r.ranges.isEmpty() && r.ranges.get(0)[2] == chapter) i.putExtra("verse_to", Math.min(r.ranges.get(0)[3], 999));
        if (!(c instanceof Activity)) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        c.startActivity(i);
    }

    AppPalette colors; SharedPreferences prefs;
    List<StudyStore.Row> sources = new ArrayList<>();
    long source, second = -1; String book = "Génesis"; int chapter = 1, lastChapter = 1, target, targetTo, serial;
    List<String> books = new ArrayList<>();
    LinearLayout pages; TextView bookChip, chapterChip, versionChip, secondChip, voiceChip; ScrollView firstScroll, secondScroll; TextView firstText, secondText;
    FrameLayout stage; View before, after;
    /** verse number → [start, end] in the first text (to mark, highlight and speak). */
    final Map<Integer, int[]> places = new LinkedHashMap<>(); final Map<Integer, String> words = new LinkedHashMap<>();
    TextToSpeech voice; int speaking = -1;

    @Override protected void attachBaseContext(Context c) { super.attachBaseContext(AppLanguage.wrap(c)); }
    int dp(float n) { return PlusUi.dp(this, n); }
    String tr(String s) { return AppLanguage.text(this, s); }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        colors = AppPalette.of(this); prefs = getSharedPreferences(PREFS, 0);
        book = prefs.getString("book", book); chapter = prefs.getInt("chapter", 1);
        source = getSharedPreferences("seeky", 0).getLong("bible_quick_source", -1); second = prefs.getLong("second", -1);
        Intent i = getIntent();
        if (i.hasExtra("book")) { book = i.getStringExtra("book"); chapter = Math.max(1, i.getIntExtra("chapter", 1)); target = i.getIntExtra("verse", 0); targetTo = Math.max(target, i.getIntExtra("verse_to", target)); }
        build(); load(); window();
    }
    /** 5.65: Tela ligada, Tela cheia. */
    void window() {
        if (prefs.getBoolean("screen_on", false)) getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); else getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (Build.VERSION.SDK_INT >= 30 && getWindow().getInsetsController() != null) {
            android.view.WindowInsetsController w = getWindow().getInsetsController();
            if (prefs.getBoolean("full_screen", false)) { w.hide(android.view.WindowInsets.Type.systemBars()); w.setSystemBarsBehavior(android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE); }
            else w.show(android.view.WindowInsets.Type.systemBars());
        }
    }
    @Override protected void onPause() { super.onPause(); prefs.edit().putString("book", book).putInt("chapter", chapter).apply(); }
    @Override protected void onDestroy() { quiet(); UiDialog.dismissAll(this); super.onDestroy(); }

    // ---- look
    boolean night() { return prefs.getBoolean("night", false); }
    int paper() { return night() ? 0xff121418 : PAPERS[Math.max(0, Math.min(PAPERS.length - 1, prefs.getInt("paper", 0)))]; }
    int ink() { int p = paper(); return AppPalette.contrast(p, 0xff000000) >= AppPalette.contrast(p, 0xffffffff) ? 0xff22252b : 0xffdadde3; }
    int soft() { return ThemeColors.blend(ink(), paper(), .45f); }
    int accent() { int a = colors.accent; for (int k = 0; k < 20 && AppPalette.contrast(a, paper()) < 3; k++) a = ThemeColors.blend(a, ink(), .15f); return a; }
    float size() { return prefs.getFloat("size", 19); }
    Typeface face() { switch (prefs.getString("font", "Serifa")) { case "Serifa": return Typeface.SERIF; case "Monoespaçada": return Typeface.MONOSPACE; case "Sans": return Typeface.create("sans-serif-light", Typeface.NORMAL); default: return Typeface.DEFAULT; } }

    void build() {
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setFitsSystemWindows(true);
        LinearLayout bar = new LinearLayout(this); bar.setGravity(Gravity.CENTER_VERTICAL); bar.setPadding(dp(6), dp(6), dp(6), dp(6));
        bar.addView(icon("back", "Voltar", this::finish), new LinearLayout.LayoutParams(dp(44), dp(44)));
        LinearLayout chips = new LinearLayout(this); chips.setGravity(Gravity.CENTER_VERTICAL);
        // 5.67: book and chapter in one capsule, the version as an outlined pill
        capsule = new LinearLayout(this); capsule.setGravity(Gravity.CENTER_VERTICAL); capsule.setPadding(dp(4), 0, dp(4), 0);
        bookChip = chip(capsule, "", this::chooseBook); chapterChip = chip(capsule, "", this::chooseChapter);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-2, dp(42)); cp.rightMargin = dp(8); chips.addView(capsule, cp);
        versionChip = chip(chips, "", () -> chooseVersion(false));
        HorizontalScrollView hs = PlusUi.fade(new HorizontalScrollView(this)); hs.setHorizontalScrollBarEnabled(false); hs.addView(chips);
        bar.addView(hs, new LinearLayout.LayoutParams(0, -2, 1));
        View speak = icon("speaker", "Ouvir o capítulo", this::listen); bar.addView(speak, new LinearLayout.LayoutParams(dp(44), dp(44)));
        bar.addView(icon("more", "Mais", this::menu), new LinearLayout.LayoutParams(dp(44), dp(44)));
        LinearLayout head = new LinearLayout(this); head.setOrientation(LinearLayout.VERTICAL); head.addView(bar, new LinearLayout.LayoutParams(-1, -2));
        progress = new View(this); track = new FrameLayout(this); track.addView(progress, new FrameLayout.LayoutParams(0, -1));
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-1, dp(3)); tp.setMargins(dp(18), 0, dp(18), dp(2)); head.addView(track, tp);
        voiceChip = new TextView(this); voiceChip.setVisibility(View.GONE);

        stage = new FrameLayout(this);
        pages = new LinearLayout(this); pages.setOrientation(LinearLayout.VERTICAL);
        // 5.84: a page that moves only with the finger (it shook and went back to the top while being dragged)
        firstScroll = new CalmScrollView(this); firstText = page(firstScroll);
        secondScroll = new CalmScrollView(this); secondText = page(secondScroll);
        stage.addView(pages, new FrameLayout.LayoutParams(-1, -1));
        // 5.67: one floating pill at the bottom: ‹  Capítulo 14 de 21  ›
        before = round("‹", "Capítulo anterior", () -> step(-1)); after = round("›", "Capítulo seguinte", () -> step(1));
        dock = new LinearLayout(this); dock.setGravity(Gravity.CENTER_VERTICAL); dock.setPadding(dp(6), 0, dp(6), 0); dock.setElevation(dp(6));
        where = new TextView(this); where.setTextSize(13); where.setTypeface(ThemeStyle.BOLD); where.setGravity(Gravity.CENTER); where.setPadding(dp(10), 0, dp(10), 0); where.setOnClickListener(v -> chooseChapter());
        dock.addView(before, new LinearLayout.LayoutParams(dp(44), dp(44))); dock.addView(where, new LinearLayout.LayoutParams(-2, dp(44))); dock.addView(after, new LinearLayout.LayoutParams(dp(44), dp(44)));
        FrameLayout.LayoutParams dl = new FrameLayout.LayoutParams(-2, dp(52), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL); dl.bottomMargin = dp(18); stage.addView(dock, dl);
        // 5.85: the top bar lies over the page (it used to sit above it and, when "Ocultar menus" hid it, the page
        // changed height under the finger and shook); the text starts below it and slides under it when it hides
        stage.addView(head, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));
        head.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, orr, ob) -> { int h = b - t; if (h != ob - ot) for (TextView pageText : new TextView[]{firstText, secondText}) pageText.setPadding(pageText.getPaddingLeft(), dp(6) + h, pageText.getPaddingRight(), pageText.getPaddingBottom()); });
        root.addView(stage, new LinearLayout.LayoutParams(-1, 0, 1));
        topBar = head;
        setContentView(root); paint(root);
        // 5.65: "Ocultar menus ao rolar": the top bar and ‹ › go away while reading down and come back going up.
        final int[] travel = {0}; final boolean[] hidden = {false};
        firstScroll.setOnScrollChangeListener((v, x, y, ox, oy) -> {
            if (!prefs.getBoolean("hide_menus", true)) return;
            int dy = y - oy; if (dy == 0) return;
            // only a clear movement in one direction (24 dp) hides or shows the bars, and only by sliding them: the
            // page itself never changes size while it is being read
            travel[0] = (travel[0] > 0) == (dy > 0) ? travel[0] + dy : dy;
            boolean hide = !hidden[0] && travel[0] > dp(24) && y > topBar.getHeight(), show = hidden[0] && (travel[0] < -dp(24) || y < dp(8));
            if (hide) { hidden[0] = true; topBar.animate().translationY(-topBar.getHeight()).setDuration(180); dock.animate().alpha(0f).translationY(dp(40)).setDuration(180); }
            else if (show) { hidden[0] = false; topBar.animate().translationY(0).setDuration(180); dock.animate().alpha(1f).translationY(0).setDuration(180); }
        });
    }
    View topBar, progress; FrameLayout track; LinearLayout capsule, dock; TextView where;
    TextView page(ScrollView scroll) {
        TextView t = new TextView(this); t.setPadding(dp(24), dp(6), dp(24), dp(110)); t.setLineSpacing(dp(4), 1.32f);
        t.setMovementMethod(LinkMovementMethod.getInstance()); t.setHighlightColor(Color.TRANSPARENT);
        scroll.addView(t, new FrameLayout.LayoutParams(-1, -2)); scroll.setFillViewport(true); return t;
    }
    void paint(View root) {
        int paper = paper(); root.setBackgroundColor(paper); if (topBar != null) topBar.setBackgroundColor(paper); getWindow().setStatusBarColor(paper); getWindow().setNavigationBarColor(paper);
        if (Build.VERSION.SDK_INT >= 23) getWindow().getDecorView().setSystemUiVisibility(AppPalette.contrast(paper, 0xff000000) > 7 ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR : 0);
        int soft = ThemeColors.blend(paper, ink(), .07f);
        GradientDrawable cap = new GradientDrawable(); cap.setCornerRadius(dp(21)); cap.setColor(soft); capsule.setBackground(cap);
        for (TextView t : new TextView[]{bookChip, chapterChip}) { t.setBackground(null); t.setTextColor(ink()); t.setPadding(dp(10), 0, dp(8), 0); }
        bookChip.setTextSize(15); versionChip.setPadding(dp(10), 0, dp(10), 0); chapterChip.setTextColor(accent());
        GradientDrawable ver = new GradientDrawable(); ver.setCornerRadius(dp(19)); ver.setColor(Color.TRANSPARENT); ver.setStroke(dp(1.4f), ThemeColors.blend(paper, ink(), .25f)); versionChip.setBackground(ver); versionChip.setTextColor(ink()); versionChip.setTextSize(13); versionChip.setLetterSpacing(.06f);
        if (dock != null) { GradientDrawable d = new GradientDrawable(); d.setCornerRadius(dp(26)); d.setColor(ThemeColors.blend(paper, ink(), night() ? .14f : .05f)); d.setStroke(dp(1), ThemeColors.blend(paper, ink(), .12f)); dock.setBackground(d); where.setTextColor(ink()); }
        for (View v : new View[]{before, after}) { v.setBackground(null); ((TextView) v).setTextColor(accent()); v.setElevation(0); }
        if (track != null) { GradientDrawable tr = new GradientDrawable(); tr.setCornerRadius(dp(2)); tr.setColor(ThemeColors.blend(paper, ink(), .08f)); track.setBackground(tr); GradientDrawable pr = new GradientDrawable(); pr.setCornerRadius(dp(2)); pr.setColor(accent()); progress.setBackground(pr); }
        for (TextView t : new TextView[]{firstText, secondText}) {
            t.setTextColor(ink()); t.setTextSize(size()); t.setTypeface(face());
            int align = prefs.getInt("align", 0);
            t.setGravity(align == 1 ? Gravity.CENTER_HORIZONTAL : align == 2 ? Gravity.END : Gravity.START);
            if (Build.VERSION.SDK_INT >= 26) t.setJustificationMode(align == 3 ? android.text.Layout.JUSTIFICATION_MODE_INTER_WORD : android.text.Layout.JUSTIFICATION_MODE_NONE);
        }
        if (topBar instanceof LinearLayout && ((LinearLayout) topBar).getChildAt(0) instanceof LinearLayout) { LinearLayout bar = (LinearLayout) ((LinearLayout) topBar).getChildAt(0); for (int k = 0; k < bar.getChildCount(); k++) if (bar.getChildAt(k) instanceof FrameLayout) recolor((FrameLayout) bar.getChildAt(k)); }
    }
    void recolor(FrameLayout f) { String name = (String) f.getTag(); if (name == null) return; f.removeAllViews(); f.addView(new Icons(this, name, ink()), new FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER)); }
    FrameLayout icon(String name, String label, Runnable action) {
        FrameLayout f = new FrameLayout(this); f.setTag(name); f.addView(new Icons(this, name, ink()), new FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER));
        f.setContentDescription(tr(label)); f.setOnClickListener(v -> action.run()); Motion.touch(f); return f;
    }
    TextView round(String sign, String label, Runnable action) {
        TextView t = new TextView(this); t.setText(sign); t.setTextSize(26); t.setGravity(Gravity.CENTER); t.setPadding(0, 0, 0, dp(3)); t.setElevation(dp(3));
        t.setContentDescription(tr(label)); t.setOnClickListener(v -> action.run()); Motion.touch(t); return t;
    }
    TextView chip(LinearLayout row, String text, Runnable action) {
        TextView t = new TextView(this); t.setText(text); t.setTextSize(15); t.setTypeface(ThemeStyle.BOLD); t.setGravity(Gravity.CENTER); t.setSingleLine(true); t.setPadding(dp(14), 0, dp(14), 0);
        t.setOnClickListener(v -> action.run()); Motion.touch(t);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, dp(38)); lp.rightMargin = dp(8); row.addView(t, lp); return t;
    }
    void styleChip(TextView t) { if (t == null) return; GradientDrawable g = new GradientDrawable(); g.setCornerRadius(dp(19)); g.setColor(ThemeColors.blend(paper(), ink(), .09f)); t.setBackground(g); t.setTextColor(ink()); }

    // ---- data
    void load() {
        final int token = ++serial; final String b = book; final int ch = chapter; final long wanted = source, other = second;
        PlusUi.run(this, () -> {
            List<StudyStore.Row> found; List<StudyStore.Row> one = new ArrayList<>(), two = new ArrayList<>(); List<String> names = new ArrayList<>(); long chosen = 0; int max = 0; String bk = b; int c = ch;
            try (PlusStore db = new PlusStore(this)) {
                found = db.rows("bible_sources", null, null, "title COLLATE NOCASE", 200);
                for (StudyStore.Row s : found) if (s.id() == wanted) chosen = wanted;
                if (chosen == 0 && !found.isEmpty()) chosen = found.get(0).id();
                if (chosen > 0) {
                    Set<String> have = new HashSet<>();
                    try (Cursor q = db.getReadableDatabase().rawQuery("SELECT DISTINCT book FROM bible_verses WHERE source=?", new String[]{"" + chosen})) { while (q.moveToNext()) have.add(q.getString(0)); }
                    for (String n : BibleReferences.books(true)) if (have.remove(n)) names.add(n);
                    names.addAll(have);
                    if (!names.contains(bk) && !names.isEmpty()) { bk = names.get(0); c = 1; }
                    try (Cursor q = db.getReadableDatabase().rawQuery("SELECT IFNULL(MAX(chapter),0) FROM bible_verses WHERE source=? AND book=?", new String[]{"" + chosen, bk})) { if (q.moveToFirst()) max = q.getInt(0); }
                    c = Math.max(1, Math.min(c, Math.max(1, max)));
                    one = db.rows("bible_verses", "source=? AND book=? AND chapter=?", new String[]{"" + chosen, bk, "" + c}, "verse", 400);
                    if (other > 0 && other != chosen) two = db.rows("bible_verses", "source=? AND book=? AND chapter=?", new String[]{"" + other, bk, "" + c}, "verse", 400);
                }
            }
            Map<String, List<String>> heads = chosen > 0 && !prefs.getBoolean("no_titles", false) ? BibleTitles.chapters(this, chosen, bk, c, c) : new HashMap<>();
            Map<Integer, int[]> jesus = chosen > 0 && prefs.getBoolean("jesus", true) ? BibleTitles.red(this, chosen, bk, c) : new HashMap<>();
            List<BibleComments.Comment> comments = prefs.getBoolean("note_icons", true) ? BibleComments.chapters(this, bk, c, c) : new ArrayList<>();
            final long picked = chosen; final int last = max; final String fb = bk; final int fc = c; final List<StudyStore.Row> a1 = one, a2 = two;
            PlusUi.post(this, () -> { if (token == serial && !isFinishing()) { red = jesus; notes = comments; show(found, names, picked, fb, fc, last, a1, a2, heads); } });
        });
    }
    static String spaced(String s) { StringBuilder b = new StringBuilder(); for (int i = 0; i < s.length(); i++) { if (i > 0 && s.charAt(i) != ' ' && s.charAt(i - 1) != ' ') b.append('\u2009'); b.append(s.charAt(i)); } return b.toString(); }
    Map<Integer, int[]> red = new HashMap<>(); List<BibleComments.Comment> notes = new ArrayList<>();
    static final int[] JESUS = {0xffd32f2f, 0xff9b1b30, 0xff1565c0, 0xff00796b, 0xff7b1fa2};
    static final String[] JESUS_NAMES = {"Vermelho clássico", "Vinho", "Azul", "Verde-azulado", "Roxo"};
    int jesusColor() { int c = JESUS[Math.max(0, Math.min(JESUS.length - 1, prefs.getInt("jesus_color", 0)))]; return night() ? ThemeColors.blend(c, 0xffffffff, .35f) : c; }
    String name(long id) { for (StudyStore.Row s : sources) if (s.id() == id) return s.s("title"); return ""; }
    static String shortName(String title) { String t = title.trim(); java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\(([A-Z0-9]{2,8})\\)").matcher(t); if (m.find()) return m.group(1); return t.length() > 18 ? t.substring(0, 17) + "…" : t; }

    void show(List<StudyStore.Row> found, List<String> names, long picked, String b, int c, int last, List<StudyStore.Row> one, List<StudyStore.Row> two, Map<String, List<String>> heads) {
        sources = found; books = names; source = picked; book = b; chapter = c; lastChapter = Math.max(1, last); quiet();
        prefs.edit().putString("book", book).putInt("chapter", chapter).apply();
        if (found.isEmpty()) { empty(); return; }
        bookChip.setText(book + "  ▾"); chapterChip.setText(chapter + "  ▾"); versionChip.setText(shortName(name(source)) + "  ▾");
        before.setVisibility(chapter > 1 ? View.VISIBLE : View.INVISIBLE); after.setVisibility(chapter < lastChapter ? View.VISIBLE : View.INVISIBLE);
        where.setText(tr("Capítulo") + " " + chapter + " " + tr("de") + " " + lastChapter);
        track.post(() -> { FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) progress.getLayoutParams(); lp.width = (int) (track.getWidth() * (chapter / (float) Math.max(1, lastChapter))); progress.setLayoutParams(lp); });
        places.clear(); words.clear();
        firstText.setText(render(one, heads, true));
        pages.removeAllViews();
        boolean split = second > 0 && second != source && sources.size() > 1;
        pages.addView(firstScroll, new LinearLayout.LayoutParams(-1, 0, 1));
        if (split) {
            LinearLayout mid = new LinearLayout(this); mid.setGravity(Gravity.CENTER_VERTICAL); mid.setPadding(dp(12), dp(4), dp(8), dp(4)); mid.setBackgroundColor(ThemeColors.blend(paper(), ink(), .06f));
            secondChip = chip(mid, shortName(name(second)) + "  ▾", () -> chooseVersion(true)); styleChip(secondChip);
            View gap = new View(this); mid.addView(gap, new LinearLayout.LayoutParams(0, 1, 1));
            FrameLayout close = icon("close", "Fechar a 2.ª versão", () -> { second = -1; prefs.edit().putLong("second", -1).apply(); load(); }); mid.addView(close, new LinearLayout.LayoutParams(dp(40), dp(40)));
            pages.addView(mid, new LinearLayout.LayoutParams(-1, -2));
            secondText.setText(two.isEmpty() ? tr("Este capítulo não consta desta Bíblia.") : render(two, Collections.emptyMap(), false));
            pages.addView(secondScroll, new LinearLayout.LayoutParams(-1, 0, 1));
            secondScroll.scrollTo(0, 0);
        }
        firstScroll.scrollTo(0, 0);
        if (target > 0) firstText.postDelayed(() -> { reveal(target); target = 0; }, 150);
    }
    /** The chapter as text: section titles, verse numbers, highlights; each verse can be touched. */
    CharSequence render(List<StudyStore.Row> rows, Map<String, List<String>> heads, boolean main) {
        SpannableStringBuilder out = new SpannableStringBuilder();
        if (rows.isEmpty()) { out.append(tr("Este capítulo não consta desta Bíblia.")); return out; }
        boolean verseByVerse = prefs.getBoolean("verse_by_verse", true); JSONObject marks = marks();
        // 5.67: the book in spaced capitals, the chapter number large in the accent colour
        int headStart = out.length(); out.append(spaced(book.toUpperCase(Locale.ROOT))).append('\n');
        out.setSpan(new RelativeSizeSpan(.72f), headStart, out.length(), 0); out.setSpan(new ForegroundColorSpan(soft()), headStart, out.length(), 0); out.setSpan(new StyleSpan(Typeface.BOLD), headStart, out.length(), 0); out.setSpan(new AlignmentSpan.Standard(android.text.Layout.Alignment.ALIGN_CENTER), headStart, out.length(), 0);
        int numberStart = out.length(); out.append(String.valueOf(chapter)).append('\n');
        out.setSpan(new RelativeSizeSpan(2.6f), numberStart, out.length(), 0); out.setSpan(new ForegroundColorSpan(accent()), numberStart, out.length(), 0); out.setSpan(new TypefaceSpan("serif"), numberStart, out.length(), 0); out.setSpan(new AlignmentSpan.Standard(android.text.Layout.Alignment.ALIGN_CENTER), numberStart, out.length(), 0);
        for (StudyStore.Row r : rows) {
            int v = (int) r.n("verse"); String value = r.s("value").replaceAll("<[^>]+>", "").replaceAll("\\s+", " ").trim();
            List<String> titles = heads.getOrDefault(chapter + ":" + v, Collections.emptyList());
            for (String t : titles) {
                if (out.length() > 0 && out.charAt(out.length() - 1) != '\n') out.append('\n');
                int a = out.length(); out.append('\n').append(t).append('\n');
                out.setSpan(new StyleSpan(Typeface.BOLD), a, out.length(), 0); out.setSpan(new RelativeSizeSpan(.92f), a, out.length(), 0); out.setSpan(new ForegroundColorSpan(accent()), a, out.length(), 0); out.setSpan(new TypefaceSpan("sans-serif-medium"), a, out.length(), 0);
            }
            if (out.length() > 0 && out.charAt(out.length() - 1) != '\n') out.append(verseByVerse ? "\n" : " ");
            int start = out.length();
            out.append(String.valueOf(v));
            if (prefs.getBoolean("superscript", true)) { out.setSpan(new SuperscriptSpan(), start, out.length(), 0); out.setSpan(new RelativeSizeSpan(.62f), start, out.length(), 0); } // 5.65: or as big as the text
            out.setSpan(new ForegroundColorSpan(accent()), start, out.length(), 0); out.setSpan(new StyleSpan(Typeface.BOLD), start, out.length(), 0);
            if (!prefs.getBoolean("no_space", false)) out.append(' '); // 5.65: "Remover espaço inicial"
            int body = out.length(); out.append(value); int end = out.length();
            int[] jw = main ? red.get(v) : null; // 5.65: Palavras de Jesus
            if (jw != null) for (int k = 0; k + 1 < jw.length; k += 2) if (jw[k] >= 0 && jw[k + 1] <= value.length() && jw[k] < jw[k + 1]) out.setSpan(new ForegroundColorSpan(jesusColor()), body + jw[k], body + jw[k + 1], 0);
            if (main && !notes.isEmpty()) for (BibleComments.Comment m : notes) if (m.anchor(chapter) == v && chapter >= m.chapter && chapter <= m.chapterTo) {
                int at = out.length(); out.append(" 💬"); final BibleComments.Comment cm = m;
                out.setSpan(new ClickableSpan() { @Override public void onClick(View w) { new UiDialog.Builder(BibleReaderActivity.this).setTitle(cm.where()).setMessage(cm.text).setPositiveButton("Fechar", null).show(); } @Override public void updateDrawState(TextPaint p) { p.setColor(accent()); } }, at, out.length(), 0);
                break;
            }
            int mark = marks.optInt(key(v), 0); if (mark != 0) { boolean dark = AppPalette.contrast(paper(), 0xff000000) < AppPalette.contrast(paper(), 0xffffffff); out.setSpan(new BackgroundColorSpan(dark ? (mark & 0xffffff) | 0x70000000 : mark), body, end, 0); if (!dark) out.setSpan(new ForegroundColorSpan(0xff22252b), body, end, 0); }
            final int verse = v; final String text = value;
            out.setSpan(new ClickableSpan() { @Override public void onClick(View w) { verseMenu(verse, text, main); } @Override public void updateDrawState(TextPaint p) {} }, start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            if (main) { places.put(v, new int[]{body, end}); words.put(v, value); }
        }
        return out;
    }
    void reveal(int verse) {
        int[] at = places.get(verse); android.text.Layout l = firstText.getLayout(); if (at == null || l == null) return;
        int to = Math.max(verse, targetTo); Spannable s = (Spannable) firstText.getText();
        for (int v = verse; v <= to; v++) { int[] p = places.get(v); if (p != null) s.setSpan(new BackgroundColorSpan((accent() & 0xffffff) | 0x33000000), p[0], p[1], 0); }
        firstScroll.smoothScrollTo(0, Math.max(0, l.getLineTop(l.getLineForOffset(at[0])) - dp(60)));
    }
    void step(int d) { int next = chapter + d; if (next < 1 || next > lastChapter) return; chapter = next; target = 0; load(); }

    // ---- choosing
    /** 5.67: the books as tiles, Antigo / Novo Testamento. */
    void chooseBook() {
        if (books.isEmpty()) return;
        Screens sc = new Screens(this); LinearLayout form = sc.column(); final UiDialog[] dialog = new UiDialog[1];
        List<String> canon = BibleReferences.books(true); int ntAt = canon.indexOf("Mateus");
        List<List<String>> parts = Arrays.asList(new ArrayList<>(), new ArrayList<>());
        for (String b : books) { int at = canon.indexOf(b); parts.get(at >= 0 && ntAt >= 0 && at >= ntAt ? 1 : 0).add(b); }
        for (int part = 0; part < 2; part++) {
            List<String> list = parts.get(part); if (list.isEmpty()) continue;
            form.addView(sc.section(part == 0 ? "Antigo Testamento" : "Novo Testamento"));
            GridLayout grid = new GridLayout(this); grid.setColumnCount(3);
            int w = (Math.min(getResources().getDisplayMetrics().widthPixels - dp(24), dp(520)) - dp(64)) / 3;
            for (String name : list) {
                boolean here = name.equals(book);
                TextView t = new TextView(this); t.setText(name); t.setTextSize(13.5f); t.setGravity(Gravity.CENTER); t.setSingleLine(true); t.setEllipsize(android.text.TextUtils.TruncateAt.END); t.setPadding(dp(6), 0, dp(6), 0);
                t.setTypeface(here ? ThemeStyle.BOLD : Typeface.DEFAULT); t.setTextColor(here ? colors.onAccent : colors.ink);
                GradientDrawable g = new GradientDrawable(); g.setCornerRadius(dp(12)); g.setColor(here ? colors.accent : colors.tint); t.setBackground(g);
                t.setOnClickListener(v -> { if (dialog[0] != null) dialog[0].dismiss(); book = name; chapter = 1; target = 0; load(); PlusUi.MAIN.postDelayed(this::chooseChapter, 250); }); Motion.touch(t);
                GridLayout.LayoutParams lp = new GridLayout.LayoutParams(); lp.width = w; lp.height = dp(44); lp.setMargins(dp(4), dp(4), dp(4), dp(4)); grid.addView(t, lp);
            }
            form.addView(grid);
        }
        ScrollView sv = new ScrollView(this); sv.addView(form);
        dialog[0] = new UiDialog.Builder(this).setTitle("Livro").setView(sv).setNegativeButton("Fechar", null).create(); dialog[0].show();
    }
    void chooseBookList() {
        if (books.isEmpty()) return;
        String[] names = books.toArray(new String[0]);
        new UiDialog.Builder(this).setTitle("Livro").setSingleChoiceItems(names, Math.max(0, books.indexOf(book)), (d, i) -> { d.dismiss(); book = books.get(i); chapter = 1; target = 0; load(); chooseChapter(); }).setNegativeButton("Fechar", null).show();
    }
    void chooseChapter() {
        GridLayout grid = new GridLayout(this); grid.setColumnCount(5); int cell = dp(52);
        final UiDialog[] dialog = new UiDialog[1];
        for (int n = 1; n <= lastChapter; n++) {
            final int c = n; TextView t = new TextView(this); t.setText(String.valueOf(n)); t.setGravity(Gravity.CENTER); t.setTextSize(16); t.setTextColor(n == chapter ? colors.onAccent : colors.ink);
            GradientDrawable g = new GradientDrawable(); g.setCornerRadius(dp(12)); g.setColor(n == chapter ? colors.accent : colors.tint); t.setBackground(g);
            t.setOnClickListener(v -> { if (dialog[0] != null) dialog[0].dismiss(); chapter = c; target = 0; load(); }); Motion.touch(t);
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams(); lp.width = cell; lp.height = cell; lp.setMargins(dp(4), dp(4), dp(4), dp(4)); grid.addView(t, lp);
        }
        ScrollView sv = new ScrollView(this); FrameLayout box = new FrameLayout(this); box.addView(grid, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER_HORIZONTAL)); sv.addView(box);
        dialog[0] = new UiDialog.Builder(this).setTitle(book + " · " + tr("Capítulo")).setView(sv).setNegativeButton("Fechar", null).create(); dialog[0].show();
    }
    void chooseVersion(boolean forSecond) {
        if (sources.isEmpty()) return;
        String[] names = new String[sources.size()]; int at = 0;
        for (int k = 0; k < names.length; k++) { names[k] = sources.get(k).s("title"); if (sources.get(k).id() == (forSecond ? second : source)) at = k; }
        new UiDialog.Builder(this).setTitle(forSecond ? "Segunda versão" : "Versão").setSingleChoiceItems(names, at, (d, i) -> {
            d.dismiss(); long id = sources.get(i).id();
            if (forSecond) { second = id; prefs.edit().putLong("second", id).apply(); }
            else { source = id; getSharedPreferences("seeky", 0).edit().putLong("bible_quick_source", id).apply(); if (second == id) { second = -1; prefs.edit().putLong("second", -1).apply(); } }
            load();
        }).setNegativeButton("Fechar", null).show();
    }
    void menu() {
        UiPanel p = new UiPanel(this, book + " " + chapter, name(source), "book");
        p.action("tune", "Opções", tr("Tamanho, alinhamento, letra, modo noturno e cor da página"), false, this::options);
        p.action("settings", "Configurações", tr("Títulos, palavras de Jesus, números, ecrã e notificações"), false, this::settings);
        boolean split = second > 0 && second != source;
        if (sources.size() > 1) p.action("collection", split ? "Desativar 2 versões" : "Ativar 2 versões", split ? name(second) : tr("O ecrã divide-se e mostra outra versão por baixo"), false, () -> {
            if (split) { second = -1; prefs.edit().putLong("second", -1).apply(); load(); } else chooseVersion(true);
        });
        p.action("search", "Ir para uma passagem", tr("Ex.: Jo 3:16"), false, this::jump);
        p.action("check", "Marcar como lido", book + " " + chapter, false, () -> PlusUi.run(this, () -> { boolean added; try (BibleStudyStore st = new BibleStudyStore(this)) { added = st.read(book, chapter, System.currentTimeMillis()); } PlusUi.post(this, () -> PlusUi.toast(this, added ? book + " " + chapter + " " + tr("marcado como lido hoje.") : tr("Este capítulo já estava marcado hoje."))); }));
        p.action("globe", "Descarregar outra Bíblia", null, false, () -> BibleCatalog.show(this));
        p.show();
    }
    void jump() {
        EditText input = PlusUi.input(this, "Ex.: Jo 3:16 ou Salmos 23", "", 80);
        new UiDialog.Builder(this).setTitle("Ir para uma passagem").setView(input).setPositiveButton("Abrir", (d, w) -> {
            BibleReferences.Reference r = BibleReferences.lookup(input.getText().toString());
            if (r == null) { PlusUi.toast(this, "Indique o livro, o capítulo e, se quiser, o versículo."); return; }
            book = r.book; chapter = r.ranges.isEmpty() ? r.chapter : r.ranges.get(0)[0]; target = r.explicit && !r.ranges.isEmpty() ? r.ranges.get(0)[1] : 0; targetTo = target; load();
        }).setNegativeButton("Cancelar", null).show();
    }

    // ---- Opções
    void options() {
        Screens s = new Screens(this); LinearLayout form = s.column(); form.setPadding(dp(2), 0, dp(2), dp(4));
        TextView sizeLabel = s.text(tr("Tamanho da letra") + ": " + Math.round(size()), 14, colors.ink, true); form.addView(sizeLabel);
        SeekBar bar = new SeekBar(this); bar.setMax(22); bar.setProgress(Math.round(size()) - 12);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar b, int v, boolean user) { if (!user) return; prefs.edit().putFloat("size", 12 + v).apply(); sizeLabel.setText(tr("Tamanho da letra") + ": " + (12 + v)); paint(root()); }
            public void onStartTrackingTouch(SeekBar b) {} public void onStopTrackingTouch(SeekBar b) {}
        });
        form.addView(bar, s.gap(4));
        form.addView(s.text("Alinhamento do texto", 14, colors.ink, true), s.gap(12));
        LinearLayout aligns = s.row(); int align = prefs.getInt("align", 0);
        for (int k = 0; k < ALIGNS.length; k++) { final int n = k; s.addChip(aligns, s.chip(null, ALIGN_NAMES[k], k == align, () -> { prefs.edit().putInt("align", n).apply(); restyle(); options(); })); }
        form.addView(s.scroller(aligns), s.gap(6));
        form.addView(s.text("Tipo de letra", 14, colors.ink, true), s.gap(12));
        LinearLayout fonts = s.row(); String font = prefs.getString("font", "Serifa");
        for (String f : FONTS) s.addChip(fonts, s.chip(null, f, f.equals(font), () -> { prefs.edit().putString("font", f).apply(); restyle(); options(); }));
        form.addView(s.scroller(fonts), s.gap(6));
        form.addView(toggle("Versículo por versículo", "Cada versículo na sua linha; desligado, o capítulo lê-se em parágrafos (layout clássico)", "verse_by_verse", true), s.gap(12));
        form.addView(toggle("Modo noturno", "Fundo escuro e letra clara para ler à noite", "night", false), s.gap(6));
        form.addView(s.text("Cor da página", 14, colors.ink, true), s.gap(12));
        LinearLayout papers = s.row(); int chosen = prefs.getInt("paper", 0);
        for (int k = 0; k < PAPERS.length; k++) {
            final int n = k; View dot = new View(this); GradientDrawable g = new GradientDrawable(); g.setShape(GradientDrawable.OVAL); g.setColor(PAPERS[k]); g.setStroke(dp(k == chosen && !night() ? 3 : 1), k == chosen && !night() ? colors.accent : colors.line); dot.setBackground(g);
            dot.setContentDescription(tr(PAPER_NAMES[k])); dot.setOnClickListener(v -> { prefs.edit().putInt("paper", n).putBoolean("night", false).apply(); restyle(); options(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(40), dp(40)); lp.rightMargin = dp(10); papers.addView(dot, lp);
        }
        form.addView(s.scroller(papers), s.gap(8));
        ScrollView sv = new ScrollView(this); sv.addView(form);
        UiDialog.dismissAll(this);
        new UiDialog.Builder(this).setTitle("Opções").setView(sv).setPositiveButton("Fechar", null).show();
    }
    View toggle(String title, String detail, String key, boolean def) {
        Switch sw = new Switch(this); sw.setText(tr(title)); sw.setTextColor(colors.ink); sw.setTextSize(15); sw.setChecked(prefs.getBoolean(key, def));
        sw.setOnCheckedChangeListener((b, on) -> { prefs.edit().putBoolean(key, on).apply(); if (key.startsWith("notify_")) { if (on) Notify.ask(this); BibleDaily.schedule(this); } else if (key.equals("screen_on") || key.equals("full_screen")) window(); else restyle(); });
        LinearLayout box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.addView(sw);
        TextView d = new TextView(this); d.setText(tr(detail)); d.setTextSize(12.5f); d.setTextColor(colors.muted); box.addView(d); return box;
    }
    View root() { return ((FrameLayout) findViewById(android.R.id.content)).getChildAt(0); }
    void restyle() { paint(root()); load(); }

    // ---- 5.65 · Configurações (as in the model): reading and notifications
    void settings() {
        Screens s = new Screens(this); LinearLayout form = s.column(); form.setPadding(dp(2), 0, dp(2), dp(4));
        form.addView(s.section("Leitura"));
        form.addView(toggle("Remover espaço inicial", "Tira o espaço entre o número e o começo de cada versículo", "no_space", false), s.gap(4));
        form.addView(toggle("Número do versículo sobrescrito", "Ligado: número pequeno, por cima (padrão). Desligado: do tamanho do texto", "superscript", true), s.gap(10));
        form.addView(toggle("Remover títulos", "Esconde os títulos de secção da Bíblia", "no_titles", false), s.gap(10));
        boolean hasRed = BibleTitles.hasRed(this, source);
        form.addView(toggle("Palavras de Jesus", hasRed ? "Mostra em cor as palavras de Jesus" : "Mostra em cor as palavras de Jesus quando a tradução as marca (Bíblias MyBible com <J>; importe-a outra vez se já a tinha)", "jesus", true), s.gap(10));
        form.addView(s.text("Cor das palavras de Jesus", 14, colors.ink, true), s.gap(10));
        LinearLayout dots = s.row(); int chosen = prefs.getInt("jesus_color", 0);
        for (int k = 0; k < JESUS.length; k++) {
            final int n = k; LinearLayout cell = s.column(); cell.setGravity(Gravity.CENTER_HORIZONTAL);
            View dot = new View(this); GradientDrawable g = new GradientDrawable(); g.setShape(GradientDrawable.OVAL); g.setColor(JESUS[k]); g.setStroke(dp(k == chosen ? 3 : 1), k == chosen ? colors.ink : colors.line); dot.setBackground(g);
            dot.setContentDescription(tr(JESUS_NAMES[k])); cell.addView(dot, new LinearLayout.LayoutParams(dp(40), dp(40)));
            TextView label = s.text(JESUS_NAMES[k], 11, colors.muted, false); label.setGravity(Gravity.CENTER); cell.addView(label);
            cell.setOnClickListener(v -> { prefs.edit().putInt("jesus_color", n).apply(); load(); settings(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(78), -2); lp.rightMargin = dp(4); dots.addView(cell, lp);
        }
        form.addView(s.scroller(dots), s.gap(6));
        form.addView(toggle("Ícone de notas nos versículos", "Mostra 💬 ao lado dos versículos com comentário (MyBible); toque para o ler. Desligue para um texto mais limpo", "note_icons", true), s.gap(12));
        form.addView(toggle("Ocultar menus ao rolar", "Esconde a barra de cima e os botões ‹ › enquanto lê", "hide_menus", true), s.gap(10));
        form.addView(toggle("Tela ligada", "Mantém o ecrã ligado enquanto lê a Bíblia", "screen_on", false), s.gap(10));
        form.addView(toggle("Tela cheia", "A Bíblia ocupa o ecrã todo (puxe do topo para ver as barras)", "full_screen", false), s.gap(10));
        form.addView(s.section("Notificações"));
        form.addView(toggle("Versículo do dia", "Um versículo por dia, por notificação", "notify_verse", true), s.gap(4));
        int hour = BibleDaily.hour(this);
        TextView when = s.text(tr("Hora do versículo do dia") + ": " + String.format(Locale.ROOT, "%02dh00", hour), 14, colors.accent, true); when.setPadding(0, dp(10), 0, dp(4));
        when.setOnClickListener(v -> new android.app.TimePickerDialog(this, (tp, h, m) -> { prefs.edit().putInt("verse_hour", h).apply(); BibleDaily.schedule(this); settings(); }, hour, 0, true).show());
        form.addView(when);
        form.addView(toggle("Planos de leitura", "Lembrete às 20h00 com os capítulos de hoje do seu plano (Estudo bíblico)", "notify_plan", false), s.gap(10));
        form.addView(toggle("Passagem do domingo", "Um texto bíblico todo domingo de manhã", "notify_sunday", false), s.gap(10));
        ScrollView sv = new ScrollView(this); sv.addView(form);
        UiDialog.dismissAll(this);
        new UiDialog.Builder(this).setTitle("Configurações").setView(sv).setPositiveButton("Fechar", null).show();
    }

    // ---- verses
    JSONObject marks() { try { return new JSONObject(prefs.getString("marks", "{}")); } catch (Exception e) { return new JSONObject(); } }
    String key(int verse) { return book + ":" + chapter + ":" + verse; }
    void verseMenu(int verse, String text, boolean main) {
        String title = book + " " + chapter + ":" + verse, version = name(main ? source : second);
        Screens s = new Screens(this); LinearLayout form = s.column();
        TextView quote = s.text(text, 15, colors.ink, false); quote.setTypeface(Typeface.create(Typeface.SERIF, Typeface.ITALIC)); form.addView(quote);
        form.addView(s.text("Destacar", 14, colors.ink, true), s.gap(14));
        LinearLayout dots = s.row(); final UiDialog[] dialog = new UiDialog[1]; int now = marks().optInt(key(verse), 0);
        for (int k = 0; k <= MARKS.length; k++) {
            final int color = k < MARKS.length ? MARKS[k] : 0; View dot = new View(this); GradientDrawable g = new GradientDrawable(); g.setShape(GradientDrawable.OVAL); g.setColor(color == 0 ? colors.surface : color); g.setStroke(dp(color == now ? 3 : 1), color == now ? colors.accent : colors.line); dot.setBackground(g);
            dot.setContentDescription(tr(k < MARKS.length ? MARK_NAMES[k] : "Sem destaque"));
            if (color == 0) { FrameLayout f = new FrameLayout(this); f.setBackground(g); f.addView(new Icons(this, "close", colors.muted), new FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)); dot = f; dot.setContentDescription(tr("Sem destaque")); }
            dot.setOnClickListener(v -> { mark(verse, color); if (dialog[0] != null) dialog[0].dismiss(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(40), dp(40)); lp.rightMargin = dp(10); dots.addView(dot, lp);
        }
        form.addView(s.scroller(dots), s.gap(6));
        LinearLayout acts = s.row();
        s.addChip(acts, s.chip("copy", "Copiar", false, () -> { ((android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText(title, title + " — " + text)); PlusUi.toast(this, "Versículo copiado."); if (dialog[0] != null) dialog[0].dismiss(); }));
        s.addChip(acts, s.chip("share", "Partilhar", false, () -> { ShareTools.text(this, "«" + text + "» " + title + (version.isEmpty() ? "" : " (" + shortName(version) + ")")); if (dialog[0] != null) dialog[0].dismiss(); }));
        s.addChip(acts, s.chip("note", "Anotar", false, () -> { if (dialog[0] != null) dialog[0].dismiss(); NotepadActivity.withPassage(this, title, text, version); }));
        s.addChip(acts, s.chip("speaker", "Ouvir daqui", false, () -> { if (dialog[0] != null) dialog[0].dismiss(); speakFrom(verse); }));
        form.addView(s.scroller(acts), s.gap(14));
        dialog[0] = new UiDialog.Builder(this).setTitle(title).setView(form).setNegativeButton("Fechar", null).create(); dialog[0].show();
    }
    void mark(int verse, int color) {
        JSONObject m = marks(); try { if (color == 0) m.remove(key(verse)); else m.put(key(verse), color); } catch (Exception ignored) {}
        prefs.edit().putString("marks", m.toString()).apply(); int keep = firstScroll.getScrollY(); load(); firstScroll.postDelayed(() -> firstScroll.scrollTo(0, keep), 120);
    }

    // ---- Ouvir: verse after verse, the verse being read is marked
    void listen() { if (voice != null) { quiet(); return; } speakFrom(words.isEmpty() ? 0 : words.keySet().iterator().next()); }
    void speakFrom(int first) {
        quiet(); if (words.isEmpty()) return;
        final List<Integer> order = new ArrayList<>(); for (int v : words.keySet()) if (v >= first) order.add(v);
        if (order.isEmpty()) return;
        PlusUi.toast(this, tr("A ler") + " " + book + " " + chapter);
        voice = SpeechEngines.create(this, status -> {
            TextToSpeech engine = voice; if (engine == null) return;
            if (status != TextToSpeech.SUCCESS) { PlusUi.post(this, () -> { PlusUi.toast(this, "A voz do sistema não está disponível."); quiet(); }); return; }
            engine.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                public void onStart(String id) { int v = Integer.parseInt(id.substring(1)); PlusUi.post(BibleReaderActivity.this, () -> follow(v)); }
                public void onDone(String id) { if (id.equals("v" + order.get(order.size() - 1))) PlusUi.post(BibleReaderActivity.this, () -> { quiet(); if (prefs.getBoolean("continue", true) && chapter < lastChapter) { chapter++; load(); firstText.postDelayed(BibleReaderActivity.this::listen, 900); } }); }
                public void onError(String id) { PlusUi.post(BibleReaderActivity.this, BibleReaderActivity.this::quiet); }
            });
            for (int v : order) { String spoken = SpeechText.forVoice(words.get(v), AppLanguage.english(this) ? "en" : "pt").text; engine.speak(spoken.isEmpty() ? words.get(v) : spoken, TextToSpeech.QUEUE_ADD, null, "v" + v); }
        }, null);
    }
    Object reading;
    void follow(int verse) {
        if (voice == null) return; speaking = verse; Spannable s = (Spannable) firstText.getText(); if (reading != null) s.removeSpan(reading);
        int[] at = places.get(verse); if (at == null) return; reading = new BackgroundColorSpan((accent() & 0xffffff) | 0x29000000); s.setSpan(reading, at[0], at[1], 0);
        android.text.Layout l = firstText.getLayout(); if (l != null) { int y = l.getLineTop(l.getLineForOffset(at[0])); if (y < firstScroll.getScrollY() || y > firstScroll.getScrollY() + firstScroll.getHeight() - dp(140)) firstScroll.smoothScrollTo(0, Math.max(0, y - dp(80))); }
    }
    void quiet() {
        TextToSpeech engine = voice; voice = null; speaking = -1;
        if (engine != null) { try { engine.stop(); engine.shutdown(); } catch (RuntimeException ignored) {} }
        if (reading != null && firstText != null && firstText.getText() instanceof Spannable) ((Spannable) firstText.getText()).removeSpan(reading); reading = null;
    }

    void empty() {
        pages.removeAllViews(); before.setVisibility(View.INVISIBLE); after.setVisibility(View.INVISIBLE);
        bookChip.setText(tr("Bíblia")); chapterChip.setText("–"); versionChip.setText(tr("Sem Bíblia"));
        Screens s = new Screens(this); LinearLayout box = s.column(); box.setPadding(dp(24), dp(40), dp(24), dp(24)); box.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView t = s.text("Ainda não há uma Bíblia no Seeky", 19, ink(), true); t.setGravity(Gravity.CENTER); box.addView(t);
        TextView d = s.text("Descarregue uma das mais de 1500 versões (eBible.org) ou importe um ficheiro MyBible, USX, ZIP, TXT, EPUB ou PDF.", 14, soft(), false); d.setGravity(Gravity.CENTER); box.addView(d, s.gap(8));
        LinearLayout acts = s.row(); s.addChip(acts, s.chip("globe", "Descarregar uma Bíblia", true, () -> BibleCatalog.show(this))); s.addChip(acts, s.chip("add", "Importar", false, () -> ToolsActivity.open(this, "bibles")));
        box.addView(s.scroller(acts), s.gap(16)); pages.addView(box, new LinearLayout.LayoutParams(-1, -2));
    }
    @Override protected void onResume() { super.onResume(); if (sources.isEmpty() && serial > 0) load(); }
}
