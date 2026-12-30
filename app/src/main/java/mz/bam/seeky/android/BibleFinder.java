package mz.bam.seeky.android;

import java.text.Normalizer;
import java.util.*;

/**
 * 5.60 · Encontrar a passagem a partir de um trecho: "da sua plenitude nos tem dado graça sobre graça" → João 1:16.
 * An index of the words of every verse of a Bible (accents, capitals, plurals and small words do not matter), so a
 * remembered phrase finds its verse even when written in another translation or with words in another order.
 * 5.100: serve qualquer trecho — uma palavra ou começo de palavra, uma expressão de palavras pequenas ("eu sou"), um
 * trecho com erros de escrita, ou um texto comprido que apanha vários versículos seguidos (João 3:16-17). Dentro do
 * mesmo número de palavras certas, ganha o versículo que as tem pela mesma ordem.
 * Shared by Android and Windows; Seeky IA covers what the words alone cannot (see {@link #aiPrompt}).
 */
final class BibleFinder {
    interface Sink { void verse(String book, int chapter, int verse, String text); }
    interface Source { void each(Sink sink) throws Exception; }
    static final class Hit {
        final String book, text; final int chapter, verse, last; final double score;
        /** How much of the snippet is in the text in the same order (0–1) and how many telling words it had. */
        final double order; final int asked;
        boolean leads; // the verse begins with the snippet
        Hit(String book, int chapter, int verse, int last, String text, double score, double order, int asked) { this.book = book; this.chapter = chapter; this.verse = verse; this.last = last; this.text = text; this.score = score; this.order = order; this.asked = asked; }
        double rank() { return score + order + (leads ? 0.03 : 0); }
        String title() { return book + " " + chapter + ":" + verse + (last > verse ? "-" + last : ""); }
        BibleReferences.Reference reference() { return BibleReferences.lookup(title()); }
    }

    static final Set<String> SMALL = new HashSet<>(Arrays.asList((
        "a o e as os de do da dos das em no na nos nas um uma uns umas que se por para com sem ao aos à às é era foi ser são sou "
        + "ele ela eles elas eu tu nós vós me te lhe lhes vos seu sua seus suas meu minha meus minhas teu tua teus tuas nosso nossa nossos nossas "
        + "dele dela deles delas este esta estes estas esse essa esses essas aquele aquela isto isso aquilo mas ou nem como quando onde "
        + "não sim já também só mais muito muita pelo pela pelos pelas num numa sobre até entre então porque pois quem qual quais tem têm "
        + "há havia todo toda todos todas the and of to in that he his him they them it is was for with not be are who which shall unto").split(" ")));

    final String[] books, texts, plain; final int[] chapters, verses; final int[][] words; final Map<String, int[]> postings; final int count;
    /** Every word of this Bible, sorted: completes the word being typed and mends spelling mistakes. */
    final String[] known;

    /** Lower case, no accents, single spaces: " porque deus amou o mundo ". */
    static String plain(String text) {
        /* 5.104: letra a letra, com uma tabela; o Normalizer e as expressões, em 31 000 versículos, demoravam muito num telemóvel */
        int n = text == null ? 0 : text.length(); StringBuilder out = new StringBuilder(n + 2).append(' ');
        for (int i = 0; i < n; i++) {
            char c = text.charAt(i); String f = c < FOLDED.length ? FOLDED[c] : c >= 0x2010 && c <= 0x2027 ? "" : null;
            if (f == null) return slow(text);
            if (!f.isEmpty()) out.append(f); else if (out.charAt(out.length() - 1) != ' ') out.append(' ');
        }
        if (out.length() == 1 || out.charAt(out.length() - 1) != ' ') out.append(' ');
        return out.toString();
    }
    /** What each Latin letter becomes ("Ã" → "a"); "" for what separates words. */
    static final String[] FOLDED = new String[0x250]; static { for (int i = 0; i < FOLDED.length; i++) FOLDED[i] = slow(String.valueOf((char) i)).trim(); }
    static String slow(String text) { return " " + Normalizer.normalize((text == null ? "" : text).toLowerCase(Locale.ROOT), Normalizer.Form.NFD).replaceAll("\\p{M}+", "").replaceAll("[^\\p{L}\\p{N}]+", " ").trim() + " "; }
    static String[] tokens(String plain) { String t = plain.trim(); return t.isEmpty() ? new String[0] : t.split(" "); }
    static final Set<String> SMALL_PLAIN = new HashSet<>(); static { for (String w : SMALL) SMALL_PLAIN.add(plain(w).trim()); }
    static String stem(String w) { String s = w; if (s.length() > 4 && s.endsWith("s")) s = s.substring(0, s.length() - 1); return s.length() > 5 ? s.substring(0, 5) : s; }
    static boolean small(String w) { return w.length() < 2 || SMALL_PLAIN.contains(w) || SMALL_PLAIN.contains(stem(w)); }

