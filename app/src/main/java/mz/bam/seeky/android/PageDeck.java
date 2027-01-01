package mz.bam.seeky.android;

import java.util.*;

/**
 * 5.107 · As páginas de um documento enquanto se organizam: ordem, rotação, selecção, anular e refazer. Não toca em
 * nenhum ficheiro (o PDF novo só se escreve ao guardar) e é a mesma no telemóvel e no computador.
 */
final class PageDeck {
    /** source: 0 is the document itself, 1… are the PDFs and pictures brought in; -1 is a blank page. */
    static final class Page {
        final int source, page, turn; Page(int source, int page, int turn) { this.source = source; this.page = page; this.turn = ((turn % 360) + 360) % 360; }
        boolean blank() { return source < 0; }
        Page turned(int by) { return new Page(source, page, turn + by); }
    }
    static final int MAX = 5000, HISTORY = 60;
    private List<Page> pages = new ArrayList<>(); private BitSet chosen = new BitSet();
    private static final class Step { final List<Page> pages; final BitSet chosen; Step(List<Page> p, BitSet c) { pages = p; chosen = c; } }
    private final ArrayDeque<Step> past = new ArrayDeque<>(), future = new ArrayDeque<>();

    PageDeck() {}
    /** PDF-16: organising is not removing secrets; said when the new document leaves pages of the first one out. */
    static final String SECRET = "Apagar páginas não garante que dados confidenciais desapareçam do ficheiro. Confirme antes de o enviar.";
    static boolean leavesOut(List<Page> pages, int first) { Set<Integer> in = new HashSet<>(); for (Page p : pages) if (p.source == 0 && !p.blank()) in.add(p.page); return in.size() < first; }
    PageDeck(int source, int count) { if (count > MAX) throw new IllegalArgumentException("São páginas a mais: o máximo é " + MAX + "."); for (int i = 0; i < count; i++) pages.add(new Page(source, i, 0)); }

    int size() { return pages.size(); }
    Page get(int i) { return pages.get(i); }
    List<Page> all() { return Collections.unmodifiableList(pages); }
    boolean changed() { return !past.isEmpty(); }

    // ---- selecção ----
    boolean chosen(int i) { return chosen.get(i); }
    int count() { return chosen.cardinality(); }
    void toggle(int i) { if (i >= 0 && i < size()) chosen.flip(i); }
    void choose(int from, int to, boolean on) { chosen.set(Math.max(0, Math.min(from, to)), Math.min(size(), Math.max(from, to) + 1), on); }
    void none() { chosen.clear(); }
    void every() { chosen.set(0, size()); }
    /** The odd (1, 3, 5…) or even pages, as they are numbered now. */
    void alternate(boolean odd) { chosen.clear(); for (int i = odd ? 0 : 1; i < size(); i += 2) chosen.set(i); }
    void invert() { chosen.flip(0, size()); }
    List<Page> selection() { List<Page> out = new ArrayList<>(); for (int i = chosen.nextSetBit(0); i >= 0; i = chosen.nextSetBit(i + 1)) out.add(pages.get(i)); return out; }
    /** "1-3, 7, 10-" in this document of n pages; null when it cannot be read. */
    static BitSet range(String text, int n) {
        BitSet out = new BitSet(); String t = text == null ? "" : text.replaceAll("\\s*[-–—]\\s*", "-").replaceAll("[;\\s]+", ",");
        for (String part : t.split(",")) {
            if (part.isEmpty()) continue; if (!part.matches("\\d{1,6}|\\d{1,6}-\\d{0,6}|-\\d{1,6}")) return null; int dash = part.indexOf('-');
            int from = dash == 0 ? 1 : Integer.parseInt(dash < 0 ? part : part.substring(0, dash)), to = dash < 0 ? from : dash == part.length() - 1 ? n : Integer.parseInt(part.substring(dash + 1));
            if (from > to) { int x = from; from = to; to = x; } if (from < 1 || to > n) return null; out.set(from - 1, to);
        }
        return out.isEmpty() ? null : out;
    }
    boolean choose(String range) { BitSet b = range(range, size()); if (b == null) return false; chosen = b; return true; }
    /** The numbers chosen, short: "1-3, 7". */
    String label() {
        StringBuilder s = new StringBuilder(); for (int i = chosen.nextSetBit(0); i >= 0; ) { int end = chosen.nextClearBit(i); if (s.length() > 0) s.append(", "); s.append(i + 1); if (end - i > 1) s.append(end - i == 2 ? ", " : "-").append(end); i = chosen.nextSetBit(end); } return s.toString();
    }

    // ---- mudanças (todas se podem anular) ----
    private void keep() { past.push(new Step(new ArrayList<>(pages), (BitSet) chosen.clone())); while (past.size() > HISTORY) past.removeLast(); future.clear(); }
    boolean canUndo() { return !past.isEmpty(); }
    boolean canRedo() { return !future.isEmpty(); }
    boolean undo() { return swap(past, future); }
    boolean redo() { return swap(future, past); }
    private boolean swap(ArrayDeque<Step> from, ArrayDeque<Step> to) { if (from.isEmpty()) return false; to.push(new Step(pages, chosen)); Step s = from.pop(); pages = new ArrayList<>(s.pages); chosen = (BitSet) s.chosen.clone(); return true; }

