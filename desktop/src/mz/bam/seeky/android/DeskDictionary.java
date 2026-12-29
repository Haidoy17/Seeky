package mz.bam.seeky.android;

import java.io.*;
import java.sql.*;
import java.util.*;
import java.util.function.BooleanSupplier;
import javafx.scene.control.*;
import javafx.scene.layout.*;

/** 5.97: dicionários MyBible no computador e o estudo de um versículo (comentários e palavras), como no telemóvel. */
final class DeskDictionary {
    private DeskDictionary() {}

    /** O tipo pelo conteúdo do módulo. */
    static String kind(File file) throws Exception {
        if (!DeskBible.head(file).startsWith("SQLite format 3")) throw new IOException("O ficheiro não é um módulo MyBible SQLite3.");
        try (Connection db = DeskMyBible.open(file)) {
            if (DeskMyBible.table(db, "dictionary")) return BibleWords.DICTIONARY;
            if (DeskMyBible.table(db, "commentaries")) return BibleWords.COMMENTS;
            throw new IOException(DeskMyBible.table(db, "verses") ? "Este ficheiro é uma Bíblia. Use Importar." : "Este ficheiro não é um comentário nem um dicionário MyBible.");
        }
    }
    /** Carrega um dicionário; devolve {id, entradas}. Se falhar nada fica guardado; o mesmo dicionário substitui a cópia anterior. */
    static long[] load(DeskStore store, File file, BooleanSupplier stop) throws Exception {
        boolean auto = store.db.getAutoCommit(); store.db.setAutoCommit(false);
        try (Connection db = DeskMyBible.open(file)) {
            if (!DeskMyBible.table(db, "dictionary") || !DeskMyBible.columns(db, "dictionary").containsAll(Arrays.asList("topic", "definition"))) throw new IOException("Este ficheiro não é um dicionário MyBible (.dictionary.SQLite3).");
            String title = DeskMyBible.description(file);
            long id = store.update("INSERT INTO dictionaries(title,entries,created) VALUES(?,0,?)", title, System.currentTimeMillis()); int n = 0;
            try (Statement s = db.createStatement(); ResultSet r = s.executeQuery("SELECT topic,substr(definition,1," + BibleWords.MAX_DEFINITION + "),typeof(definition) FROM dictionary");
                 PreparedStatement add = store.db.prepareStatement("INSERT INTO entries(dictionary,topic,word,value) VALUES(?,?,?,?)")) {
                while (r.next()) {
                    if (stop.getAsBoolean()) throw new InterruptedIOException("Importação cancelada.");
                    if (r.getString(1) == null || !"text".equals(r.getString(3))) continue;
                    String topic = DeskMyBible.clean(r.getString(1)); if (BibleWords.key(topic).isEmpty()) continue;
                    StringBuilder text = new StringBuilder();
                    for (String block : BibleWords.blocks(r.getString(2))) { String line = DeskMyBible.clean(block); if (!line.isEmpty()) { if (text.length() > 0) text.append('\n'); text.append(line); } }
                    if (text.length() == 0) continue;
                    if (++n > BibleWords.MAX_ENTRIES) throw new IOException("Demasiadas entradas no dicionário.");
                    add.setLong(1, id); add.setString(2, topic); add.setString(3, BibleWords.key(topic)); add.setString(4, text.toString()); add.addBatch(); if (n % 2000 == 0) add.executeBatch();
                }
                add.executeBatch();
            }
            if (n == 0) throw new IOException("O dicionário não tem definições de texto.");
            store.update("DELETE FROM entries WHERE dictionary IN (SELECT id FROM dictionaries WHERE title=? AND entries=? AND id<>?)", title, n, id);
            store.update("DELETE FROM dictionaries WHERE title=? AND entries=? AND id<>?", title, n, id);
            store.update("UPDATE dictionaries SET entries=? WHERE id=?", n, id);
            store.db.commit(); return new long[]{id, n};
        } catch (Exception e) { store.db.rollback(); throw e; }
        finally { store.db.setAutoCommit(auto); }
    }
    static List<Object[]> all(DeskStore store) { try { return store.rows("SELECT id,title,entries FROM dictionaries ORDER BY title COLLATE NOCASE"); } catch (SQLException e) { return new ArrayList<>(); } }
    static void delete(DeskStore store, long id) throws SQLException { store.update("DELETE FROM entries WHERE dictionary=?", id); store.update("DELETE FROM dictionaries WHERE id=?", id); }

