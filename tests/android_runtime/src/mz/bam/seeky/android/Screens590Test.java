package mz.bam.seeky.android;

import android.app.Activity;
import android.app.Application;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.*;
import android.net.Uri;
import android.os.Looper;
import android.text.Spanned;
import android.view.*;
import android.widget.*;
import java.io.FileOutputStream;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

/** 5.90: nothing under the clock on Android 15+, players that fit when the phone is turned, real tables in the notes, no cut shadows. */
@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 35, application = Application.class, qualifiers = "w360dp-h800dp-xhdpi", shadows = {ReferenceDesign5150Test.LocalStorage.class})
@LooperMode(LooperMode.Mode.PAUSED)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Screens590Test {
    static final int TOP = 32, BOTTOM = 48; // dp: hora e três botões
    final Application app = RuntimeEnvironment.getApplication();
    final List<ActivityController<?>> open = new ArrayList<>();
    @Before public void clean() { app.getSharedPreferences("seeky", 0).edit().putString("theme", AppPalette.SAGE).putBoolean("motion", false).putBoolean("onboarding_done", true).commit(); GlassNav.lastOf.clear(); UiSpacing.install(app); }
    @After public void close() { for (ActivityController<?> c : open) { try { UiDialog.dismissAll(c.get()); UiPanel.dismissAll(c.get()); c.pause().stop().destroy(); } catch (Exception ignored) {} } PlusUi.MAIN.removeCallbacksAndMessages(null); }

    void drain() throws Exception { for (int i = 0; i < 4; i++) { PlusUi.WORK.submit(() -> {}).get(20, TimeUnit.SECONDS); shadowOf(Looper.getMainLooper()).idleFor(300, TimeUnit.MILLISECONDS); } }
    <T extends Activity> T launch(Class<T> type, Intent i) throws Exception {
        ActivityController<T> c = Robolectric.buildActivity(type, i == null ? new Intent(app, type) : i);
        T a = c.get(); a.setTheme(android.R.style.Theme_Material_NoActionBar); c.create().start().resume().visible(); open.add(c); drain(); return a;
    }
    void settle(NotepadActivity n) throws Exception { for (int i = 0; i < 4; i++) { n.worker.submit(() -> {}).get(20, TimeUnit.SECONDS); drain(); } }
    static int px(View v, float dp) { return Math.round(dp * v.getResources().getDisplayMetrics().density); }
    /** Lays the whole window out at this size (dp) with the bars of a real phone. */
    FrameLayout stage(Activity a, int w, int h, int top, int bottom, int side, int ime) {
        FrameLayout c = a.findViewById(android.R.id.content);
        WindowInsets in = new WindowInsets.Builder().setInsets(WindowInsets.Type.statusBars(), android.graphics.Insets.of(0, px(c, top), 0, 0))
                .setInsets(WindowInsets.Type.navigationBars(), android.graphics.Insets.of(0, 0, 0, px(c, bottom))).setInsets(WindowInsets.Type.tappableElement(), android.graphics.Insets.of(0, 0, 0, bottom > 24 ? px(c, bottom) : 0))
                .setInsets(WindowInsets.Type.displayCutout(), android.graphics.Insets.of(px(c, side), 0, 0, 0)).setInsets(WindowInsets.Type.ime(), android.graphics.Insets.of(0, 0, 0, px(c, ime))).build();
        c.dispatchApplyWindowInsets(in);
        for (int i = 0; i < 2; i++) { c.measure(View.MeasureSpec.makeMeasureSpec(px(c, w), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(px(c, h), View.MeasureSpec.EXACTLY)); c.layout(0, 0, px(c, w), px(c, h)); shadowOf(Looper.getMainLooper()).idle(); }
        return c;
    }
    static void save(View v, String name) throws Exception {
        Bitmap b = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888); Canvas c = new Canvas(b); c.drawColor(0xff000000); v.draw(c);
        try (FileOutputStream out = new FileOutputStream(System.getProperty("seeky.screenshot") + "-590-" + name + ".png")) { b.compress(Bitmap.CompressFormat.PNG, 100, out); }
        b.recycle();
    }
    static int[] at(View v, View root) { int x = 0, y = 0; for (View k = v; k != root; k = (View) k.getParent()) { x += k.getLeft() - ((View) k.getParent()).getScrollX() + (int) k.getTranslationX(); y += k.getTop() - ((View) k.getParent()).getScrollY(); } return new int[]{x, y}; }
    static void inside(String what, View v, View root, int l, int t, int r, int b) {
        int[] p = at(v, root);
        assertTrue(what + " cabe inteiro: " + p[0] + "," + p[1] + " " + v.getWidth() + "x" + v.getHeight() + " em " + l + "," + t + "," + r + "," + b, v.getWidth() > 0 && v.getHeight() > 0 && p[0] >= l && p[1] >= t && p[0] + v.getWidth() <= r && p[1] + v.getHeight() <= b);
    }
    static List<View> all(View v) { List<View> out = new ArrayList<>(); out.add(v); if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) out.addAll(all(((ViewGroup) v).getChildAt(i))); return out; }

    @Test public void noScreenGoesUnderTheClockTheButtonsOrTheKeyboard() throws Exception {
        Class<?>[] types = {LibraryActivity.class, NotepadActivity.class, ScanActivity.class, StorageActivity.class, HighlightsActivity.class, BibleStudyActivity.class, BibleGameActivity.class, BibleReaderActivity.class, EqualizerActivity.class, AccountActivity.class, NaturalVoicesActivity.class, VoiceEnginesActivity.class, LibrarySearchActivity.class, LibraryBatchActivity.class, ToolsActivity.class, StudyAssistantActivity.class, MainActivity.class};
        for (Class<?> t : types) {
            Activity a;
            try { a = launch((Class<? extends Activity>) t, null); } catch (Exception | Error e) { throw new AssertionError(t.getSimpleName() + ": " + e, e); }
            if (a.isFinishing()) continue;
            FrameLayout c = stage(a, 360, 800, TOP, BOTTOM, 0, 0); int w = c.getWidth(), h = c.getHeight();
            for (int i = 0; i < c.getChildCount(); i++) inside(t.getSimpleName(), c.getChildAt(i), c, 0, px(c, TOP), w, h - px(c, BOTTOM));
            save(c, "ecra-" + t.getSimpleName());
            stage(a, 360, 800, TOP, BOTTOM, 0, 300);
            assertEquals(t.getSimpleName() + ": o teclado não tapa", h - px(c, 300), c.getChildAt(0).getBottom());
            stage(a, 800, 360, 0, 24, 36, 0);
            assertTrue(t.getSimpleName() + ": fora do recorte da câmara", c.getChildAt(0).getLeft() >= px(c, 36));
        }
    }

    @Test public void barsUseReadableSymbolsForTheirColour() {
        assertTrue(SystemBars.bright(0xffffffff)); assertFalse(SystemBars.bright(0xff101010));
        assertTrue(SystemBars.bright(0xfff1f2ec)); assertFalse(SystemBars.bright(0xff2f4a3c));
    }

    MediaActivity player(String name, String type) throws Exception { return launch(MediaActivity.class, new Intent(app, MediaActivity.class).setDataAndType(Uri.parse("content://seeky.none/" + name), type).putExtra("name", name)); }
    static final String[] SIZES = {"w640dp-h320dp-land-hdpi", "w720dp-h360dp-land-xhdpi", "w800dp-h360dp-land-xhdpi", "w915dp-h412dp-land-xxhdpi"};

    @Test public void videoControlsFitWhenThePhoneIsTurned() throws Exception {
        for (String size : SIZES) {
            RuntimeEnvironment.setQualifiers(size);
            MediaActivity a = player("Culto.mp4", "video/mp4"); Configuration k = a.getResources().getConfiguration();
            a.setOverlay(true); FrameLayout c = stage(a, k.screenWidthDp, k.screenHeightDp, 0, 0, 32, 0); drain(); stage(a, k.screenWidthDp, k.screenHeightDp, 0, 0, 32, 0);
            int top = at(a.videoTop, c)[1] + a.videoTop.getHeight(), bottom = at(a.videoBottom, c)[1];
            for (String d : new String[]{"Reproduzir"}) { View v = PageTurnTest.findDescription(c, d); assertNotNull(d, v); inside(size + " " + d, v, c, 0, top, c.getWidth(), bottom); }
            for (View v : all(a.videoActions)) if (v instanceof TextView) { TextView t = (TextView) v; inside(size + " " + t.getText(), v, c, 0, bottom, c.getWidth(), c.getHeight()); }
            save(c, "video-" + k.screenWidthDp + "x" + k.screenHeightDp);
        }
    }

    @Test public void musicPlayerIsRearrangedInLandscapeAndKeepsThePage() throws Exception {
        MediaActivity a = player("Graca.mp3", "audio/mpeg"); save(stage(a, 360, 800, TOP, BOTTOM, 0, 0), "musica-retrato");
        for (String size : SIZES) {
            RuntimeEnvironment.setQualifiers(size); a.getResources().updateConfiguration(app.getResources().getConfiguration(), app.getResources().getDisplayMetrics()); a.onConfigurationChanged(app.getResources().getConfiguration()); drain();
            Configuration k = app.getResources().getConfiguration(); FrameLayout c = stage(a, k.screenWidthDp, k.screenHeightDp, 24, 0, 32, 0);
            for (String d : new String[]{"Reproduzir", "Faixa anterior", "Faixa seguinte"}) inside(size + " " + d, PageTurnTest.findDescription(c, d), c, 0, px(c, 24), c.getWidth(), c.getHeight());
            assertTrue("a capa fica ao lado", at(a.stage, c)[0] + a.stage.getWidth() <= at((View) PageTurnTest.findDescription(c, "Reproduzir").getParent(), c)[0] + 1);
            save(c, "musica-" + k.screenWidthDp + "x" + k.screenHeightDp);
        }
    }

    NotepadActivity note(String body) throws Exception { NotepadActivity n = launch(NotepadActivity.class, new Intent(app, NotepadActivity.class).putExtra("new", true)); n.title.setText("Plano de estudo"); n.body.setText(body); n.styleNow(); return n; }

    @Test public void tablesAreTablesWhileWritingAndOpenAsCells() throws Exception {
        NotepadActivity n = note("Antes\n\n| Dia | Leitura | Feito |\n|---|---|---|\n| Segunda | Romanos 8, com calma e a tomar notas de tudo | sim |\n| Terça | Salmo 23 |   |\nDepois");
        FrameLayout c = stage(n, 360, 800, TOP, BOTTOM, 0, 0); n.styleNow();
        NotepadRender.TableRow[] rows = n.body.getText().getSpans(0, n.body.length(), NotepadRender.TableRow.class);
        assertEquals(4, rows.length);
        stage(n, 360, 800, TOP, BOTTOM, 0, 0); save(c, "nota-tabela");
        String before = n.body.getText().toString();
        n.editTable(before.indexOf("Romanos"), false); drain();
        TableSheet t = n.tableSheet; assertEquals(3, t.fields.size()); assertEquals("Romanos 8, com calma e a tomar notas de tudo", t.fields.get(1).get(1).getText().toString());
        View root = t.dialog.root; root.measure(View.MeasureSpec.makeMeasureSpec(px(root, 336), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(px(root, 460), View.MeasureSpec.EXACTLY)); root.layout(0, 0, root.getMeasuredWidth(), root.getMeasuredHeight()); save(root, "nota-celulas");
        t.fields.get(2).get(2).setText("a | meio"); t.resize(0); t.fields.get(3).get(0).setText("Quarta"); t.resize(2); t.save();
        String after = n.body.getText().toString();
        assertTrue(after, after.startsWith("Antes\n\n| Dia | Leitura | Feito |   |\n|---|---|---|---|\n") && after.contains("| a / meio |") && after.contains("| Quarta |") && after.endsWith("|\nDepois"));
        n.tool("undo"); assertEquals("desfazer repõe a tabela", before, n.body.getText().toString());
    }

    @Test public void newTableLeavesALineBelowAndBackspaceDoesNotBreakIt() throws Exception {
        NotepadActivity n = note("Texto"); n.body.setSelection(5); n.tool("table"); drain();
        assertTrue(n.tableSheet.fresh); n.tableSheet.fields.get(0).get(0).setText("Nome"); n.tableSheet.save();
        String t = n.body.getText().toString();
        assertTrue(t, t.startsWith("Texto\n| Nome |") && t.endsWith("|\n")); assertEquals("o cursor fica por baixo", t.length(), n.body.getSelectionEnd());
        int row = t.lastIndexOf('|');
        n.body.getText().delete(row, row + 1); assertEquals("apagar um traço não estraga a tabela", t, n.body.getText().toString());
        n.body.getText().insert(row + 1, "x"); t = n.body.getText().toString(); assertTrue(t, t.endsWith("|\nx\n"));
        assertEquals(1, NotepadDoc.parse(t).stream().filter(b -> b.kind.equals("table")).count());
    }

    @Test public void emptyBoxesAreNotTasks() throws Exception {
        NotepadStore.Note a = new NotepadStore.Note(); a.title = "Lista"; a.body = "[ ] \n[ ]\n[ ] Orar\n[x] Ler"; NotepadStore.save(app, a);
        NotepadActivity n = launch(NotepadActivity.class, null); n.tab = "tasks"; n.list(); settle(n);
        String labels = BooksToolsTest.labels(n.findViewById(android.R.id.content)); assertTrue(labels, labels.contains("Orar")); assertFalse(labels, labels.contains("[ ]"));
        save(stage(n, 360, 800, TOP, BOTTOM, 0, 0), "tarefas");
        n.tab = "notes"; n.list(); settle(n); save(stage(n, 360, 800, TOP, BOTTOM, 0, 0), "notas-lista");
    }

    @Test public void noteEditorHasNoSquareShadowsAndSoftIcons() throws Exception {
        NotepadActivity n = note("# Título\nUm parágrafo com texto.\n[ ] Orar\n- ponto"); n.tool("format");
        FrameLayout c = stage(n, 360, 800, TOP, BOTTOM, 0, 0);
        for (View v : all(c)) assertEquals("sem sombra cortada: " + v, 0f, v.getElevation(), 0f);
        save(c, "nota-formatar"); n.tool("format"); stage(n, 360, 800, TOP, BOTTOM, 0, 0); save(c, "nota");
        for (String name : AppPalette.NAMES) {
            if (name.equals(AppPalette.SYSTEM) || name.equals(AppPalette.SCHEDULE)) continue;
            app.getSharedPreferences("seeky", 0).edit().putString("theme", name).commit(); AppPalette p = AppPalette.of(app);
            assertTrue(name + ": ícone legível", AppPalette.contrast(p.glyph(), p.bg) >= 4.5);
            assertTrue(name + ": ícone mais suave do que o texto", p.glyph() == p.ink || AppPalette.contrast(p.glyph(), p.bg) < AppPalette.contrast(p.ink, p.bg));
        }
    }

    @Test public void homeShowsOnlyTheSpaceWithoutColouredCard() throws Exception {
        String[] sizes = {"w320dp-h640dp-hdpi", "w360dp-h800dp-xhdpi", "w360dp-h806dp-xhdpi", "w412dp-h915dp-xxhdpi", "w360dp-h720dp-hdpi", "w800dp-h360dp-land-xhdpi", "w800dp-h1280dp-xhdpi"};
        for (String size : sizes) {
            RuntimeEnvironment.setQualifiers(size); MainActivity a = launch(MainActivity.class, null); a.splash = false; a.tab = "Início"; a.render(); drain();
            Configuration k = a.getResources().getConfiguration(); FrameLayout c = stage(a, k.screenWidthDp, k.screenHeightDp, TOP, 20, 0, 0); drain(); stage(a, k.screenWidthDp, k.screenHeightDp, TOP, 20, 0, 0);
            String labels = BooksToolsTest.labels(c); assertTrue(labels, labels.contains("utilizados") && labels.contains("livres")); assertFalse(labels, labels.contains("ARMAZENAMENTO")); assertFalse(labels, labels.contains("Detecção"));
            for (View v : all(c)) if (v instanceof TextView && v.isShown() && ((TextView) v).getLayout() != null && HomeCategoriesNames.contains(((TextView) v).getText().toString())) { TextView t = (TextView) v; assertEquals(size + " " + t.getText(), 1, t.getLineCount()); assertEquals(size + " " + t.getText() + " sem cortes", 0, t.getLayout().getEllipsisCount(0)); }
            save(c, "inicio-" + k.screenWidthDp + "x" + k.screenHeightDp);
        }
    }
    static final Set<String> HomeCategoriesNames = new HashSet<>(Arrays.asList("PDFs", "Documentos", "Word", "Excel", "Imagens", "Vídeos", "Áudios", "Apresentações", "Downloads", "Compactados", "APKs", "Livros", "Aplicações"));

    @Test public void themePickerIsCompact() throws Exception {
        MainActivity a = launch(MainActivity.class, null); a.splash = false; ThemeSettings.show(a); drain();
        View root = UiDialog.open.get(a).iterator().next().root; root.measure(View.MeasureSpec.makeMeasureSpec(px(root, 340), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(px(root, 700), View.MeasureSpec.EXACTLY)); root.layout(0, 0, root.getMeasuredWidth(), root.getMeasuredHeight()); save(root, "temas");
    }
}
