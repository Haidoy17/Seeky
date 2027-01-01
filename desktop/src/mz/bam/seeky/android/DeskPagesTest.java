package mz.bam.seeky.android;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.File;
import java.util.*;
import org.apache.pdfbox.cos.*;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.graphics.image.*;
import org.apache.pdfbox.pdmodel.interactive.annotation.*;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.destination.*;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.*;
import org.apache.pdfbox.pdmodel.interactive.form.*;
import org.apache.pdfbox.text.PDFTextStripper;

/** 5.107: what the organized PDF really has inside. */
final class DeskPagesTest {
    private DeskPagesTest() {}
    /** n pages ("mark 1", "mark 2"…), one list of pictures for all, an index, links and a filled form field. */
    static File pdf(File f, String mark, int n) throws Exception {
        try (PDDocument doc = new PDDocument()) {
            PDResources all = new PDResources(); all.add(PDType1Font.HELVETICA); PDDocumentOutline o = new PDDocumentOutline(); doc.getDocumentCatalog().setDocumentOutline(o); PDOutlineItem part = new PDOutlineItem(); part.setTitle("Parte"); o.addLast(part);
            for (int i = 0; i < n; i++) {
                PDPage p = new PDPage(i == 1 ? new PDRectangle(300, 500) : PDRectangle.A5); doc.addPage(p); p.setResources(all); if (i == 2) p.setRotation(90);
                BufferedImage img = new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB); for (int k = 0; k < 64; k++) img.setRGB(k % 8, k / 8, 0x100000 * (i + 1) + k); PDImageXObject x = LosslessFactory.createFromImage(doc, img); x.getCOSObject().setInt(COSName.getPDFName("SeekyPage"), i + 1);
                try (PDPageContentStream c = new PDPageContentStream(doc, p)) { c.beginText(); c.setFont(PDType1Font.HELVETICA, 20); c.newLineAtOffset(40, 200); c.showText(mark + " " + (i + 1)); c.endText(); c.drawImage(x, 40, 40); }
                PDPageFitDestination to = new PDPageFitDestination(); to.setPage(p); PDOutlineItem it = new PDOutlineItem(); it.setTitle(mark + " cap. " + (i + 1)); it.setDestination(to); if (i < 2) part.addLast(it); else o.addLast(it);
            }
            for (int[] l : new int[][]{{0, 3}, {0, 1}, {3, 0}}) if (l[0] < n && l[1] < n) { PDAnnotationLink link = new PDAnnotationLink(); link.setRectangle(new PDRectangle(10, 10, 50, 20)); PDPageFitDestination to = new PDPageFitDestination(); to.setPage(doc.getPage(l[1])); link.setDestination(to); link.setPage(doc.getPage(l[0])); doc.getPage(l[0]).getAnnotations().add(link); }
            PDAcroForm form = new PDAcroForm(doc); doc.getDocumentCatalog().setAcroForm(form); PDResources dr = new PDResources(); dr.put(COSName.getPDFName("Helv"), PDType1Font.HELVETICA); form.setDefaultResources(dr); PDTextField t = new PDTextField(form); t.setPartialName("nome"); t.setDefaultAppearance("/Helv 12 Tf 0 g"); form.getFields().add(t); PDAnnotationWidget w = t.getWidgets().get(0); w.setRectangle(new PDRectangle(40, 300, 200, 20)); w.setPage(doc.getPage(0)); doc.getPage(0).getAnnotations().add(w); t.setValue("Preenchido");
            doc.getDocumentInformation().setTitle("Livro " + mark); doc.save(f);
        }
        return f;
    }
    static List<String> texts(PDDocument d) throws Exception { List<String> out = new ArrayList<>(); for (int i = 1; i <= d.getNumberOfPages(); i++) { PDFTextStripper s = new PDFTextStripper(); s.setStartPage(i); s.setEndPage(i); out.add(s.getText(d).replaceAll("\\s+", "")); } return out; }
    static List<String> index(PDOutlineNode n) { List<String> out = new ArrayList<>(); for (PDOutlineItem i : n.children()) { out.add(i.getTitle()); out.addAll(index(i)); } return out; }
    /** The numbers of the pictures anywhere in the file, used or not. */
    static Set<Integer> inside(PDDocument d) { Set<Integer> out = new TreeSet<>(); for (COSObject o : d.getDocument().getObjects()) if (o.getObject() instanceof COSDictionary) { int n = ((COSDictionary) o.getObject()).getInt(COSName.getPDFName("SeekyPage"), 0); if (n > 0) out.add(n); } return out; }
    static PageWriter.Source source(File f, int n) { return new PageWriter.Source(f, false, f.getName(), n); }

    static void run(File home) throws Exception {
        File a = pdf(new File(home, "a.pdf"), "ALFA", 6), b = pdf(new File(home, "b.pdf"), "BETA", 3), png = new File(home, "foto.png"), out = new File(home, "org.pdf"); byte[] before = java.nio.file.Files.readAllBytes(a.toPath());
        BufferedImage photo = new BufferedImage(800, 500, BufferedImage.TYPE_INT_RGB); javax.imageio.ImageIO.write(photo, "png", png);
        List<PageWriter.Source> src = Arrays.asList(source(a, 6), source(b, 3), new PageWriter.Source(png, true, "foto.png", 1));
        PageDeck deck = new PageDeck(0, 6); deck.choose("4"); deck.moveChosen(0); deck.choose("2"); deck.turn(90); deck.choose("3"); deck.replace(Collections.singletonList(new PageDeck.Page(1, 1, 0))); deck.choose("6"); deck.replace(Collections.singletonList(new PageDeck.Page(2, 0, 0))); deck.insert(1, Collections.singletonList(new PageDeck.Page(-1, 0, 0)));
        // 4, blank, 1 (turned), beta 2, 3, 5, picture
        PageWriter.write(deck.all(), src, out, 0, DeskPages.PICTURES, null);
        try (PDDocument d = PDDocument.load(out)) {
            List<String> t = texts(d); DeskSelfTest.check(d.getNumberOfPages() == 7 && t.get(0).equals("ALFA4") && t.get(1).isEmpty() && t.get(2).contains("ALFA1") && t.get(3).equals("BETA2") && t.get(4).equals("ALFA3") && t.get(5).equals("ALFA5") && t.get(6).isEmpty(), "organizar páginas: ordem, substituição e página em branco " + t);
            DeskSelfTest.check(d.getPage(2).getRotation() == 90 && d.getPage(4).getRotation() == 90 && d.getPage(1).getCropBox().getWidth() == PDRectangle.A5.getWidth() && d.getPage(6).getMediaBox().getWidth() > d.getPage(6).getMediaBox().getHeight() && d.getPage(3).getMediaBox().getWidth() == 300, "rotação e tamanho das páginas");
            DeskSelfTest.check(index(d.getDocumentCatalog().getDocumentOutline()).equals(Arrays.asList("Parte", "ALFA cap. 1", "ALFA cap. 3", "ALFA cap. 4", "ALFA cap. 5")) && d.getPages().indexOf(d.getDocumentCatalog().getDocumentOutline().getFirstChild().getFirstChild().findDestinationPage(d)) == 2 && "Livro ALFA".equals(d.getDocumentInformation().getTitle()), "índice acompanha as páginas");
            List<PDAnnotation> one = d.getPage(2).getAnnotations(), four = d.getPage(0).getAnnotations(); DeskSelfTest.check(one.size() == 1 && d.getPages().indexOf(((PDPageDestination) ((PDAnnotationLink) one.get(0)).getDestination()).getPage()) == 0 && four.size() == 1 && d.getPages().indexOf(((PDPageDestination) ((PDAnnotationLink) four.get(0)).getDestination()).getPage()) == 2, "ligações entre páginas");
            DeskSelfTest.check(t.get(2).contains("Preenchido") && d.getDocumentCatalog().getAcroForm() == null, "formulário fica preenchido");
            DeskSelfTest.check(inside(d).equals(new TreeSet<>(Arrays.asList(1, 2, 3, 4, 5))), "imagens certas no ficheiro " + inside(d));
        }
        // Only page 5: nothing of the others stays hidden in the file.
        deck = new PageDeck(0, 6); deck.choose("5"); PageWriter.write(deck.selection(), src, out, 0, DeskPages.PICTURES, null);
        try (PDDocument d = PDDocument.load(out)) {
            int others = 0; for (COSObject o : d.getDocument().getObjects()) if (o.getObject() instanceof COSStream) { String s = new String(((COSStream) o.getObject()).createInputStream().readAllBytes(), "ISO-8859-1"); for (int i = 1; i <= 6; i++) if (i != 5 && s.contains("ALFA " + i)) others++; }
            DeskSelfTest.check(others == 0 && inside(d).equals(Collections.singleton(5)) && texts(d).equals(Collections.singletonList("ALFA5")), "página apagada não fica escondida no ficheiro " + inside(d));
        }
        deck = new PageDeck(0, 6); deck.choose("2"); deck.duplicate(); PageWriter.write(deck.all(), src, out, 5, DeskPages.PICTURES, null);
        try (PDDocument d = PDDocument.load(out)) { List<String> t = texts(d); BufferedImage r = new org.apache.pdfbox.rendering.PDFRenderer(d).renderImage(3); int ink = 0; for (int x = r.getWidth() / 2 - 12; x < r.getWidth() / 2 + 12; x++) for (int y = r.getHeight() - 34; y < r.getHeight() - 18; y++) if ((r.getRGB(x, y) & 255) < 128) ink++;
            DeskSelfTest.check(t.size() == 7 && t.get(0).endsWith("5") && t.get(1).contains("ALFA2") && t.get(1).endsWith("6") && t.get(2).contains("ALFA2") && t.get(2).endsWith("7") && !t.get(2).contains("6") && t.get(6).endsWith("11") && ink > 5, "numerar páginas, direito mesmo numa página rodada (" + ink + ") " + t); }
        boolean stopped; try { PageWriter.write(deck.all(), src, out, 0, DeskPages.PICTURES, (x, n) -> x < 2); stopped = false; } catch (PageWriter.Stopped e) { stopped = true; }
        DeskSelfTest.check(stopped && Arrays.equals(before, java.nio.file.Files.readAllBytes(a.toPath())), "cancelar; o original não muda");
        // 5.108 · PDF-05: another name of the original; PDF-09: all the parts or none; PDF-10: the draft; PDF-03: nobody watching.
        File link = new File(home, "atalho.pdf"); boolean linked; try { java.nio.file.Files.createLink(link.toPath(), a.toPath()); linked = true; } catch (IOException | UnsupportedOperationException none) { linked = false; }
        boolean kept = !linked || DeskPages.original(link, src); try { if (linked) { DeskPages.write(deck.all(), src, link, 0); kept = false; } } catch (IOException refused) { }
        DeskSelfTest.check(kept && DeskPages.original(new File(a.getParentFile(), "./a.pdf"), src) && !DeskPages.original(new File(home, "novo.pdf"), src) && Arrays.equals(before, java.nio.file.Files.readAllBytes(a.toPath())), "o original nunca é o destino, nem por outro nome");
        File parts = new File(home, "partes"); parts.mkdirs(); deck = new PageDeck(0, 6); List<File> made = DeskPages.split(deck.all(), src, parts, "a", PageDeck.parts(6, 4)); int good = parts.list().length;
        List<PageDeck.Page> bad = new ArrayList<>(deck.all()); bad.add(new PageDeck.Page(3, 0, 0)); List<PageWriter.Source> with = new ArrayList<>(src); with.add(source(new File(home, "desaparecido.pdf"), 1)); boolean failed; try { DeskPages.split(bad, with, parts, "b", PageDeck.parts(7, 3)); failed = false; } catch (IOException e) { failed = true; }
        DeskSelfTest.check(made.size() == 2 && good == 2 && failed && parts.list().length == 2, "dividir: todas as partes ou nenhuma");
        org.json.JSONObject draft = new org.json.JSONObject().put("deck", "0:5:90 -1:0:0 0:1:0").put("sources", new org.json.JSONArray().put(new org.json.JSONObject().put("path", a.getPath()).put("bytes", a.length()).put("at", a.lastModified()).put("picture", false).put("pages", 6)));
        boolean back = DeskPages.recover(draft, a) != null, other = DeskPages.recover(draft, b) == null; draft.put("deck", "0:9:0"); boolean outside = DeskPages.recover(draft, a) == null; draft.put("deck", "0:1:0").getJSONArray("sources").getJSONObject(0).put("bytes", 1);
        DeskSelfTest.check(back && other && outside && DeskPages.recover(draft, a) == null, "rascunho: volta igual, e nunca para um ficheiro que mudou");
    }
}