    /** Lower case, no accents, plurals and endings trimmed to a short stem; small words left out. */
    static List<String> stems(String text) {
        List<String> out = new ArrayList<>();
        for (String w : tokens(plain(text))) if (!small(w)) out.add(stem(w));
        return out;
    }

    BibleFinder(Source source) throws Exception {
        List<String> b = new ArrayList<>(), t = new ArrayList<>(); List<Integer> c = new ArrayList<>(), v = new ArrayList<>();
        source.each((book, chapter, verse, text) -> { b.add(book); c.add(chapter); v.add(verse); t.add(clean(text)); });
        count = whole = b.size(); books = b.toArray(new String[0]); texts = t.toArray(new String[0]); plain = new String[count]; chapters = new int[count]; verses = new int[count]; words = new int[count][];
        Set<String> vocabulary = new HashSet<>(); Map<String, String> met = new HashMap<>(); Map<String, Integer> ids = new HashMap<>(); List<int[]> lists = new ArrayList<>(); List<Integer> sizes = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            chapters[i] = c.get(i); verses[i] = v.get(i);
            LinkedHashSet<String> seen = new LinkedHashSet<>(); plain[i] = plain(texts[i]);
            for (String w : tokens(plain[i])) { String s = met.get(w); if (s == null) { s = small(w) ? "" : stem(w); met.put(w, s); if (!s.isEmpty()) vocabulary.add(w); } if (!s.isEmpty()) seen.add(s); }
            int[] mine = new int[seen.size()]; int k = 0;
            for (String s : seen) {
                Integer id = ids.get(s); if (id == null) { id = lists.size(); ids.put(s, id); lists.add(new int[8]); sizes.add(0); }
                int[] l = lists.get(id); int n = sizes.get(id); if (n == l.length) { l = Arrays.copyOf(l, n * 2); lists.set(id, l); } l[n] = i; sizes.set(id, n + 1);
                mine[k++] = id;
            }
            words[i] = mine;
        }
        postings = new HashMap<>(ids.size() * 2);
        for (Map.Entry<String, Integer> e : ids.entrySet()) postings.put(e.getKey(), Arrays.copyOf(lists.get(e.getValue()), sizes.get(e.getValue())));
        known = vocabulary.toArray(new String[0]); Arrays.sort(known);
    }
    /** The verse without marks and with single spaces. */
    static String clean(String text) {
        if (text == null) return ""; String s = text.indexOf('<') >= 0 ? text.replaceAll("<[^>]*>", "") : text; int n = s.length(); boolean odd = false;
        for (int i = 0; i < n && !odd; i++) { char c = s.charAt(i); odd = c < ' ' || c == ' ' && i + 1 < n && s.charAt(i + 1) == ' '; }
        return (odd ? s.replaceAll("\\s+", " ") : s).trim();
    }
    /** Quantos versículos tem a Bíblia toda; mais do que {@link #count} quando aqui só estão alguns dela. */
    int whole;
    double weight(String stem) { int[] p = postings.get(stem); return p == null ? 0 : Math.log(1 + (double) whole / p.length); }

    /** Words that translations exchange, without accents; used when this Bible does not have the one typed. */
    static final String[][] ALIKE = {{"verbo", "palavra"}, {"caridade", "amor"}, {"jeova", "senhor", "iave", "yahweh"}, {"concerto", "alianca", "pacto"}, {"esconderijo", "abrigo", "refugio"}, {"galardao", "recompensa"},
        {"vereda", "caminho"}, {"lampada", "candeia"}, {"tribulacao", "aflicao", "angustia"}, {"benignidade", "bondade", "misericordia"}, {"varao", "homem"}, {"mancebo", "jovem"}, {"formosura", "beleza"},
        {"iniquidade", "maldade", "transgressao", "perversidade"}, {"regozijar", "alegrar"}, {"perecer", "morrer"}, {"sobrecarregados", "oprimidos", "carregados"}, {"firmamento", "expansao"}, {"prudente", "sabio"},
        {"publicano", "cobrador"}, {"gentios", "nacoes", "pagaos"}, {"salvador", "redentor"}, {"longanimidade", "paciencia"}, {"concupiscencia", "cobica", "desejo"}, {"vaidade", "ilusao", "futilidade"}, {"ungido", "cristo", "messias"}};

    /** One telling word of the snippet: the stems it may stand for and the verses that have any of them. */
    static final class Term { final Set<String> stems = new LinkedHashSet<>(); int[] verses = new int[0]; double weight, full; }
    /** {@code open}: the word is still being typed, so it also stands for the words that begin with it. */
    Term term(String word, boolean open) {
        Term t = new Term(); double trust = 1; String s = stem(word); if (postings.containsKey(s)) t.stems.add(s);
        if (open && word.length() >= 3) { int at = Arrays.binarySearch(known, word); for (int i = at < 0 ? -at - 1 : at; i < known.length && known[i].startsWith(word); i++) t.stems.add(stem(known[i])); }
        if (t.stems.isEmpty()) { // the word another translation uses for the same thing
            for (String[] alike : ALIKE) for (String k : alike) if (stem(k).equals(s)) for (String other : alike) if (postings.containsKey(stem(other))) t.stems.add(stem(other));
            if (!t.stems.isEmpty()) trust = 0.85;
        }
        if (t.stems.isEmpty() && word.length() >= 4) {
            int allowed = word.length() >= 8 ? 2 : 1, best = allowed + 1;
            for (String k : known) {
                if (Math.abs(k.length() - word.length()) > allowed) continue;
                int d = distance(word, k, best); if (d > allowed || d > best) continue;
                if (d < best) { best = d; t.stems.clear(); } t.stems.add(stem(k));
            }
            trust = 0.7;
        }
        if (t.stems.size() == 1) t.verses = postings.get(t.stems.iterator().next());
        else if (!t.stems.isEmpty()) { BitSet all = new BitSet(count); for (String k : t.stems) for (int i : postings.get(k)) all.set(i); t.verses = all.stream().toArray(); }
        t.full = t.verses.length == 0 ? 0 : Math.log(1 + (double) whole / t.verses.length); t.weight = trust * t.full;
        return t;
    }
    /** Letters to change, add, drop or swap to turn one word into the other (stops counting above {@code limit}). */
    static int distance(String a, String b, int limit) {
        int n = a.length(), m = b.length(); int[] two = new int[m + 1], one = new int[m + 1], now = new int[m + 1];
        for (int j = 0; j <= m; j++) one[j] = j;
        for (int i = 1; i <= n; i++) {
            now[0] = i; int least = i;
            for (int j = 1; j <= m; j++) {
                int d = Math.min(Math.min(one[j], now[j - 1]) + 1, one[j - 1] + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1));
                if (i > 1 && j > 1 && a.charAt(i - 1) == b.charAt(j - 2) && a.charAt(i - 2) == b.charAt(j - 1)) d = Math.min(d, two[j - 2] + 1);
                now[j] = d; least = Math.min(least, d);
            }
            if (least > limit) return limit + 1;
            int[] spare = two; two = one; one = now; now = spare;
        }
        return one[m];
    }
    static boolean same(String asked, String word, boolean open) { return asked.equals(word) || open && asked.length() >= 2 && word.startsWith(asked) || asked.length() > 3 && word.length() > 3 && !small(asked) && stem(asked).equals(stem(word)); }
    /** How much of the snippet the words hold in its order: half for the longest unbroken run, half for the order alone. */
    static double order(String[] asked, String[] words, boolean open) {
        int n = asked.length, m = words.length, run = 0; if (n == 0 || m == 0) return 0;
        int[] runs = new int[m + 1], common = new int[m + 1];
        for (int i = 1; i <= n; i++) {
            int diagonalRun = 0, diagonal = 0;
            for (int j = 1; j <= m; j++) {
                int upRun = runs[j], up = common[j]; boolean hit = same(asked[i - 1], words[j - 1], open && i == n);
                runs[j] = hit ? diagonalRun + 1 : 0; if (runs[j] > run) run = runs[j];
                common[j] = hit ? diagonal + 1 : Math.max(up, common[j - 1]);
                diagonalRun = upRun; diagonal = up;
            }
        }
        return 0.5 * run / n + 0.5 * common[m] / n;
    }

    /**
     * The passages that best hold the words of {@code query}, best first: how much of the query's weight (rare words
     * count more) they contain, with a small preference for verses that are not much longer than the query, and then
     * how closely they keep its order. A long snippet may take several verses in a row.
     */
    List<Hit> find(String query, int limit) {
        List<Hit> out = new ArrayList<>(); String phrase = plain(query); String[] asked = tokens(phrase);
        if (asked.length == 0 || count == 0 || phrase.trim().length() < 2) return out;
        if (asked.length > 160) { asked = Arrays.copyOf(asked, 160); }
        boolean open = Character.isLetterOrDigit(query.charAt(query.length() - 1)); // the last word may be unfinished
        LinkedHashMap<String, Boolean> telling = new LinkedHashMap<>();
        for (int i = 0; i < asked.length; i++) if (!small(asked[i])) { boolean o = open && i == asked.length - 1; if (o || !telling.containsKey(asked[i])) telling.put(asked[i], o); }
        List<Term> terms = new ArrayList<>(); Set<Set<String>> repeated = new HashSet<>();
        for (Map.Entry<String, Boolean> e : telling.entrySet()) { Term t = term(e.getKey(), e.getValue()); if (t.stems.isEmpty() || repeated.add(t.stems)) terms.add(t); }
        if (terms.size() > 64) { List<Term> some = new ArrayList<>(); for (int i = 0; i < 64; i++) some.add(terms.get(i * terms.size() / 64)); terms = some; }
        int size = terms.size(); double total = 0; for (Term t : terms) total += Math.max(t.full, size == 1 ? 0 : 0.7); // unknown words still count, so they lower the score
        long[] has = new long[count]; BitSet touched = new BitSet(count);
        for (int k = 0; k < size; k++) for (int i : terms.get(k).verses) { has[i] |= 1L << k; touched.set(i); }
        int need = size <= 2 ? size : Math.max(2, (int) Math.ceil(size * 0.4));
        List<int[]> spans = new ArrayList<>(); List<Double> scores = new ArrayList<>();
        // the very same words, small ones included ("eu sou o caminho")
        BitSet exact = new BitSet(count); boolean verbatim = size == 0 || asked.length >= 2;
        if (verbatim) { String wanted = open && (asked[asked.length - 1].length() >= 3 || asked.length > 2) ? phrase.substring(0, phrase.length() - 1) : phrase; for (int i = 0; i < count; i++) if (plain[i].contains(wanted)) { exact.set(i); touched.set(i); } }
        for (int i = touched.nextSetBit(0); i >= 0; i = touched.nextSetBit(i + 1)) {
            if (exact.get(i)) { spans.add(new int[]{i, i}); scores.add(1.0 - Math.min(0.08, Math.max(0, words[i].length - size * 2.5) * 0.004)); continue; }
            long bits = has[i]; if (total <= 0) continue; int end = i, length = words[i].length;
            if (size >= 6 && belongs(i, bits, 0, terms, total)) while (end + 1 < count && end - i < 39 && verses[end + 1] == verses[end] + 1 && chapters[end + 1] == chapters[i] && books[end + 1].equals(books[i]) && belongs(end + 1, has[end + 1], bits, terms, total)) { end++; bits |= has[end]; length += words[end].length; }
            int start = i;
            if (end > i) { // the verses at the ends stay only for words of their own
                while (start < end && !edge(start, start + 1, end, has, terms, total)) length -= words[start++].length;
                while (end > start && !edge(end, start, end - 1, has, terms, total)) length -= words[end--].length;
                bits = 0; for (int k = start; k <= end; k++) bits |= has[k];
            }
            if (Long.bitCount(bits) < need) continue;
            double s = weigh(bits, terms) / total - Math.min(0.08, Math.max(0, length - size * 2.5) * 0.004);
            if (s < 0.42) continue;
            spans.add(new int[]{start, end}); scores.add(s);
        }
        // only the most promising are read word by word
        Integer[] by = new Integer[spans.size()]; for (int i = 0; i < by.length; i++) by[i] = i;
        Arrays.sort(by, (x, y) -> { boolean ex = exact.get(spans.get(x)[0]), ey = exact.get(spans.get(y)[0]); return ex != ey ? (ex ? -1 : 1) : Double.compare(scores.get(y), scores.get(x)); });
        List<int[]> kept = new ArrayList<>(); List<Hit> read = new ArrayList<>();
        for (int k = 0; k < by.length && k < Math.max(300, limit * 4); k++) {
            int[] span = spans.get(by[k]); StringBuilder text = new StringBuilder(texts[span[0]]), flat = new StringBuilder(plain[span[0]]);
            for (int i = span[0] + 1; i <= span[1]; i++) { text.append(' ').append(texts[i]); flat.append(plain[i].substring(1)); }
            Hit hit = new Hit(books[span[0]], chapters[span[0]], verses[span[0]], verses[span[1]], text.toString(), scores.get(by[k]), order(asked, tokens(flat.toString()), open), size); hit.leads = flat.toString().startsWith(open ? phrase.substring(0, phrase.length() - 1) : phrase); read.add(hit); kept.add(span);
        }
        Integer[] best = new Integer[read.size()]; for (int i = 0; i < best.length; i++) best[i] = i;
        Arrays.sort(best, (x, y) -> { int c = Double.compare(read.get(y).rank(), read.get(x).rank()); return c != 0 ? c : Integer.compare(kept.get(x)[0], kept.get(y)[0]); });
        BitSet shown = new BitSet(count);
        for (int k : best) { int[] span = kept.get(k); int next = shown.nextSetBit(span[0]); if (next >= 0 && next <= span[1]) continue; shown.set(span[0], span[1] + 1); out.add(read.get(k)); if (out.size() >= limit) break; }
        return out;
    }
    static double weigh(long bits, List<Term> terms) { double w = 0; for (int k = 0; k < terms.size(); k++) if ((bits & 1L << k) != 0) w += terms.get(k).weight; return w; }
    boolean edge(int verse, int from, int to, long[] has, List<Term> terms, double total) { long rest = 0; for (int i = from; i <= to; i++) rest |= has[i]; return belongs(verse, has[verse], rest, terms, total); }
    /** Whether a verse is part of the snippet: it brings words the verses before it did not, or is itself mostly there. */
    boolean belongs(int verse, long mine, long before, List<Term> terms, double total) {
        long fresh = mine & ~before; int news = Long.bitCount(fresh); if (news == 0) return false;
        double gain = weigh(fresh, terms) / total;
        return news >= 2 && gain >= 0.1 || gain >= 0.03 && Long.bitCount(mine) >= 0.6 * words[verse].length;
    }
    /** Where the words of the snippet are in a text: {from, to} pairs, neighbours joined, small words only between marked ones. */
    static List<int[]> marks(String text, String query) {
        List<int[]> out = new ArrayList<>(); if (text == null || query == null) return out;
        String[] asked = tokens(plain(query)); if (asked.length == 0) return out;
        boolean open = Character.isLetterOrDigit(query.charAt(query.length() - 1)), telling = false; for (String w : asked) telling |= !small(w);
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("[\\p{L}\\p{N}\\p{M}]+").matcher(text); int[] run = null; int pending = -1;
        while (m.find()) {
            String w = plain(m.group()).trim(); boolean hit = false, minor = small(w);
            for (int i = 0; i < asked.length && !hit; i++) hit = same(asked[i], w, open && i == asked.length - 1) || !minor && asked[i].length() >= 5 && !small(asked[i]) && distance(asked[i], w, 1) <= 1;
            if (!hit) { run = null; pending = -1; continue; }
            if (minor && telling && run == null) { if (pending < 0) pending = m.start(); continue; }
            if (run == null) { run = new int[]{pending >= 0 ? pending : m.start(), m.end()}; out.add(run); } else if (!minor || !telling) run[1] = m.end();
            pending = -1;
        }
        return out;
    }
    /** A hit good enough to show as "this is the passage" (a word or two that many verses have are not). */
    static boolean confident(List<Hit> hits) {
        if (hits.isEmpty() || hits.get(0).score < 0.55 || hits.get(0).order < 0.25) return false; if (hits.size() == 1) return true;
        Hit a = hits.get(0), b = hits.get(1); return a.rank() - b.rank() >= 0.08 || a.score >= 0.85 && a.asked >= 3 && a.score - b.score >= 0;
    }

    // ---- one index per Bible, kept while the app runs
    static final Map<String, BibleFinder> CACHE = new HashMap<>();
    static synchronized BibleFinder of(String key, Source source) throws Exception {
        BibleFinder f = CACHE.get(key); if (f != null) return f;
        if (CACHE.size() > 2) CACHE.clear();
        f = new BibleFinder(source); CACHE.put(key, f); ready = true; return f;
    }
    /** Whether a Bible is already prepared: the first search after opening the app has to wait for it. */
    static volatile boolean ready;
    static synchronized void forget() { CACHE.clear(); ready = false; }

    // ---- Seeky IA: plain words → the passage
    /** Asks the model which passages the person means; the text itself then comes from the Bible on the device. */
    static String aiPrompt(String words, boolean english) {
        return english
            ? "Someone is looking for a Bible passage. They remember these words (maybe incomplete, from another translation or in their own simple words): «" + words.trim() + "». Give the most likely passages, at most 3, most likely first, one per line, only the full reference in English (for example John 1:16). Write nothing else."
            : "Uma pessoa procura uma passagem da Bíblia. Lembra-se destas palavras (podem estar incompletas, ser de outra tradução ou ditas por palavras suas, simples): «" + words.trim() + "». Indica as passagens mais prováveis, no máximo 3, da mais provável para a menos provável, uma por linha, só a referência completa em português (por exemplo João 1:16). Não escrevas mais nada.";
    }
    /** The references in the model's answer, in its order, without repeats. */
    static List<BibleReferences.Reference> aiAnswer(String answer) {
        List<BibleReferences.Reference> out = new ArrayList<>(); Set<String> seen = new HashSet<>();
        if (answer == null) return out;
        for (String line : answer.split("\n")) {
            String l = line.replaceAll("^\\s*(?:[-*•]|\\d+[.)])\\s+", "").replaceAll("[*_]", "").trim(); if (l.isEmpty()) continue;
            BibleReferences.Reference r = BibleReferences.lookup(l);
            if (r == null) { List<BibleReferences.Reference> found = BibleReferences.references(l); if (!found.isEmpty()) r = found.get(0); }
            if (r != null && seen.add(r.title) && out.size() < 3) out.add(r);
        }
        return out;
    }
    /** Enough to search the verses when the person is already looking for a passage: three letters are. */
    static boolean searchable(String q) { return q != null && BibleReferences.lookup(q) == null && plain(q).trim().length() >= 3 && q.matches("(?s).*\\p{L}{2}.*"); }
    /** Whether a search looks like remembered words of a passage (not a file name or a reference). */
    static boolean looksLikeWords(String q) { return q != null && BibleReferences.lookup(q) == null && stems(q).size() >= 2 && q.trim().split("\\s+").length >= 3; }
}
