package mz.bam.seeky.android;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.Normalizer;
import java.util.*;

/**
 * 5.106 · As marcações dos livros e dos versículos, iguais no telemóvel e no computador. Os dois lados guardam-nas de
 * maneiras diferentes (posição na página, texto do capítulo, cor do versículo), por isso cada marcação viaja pelo que
 * tem em comum: o livro (o mesmo ficheiro: nome e tamanho), a página ou capítulo, as palavras marcadas, a cor e a nota.
 * A versão mais recente ganha; apagada num lado, fica apagada nos dois. Uma marcação de um livro que ainda não está
 * neste aparelho espera por ele.
 */
final class MarkSync {
    static final int MAX = 8000, MAX_TEXT = 4000, MAX_NOTE = 20000, MAX_CHARS = 3000000;
    static final String BIBLE = "bible";
    static final class Mark {
        String key = "", name = "", type = "", text = "", kind = "highlight", note = "", place = "";
        long bytes, created, updated; int part;
        /** gone: deleted; placed: it is in this device's own marks (false while the book is not here). */
        boolean gone, placed;
        String book() { return type.equals(BIBLE) ? BIBLE : bookKey(name, bytes); }
        String face() { return kind + "\u0001" + note; }
        Mark copy() { Mark m = new Mark(); m.key = key; m.name = name; m.type = type; m.text = text; m.kind = kind; m.note = note; m.place = place; m.bytes = bytes; m.created = created; m.updated = updated; m.part = part; m.gone = gone; m.placed = placed; return m; }
    }
    /** One device: what it remembers of the last sync (rows) and its own marks. */
    interface Side {
        List<Mark> rows() throws Exception;
        void row(Mark m) throws Exception;
        /** The books that are on this device now (always with {@link #BIBLE}). */
        Set<String> books() throws Exception;
        List<Mark> here() throws Exception;
        /** Adds a mark that came from the other side; false when it cannot be shown here. */
        boolean place(Mark m) throws Exception;
        void change(Mark m) throws Exception;
        void remove(Mark m) throws Exception;
    }

