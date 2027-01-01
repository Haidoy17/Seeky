package mz.bam.seeky.android;

import com.tom_roush.pdfbox.contentstream.operator.Operator;
import com.tom_roush.pdfbox.cos.*;
import com.tom_roush.pdfbox.io.MemoryUsageSetting;
import com.tom_roush.pdfbox.pdfparser.PDFStreamParser;
import com.tom_roush.pdfbox.pdmodel.*;
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle;
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font;
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject;
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.*;
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDAcroForm;
import com.tom_roush.pdfbox.util.Matrix;
import java.io.*;
import java.util.*;

/**
 * 5.107 · Escreve um PDF novo com as páginas de um {@link PageDeck}. O original nunca é alterado. O documento é montado
 * de raiz só com as páginas que ficam: uma página apagada não fica escondida dentro do ficheiro. O índice e as ligações
 * entre páginas passam a apontar para os lugares novos; os formulários ficam preenchidos como estão.
 * O computador usa uma cópia igual com o PDFBox dele (desktop/src; tools/run_tests.py confirma que são iguais).
 */
final class PageWriter {
    /** A PDF, or a picture (one page). */
    static final class Source { final File file; final boolean picture; final String name; final int pages; Source(File file, boolean picture, String name, int pages) { this.file = file; this.picture = picture; this.name = name; this.pages = pages; } }
    /** Each system decodes pictures its own way (with the turn saved by the camera). */
    interface Pictures { PDImageXObject read(PDDocument doc, File f) throws IOException; }
    interface Progress { /** False stops it. */ boolean at(int done, int total); }
    static final class Stopped extends IOException { Stopped() { super("Cancelado."); } }
    private static final COSName[] KEEP = {COSName.TYPE, COSName.MEDIA_BOX, COSName.CROP_BOX, COSName.BLEED_BOX, COSName.TRIM_BOX, COSName.ART_BOX, COSName.ROTATE, COSName.CONTENTS, COSName.RESOURCES, COSName.PARENT, COSName.getPDFName("Group"), COSName.getPDFName("UserUnit")};
    private static final int MARGIN = 18;
    /** Every PDF used stays open until the new one is written: more than this would fill the memory of a small phone. */
    static final int MAX_PDFS = 40;

    private PageWriter() {}

