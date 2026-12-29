package mz.bam.seeky.android;

import android.app.Activity;
import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;
import android.widget.EditText;
import java.io.*;
import java.util.*;
import java.util.function.BooleanSupplier;

/** 5.97: dicionários MyBible (.dictionary.SQLite3) no telemóvel. A procura vê todos os importados. */
final class BibleDictionaries extends SQLiteOpenHelper {
    BibleDictionaries(Context c) { super(c.getApplicationContext(), "seeky-bible-dictionaries.db", null, 1); }
    @Override public void onCreate(SQLiteDatabase d) {
        d.execSQL("CREATE TABLE dictionaries(id INTEGER PRIMARY KEY,title TEXT NOT NULL,entries INTEGER NOT NULL,created INTEGER NOT NULL)");
        d.execSQL("CREATE TABLE entries(id INTEGER PRIMARY KEY,dictionary INTEGER NOT NULL,topic TEXT NOT NULL,word TEXT NOT NULL,value TEXT NOT NULL)");
        d.execSQL("CREATE INDEX entries_word ON entries(word)");
        d.execSQL("CREATE INDEX entries_of ON entries(dictionary)");
    }
    @Override public void onUpgrade(SQLiteDatabase d, int o, int n) {}

    interface Sink { void entry(String topic, String text) throws Exception; }
    /** Lê o módulo; devolve quantas entradas. Nenhum SQL do ficheiro é executado. */
    static int read(File file, Sink sink, BooleanSupplier stop) throws Exception {
        try (SQLiteDatabase db = SQLiteDatabase.openDatabase(file.getPath(), null, SQLiteDatabase.OPEN_READONLY | SQLiteDatabase.NO_LOCALIZED_COLLATORS)) {
            if (!BibleMyBible.table(db, "dictionary") || !BibleMyBible.columns(db, "dictionary").containsAll(Arrays.asList("topic", "definition"))) throw new IOException("Este ficheiro não é um dicionário MyBible (.dictionary.SQLite3).");
            int count = 0;
            try (Cursor c = db.rawQuery("SELECT topic,substr(definition,1," + BibleWords.MAX_DEFINITION + "),typeof(definition) FROM dictionary", null)) {
                while (c.moveToNext()) {
                    if (stop.getAsBoolean()) throw new InterruptedIOException("Importação cancelada.");
                    if (c.isNull(0) || !"text".equals(c.getString(2))) continue;
                    String topic = BibleMyBible.clean(c.getString(0)); if (BibleWords.key(topic).isEmpty()) continue;
                    StringBuilder text = new StringBuilder();
                    for (String block : BibleWords.blocks(c.getString(1))) { String line = BibleMyBible.clean(block); if (!line.isEmpty()) { if (text.length() > 0) text.append('\n'); text.append(line); } }
                    if (text.length() == 0) continue;
                    if (++count > BibleWords.MAX_ENTRIES) throw new IOException("Demasiadas entradas no dicionário.");
                    sink.entry(topic, text.toString());
                }
            }
            if (count == 0) throw new IOException("O dicionário não tem definições de texto.");
            return count;
        } catch (SQLiteException e) { throw new IOException("Não foi possível ler o módulo MyBible SQLite3: " + e.getMessage(), e); }
    }
    /** Carrega um módulo; devolve {id, entradas}. Se falhar nada fica guardado; o mesmo dicionário substitui a cópia anterior. */
    static long[] load(Context c, File module, String title, BooleanSupplier stop) throws Exception {
        try (BibleDictionaries db = new BibleDictionaries(c)) {
            SQLiteDatabase w = db.getWritableDatabase(); w.beginTransaction();
            try {
                long id = w.insertOrThrow("dictionaries", null, StudyStore.values("title", title, "entries", 0, "created", System.currentTimeMillis())); int n;
                try (SQLiteStatement add = w.compileStatement("INSERT INTO entries(dictionary,topic,word,value) VALUES(?,?,?,?)")) {
                    n = read(module, (topic, text) -> { add.bindLong(1, id); add.bindString(2, topic); add.bindString(3, BibleWords.key(topic)); add.bindString(4, text); add.executeInsert(); }, stop);
                }
                String[] same = {title, "" + n, "" + id};
                w.execSQL("DELETE FROM entries WHERE dictionary IN (SELECT id FROM dictionaries WHERE title=? AND entries=? AND id<>?)", same);
                w.execSQL("DELETE FROM dictionaries WHERE title=? AND entries=? AND id<>?", same);
                w.update("dictionaries", StudyStore.values("entries", n), "id=?", new String[]{"" + id});
                w.setTransactionSuccessful(); return new long[]{id, n};
            } finally { w.endTransaction(); }
        }
    }
    /** {id, título, entradas}, por ordem alfabética. */
    static List<String[]> all(Context c) {
        List<String[]> out = new ArrayList<>();
        try (BibleDictionaries db = new BibleDictionaries(c); Cursor r = db.getReadableDatabase().rawQuery("SELECT id,title,entries FROM dictionaries ORDER BY title COLLATE NOCASE", null)) { while (r.moveToNext()) out.add(new String[]{r.getString(0), r.getString(1), r.getString(2)}); } catch (Exception ignored) {}
        return out;
    }
    static void delete(Context c, long id) {
        try (BibleDictionaries db = new BibleDictionaries(c)) {
            SQLiteDatabase w = db.getWritableDatabase(); w.beginTransaction();
            try { w.delete("entries", "dictionary=?", new String[]{"" + id}); w.delete("dictionaries", "id=?", new String[]{"" + id}); w.setTransactionSuccessful(); } finally { w.endTransaction(); }
        }
    }
    /** A palavra (ou o seu singular) em todos os dicionários; sem nenhuma, as que começam por ela. */
    static List<BibleWords.Entry> find(Context c, String word, boolean similar) {
        try (BibleDictionaries db = new BibleDictionaries(c)) {
            SQLiteDatabase r = db.getReadableDatabase(); List<BibleWords.Entry> out = new ArrayList<>();
            for (String form : BibleWords.forms(word)) { out = rows(r, "e.word=?", form); if (!out.isEmpty()) return out; }
            String key = BibleWords.key(word);
            return similar && key.length() > 1 ? rows(r, "e.word>=? AND e.word<?", key, key + '\uffff') : out;
        }
    }
    private static List<BibleWords.Entry> rows(SQLiteDatabase r, String where, String... args) {
        List<BibleWords.Entry> out = new ArrayList<>();
        try (Cursor q = r.rawQuery("SELECT e.topic,e.value,d.title FROM entries e JOIN dictionaries d ON d.id=e.dictionary WHERE " + where + " ORDER BY e.word,d.title COLLATE NOCASE LIMIT 40", args)) { while (q.moveToNext()) out.add(new BibleWords.Entry(q.getString(0), q.getString(1), q.getString(2))); }
        return out;
    }

