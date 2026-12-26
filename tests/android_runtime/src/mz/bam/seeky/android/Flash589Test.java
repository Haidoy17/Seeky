package mz.bam.seeky.android;

import android.content.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

/** 5.89: the Flash as a small glass panel, with what can be done to each result (send, show in its folder…). */
@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 33, application = android.app.Application.class, qualifiers = "w360dp-h800dp-xhdpi", shadows = {ReferenceDesign5150Test.LocalStorage.class})
@LooperMode(LooperMode.Mode.PAUSED)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Flash589Test {
    ReferenceDesign5150Test f;
    MainActivity a;
    ServiceController<QuickSearchService> driver;
    QuickSearchService s;
    File folder;
    @Before public void before() throws Exception { f = new ReferenceDesign5150Test(); f.before(); a = f.a; a.prefs.edit().putBoolean("motion", false).putString("theme", "Turquesa").commit(); folder = new File(Environment.getExternalStorageDirectory(), "Download"); folder.mkdirs(); }
    @After public void after() throws Exception { UiPanel.dismissAll(a); if (driver != null) driver.destroy(); f.after(); }
    void idle() { shadowOf(Looper.getMainLooper()).idle(); }

    List<Catalog.Entry> files() throws Exception {
        List<Catalog.Entry> out = new ArrayList<>();
        for (String n : new String[]{"Sermão de domingo.pdf", "Fotografia do culto.jpg", "Hino 23.mp3", "Relatório anual.docx", "Convite.png", "Estudo de Romanos.pdf", "Lista.xlsx", "Ensaio.mp4", "Notas.txt"}) {
            File x = new File(folder, n); try (FileWriter w = new FileWriter(x)) { w.write(n); }
            out.add(StorageAccess.entry(x, Environment.getExternalStorageDirectory()));
        }
        return out;
    }
    void panel(List<Catalog.Entry> files) {
        driver = Robolectric.buildService(QuickSearchService.class).create(); s = driver.get(); s.bubble(); s.expand();
        Map<String, Catalog.Entry> data = new LinkedHashMap<>(); for (Catalog.Entry e : files) data.put(e.uri, e);
        s.serial++; s.publish(s.serial, data, ""); idle();
    }
    void save(String name) throws Exception {
        View v = s.window; int w = s.params.width, h = s.params.height;
        for (int i = 0; i < 2; i++) { v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)); v.layout(0, 0, w, h); idle(); }
        Bitmap b = Bitmap.createBitmap(w + 40, h + 40, Bitmap.Config.ARGB_8888); Canvas c = new Canvas(b); c.drawColor(0xff5b6b74); c.translate(20, 20); v.draw(c);
        try (FileOutputStream out = new FileOutputStream(System.getProperty("seeky.screenshot") + "-589-" + name + ".png")) { b.compress(Bitmap.CompressFormat.PNG, 100, out); }
        b.recycle();
    }
    FileRowView row(int i) { return (FileRowView) s.results.getChildAt(i); }
    static View find(View v, String d) { return PageTurnTest.findDescription(v, d); }

    @Test public void thePanelIsSmallerAndShowsMoreResults() throws Exception {
        panel(files()); save("flash"); FlashPanelView p = s.panelView;
        assertEquals("a sombra via-se através do vidro", 0f, p.getElevation(), 0f); assertEquals("linha sem caixa", 0, row(0).background.getColor().getDefaultColor()); assertEquals("linhas seguidas", row(0).getBottom(), row(1).getTop()); float d = a.getResources().getDisplayMetrics().density;
        assertTrue("mais baixo: " + s.params.height / d, s.params.height / d <= 530);
        assertTrue("linha fina: " + row(0).getHeight() / d, row(0).getHeight() / d <= 50);
        assertTrue("lugar para os resultados: " + p.stage.getHeight() / d, p.stage.getHeight() / d >= 260);
        assertEquals("Tudo", 0, p.groups.selected); p.setCategory("Imagens"); assertEquals(3, p.groups.selected);
        assertTrue("a pasta em vez do caminho todo: " + row(0).path.getText(), row(0).path.getText().toString().endsWith("Download"));
        for (String t : new String[]{"Consultar passagem bíblica", "Abrir Seeky", "Definições do Flash", "Recolher pesquisa"}) assertNotNull(t, find(p, t));
        p.sizeButton.performClick(); assertNotNull(find(p, "Desligar flutuante")); save("flash-definicoes");
        p.sizeButton.performClick(); p.compact(true); assertNotNull("a Passagem fica com o teclado aberto", find(p, "Consultar passagem bíblica"));
    }

    Catalog.Entry stored(String path, long modified) { Catalog.Entry e = new Catalog.Entry(); File x = new File(Environment.getExternalStorageDirectory(), path); e.uri = android.net.Uri.fromFile(x).toString(); e.root = "file:///"; e.name = x.getName(); e.path = x.getPath(); e.mime = "image/jpeg"; e.category = "Imagens"; e.size = 10; e.modified = modified; a.db.put(e, "", 1); return e; }
    static List<String> names(List<Catalog.Entry> all) { List<String> out = new ArrayList<>(); for (Catalog.Entry e : all) out.add(e.name); return out; }

    @Test public void recentsLeaveOutHiddenFoldersButSearchStillFindsThem() throws Exception {
        f.drain(); a.db.getWritableDatabase().delete("files", null, null); a.db.getWritableDatabase().delete("recent", null, null);
        CancellationSignal go = new CancellationSignal(); long now = System.currentTimeMillis(); List<Catalog.Entry> hidden = new ArrayList<>();
        for (int i = 0; i < 25; i++) hidden.add(stored("Android/media/com.whatsapp/WhatsApp/Media/.Statuses/estado" + i + ".jpg", now + i));
        stored("DCIM/ferias.v2.jpg", now - 100000); stored("DCIM/.oculta.jpg", now);
        for (String c : new String[]{"Tudo", "Imagens"}) assertEquals("25 ocultos mais novos não tapam os visíveis: " + c, Collections.singletonList("ferias.v2.jpg"), names(a.db.flashRecent(c, go)));
        assertEquals("a janela alternativa usa o mesmo", Collections.singletonList("ferias.v2.jpg"), names(a.db.flash("", "Tudo", go)));
        a.db.opened(hidden.get(0)); assertEquals("abertos em pastas ocultas também não", Collections.singletonList("ferias.v2.jpg"), names(a.db.flashRecent("Tudo", go)));
        assertEquals("os recentes do Início ficam como estavam", Collections.singletonList("estado0.jpg"), names(a.db.recent()));
        assertEquals("ao escrever continuam a aparecer", Collections.singletonList("estado7.jpg"), names(a.db.flash("estado7", "Tudo", go)));
    }

    @Test public void pressAndHoldShowsTheOptionsAndTouchStillOpens() throws Exception {
        panel(files()); save("x"); FlashPanelView p = s.panelView;
        assertTrue(row(0).performLongClick()); assertNotNull(p.options); save("flash-opcoes");
        String labels = BooksToolsTest.labels(p.options);
        for (String t : new String[]{"Sermão de domingo.pdf", "Abrir", "Enviar", "Mostrar na pasta", "Abrir com…", "Copiar caminho", "Mais opções"}) assertTrue(t, labels.contains(t));
        find(p.options, "Copiar caminho").performClick(); assertNull("a folha fecha", p.options); assertTrue("e o painel fica", s.expanded);
        assertEquals(new File(folder, "Sermão de domingo.pdf").getPath(), ((ClipboardManager) a.getSystemService(Context.CLIPBOARD_SERVICE)).getPrimaryClip().getItemAt(0).getText().toString());
        ((View) row(1).arrow.getParent()).performClick(); assertNotNull("⋮ abre as mesmas opções", p.options);
        find(p.options, "Enviar").performClick(); idle(); assertFalse(s.expanded);
        Intent sent = shadowOf(RuntimeEnvironment.getApplication()).getNextStartedActivity(); assertEquals(Intent.ACTION_CHOOSER, sent.getAction());
        Intent inner = sent.getParcelableExtra(Intent.EXTRA_INTENT); assertEquals(Intent.ACTION_SEND, inner.getAction()); assertEquals("content", ((android.net.Uri) inner.getParcelableExtra(Intent.EXTRA_STREAM)).getScheme());
        assertTrue((inner.getFlags() & Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0);
    }

    @Test public void showInFolderOpensTheFolderAndOutlinesTheFile() throws Exception {
        List<Catalog.Entry> all = files(); Catalog.Entry e = all.get(3);
        Intent i = FlashFiles.intent(a, FlashFiles.FOLDER, e); assertEquals(MainActivity.class.getName(), i.getComponent().getClassName());
        a.onNewIntent(i); f.drain(); f.drain();
        assertEquals("Explorar", a.tab); assertEquals(folder.getCanonicalPath(), a.browseFolder.getCanonicalPath()); assertEquals(e.uri, a.revealUri); assertFalse("só uma vez", a.revealNow);
        boolean there = false; for (Catalog.Entry x : a.entries) there |= x.uri.equals(e.uri); assertTrue(there);
        a.openFolder(folder); assertEquals("ao abrir outra pasta o contorno sai", "", a.revealUri);
    }

    @Test public void theFallbackWindowHasTheSameOptions() {
        org.robolectric.android.controller.ActivityController<FlashSearchActivity> c = Robolectric.buildActivity(FlashSearchActivity.class).setup();
        try { FlashSearchActivity w = c.get(); Catalog.Entry e = new Catalog.Entry(); e.name = "Foto.jpg"; e.uri = "content://x/1"; e.path = "Câmara"; e.mime = "image/jpeg"; e.category = "Imagens"; e.size = 10;
            w.panel.showOptions(e); assertNotNull(find(w.panel, "Mostrar na pasta")); w.onBackPressed(); assertNull(w.panel.options); assertFalse("voltar fecha primeiro a folha", w.isFinishing()); }
        finally { c.pause().stop().destroy(); }
    }
}
