package mz.bam.seeky.android;

import android.app.Application;
import android.graphics.*;
import android.os.Looper;
import android.view.*;
import android.widget.*;
import java.io.File;
import java.io.FileOutputStream;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

/** 5.88: the view belongs to the place where it was chosen, the search screen leaves the room to the files, glass panels. */
@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 33, application = Application.class, qualifiers = "w360dp-h800dp-xhdpi", shadows = {ReferenceDesign5150Test.LocalStorage.class})
@LooperMode(LooperMode.Mode.PAUSED)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class View588Test {
    ReferenceDesign5150Test f;
    MainActivity a;
    @Before public void before() throws Exception { f = new ReferenceDesign5150Test(); f.before(); a = f.a; a.prefs.edit().putString("theme", "Turquesa").apply(); a.colors(); }
    @After public void after() throws Exception { UiPanel.dismissAll(a); f.after(); }
    void idle() { shadowOf(Looper.getMainLooper()).idle(); }
    void go(String tab, String category) throws Exception { a.tab = tab; a.category = category; a.render(); f.drain(); }

    static Catalog.Entry file(String name, String category, String mime) { Catalog.Entry e = new Catalog.Entry(); e.name = name; e.uri = "content://t/" + name; e.path = "Download"; e.category = category; e.mime = mime; e.size = 24000; e.modified = 1766000000000L; return e; }
    void files(int n) { List<Catalog.Entry> found = new ArrayList<>(); for (int i = 0; i < n; i++) found.add(i % 2 == 0 ? file("Relatório " + i + ".pdf", "PDF", "application/pdf") : file("Fotografia " + i + ".docx", "Documentos", "application/msword")); a.entries = found; a.filesAdapter.notifyDataSetChanged(); a.resultCount.setText(n + "+ resultados"); }
    void save(View v, String name, int wdp, int hdp) throws Exception {
        float d = a.getResources().getDisplayMetrics().density; int w = Math.round(wdp * d), h = Math.round(hdp * d);
        for (int i = 0; i < 2; i++) { v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)); v.layout(0, 0, w, h); idle(); }
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); v.draw(new Canvas(b));
        try (FileOutputStream out = new FileOutputStream(System.getProperty("seeky.screenshot") + "-588-" + name + ".png")) { b.compress(Bitmap.CompressFormat.PNG, 100, out); }
        b.recycle();
    }

    @Test public void eachPlaceKeepsItsOwnView() throws Exception {
        go("Pesquisa", "Imagens"); a.setView(5, 2); f.drain();
        go("Pesquisa", "PDF"); assertEquals("os PDF não mudam", 3, a.viewMode); assertEquals(1, a.iconSize);
        a.setView(0, 0); f.drain();
        go("Início", "PDF"); assertEquals("o Início não muda", 3, a.viewMode); assertEquals(3, a.homeCategories.mode);
        go("Favoritos", "PDF"); assertEquals(3, a.viewMode);
        go("Pesquisa", "Imagens"); assertEquals(5, a.viewMode); assertEquals(2, a.iconSize); assertTrue(a.list instanceof GridView);
        go("Pesquisa", "PDF"); assertEquals(0, a.viewMode); assertTrue(a.list instanceof ListView);
        a.changeIcons(1); assertEquals("ícones maiores só aqui", 1, ViewPlaces.get(a, "search:PDF")[1]); assertEquals(2, ViewPlaces.get(a, "search:Imagens")[1]);
        assertEquals("a exibição geral fica igual", 1, IconSizing.icons(a));
    }

    @Test public void foldersHaveTheirOwnViewAndAllPlacesCanShareOne() throws Exception {
        File root = android.os.Environment.getExternalStorageDirectory(), one = new File(root, "Uma"), two = new File(root, "Outra");
        one.mkdirs(); two.mkdirs();
        a.openFolder(one); f.drain(); a.setView(1, 0); f.drain();
        a.openFolder(two); f.drain(); assertEquals("a outra pasta não muda", 3, a.viewMode);
        a.openFolder(one); f.drain(); assertEquals(1, a.viewMode); assertEquals(0, a.iconSize);
        assertNotNull("Nova pasta continua à mão", f.description(a.body, "Nova pasta"));
        save(a.shell, "pasta", 360, 800);
        ViewPlaces.everywhere(a, 4, 2);
        a.openFolder(two); f.drain(); assertEquals(4, a.viewMode); assertEquals(2, a.iconSize);
        go("Início", "Tudo"); assertEquals(4, a.viewMode);
    }

    @Test public void theListIsSwappedInPlaceWithoutLosingFilesOrPosition() throws Exception {
        go("Pesquisa", "Tudo"); files(40); save(a.shell, "pesquisa-antes", 360, 800);
        List<Catalog.Entry> same = a.entries; View shell = a.shell; AbsListView before = a.list;
        a.setView(0, 1);
        assertSame("o ecrã não é refeito", shell, a.shell); assertNotSame(before, a.list); assertSame(same, a.entries); assertEquals(40, a.list.getAdapter().getCount());
    }

    @Test public void searchLeavesTheRoomToTheFiles() throws Exception {
        go("Pesquisa", "Tudo"); files(40); save(a.shell, "pesquisa", 360, 800);
        float d = a.getResources().getDisplayMetrics().density; View results = (View) a.list.getParent();
        assertTrue("altura para os ficheiros: " + results.getHeight() / d, results.getHeight() / d >= 500);
        String labels = BooksToolsTest.labels(a.shell);
        assertFalse(labels.contains("fora do catálogo")); assertFalse(labels.contains("Só nome")); assertFalse(labels.contains("carregar mais"));
        for (String c : new String[]{"Tudo", "PDF", "Imagens", "ZIPs", "APKs"}) assertTrue(c, labels.contains(c));
        go("Pesquisa", "Áudio"); files(3); save(a.shell, "pesquisa-audio", 360, 800);
        a.searchOptions(); idle(); UiPanel p = UiPanel.open.get(a).iterator().next(); String options = BooksToolsTest.labels(p.root);
        for (String s : new String[]{"Só nome", "Nome + conteúdo", "Organizar", "Filtros avançados", "Guardar esta pesquisa"}) assertTrue(s, options.contains(s));
        save(p.root, "opcoes", 336, 440);
        boolean content = a.inContent; GlassNav scope = scope(p.root); scope.items[content ? 0 : 1].performClick(); assertEquals(!content, a.inContent);
    }
    GlassNav scope(View v) { if (v instanceof GlassNav) return (GlassNav) v; if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) { GlassNav g = scope(((ViewGroup) v).getChildAt(i)); if (g != null) return g; } return null; }

    @Test public void moreResultsArriveNearTheEnd() throws Exception {
        go("Pesquisa", "Tudo"); files(40); save(a.shell, "fim", 360, 800); a.moreAvailable = true; a.moreLoading = false; int limit = a.limit;
        a.list.setSelection(39); save(a.shell, "fim", 360, 800);
        // Robolectric keeps the listener instead of calling it while the list moves
        AbsListView.OnScrollListener end = shadowOf(a.list).getOnScrollListener();
        end.onScroll(a.list, 0, 6, 40); assertEquals("no princípio não pede nada", limit, a.limit);
        for (int i = 0; i < 2; i++) end.onScroll(a.list, a.list.getFirstVisiblePosition(), a.list.getChildCount(), a.list.getCount());
        assertEquals("pede mais uma vez só", limit + 100, a.limit);
    }

    @Test public void viewPanelIsGlassAppliesAtOnceAndNamesThePlace() throws Exception {
        for (String theme : new String[]{"Turquesa", "Noite"}) {
            a.prefs.edit().putString("theme", theme).apply(); go("Pesquisa", "Imagens"); a.viewDialog(); idle();
            UiPanel p = UiPanel.open.get(a).iterator().next(); String labels = BooksToolsTest.labels(p.root);
            assertTrue(labels, labels.contains("Pesquisa · Imagens")); assertFalse(labels.contains("Aplicar"));
            save(p.root, "exibir-" + Modern5200Test.slug(theme), 336, 400);
            GlassGrid g = new Layout5151Test().grid(p.root); g.items[2].performClick(); assertEquals(2, a.viewMode); assertTrue(p.dialog.isShowing());
            p.dialog.dismiss(); a.setView(3, 1);
        }
    }

    @Test public void theLensTravelsAcrossRowsAndStretches() {
        GlassGrid g = new GlassGrid(a, MainActivity.VIEW_NAMES, MainActivity.VIEW_ICONS, 3, 0, i -> {});
        g.measure(View.MeasureSpec.makeMeasureSpec(600, View.MeasureSpec.EXACTLY), 0); g.layout(0, 0, g.getMeasuredWidth(), g.getMeasuredHeight());
        g.select(5); g.origin.set(g.items[0].getLeft(), g.items[0].getTop(), g.items[0].getRight(), g.items[0].getBottom());
        RectF mid = new RectF(), end = new RectF(); g.lensAt(.4f, mid); g.lensAt(1, end);
        assertTrue(mid.width() > end.width() && mid.height() > end.height()); assertEquals(g.items[5].getLeft(), end.left, 0); assertEquals(g.items[5].getTop(), end.top, 0);
    }
}