    static String bookKey(String name, long bytes) { return Rules.normalize(name == null ? "" : name).trim() + "|" + bytes; }
    static String type(String name) {
        String n = name == null ? "" : name.toLowerCase(Locale.ROOT);
        return n.endsWith(".pdf") ? "pdf" : n.endsWith(".epub") ? "epub" : n.endsWith(".docx") ? "docx" : n.endsWith(".txt") || n.endsWith(".md") ? "text" : "other";
    }
    static String style(String kind) { int d = kind.indexOf('-'); return d < 0 ? kind : kind.substring(0, d); }
    static boolean valid(String kind) { return kind != null && kind.matches("note|(highlight|underline|strike|squiggle)(-(yellow|green|blue|pink|orange|purple))?"); }
    /** The same words in the same place of the same book, whatever the colour or the note. */
    static String key(Mark m) {
        String words = squeeze(m.text); if (words.isEmpty()) return "";
        // Pages and EPUB chapters are numbered alike on both sides; the parts of a text or Word file are not.
        int part = m.type.equals("pdf") || m.type.equals("epub") ? m.part : -1;
        return "m" + hash(m.book() + "|" + (m.type.equals(BIBLE) ? "" : style(m.kind)) + "|" + part + "|" + (words.length() > 600 ? words.substring(0, 600) : words));
    }
    static String hash(String s) {
        try { byte[] d = MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)); StringBuilder b = new StringBuilder(); for (int i = 0; i < 20; i++) b.append(String.format(Locale.ROOT, "%02x", d[i] & 255)); return b.toString(); }
        catch (Exception e) { throw new IllegalStateException(e); }
    }

    // ---- palavras ----
    /** Letters and digits only, without accents or case: line breaks, hyphens, quotes and ligatures differ between readers. */
    static String squeeze(String s) { return squeeze(s, null); }
    private static String squeeze(String s, List<Integer> map) {
        StringBuilder out = new StringBuilder(); if (s == null) return "";
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < 128) { if (Character.isLetterOrDigit(c)) { out.append(Character.toLowerCase(c)); if (map != null) map.add(i); } continue; }
            if (c == '\u2026') continue;
            String flat = Normalizer.normalize(String.valueOf(c), Normalizer.Form.NFKD);
            for (int k = 0; k < flat.length(); k++) { char f = flat.charAt(k); if (Character.isLetterOrDigit(f)) { out.append(Character.toLowerCase(f)); if (map != null) map.add(i); } }
        }
        return out.toString();
    }
    /** Where the marked words are in a page's text: {start, end}, or null. */
    static int[] find(String page, String words) {
        String want = squeeze(words); if (want.isEmpty() || page == null) return null;
        List<Integer> map = new ArrayList<>(); String flat = squeeze(page, map);
        // A whole word when there is one ("Deus" and not "Deuses").
        int at = -1, first = -1;
        while ((at = flat.indexOf(want, at + 1)) >= 0) {
            int s = map.get(at), e = map.get(at + want.length() - 1) + 1; if (first < 0) first = at;
            if ((s == 0 || !Character.isLetterOrDigit(page.charAt(s - 1))) && (e >= page.length() || !Character.isLetterOrDigit(page.charAt(e)))) return new int[]{s, e};
        }
        return first < 0 ? null : new int[]{map.get(first), map.get(first + want.length() - 1) + 1};
    }

    // ---- versículos: "Génesis:1:3" ----
    static final String[] COLOURS = {"yellow", "green", "blue", "pink", "orange", "purple"};
    static Mark verse(String ref, String colour, long created) { Mark m = new Mark(); m.type = BIBLE; m.text = ref; m.place = ref; m.kind = colour.equals("yellow") ? "highlight" : "highlight-" + colour; m.created = created; m.key = key(m); return m; }
    static int colour(String kind) { int d = kind.indexOf('-'); return d < 0 ? 0 : Math.max(0, Arrays.asList(COLOURS).indexOf(kind.substring(d + 1))); }

    // ---- juntar ----
    /** Compares the device's marks with what was remembered: new, changed and deleted ones get the time they were noticed. */
    static List<Mark> scan(Side side, long now) throws Exception {
        Map<String, Mark> rows = new LinkedHashMap<>(); for (Mark r : side.rows()) rows.put(r.key, r);
        Set<String> books = side.books(); Map<String, Mark> here = new LinkedHashMap<>();
        for (Mark m : side.here()) { if (m.key.isEmpty()) m.key = key(m); if (!m.key.isEmpty() && !here.containsKey(m.key)) here.put(m.key, m); }
        for (Mark m : here.values()) {
            Mark r = rows.get(m.key);
            if (r != null && !r.gone && r.face().equals(m.face())) { if (!r.placed) { r.placed = true; side.row(r); } continue; }
            m.updated = r == null ? (m.created > 0 ? Math.min(m.created, now) : now) : Math.max(now, r.updated + 1); m.placed = true; m.gone = false; if (r != null && r.created > 0) m.created = r.created;
            rows.put(m.key, m); side.row(m);
        }
        // Many marks missing at once is a restored copy or a lost database, not someone deleting them: they come back.
        int placed = 0, missing = 0; for (Mark r : rows.values()) if (r.placed && !r.gone && books.contains(r.book())) { placed++; if (!here.containsKey(r.key)) missing++; }
        boolean lost = missing > 30 && missing * 2 > placed;
        for (Mark r : rows.values()) {
            if (r.gone || here.containsKey(r.key)) continue; boolean book = books.contains(r.book());
            if (r.placed && book && !lost) { r.gone = true; r.placed = false; r.updated = Math.max(now, r.updated + 1); side.row(r); }
            else if (r.placed) { r.placed = false; side.row(r); } // the book left this device: its marks wait for it
            else if (book && put(side, r)) { r.placed = true; side.row(r); }
        }
        return new ArrayList<>(rows.values());
    }
    /** A book that cannot be read now (moved, damaged) keeps its mark waiting; the others go on. */
    static boolean put(Side side, Mark m) { try { return side.place(m); } catch (Exception unreadable) { return false; } }
    /** What goes to the other side: the newest first, within limits. */
    static List<Mark> export(List<Mark> rows, long now) {
        List<Mark> all = new ArrayList<>(rows), out = new ArrayList<>(); Collections.sort(all, (a, b) -> Long.compare(b.updated, a.updated)); long chars = 0;
        for (Mark m : all) {
            if (m.gone && now - m.updated > 400L * 86400000L) continue;
            if (!m.gone) chars += m.text.length() + m.note.length() + m.name.length();
            if (out.size() >= MAX || chars > MAX_CHARS) break; out.add(m);
        }
        return out;
    }
    static boolean newer(Mark r, Mark mine) {
        if (mine == null) return !r.gone;
        if (r.updated != mine.updated) return r.updated > mine.updated;
        return r.gone != mine.gone ? r.gone : !r.gone && r.face().compareTo(mine.face()) > 0; // the same instant: both sides choose alike
    }
    /** Brings the other side's newer marks here (after {@link #scan}). */
    static int apply(Side side, List<Mark> remote) throws Exception {
        if (remote.isEmpty()) return 0; Map<String, Mark> rows = new HashMap<>(); for (Mark r : side.rows()) rows.put(r.key, r);
        Set<String> books = side.books(); int n = 0;
        for (Mark r : remote) {
            Mark mine = rows.get(r.key); if (!newer(r, mine)) continue; Mark m = r.copy(); boolean had = mine != null && mine.placed && !mine.gone;
            if (r.gone) { m = mine; m.gone = true; m.placed = false; m.updated = r.updated; if (had) side.remove(m); }
            else if (had) { side.change(m); m.placed = true; }
            else m.placed = books.contains(m.book()) && put(side, m);
            side.row(m); rows.put(m.key, m); n++;
        }
        return n;
    }
    private MarkSync() {}
}
