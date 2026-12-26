package mz.bam.seeky.android;

import android.app.Application;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

/** 5.93: linhas sem rectângulos nem contornos, visto redondo no fim da linha e toques que continuam a funcionar. */
@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 33, application = Application.class, qualifiers = "w360dp-h800dp-xhdpi", shadows = {ReferenceDesign5150Test.LocalStorage.class})
@LooperMode(LooperMode.Mode.PAUSED)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Flat593Test {
    ReferenceDesign5150Test f;
    MainActivity a;
    @Before public void before() throws Exception { f = new ReferenceDesign5150Test(); f.before(); a = f.a; }
    @After public void after() throws Exception { UiPanel.dismissAll(a); UiDialog.dismissAll(a); f.after(); }
    void idle() { shadowOf(Looper.getMainLooper()).idle(); }
    void theme(String name) { a.prefs.edit().putString("theme", name).apply(); a.colors(); }
    void go(String tab) throws Exception { a.tab = tab; a.render(); f.drain(); f.drain(); }
    void save(View v, String name, int wdp, int hdp) throws Exception {
        int w = wdp * 2, h = hdp * 2;
        for (int i = 0; i < 2; i++) { v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)); v.layout(0, 0, w, h); idle(); }
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); Canvas c = new Canvas(b); c.drawColor(a.bg); v.draw(c);
        try (FileOutputStream out = new FileOutputStream(System.getProperty("seeky.screenshot") + "-593-" + name + ".png")) { b.compress(Bitmap.CompressFormat.PNG, 100, out); }
        b.recycle();
    }
    /** O fundo próprio de uma linha (fora o efeito do toque) tem de ser nenhum. */
    static boolean bare(View v) { Drawable d = v.getBackground(); return d == null || d instanceof RippleDrawable && ((RippleDrawable) d).getNumberOfLayers() < 2; }
    static View clickable(View v) { while (!v.isClickable()) v = (View) v.getParent(); return v; }

    void screens(String theme, String tag) throws Exception {
        theme(theme);
        go("Ferramentas");
        View music = clickable(VoiceToolsTest.findText(a.body, "Música"));
        assertTrue("linha sem caixa", bare(music));
        save(a.shell, tag + "-mais", 360, 800);
        int gap = ((ScrollView) scroll(a.body)).getChildAt(0).getHeight(); assertTrue(gap > 0);
        ((ScrollView) scroll(a.body)).scrollTo(0, top(music, scroll(a.body)) - 200); save(a.shell, tag + "-mais-multimedia", 360, 800);
        a.moreNavigation(); UiPanel p = UiPanel.open.get(a).iterator().next();
        assertTrue(bare(clickable(VoiceToolsTest.findText(p.root, "Favoritos")))); save(p.root, tag + "-painel-mais", 340, 620); UiPanel.dismissAll(a);
        go("Estudos"); save(a.shell, tag + "-estudos", 360, 800);
        go("Pesquisa"); a.setView(0, 1); f.drain(); List<Catalog.Entry> found = new ArrayList<>();
        for (int i = 0; i < 9; i++) found.add(i % 2 == 0 ? View588Test.file("Relatório " + i + ".pdf", "PDF", "application/pdf") : View588Test.file("Fotografia " + i + ".docx", "Documentos", "application/msword"));
        a.entries = found; a.selected.clear(); a.selected.put(found.get(1).uri, found.get(1)); go2(); save(a.shell, tag + "-pesquisa", 360, 800); a.selected.clear();
        go("Início"); save(a.shell, tag + "-inicio", 360, 800);
        a.dialog().setTitle("Ordenar").setItems(new String[]{"Abrir pasta", "Partilhar", "Copiar localização", "Remover"}, (d, n) -> {}).show(); UiDialog d = (UiDialog) org.robolectric.shadows.ShadowDialog.getLatestDialog(); save(d.root, tag + "-menu", 330, 420); d.dismiss();
    }
    void go2() { a.filesAdapter.notifyDataSetChanged(); idle(); }
    static View scroll(View v) { if (v instanceof ScrollView) return v; if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) { View x = scroll(((ViewGroup) v).getChildAt(i)); if (x != null) return x; } return null; }
    static int top(View v, View root) { int y = 0; while (v != root) { y += v.getTop(); v = (View) v.getParent(); } return y; }

    @Test public void markedPassagesRowsAcceptTheTouch() {
        HighlightsActivity h = Robolectric.buildActivity(HighlightsActivity.class).create().get();
        assertFalse("um botão focável na linha rouba o toque da lista", h.action("share", "Partilhar", () -> {}).isFocusable()); h.finish();
    }
    @Test public void darkScreensHaveNoOutlinedBoxes() throws Exception { screens("Escuro", "escuro"); }
    @Test public void lightScreensHaveNoOutlinedBoxes() throws Exception { screens("Sálvia", "claro"); }

    @Test public void foldersAndFilesLineUpAndEveryRowStillAnswersTheTouch() throws Exception {
        theme("Ardósia"); File root = Environment.getExternalStorageDirectory(); for (String n : new String[]{"Alarms", "Android", "Download", "Música"}) new File(root, n).mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(root, "Notas.txt"))) { out.write(new byte[2048]); }
        a.openFolder(root); f.drain(); a.setView(0, 1); f.drain(); f.drain(); idle(); save(a.shell, "explorar", 360, 800);
        assertTrue(a.entries.size() >= 5); FileItemView folder = null, file = null; int at = -1;
        for (int i = 0; i < a.list.getChildCount(); i++) { FileItemView r = (FileItemView) a.list.getChildAt(i); if (r.entry.directory) { folder = r; at = i; } else file = r; }
        assertNotNull(folder); assertNotNull(file); assertEquals("ícones alinhados", folder.art.getLeft(), file.art.getLeft());
        assertEquals(View.GONE, folder.check.getVisibility()); assertEquals(View.VISIBLE, file.check.getVisibility()); assertTrue("visto no fim", file.check.getLeft() > file.name.getRight());
        assertTrue("o texto não toca na lupa", a.folderSearch.getPaddingLeft() >= 20);
        String opened = folder.entry.name; float x = folder.getLeft() + folder.getWidth() / 2f, y = folder.getTop() + folder.getHeight() / 2f; long t = SystemClock.uptimeMillis();
        a.list.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, x, y, 0)); a.list.dispatchTouchEvent(MotionEvent.obtain(t, t + 40, MotionEvent.ACTION_UP, x, y, 0)); shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(300));
        assertFalse("tocar na pasta abre-a", new File(opened).equals(a.browseFolder)); assertTrue(a.browseFolder.getName().equals(opened) || !UiPanel.open.getOrDefault(a, new HashSet<>()).isEmpty());
    }
}
