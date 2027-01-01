package mz.bam.seeky.android;

import android.app.Application;
import android.graphics.Bitmap;
import com.tom_roush.pdfbox.cos.*;
import com.tom_roush.pdfbox.pdmodel.*;
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle;
import com.tom_roush.pdfbox.pdmodel.graphics.image.*;
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.*;
import java.io.*;
import java.nio.file.Files;
import java.util.*;
import java.util.zip.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;

/** 5.108 (PDF-01…07, 11; SEG-07): páginas, limites e acções perigosas. */
@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 33, application = Application.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Pages5108Test {
    static final COSName MARK = COSName.getPDFName("SeekyPage"); File dir;
    @Before public void before() throws Exception { Application app = RuntimeEnvironment.getApplication(); java.lang.reflect.Method add = android.content.res.AssetManager.class.getDeclaredMethod("addAssetPath", String.class); add.setAccessible(true); add.invoke(app.getAssets(), System.getProperty("seeky.main.resources")); PdfTools.init(app); dir = Files.createTempDirectory("paginas").toFile(); }
    static PageWriter.Source source(File f, int n) { return new PageWriter.Source(f, false, f.getName(), n); }
    List<String> write(File f, int n, File out, PageDeck.Page... pages) throws IOException { return PageWriter.write(Arrays.asList(pages), Collections.singletonList(source(f, n)), out, 0, PagesActivity.PICTURES, null); }
    static PageDeck.Page page(int n) { return new PageDeck.Page(0, n, 0); }

    @Test public void blankPagesAreTheSizeOfTheirNeighbourWithoutAnybodyWatching() throws Exception {
        File f = new File(dir, "a.pdf"), out = new File(dir, "o.pdf"); PDRectangle[] sizes = {PDRectangle.A3, PDRectangle.A5, PDRectangle.A6}; try (PDDocument d = new PDDocument()) { for (PDRectangle r : sizes) d.addPage(new PDPage(r)); d.save(f); }
        write(f, 3, out, page(0), page(1), page(2), new PageDeck.Page(-1, 0, 0)); try (PDDocument d = PDDocument.load(out)) { assertEquals(PDRectangle.A6.getWidth(), d.getPage(3).getMediaBox().getWidth(), 1); }
    }
    /** Each page has its own list, and every list names the pictures of all pages. */
    @Test public void picturesOfADeletedPageStayOutEvenWithSeparateLists() throws Exception {
        File f = new File(dir, "a.pdf"), out = new File(dir, "o.pdf");
        try (PDDocument d = new PDDocument()) {
            List<PDImageXObject> all = new ArrayList<>(); for (int i = 0; i < 3; i++) { Bitmap b = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888); b.eraseColor(0xff000000 | 0x3000 * (i + 1)); PDImageXObject x = LosslessFactory.createFromImage(d, b); x.getCOSObject().setInt(MARK, i + 1); all.add(x); }
            for (int i = 0; i < 3; i++) { PDPage p = new PDPage(PDRectangle.A5); d.addPage(p); PDResources r = new PDResources(); for (int j = 0; j < 3; j++) r.put(COSName.getPDFName("Im" + j), all.get(j)); p.setResources(r); com.tom_roush.pdfbox.pdmodel.common.PDStream s = new com.tom_roush.pdfbox.pdmodel.common.PDStream(d, new ByteArrayInputStream(("q 50 0 0 50 10 10 cm /Im" + i + " Do Q").getBytes())); p.setContents(s); } d.save(f);
        }
        write(f, 3, out, page(0), page(2)); Set<Integer> in = new TreeSet<>(); try (PDDocument d = PDDocument.load(out)) { for (COSObject o : d.getDocument().getObjects()) if (o.getObject() instanceof COSDictionary) { int n = ((COSDictionary) o.getObject()).getInt(MARK, 0); if (n > 0) in.add(n); } } assertEquals(new TreeSet<>(Arrays.asList(1, 3)), in);
    }
    static COSDictionary action(String kind, String key, String value) { COSDictionary a = new COSDictionary(); a.setName(COSName.S, kind); if (key != null) a.setString(COSName.getPDFName(key), value); return a; }
    @Test public void onlyHarmlessLinksGoToTheNewDocument() throws Exception {
        File f = new File(dir, "a.pdf"), out = new File(dir, "o.pdf");
        COSDictionary[] actions = {action("JavaScript", "JS", "app.alert(1)"), action("Launch", "F", "calc.exe"), action("SubmitForm", "F", "https://exemplo.org"), action("GoToR", "F", "outro.pdf"), action("URI", "URI", "file:///C:/Windows"), action("URI", "URI", "javascript:alert(1)"), action("ImportData", "F", "x.fdf"), action("URI", "URI", "https://exemplo.org/bom"), action("URI", "URI", "mailto:a@exemplo.org")};
        try (PDDocument d = new PDDocument()) { PDPage p = new PDPage(); d.addPage(p); COSArray l = new COSArray(); for (COSDictionary a : actions) { COSDictionary k = new COSDictionary(); k.setName(COSName.TYPE, "Annot"); k.setName(COSName.SUBTYPE, "Link"); k.setItem(COSName.RECT, new PDRectangle(10, 10, 20, 20)); k.setItem(COSName.A, a); k.setItem(COSName.getPDFName("AA"), action("JavaScript", "JS", "app.alert(2)")); l.add(k); } p.getCOSObject().setItem(COSName.ANNOTS, l); d.getDocumentCatalog().getCOSObject().setItem(COSName.getPDFName("OpenAction"), action("JavaScript", "JS", "app.alert(3)")); d.save(f); }
        write(f, 1, out, page(0)); try (PDDocument d = PDDocument.load(out)) {
            List<String> left = new ArrayList<>(); for (PDAnnotation a : d.getPage(0).getAnnotations()) left.add(((COSDictionary) a.getCOSObject().getDictionaryObject(COSName.A)).getString(COSName.URI)); assertEquals(Arrays.asList("https://exemplo.org/bom", "mailto:a@exemplo.org"), left);
            for (COSObject o : d.getDocument().getObjects()) if (o.getObject() instanceof COSDictionary) { COSDictionary x = (COSDictionary) o.getObject(); assertNotEquals("JavaScript", x.getNameAsString(COSName.S)); assertFalse(x.containsKey(COSName.getPDFName("AA"))); assertFalse(x.containsKey(COSName.getPDFName("OpenAction"))); }
        }
    }
    @Test public void limitsAreTheSameEverywhereAndAShortFileIsRefused() throws Exception {
        try { new PageDeck(0, PageDeck.MAX + 1); fail(); } catch (IllegalArgumentException expected) { assertTrue(expected.getMessage().contains("5000")); } assertEquals(PageDeck.MAX, new PageDeck(0, PageDeck.MAX).size());
        File f = new File(dir, "a.pdf"), out = new File(dir, "o.pdf"); try (PDDocument d = new PDDocument()) { d.addPage(new PDPage()); d.save(f); }
        List<PageWriter.Source> many = new ArrayList<>(); List<PageDeck.Page> pages = new ArrayList<>(); for (int i = 0; i <= PageWriter.MAX_PDFS; i++) { many.add(source(f, 1)); pages.add(new PageDeck.Page(i, 0, 0)); }
        try { PageWriter.write(pages, many, out, 0, PagesActivity.PICTURES, null); fail(); } catch (IOException expected) { assertFalse(out.exists()); } PageWriter.write(pages.subList(0, PageWriter.MAX_PDFS), many, out, 0, PagesActivity.PICTURES, null);
        PageWriter.check(out, PageWriter.MAX_PDFS); try { PageWriter.check(out, 3); fail(); } catch (IOException expected) { assertTrue(expected.getMessage().contains("em vez de 3")); }
        Files.write(out.toPath(), Arrays.copyOf(Files.readAllBytes(f.toPath()), 60)); try { PageWriter.check(out, 1); fail(); } catch (IOException expected) { }
    }
    @Test public void aFormThatCannotBeKeptIsSaid() throws Exception {
        File f = new File(dir, "a.pdf"), out = new File(dir, "o.pdf"); try (PDDocument d = new PDDocument()) { d.addPage(new PDPage()); com.tom_roush.pdfbox.pdmodel.interactive.form.PDAcroForm form = new com.tom_roush.pdfbox.pdmodel.interactive.form.PDAcroForm(d); d.getDocumentCatalog().setAcroForm(form); COSStream x = d.getDocument().createCOSStream(); try (OutputStream o = x.createOutputStream()) { o.write("<xdp/>".getBytes()); } form.getCOSObject().setItem(COSName.getPDFName("XFA"), x); d.save(f); }
        List<String> notes = write(f, 1, out, page(0)); assertEquals(1, notes.size()); assertTrue(notes.get(0), notes.get(0).contains("a.pdf"));
    }
    @Test public void importsStopAtTheLimitAndWithCancel() throws Exception {
        PagesActivity a = Robolectric.buildActivity(PagesActivity.class).get(); ByteArrayOutputStream out = new ByteArrayOutputStream(); a.copy(new ByteArrayInputStream(new byte[100]), out, 100, "x"); assertEquals(100, out.size());
        try { a.copy(new ByteArrayInputStream(new byte[101]), out, 100, "cheio"); fail(); } catch (IOException expected) { assertEquals("cheio", expected.getMessage()); } a.stop = true; try { a.copy(new ByteArrayInputStream(new byte[1]), out, 100, "x"); fail(); } catch (PageWriter.Stopped expected) { }
    }
    @Test public void anOriginalIsNeverTheDestination() throws Exception {
        PagesActivity a = Robolectric.buildActivity(PagesActivity.class).get(); File f = new File(dir, "a.pdf"), same = new File(dir, "link.pdf"), other = new File(dir, "b.pdf"); Files.write(f.toPath(), "conteudo".getBytes()); Files.write(same.toPath(), "conteudo".getBytes()); Files.write(other.toPath(), "conteudo2".getBytes()); a.sources.add(source(f, 1));
        assertTrue(a.original(android.net.Uri.fromFile(same))); assertFalse(a.original(android.net.Uri.fromFile(other))); Files.write(other.toPath(), new byte[0]); assertFalse(a.original(android.net.Uri.fromFile(other)));
        try { a.write(other, android.net.Uri.fromFile(same)); fail(); } catch (IOException expected) { } assertEquals("conteudo", new String(Files.readAllBytes(same.toPath())));
    }
    @Test public void anArchiveNeverFillsTheDiskOrLeavesItsFolder() throws Exception {
        ArchiveFiles.Work w = new ArchiveFiles.Work(() -> false, (n, b, e) -> {}); w.room = 10; try { w.copy(new ByteArrayInputStream(new byte[11]), new ByteArrayOutputStream(), "x"); fail(); } catch (IOException expected) { assertTrue(expected.getMessage().contains("espaço")); }
        File zip = new File(dir, "mau.zip"); try (ZipOutputStream z = new ZipOutputStream(new FileOutputStream(zip))) { z.putNextEntry(new ZipEntry("../fora.txt")); z.write(1); z.closeEntry(); } try { ArchiveFiles.extract(zip, dir, "saida", null, () -> false, (n, b, e) -> {}); fail(); } catch (IOException expected) { } assertFalse(new File(dir, "saida").exists()); assertFalse(new File(dir.getParentFile(), "fora.txt").exists());
        for (File x : dir.listFiles()) assertFalse(x.getName().startsWith(".seeky-extract")); w = new ArchiveFiles.Work(() -> false, (n, b, e) -> {}); w.packed = 1000; w.bytes = (1L << 30) + 1; try { w.copy(new ByteArrayInputStream(new byte[1]), new ByteArrayOutputStream(), "x"); fail(); } catch (IOException expected) { assertTrue(expected.getMessage().contains("malicioso")); }
    }
    /** PDF-16: the warning shows when a page was left out, and only then. */
    @Test public void leavingPagesOutIsSaid() {
        PageDeck d = new PageDeck(0, 3); assertFalse(PageDeck.leavesOut(d.all(), 3)); assertTrue(PageDeck.leavesOut(d.all().subList(0, 2), 3));
        assertNotEquals(PageDeck.SECRET, Translations.EN.get(PageDeck.SECRET)); assertNotNull(Translations.EN.get(PageDeck.SECRET));
    }
}
