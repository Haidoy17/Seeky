package mz.bam.seeky.android;

import android.content.Context;
import android.database.sqlite.*;
import android.net.Uri;
import java.io.*;
import org.json.JSONObject;

/** 5.97: importa um comentário ou dicionário MyBible como tarefa, reconhecido pelo conteúdo e não só pelo nome. */
final class BibleExtrasWork {
    private BibleExtrasWork() {}
    static void run(Context c, StudyStore.Row job, TaskStore work, TaskService.Control control) throws Exception {
        String id = job.s("id"); JSONObject data = new JSONObject(job.s("payload"));
        File copy = new File(SummaryWork.root(c, id), "module.sqlite3");
        try {
            control.progress(AppLanguage.text(c, "A copiar o módulo"), 0, 0);
            try (InputStream in = ApkInstallActivity.openSource(c, Uri.parse(data.getString("uri")))) { if (in == null) throw new IOException("Ficheiro indisponível."); StudyFiles.copy(in, copy, 536870912L, control::cancelled); }
            control.check(); control.progress(AppLanguage.text(c, "A importar"), 0, 0);
            String title = BibleMyBible.description(copy, BibleWords.title(data.getString("name")));
            if (kind(copy).equals(BibleWords.DICTIONARY)) { long n = BibleDictionaries.load(c, copy, title, control::cancelled)[1]; control.progress(n + " " + AppLanguage.text(c, "entradas do dicionário importadas"), n, n); }
            else { long n = BibleComments.load(c, copy, title, data.optBoolean("choose", true), control::cancelled)[1]; control.progress(n + " " + AppLanguage.text(c, "comentários carregados."), n, n); }
        } finally { copy.delete(); }
    }
    static String kind(File file) throws IOException {
        byte[] head = new byte[16]; try (InputStream in = new FileInputStream(file)) { if (in.read(head) != 16 || !new String(head, "US-ASCII").equals("SQLite format 3\000")) throw new IOException("O ficheiro não é um módulo MyBible SQLite3."); }
        try (SQLiteDatabase db = SQLiteDatabase.openDatabase(file.getPath(), null, SQLiteDatabase.OPEN_READONLY | SQLiteDatabase.NO_LOCALIZED_COLLATORS)) {
            if (BibleMyBible.table(db, "dictionary")) return BibleWords.DICTIONARY;
            if (BibleMyBible.table(db, "commentaries")) return BibleWords.COMMENTS;
            if (BibleMyBible.table(db, "verses")) throw new IOException("Este ficheiro é uma Bíblia. Use Importar Bíblias.");
            throw new IOException("Este ficheiro não é um comentário nem um dicionário MyBible.");
        } catch (SQLiteException e) { throw new IOException("Não foi possível ler o módulo MyBible SQLite3: " + e.getMessage(), e); }
    }
}
