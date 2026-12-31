package mz.bam.seeky.android;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Looper;
import android.view.*;
import android.widget.*;
import com.tom_roush.pdfbox.cos.*;
import com.tom_roush.pdfbox.pdmodel.*;
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle;
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font;
import com.tom_roush.pdfbox.pdmodel.graphics.image.*;
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink;
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.*;
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.*;
import com.tom_roush.pdfbox.text.PDFTextStripper;
import java.io.*;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

/** 5.107: organizar, substituir, inserir e apagar páginas de um PDF. */
@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 33, application = Application.class, qualifiers = "w360dp-h800dp-xhdpi", shadows = {PdfLaunchTest.RendererDouble.class, PdfLaunchTest.PageDouble.class, ReferenceDesign5150Test.LocalStorage.class})
@LooperMode(LooperMode.Mode.PAUSED)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Smoke5107Test {
    final Application app = RuntimeEnvironment.getApplication(); ActivityController<PagesActivity> c; PagesActivity a;
    @Before public void before() throws Exception { java.lang.reflect.Method add = android.content.res.AssetManager.class.getDeclaredMethod("addAssetPath", String.class); add.setAccessible(true); add.invoke(app.getAssets(), System.getProperty("seeky.main.resources")); PdfTools.init(app); app.getSharedPreferences("seeky", 0).edit().putBoolean("theme_v2", true).commit(); }
    @After public void after() { if (c != null) { a.finish(); c.pause().stop().destroy(); } }

    static File pdf(File f, String mark, int n) throws Exception {
        try (PDDocument doc = new PDDocument()) {
            PDResources all = new PDResources(); PDDocumentOutline o = new PDDocumentOutline(); doc.getDocumentCatalog().setDocumentOutline(o);
            for (int i = 0; i < n; i++) {
                PDPage p = new PDPage(PDRectangle.A5); doc.addPage(p); p.setResources(all); if (i == 2) p.setRotation(90); Bitmap img = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888); img.eraseColor(0xff000000 | 0x100000 * (i + 1)); PDImageXObject x = LosslessFactory.createFromImage(doc, img); x.getCOSObject().setInt(COSName.getPDFName("SeekyPage"), i + 1);
                try (PDPageContentStream s = new PDPageContentStream(doc, p)) { s.beginText(); s.setFont(PDType1Font.HELVETICA, 20); s.newLineAtOffset(40, 200); s.showText(mark + (i + 1)); s.endText(); s.drawImage(x, 40, 40); }
                PDPageFitDestination to = new PDPageFitDestination(); to.setPage(p); PDOutlineItem it = new PDOutlineItem(); it.setTitle("cap " + (i + 1)); it.setDestination(to); o.addLast(it);
            }
            for (int[] l : new int[][]{{0, 3}, {0, 1}}) if (l[1] < n) { PDAnnotationLink k = new PDAnnotationLink(); k.setRectangle(new PDRectangle(10, 10, 50, 20)); PDPageFitDestination to = new PDPageFitDestination(); to.setPage(doc.getPage(l[1])); k.setDestination(to); List<com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotation> list = doc.getPage(l[0]).getAnnotations(); list.add(k); doc.getPage(l[0]).setAnnotations(list); }
            doc.save(f);
        } return f;
    }
    static List<String> texts(File f) throws Exception { try (PDDocument d = PDDocument.load(f)) { List<String> out = new ArrayList<>(); for (int i = 1; i <= d.getNumberOfPages(); i++) { PDFTextStripper s = new PDFTextStripper(); s.setStartPage(i); s.setEndPage(i); out.add(s.getText(d).replaceAll("\\s+", "")); } return out; } }
    static PageDeck.Page page(int source, int n) { return new PageDeck.Page(source, n, 0); }

    @Test public void theNewPdfHasOnlyTheChosenPagesInTheirPlaces() throws Exception {
        File dir = Files.createTempDirectory("paginas").toFile(), one = pdf(new File(dir, "a.pdf"), "ALFA", 6), two = pdf(new File(dir, "b.pdf"), "BETA", 3), photo = new File(dir, "f.jpg"), out = new File(dir, "o.pdf"); byte[] before = Files.readAllBytes(one.toPath());
        Bitmap b = Bitmap.createBitmap(800, 500, Bitmap.Config.ARGB_8888); b.eraseColor(Color.BLUE); try (OutputStream o = new FileOutputStream(photo)) { b.compress(Bitmap.CompressFormat.JPEG, 90, o); }
        List<PageWriter.Source> src = Arrays.asList(new PageWriter.Source(one, false, "a", 6), new PageWriter.Source(two, false, "b", 3), new PageWriter.Source(photo, true, "f", 1));
        List<PageDeck.Page> pages = Arrays.asList(page(0, 3), page(-1, 0), new PageDeck.Page(0, 0, 90), page(1, 1), page(0, 2), page(2, 0)); PageWriter.write(pages, src, out, 0, PagesActivity.PICTURES, null);
        assertEquals(Arrays.asList("ALFA4", "", "ALFA1", "BETA2", "ALFA3", ""), texts(out));
        try (PDDocument d = PDDocument.load(out)) {
            assertEquals(90, d.getPage(2).getRotation()); assertEquals(90, d.getPage(4).getRotation()); assertTrue(d.getPage(5).getMediaBox().getWidth() > d.getPage(5).getMediaBox().getHeight());
            assertEquals("a ligação para uma página apagada sai", 1, d.getPage(2).getAnnotations().size()); assertEquals(0, d.getPages().indexOf(((PDPageDestination) ((PDAnnotationLink) d.getPage(2).getAnnotations().get(0)).getDestination()).getPage()));
            List<String> index = new ArrayList<>(); for (PDOutlineItem i : d.getDocumentCatalog().getDocumentOutline().children()) index.add(i.getTitle()); assertEquals(Arrays.asList("cap 1", "cap 3", "cap 4"), index);
            Set<Integer> inside = new TreeSet<>(); for (COSObject o : d.getDocument().getObjects()) if (o.getObject() instanceof COSDictionary) { int n = ((COSDictionary) o.getObject()).getInt(COSName.getPDFName("SeekyPage"), 0); if (n > 0) inside.add(n); } assertEquals("sem restos das páginas apagadas", new TreeSet<>(Arrays.asList(1, 2, 3, 4)), inside);
        }
        PageWriter.write(Arrays.asList(page(0, 0), page(0, 0)), src, out, 7, PagesActivity.PICTURES, null); assertEquals(Arrays.asList("ALFA17", "ALFA18"), texts(out)); assertArrayEquals("o original não muda", before, Files.readAllBytes(one.toPath()));
    }

    void settle() throws Exception { for (int i = 0; i < 6; i++) { a.work.submit(() -> {}).get(20, TimeUnit.SECONDS); a.draw.submit(() -> {}).get(20, TimeUnit.SECONDS); shadowOf(Looper.getMainLooper()).idle(); } }
    void start(String name, int pages) throws Exception {
        File f = pdf(new File(app.getCacheDir(), name), "ALFA", pages); c = Robolectric.buildActivity(PagesActivity.class, new Intent().setDataAndType(Uri.fromFile(f), "application/pdf").putExtra("name", name)); a = c.get(); a.setTheme(android.R.style.Theme_Material_NoActionBar); c.create().start().resume().visible(); settle();
    }
    void shot(String name) throws Exception { View v = a.root; for (int i = 0; i < 2; i++) { v.measure(View.MeasureSpec.makeMeasureSpec(720, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1560, View.MeasureSpec.EXACTLY)); v.layout(0, 0, 720, 1560); Bitmap b = Bitmap.createBitmap(720, 1560, Bitmap.Config.ARGB_8888); v.draw(new Canvas(b)); settle(); if (i == 1) { try (OutputStream o = new FileOutputStream(System.getProperty("seeky.screenshot") + "-" + name + ".png")) { b.compress(Bitmap.CompressFormat.PNG, 100, o); } } } }
    void tap(int i) { a.grid.performItemClick(a.cells.getView(i, null, a.grid), i, i); }

    @Test public void theScreenOrganizesReplacesAndSaves() throws Exception {
        start("Relatório de campo.pdf", 9); assertEquals(9, a.deck.size()); assertEquals("Relatório de campo", a.name); assertEquals(View.GONE, a.save.getVisibility());
        tap(1); tap(4); assertEquals(2, a.deck.count()); a.deck.turn(90); a.again(); assertEquals(View.VISIBLE, a.save.getVisibility()); shot("paginas");
        // Replace the two with pages of another PDF, chosen on the screen.
        File other = pdf(new File(app.getCacheDir(), "Anexos.pdf"), "BETA", 3); a.replacing = true; a.place = a.after(); a.bring(Collections.singletonList(Uri.fromFile(other))); settle(); assertNotNull(a.other); assertEquals(3, a.other.size()); tap(0); tap(2); shot("paginas-escolher"); a.used(); assertNull(a.other);
        assertEquals(9, a.deck.size()); assertEquals(1, a.deck.get(1).source); assertEquals(0, a.deck.get(1).page); assertEquals(2, a.deck.get(4).page); assertEquals(1, a.deck.get(4).source);
        // Android ends the app: the work comes back.
        Bundle kept = new Bundle(); c.saveInstanceState(kept); String deck = a.deck.save(); File dir = a.dir; c.pause().stop().destroy(); assertTrue(dir.isDirectory()); c = Robolectric.buildActivity(PagesActivity.class, new Intent()); a = c.get(); a.setTheme(android.R.style.Theme_Material_NoActionBar); c.create(kept).start().resume().visible(); settle(); assertEquals(deck, a.deck.save()); assertTrue(a.dirty()); assertEquals(2, a.sources.size());
        a.deck.none(); a.onBackPressed(); assertFalse("pergunta antes de sair", a.isFinishing());
        a.save(); settle(); File out = new File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS), "Seeky/PDF/Relatório de campo (organizado).pdf"); assertTrue(out.isFile()); List<String> t = texts(out); assertEquals(9, t.size()); assertEquals("BETA1", t.get(1)); assertEquals("BETA3", t.get(4)); assertEquals("ALFA6", t.get(5)); assertFalse(a.dirty());
        a.deck.choose("1-8"); a.delete(); assertEquals(1, a.deck.size()); a.deck.every(); a.delete(); assertEquals("fica sempre uma página", 1, a.deck.size()); a.deck.undo(); a.again(); assertEquals(9, a.deck.size()); a.split(4); settle(); assertTrue(new File(out.getParentFile(), "Relatório de campo (p. 9-9).pdf").isFile());
        UiPanel.dismissAll(a); a.deck.choose("2"); a.more(); settle(); View panel = UiPanel.open.get(a).iterator().next().root; panel.measure(View.MeasureSpec.makeMeasureSpec(720, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1560, View.MeasureSpec.AT_MOST)); panel.layout(0, 0, 720, panel.getMeasuredHeight()); Bitmap pb = Bitmap.createBitmap(720, 1560, Bitmap.Config.ARGB_8888); panel.draw(new Canvas(pb)); try (OutputStream o = new FileOutputStream(System.getProperty("seeky.screenshot") + "-paginas-mais.png")) { pb.compress(Bitmap.CompressFormat.PNG, 100, o); } UiPanel.dismissAll(a); a.source(true); UiPanel.dismissAll(a); a.deck.choose("2"); a.preview(); settle(); UiPanel.dismissAll(a);
    }
    @Test public void theDarkThemeAndTheDrag() throws Exception {
        app.getSharedPreferences("seeky", 0).edit().putString("theme", AppPalette.GOLD).commit(); start("Actas.pdf", 9); tap(3); shot("paginas-escuro"); View first = a.grid.getChildAt(0), second = a.grid.getChildAt(1);
        assertEquals(0, a.target(first.getLeft() + 5, first.getTop() + 20)); assertEquals(1, a.target(first.getRight() - 5, first.getTop() + 20)); assertEquals(1, a.target(second.getLeft() + 5, second.getTop() + 20)); View last = a.grid.getChildAt(a.grid.getChildCount() - 1); assertEquals(9, a.target(last.getLeft() + 10, last.getBottom() + 60));
    }
    @Test public void aBrokenFileSaysSoAndCloses() throws Exception {
        File f = new File(app.getCacheDir(), "x.pdf"); Files.write(f.toPath(), "nada".getBytes()); c = Robolectric.buildActivity(PagesActivity.class, new Intent().setData(Uri.fromFile(f))); a = c.get(); a.setTheme(android.R.style.Theme_Material_NoActionBar); c.create().start().resume(); a.work.submit(() -> {}).get(20, TimeUnit.SECONDS); shadowOf(Looper.getMainLooper()).idle(); assertTrue(a.isFinishing()); assertNotNull(org.robolectric.shadows.ShadowToast.getTextOfLatestToast());
    }
    @Test public void theScannerTakesAPageAgain() throws Exception {
        ActivityController<ScanActivity> sc = Robolectric.buildActivity(ScanActivity.class); ScanActivity x = sc.get(); x.setTheme(android.R.style.Theme_Material_NoActionBar); sc.create().start().resume(); File dir = ScanProvider.dir(x); dir.mkdirs();
        for (int i = 0; i < 2; i++) { File f = new File(dir, "p" + i + ".jpg"); Bitmap b = Bitmap.createBitmap(300, 400, Bitmap.Config.ARGB_8888); b.eraseColor(Color.LTGRAY); try (OutputStream o = new FileOutputStream(f)) { b.compress(Bitmap.CompressFormat.JPEG, 90, o); } x.pages.add(x.newPage(f)); }
        File kept = x.pages.get(1).photo, old = x.pages.get(0).photo; x.retake = 0; x.shot = new File(dir, "shot_9.jpg"); Files.copy(kept.toPath(), x.shot.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING); x.onActivityResult(ScanActivity.CAMERA, Activity.RESULT_OK, null); assertEquals(0, x.editing); assertEquals(-1, x.retake);
        x.keepPage(); assertEquals(2, x.pages.size()); assertNotEquals(old, x.pages.get(0).photo); assertEquals(kept, x.pages.get(1).photo);
        x.retake = 1; x.onActivityResult(ScanActivity.CAMERA, Activity.RESULT_CANCELED, null); assertEquals(-1, x.retake); assertEquals(2, x.pages.size()); sc.pause().stop().destroy();
    }
}