    /** A palavra (ou o seu singular) em todos os dicionários; sem nenhuma, as que começam por ela. */
    static List<BibleWords.Entry> find(DeskStore store, String word, boolean similar) throws SQLException {
        List<BibleWords.Entry> out = new ArrayList<>();
        for (String form : BibleWords.forms(word)) { out = rows(store, "e.word=?", form); if (!out.isEmpty()) return out; }
        String key = BibleWords.key(word);
        return similar && key.length() > 1 ? rows(store, "e.word>=? AND e.word<?", key, key + '\uffff') : out;
    }
    private static List<BibleWords.Entry> rows(DeskStore store, String where, Object... args) throws SQLException {
        List<BibleWords.Entry> out = new ArrayList<>();
        for (Object[] r : store.rows("SELECT e.topic,e.value,d.title FROM entries e JOIN dictionaries d ON d.id=e.dictionary WHERE " + where + " ORDER BY e.word,d.title COLLATE NOCASE LIMIT 40", args)) out.add(new BibleWords.Entry(r[0] + "", r[1] + "", r[2] + ""));
        return out;
    }
    /** O que todos os comentários dizem de um versículo: {comentário, onde, texto}. */
    static List<String[]> comments(DeskStore store, String book, int chapter, int verse) throws SQLException {
        List<String[]> out = new ArrayList<>();
        for (Object[] r : store.rows("SELECT k.title,c.chapter,c.verse,c.chapter_to,c.verse_to,c.text FROM comments c JOIN commentaries k ON k.id=c.commentary WHERE c.book=? AND c.chapter<=? AND c.chapter_to>=? AND (c.chapter<? OR c.verse<=?) AND (c.chapter_to>? OR c.verse_to=0 OR c.verse_to>=?) ORDER BY k.title COLLATE NOCASE,c.chapter DESC,c.verse DESC LIMIT 100", book, chapter, chapter, chapter, verse, chapter, verse))
            out.add(new String[]{r[0] + "", where(book, ((Number) r[1]).intValue(), ((Number) r[2]).intValue(), ((Number) r[3]).intValue(), ((Number) r[4]).intValue()), r[5] + ""});
        return out;
    }
    static String where(String book, int c1, int v1, int c2, int v2) { return v1 == 0 ? book + " " + c1 + (c2 > c1 ? "–" + c2 : "") : book + " " + c1 + ":" + v1 + (c2 > c1 ? "–" + c2 + ":" + v2 : v2 > v1 ? "–" + v2 : ""); }

    // ---- no ecrã ----

    /** Uma definição; as longas mostram o início e abrem inteiras com um botão. */
    static VBox card(BibleWords.Entry e) {
        String all = e.topic + "\n" + e.text + "\n— " + e.dictionary; boolean cut = e.text.length() > 500; Label text = DeskUi.text(cut ? e.text.substring(0, 480).trim() + "…" : e.text);
        HBox acts = DeskUi.row(DeskUi.button("Copiar", false, () -> DeskBible.copy(all)));
        if (cut) { Button[] more = new Button[1]; more[0] = DeskUi.button("Ler tudo", false, () -> { text.setText(e.text); acts.getChildren().remove(more[0]); }); acts.getChildren().add(0, more[0]); }
        return DeskUi.card(DeskUi.heading(e.topic), DeskUi.muted(e.dictionary), text, acts);
    }
    static Alert dialog(String title, VBox content) {
        Alert a = new Alert(Alert.AlertType.NONE, "", new ButtonType("Fechar", ButtonBar.ButtonData.CANCEL_CLOSE)); a.setTitle("Seeky"); a.setHeaderText(title); DeskUi.style(a.getDialogPane()); content.setFillWidth(true);
        ScrollPane scroll = DeskUi.scroll(content); scroll.setPrefViewportWidth(560); scroll.setPrefViewportHeight(480); a.getDialogPane().setContent(scroll); a.setResizable(true); return a;
    }
    static void ask(DeskMain d) {
        String word = DeskUi.ask("Procurar no dicionário", "Palavra (ex.: graça, Moisés, G26)", ""); if (word == null || BibleWords.key(word).isEmpty()) return;
        d.run("A procurar…", () -> find(d.store, word, true), found -> {
            VBox box = new VBox(10); for (BibleWords.Entry e : found) box.getChildren().add(card(e));
            if (found.isEmpty()) box.getChildren().add(DeskUi.text("Os seus dicionários não têm esta palavra."));
            dialog(word.trim(), box).show();
        });
    }
    static VBox study(DeskStore store, String book, int chapter, int verse, String text) throws SQLException {
        VBox box = new VBox(10); List<String[]> notes = comments(store, book, chapter, verse); List<Object[]> dictionaries = all(store);
        if (!notes.isEmpty()) box.getChildren().add(DeskUi.heading("Comentários"));
        for (String[] n : notes) box.getChildren().add(DeskUi.card(DeskUi.heading(n[1]), DeskUi.muted(n[0]), DeskUi.text(n[2]), DeskUi.row(DeskUi.button("Copiar", false, () -> DeskBible.copy(n[1] + "\n" + n[2] + "\n— " + n[0])))));
        VBox words = new VBox(10); Set<String> seen = new HashSet<>();
        if (!dictionaries.isEmpty()) for (String w : BibleWords.words(text)) for (BibleWords.Entry e : find(store, w, false)) if (seen.add(e.dictionary + "\n" + e.topic)) words.getChildren().add(card(e));
        if (!words.getChildren().isEmpty()) box.getChildren().addAll(DeskUi.heading("Palavras no dicionário"), words);
        if (box.getChildren().isEmpty()) box.getChildren().add(DeskUi.text(dictionaries.isEmpty() && store.count("SELECT COUNT(*) FROM commentaries") == 0 ? "Importe comentários e dicionários MyBible para estudar cada versículo com eles." : "Os seus comentários e dicionários não têm nada sobre este versículo."));
        return box;
    }
}