    /**
     * @param numbers the number written on the first page, or 0 for no numbers
     * @return what the person should look at in the new document (empty: nothing)
     */
    static List<String> write(List<PageDeck.Page> pages, List<Source> sources, File out, int numbers, Pictures pictures, Progress progress) throws IOException {
        if (pages.isEmpty()) throw new IOException("Não há páginas para guardar."); if (pages.size() > PageDeck.MAX) throw new IOException("São páginas a mais: o máximo é " + PageDeck.MAX + ".");
        Set<Integer> pdfs = new HashSet<>(); for (PageDeck.Page p : pages) if (!p.blank() && !sources.get(p.source).picture) pdfs.add(p.source); if (pdfs.size() > MAX_PDFS) throw new IOException("São PDF a mais de uma vez: o máximo é " + MAX_PDFS + ". Junte-os em duas vezes.");
        List<String> notes = new ArrayList<>();
        Map<Integer, PDDocument> open = new HashMap<>(); Map<Integer, PDImageXObject> images = new HashMap<>(); Map<COSDictionary, PDPage> first = new IdentityHashMap<>(); Map<PDDocument, Set<COSBase>> shared = new IdentityHashMap<>();
        try (PDDocument doc = new PDDocument(MemoryUsageSetting.setupMixed(24L << 20))) {
            List<Object[]> later = new ArrayList<>(); int done = 0;
            for (PageDeck.Page p : pages) {
                if (progress != null && !progress.at(done, pages.size())) throw new Stopped(); done++; // counted with or without somebody watching
                if (p.blank()) { PDPage page = new PDPage(near(pages, done - 1, sources, open, doc, notes)); doc.addPage(page); page.setRotation(p.turn); continue; }
                Source s = sources.get(p.source);
                if (s.picture) { PDImageXObject img = images.get(p.source); if (img == null) images.put(p.source, img = pictures.read(doc, s.file)); picture(doc, img).setRotation(p.turn); continue; }
                PDDocument from = open(open, sources, p.source, notes); PDPage old = from.getPage(p.page), page = doc.importPage(old);
                if (old.getResources() != null) page.setResources(used(from, old, shared)); // may come from the parent in the original
                COSDictionary dict = page.getCOSObject(); Set<COSName> keep = new HashSet<>(Arrays.asList(KEEP)); for (COSName k : new ArrayList<>(dict.keySet())) if (!keep.contains(k)) dict.removeItem(k);
                page.setRotation(((old.getRotation() + p.turn) % 360 + 360) % 360);
                if (!first.containsKey(old.getCOSObject())) first.put(old.getCOSObject(), page); later.add(new Object[]{old, page, from});
            }
            for (Object[] l : later) annotations((PDPage) l[0], (PDPage) l[1], (PDDocument) l[2], first);
            PDDocument base = open.get(0); if (base != null) { outline(base, doc, first); about(base, doc); }
            if (numbers > 0) { int n = numbers; for (PDPage page : doc.getPages()) number(doc, page, String.valueOf(n++)); }
            if (progress != null && !progress.at(pages.size(), pages.size())) throw new Stopped();
            doc.save(out);
            check(out, pages.size());
            return notes;
        } finally { for (PDDocument d : open.values()) try { d.close(); } catch (IOException ignored) {} }
    }
    /** The new file is opened again before anybody trusts it. */
    static void check(File out, int pages) throws IOException {
        try (PDDocument d = PDDocument.load(out, MemoryUsageSetting.setupMixed(16L << 20))) {
            int n = 0; for (PDPage p : d.getPages()) { PDRectangle b = p.getMediaBox(); if (b == null || !(b.getWidth() > 0) || !(b.getHeight() > 0)) throw new IOException("O PDF novo ficou com uma página sem tamanho. Não foi guardado."); n++; }
            if (n != pages) throw new IOException("O PDF novo ficou com " + n + " páginas em vez de " + pages + ". Não foi guardado.");
        }
    }
    private static PDDocument open(Map<Integer, PDDocument> open, List<Source> sources, int i, List<String> notes) throws IOException {
        PDDocument d = open.get(i); if (d != null) return d; d = PDDocument.load(sources.get(i).file, MemoryUsageSetting.setupMixed(24L << 20)); open.put(i, d);
        // A form filled in stays as it looks: its fields only work inside the original.
        try { PDAcroForm form = d.getDocumentCatalog().getAcroForm(); if (form != null && form.xfaIsDynamic()) notes.add("«" + sources.get(i).name + "» tem um formulário especial (XFA). Confirme se os campos aparecem no PDF novo."); else if (form != null && !form.getFields().isEmpty()) form.flatten(); }
        catch (Exception strange) { notes.add("Não foi possível fixar o formulário de «" + sources.get(i).name + "». Confirme os campos no PDF novo."); }
        return d;
    }
    /**
     * Some PDFs keep the pictures (and patterns) of every page in one list, or repeat the same ones in the list of each
     * page. Only those this page draws go with it; otherwise the pictures of a deleted page would stay in the file.
     */
    private static PDResources used(PDDocument from, PDPage page, Map<PDDocument, Set<COSBase>> known) {
        PDResources all = page.getResources(); Set<COSBase> shared = known.get(from);
        if (shared == null) {
            shared = Collections.newSetFromMap(new IdentityHashMap<>()); Map<COSBase, Boolean> seen = new IdentityHashMap<>();
            for (PDPage p : from.getPages()) if (p.getResources() != null) { Set<COSBase> here = Collections.newSetFromMap(new IdentityHashMap<>()); for (COSName kind : LISTS) { COSBase list = p.getResources().getCOSObject().getDictionaryObject(kind); if (list instanceof COSDictionary) for (COSName n : ((COSDictionary) list).keySet()) { COSBase x = ((COSDictionary) list).getDictionaryObject(n); if (x != null) here.add(x); } } for (COSBase x : here) if (seen.put(x, true) != null) shared.add(x); }
            known.put(from, shared);
        }
        boolean any = false; for (COSName kind : LISTS) { COSBase list = all.getCOSObject().getDictionaryObject(kind); if (list instanceof COSDictionary) for (COSName n : ((COSDictionary) list).keySet()) any |= shared.contains(((COSDictionary) list).getDictionaryObject(n)); } if (!any) return all;
        try {
            Map<COSName, COSDictionary> mine = new HashMap<>(); for (COSName kind : LISTS) mine.put(kind, new COSDictionary()); PDFStreamParser in = new PDFStreamParser(page); Object last = null;
            for (Object t; (t = in.parseNextToken()) != null; last = t) if (t instanceof Operator && last instanceof COSName) {
                String op = ((Operator) t).getName(); COSName kind = op.equals("Do") ? COSName.XOBJECT : op.equalsIgnoreCase("scn") ? COSName.PATTERN : null; COSBase list = kind == null ? null : all.getCOSObject().getDictionaryObject(kind); if (!(list instanceof COSDictionary)) continue;
                COSBase x = ((COSDictionary) list).getDictionaryObject((COSName) last); if (x instanceof COSDictionary && (kind == COSName.PATTERN || "Form".equals(((COSDictionary) x).getNameAsString(COSName.SUBTYPE))) && x instanceof COSStream && !((COSDictionary) x).containsKey(COSName.RESOURCES)) return all; // it draws with the page's own list
                if (x != null) mine.get(kind).setItem((COSName) last, ((COSDictionary) list).getItem((COSName) last));
            }
            COSDictionary own = new COSDictionary(all.getCOSObject()); for (COSName kind : LISTS) if (own.containsKey(kind)) own.setItem(kind, mine.get(kind)); return new PDResources(own);
        } catch (IOException | RuntimeException unreadable) { return all; }
    }
    private static final COSName[] LISTS = {COSName.XOBJECT, COSName.PATTERN};
    /** Links may go to a page, to the Internet, to an e-mail or to a telephone. Programs, scripts, forms that send data and other files stay out of the new document. */
    private static boolean harmless(COSDictionary action) {
        String kind = action.getNameAsString(COSName.S); if (kind == null) return false; if (kind.equals("GoTo")) return true;
        if (kind.equals("Named")) return Arrays.asList("NextPage", "PrevPage", "FirstPage", "LastPage").contains(String.valueOf(action.getNameAsString(COSName.N)));
        if (!kind.equals("URI")) return false; String to = action.getString(COSName.URI); return to != null && to.trim().toLowerCase(Locale.ROOT).matches("(?s)(https?://|mailto:|tel:|www\\.).*");
    }
    /** As seen on the screen: turned pages change width and height. */
    static PDRectangle seen(PDPage p, int turn) { PDRectangle b = p.getCropBox(); return ((p.getRotation() + turn) % 180 + 180) % 180 == 0 ? new PDRectangle(b.getWidth(), b.getHeight()) : new PDRectangle(b.getHeight(), b.getWidth()); }
    /** A blank page is as big as the page before it (or after it). */
    private static PDRectangle near(List<PageDeck.Page> pages, int at, List<Source> sources, Map<Integer, PDDocument> open, PDDocument doc, List<String> notes) throws IOException {
        for (int i = at - 1; i >= 0; i--) if (i < doc.getNumberOfPages()) return seen(doc.getPage(i), 0);
        for (int i = at + 1; i < pages.size(); i++) { PageDeck.Page p = pages.get(i); if (!p.blank() && !sources.get(p.source).picture) return seen(open(open, sources, p.source, notes).getPage(p.page), p.turn); }
        return PDRectangle.A4;
    }
    private static PDPage picture(PDDocument doc, PDImageXObject img) throws IOException {
        PDRectangle size = img.getWidth() > img.getHeight() ? new PDRectangle(PDRectangle.A4.getHeight(), PDRectangle.A4.getWidth()) : PDRectangle.A4; PDPage page = new PDPage(size); doc.addPage(page);
        float k = Math.min((size.getWidth() - 2 * MARGIN) / img.getWidth(), (size.getHeight() - 2 * MARGIN) / img.getHeight()), w = img.getWidth() * k, h = img.getHeight() * k;
        try (PDPageContentStream cs = new PDPageContentStream(doc, page)) { cs.drawImage(img, (size.getWidth() - w) / 2, (size.getHeight() - h) / 2, w, h); } return page;
    }
    /** Bottom centre, upright on the screen even when the page is turned. */
    private static void number(PDDocument doc, PDPage page, String n) throws IOException {
        PDRectangle b = page.getCropBox(); int r = ((page.getRotation() % 360) + 360) % 360; float m = 22, size = 10, half = PDType1Font.HELVETICA.getStringWidth(n) / 1000 * size / 2, x, y;
        if (r == 90) { x = b.getUpperRightX() - m; y = b.getLowerLeftY() + b.getHeight() / 2 - half; } else if (r == 180) { x = b.getLowerLeftX() + b.getWidth() / 2 + half; y = b.getUpperRightY() - m; }
        else if (r == 270) { x = b.getLowerLeftX() + m; y = b.getLowerLeftY() + b.getHeight() / 2 + half; } else { x = b.getLowerLeftX() + b.getWidth() / 2 - half; y = b.getLowerLeftY() + m; }
        // its own list of fonts: the original's may be shared by many pages
        PDResources own = new PDResources(); COSDictionary now = page.getResources() == null ? null : page.getResources().getCOSObject(); if (now != null) { for (Map.Entry<COSName, COSBase> e : now.entrySet()) { COSBase v = now.getDictionaryObject(e.getKey()); own.getCOSObject().setItem(e.getKey(), v instanceof COSDictionary && e.getKey().equals(COSName.FONT) ? new COSDictionary((COSDictionary) v) : e.getValue()); } } page.setResources(own);
        try (PDPageContentStream cs = new PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true)) { cs.beginText(); cs.setFont(PDType1Font.HELVETICA, size); cs.setTextMatrix(Matrix.getRotateInstance(Math.toRadians(r), x, y)); cs.showText(n); cs.endText(); }
    }

    // ---- ligações e notas da página ----
    private static void annotations(PDPage old, PDPage page, PDDocument from, Map<COSDictionary, PDPage> first) {
        COSBase list = old.getCOSObject().getDictionaryObject(COSName.ANNOTS); if (!(list instanceof COSArray)) return; Map<COSBase, COSDictionary> twins = new IdentityHashMap<>(); List<COSDictionary> all = new ArrayList<>();
        for (int i = 0; i < ((COSArray) list).size(); i++) { COSBase a = ((COSArray) list).getObject(i); if (a instanceof COSDictionary) { COSDictionary c = new COSDictionary((COSDictionary) a); twins.put(a, c); all.add(c); } }
        COSArray kept = new COSArray();
        for (COSDictionary a : all) {
            a.setItem(COSName.P, page); for (String k : new String[]{"StructParent", "AA", "PA"}) a.removeItem(COSName.getPDFName(k));
            for (String k : new String[]{"Popup", "Parent", "IRT"}) { COSName key = COSName.getPDFName(k); COSBase v = a.getDictionaryObject(key); if (v == null) continue; COSDictionary twin = twins.get(v); if (twin == null) a.removeItem(key); else a.setItem(key, twin); }
            String what = String.valueOf(a.getNameAsString(COSName.SUBTYPE)); if (Arrays.asList("RichMedia", "Movie", "Screen", "3D", "Widget").contains(what) && !a.containsKey(COSName.AP)) continue;
            boolean link = what.equals("Link"); COSBase dest = a.getDictionaryObject(COSName.DEST), act = a.getDictionaryObject(COSName.A);
            if (act != null && !(act instanceof COSDictionary && harmless((COSDictionary) act))) { a.removeItem(COSName.A); act = null; if (link && dest == null) continue; }
            if (act instanceof COSDictionary) {
                COSDictionary copy = new COSDictionary((COSDictionary) act); copy.removeItem(COSName.getPDFName("Next")); a.setItem(COSName.A, copy);
                if ("GoTo".equals(copy.getNameAsString(COSName.S))) { COSArray to = target(copy.getDictionaryObject(COSName.D), from, first); if (to == null) { if (link) continue; a.removeItem(COSName.A); } else copy.setItem(COSName.D, to); }
            }
            if (dest != null) { COSArray to = target(dest, from, first); if (to == null) { if (link && act == null) continue; a.removeItem(COSName.DEST); } else a.setItem(COSName.DEST, to); }
            kept.add(a);
        }
        if (kept.size() > 0) page.getCOSObject().setItem(COSName.ANNOTS, kept);
    }
    /** The same destination in the new document; null when that page is no longer there. */
    private static COSArray target(COSBase dest, PDDocument from, Map<COSDictionary, PDPage> first) {
        try {
            if (dest instanceof COSName || dest instanceof COSString) {
                com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDNamedDestination named = dest instanceof COSName ? new com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDNamedDestination((COSName) dest) : new com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDNamedDestination((COSString) dest);
                com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageDestination found = from.getDocumentCatalog().findNamedDestinationPage(named); if (found == null) return null; dest = found.getCOSObject();
            }
            if (!(dest instanceof COSArray) || ((COSArray) dest).size() == 0) return null; COSArray to = new COSArray(); COSArray old = (COSArray) dest; COSBase at = old.getObject(0);
            if (at instanceof COSNumber) { int i = ((COSNumber) at).intValue(); if (i < 0 || i >= from.getNumberOfPages()) return null; at = from.getPage(i).getCOSObject(); }
            PDPage page = at instanceof COSDictionary ? first.get(at) : null; if (page == null) return null; to.add(page.getCOSObject()); for (int i = 1; i < old.size(); i++) to.add(old.getObject(i)); return to;
        } catch (IOException | RuntimeException broken) { return null; }
    }

    // ---- índice e dados do documento ----
    private static void outline(PDDocument from, PDDocument doc, Map<COSDictionary, PDPage> first) {
        try {
            PDDocumentOutline old = from.getDocumentCatalog().getDocumentOutline(); if (old == null) return; PDDocumentOutline now = new PDDocumentOutline(); int[] left = {5000};
            for (PDOutlineItem i : old.children()) { PDOutlineItem copy = item(i, from, first, 0, left); if (copy != null) now.addLast(copy); if (left[0] <= 0) break; }
            if (now.hasChildren()) doc.getDocumentCatalog().setDocumentOutline(now);
        } catch (RuntimeException broken) { /* a damaged index is left out */ }
    }
    private static PDOutlineItem item(PDOutlineItem old, PDDocument from, Map<COSDictionary, PDPage> first, int depth, int[] left) {
        if (depth > 12 || left[0]-- <= 0) return null; PDOutlineItem now = new PDOutlineItem(); now.setTitle(old.getTitle() == null ? "" : old.getTitle()); now.setBold(old.isBold()); now.setItalic(old.isItalic());
        COSBase dest = old.getCOSObject().getDictionaryObject(COSName.DEST), act = old.getCOSObject().getDictionaryObject(COSName.A); if (dest == null && act instanceof COSDictionary) dest = ((COSDictionary) act).getDictionaryObject(COSName.D);
        COSArray to = target(dest, from, first); boolean any = false;
        for (PDOutlineItem i : old.children()) { PDOutlineItem kid = item(i, from, first, depth + 1, left); if (kid == null) continue; now.addLast(kid); if (to == null && !any) { COSBase d = kid.getCOSObject().getDictionaryObject(COSName.DEST); if (d instanceof COSArray) to = (COSArray) d; } any = true; if (left[0] <= 0) break; }
        if (to == null && !any) return null; if (to != null) now.getCOSObject().setItem(COSName.DEST, to); if (any && old.isNodeOpen()) now.openNode(); return now;
    }
    private static void about(PDDocument from, PDDocument doc) {
        PDDocumentInformation a = from.getDocumentInformation(), b = doc.getDocumentInformation(); if (a.getTitle() != null) b.setTitle(a.getTitle()); if (a.getAuthor() != null) b.setAuthor(a.getAuthor()); if (a.getSubject() != null) b.setSubject(a.getSubject()); if (a.getKeywords() != null) b.setKeywords(a.getKeywords()); if (a.getCreationDate() != null) b.setCreationDate(a.getCreationDate()); b.setModificationDate(Calendar.getInstance());
        COSDictionary c = from.getDocumentCatalog().getCOSObject(), d = doc.getDocumentCatalog().getCOSObject(); for (String k : new String[]{"OCProperties", "Lang"}) { COSBase v = c.getItem(COSName.getPDFName(k)); if (v != null) d.setItem(COSName.getPDFName(k), v); } // hidden layers stay hidden
    }
}