    /** One page dragged to another place; the selection goes with the pages. */
    void move(int from, int to) {
        if (from == to || from < 0 || to < 0 || from >= size() || to >= size()) return; keep(); List<Boolean> marks = marks(); pages.add(to, pages.remove(from)); marks.add(to, marks.remove(from)); marks(marks);
    }
    private List<Boolean> marks() { List<Boolean> m = new ArrayList<>(); for (int i = 0; i < size(); i++) m.add(chosen.get(i)); return m; }
    private void marks(List<Boolean> m) { chosen.clear(); for (int i = 0; i < m.size(); i++) if (m.get(i)) chosen.set(i); }
    /** The chosen pages together, before the page that is now at this place (size() = the end); they stay chosen. */
    void moveChosen(int before) {
        if (count() == 0) return; List<Page> moved = selection(), rest = new ArrayList<>(); int at = 0;
        for (int i = 0; i < size(); i++) if (!chosen.get(i)) { rest.add(pages.get(i)); if (i < before) at++; }
        List<Page> now = new ArrayList<>(rest); now.addAll(at, moved); if (now.equals(pages)) return; keep(); pages = now; chosen.clear(); chosen.set(at, at + moved.size());
    }
    void turn(int degrees) { if (count() == 0) return; keep(); for (int i = chosen.nextSetBit(0); i >= 0; i = chosen.nextSetBit(i + 1)) pages.set(i, pages.get(i).turned(degrees)); }
    /** False when nothing would be left. */
    boolean delete() {
        if (count() == 0 || count() == size()) return false; keep(); List<Page> now = new ArrayList<>(); for (int i = 0; i < size(); i++) if (!chosen.get(i)) now.add(pages.get(i)); pages = now; chosen.clear(); return true;
    }
    /** Each copy goes right after its page; the copies stay chosen. */
    boolean duplicate() {
        if (count() == 0 || size() + count() > MAX) return false; keep(); List<Page> now = new ArrayList<>(); BitSet copies = new BitSet();
        for (int i = 0; i < size(); i++) { now.add(pages.get(i)); if (chosen.get(i)) { copies.set(now.size()); now.add(pages.get(i)); } } pages = now; chosen = copies; return true;
    }
    /** New pages before the page at this place (size() = the end); they stay chosen. */
    boolean insert(int before, List<Page> added) {
        if (added.isEmpty() || size() + added.size() > MAX) return false; int at = Math.max(0, Math.min(size(), before)); keep(); pages.addAll(at, added); chosen.clear(); chosen.set(at, at + added.size()); return true;
    }
    /** As many new pages as chosen ones: each takes the place of one. Otherwise all go where the first chosen one was. */
    boolean replace(List<Page> added) {
        int n = count(); if (n == 0 || added.isEmpty() || size() - n + added.size() > MAX) return false; int first = chosen.nextSetBit(0); keep();
        if (n == added.size()) { int k = 0; for (int i = first; i >= 0; i = chosen.nextSetBit(i + 1)) pages.set(i, added.get(k++)); return true; }
        List<Page> now = new ArrayList<>(); for (int i = 0; i < size(); i++) { if (i == first) now.addAll(added); if (!chosen.get(i)) now.add(pages.get(i)); }
        pages = now; chosen.clear(); chosen.set(first, first + added.size()); return true;
    }
    /** The chosen pages in the opposite order (all of them when none is chosen). */
    void reverse() {
        List<Integer> at = new ArrayList<>(); for (int i = 0; i < size(); i++) if (count() == 0 || chosen.get(i)) at.add(i); if (at.size() < 2) return; keep();
        for (int a = 0, b = at.size() - 1; a < b; a++, b--) Collections.swap(pages, at.get(a), at.get(b));
    }
    /** Parts of so many pages: {first, last} of each, counted from 0. */
    static List<int[]> parts(int size, int each) { List<int[]> out = new ArrayList<>(); if (each > 0) for (int i = 0; i < size; i += each) out.add(new int[]{i, Math.min(size, i + each) - 1}); return out; }

    // ---- para o ecrã voltar igual ----
    String save() { StringBuilder s = new StringBuilder(); for (Page p : pages) s.append(p.source).append(':').append(p.page).append(':').append(p.turn).append(' '); return s.toString().trim(); }
    static PageDeck load(String text) {
        PageDeck d = new PageDeck(); if (text != null) for (String p : text.split(" ")) { String[] x = p.split(":"); if (x.length == 3) d.pages.add(new Page(Integer.parseInt(x[0]), Integer.parseInt(x[1]), Integer.parseInt(x[2]))); } return d;
    }
}