    // ---- no ecrã ----

    static void ask(Activity a) {
        EditText input = PlusUi.input(a, "Palavra (ex.: graça, Moisés, G26)", "", 120);
        new UiDialog.Builder(a).setTitle("Procurar no dicionário").setView(input).setPositiveButton("Procurar", (d, w) -> lookup(a, input.getText().toString())).setNegativeButton("Cancelar", null).show();
    }
    static void lookup(Activity a, String word) {
        String asked = WordLookup.clean(word); if (BibleWords.key(asked).isEmpty()) { PlusUi.toast(a, "Escreva uma palavra."); return; }
        PlusUi.run(a, () -> {
            List<BibleWords.Entry> found = find(a, asked, true);
            PlusUi.post(a, () -> {
                if (found.size() == 1) { show(a, found.get(0)); return; }
                UiPanel p = new UiPanel(a, asked, AppLanguage.text(a, "Dicionários bíblicos"), "dictionary");
                if (found.isEmpty()) p.note(all(a).isEmpty() ? "Ainda não importou nenhum dicionário." : "Os seus dicionários não têm esta palavra.");
                add(a, p, found); p.show();
            });
        });
    }
    static void add(Activity a, UiPanel p, List<BibleWords.Entry> found) { for (BibleWords.Entry e : found) p.action("dictionary", e.topic, e.dictionary + " · " + BibleWords.brief(e.text), false, () -> show(a, e)); }
    static void show(Activity a, BibleWords.Entry e) {
        new UiDialog.Builder(a).setTitle(e.topic).setMessage(e.text + "\n\n— " + e.dictionary).setPositiveButton("Fechar", null)
            .setNegativeButton("Copiar", (d, w) -> { ((ClipboardManager) a.getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText(e.topic, e.topic + "\n" + e.text + "\n— " + e.dictionary)); PlusUi.toast(a, "Definição copiada."); }).show();
    }
    /** Os comentários de todos os módulos sobre um versículo e as palavras dele que estão nos dicionários. */
    static void study(Activity a, String book, int chapter, int verse, String text) {
        PlusUi.run(a, () -> {
            List<String[]> notes = BibleComments.verse(a, book, chapter, verse); boolean any = !all(a).isEmpty();
            Map<String, List<BibleWords.Entry>> words = new LinkedHashMap<>();
            if (any) for (String w : BibleWords.words(text)) { List<BibleWords.Entry> e = find(a, w, false); if (!e.isEmpty()) words.put(w, e); }
            boolean none = !any && BibleComments.all(a).isEmpty();
            PlusUi.post(a, () -> {
                UiPanel p = new UiPanel(a, book + " " + chapter + ":" + verse, AppLanguage.text(a, "Comentários e dicionários"), "course");
                if (!notes.isEmpty()) { p.section("Comentários"); for (String[] n : notes) p.action("contents", n[0], n[1] + " · " + BibleWords.brief(n[2]), false, () -> new UiDialog.Builder(a).setTitle(n[1]).setMessage(n[2] + "\n\n— " + n[0]).setPositiveButton("Fechar", null).show()); }
                if (!words.isEmpty()) { p.section("Palavras no dicionário"); for (Map.Entry<String, List<BibleWords.Entry>> w : words.entrySet()) { List<BibleWords.Entry> e = w.getValue(); p.action("dictionary", w.getKey(), e.get(0).dictionary + (e.size() > 1 ? " +" + (e.size() - 1) : "") + " · " + BibleWords.brief(e.get(0).text), false, () -> { if (e.size() == 1) show(a, e.get(0)); else lookup(a, w.getKey()); }); } }
                if (none) p.note("Importe comentários e dicionários MyBible para estudar cada versículo com eles.");
                else if (notes.isEmpty() && words.isEmpty()) p.note("Os seus comentários e dicionários não têm nada sobre este versículo.");
                if (none) p.action("add", "Importar comentários e dicionários", "Vários ficheiros MyBible de uma vez", false, () -> a.startActivity(new Intent(a, ToolsActivity.class).putExtra("page", "home").putExtra("pick_modules", true)));
                p.show();
            });
        });
    }
}
