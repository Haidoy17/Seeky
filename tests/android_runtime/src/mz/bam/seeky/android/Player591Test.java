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
}
