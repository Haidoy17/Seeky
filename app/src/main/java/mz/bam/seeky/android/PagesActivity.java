package mz.bam.seeky.android;

import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.ColorDrawable;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.*;
import android.provider.DocumentsContract;
import android.text.InputType;
import android.util.LruCache;
import android.view.*;
import android.widget.*;
import com.tom_roush.pdfbox.io.MemoryUsageSetting;
import com.tom_roush.pdfbox.pdmodel.PDDocument;
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory;
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

/**
 * 5.107 · Organizar as páginas de um PDF: arrastar para mudar a ordem, rodar, substituir por páginas de outro PDF ou por
 * fotografias, inserir, duplicar, apagar, extrair, dividir e numerar. O original nunca é alterado: guarda-se um PDF novo.
 */
public final class PagesActivity extends Activity {
    static final int SOURCES = 7301, SAVE = 7302, TREE = 7303;
    static final PageWriter.Pictures PICTURES = (doc, f) -> { Bitmap b = PdfTools.decode(f, 2400); if (b == null) throw new IOException("Não foi possível ler uma das fotografias."); PDImageXObject x = JPEGFactory.createFromImage(doc, b, .88f); b.recycle(); return x; };

    static void open(Activity a, Uri uri, String name) {
        Intent i = new Intent(a, PagesActivity.class).setDataAndType(uri, "application/pdf").putExtra("name", name); if ("content".equals(uri.getScheme())) i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try { a.startActivity(i); } catch (Exception e) { AppDiagnostics.record(a, "pages-open", e); PlusUi.toast(a, "Não foi possível abrir este PDF."); }
    }

