package mz.bam.seeky.android;

import android.app.Activity;
import android.content.Context;
import android.database.Cursor;
import java.util.*;

/**
 * 5.60 · Encontrar a passagem a partir de um trecho ou de palavras simples (Flash, Consultar passagem, Estudar com
 * Seeky): the words are looked up in the chosen Bible (BibleFinder); when they are not clear enough Seeky IA says
 * which passage it is. The passage opens in the quick passage window, whose "Capítulo inteiro" shows the whole
 * chapter with the verse marked and brought into view.
 */
final class BibleFind {
    private BibleFind() {}
    /** The Bible used by the passage window (the last one chosen, or the first). */
    static long source(Context c) {
        long chosen = c.getSharedPreferences("seeky", 0).getLong("bible_quick_source", -1);
        try (PlusStore db = new PlusStore(c); Cursor q = db.getReadableDatabase().rawQuery("SELECT id FROM bible_sources ORDER BY CASE WHEN id=? THEN 0 ELSE 1 END, title COLLATE NOCASE LIMIT 1", new String[]{"" + chosen})) {
            return q.moveToFirst() ? q.getLong(0) : -1;
        }
    }
    static BibleFinder finder(Context c) throws Exception {
        long s = source(c); if (s <= 0) return null;
        Context app = c.getApplicationContext();
        long verses; try (PlusStore db = new PlusStore(app); Cursor q = db.getReadableDatabase().rawQuery("SELECT COUNT(*) FROM bible_verses WHERE source=?", new String[]{"" + s})) { verses = q.moveToFirst() ? q.getLong(0) : 0; }
        return BibleFinder.of("android:" + s + ":" + verses, sink -> {
            try (PlusStore db = new PlusStore(app); Cursor q = db.getReadableDatabase().rawQuery("SELECT book,chapter,verse,value FROM bible_verses WHERE source=?", new String[]{"" + s})) {
                while (q.moveToNext()) sink.verse(q.getString(0), q.getInt(1), q.getInt(2), q.getString(3));
            }
        });
    }
    static List<BibleFinder.Hit> local(Context c, String words, int limit) { try { BibleFinder f = finder(c); return f == null ? Collections.emptyList() : f.find(words, limit); } catch (Exception | OutOfMemoryError e) { return Collections.emptyList(); } }

