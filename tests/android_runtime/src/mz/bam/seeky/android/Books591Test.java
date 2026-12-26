package mz.bam.seeky.android;

import android.app.*;
import android.content.*;
import android.content.pm.ProviderInfo;
import android.graphics.*;
import android.net.Uri;
import android.os.Looper;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.*;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

/** 5.91: estante de vidro, cartão «Continuar a ler», listas sem caminho, barra do leitor numa linha e notificação com capa. */
@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 33, qualifiers = "w360dp-h780dp-xhdpi", application = Application.class, shadows = {ReferenceDesign5150Test.LocalStorage.class, PageTurnTest.EpubWeb.class, PdfLaunchTest.RendererDouble.class, PdfLaunchTest.PageDouble.class})
@LooperMode(LooperMode.Mode.PAUSED)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Books591Test {
    MainActivity a;
    BookLibrary b;
    ActivityController<ReaderActivity> reader;
    static final String[] TITLES = {"Dom Casmurro", "O Cântico de Maria", "Jó: santificação através do sofrimento", "The Containership Revolution", "1844 simples", "Curso básico de hebraico", "Leitura e produção de textos"};
    static final int[] PROGRESS = {0, 6, 74, 100, 3, 38, 18};

    void main(String theme) {
        RuntimeEnvironment.getApplication().getSharedPreferences("seeky", 0).edit().putString("theme", theme).apply();
        a = Robolectric.buildActivity(MainActivity.class).get();
        a.setTheme(android.R.style.Theme_Material_NoActionBar);
        a.prefs = a.getSharedPreferences("seeky", 0); a.colors(); a.tab = "Livros"; a.thumbnails = new Thumbnails(a);
        a.body = a.column(); a.body.setBackgroundColor(a.bg); a.setContentView(a.body); b = new BookLibrary(a); a.books = b;
    }
    void drain() throws Exception { b.worker.submit(() -> {}).get(10, TimeUnit.SECONDS); shadowOf(Looper.getMainLooper()).idle(); }
    @After public void close() {
        if (b != null) { b.close(); a.thumbnails.close(); UiDialog.dismissAll(a); UiPanel.dismissAll(a); a.dead = true; a.worker.shutdown(); a.finder.shutdown(); a.searchJobs.close(); }
        if (reader != null) reader.pause().stop().destroy();
    }
    long[] books() {
        long[] ids = new long[TITLES.length];
        try (StudyStore s = new StudyStore(RuntimeEnvironment.getApplication())) {
            for (int i = 0; i < ids.length; i++) ids[i] = s.save("materials", 0, StudyStore.values("subject", 0, "title", TITLES[i], "author", i % 2 == 0 ? "Autor de teste" : "", "name", TITLES[i] + ".txt", "mime", "text/plain", "path", "/private/test", "hash", String.format(Locale.ROOT, "%064x", i + 1), "bytes", 24, "progress", PROGRESS[i], "status", "A estudar", "created", 1, "updated", 1));
        }
        return ids;
    }
    static void capture(View v, String name, int w, int h) throws Exception {
        int pw = w * 2, ph = h * 2;
        for (int i = 0; i < 2; i++) { v.measure(View.MeasureSpec.makeMeasureSpec(pw, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(ph, h < 0 ? View.MeasureSpec.UNSPECIFIED : View.MeasureSpec.EXACTLY)); v.layout(0, 0, pw, v.getMeasuredHeight()); shadowOf(Looper.getMainLooper()).idle(); }
        Bitmap bmp = Bitmap.createBitmap(pw, v.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp); c.drawColor(AppPalette.of(v.getContext()).bg); v.draw(c);
        save(bmp, name);
    }
    static void save(Bitmap bmp, String name) throws Exception { try (FileOutputStream out = new FileOutputStream(System.getProperty("seeky.screenshot") + "-591-" + name + ".png")) { bmp.compress(Bitmap.CompressFormat.PNG, 100, out); } }

    @Test public void booksHaveAGlassShelfAContinueCardAndOneTouchModes() throws Exception {
        long[] ids = books(); Application app = RuntimeEnvironment.getApplication();
        LastReading.remember(app, StudyFileProvider.uri(app, ids[2]), TITLES[2] + ".txt", "text/plain", TITLES[2], "Livros", ids[2]);
        main("Ardósia"); b.show(); drain();
        assertEquals(TITLES.length, Library536Test.all(a.body, BookShelfRow.Body.class, new ArrayList<>()).size());
        assertNotNull(VoiceToolsTest.findText(a.body, "Continuar a ler")); assertNotNull(VoiceToolsTest.findText(a.body, "74%"));
        assertNotNull(VoiceToolsTest.findText(a.body, "Por ler")); assertNotNull(VoiceToolsTest.findText(a.body, "Lido")); assertNotNull(VoiceToolsTest.findText(a.body, "7 livros"));
        for (BookShelfRow.Body body : Library536Test.all(a.body, BookShelfRow.Body.class, new ArrayList<>())) assertNull("nada de menus por cima da capa", PageTurnTest.findDescription(body, "Opções do livro"));
        String[] names = {"Estante", "Grelha", "Lista"};
        for (int m = 0; m < 3; m++) {
            View pick = PageTurnTest.findDescription(b.header, names[m]); pick.performClick(); drain();
            assertEquals(m, b.mode); assertEquals(m, a.getSharedPreferences("books", 0).getInt("layout", -1));
            assertTrue(PageTurnTest.findDescription(b.header, names[m]).isSelected());
            capture(a.body, "livros-" + names[m].toLowerCase(Locale.ROOT), 360, 700);
            View dots = PageTurnTest.findDescription(b.content, "Opções do livro"); dots.performClick(); assertFalse(UiPanel.open.get(a).isEmpty()); UiPanel.dismissAll(a);
        }
        b.resumeButton.performClick(); drain();
    }
    @Test public void lightShelfKeepsTheThemeColours() throws Exception { books(); main("Sálvia"); b.show(); drain(); capture(a.body, "livros-estante-clara", 360, 700); }
    @Test public void woodChosenBeforeBecomesGlassOnceAndCanBeChosenAgain() {
        RuntimeEnvironment.getApplication().getSharedPreferences("books", 0).edit().putInt("shelf_wood", 2).apply(); main("Escuro");
        assertEquals(BookShelfRow.GLASS, BookShelfRow.wood(a)); a.getSharedPreferences("books", 0).edit().putInt("shelf_wood", 2).apply();
        b.close(); b = new BookLibrary(a); assertEquals(2, BookShelfRow.wood(a));
    }

    @Test public void onlyDetailsShowsThePath() throws Exception {
        main("Ardósia"); Catalog.Entry e = new Catalog.Entry(); e.name = "PTT-20261223-WA0006.opus"; e.uri = "content://t/1"; e.path = "/storage/emulated/0/Android/media/com.whatsapp/WhatsApp"; e.mime = "audio/ogg"; e.category = "Áudio"; e.size = 161485; e.modified = 1766000000000L;
        LinearLayout sheet = a.column(); sheet.setPadding(24, 24, 24, 24);
        for (int mode = 0; mode < 6; mode++) {
            FileItemView v = new FileItemView(a, mode, 1, new FileItemView.Actions() { public void select(Catalog.Entry x) {} public void favorite(Catalog.Entry x, View t) {} });
            v.bind(e, false, a.surface, a.text, a.muted, a.accent);
            String all = v.name.getText() + "|" + v.info.getText() + "|" + (v.details.getVisibility() == View.VISIBLE ? v.details.getText() : "");
            assertEquals(MainActivity.VIEW_NAMES[mode] + " " + all, mode == 1, all.contains("/storage"));
            if (mode == 0) { assertEquals(Rules.bytes(e.size), v.info.getText().toString()); assertEquals(View.GONE, v.details.getVisibility()); }
            if (mode < 3 || mode == 4) { sheet.addView(v); a.gap(sheet, 10); }
        }
        FileRowView r = new FileRowView(a, (x, t) -> {}); r.bind(e, a.surface, a.text, a.muted, a.accent, true, ""); assertEquals(View.GONE, r.path.getVisibility()); assertEquals(View.VISIBLE, r.meta.getVisibility());
        sheet.addView(r); capture(sheet, "ficheiros", 360, 700);
    }

    @Test public void readerBarIsOneLineAndTheRestIsUnderMore() throws Exception {
        Application app = RuntimeEnvironment.getApplication(); app.getSharedPreferences("seeky", 0).edit().putString("theme", "Ardósia").putBoolean("reader_continuous", false).apply();
        new ReaderFixes5141Test().assets(); PdfLaunchTest.PdfProvider p = new PdfLaunchTest.PdfProvider(); ProviderInfo info = new ProviderInfo(); info.authority = "seeky.books591"; p.attachInfo(app, info); ShadowContentResolver.registerProviderInternal(info.authority, p);
        reader = Robolectric.buildActivity(ReaderActivity.class, new Intent(app, ReaderActivity.class).setDataAndType(Uri.parse("content://seeky.books591/book.pdf"), "application/pdf").putExtra("name", "Livro de teste.pdf").putExtra("study_path", "Livros"));
        ReaderActivity r = reader.get(); r.setTheme(android.R.style.Theme_Material_NoActionBar); reader.create().start().resume().visible();
        for (int i = 0; i < 4; i++) { r.worker.submit(() -> {}).get(20, TimeUnit.SECONDS); shadowOf(Looper.getMainLooper()).idle(); capture(r.root, "leitor", 360, 780); }
        assertFalse(r.chrome.compact); int d = 2;
        assertTrue("em baixo: " + r.chrome.bottom.getHeight() / d + " dp", r.chrome.bottom.getHeight() <= 106 * d);
        for (int i = 0; i < r.chrome.grid.getChildCount(); i++) { View c = r.chrome.grid.getChildAt(i); assertTrue(c.getWidth() >= 48 * d && c.getHeight() >= 48 * d); TextView t = (TextView) ((ViewGroup) c).getChildAt(1); assertEquals("nome inteiro: " + t.getText(), 0, t.getLayout().getEllipsisCount(0)); }
        r.chrome.more(); UiPanel panel = UiPanel.open.get(r).iterator().next(); capture(panel.root, "leitor-mais", 336, 520); UiPanel.dismissAll(r);
    }

    @Test public void notificationHasAReadableNameArtworkAndMatchingButtons() throws Exception {
        Application app = RuntimeEnvironment.getApplication();
        assertEquals("Vídeo de 25 de dezembro, 16:30", MediaNotice.title(app, "VID_20261225_163012.mp4"));
        assertEquals("Nota de voz de 23 de dezembro", MediaNotice.title(app, "PTT-20261223-WA0006.opus"));
        assertEquals("Grande é o Senhor", MediaNotice.title(app, "Grande_é_o_Senhor.mp3")); assertEquals("VID 20269999", MediaNotice.title(app, "VID_20269999.mp4")); assertEquals("Seeky", MediaNotice.title(app, null)); assertEquals("Sr. Silva", MediaNotice.title(app, "Sr. Silva"));
        ServiceController<MediaPlaybackService> c = Robolectric.buildService(MediaPlaybackService.class).create(); MediaPlaybackService s = c.get();
        try {
            s.uri = Uri.parse("content://t/v"); s.title = "VID_20261225_163012.mp4"; s.video = true; s.cover = MediaNotice.art(s, "video"); save(s.cover, "notificacao-arte"); save(MediaNotice.book(s, "Dom Casmurro"), "notificacao-livro");
            Notification n = s.notification();
            assertEquals("Vídeo de 25 de dezembro, 16:30", n.extras.getString(Notification.EXTRA_TITLE)); assertEquals("Vídeo", n.extras.getString(Notification.EXTRA_TEXT)); assertNotNull(n.getLargeIcon());
            assertEquals(4, n.actions.length); assertEquals("−10 s", n.actions[0].title.toString()); assertEquals("Reproduzir", n.actions[1].title.toString());
            s.publish(); android.media.session.PlaybackState st = s.session.getController().getPlaybackState();
            if (st != null) { assertEquals(3, st.getCustomActions().size()); assertEquals(0, st.getActions() & android.media.session.PlaybackState.ACTION_SKIP_TO_NEXT); }
        } finally { c.destroy(); }
    }
}
