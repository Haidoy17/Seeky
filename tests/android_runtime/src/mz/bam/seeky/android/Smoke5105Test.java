package mz.bam.seeky.android;

import android.app.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

/** 5.105: o que rola desfaz-se nas pontas em todos os ecrãs, os botões das notas não se cortam e o Flash diz só «Seeky». */
@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 33, application = Application.class, qualifiers = "w360dp-h800dp-xhdpi", shadows = {ReferenceDesign5150Test.LocalStorage.class})
@LooperMode(LooperMode.Mode.PAUSED)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Smoke5105Test {
    ReferenceDesign5150Test f;
    MainActivity a;
    @Before public void before() throws Exception { f = new ReferenceDesign5150Test(); f.before(); a = f.a; }
    @After public void after() throws Exception { UiPanel.dismissAll(a); UiDialog.dismissAll(a); f.after(); }
    static void idle() { shadowOf(Looper.getMainLooper()).idle(); }
    static void size(View v, int w, int h) { for (int i = 0; i < 2; i++) { v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)); v.layout(0, 0, w, h); idle(); } }
    static Bitmap picture(View v, int back) { Bitmap b = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888); Canvas c = new Canvas(b); c.drawColor(back); v.draw(c); return b; }
    static void save(Bitmap b, String name) throws Exception { try (FileOutputStream out = new FileOutputStream(System.getProperty("seeky.screenshot") + "-5105-" + name + ".png")) { b.compress(Bitmap.CompressFormat.PNG, 100, out); } }
    static void rollers(View v, List<View> out) { if (v.getVisibility() == View.GONE) return; if (v instanceof ScrollView || v instanceof AbsListView) out.add(v); if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) rollers(((ViewGroup) v).getChildAt(i), out); }

    @Test public void theEdgesDissolveOnlyWhereThereIsMore() {
        FrameLayout box = new FrameLayout(a); ScrollView s = new ScrollView(a); View ink = new View(a); ink.setBackgroundColor(Color.BLACK); s.addView(ink, new FrameLayout.LayoutParams(-1, 3000)); ink.setMinimumHeight(3000); box.addView(s);
        EdgeSmoke.scan(box); size(box, 400, 800); EdgeSmoke.scan(box); EdgeSmoke e = (EdgeSmoke) s.getForeground();
        assertEquals("no princípio, o topo está inteiro", 0, e.above); assertTrue(e.below > 40);
        Bitmap b = picture(box, Color.RED); assertEquals(Color.BLACK, b.getPixel(200, 0)); assertTrue(Color.red(b.getPixel(200, 799)) > 240); assertEquals(Color.BLACK, b.getPixel(200, 400));
        s.scrollTo(0, 900); e.update(); b = picture(box, Color.RED);
        assertTrue("sem linha no topo", Color.red(b.getPixel(200, 0)) > 240); assertEquals(Color.BLACK, b.getPixel(200, 400));
        int before = 256; for (int y = 0; y <= e.above; y++) { int now = Color.red(b.getPixel(200, y)); assertTrue("sem degraus em " + y, now <= before && before - now < 12 || y == 0); before = now; }
        s.scrollTo(0, 2200); e.update(); assertEquals("no fim, o fundo está inteiro", 0, e.below); assertEquals(Color.BLACK, picture(box, Color.RED).getPixel(200, 799));
    }
    /** O vidro chega aos ecrãs que ainda eram lisos; as fotografias ficam para rever. */
    void glass(Class<? extends Activity> type, String name) throws Exception {
        android.content.Intent i = new android.content.Intent(a, type);
        org.robolectric.android.controller.ActivityController<? extends Activity> c = Robolectric.buildActivity(type, i); Activity x = c.get(); x.setTheme(android.R.style.Theme_Material_NoActionBar);
        c.create().start().resume().visible(); for (int n = 0; n < 4; n++) { PlusUi.WORK.submit(() -> {}).get(20, TimeUnit.SECONDS); idle(); }
        View root = ((ViewGroup) x.findViewById(android.R.id.content)).getChildAt(0); size(root, 720, 1500); assertTrue(name + " tem o fundo com luz", root.getBackground() instanceof GlassBackdrop);
        save(picture(root, AppPalette.of(x).bg), name); c.pause().stop().destroy();
    }
    @Test public void theGlassReachesEveryScreen() throws Exception {
        for (String theme : new String[]{"Claro", "Escuro"}) {
            a.prefs.edit().putString("theme", theme).apply(); a.colors();
            glass(StudyAssistantActivity.class, "ia-" + theme); glass(BibleGameActivity.class, "jogo-" + theme); glass(HighlightsActivity.class, "marcas-" + theme); glass(ToolsActivity.class, "ferramentas-" + theme); glass(LibraryActivity.class, "musica-" + theme);
            a.tab = "Estudos"; a.render(); f.drain(); f.drain(); size(a.shell, 720, 1600); save(picture(a.shell, a.bg), "estudos-" + theme);
            a.dialog().setTitle("Ordenar").setView(new EditText(a)).setPositiveButton("Guardar", null).setNegativeButton("Cancelar", null).show(); UiDialog d = (UiDialog) org.robolectric.shadows.ShadowDialog.getLatestDialog(); size(d.root, 660, 420); save(picture(d.root, a.bg), "janela-" + theme); d.dismiss();
        }
        LiquidShape s = new LiquidShape(); s.setColor(0xff202830); s.setCornerRadius(30); s.setBounds(0, 0, 300, 120); assertTrue(s.glassy());
        s.setBounds(0, 0, 300, 6); assertFalse("uma risca fica lisa", s.glassy()); s.setBounds(0, 0, 300, 120); s.setColor(Color.TRANSPARENT); assertFalse(s.glassy());
        s.setColor(0xff202830); Bitmap b = Bitmap.createBitmap(300, 120, Bitmap.Config.ARGB_8888); s.draw(new Canvas(b)); assertTrue("mais claro em cima", Color.red(b.getPixel(150, 6)) > Color.red(b.getPixel(150, 100)));
    }
    @Test public void everyScreenHasThem() throws Exception {
        a.prefs.edit().putString("theme", "Escuro").apply(); a.colors();
        for (String tab : new String[]{"Início", "Pesquisa", "Livros", "Estudos", "Ferramentas"}) {
            a.tab = tab; a.render(); f.drain(); f.drain(); if (tab.equals("Pesquisa")) { a.setView(0, 1); f.drain(); List<Catalog.Entry> found = new ArrayList<>(); for (int i = 0; i < 30; i++) found.add(View588Test.file("Relatório " + i + ".pdf", "PDF", "application/pdf")); a.entries = found; a.filesAdapter.notifyDataSetChanged(); a.filesAdapter.notifyDataSetInvalidated(); idle(); }
            size(a.shell, 720, 1600); EdgeSmoke.scan(a.shell);
            List<View> all = new ArrayList<>(); rollers(a.shell, all); if (!tab.equals("Pesquisa")) assertFalse(tab, all.isEmpty());
            for (View v : all) assertTrue(tab + " " + v.getClass(), v.getForeground() instanceof EdgeSmoke);
            if (!all.isEmpty() && all.get(0) instanceof ScrollView) { all.get(0).scrollTo(0, tab.equals("Início") ? 440 : 385); ((EdgeSmoke) all.get(0).getForeground()).update(); }
            save(picture(a.shell, a.bg), tab.equals("Início") ? "inicio" : tab.toLowerCase(Locale.ROOT));
        }
        a.moreNavigation(); UiPanel p = UiPanel.open.get(a).iterator().next(); size(p.root, 680, 900); EdgeSmoke.scan(p.root);
        List<View> in = new ArrayList<>(); rollers(p.root, in); in.get(0).scrollTo(0, 260); ((EdgeSmoke) in.get(0).getForeground()).update(); save(picture(p.root, a.bg), "painel");
        FlashPanelView flash = new FlashPanelView(a, new FlashPanelView.Actions() { public void close() {} public void open() {} public void stop() {} public void mode(boolean f) {} public void folders() {} public void category(String c) {} public void passage() {} }); assertEquals("Seeky", flash.input.getHint().toString()); assertTrue(flash.scroll.getForeground() instanceof EdgeSmoke);
    }
}
