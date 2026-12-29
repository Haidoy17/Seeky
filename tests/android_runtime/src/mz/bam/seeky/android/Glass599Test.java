package mz.bam.seeky.android;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;
import android.app.*;
import android.content.Intent;
import android.graphics.*;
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
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.*;

/** 5.99: vidro no bloco de notas e no estudo bíblico, fotografias da pasta a deslizar e documentos sobre a mesa. */
@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 33, application = Application.class, qualifiers = "w360dp-h800dp-xhdpi", shadows = {ReferenceDesign5150Test.LocalStorage.class})
@LooperMode(LooperMode.Mode.PAUSED)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Glass599Test {
    ReferenceDesign5150Test f; Application app;
    @Before public void before() throws Exception { f = new ReferenceDesign5150Test(); f.before(); app = RuntimeEnvironment.getApplication(); }
    @After public void after() throws Exception { f.after(); }
    static View root(Activity a) { return ((ViewGroup) a.findViewById(android.R.id.content)).getChildAt(0); }
    static void idle(int ms) { shadowOf(Looper.getMainLooper()).idleFor(ms, TimeUnit.MILLISECONDS); }
    void theme(String t) { app.getSharedPreferences("seeky", 0).edit().putString("theme", t).commit(); }
    static Bitmap scene(int w, int h, int sky, int sun) {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); Canvas c = new Canvas(b); c.drawColor(sky); Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(sun); c.drawCircle(w * .7f, h * .3f, w * .1f, p); p.setColor(0xff1b4332); Path hill = new Path(); hill.moveTo(0, h); hill.lineTo(0, h * .7f); hill.quadTo(w * .3f, h * .45f, w * .6f, h * .7f); hill.quadTo(w * .8f, h * .55f, w, h * .65f); hill.lineTo(w, h); hill.close(); c.drawPath(hill, p); return b;
    }
    static void save(File f, Bitmap b, long at) throws Exception { f.getParentFile().mkdirs(); try (FileOutputStream o = new FileOutputStream(f)) { b.compress(Bitmap.CompressFormat.JPEG, 92, o); } f.setLastModified(at); }

    // ---------------------------------------------------------------- fotografias
    ActivityController<ReaderActivity> pc; ReaderActivity a;
    void photo(File file) {
        pc = Robolectric.buildActivity(ReaderActivity.class, new Intent(app, ReaderActivity.class).setDataAndType(Uri.fromFile(file), "image/jpeg").putExtra("name", file.getName()));
        a = pc.get(); a.setTheme(android.R.style.Theme_Material_NoActionBar); pc.setup();
    }
    void work() throws Exception { for (int i = 0; i < 4; i++) { a.worker.submit(() -> {}).get(20, TimeUnit.SECONDS); idle(400); } }
    void touch(PhotoView v, int action, float x, float y, long at) { MotionEvent e = MotionEvent.obtain(1000, at, action, x, y, 0); v.onTouchEvent(e); e.recycle(); }

    @Test public void photosOfTheFolderSlide() throws Exception {
        File dir = new File(Environment.getExternalStorageDirectory(), "Pictures/f599"); long day = 1_700_000_000_000L;
        save(new File(dir, "a.jpg"), scene(1600, 1200, 0xff2a6f97, 0xffffd34d), day + 3000); save(new File(dir, "b.jpg"), scene(900, 1600, 0xffd9793f, 0xfffff2c4), day + 2000); save(new File(dir, "c.jpg"), scene(1200, 1200, 0xfffafafa, 0xffd34d4d), day + 1000);
        photo(new File(dir, "a.jpg")); work();
        try {
            f.capture(root(a), "vidro-foto-599", 720, 1520); PhotoView v = a.photos.view;
            assertEquals(3, a.photos.album.size()); assertTrue(a.status.getText().toString(), a.status.getText().toString().startsWith("1 / 3") && a.status.getText().toString().contains("1600 × 1200"));
            RectF at = new RectF(0, 0, 1600, 1200); v.matrix.mapRect(at); assertTrue("entre as barras", at.top >= a.chrome.top.getBottom() && at.bottom <= a.controls.getTop());
            assertFalse(a.photos.has(-1));
            // para trás não há: volta ao sítio
            touch(v, 0, 100, 700, 1000); touch(v, 2, 400, 700, 1050); assertTrue(v.slide > 0 && v.slide < 200); touch(v, 1, 400, 700, 1100); idle(500); assertEquals(0, v.slide, .01f); assertEquals("a.jpg", a.name);
            touch(v, 0, 600, 700, 2000); touch(v, 2, 200, 700, 2050); touch(v, 1, 200, 700, 2100); idle(500); work();
            assertEquals("b.jpg", a.name); assertEquals("b.jpg", a.chrome.title.getText().toString()); assertTrue(a.status.getText().toString(), a.status.getText().toString().startsWith("2 / 3") && a.status.getText().toString().contains("900 × 1600"));
            assertTrue(a.getIntent().getData().toString().endsWith("b.jpg")); assertEquals(6, a.controls.getChildCount()); assertEquals(0, v.slide, .01f);
            f.capture(root(a), "vidro-foto-alta-599", 720, 1520);
            // ampliada, o dedo move a fotografia e não muda para a vizinha
            v.zoom(3); touch(v, 0, 600, 700, 3000); touch(v, 2, 200, 700, 3050); touch(v, 1, 200, 700, 3100); idle(500); assertEquals("b.jpg", a.name); v.fit();
            f.capture(root(a), "vidro-foto-deitada-599", 1520, 720); f.capture(root(a), "vidro-foto-alta-599", 720, 1520);
            // um toque esconde as barras e a fotografia ocupa tudo
            a.chrome.toggleChrome(); idle(500); assertEquals(View.GONE, a.controls.getVisibility()); assertEquals(View.GONE, a.chrome.top.getVisibility()); assertEquals(new Rect(), v.room);
            f.capture(root(a), "vidro-foto-cheia-599", 720, 1520);
            a.chrome.toggleChrome(); idle(500); a.photos.turn(1); work(); assertEquals("c.jpg", a.name); assertFalse(a.photos.has(1)); f.capture(root(a), "vidro-foto-branca-599", 720, 1520);
        } finally { pc.pause().stop().destroy(); for (File x : dir.listFiles()) x.delete(); }
    }

    // ---------------------------------------------------------------- documentos
    @Test public void documentsOnTheDesk() throws Exception {
        File t = new File(Environment.getExternalStorageDirectory(), "Documents/sermao.txt"); t.getParentFile().mkdirs(); StringBuilder b = new StringBuilder("A esperança que não desilude\n\n"); for (int i = 0; i < 40; i++) b.append("Porque Deus amou o mundo de tal maneira que deu o seu Filho unigénito, para que todo aquele que nele crê não pereça.\n\n");
        try (FileOutputStream o = new FileOutputStream(t)) { o.write(b.toString().getBytes("UTF-8")); }
        for (String look : new String[]{"claro", "escuro"}) {
            theme(look.equals("claro") ? AppPalette.DEFAULT : "Escuro");
            pc = Robolectric.buildActivity(ReaderActivity.class, new Intent(app, ReaderActivity.class).setDataAndType(Uri.fromFile(t), "text/plain").putExtra("name", "sermao.txt")); a = pc.get(); a.setTheme(android.R.style.Theme_Material_NoActionBar); pc.setup(); work();
            f.capture(root(a), "vidro-texto-" + look + "-599", 720, 1520);
            assertTrue(a.chrome.dock.getBackground() instanceof GlassDrawable && a.root.getBackground() instanceof GlassBackdrop);
            a.readerTheme = 3; a.chrome.applyAppearance(); idle(100); assertEquals("a mesa segue o papel", ReaderChrome.desk(3), ((GlassBackdrop) a.root.getBackground()).base);
            a.readerTheme = 0; a.chrome.applyAppearance();
            if (look.equals("claro")) f.capture(root(a), "vidro-texto-deitado-599", 1520, 720);
            pc.pause().stop().destroy();
        }
    }

    // ---------------------------------------------------------------- bloco de notas
    NotepadStore.Note note(String title, String body, String folder, boolean pinned) { NotepadStore.Note n = new NotepadStore.Note(); n.title = title; n.body = body; n.folder = folder; n.pinned = pinned; n.id = NotepadStore.save(app, n); return n; }
    static void drain(NotepadActivity n) throws Exception { for (int i = 0; i < 4; i++) { n.worker.submit(() -> {}).get(10, TimeUnit.SECONDS); idle(250); } }

    @Test public void notepadShowsFoldersPictureAndIndex() throws Exception {
        save(NotepadStore.media(app, "img_599.jpg"), scene(1200, 900, 0xff2a6f97, 0xffffd34d), System.currentTimeMillis());
        note("Culto de domingo", "A graça basta. Ver João 3:16\n\n![Foto](note-img:img_599.jpg)", "Sermões", true); note("Compras", "[x] Pão\n[x] Leite\n[ ] Fruta\n[ ] Café", "Casa", false);
        NotepadStore.Note long_ = note("Carta aos Romanos", "# Introdução\nPaulo escreve à igreja.\n\n## Contexto\nTexto.\n\n# A justiça de Deus\nTexto **forte**.\n\n### Aplicação\n" + "Linha de estudo.\n".repeat(60) + "# Conclusão\nFim.", "Sermões", false);
        for (String look : new String[]{"claro", "escuro"}) {
            theme(look.equals("claro") ? AppPalette.DEFAULT : "Escuro");
            ActivityController<NotepadActivity> c = Robolectric.buildActivity(NotepadActivity.class); NotepadActivity n = c.get(); n.setTheme(android.R.style.Theme_Material_NoActionBar); c.setup(); drain(n);
            f.capture(root(n), "vidro-notas-" + look + "-599", 720, 1520);
            View all = Scan598Test.find(root(n), "Todas, 3 notas"), ser = Scan598Test.find(root(n), "Sermões, 2 notas"); assertNotNull(all); assertNotNull(ser); assertNotNull(Scan598Test.find(root(n), "Casa, 1 nota")); assertNotNull(Scan598Test.find(root(n), "Fixadas, 1 nota")); assertTrue(all.isSelected());
            ser.performClick(); assertEquals("folder:Sermões", n.filter); assertEquals("Sermões", n.heading.getText().toString()); assertNull(Scan598Test.find(n.listBox, "Compras")); assertNotNull(Scan598Test.find(n.listBox, "Carta aos Romanos"));
            Scan598Test.find(root(n), "Sermões, 2 notas").performClick(); assertEquals("um segundo toque volta a todas", "all", n.filter); assertNotNull(Scan598Test.find(n.listBox, "Compras"));
            n.edit(long_.id); drain(n); f.capture(root(n), "vidro-nota-" + look + "-599", 720, 1520);
            List<Object[]> index = NotepadActivity.outline(n.body.getText().toString()); assertEquals(5, index.size()); assertEquals("Contexto", index.get(1)[2]); assertEquals(2, index.get(1)[1]);
            assertTrue(BooksToolsTest.labels(n.contextRow), BooksToolsTest.labels(n.contextRow).contains("Índice · 5"));
            n.showOutline(); idle(300); f.capture(UiPanel.open.get(n).iterator().next().root, "vidro-indice-" + look + "-599", 672, 900); UiPanel.dismissAll(n);
            n.goTo((Integer) index.get(4)[0]); for (int i = 0; i < 6; i++) { idle(200); n.editorScroll.computeScroll(); } assertTrue("saltou para o título", n.editorScroll.getScrollY() > 200);
            n.tool("format"); drain(n); n.editorScroll.scrollTo(0, 0); f.capture(root(n), "vidro-formatar-" + look + "-599", 720, 1520);
            c.pause().stop().destroy();
        }
    }
    @Test public void bibleStudyInGlass() throws Exception {
        for (String look : new String[]{"claro", "escuro"}) {
            theme(look.equals("claro") ? AppPalette.DEFAULT : "Escuro");
            ActivityController<BibleStudyActivity> c = Robolectric.buildActivity(BibleStudyActivity.class); BibleStudyActivity s = c.get(); s.setTheme(android.R.style.Theme_Material_NoActionBar); c.setup();
            for (int i = 0; i < 20; i++) { Thread.sleep(40); idle(100); }
            f.capture(root(s), "vidro-estudo-" + look + "-599", 720, 1520); View v = root(s); v.scrollTo(0, ((ViewGroup) v).getChildAt(0).getHeight() - v.getHeight()); f.capture((View) v.getParent(), "vidro-estudo-fim-" + look + "-599", 720, 1520);
            s.topics(); idle(200); f.capture(root(s), "vidro-temas-" + look + "-599", 720, 1520);
            c.pause().stop().destroy();
        }
    }
}
