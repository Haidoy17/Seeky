package mz.bam.seeky.android;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

/** 5.101: capa sem quadrado, letra legível, equalizador que diz o que faz, notas sem barras e versículos no Flash. */
@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 33, qualifiers = "w360dp-h800dp-xhdpi", application = Application.class, shadows = {ReferenceDesign5150Test.LocalStorage.class})
@LooperMode(LooperMode.Mode.PAUSED)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Music5101Test {
    Application app;
    final List<ActivityController<?>> open = new ArrayList<>();

    @Before public void prepare() {
        app = RuntimeEnvironment.getApplication(); WorkspaceEpoch.value = 0; WorkspaceEpoch.restoring = false;
        app.getSharedPreferences("lyrics", 0).edit().clear().commit(); app.getSharedPreferences("audio_fx", 0).edit().clear().commit();
        app.getSharedPreferences("seeky", 0).edit().clear().putString("theme", AppPalette.QUARTZ).commit(); Lyrics.setOnline(app, false);
        List<MediaQueue.Item> q = new ArrayList<>(); for (int i = 1; i < 9; i++) q.add(new MediaQueue.Item("content://seeky.none/" + i + ".mp3", "Faixa " + i, "Coro de Teste", "", 0)); MediaQueue.set(app, q, 0);
    }
    @After public void close() { for (ActivityController<?> c : open) c.pause().stop().destroy(); AudioEffects.release(); }
    static void idle(int ms) { shadowOf(Looper.getMainLooper()).idleFor(ms, TimeUnit.MILLISECONDS); }
    MediaActivity player() throws Exception {
        ActivityController<MediaActivity> c = Robolectric.buildActivity(MediaActivity.class, new Intent(app, MediaActivity.class).setDataAndType(Uri.parse("content://seeky.none/1.mp3"), "audio/mpeg").putExtra("name", "06 Nada sem Ti - gravação completa ao vivo.mp3"));
        open.add(c); MediaActivity a = c.setup().get(); for (int i = 0; i < 200 && a.lyrics == null; i++) { Thread.sleep(20); idle(10); } return a;
    }
    static Bitmap cover(int w, int h, boolean bright) {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); Canvas c = new Canvas(b); Paint p = new Paint(1);
        p.setShader(new LinearGradient(0, 0, w, h, bright ? new int[]{0xfffdf6e3, 0xffffd9a0, 0xfff7b7a3} : new int[]{0xff3a1c71, 0xffd76d77, 0xffffaf7b}, null, Shader.TileMode.CLAMP)); c.drawRect(0, 0, w, h, p); p.setShader(null);
        p.setColor(0x55ffffff); for (int i = 0; i < 6; i++) c.drawCircle(w * (.15f + .14f * i), h * .45f, h * (.1f + .03f * i), p);
        p.setColor(bright ? 0xff40302a : 0xffffffff); p.setTextSize(h * .1f); p.setTextAlign(Paint.Align.CENTER); p.setTypeface(Typeface.DEFAULT_BOLD); c.drawText("NADA SEM TI", w / 2f, h * .8f, p); return b;
    }
    static void wear(MediaActivity a, Bitmap b) { a.art.show(b); a.art.setAlpha(1); a.scene.set(b); idle(400); }

    @Test public void theCoverIsWholeAndMeltsIntoTheScreen() throws Exception {
        MediaActivity a = player(); View root = Player591Test.root(a); a.titleView.setText("06 Nada sem Ti complete"); a.subtitleView.setText("Coro de Teste");
        Player591Test.shot(root, 720, 1600, "5101-capa-disco");
        for (boolean bright : new boolean[]{false, true}) { wear(a, cover(800, 800, bright)); Player591Test.shot(root, 720, 1600, "5101-capa-" + (bright ? "clara" : "escura")); }
        wear(a, cover(1280, 720, false)); Player591Test.shot(root, 720, 1600, "5101-capa-larga");
        wear(a, cover(800, 800, false)); Player591Test.shot(root, 720, 1240, "5101-capa-baixo");
        assertEquals("a toda a largura", 720, a.art.getWidth());
        RectF r = new RectF(); CoverArt.fit(720, 800, 1280, 720, r); assertEquals(new RectF(0, 197.5f, 720, 602.5f), r); CoverArt.fit(720, 600, 500, 500, r); assertEquals(new RectF(60, 0, 660, 600), r);
        /* as bordas de cima e de baixo desfazem-se; o meio fica inteiro */
        wear(a, cover(800, 800, false)); a.art.layout(0, 0, 720, 800); Bitmap b = Bitmap.createBitmap(720, 800, Bitmap.Config.ARGB_8888); a.art.draw(new Canvas(b));
        assertTrue(Color.alpha(b.getPixel(360, 41)) < 20); assertTrue(Color.alpha(b.getPixel(360, 758)) < 20); assertEquals(255, Color.alpha(b.getPixel(360, 400))); assertEquals(255, Color.alpha(b.getPixel(2, 400)));
    }

    @Test public void everyCoverLeavesTheTextReadable() {
        for (String theme : new String[]{AppPalette.QUARTZ, AppPalette.NEON, AppPalette.ICE, "Claro", "Escuro"}) {
            app.getSharedPreferences("seeky", 0).edit().putString("theme", theme).commit(); AppPalette p = CoverArt.night(app); assertFalse(theme, p.light);
            assertTrue(theme, AppPalette.contrast(p.accent, p.bg) >= 4.5 && AppPalette.contrast(p.muted, p.bg) >= 4.5);
            for (int color : new int[]{0xffffffff, 0xffffff00, 0xff000000, 0xff00ff00, 0xffff2020}) {
                Bitmap b = Bitmap.createBitmap(300, 300, Bitmap.Config.ARGB_8888); b.eraseColor(color); CoverArt.Scene s = new CoverArt.Scene(p); s.set(b); s.setBounds(0, 0, 72, 160);
                Bitmap out = Bitmap.createBitmap(72, 160, Bitmap.Config.ARGB_8888); s.draw(new Canvas(out));
                for (int y : new int[]{0, 40, 80, 159}) assertTrue(theme + " " + Integer.toHexString(color) + " " + y, AppPalette.contrast(p.muted, out.getPixel(36, y)) >= 4.3);
            }
        }
    }

    @Test public void lyricsStayReadableAndNothingFloatsOverThem() throws Exception {
        MediaActivity a = player(); View root = Player591Test.root(a); a.titleView.setText("Nada sem Ti"); a.showPage(MediaActivity.LYRICS);
        a.showLyricsResult(Lyrics.result("Se não fosse o Senhor\nQue sempre esteve ao meu lado\nO inimigo teria vencido a batalha\nAs águas teriam passado por cima de mim\n\nNada sou sem Ti\nNada tenho sem Ti\nTu és a minha força e a minha canção", "Copiada da internet"));
        wear(a, cover(800, 800, false)); Player591Test.shot(root, 720, 1600, null);
        a.syncLyrics(100000, 200000, 1); idle(900); a.syncLyrics(100000, 200000, 1); Player591Test.shot(root, 720, 1600, null); a.syncLyrics(101200, 200000, 0); a.toast("Ritmo acertado por este verso."); Player591Test.shot(root, 720, 1600, "5101-letra");
        assertEquals(View.VISIBLE, a.hint.getVisibility()); assertSame("dentro da zona da letra, longe dos botões", a.stage, a.hint.getParent());
        assertFalse("as opções não ficam por cima dos versos", Screens590Test.all(a.lyricsPanel).contains(a.lyricOptions)); assertEquals(View.VISIBLE, a.lyricOptions.getVisibility());
        idle(4000); assertEquals(View.GONE, a.hint.getVisibility());
        a.showPage(MediaActivity.QUEUE); idle(600); Player591Test.shot(root, 720, 1600, "5101-fila"); assertEquals(View.GONE, a.lyricOptions.getVisibility());
        for (int d = -4; d < 5; d++) assertTrue("" + d, LyricLine.dimFor(d, false) >= .25f);
        assertEquals("Dr Tumi", MediaActivity.join("Dr Tumi", "dr tumi")); assertEquals("A · B", MediaActivity.join("A", "B"));
    }

    @Test public void theButtonNamesNeverLoseTheirLastLetter() throws Exception {
        MediaActivity a = player(); View root = Player591Test.root(a);
        for (int w : new int[]{560, 640, 720, 822}) {
            Player591Test.shot(root, w, 1600, "5101-nomes-" + w); int seen = 0;
            for (View v : Screens590Test.all(root)) if (v instanceof TextView && Arrays.asList("Equalizador", "Velocidade", "Temporizador", "Partilhar").contains(((TextView) v).getText().toString())) {
                TextView t = (TextView) v; seen++; assertTrue(w + " " + t.getText(), t.getLayout().getLineWidth(0) <= t.getWidth() && t.getLayout().getEllipsisCount(0) == 0); assertFalse("medir não pede nova disposição", t.isLayoutRequested());
            }
            assertEquals(4, seen);
        }
    }

    // ---- equalizador ----

    @Test public void theCurveGoesThroughEveryBandAndNeverOvershoots() {
        for (float[] g : AudioEffects.PRESETS.values()) {
            for (int i = 0; i < 10; i++) assertEquals(g[i], AudioEffects.response(g, AudioEffects.FREQ[i]), .001f);
            for (int i = 0; i < 9; i++) for (int k = 1; k < 10; k++) { float f = AudioEffects.FREQ[i] + (AudioEffects.FREQ[i + 1] - AudioEffects.FREQ[i]) * k / 10f, v = AudioEffects.response(g, f); assertTrue(v >= Math.min(g[i], g[i + 1]) - .001f && v <= Math.max(g[i], g[i + 1]) + .001f); }
        }
        float before = 0; for (int i = 0; i < AudioEffects.BANDS; i++) { assertTrue(AudioEffects.edge(i) > before); before = AudioEffects.edge(i); } assertEquals(20000f, before, .1f);
        float[] fine = AudioEffects.fine(AudioEffects.PRESETS.get("Graves")); assertEquals(6f, fine[0], .01f); assertEquals(0f, fine[19], .01f);
        for (int i = 1; i < fine.length; i++) assertTrue("sem degraus: " + (fine[i] - fine[i - 1]), Math.abs(fine[i] - fine[i - 1]) < 1.3f);
    }

    @Test public void boostingMakesRoomSoTheBeatIsNotCrushed() {
        AudioEffects.Settings s = new AudioEffects.Settings(); assertEquals(0f, AudioEffects.room(s), .001f);
        s.gains = AudioEffects.PRESETS.get("Graves").clone(); assertEquals(-3.6f, AudioEffects.room(s), .001f);
        s.bass = 100; assertEquals(-9f, AudioEffects.room(s), .001f); s.level = false; assertEquals(0f, AudioEffects.room(s), .001f);
        s = new AudioEffects.Settings(); Arrays.fill(s.gains, -6); assertEquals("cortar não precisa de espaço", 0f, AudioEffects.room(s), .001f);
        s.level = false; AudioEffects.store(app, s); assertFalse(AudioEffects.load(app).level);
        AudioEffects.saveCustom(app, "Carro", s.gains); AudioEffects.removeCustom(app, "Carro"); assertTrue(AudioEffects.custom(app).isEmpty());
    }

    @Test public void theBarsFollowTheSpectrum() {
        byte[] fft = new byte[2048]; float[] out = new float[10]; SoundLevels.levels(fft, 44100, out); for (float v : out) assertEquals(0, v, 0);
        int k = Math.round(1000f * 2048 / 44100); fft[2 * k] = 100; SoundLevels.levels(fft, 44100, out); int best = 0; for (int i = 1; i < 10; i++) if (out[i] > out[best]) best = i; assertEquals("1 kHz", 5, best); assertTrue(out[5] > .9f && out[0] == 0);
        assertTrue(SoundLevels.follow(0, 1) > .6f); assertEquals("cai devagar", .955f, SoundLevels.follow(1, 0), .001f);
    }

    @Test public void touchingABandTurnsItOnAndTheDotStaysUnderTheFinger() throws Exception {
        AudioEffects.Settings off = new AudioEffects.Settings(); off.enabled = false; off.gains = AudioEffects.PRESETS.get("Graves").clone(); off.preset = "Graves"; off.preamp = 7; AudioEffects.store(app, off);
        ActivityController<EqualizerActivity> c = Robolectric.buildActivity(EqualizerActivity.class); open.add(c); EqualizerActivity a = c.setup().get(); idle(100);
        View root = ((ViewGroup) a.findViewById(android.R.id.content)).getChildAt(0); ((ViewGroup) root.getParent()).removeView(root);
        Player591Test.shot(root, 720, 1600, "5101-eq-desligado"); assertTrue(a.eq.getAlpha() < 1);
        EqualizerActivity.EqView v = a.eq; float x = v.column(2), y = v.y(9);
        MotionEvent down = MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, x, y, 0); assertTrue(v.dispatchTouchEvent(down));
        assertTrue("liga-se ao mexer", a.s.enabled && a.power.isChecked()); assertEquals(1f, v.getAlpha(), 0); assertEquals(9f, AudioEffects.effective(a.s)[2], .3f); assertEquals("Personalizado", a.s.preset);
        Player591Test.shot(root, 720, 1600, "5101-eq-arrastar");
        v.dispatchTouchEvent(MotionEvent.obtain(0, 50, MotionEvent.ACTION_UP, x, y, 0));
        /* com o botão dos graves a meio, o ponto continua onde o dedo o pôs */
        ((EqualizerActivity.Knob) a.knobs.getChildAt(0)).set(50); v.set(0, 3); assertEquals(3f, AudioEffects.effective(a.s)[0], .01f);
        idle(200); EqualizerActivity.WORK.submit(() -> {}).get(5, TimeUnit.SECONDS); assertEquals(50, AudioEffects.load(app).bass); assertTrue(AudioEffects.load(app).enabled);
        TextView rock = (TextView) VoiceToolsTest.findText(root, "Rock"); rock.performClick(); idle(200);
        System.arraycopy(new float[]{.9f, .8f, .72f, .6f, .55f, .62f, .5f, .4f, .3f, .2f}, 0, a.levels.bars, 0, 10);
        Player591Test.shot(root, 720, 2300, "5101-eq");
        assertTrue(BooksToolsTest.labels(root).contains("Pré-amplificação"));
    }

    // ---- notas ----

    @Test public void aTableInANoteIsReadWithoutBars() throws Exception {
        String empty = NotepadText.tableText(Arrays.asList(Arrays.asList("", "", ""), Arrays.asList("", "", ""), Arrays.asList("", "", "")));
        assertArrayEquals(new int[]{3, 3}, NotepadText.tableSize(empty)); assertFalse(NotepadText.plain(empty).contains("|")); assertEquals("", NotepadText.plain(empty).trim()); assertEquals("Nota sem título", NotepadText.title("", empty));
        String full = "Escala\n| Nome | Dia |\n|---|---|\n| **Ana** |  |\n| Rui | Sábado |\nFim"; assertEquals("Escala\nNome · Dia\nAna\nRui · Sábado\nFim", NotepadText.plain(full).trim()); assertEquals("Nome · Dia", NotepadText.title("", full.substring(7))); assertNull(NotepadText.tableSize("a | b\nc"));
        assertArrayEquals(new int[]{3, 2}, NotepadText.tableSize(full));
        app.getSharedPreferences("notepad", 0).edit().clear().commit();
        for (String[] t : new String[][]{{"Imagem", empty}, {"Escala", full.substring(7)}, {"Texto", "Uma nota normal"}}) { NotepadStore.Note n = new NotepadStore.Note(); n.title = t[0]; n.body = t[1]; NotepadStore.save(app, n); }
        ActivityController<NotepadActivity> c = Robolectric.buildActivity(NotepadActivity.class); open.add(c); NotepadActivity a = c.get(); a.setTheme(android.R.style.Theme_Material_NoActionBar); c.setup(); for (int i = 0; i < 20; i++) { Thread.sleep(15); idle(30); }
        String labels = BooksToolsTest.labels(a.getWindow().getDecorView()); assertFalse(labels, labels.contains("|") || labels.contains("---")); assertTrue(labels, labels.contains("Tabela · 3 linhas × 3 colunas") && labels.contains("Nome · Dia"));
        Player591Test.shot(((ViewGroup) a.findViewById(android.R.id.content)).getChildAt(0), 720, 1600, "5101-notas");
    }

    // ---- Flash ----

    @Test public void theFlashFindsVersesFromShortAndLongSnippets() throws Exception {
        BibleFinder.forget();
        try (PlusStore db = new PlusStore(app)) {
            db.getWritableDatabase().delete("bible_verses", null, null); db.getWritableDatabase().delete("bible_sources", null, null); long id = db.save("bible_sources", StudyStore.values("title", "Almeida Teste", "created", 1));
            String[][] v = {{"João", "3", "16", "Porque Deus amou o mundo de tal maneira que deu o seu Filho unigénito, para que todo aquele que nele crê não pereça."}, {"João", "14", "6", "Disse-lhe Jesus: Eu sou o caminho, e a verdade, e a vida."}, {"Salmos", "23", "1", "O Senhor é o meu pastor; nada me faltará."}, {"Salmos", "100", "3", "Sabei que o Senhor é Deus; somos povo seu e ovelhas do seu pasto."}};
            for (String[] x : v) db.save("bible_verses", StudyStore.values("source", id, "book", x[0], "chapter", Integer.parseInt(x[1]), "verse", Integer.parseInt(x[2]), "value", x[3]));
        }
        FlashPanelView p = new FlashPanelView(app, new FlashPanelView.Actions() { public void close() {} public void open() {} public void stop() {} public void mode(boolean f) {} public void folders() {} public void category(String c) {} });
        ActivityController<Activity> host = Robolectric.buildActivity(Activity.class).setup(); open.add(host); host.get().setContentView(p);
        List<Intent> sent = new ArrayList<>();
        search(p, "Deus amou o mundo de tal maneira", sent); String text = BooksToolsTest.labels(p.passages); assertTrue(text, text.contains("João 3:16") && text.contains("Passagens parecidas")); save(p, "5101-flash-frase");
        click(p.passages, "Passagens parecidas"); assertEquals("Deus amou o mundo de tal maneira", sent.get(0).getStringExtra("lookup"));
        search(p, "pastor", sent); text = BooksToolsTest.labels(p.passages); assertTrue(text, text.contains("Versículos com estas palavras") && text.contains("Salmos 23:1")); assertEquals("uma só linha: os ficheiros continuam à vista", 1, p.passages.getChildCount()); save(p, "5101-flash-palavra");
        p.passages.getChildAt(0).performClick(); assertEquals("pastor", sent.get(1).getStringExtra("lookup"));
        for (String name : new String[]{"relatorio.pdf", "IMG_2024", "zzz", "a", "", "pastor.docx"}) { search(p, name, sent); assertEquals(name, 0, p.passages.getChildCount()); assertEquals(name, name.equals("zzz") ? "zzz" : "", FlashPassages.typed(name)); }
        assertEquals("pastor", FlashPassages.typed(" pastor ")); assertEquals("João 3:16", FlashPassages.typed("João 3:16"));
    }
    void search(FlashPanelView p, String q, List<Intent> sent) throws Exception { p.input.setText(q); FlashPassages.update(app, p, q, sent::add); for (int i = 0; i < 4; i++) { FlashPassages.WORK.submit(() -> {}).get(20, TimeUnit.SECONDS); idle(20); } }
    static void click(View v, String d) { for (View x : Screens590Test.all(v)) if (d.contentEquals(x.getContentDescription() == null ? "" : x.getContentDescription())) { x.performClick(); return; } fail(d); }
    static void save(View v, String name) throws Exception { Player591Test.shot(v, 660, 1000, name); }

    @Test public void theLibraryFitsItsLabels() throws Exception {
        ActivityController<LibraryActivity> c = Robolectric.buildActivity(LibraryActivity.class); open.add(c); LibraryActivity a = c.setup().get(); idle(200);
        assertEquals("95 faixas\n28\u00a0h\u00a022\u00a0min", a.twoLines("95 faixas · 28 h 22 min").toString()); assertEquals("8 álbuns", a.twoLines("8 álbuns").toString());
        View row = a.periods(); row.measure(View.MeasureSpec.makeMeasureSpec(720, View.MeasureSpec.EXACTLY), 0); row.layout(0, 0, 720, row.getMeasuredHeight());
        for (int i = 0; i < 4; i++) { TextView t = (TextView) ((ViewGroup) row).getChildAt(i); assertTrue(t.getText() + " cortado", t.getLayout().getLineCount() == 1 && t.getLayout().getLineWidth(0) <= t.getWidth()); assertEquals(MediaLibrary.PERIODS[i], t.getContentDescription().toString()); }
        a.rows.clear(); a.adapter.notifyDataSetChanged();
    }
}