    final Handler main = new Handler(Looper.getMainLooper()); final ExecutorService work = Executors.newSingleThreadExecutor(), draw = Executors.newSingleThreadExecutor(); final String hold = "pages-" + UUID.randomUUID();
    final List<PageWriter.Source> sources = new CopyOnWriteArrayList<>(); Screens s; AppPalette p; File dir; String name = "Documento"; PageDeck deck; String saved = ""; boolean numbers;
    /** Choosing pages of another PDF, over the same grid. */
    PageDeck other; boolean replacing; int place;
    File pending; List<File> parts; List<String> partNames; String pendingMark; volatile boolean dead, stop;
    FrameLayout root; GridView grid; Cells cells; TextView info; LinearLayout bar; View undo, redo, save; TextView use; final List<View> needs = new ArrayList<>(); int drop = -1, edge; boolean dragging;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state); s = new Screens(this); p = s.p; root = new FrameLayout(this); root.setBackground(GlassBackdrop.of(this)); setContentView(root); SystemBars.paint(this, p.bg, p.bg); PdfTools.init(this);
        if (state != null && restore(state)) { build(); return; }
        String given = getIntent().getStringExtra("name"); if (given != null && !given.trim().isEmpty()) name = given; name = name.replaceFirst("(?i)\\.pdf$", ""); Uri uri = getIntent().getData(); if (uri == null) { finish(); return; }
        File base = new File(getCacheDir(), "pages"); clean(base); dir = new File(base, UUID.randomUUID().toString()); waiting("A abrir as páginas…");
        work.execute(() -> { try { if (!dir.mkdirs()) throw new IOException("Sem espaço temporário."); PageWriter.Source src = take(uri, false); post(() -> { sources.add(src); deck = new PageDeck(0, src.pages); saved = deck.save(); build(); }); } catch (Throwable e) { post(() -> { PlusUi.toast(this, why(e)); finish(); }); } });
    }
    @Override protected void onStart() { super.onStart(); QuickSearchService.holdOverlay(hold, true); UiPanel.visibility(this, true); }
    @Override protected void onStop() { QuickSearchService.holdOverlay(hold, false); UiPanel.visibility(this, false); super.onStop(); }
    @Override protected void onDestroy() { dead = true; stop = true; QuickSearchService.holdOverlay(hold, false); UiPanel.dismissAll(this); main.removeCallbacksAndMessages(null); boolean over = isFinishing(); try { draw.execute(thumbs::close); if (over && dir != null) { File gone = dir; work.execute(() -> erase(gone)); } } catch (RejectedExecutionException ignored) {} draw.shutdown(); work.shutdown(); super.onDestroy(); }
    /** Copies left by an earlier visit that Android ended. Those of the last day may still be on another screen. */
    static void clean(File base) { File[] old = base.listFiles(); if (old != null) for (File f : old) if (System.currentTimeMillis() - f.lastModified() > 86400000L) erase(f); }
    static void erase(File d) { File[] l = d.listFiles(); if (l != null) for (File f : l) f.delete(); d.delete(); }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out); if (deck == null) return; out.putString("deck", deck.save()); out.putString("saved", saved); out.putString("dir", dir.getPath()); out.putString("name", name); out.putBoolean("numbers", numbers); if (pending != null) { out.putString("pending", pending.getPath()); out.putString("mark", pendingMark); }
        ArrayList<String> l = new ArrayList<>(); for (PageWriter.Source x : sources) l.add(x.file.getName() + "\n" + x.picture + "\n" + x.pages + "\n" + x.name.replace('\n', ' ')); out.putStringArrayList("sources", l);
    }
    boolean restore(Bundle b) {
        String d = b.getString("deck"), at = b.getString("dir"); ArrayList<String> l = b.getStringArrayList("sources"); if (d == null || at == null || l == null) return false; dir = new File(at);
        for (String x : l) { String[] v = x.split("\n", 4); File f = new File(dir, v[0]); if (!f.isFile()) { sources.clear(); return false; } sources.add(new PageWriter.Source(f, Boolean.parseBoolean(v[1]), v[3], Integer.parseInt(v[2]))); }
        deck = PageDeck.load(d); if (deck == null || deck.size() == 0) { sources.clear(); return false; } saved = b.getString("saved", ""); name = b.getString("name", name); numbers = b.getBoolean("numbers"); String w = b.getString("pending"); if (w != null) { pending = new File(w); pendingMark = b.getString("mark"); } return true;
    }
    boolean dirty() { return deck != null && !deck.save().equals(saved); }
    void post(Runnable r) { main.post(() -> { if (!dead && !isFinishing()) r.run(); }); }
    static String why(Throwable e) { return e instanceof OutOfMemoryError ? "O ficheiro é demasiado grande para esta operação." : e instanceof SecurityException ? "Sem acesso a este ficheiro." : e instanceof Exception ? PdfTools.message((Exception) e) : "A operação falhou."; }

    /** A private copy: the original stays as it is, even if it goes away meanwhile. */
    PageWriter.Source take(Uri uri, boolean guess) throws Exception {
        long room = Math.max(0, getCacheDir().getUsableSpace() - (64L << 20)), limit = Math.min(MAX_SOURCE, room);
        try (android.database.Cursor c = getContentResolver().query(uri, new String[]{android.provider.OpenableColumns.SIZE}, null, null, null)) { if (c != null && c.moveToFirst() && !c.isNull(0) && c.getLong(0) > limit) throw new IOException(c.getLong(0) > MAX_SOURCE ? TOO_BIG : NO_ROOM); } catch (RuntimeException unknown) { /* the size is counted while it is copied */ }
        String type = getContentResolver().getType(uri), shown = PdfTools.baseName(this, uri); boolean picture = guess && type != null && type.startsWith("image/"); File f = new File(dir, UUID.randomUUID() + (picture ? ".img" : ".pdf"));
        try {
            try (InputStream in = getContentResolver().openInputStream(uri); OutputStream out = new FileOutputStream(f)) { if (in == null) throw new IOException("Sem acesso a um dos ficheiros."); copy(in, out, limit, limit == room ? NO_ROOM : TOO_BIG); }
            if (picture) { BitmapFactory.Options o = new BitmapFactory.Options(); o.inJustDecodeBounds = true; BitmapFactory.decodeFile(f.getPath(), o); if (o.outWidth <= 0) throw new IOException("Não foi possível ler uma das fotografias."); if ((long) o.outWidth * o.outHeight > 200_000_000L) throw new IOException("Uma das fotografias é demasiado grande."); return new PageWriter.Source(f, true, shown, 1); }
            try (PDDocument d = PDDocument.load(f, MemoryUsageSetting.setupMixed(16L << 20))) { if (d.getNumberOfPages() == 0) throw new IOException("Este PDF não tem páginas."); if (d.getNumberOfPages() > PageDeck.MAX) throw new IOException("Este PDF tem mais de 5000 páginas. Divida-o primeiro."); return new PageWriter.Source(f, false, shown, d.getNumberOfPages()); }
        } catch (Exception | Error e) { f.delete(); throw e; }
    }
    static final long MAX_SOURCE = 1L << 30; static final String TOO_BIG = "Este ficheiro tem mais de 1 GB.", NO_ROOM = "Não há espaço livre no telemóvel para este ficheiro.";
    /** Stops with Cancelar or when the window closes, and never fills the phone, even when the size is not announced. */
    void copy(InputStream in, OutputStream out, long limit, String why) throws IOException { byte[] b = new byte[65536]; long total = 0; for (int n; (n = in.read(b)) != -1; ) { if (stop || dead) throw new PageWriter.Stopped(); total += n; if (total > limit) throw new IOException(why); out.write(b, 0, n); } }
    static List<PageDeck.Page> pages(int source, int n) { List<PageDeck.Page> l = new ArrayList<>(); for (int i = 0; i < n; i++) l.add(new PageDeck.Page(source, i, 0)); return l; }

    // ---- miniaturas ----
    final Thumbs thumbs = new Thumbs();
    final class Thumbs {
        final LruCache<Long, Bitmap> done = new LruCache<Long, Bitmap>((int) Math.min(48 << 20, Runtime.getRuntime().maxMemory() / 6)) { @Override protected int sizeOf(Long k, Bitmap b) { return b.getByteCount(); } };
        final Map<Integer, Object[]> open = new HashMap<>(); final Set<Long> asked = new HashSet<>(), broken = new HashSet<>(); final ArrayDeque<PageDeck.Page> wanted = new ArrayDeque<>();
        long key(PageDeck.Page q) { return ((long) q.source << 32) | q.page; }
        Bitmap get(PageDeck.Page q) {
            Bitmap b = done.get(key(q)); if (b != null || broken.contains(key(q)) || !asked.add(key(q))) return b; synchronized (wanted) { wanted.push(q); }
            draw.execute(() -> { PageDeck.Page w; synchronized (wanted) { w = wanted.poll(); } if (w == null || dead) return; Bitmap got = null; try { got = render(w, s.dp(150), true); } catch (Throwable e) { if (e instanceof Exception) AppDiagnostics.record(PagesActivity.this, "pages-thumb", (Exception) e); } Bitmap img = got; post(() -> { asked.remove(key(w)); if (img != null) done.put(key(w), img); else broken.add(key(w)); fresh(w); }); });
            return null;
        }
        Bitmap render(PageDeck.Page q, int side, boolean small) throws IOException {
            PageWriter.Source src = sources.get(q.source); if (src.picture) { Bitmap b = PdfTools.decode(src.file, side); if (b == null) throw new IOException("imagem"); return b; }
            Object[] o = open.get(q.source); if (o == null) { if (open.size() >= 6) close(); ParcelFileDescriptor fd = ParcelFileDescriptor.open(src.file, ParcelFileDescriptor.MODE_READ_ONLY); try { o = new Object[]{new PdfRenderer(fd), fd}; } catch (IOException | RuntimeException e) { fd.close(); throw e; } open.put(q.source, o); }
            try (PdfRenderer.Page page = ((PdfRenderer) o[0]).openPage(q.page)) {
                float k = side / (float) Math.max(1, Math.max(page.getWidth(), page.getHeight())); Bitmap b = Bitmap.createBitmap(Math.max(1, Math.round(page.getWidth() * k)), Math.max(1, Math.round(page.getHeight() * k)), Bitmap.Config.ARGB_8888); b.eraseColor(Color.WHITE); page.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY); if (!small) return b; Bitmap light = b.copy(Bitmap.Config.RGB_565, false); if (light == null) return b; b.recycle(); return light;
            }
        }
        void close() { for (Object[] o : open.values()) { try { ((PdfRenderer) o[0]).close(); } catch (Exception ignored) {} try { ((ParcelFileDescriptor) o[1]).close(); } catch (Exception ignored) {} } open.clear(); }
    }
    void fresh(PageDeck.Page q) { if (grid == null) return; PageDeck d = showing(); int from = grid.getFirstVisiblePosition(); for (int i = 0; i < grid.getChildCount(); i++) if (from + i < d.size() && d.get(from + i).source == q.source && d.get(from + i).page == q.page) grid.getChildAt(i).invalidate(); }
    PageDeck showing() { return other != null ? other : deck; }

    // ---- a grelha ----
    final class Cells extends BaseAdapter {
        @Override public int getCount() { return showing().size(); }
        @Override public Object getItem(int i) { return showing().get(i); }
        @Override public long getItemId(int i) { return i; }
        @Override public View getView(int i, View old, ViewGroup parent) { Cell c = old instanceof Cell ? (Cell) old : new Cell(); c.at = i; c.setLayoutParams(new AbsListView.LayoutParams(-1, s.dp(174))); c.setContentDescription(describe(i)); c.invalidate(); return c; }
    }
    String describe(int i) { PageDeck.Page q = showing().get(i); return AppLanguage.text(this, "Página") + " " + (i + 1) + (q.blank() ? ", " + AppLanguage.text(this, "em branco") : "") + (showing().chosen(i) ? ", " + AppLanguage.text(this, "seleccionada") : ""); }
    /** One page: drawn by hand, so a long document scrolls lightly. */
    final class Cell extends View {
        int at; final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG); final RectF r = new RectF();
        Cell() { super(PagesActivity.this); }
        @Override public void onInitializeAccessibilityNodeInfo(android.view.accessibility.AccessibilityNodeInfo n) { super.onInitializeAccessibilityNodeInfo(n); n.setSelected(at < showing().size() && showing().chosen(at)); }
        @Override protected void onDraw(Canvas c) {
            PageDeck d = showing(); if (at >= d.size()) return; PageDeck.Page q = d.get(at); boolean on = d.chosen(at); float w = getWidth(), pad = s.dp(5), foot = s.dp(26), h = getHeight() - foot;
            r.set(s.dp(2), s.dp(2), w - s.dp(2), getHeight() - s.dp(2)); if (on) { paint.setStyle(Paint.Style.FILL); paint.setColor((p.accent & 0xffffff) | (p.light ? 0x1f000000 : 0x33000000)); c.drawRoundRect(r, s.dp(16), s.dp(16), paint); paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(s.dp(2)); paint.setColor(p.accent); c.drawRoundRect(r, s.dp(16), s.dp(16), paint); paint.setStyle(Paint.Style.FILL); }
            Bitmap b = q.blank() ? null : thumbs.get(q); boolean lying = q.turn % 180 != 0; float iw = b == null ? 210 : b.getWidth(), ih = b == null ? 297 : b.getHeight(), bw = lying ? ih : iw, bh = lying ? iw : ih, k = Math.min((w - 4 * pad) / bw, (h - 3 * pad) / bh), cx = w / 2, cy = h / 2 + pad / 2;
            r.set(cx - bw * k / 2, cy - bh * k / 2, cx + bw * k / 2, cy + bh * k / 2); paint.setColor(0x22000000); c.drawRoundRect(r.left - 1, r.top, r.right + 1, r.bottom + s.dp(2), s.dp(3), s.dp(3), paint); paint.setColor(Color.WHITE); c.drawRect(r, paint);
            if (b != null) { c.save(); c.translate(cx, cy); c.rotate(q.turn); RectF to = new RectF(-iw * k / 2, -ih * k / 2, iw * k / 2, ih * k / 2); c.drawBitmap(b, null, to, paint); c.restore(); }
            else { paint.setColor(0xff77736b); paint.setTextSize(s.dp(11)); paint.setTextAlign(Paint.Align.CENTER); c.drawText(q.blank() ? AppLanguage.text(PagesActivity.this, "Em branco") : "…", cx, cy + s.dp(4), paint); }
            String n = String.valueOf(at + 1); paint.setTextSize(s.dp(12)); paint.setTypeface(ThemeStyle.BOLD); float tw = paint.measureText(n), half = Math.max(s.dp(13), tw / 2 + s.dp(8)), y = getHeight() - s.dp(17); r.set(cx - half, y - s.dp(10), cx + half, y + s.dp(10)); paint.setColor(on ? p.accent : (p.ink & 0xffffff) | 0x14000000); c.drawRoundRect(r, s.dp(10), s.dp(10), paint); paint.setColor(on ? p.onAccent : p.ink); paint.setTextAlign(Paint.Align.CENTER); c.drawText(n, cx, y + s.dp(4), paint); paint.setTypeface(Typeface.DEFAULT);
            if (dragging && (drop == at || drop == d.size() && at == d.size() - 1)) { float x = drop == at ? s.dp(2) : w - s.dp(2); paint.setColor(p.accent); c.drawRoundRect(x - s.dp(2), s.dp(6), x + s.dp(2), getHeight() - s.dp(6), s.dp(2), s.dp(2), paint); }
        }
    }

    // ---- o ecrã ----
    void waiting(String text) { root.removeAllViews(); LinearLayout l = s.column(); l.setGravity(Gravity.CENTER); ProgressBar b = new ProgressBar(this); b.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(p.accent)); l.addView(b, new LinearLayout.LayoutParams(s.dp(44), s.dp(44))); TextView t = s.text(text, 15, p.muted, false); t.setPadding(0, s.dp(14), 0, 0); l.addView(t, new LinearLayout.LayoutParams(-2, -2)); root.addView(l, new FrameLayout.LayoutParams(-1, -1)); grid = null; }
    View round(String icon, String label, Runnable run) { FrameLayout b = new FrameLayout(this); b.setBackground(new GlassDrawable(this, false, false, -1)); b.addView(new Icons(this, icon, p.ink), new FrameLayout.LayoutParams(s.dp(21), s.dp(21), Gravity.CENTER)); b.setContentDescription(AppLanguage.text(this, label)); b.setOnClickListener(v -> run.run()); Motion.touch(b); return b; }
    void build() {
        if (deck == null) return; root.removeAllViews(); needs.clear(); undo = redo = save = null; use = null; boolean picking = other != null; LinearLayout page = s.column(); page.setPadding(0, s.dp(8), 0, 0);
        LinearLayout top = s.row(); top.setPadding(s.dp(14), s.dp(2), s.dp(14), s.dp(8)); top.addView(round("back", "Voltar", this::onBackPressed), new LinearLayout.LayoutParams(s.dp(44), s.dp(44))); LinearLayout titles = s.column(); titles.setPadding(s.dp(10), 0, s.dp(4), 0); TextView t = s.text(picking ? replacing ? "Páginas que entram" : "Páginas a inserir" : "Organizar páginas", 17.5f, p.ink, true); ThemeStyle.title(t, 17.5f); t.setSingleLine(true); t.setEllipsize(android.text.TextUtils.TruncateAt.END); titles.addView(t); info = s.text("", 12.5f, p.muted, false); info.setSingleLine(true); info.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE); titles.addView(info); top.addView(titles, new LinearLayout.LayoutParams(0, -2, 1));
        if (!picking) { undo = round("undo", "Anular", () -> { deck.undo(); again(); }); redo = round("redo", "Refazer", () -> { deck.redo(); again(); }); for (View v : new View[]{undo, redo}) { LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(s.dp(40), s.dp(40)); lp.leftMargin = s.dp(5); top.addView(v, lp); } }
        page.addView(top);
        grid = new GridView(this); grid.setNumColumns(columns()); grid.setSelector(new ColorDrawable(0)); grid.setClipToPadding(false); grid.setPadding(s.dp(10), s.dp(4), s.dp(10), s.dp(120)); grid.setVerticalSpacing(s.dp(4)); grid.setHorizontalSpacing(s.dp(4)); grid.setOverScrollMode(View.OVER_SCROLL_NEVER); grid.setVerticalScrollBarEnabled(false); grid.setFastScrollEnabled(showing().size() > 60); grid.setAdapter(cells = new Cells());
        grid.setOnItemClickListener((a, v, i, id) -> { showing().toggle(i); v.setContentDescription(describe(i)); v.invalidate(); paint(); }); if (!picking) { grid.setOnItemLongClickListener((a, v, i, id) -> drag(v, i)); grid.setOnDragListener(this::dragged); }
        page.addView(grid, new LinearLayout.LayoutParams(-1, 0, 1)); root.addView(page, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout foot = s.column(); foot.setPadding(s.dp(12), 0, s.dp(12), s.dp(12)); bar = s.row(); if (!picking) bar.setBackground(GlassDrawable.sheet(this, 26, false)); if (!picking) bar.setPadding(s.dp(6), s.dp(6), s.dp(6), s.dp(6));
        if (picking) {
            LinearLayout chips = s.chips(); s.addChip(chips, s.chip("check", "Todas", false, () -> { other.every(); again(); })); s.addChip(chips, s.chip(null, "Nenhuma", false, () -> { other.none(); again(); })); s.addChip(chips, s.chip(null, "Intervalo…", false, () -> range(other))); chips.setPadding(s.dp(4), 0, 0, s.dp(8)); foot.addView(s.scroller(chips)); use = s.button("Usar", true, this::used); bar.addView(use, new LinearLayout.LayoutParams(-1, s.dp(50)));
        } else {
            tool("rotate", "Rodar", true, () -> { deck.turn(90); again(); }); tool("swap", "Substituir", true, () -> source(true)); tool("add", "Inserir", false, () -> source(false)); tool("move", "Mover", true, this::move); tool("trash", "Apagar", true, this::delete); tool("more", "Mais", false, this::more);
            save = s.button("Guardar PDF novo", true, this::save); LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, s.dp(48)); lp.bottomMargin = s.dp(8); foot.addView(save, lp);
        }
        foot.addView(bar, new LinearLayout.LayoutParams(-1, -2)); root.addView(foot, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM)); foot.addOnLayoutChangeListener((v, a, b, c, d, e, f, g, h) -> { int room = d - b + s.dp(8); if (grid != null && grid.getPaddingBottom() != room) { GridView now = grid; now.post(() -> now.setPadding(s.dp(10), s.dp(4), s.dp(10), room)); } }); paint();
    }
    int columns() { return Math.max(3, Math.round(getResources().getConfiguration().screenWidthDp / 118f)); }
    @Override public void onConfigurationChanged(android.content.res.Configuration c) { super.onConfigurationChanged(c); if (grid != null) grid.setNumColumns(columns()); }
    void tool(String icon, String label, boolean selection, Runnable run) {
        LinearLayout b = s.column(); b.setGravity(Gravity.CENTER); b.addView(new Icons(this, icon, label.equals("Apagar") ? 0xffb93d56 : p.ink), new LinearLayout.LayoutParams(s.dp(23), s.dp(23))); TextView t = s.text(label, 10.5f, p.ink, false); t.setGravity(Gravity.CENTER); t.setSingleLine(true); t.setPadding(0, s.dp(5), 0, 0); b.addView(t); b.setContentDescription(AppLanguage.text(this, label)); b.setOnClickListener(v -> { if (selection && deck.count() == 0) PlusUi.toast(this, "Toque primeiro nas páginas que quer mudar."); else run.run(); }); Motion.touch(b); if (selection) needs.add(b); bar.addView(b, new LinearLayout.LayoutParams(0, s.dp(54), 1));
    }
    /** After any change of the pages or of the selection. */
    void again() { cells.notifyDataSetChanged(); paint(); }
    void paint() {
        PageDeck d = showing(); int n = d.count(); String about = d.size() + " " + AppLanguage.text(this, d.size() == 1 ? "página" : "páginas") + (n == 0 ? "" : " · " + n + " " + AppLanguage.text(this, n == 1 ? "escolhida" : "escolhidas"));
        info.setText(other != null ? n > 0 ? about : about + " · " + sources.get(sources.size() - 1).name : n > 0 ? about : about + " · " + name); if (use != null) { use.setText(AppLanguage.text(this, "Usar") + (n == 0 ? "" : " " + n + " " + AppLanguage.text(this, n == 1 ? "página" : "páginas"))); use.setEnabled(n > 0); use.setAlpha(n > 0 ? 1 : .45f); }
        for (View v : needs) v.setAlpha(n > 0 ? 1 : .4f); if (undo != null) { undo.setAlpha(d.canUndo() ? 1 : .35f); redo.setAlpha(d.canRedo() ? 1 : .35f); undo.setEnabled(d.canUndo()); redo.setEnabled(d.canRedo()); } if (save != null) { boolean can = dirty() || numbers; save.setVisibility(can ? View.VISIBLE : View.GONE); }
    }

    // ---- arrastar ----
    boolean drag(View v, int i) {
        if (!deck.chosen(i)) { deck.none(); deck.toggle(i); again(); } int n = deck.count(); View.DragShadowBuilder shadow = new View.DragShadowBuilder(v) {
            @Override public void onDrawShadow(Canvas c) { super.onDrawShadow(c); if (n < 2) return; Paint q = new Paint(1); q.setColor(p.accent); float x = v.getWidth() - s.dp(18); c.drawCircle(x, s.dp(18), s.dp(14), q); q.setColor(p.onAccent); q.setTextSize(s.dp(13)); q.setTextAlign(Paint.Align.CENTER); q.setTypeface(ThemeStyle.BOLD); c.drawText(String.valueOf(n), x, s.dp(22.5f), q); }
        };
        return v.startDragAndDrop(ClipData.newPlainText("seeky", ""), shadow, this, 0);
    }
    final Runnable glide = new Runnable() { @Override public void run() { if (edge == 0 || grid == null || !dragging) return; grid.scrollListBy(edge * s.dp(9)); main.postDelayed(this, 16); } };
    boolean dragged(View v, DragEvent e) {
        if (e.getLocalState() != this) return false;
        switch (e.getAction()) {
            case DragEvent.ACTION_DRAG_STARTED: dragging = true; drop = -1; return true;
            case DragEvent.ACTION_DRAG_LOCATION: { int at = target(e.getX(), e.getY()); if (at != drop) { drop = at; for (int i = 0; i < grid.getChildCount(); i++) grid.getChildAt(i).invalidate(); } int room = s.dp(70), way = e.getY() < room ? -1 : e.getY() > grid.getHeight() - grid.getPaddingBottom() - room / 3f ? 1 : 0; if (way != edge) { edge = way; main.removeCallbacks(glide); if (way != 0) main.post(glide); } return true; }
            case DragEvent.ACTION_DRAG_EXITED: edge = 0; return true;
            case DragEvent.ACTION_DROP: edge = 0; if (drop >= 0) deck.moveChosen(target(e.getX(), e.getY())); return true;
            case DragEvent.ACTION_DRAG_ENDED: dragging = false; edge = 0; drop = -1; again(); return true;
            default: return true;
        }
    }
    /** The place under the finger: before the page there, or after it on its right half. */
    int target(float x, float y) { int i = grid.pointToPosition((int) x, (int) y); if (i == AdapterView.INVALID_POSITION) { int last = grid.getChildCount() - 1; if (last < 0) return 0; View end = grid.getChildAt(last); if (y > end.getBottom() || y >= end.getTop() && x > end.getRight()) return grid.getFirstVisiblePosition() + last + 1; return drop < 0 ? 0 : drop; } View c = grid.getChildAt(i - grid.getFirstVisiblePosition()); return x > c.getLeft() + c.getWidth() / 2f ? i + 1 : i; }

    // ---- mudanças ----
    void delete() { int n = deck.count(); if (!deck.delete()) { PlusUi.toast(this, "O documento tem de ficar com pelo menos uma página."); return; } again(); PlusUi.toast(this, n == 1 ? "Página apagada. Pode anular em cima." : "Páginas apagadas. Pode anular em cima."); }
    void source(boolean replace) {
        replacing = replace; place = after(); UiPanel m = new UiPanel(this, replace ? "Substituir páginas" : "Inserir páginas", AppLanguage.text(this, replace ? "O que entra no lugar das escolhidas" : deck.count() > 0 ? "Entram a seguir às escolhidas" : "Entram no fim do documento"), replace ? "swap" : "add");
        m.action("pdf", "Páginas de outro PDF", "Escolhe as páginas a seguir", false, () -> PdfTools.pick(this, SOURCES, "application/pdf", true)); m.action("image", "Fotografias", "Uma página por fotografia", false, () -> PdfTools.pick(this, SOURCES, "image/*", true)); m.action("note", "Página em branco", "Do tamanho da página vizinha", false, () -> put(Collections.singletonList(new PageDeck.Page(-1, 0, 0)))); m.show();
    }
    int after() { int last = -1; for (int i = 0; i < deck.size(); i++) if (deck.chosen(i)) last = i; return last < 0 ? deck.size() : last + 1; }
    void put(List<PageDeck.Page> pages) { int at = Math.min(place, deck.size()); boolean ok = replacing && deck.count() > 0 ? deck.replace(pages) : deck.insert(at, pages); if (!ok) { PlusUi.toast(this, "O documento ficaria com páginas a mais."); return; } again(); if (!replacing) grid.smoothScrollToPosition(at); }
    void bring(List<Uri> uris) {
        UiPanel wait = busy("A ler…"); work.execute(() -> { List<PageWriter.Source> got = new ArrayList<>(); try { for (Uri u : uris) { if (stop) throw new PageWriter.Stopped(); got.add(take(u, true)); } post(() -> { done(wait); int first = sources.size(); sources.addAll(got); List<PageDeck.Page> all = new ArrayList<>(); for (int i = 0; i < got.size(); i++) all.addAll(pages(first + i, got.get(i).pages)); if (got.size() == 1 && all.size() > 1) { other = new PageDeck(); other.insert(0, all); other.none(); build(); } else put(all); }); } catch (Throwable e) { for (PageWriter.Source x : got) x.file.delete(); failed(wait, e); } });
    }
    void used() { List<PageDeck.Page> l = other.selection(); if (l.isEmpty()) return; other = null; build(); put(l); }
    void range(PageDeck d) {
        EditText e = PlusUi.input(this, "Por exemplo 1-3, 7, 10-", d.count() == 0 ? "" : d.label(), 400); e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        new UiDialog.Builder(this).setTitle("Escolher páginas").setMessage(AppLanguage.text(this, "O documento tem") + " " + d.size() + " " + AppLanguage.text(this, "páginas.")).setView(e).setPositiveButton("Escolher", (x, w) -> { if (d.choose(e.getText().toString())) again(); else PlusUi.toast(this, "Intervalo inválido."); }).setNegativeButton("Cancelar", null).show();
    }
    void move() {
        int max = deck.size() - deck.count() + 1; if (max < 2) return; EditText e = PdfTools.number(this, "Posição", "1"); LinearLayout box = PlusUi.column(this); box.addView(e);
        new UiDialog.Builder(this).setTitle("Mover para a posição").setMessage(AppLanguage.text(this, "Também pode manter o dedo numa página e arrastar. Posição de 1 a") + " " + max + ".").setView(box).setPositiveButton("Mover", (x, w) -> { int to = PdfTools.parse(e, 0); if (to < 1 || to > max) { PlusUi.toast(this, "Posição inválida."); return; } int rest = 0, before = 0; while (before < deck.size() && rest < to - 1) if (!deck.chosen(before++)) rest++; deck.moveChosen(before); again(); grid.smoothScrollToPosition(to - 1); }).setNegativeButton("Cancelar", null).show();
    }
    void more() {
        int n = deck.count(); UiPanel m = new UiPanel(this, "Páginas", n == 0 ? null : n + " " + AppLanguage.text(this, n == 1 ? "escolhida" : "escolhidas"), "pages");
        if (n > 0) { if (n == 1) m.action("eye", "Ver a página", "Em grande", false, this::preview); m.action("copy", "Duplicar", null, false, () -> { if (deck.duplicate()) again(); }); m.action("rotate", "Rodar para a esquerda", null, false, () -> { deck.turn(-90); again(); }); m.action("pdf", "Extrair para um PDF novo", "Só as páginas escolhidas", false, this::extract); }
        m.section("Escolher"); if (n < deck.size()) m.action("check", "Todas", null, false, () -> { deck.every(); again(); }); if (n > 0) m.action("close", "Nenhuma", null, false, () -> { deck.none(); again(); }); m.action("edit", "Intervalo…", "Por exemplo 1-3, 7", false, () -> range(deck)); m.action("viewlist", "Páginas ímpares", null, false, () -> { deck.alternate(true); again(); }); m.action("viewlist", "Páginas pares", null, false, () -> { deck.alternate(false); again(); }); if (n > 0) m.action("repeat", "Inverter a escolha", null, false, () -> { deck.invert(); again(); });
        m.section("Documento"); m.action("swap", "Pôr pela ordem contrária", "A última página passa a primeira", false, () -> { deck.reverse(); again(); }); if (deck.size() > 1) m.action("cards", "Dividir em vários PDF", "Um ficheiro por cada grupo de páginas", false, this::split); m.action("type", numbers ? "Não numerar as páginas" : "Numerar as páginas", numbers ? "Os números já não entram no PDF" : "O número entra em baixo, ao centro", false, () -> { numbers = !numbers; paint(); }); m.show();
    }
    void preview() {
        int at = -1; for (int i = 0; i < deck.size(); i++) if (deck.chosen(i)) at = i; if (at < 0) return; PageDeck.Page q = deck.get(at); if (q.blank()) { PlusUi.toast(this, "Esta página está em branco."); return; } int n = at + 1;
        draw.execute(() -> { try { Bitmap b = thumbs.render(q, 1600, false); if (q.turn != 0) { Matrix m = new Matrix(); m.postRotate(q.turn); b = Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true); } Bitmap img = b; post(() -> { ImageView v = new ImageView(this); v.setImageBitmap(img); v.setAdjustViewBounds(true); v.setScaleType(ImageView.ScaleType.FIT_CENTER); UiPanel m = new UiPanel(this, AppLanguage.text(this, "Página") + " " + n, sources.get(q.source).name, "pdf"); LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); m.content.addView(v, lp); m.show(); }); } catch (Throwable e) { post(() -> PlusUi.toast(this, "Não foi possível mostrar esta página.")); } });
    }

    // ---- guardar ----
    TextView progress;
    UiPanel busy(String title) { stop = false; UiPanel m = new UiPanel(this, title, null, "pdf"); ProgressBar b = new ProgressBar(this); b.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(p.accent)); LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(s.dp(40), s.dp(40)); lp.gravity = Gravity.CENTER; m.content.addView(b, lp); progress = s.text("", 14, p.muted, false); progress.setGravity(Gravity.CENTER); progress.setPadding(0, s.dp(10), 0, s.dp(10)); m.content.addView(progress, new LinearLayout.LayoutParams(-1, -2)); m.content.addView(s.button("Cancelar", false, () -> m.dialog.dismiss()), new LinearLayout.LayoutParams(-1, s.dp(48))); m.dialog.setCanceledOnTouchOutside(false); m.dismissed = () -> stop = true; m.show(); return m; }
    void done(UiPanel m) { m.dismissed = null; m.dialog.dismiss(); }
    void failed(UiPanel m, Throwable e) { if (e instanceof Exception && !(e instanceof PageWriter.Stopped)) AppDiagnostics.record(this, "pages", (Exception) e); post(() -> { done(m); PlusUi.toast(this, why(e)); }); }
    boolean step(int i, int n) { post(() -> { if (progress != null) progress.setText(AppLanguage.text(this, "Página") + " " + Math.min(i + 1, n) + " / " + n); }); return !stop; }

    void save() { export(new ArrayList<>(deck.all()), name + " (organizado).pdf", numbers ? 1 : 0, deck.save()); }
    void extract() { export(deck.selection(), name + " (p. " + deck.label().replace(" ", "") + ").pdf", 0, null); }
    /** @param mark what the document is when this file is written, or null when it is only a part of it */
    void export(List<PageDeck.Page> pages, String title, int numbers, String mark) {
        List<PageWriter.Source> from = new ArrayList<>(sources); UiPanel wait = busy("A guardar o PDF…");
        work.execute(() -> { File out = new File(dir, "out-" + UUID.randomUUID() + ".tmp"); try { List<String> notes = PageWriter.write(pages, from, out, numbers, PICTURES, this::step); if (!notes.isEmpty()) post(() -> look(notes));
            if (StorageAccess.all(this)) { File to = keep(out, title); post(() -> { done(wait); if (mark != null) { saved = mark; this.numbers = false; } paint(); finished(to); }); }
            else post(() -> { done(wait); pending = out; pendingMark = mark; try { startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/pdf").putExtra(Intent.EXTRA_TITLE, WifiTransfer.cleanName(title)), SAVE); } catch (Exception e) { pending = null; out.delete(); PlusUi.toast(this, "Não há um selector de ficheiros disponível."); } });
        } catch (Throwable e) { out.delete(); failed(wait, e); } });
    }
    void look(List<String> notes) { List<String> l = new ArrayList<>(); for (String n : notes) l.add(AppLanguage.text(this, n)); new UiDialog.Builder(this).setTitle("Confirme o PDF novo").setMessage(android.text.TextUtils.join("\n\n", l)).setPositiveButton("Fechar", null).show(); }
    File keep(File out, String title) throws IOException {
        File to = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Seeky/PDF"); if (!to.isDirectory() && !to.mkdirs()) throw new IOException("Não foi possível criar Download/Seeky/PDF."); File f = WifiTransfer.unique(to, WifiTransfer.cleanName(title));
        try (InputStream in = new FileInputStream(out); OutputStream o = new FileOutputStream(f)) { PdfTools.copy(in, o); } catch (IOException e) { f.delete(); throw e; } out.delete(); android.media.MediaScannerConnection.scanFile(getApplicationContext(), new String[]{f.getPath()}, new String[]{"application/pdf"}, null); return f;
    }
    void finished(File f) { try { Catalog.Entry e = StorageAccess.entry(f, Environment.getExternalStorageDirectory()); finished(Uri.parse(e.uri), StorageAccess.shareUri(this, e), f.getName(), "Download/Seeky/PDF"); } catch (Exception e) { PlusUi.toast(this, "PDF guardado em Download/Seeky/PDF."); } }
    void finished(Uri open, Uri share, String title, String where) {
        UiPanel m = new UiPanel(this, "PDF guardado", (where == null ? title : where + "/" + title) + (!sources.isEmpty() && PageDeck.leavesOut(deck.all(), sources.get(0).pages) ? "\n" + AppLanguage.text(this, PageDeck.SECRET) : ""), "check"); m.action("book", "Abrir", null, false, () -> { try { startActivity(new Intent(this, ReaderActivity.class).setDataAndType(open, "application/pdf").putExtra("name", title).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)); } catch (Exception e) { PlusUi.toast(this, "Não foi possível abrir este PDF."); } });
        m.action("share", "Partilhar", null, false, () -> { try { Intent i = new Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM, share).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION); i.setClipData(ClipData.newRawUri(title, share)); startActivity(Intent.createChooser(i, AppLanguage.text(this, "Partilhar"))); } catch (Exception e) { PlusUi.toast(this, "Não foi possível partilhar."); } }); m.action("pages", "Continuar a organizar", null, false, () -> {}); m.show();
    }
    void split() {
        EditText e = PdfTools.number(this, "Páginas em cada ficheiro", "10"); LinearLayout box = PlusUi.column(this); box.addView(e);
        new UiDialog.Builder(this).setTitle("Dividir em vários PDF").setMessage(AppLanguage.text(this, "Quantas páginas em cada ficheiro? O documento tem") + " " + deck.size() + " " + AppLanguage.text(this, "páginas.")).setView(box).setPositiveButton("Dividir", (x, w) -> { int each = PdfTools.parse(e, 0); if (each < 1 || each >= deck.size()) PlusUi.toast(this, "Número de páginas inválido."); else if (PageDeck.parts(deck.size(), each).size() > 200) PlusUi.toast(this, "Seriam mais de 200 ficheiros. Escolha mais páginas em cada um."); else split(each); }).setNegativeButton("Cancelar", null).show();
    }
    void split(int each) {
        List<PageDeck.Page> pages = new ArrayList<>(deck.all()); List<PageWriter.Source> from = new ArrayList<>(sources); UiPanel wait = busy("A dividir o PDF…");
        work.execute(() -> { List<File> made = new ArrayList<>(), kept = new ArrayList<>(); List<String> names = new ArrayList<>(); try {
            for (int[] r : PageDeck.parts(pages.size(), each)) { File out = new File(dir, "out-" + UUID.randomUUID() + ".tmp"); made.add(out); names.add(name + " (p. " + (r[0] + 1) + "-" + (r[1] + 1) + ").pdf"); List<String> notes = PageWriter.write(pages.subList(r[0], r[1] + 1), from, out, 0, PICTURES, (i, n) -> step(r[0] + i, pages.size())); if (made.size() == 1 && !notes.isEmpty()) post(() -> look(notes)); }
            if (StorageAccess.all(this)) { for (int i = 0; i < made.size(); i++) kept.add(keep(made.get(i), names.get(i))); post(() -> { done(wait); new UiDialog.Builder(this).setTitle("PDF dividido").setMessage(kept.size() + " " + AppLanguage.text(this, "ficheiros guardados em") + " Download/Seeky/PDF").setPositiveButton("Fechar", null).show(); }); }
            else post(() -> { done(wait); parts = made; partNames = names; try { startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), TREE); } catch (Exception e) { drop(); PlusUi.toast(this, "Não há um selector de ficheiros disponível."); } });
        } catch (Throwable e) { for (File f : made) f.delete(); /* all or none */ for (File f : kept) f.delete(); failed(wait, e); } });
    }
    void drop() { if (parts != null) for (File f : parts) f.delete(); parts = null; partNames = null; }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data); boolean ok = result == RESULT_OK && data != null;
        if (request == SOURCES) { if (!ok || deck == null) return; List<Uri> l = new ArrayList<>(); ClipData c = data.getClipData(); if (c != null) for (int i = 0; i < c.getItemCount(); i++) l.add(c.getItemAt(i).getUri()); else if (data.getData() != null) l.add(data.getData()); if (!l.isEmpty()) bring(l); }
        else if (request == SAVE) {
            File f = pending; String mark = pendingMark; pending = null; pendingMark = null; if (f == null) return; if (!ok || data.getData() == null) { f.delete(); return; } Uri to = data.getData();
            work.execute(() -> { try { write(f, to); String title = PdfTools.baseName(this, to) + ".pdf"; post(() -> { if (mark != null) { saved = mark; numbers = false; } paint(); finished(to, to, title, null); }); } catch (Exception e) { post(() -> PlusUi.toast(this, why(e))); } finally { f.delete(); } });
        } else if (request == TREE) {
            List<File> l = parts; List<String> names = partNames; parts = null; partNames = null; if (l == null) return; if (!ok || data.getData() == null) { for (File f : l) f.delete(); return; } Uri tree = data.getData();
            work.execute(() -> { List<Uri> put = new ArrayList<>(); try { Uri folder = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree)); for (int i = 0; i < l.size(); i++) { Uri to = DocumentsContract.createDocument(getContentResolver(), folder, "application/pdf", WifiTransfer.cleanName(names.get(i))); if (to == null) throw new IOException("Sem acesso ao destino."); put.add(to); write(l.get(i), to); } post(() -> PlusUi.toast(this, l.size() + " " + AppLanguage.text(this, "ficheiros guardados."))); } catch (Exception e) { for (Uri u : put) try { DocumentsContract.deleteDocument(getContentResolver(), u); } catch (Exception gone) { AppDiagnostics.record(this, "pages-split-undo", gone); } post(() -> PlusUi.toast(this, why(e))); } finally { for (File f : l) f.delete(); } });
        }
    }
    /** The place chosen may be one of the originals, by this or by another address: it is recognised by what is inside and never written over. */
    boolean original(Uri to) {
        for (PageWriter.Source x : new ArrayList<>(sources)) try (InputStream a = getContentResolver().openInputStream(to); InputStream b = new BufferedInputStream(new FileInputStream(x.file))) { if (a == null) return false; BufferedInputStream c = new BufferedInputStream(a); int l = c.read(), r = b.read(); if (l < 0) return false; while (l == r && l >= 0) { l = c.read(); r = b.read(); } if (l == r) return true; } catch (IOException | RuntimeException empty) { return false; }
        return false;
    }
    void write(File f, Uri to) throws IOException { if (original(to)) throw new IOException("Esse é um dos originais, que ficam como estão. Escolha outro nome."); try (InputStream in = new FileInputStream(f); OutputStream out = getContentResolver().openOutputStream(to, "wt")) { if (out == null) throw new IOException("Sem acesso ao destino."); PdfTools.copy(in, out); } }

    @Override public void onBackPressed() {
        if (other != null) { other = null; build(); return; } if (deck != null && deck.count() > 0) { deck.none(); again(); return; } if (!dirty()) { finish(); return; }
        new UiDialog.Builder(this).setTitle("Sair sem guardar?").setMessage("As páginas foram organizadas, mas o PDF novo ainda não foi guardado. O original está como estava.").setPositiveButton("Guardar", (d, w) -> save()).setNeutralButton("Sair", (d, w) -> finish()).setNegativeButton("Continuar", null).show();
    }
}
