package mz.bam.seeky.android;

import java.util.*;

/** 5.107: organizing pages, with undo. */
public final class PageDeck5107Test {
    static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); }
    static String see(PageDeck d) { StringBuilder s = new StringBuilder(); for (int i = 0; i < d.size(); i++) { PageDeck.Page p = d.get(i); s.append(i == 0 ? "" : " ").append(d.chosen(i) ? "*" : "").append(p.blank() ? "_" : (p.source == 0 ? "" : (char) ('a' + p.source - 1) + "") + (p.page + 1)).append(p.turn == 0 ? "" : "@" + p.turn); } return s.toString(); }
    static void is(PageDeck d, String want) { check(see(d).equals(want), "«" + see(d) + "» em vez de «" + want + "»"); }
    static List<PageDeck.Page> from(int source, int... pages) { List<PageDeck.Page> l = new ArrayList<>(); for (int p : pages) l.add(new PageDeck.Page(source, p - 1, 0)); return l; }
    public static void main(String[] a) {
        PageDeck d = new PageDeck(0, 6); is(d, "1 2 3 4 5 6"); check(!d.changed() && !d.undo(), "nada para anular");
        d.toggle(1); d.move(1, 4); is(d, "1 3 4 5 *2 6"); d.move(4, 0); is(d, "*2 1 3 4 5 6"); d.undo(); d.undo(); is(d, "1 *2 3 4 5 6"); d.redo(); is(d, "1 3 4 5 *2 6"); d.undo(); d.none();
        check(d.choose("2, 4-5"), "intervalo"); check(d.label().equals("2, 4, 5"), d.label()); d.moveChosen(0); is(d, "*2 *4 *5 1 3 6"); d.moveChosen(6); is(d, "1 3 6 *2 *4 *5"); d.moveChosen(6); d.undo(); is(d, "*2 *4 *5 1 3 6"); d.undo(); is(d, "1 *2 3 *4 *5 6");
        d.moveChosen(3); is(d, "1 3 *2 *4 *5 6"); d.undo();
        d.turn(90); d.turn(-180); is(d, "1 *2@270 3 *4@270 *5@270 6"); d.undo(); d.undo();
        check(d.delete(), "apagar"); is(d, "1 3 6"); d.every(); check(!d.delete(), "nunca fica vazio"); d.undo(); is(d, "1 *2 3 *4 *5 6");
        check(d.duplicate(), "duplicar"); is(d, "1 2 *2 3 4 *4 5 *5 6"); d.undo();
        check(d.replace(from(1, 7, 8, 9)), "uma por uma"); is(d, "1 *a7 3 *a8 *a9 6"); d.undo(); check(d.replace(from(1, 3)), "três por uma"); is(d, "1 *a3 3 6"); d.undo();
        d.none(); check(!d.replace(from(1, 1)), "sem selecção"); d.choose("6"); d.replace(from(2, 1, 2)); is(d, "1 2 3 4 5 *b1 *b2"); d.undo();
        d.insert(1, Collections.singletonList(new PageDeck.Page(-1, 0, 0))); is(d, "1 *_ 2 3 4 5 6"); d.insert(99, from(1, 1)); is(d, "1 _ 2 3 4 5 6 *a1"); d.undo(); d.undo();
        d.none(); d.reverse(); is(d, "6 5 4 3 2 1"); d.undo(); d.alternate(true); is(d, "*1 2 *3 4 *5 6"); d.reverse(); is(d, "*5 2 *3 4 *1 6"); d.undo(); d.alternate(false); check(d.label().equals("2, 4, 6"), d.label()); d.invert(); check(d.label().equals("1, 3, 5"), "inverter");
        for (String bad : new String[]{"", "0", "7", "2-9", "a", "1--2", "3-x"}) check(PageDeck.range(bad, 6) == null, bad); check(PageDeck.range("4 - ", 6).cardinality() == 3 && PageDeck.range("-2", 6).cardinality() == 2 && PageDeck.range("5-3 1", 6).cardinality() == 4, "intervalos abertos");
        d.choose("1-3, 5"); check(d.label().equals("1-3, 5"), d.label());
        List<int[]> p = PageDeck.parts(7, 3); check(p.size() == 3 && p.get(2)[0] == 6 && p.get(2)[1] == 6 && PageDeck.parts(5, 0).isEmpty(), "partes");
        d.turn(90); d.insert(0, Collections.singletonList(new PageDeck.Page(-1, 0, 0))); PageDeck back = PageDeck.load(d.save()); d.none(); check(see(back).equals(see(d)), "guardar e voltar");
        for (int i = 0; i < 200; i++) d.move(0, 1); int n = 0; while (d.undo()) n++; check(n == PageDeck.HISTORY, "" + n);
        System.out.println("PAGE DECK PASS");
    }
}
