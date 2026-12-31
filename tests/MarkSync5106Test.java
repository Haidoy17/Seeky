package mz.bam.seeky.android;

import java.util.*;

/** 5.106: marks found by their words, and both sides ending with the same ones. */
public final class MarkSync5106Test {
    static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); }
    /** A device in memory: books with their text, marks and what was remembered. */
    static final class Device implements MarkSync.Side {
        final Map<String, MarkSync.Mark> rows = new LinkedHashMap<>(), own = new LinkedHashMap<>(); final Set<String> books = new HashSet<>();
        public List<MarkSync.Mark> rows() { List<MarkSync.Mark> l = new ArrayList<>(); for (MarkSync.Mark m : rows.values()) l.add(m.copy()); return l; }
        public void row(MarkSync.Mark m) { rows.put(m.key, m.copy()); }
        public Set<String> books() { Set<String> b = new HashSet<>(books); b.add(MarkSync.BIBLE); return b; }
        public List<MarkSync.Mark> here() { List<MarkSync.Mark> l = new ArrayList<>(); for (MarkSync.Mark m : own.values()) if (books().contains(m.book())) l.add(m.copy()); return l; }
        String broken = "-"; public boolean place(MarkSync.Mark m) throws Exception { if (m.name.equals(broken)) throw new java.io.IOException("x"); own.put(m.key, m.copy()); return true; }
        public void change(MarkSync.Mark m) { own.put(m.key, m.copy()); }
        public void remove(MarkSync.Mark m) { own.remove(m.key); }
        MarkSync.Mark add(String book, int part, String text, String kind, String note, long at) { MarkSync.Mark m = new MarkSync.Mark(); m.name = book; m.bytes = 100; m.type = MarkSync.type(book); m.part = part; m.text = text; m.kind = kind; m.note = note; m.created = at; m.key = MarkSync.key(m); own.put(m.key, m); books.add(m.book()); return m; }
    }
    static long clock = 1000000;
    static int one(Device from, Device to) throws Exception { clock += 1000; List<MarkSync.Mark> sent = MarkSync.export(MarkSync.scan(from, clock), clock); clock += 1000; MarkSync.scan(to, clock); return MarkSync.apply(to, sent); }
    static void both(Device a, Device b) throws Exception { one(a, b); one(b, a); }
    static String view(Device d) { TreeSet<String> s = new TreeSet<>(); for (MarkSync.Mark m : d.own.values()) s.add(m.text + "/" + m.kind + "/" + m.note); return s.toString(); }

    public static void main(String[] a) throws Exception {
        // The same words with other line breaks, hyphens, quotes, ligatures and accents.
        String page = "No princ\u00edpio criou Deus\nos c\u00e9us e a ter-\nra. A \ufb01del \u201cpalavra\u201d de Deus. Deuses falsos.";
        int[] at = MarkSync.find(page, "criou Deus os c\u00e9us e a terra"); check(at != null && page.substring(at[0], at[1]).equals("criou Deus\nos c\u00e9us e a ter-\nra"), "hifen e linha");
        at = MarkSync.find(page, "fiel"); check(at == null, "palavra diferente"); at = MarkSync.find(page, "fidel \"palavra\""); check(at != null && page.substring(at[0], at[1]).startsWith("\ufb01del"), "ligadura");
        at = MarkSync.find("Deuses falsos e Deus vivo", "Deus"); check(at[0] == 16, "palavra inteira primeiro"); check(MarkSync.find("abc", "") == null && MarkSync.find("abc", "...") == null, "sem letras");
        String[] kinds = {"highlight", "highlight-green", "underline", "strike-pink", "squiggle", "note"}; for (String k : kinds) check(MarkSync.valid(k), k); check(!MarkSync.valid("highlight-black") && !MarkSync.valid("note-blue") && !MarkSync.valid("x"), "tipos inventados");

        Device phone = new Device(), pc = new Device();
        MarkSync.Mark m = phone.add("Livro.pdf", 3, "Porque Deus amou o mundo", "highlight-green", "", 5000); phone.books.add(m.book()); pc.books.add(m.book());
        pc.add("Livro.pdf", 9, "outra frase", "highlight", "nota do computador", 6000);
        both(phone, pc); check(view(phone).equals(view(pc)) && phone.own.size() == 2, "os dois com as duas: " + view(phone) + view(pc));
        // The same words marked in each side with other line breaks: one mark, the newest colour.
        phone.add("Livro.pdf", 1, "muitas\nvezes", "highlight", "", 7000); pc.add("Livro.pdf", 1, "muitas vezes", "highlight-blue", "", 8000); both(phone, pc); check(phone.own.size() == 3 && view(phone).contains("highlight-blue") && pc.own.size() == 3, "uma s\u00f3: " + view(phone));
        // Colour and note changed on the computer.
        MarkSync.Mark c = pc.own.get(m.key); c.kind = "highlight-pink"; c.note = "importante"; both(phone, pc); check(phone.own.get(m.key).kind.equals("highlight-pink") && phone.own.get(m.key).note.equals("importante"), "cor e nota");
        check(one(phone, pc) == 0 && one(pc, phone) == 0, "calma");
        // Deleted on the phone; it does not come back.
        phone.own.remove(m.key); both(phone, pc); both(pc, phone); check(!pc.own.containsKey(m.key) && !phone.own.containsKey(m.key), "apagada nos dois");
        // Marked again later: it is new.
        phone.add("Livro.pdf", 3, "Porque Deus amou o mundo", "highlight", "", clock); both(phone, pc); check(pc.own.containsKey(m.key), "marcada outra vez");
        // A book that is not on the computer yet: the mark waits, is not deleted, and appears with the book.
        MarkSync.Mark w = phone.add("Outro.epub", 2, "espera por mim", "underline", "", 9000); both(phone, pc); both(phone, pc); check(!pc.own.containsKey(w.key) && phone.own.containsKey(w.key), "espera");
        pc.books.add(w.book()); both(phone, pc); check(pc.own.containsKey(w.key) && phone.own.containsKey(w.key), "chegou com o livro");
        // The book leaves the computer (file moved away): the phone keeps the mark.
        pc.books.remove(w.book()); pc.own.remove(w.key); both(phone, pc); check(phone.own.containsKey(w.key), "livro fora do computador"); pc.books.add(w.book()); both(phone, pc); check(pc.own.containsKey(w.key), "voltou");
        // A book that cannot be read does not stop the others.
        pc.broken = "Partido.pdf"; MarkSync.Mark bad = phone.add("Partido.pdf", 1, "ilegível", "highlight", "", 9500), good = phone.add("Livro.pdf", 2, "esta passa", "highlight", "", 9400); pc.books.add(bad.book()); both(phone, pc); check(pc.own.containsKey(good.key) && !pc.own.containsKey(bad.key) && phone.own.containsKey(bad.key), "livro partido"); pc.broken = "-"; both(phone, pc); check(pc.own.containsKey(bad.key), "livro reparado");
        // Verses.
        MarkSync.Mark v = MarkSync.verse("Jo\u00e3o:3:16", "blue", 100); phone.own.put(v.key, v); both(phone, pc); check(pc.own.get(v.key).kind.equals("highlight-blue"), "vers\u00edculo");
        phone.own.remove(v.key); MarkSync.Mark v2 = MarkSync.verse("Jo\u00e3o:3:16", "pink", 100); check(v2.key.equals(v.key), "a cor n\u00e3o muda a identidade"); phone.own.put(v2.key, v2); both(phone, pc); check(pc.own.get(v.key).kind.equals("highlight-pink"), "vers\u00edculo de outra cor");
        // A lost database is not a deletion of everything.
        for (int i = 0; i < 80; i++) phone.add("Livro.pdf", 20 + i, "frase n\u00famero " + i, "highlight", "", 10000 + i); both(phone, pc); int had = pc.own.size(); phone.own.clear(); both(phone, pc); check(pc.own.size() == had && phone.own.size() == had, "recuperadas " + phone.own.size() + "/" + had);
        // Text files are divided in other ways on each side.
        MarkSync.Mark t = phone.add("notas.txt", 0, "linha do texto", "highlight", "", 5); MarkSync.Mark t2 = t.copy(); t2.part = 4; check(MarkSync.key(t2).equals(t.key), "parte do texto"); 
        System.out.println("MARK SYNC PASS");
    }
}
