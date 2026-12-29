package mz.bam.seeky.android;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;
import android.app.Application;
import android.content.*;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import android.os.Looper;
import java.io.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.json.JSONObject;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;

/** 5.97: vários comentários e dicionários MyBible de uma vez, e o estudo de um versículo com eles. */
@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 33, application = Application.class, qualifiers = "w360dp-h800dp-xhdpi", shadows = {ReferenceDesign5150Test.LocalStorage.class})
@LooperMode(LooperMode.Mode.PAUSED)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class BibleExtras597Test {
    ReferenceDesign5150Test f; WorkTestSupport w; ToolsActivity a;
    @Before public void before() throws Exception { f = new ReferenceDesign5150Test(); f.before(); w = new WorkTestSupport(); a = Robolectric.buildActivity(ToolsActivity.class).setup().get(); }
    @After public void after() throws Exception { UiPanel.dismissAll(a); w.close(); f.after(); }

    static File dictionary(Context c, String title) throws Exception {
        File file = new File(c.getCacheDir(), UUID.randomUUID() + ".SQLite3");
        try (SQLiteDatabase db = SQLiteDatabase.openOrCreateDatabase(file, null)) {
            db.execSQL("CREATE TABLE info(name TEXT,value TEXT)"); db.execSQL("INSERT INTO info VALUES('description',?)", new Object[]{title});
            db.execSQL("CREATE TABLE dictionary(topic TEXT,definition TEXT)");
            db.execSQL("INSERT INTO dictionary VALUES('Criação','<p><b>Criação</b></p><p>Obra de Deus &amp; início.</p>'),('Céu','O firmamento.'),('Coração','O interior da pessoa.'),('G0026','agápe, amor'),('Vazio',''),('Binário',x'0102')");
        }
        return file;
    }
    static File comments(Context c, String title, String text) throws Exception {
        File file = new File(c.getCacheDir(), UUID.randomUUID() + ".SQLite3");
        try (SQLiteDatabase db = SQLiteDatabase.openOrCreateDatabase(file, null)) {
            db.execSQL("CREATE TABLE info(name TEXT,value TEXT)"); db.execSQL("INSERT INTO info VALUES('description',?)", new Object[]{title});
            db.execSQL("CREATE TABLE commentaries(book_number NUMERIC,chapter_number_from NUMERIC,verse_number_from NUMERIC,chapter_number_to NUMERIC,verse_number_to NUMERIC,marker TEXT,text TEXT)");
            db.execSQL("INSERT INTO commentaries VALUES(10,1,1,1,2,'',?),(500,3,16,3,16,'','João.')", new Object[]{text});
        }
        return file;
    }
    String job(String name, File file, boolean choose) throws Exception { return w.job("bible_module", new JSONObject().put("name", name).put("title", "x").put("choose", choose).put("uri", w.source(UUID.randomUUID().toString(), name, file).toString())); }
    void settle() throws Exception { PlusUi.WORK.submit(() -> {}).get(15, TimeUnit.SECONDS); shadowOf(Looper.getMainLooper()).idleFor(900, TimeUnit.MILLISECONDS); }
    String panel() { String all = ""; for (UiPanel p : UiPanel.open.get(a)) all += BooksToolsTest.labels(p.root); return all; }

    @Test public void wordsAreFoundWithoutAccentsPluralsOrZeros() {
        assertEquals("coracao", BibleWords.key(" CORAÇÃO! ")); assertEquals("g26", BibleWords.key("G0026"));
        assertTrue(BibleWords.forms("corações").contains("coracao")); assertTrue(BibleWords.forms("homens").contains("homem")); assertTrue(BibleWords.forms("luzes").contains("luz"));
        assertEquals(Arrays.asList("princípio", "Deus", "criou", "céus", "terra"), BibleWords.words("No princípio, Deus criou os céus e a terra; Deus."));
        assertEquals(BibleWords.DICTIONARY, BibleWords.kind("/x/A.dictionary.SQLite3")); assertEquals(BibleWords.COMMENTS, BibleWords.kind("A.commentaries.sqlite3")); assertEquals("", BibleWords.kind("A.SQLite3"));
        StringBuilder big = new StringBuilder(); for (int i = 0; i < 30000; i++) big.append("palavra "); for (String b : BibleWords.blocks(big.toString())) assertTrue(b.length() <= 65536);
    }

    @Test public void modulesGoToTheirPlaceAndReimportingDoesNotRepeat() throws Exception {
        w.run(job("a.dictionary.SQLite3", dictionary(a, "Dicionário A"), true));
        w.run(job("sem-tipo.SQLite3", dictionary(a, "Dicionário A"), true));
        w.run(job("c1.commentaries.SQLite3", comments(a, "Comentário 1", "Um."), true));
        w.run(job("c2.commentaries.SQLite3", comments(a, "Comentário 2", "Dois."), false));
        assertEquals("4", BibleDictionaries.all(a).get(0)[2]); assertEquals(1, BibleDictionaries.all(a).size());
        assertEquals(2, BibleComments.all(a).size()); assertEquals("Comentário 1", BibleComments.title(a, BibleComments.chosen(a)));
        w.run(job("c1.commentaries.SQLite3", comments(a, "Comentário 1", "Um."), false));
        assertEquals(2, BibleComments.all(a).size()); assertEquals("o repetido em uso continua escolhido", "Comentário 1", BibleComments.title(a, BibleComments.chosen(a)));
        assertEquals("Criação\nObra de Deus & início.", BibleDictionaries.find(a, "criacao", false).get(0).text);
        assertEquals(1, BibleDictionaries.find(a, "corações", false).size()); assertEquals(1, BibleDictionaries.find(a, "G26", false).size());
        assertTrue(BibleDictionaries.find(a, "cor", false).isEmpty()); assertEquals(1, BibleDictionaries.find(a, "cor", true).size());
        assertEquals(2, BibleComments.verse(a, "Génesis", 1, 2).size()); assertTrue(BibleComments.verse(a, "Génesis", 1, 3).isEmpty());
    }

    @Test public void aWrongFileExplainsItselfAndLeavesNothing() throws Exception {
        File bible = new File(a.getCacheDir(), "b.SQLite3"); try (SQLiteDatabase db = SQLiteDatabase.openOrCreateDatabase(bible, null)) { db.execSQL("CREATE TABLE verses(x INTEGER)"); }
        File empty = new File(a.getCacheDir(), "v.SQLite3"); try (SQLiteDatabase db = SQLiteDatabase.openOrCreateDatabase(empty, null)) { db.execSQL("CREATE TABLE dictionary(topic TEXT,definition TEXT)"); }
        for (Object[] x : new Object[][]{{bible, "é uma Bíblia"}, {empty, "não tem definições"}}) {
            String id = job("x.dictionary.SQLite3", (File) x[0], true);
            try { w.run(id); fail(); } catch (IOException e) { assertTrue(e.getMessage(), e.getMessage().contains((String) x[1])); }
            assertFalse(new File(SummaryWork.root(a, id), "module.sqlite3").exists());
        }
        assertTrue(BibleDictionaries.all(a).isEmpty());
    }

    @Test public void oneChoiceQueuesBiblesCommentariesAndDictionaries() throws Exception {
        ClipData clip = ClipData.newRawUri("b", Uri.parse("content://x/A21.SQLite3"));
        for (String s : new String[]{"M.commentaries.SQLite3", "N.commentaries.SQLite3", "D.dictionary.SQLite3", "P.plan.SQLite3"}) clip.addItem(new ClipData.Item(Uri.parse("content://x/" + s)));
        Intent data = new Intent(); data.setClipData(clip); a.onActivityResult(ToolsActivity.BIBLES, android.app.Activity.RESULT_OK, data); settle();
        Map<String, String> jobs = new TreeMap<>(); int chosen = 0;
        try (TaskStore db = new TaskStore(a); android.database.Cursor c = db.getReadableDatabase().rawQuery("SELECT title,state,payload FROM jobs", null)) { while (c.moveToNext()) { jobs.put(c.getString(0), c.getString(1)); if (new JSONObject(c.getString(2)).optBoolean("choose")) chosen++; } }
        assertEquals(new TreeSet<>(Arrays.asList("Importar Bíblia · A21", "Importar comentário · M", "Importar comentário · N", "Importar dicionário · D")), jobs.keySet());
        assertEquals("só um comentário fica escolhido", 1, chosen);
        assertFalse("nenhuma fica parada à espera de um toque: " + jobs, jobs.containsValue("paused"));
    }

    @Test public void studyingAVerseShowsEveryCommentaryAndItsWords() throws Exception {
        BibleDictionaries.study(a, "Génesis", 1, 1, "x"); settle(); assertTrue(panel(), panel().contains("Importar comentários e dicionários")); UiPanel.dismissAll(a);
        BibleDictionaries.load(a, dictionary(a, "Dicionário A"), "Dicionário A", () -> false);
        BibleComments.load(a, comments(a, "c", "O início de tudo."), "Comentário 1", () -> false); BibleComments.load(a, comments(a, "c", "Deus é o Criador."), "Comentário 2", () -> false);
        BibleDictionaries.study(a, "Génesis", 1, 1, "No princípio, Deus criou os céus e a terra."); settle(); String text = panel();
        for (String s : new String[]{"Génesis 1:1", "Comentário 1", "O início de tudo.", "Comentário 2", "Deus é o Criador.", "céus", "O firmamento."}) assertTrue(s + " em " + text, text.contains(s));
        f.capture(UiPanel.open.get(a).iterator().next().root, "estudar-versiculo-597", 720, 1300); UiPanel.dismissAll(a);
        a.dictionaries(); settle(); text = panel(); assertTrue(text, text.contains("Procurar uma palavra") && text.contains("Dicionário A") && text.contains("4 entradas"));
        f.capture(UiPanel.open.get(a).iterator().next().root, "dicionarios-597", 720, 1100);
    }
}