    // ---- 5.104: resposta imediata, como no computador
    static final java.util.concurrent.ExecutorService WARM = java.util.concurrent.Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "seeky-biblia-indice"); t.setDaemon(true); return t; });
    /** Prepara a Bíblia à parte (ao abrir o Flash ou a consulta); {@code done} corre no ecrã no fim, tenha ou não ficado pronta. */
    static void warm(Context c, Runnable done) {
        Context app = c.getApplicationContext();
        WARM.execute(() -> { try { finder(app); } catch (Exception | OutOfMemoryError e) { AppDiagnostics.record(app, "bible-index", new Exception(e)); } if (done != null) PlusUi.MAIN.post(done); });
    }
    /** As passagens já: pelo índice se estiver pronto, senão directamente na base de dados. */
    static List<BibleFinder.Hit> now(Context c, String words, int limit) { return BibleFinder.ready ? local(c, words, limit) : quick(c, words, limit); }
    /** Sem índice: o SQLite escolhe os versículos com as palavras mais marcantes e só esses são comparados com o trecho. */
    static List<BibleFinder.Hit> quick(Context c, String words, int limit) {
        long s = source(c); String[] asked = BibleFinder.tokens(BibleFinder.plain(words)); if (s <= 0 || asked.length == 0) return Collections.emptyList();
        List<String> telling = new ArrayList<>(); for (String w : asked) { String k = BibleFinder.small(w) ? "" : BibleFinder.stem(w); if (k.length() > 1 && !telling.contains(k)) telling.add(k); }
        Collections.sort(telling, (x, y) -> y.length() - x.length()); if (telling.size() > 6) telling = telling.subList(0, 6);
        int size = telling.size(), need = size == 0 ? 3 : size <= 2 ? size : (size + 1) / 2;
        StringBuilder sum = new StringBuilder("3*(value GLOB ?)"), whole = new StringBuilder("*"); List<String> args = new ArrayList<>();
        for (String w : asked) whole.append(whole.length() > 1 ? " " : "").append(letters(w)); args.add(whole.append('*').toString());
        for (String k : telling) { sum.append("+(value GLOB ?)"); args.add("*" + letters(k) + "*"); }
        args.add("" + s);
        try (PlusStore db = new PlusStore(c.getApplicationContext()); Cursor q = db.getReadableDatabase().rawQuery("SELECT book,chapter,verse,value FROM (SELECT book,chapter,verse,value," + sum + " AS found FROM bible_verses WHERE source=?) WHERE found>=" + need + " ORDER BY found DESC LIMIT 1200", args.toArray(new String[0]))) {
            BibleFinder few = new BibleFinder(sink -> { while (q.moveToNext()) sink.verse(q.getString(0), q.getInt(1), q.getInt(2), q.getString(3)); }); few.whole = Math.max(few.count, 31000); return few.find(words, limit);
        } catch (Exception | OutOfMemoryError e) { return Collections.emptyList(); }
    }
    /** O SQLite distingue maiúsculas e acentos: cada letra aceita as suas variantes. */
    static String letters(String word) {
        StringBuilder out = new StringBuilder();
        for (char c : word.toCharArray()) { int at = "aeioucn".indexOf(c); if (c < 'a' || c > 'z') out.append(c); else out.append('[').append(c).append((char) (c - 32)).append(at < 0 ? "" : ACCENTS[at]).append(']'); }
        return out.toString();
    }
    static final String[] ACCENTS = {"áàâãäÁÀÂÃÄ", "éèêëÉÈÊË", "íìîïÍÌÎÏ", "óòôõöÓÒÔÕÖ", "úùûüÚÙÛÜ", "çÇ", "ñÑ"};
    static boolean aiReady(Context c) { try { return !new SeekyAiVault(c).get(SeekyAiCore.GEMINI).isEmpty(); } catch (Exception e) { return false; } }
    /** Seeky IA: which passages the words are (off the main thread). */
    static List<BibleReferences.Reference> ai(Context c, String words) throws Exception {
        String key = new SeekyAiVault(c).get(SeekyAiCore.GEMINI); if (key.isEmpty()) throw new java.io.IOException("Configure a chave da IA em Estudar com Seeky.");
        boolean english = AppLanguage.english(c);
        String answer = new SeekyAiClient().ask(SeekyAiCore.GEMINI, key, "", "Encontrar passagem", Collections.emptyList(), BibleFinder.aiPrompt(words, english), english, new SeekyAiClient.Call()).text;
        return BibleFinder.aiAnswer(answer);
    }

    /** Finds the passage for these words and shows it; {@code closed} runs when nothing is left on screen. */
    static void find(Activity a, String raw, boolean askAi, Runnable closed) {
        String words = raw == null ? "" : raw.trim();
        BibleReferences.Reference typed = BibleReferences.lookup(words);
        if (typed != null) { open(a, typed, closed); return; }
        if (words.length() < 3) { if (closed != null) closed.run(); return; }
        PlusUi.toast(a, askAi ? "A Seeky IA está a procurar a passagem…" : "A procurar a passagem…");
        PlusUi.run(a, () -> {
            if (source(a) <= 0) { PlusUi.post(a, () -> { PlusUi.toast(a, "Descarregue ou importe primeiro uma Bíblia (Ferramentas › Bíblias)."); if (closed != null) closed.run(); }); return; }
            List<BibleFinder.Hit> hits = local(a, words, 3); List<BibleReferences.Reference> refs = new ArrayList<>(); Set<String> seen = new HashSet<>();
            boolean sure = BibleFinder.confident(hits) && hits.get(0).score >= 0.8;
            if (sure && !askAi) { BibleReferences.Reference r = hits.get(0).reference(); PlusUi.post(a, () -> open(a, r, closed)); return; }
            if (aiReady(a) && (askAi || !sure)) { try { for (BibleReferences.Reference r : ai(a, words)) if (seen.add(r.title)) refs.add(r); } catch (Exception e) { PlusUi.post(a, () -> PlusUi.toast(a, "A Seeky IA não respondeu: " + e.getMessage())); } }
            for (BibleFinder.Hit h : hits) { BibleReferences.Reference r = h.reference(); if (r != null && seen.add(r.title)) refs.add(r); }
            PlusUi.post(a, () -> {
                String n = SeekyAiModels.takeNotice(); if (!n.isEmpty()) PlusUi.toast(a, n);
                if (refs.isEmpty()) { PlusUi.toast(a, "Não encontrei esta passagem. Escreva mais palavras do versículo" + (aiReady(a) ? "." : " ou ligue a Seeky IA.")); if (closed != null) closed.run(); return; }
                if (refs.size() == 1) { open(a, refs.get(0), closed); return; }
                List<String> names = new ArrayList<>(); for (BibleReferences.Reference r : refs) names.add(r.title);
                boolean[] picked = {false};
                new UiDialog.Builder(a).setTitle("Que passagem é?").setItems(names.toArray(new String[0]), (d, i) -> { picked[0] = true; open(a, refs.get(i), closed); })
                    .setNegativeButton("Fechar", null).setOnDismissListener(d -> { if (!picked[0] && closed != null) closed.run(); }).show();
            });
        });
    }
    static void open(Activity a, BibleReferences.Reference r, Runnable closed) {
        BibleLinks.Passage p = new BibleLinks.Passage(a, r, -1); p.onClosed = closed; p.load();
    }
    /** Asks for the words (Estudar com Seeky › Encontrar passagem). */
    static void ask(Activity a) {
        android.widget.EditText input = PlusUi.input(a, "Ex.: da sua plenitude nos tem dado graça sobre graça", "", 300);
        new UiDialog.Builder(a).setTitle("Encontrar passagem").setMessage("Escreva o que se lembra do versículo, mesmo por palavras suas. O texto mostrado é o da sua Bíblia.").setView(input)
            .setPositiveButton("Encontrar", (d, w) -> find(a, input.getText().toString(), false, null))
            .setNeutralButton("Perguntar à Seeky IA", (d, w) -> find(a, input.getText().toString(), true, null))
            .setNegativeButton("Cancelar", null).show();
    }
}
