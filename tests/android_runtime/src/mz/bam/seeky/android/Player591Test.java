package mz.bam.seeky.android;

import android.app.*;
import android.content.*;
import android.content.res.Configuration;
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
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

/** 5.91: letra que acompanha a música sem cartão, ferramentas num só botão, comandos nunca cortados e sombras sem quadrados. */
@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 33, qualifiers = "w360dp-h800dp-xhdpi", application = Application.class, shadows = {ReferenceDesign5150Test.LocalStorage.class})
@LooperMode(LooperMode.Mode.PAUSED)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Player591Test {
    static final String TEXT = "Nada sem Ti\nCoro de Teste\n\nSe não fosse o Senhor\nQue sempre esteve ao meu lado\nO inimigo teria vencido\n\n[Coro]\nNada sou sem Ti\nNada tenho sem Ti\nTu és a minha força e a minha canção em cada manhã";
    Application app;
    ActivityController<MediaActivity> c;

    @Before public void prepare() { app = RuntimeEnvironment.getApplication(); app.getSharedPreferences("lyrics", 0).edit().clear().commit(); app.getSharedPreferences("seeky", 0).edit().putString("theme", "Glaciar").commit(); Lyrics.setOnline(app, false); MediaQueue.set(app, new ArrayList<>(), 0); }
    @After public void close() { if (c != null) c.pause().stop().destroy(); }
    MediaActivity player(String name, String type) throws Exception { c = Robolectric.buildActivity(MediaActivity.class, new Intent(app, MediaActivity.class).setDataAndType(Uri.parse("content://seeky.none/" + name), type).putExtra("name", name)); MediaActivity a = c.setup().get(); idle(300); if (type.startsWith("audio")) for (int i = 0; i < 200 && a.lyrics == null; i++) { Thread.sleep(25); idle(10); } return a; }
    static void idle(int ms) { shadowOf(Looper.getMainLooper()).idleFor(ms, TimeUnit.MILLISECONDS); }
    /** Fora da janela do Robolectric, que voltaria a medir com o tamanho do ecrã. */
    static View root(MediaActivity a) { ViewGroup p = a.findViewById(android.R.id.content); View v = p.getChildAt(0); p.removeView(v); return v; }
    static Bitmap shot(View v, int w, int h, String name) throws Exception {
        for (int i = 0; i < 3; i++) { v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)); v.layout(0, 0, w, h); shadowOf(Looper.getMainLooper()).idle(); }
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); v.draw(new Canvas(b));
        if (name != null) Books591Test.save(b, name);
        return b;
    }

    @Test public void timesFollowTheLengthOfTheSongAndTheVersesTapped() {
        LyricFlow f = new LyricFlow(TEXT, "06 Nada sem Ti", "Coro de Teste");
        assertEquals("sem título, artista nem etiquetas", 6, f.lines.size()); assertEquals("Se não fosse o Senhor", f.lines.get(0));
        long[] t = f.times(240000);
        for (int i = 1; i < t.length; i++) assertTrue(t[i] > t[i - 1]);
        assertTrue(t[0] > 5000 && t[5] < 226000); assertTrue("pausa entre estrofes", t[3] - t[2] > t[2] - t[1]);
        assertEquals(-1, LyricFlow.current(t, 0)); assertEquals(5, LyricFlow.current(t, 239000)); assertEquals(2, LyricFlow.current(t, t[2]));
        f.anchor(0, 30000); f.anchor(3, 100000); t = f.times(240000); assertEquals(30000, t[0]); assertEquals(100000, t[3]); assertTrue(t[1] > 30000 && t[2] < 100000);
        f.anchor(1, 120000); assertFalse("ponto contrariado sai", f.anchors.containsKey(3)); t = f.times(240000); for (int i = 1; i < t.length; i++) assertTrue(t[i] > t[i - 1]);
        f.anchor(5, 239900); t = f.times(240000); assertEquals(239900, t[5]);
        LyricFlow g = new LyricFlow(TEXT, "06 Nada sem Ti", "Coro de Teste"); g.restore(f.save()); assertEquals(f.anchors, g.anchors);
        LyricFlow other = new LyricFlow("outra\nletra", "", ""); other.restore(f.save()); assertTrue(other.anchors.isEmpty()); g.restore("lixo,a:b"); g.restore(g.lines.hashCode() + ",a:b"); assertTrue(g.anchors.isEmpty());
        assertEquals(0, new LyricFlow("", "", "").times(1000).length); assertEquals(0, new LyricFlow("a\nb", "", "").times(0)[1]);
    }

    @Test public void plainLyricsLightUpVerseByVerseWithoutACardOrTools() throws Exception {
        MediaActivity a = player("Musica.mp3", "audio/mpeg"); a.titleView.setText("Nada sem Ti"); a.showPage(MediaActivity.LYRICS);
        a.showLyricsResult(Lyrics.result("Se não fosse o Senhor\nQue sempre esteve ao meu lado\nO inimigo teria vencido\nAs águas teriam passado por cima de mim\n\nNada sou sem Ti\nNada tenho sem Ti\nTu és a minha força e a minha canção", "Copiada da internet"));
        assertNull("sem cartão", a.lyricsPanel.getBackground()); assertEquals(7, a.lyricViews.size());
        String labels = BooksToolsTest.labels(a.lyricsPanel); for (String s : new String[]{"Copiada da internet", "Transcrever", "Google", "Procurar online"}) assertFalse(s, labels.contains(s));
        View root = root(a); shot(root, 720, 1600, null);
        a.syncLyrics(60000, 200000, 1); int at = a.lyricIndex; assertTrue("" + at, at > 0 && at < 6); assertTrue(a.lyricViews.get(at).current);
        idle(900); shot(root, 720, 1600, "letra-ritmo");
        a.syncLyrics(a.lyricTimes[at + 1], 200000, 1); assertEquals(at + 1, a.lyricIndex); assertFalse(a.lyricViews.get(at).current); idle(200); shot(root, 720, 1600, "letra-passagem"); idle(900);
        LyricLine now = a.lyricViews.get(at + 1); assertEquals(1f, now.getScaleX(), .001f); assertEquals(LyricLine.REST, a.lyricViews.get(at).getScaleX(), .001f); assertEquals(0f, a.lyricViews.get(at).glow, .001f); assertTrue(now.getPaint().getShader() == null);
        assertFalse(a.lyricViews.get(at).performClick() && a.lyricFlow == null);
        a.lyricOptions.performClick(); View panel = UiPanel.open.get(a).iterator().next().root; labels = BooksToolsTest.labels(panel);
        for (String s : new String[]{"Copiada da internet", "Transcrever com IA", "Procurar online", "Procurar no Google", "Colar letra copiada", "Copiar letra", "Editar letra", "Ver a letra toda, parada"}) assertTrue(s, labels.contains(s));
        shot(panel, 672, 1300, "letra-opcoes"); UiPanel.dismissAll(a);
        app.getSharedPreferences("lyrics", 0).edit().putBoolean("still", true).apply(); a.showLyricsResult(a.lyrics); assertTrue(a.lyricViews.isEmpty()); assertTrue(BooksToolsTest.labels(a.lyricsPanel).contains("Nada tenho sem Ti"));
        a.showLyricsResult(new Lyrics.Result()); shot(root, 720, 1600, "letra-sem"); a.showPage(MediaActivity.COVER); shot(root, 720, 1600, "capa");
    }

    @Test public void videoButtonsShrinkInsteadOfBeingCut() throws Exception {
        List<MediaQueue.Item> q = new ArrayList<>(); for (int i = 0; i < 3; i++) q.add(new MediaQueue.Item("content://seeky.none/v" + i, "V" + i, "", "", 0)); MediaQueue.set(app, q, 0);
        /* a orientação do telemóvel continua «ao alto»: só o tamanho da janela diz que está deitado */
        MediaActivity a = player("Culto.mp4", "video/mp4"); View root = root(a); assertEquals(Configuration.ORIENTATION_PORTRAIT, a.getResources().getConfiguration().orientation);
        for (int[] s : new int[][]{{1600, 720}, {1280, 560}, {1100, 440}, {720, 1600}, {720, 760}}) {
            shot(root, s[0], s[1], "video-" + s[0] + "x" + s[1]); String size = s[0] + "x" + s[1];
            assertEquals(size, s[0] > s[1] ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL, ((LinearLayout) a.videoActions.getChildAt(0)).getOrientation());
            assertEquals(5, a.videoCenter.getChildCount());
            for (int i = 0; i < 5; i++) { View b = a.videoCenter.getChildAt(i); assertEquals("redondo " + size, b.getWidth(), b.getHeight()); assertTrue(size + " cortado: " + b.getTop() + "–" + b.getBottom() + " em " + a.videoCenter.getHeight(), b.getTop() >= 0 && b.getBottom() <= a.videoCenter.getHeight() && b.getLeft() >= 0 && b.getRight() <= a.videoCenter.getWidth()); }
        }
    }

    @Test public void theLensShadowFadesInsideTheButton() throws Exception {
        for (String theme : new String[]{"Glaciar", "Ardósia"}) {
            app.getSharedPreferences("seeky", 0).edit().putString("theme", theme).commit(); Activity x = Robolectric.buildActivity(Activity.class).setup().get();
            GlassDrawable g = new GlassDrawable(x, false, true, -1).contained(); g.setBounds(0, 0, 124, 124); Bitmap b = Bitmap.createBitmap(124, 124, Bitmap.Config.ARGB_8888); g.draw(new Canvas(b));
            for (int i = 0; i < 124; i++) for (int[] p : new int[][]{{i, 0}, {0, i}, {123, i}, {i, 123}}) assertTrue(theme + " borda visível em " + p[0] + "," + p[1], Color.alpha(b.getPixel(p[0], p[1])) < 28);
            assertEquals("cantos vazios", 0, Color.alpha(b.getPixel(8, 8))); assertTrue(Color.alpha(b.getPixel(62, 62)) > 240);
        }
    }

    @Test public void theVerseLightsUpFromLeftToRightAcrossItsLines() throws Exception {
        Activity x = Robolectric.buildActivity(Activity.class).setup().get(); LyricLine v = new LyricLine(x, "Tu és a minha força e a minha canção em cada manhã que nasce", 24, 0xff101010);
        v.place(0, false, false); int w = 620; v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED); v.layout(0, 0, w, v.getMeasuredHeight()); assertTrue(v.getLayout().getLineCount() >= 2);
        int before = 0; int[] halves = null;
        for (float f : new float[]{0, .25f, .5f, 1}) { v.sing(f, 0); v.from = f; Bitmap b = Bitmap.createBitmap(w, v.getHeight(), Bitmap.Config.ARGB_8888); Canvas k = new Canvas(b); k.drawColor(-1); v.draw(k); int dark = 0; int[] h = new int[2]; for (int yy = 0; yy < b.getHeight(); yy++) for (int xx = 0; xx < w; xx++) if (Color.red(b.getPixel(xx, yy)) < 60) { dark++; if (yy < v.getLayout().getLineBottom(0)) h[xx * 2 / w]++; } assertTrue("" + f + " " + dark + " " + before, f == 0 ? dark == 0 : dark > before); before = dark; if (f == .25f) halves = h; if (f == .5f) Books591Test.save(b, "verso-meio"); }
        assertTrue("começa pela esquerda", halves[0] > halves[1] * 2); assertNull(v.getPaint().getShader());
        v.sing(.5f, 0); v.sing(.46f, 0); assertEquals("não recua", .5f, v.sung(), .001f); v.sing(.1f, 0); assertEquals("mas segue quem anda para trás na música", .1f, v.sung(), .001f);
    }

    @Test public void thePlayerHasNoFramesAndNoBackgroundMessage() throws Exception {
        MediaActivity a = player("Musica.mp3", "audio/mpeg"); View root = root(a);
        assertTrue(((GlassNav) a.segments.getChildAt(0)).bare); assertNull(((View) a.play.getParent()).getBackground());
        assertNull(((View) a.speedChip.getParent().getParent()).getBackground()); assertFalse(a.lyricOptions.getBackground() instanceof GlassDrawable);
        MediaPlaybackService s = Robolectric.buildService(MediaPlaybackService.class).create().get(); a.service = s; s.ready = true; s.error = ""; a.tick.run();
        assertEquals(View.INVISIBLE, a.status.getVisibility()); assertEquals("", a.status.getText().toString()); assertFalse(BooksToolsTest.labels(root).contains("segundo plano"));
        s.error = "Não foi possível reproduzir."; a.tick.run(); assertEquals(View.VISIBLE, a.status.getVisibility()); a.service = null;
        EditText e = new EditText(a); e.setHint("Pesquisar"); e.setBackground(new SearchLine(a, true)); e.setPadding(64, 24, 8, 24); shot(e, 600, 96, "pesquisa-fio");
        Bitmap b = Bitmap.createBitmap(600, 96, Bitmap.Config.ARGB_8888); SearchLine l = new SearchLine(a, false); l.setBounds(0, 0, 600, 96); l.draw(new Canvas(b)); assertEquals("sem moldura", 0, Color.alpha(b.getPixel(0, 40))); assertEquals(0, Color.alpha(b.getPixel(300, 0))); assertTrue(Color.alpha(b.getPixel(300, 95)) > 40);
    }

    /** Toque real (baixar e levantar o dedo) no centro da vista, com uma actualização do leitor pelo meio. */
    static void tap(Activity a, View v, Runnable between) {
        int[] at = new int[2], base = new int[2]; View decor = a.getWindow().getDecorView(); v.getLocationInWindow(at); decor.getLocationInWindow(base);
        float x = at[0] - base[0] + v.getWidth() / 2f, y = at[1] - base[1] + v.getHeight() / 2f; long now = android.os.SystemClock.uptimeMillis();
        MotionEvent down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, x, y, 0); decor.dispatchTouchEvent(down); idle(130);
        if (between != null) { between.run(); idle(20); }
        MotionEvent up = MotionEvent.obtain(now, now + 150, MotionEvent.ACTION_UP, x, y, 0); decor.dispatchTouchEvent(up); idle(50);
    }
    static View described(View v, String text) {
        if (v.isShown() && text.contentEquals(v.getContentDescription() == null ? "" : v.getContentDescription())) return v;
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) { View f = described(((ViewGroup) v).getChildAt(i), text); if (f != null) return f; }
        return null;
    }
    static void opens(Activity a, String button, Runnable between) { View b = described(a.getWindow().getDecorView(), button); assertNotNull(button, b); tap(a, b, between); boolean ok = UiPanel.open.containsKey(a); UiPanel.dismissAll(a); assertTrue(button + " não abriu", ok); }

    @Test public void theThreeDotsOpenWithARealTouchWhilePlaying() throws Exception {
        MediaActivity a = player("Musica.mp3", "audio/mpeg"); MediaPlaybackService s = Robolectric.buildService(MediaPlaybackService.class).create().get(); s.ready = true; s.playing = true; a.service = s;
        StringBuilder bad = new StringBuilder();
        for (int page : new int[]{MediaActivity.COVER, MediaActivity.LYRICS, MediaActivity.QUEUE}) { a.showPage(page); idle(300); for (String b : page == MediaActivity.LYRICS ? new String[]{"Mais opções", "Opções da letra"} : new String[]{"Mais opções"}) try { opens(a, b, () -> a.tick.run()); } catch (Throwable e) { bad.append(page).append(b).append(e).append('\n'); } }
        a.service = null; assertEquals("", bad.toString());
    }

    @Test public void theThreeDotsOfEverySongOpenWhilePlaying() throws Exception {
        MediaLibrary db = new MediaLibrary(app); List<MediaQueue.Item> q = new ArrayList<>();
        for (int i = 0; i < 60; i++) { android.content.ContentValues v = new android.content.ContentValues(); String u = "content://seeky.none/m" + i; v.put("uri", u); v.put("kind", "audio"); v.put("title", String.format("Faixa %02d", i)); v.put("artist", "Coro"); db.getWritableDatabase().insertOrThrow("tracks", null, v); q.add(new MediaQueue.Item(u, "Faixa " + i, "Coro", "", 1000)); }
        db.close(); app.getSharedPreferences("media_library", 0).edit().putBoolean("auto_audio", false).commit(); MediaQueue.set(app, q, 40);
        ActivityController<LibraryActivity> lc = Robolectric.buildActivity(LibraryActivity.class, new Intent(app, LibraryActivity.class).putExtra("kind", "audio")); LibraryActivity a = lc.setup().get();
        a.tab = "Faixas"; a.load(); for (int i = 0; i < 200 && a.rows.size() < 60; i++) { Thread.sleep(20); idle(20); } assertEquals(60, a.rows.size()); idle(100);
        MediaPlaybackService s = Robolectric.buildService(MediaPlaybackService.class).create().get(); s.uri = Uri.parse("content://seeky.none/m40"); s.title = "Faixa 40"; s.playing = true; a.service = s; a.refreshMini(); a.work.submit(() -> {}).get(); idle(100);
        for (Runnable r : new Runnable[]{null, a::refreshMini}) { opens(a, "Mais opções", r); opens(a, "Opções", r); }
        for (Runnable r : new Runnable[]{null, a::refreshMini}) { MediaQueue.set(app, q, 40); while (shadowOf(a).getNextStartedActivity() != null) {} View row = a.list.getChildAt(3); tap(a, ((ViewGroup) row).getChildAt(1), r); assertEquals("tocar na linha põe a música a tocar", "content://seeky.none/m3", MediaQueue.current().uri); assertNotNull(shadowOf(a).getNextStartedActivity()); } MediaQueue.set(app, q, 40);
        assertTrue("deslocação rápida mantém-se", a.list.isFastScrollEnabled());
        assertEquals("fora de vista: aparece o botão", View.VISIBLE, a.locate.getVisibility());
        View content = ((ViewGroup) a.findViewById(android.R.id.content)).getChildAt(0); Bitmap b = Bitmap.createBitmap(content.getWidth(), content.getHeight(), Bitmap.Config.ARGB_8888); content.draw(new Canvas(b)); Books591Test.save(b, "592-ir-antes");
        tap(a, a.locate, null); idle(100); int first = a.list.getFirstVisiblePosition(); assertTrue("" + first, first > 20 && first <= 40 && a.list.getLastVisiblePosition() >= 40); assertEquals(View.GONE, a.locate.getVisibility());
        b = Bitmap.createBitmap(content.getWidth(), content.getHeight(), Bitmap.Config.ARGB_8888); content.draw(new Canvas(b)); Books591Test.save(b, "592-ir-depois");
        /* noutro separador e com uma pesquisa aberta */
        a.tab = "Artistas"; a.search.setVisibility(View.VISIBLE); a.search.setText("nada"); idle(400); for (int i = 0; i < 100 && !a.rows.isEmpty(); i++) { Thread.sleep(20); idle(20); }
        a.locate(); for (int i = 0; i < 200 && a.rows.size() < 60; i++) { Thread.sleep(20); idle(20); } idle(200);
        assertEquals("Faixas", a.tab); assertEquals("", a.query); first = a.list.getFirstVisiblePosition(); assertTrue("" + first, first <= 40 && a.list.getLastVisiblePosition() >= 40);
        a.list.setSelection(0); idle(100); assertEquals(View.VISIBLE, a.locate.getVisibility()); s.uri = Uri.parse("content://seeky.none/fora"); a.refreshMini(); a.work.submit(() -> {}).get(); idle(100); assertEquals("fora da biblioteca não se procura", View.GONE, a.locate.getVisibility());
        a.service = null; lc.pause().stop().destroy();
    }
}
