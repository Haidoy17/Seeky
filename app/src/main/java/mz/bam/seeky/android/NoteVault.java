package mz.bam.seeky.android;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.DatabaseErrorHandler;
import android.database.sqlite.SQLiteDatabase;
import java.io.File;
import java.util.*;

/**
 * 5.108 · Who may see a note (DADOS-01). The text of the notes lives in the study database and the lock beside it, so
 * every reader of that table goes through here: {@link StudyStore} hands out a locked note without its title, text or
 * tags, and refuses to change or delete it. Only {@link NotepadStore} reads the text, for the notebook, which asks for
 * the fingerprint, face or PIN first. The locked ids are also kept in a small mirror: if the looks are lost or cannot
 * be read, a note stays locked instead of opening by itself.
 */
final class NoteVault {
    private NoteVault() {}
    static final String PREFS = "note_locks", IDS = "ids", TITLE = "Nota bloqueada";
    static final String REFUSED = "Esta nota está bloqueada. Abra-a no Bloco de notas.";

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences(PREFS, 0); }
    static synchronized Set<Long> mirror(Context c) {
        Set<Long> out = new HashSet<>();
        for (String s : prefs(c).getStringSet(IDS, Collections.emptySet())) try { out.add(Long.parseLong(s)); } catch (NumberFormatException ignored) { }
        return out;
    }
    static synchronized void mirror(Context c, Set<Long> ids) {
        Set<String> text = new HashSet<>(); for (long id : ids) text.add(String.valueOf(id));
        if (!text.equals(prefs(c).getStringSet(IDS, Collections.emptySet()))) prefs(c).edit().putStringSet(IDS, text).commit();
    }
    static synchronized void mark(Context c, long id, boolean locked) { Set<Long> ids = mirror(c); if (locked ? ids.add(id) : ids.remove(id)) mirror(c, ids); }

    /** The locked notes, or {@code null} when that cannot be known: then every note is treated as locked. */
    static synchronized Set<Long> locked(Context c) {
        Set<Long> ids = mirror(c);
        try (NotepadStore pad = new NotepadStore(c); Cursor r = pad.getReadableDatabase().rawQuery("SELECT note,locked FROM meta", null)) {
            while (r.moveToNext()) if (r.getInt(1) != 0) ids.add(r.getLong(0)); else ids.remove(r.getLong(0));
        } catch (RuntimeException e) { AppDiagnostics.record(c, "note-locks", e); return null; }
        mirror(c, ids);
        return ids;
    }
    /** After a copy replaced every note the old numbers mean nothing: the mirror starts again from the restored state. */
    static synchronized void restored(Context c) {
        Set<Long> ids = new HashSet<>();
        try (NotepadStore pad = new NotepadStore(c); Cursor r = pad.getReadableDatabase().rawQuery("SELECT note FROM meta WHERE locked<>0", null)) { while (r.moveToNext()) ids.add(r.getLong(0)); } catch (RuntimeException e) { AppDiagnostics.record(c, "note-locks", e); return; }
        mirror(c, ids);
    }
    static boolean locked(Context c, long id) { Set<Long> ids = locked(c); return ids == null || ids.contains(id); }
    /** Part of a WHERE that leaves the locked notes out, so a search cannot guess what they say. */
    static String exclude(Context c, String column) {
        Set<Long> ids = locked(c); if (ids == null) return " AND 0"; if (ids.isEmpty()) return "";
        StringBuilder out = new StringBuilder(" AND " + column + " NOT IN ("); boolean first = true; for (long id : ids) { out.append(first ? "" : ",").append(id); first = false; } return out.append(')').toString();
    }
    static List<StudyStore.Row> seal(Context c, List<StudyStore.Row> rows) {
        if (rows.isEmpty()) return rows;
        Set<Long> ids = locked(c);
        for (StudyStore.Row r : rows) if (ids == null || ids.contains(r.id())) {
            for (String k : new String[]{"body", "cues", "summary", "tags"}) if (r.containsKey(k)) r.put(k, "");
            r.put("title", AppLanguage.text(c, TITLE)); r.put("locked", "1");
        }
        return rows;
    }
    static boolean sealed(StudyStore.Row r) { return r != null && r.s("locked").equals("1"); }
    static void check(Context c, long id) { if (id > 0 && locked(c, id)) throw new IllegalStateException(REFUSED); }
    /** Copies of the text left by the study forms (drafts, last export) go away when a note is locked. */
    static void forget(Context c, long id) { SharedPreferences p = c.getSharedPreferences("studies", 0); if (p.contains("note_draft_note_" + id) || p.contains("export_note")) p.edit().remove("note_draft_note_" + id).remove("export_note").commit(); }

    /** A damaged looks database is put aside (never erased): the locks go on in the mirror. */
    static final class Keep implements DatabaseErrorHandler {
        final Context c; Keep(Context c) { this.c = c; }
        @Override public void onCorruption(SQLiteDatabase db) {
            File file = new File(db.getPath()); try { db.close(); } catch (RuntimeException ignored) { }
            String aside = file.getPath() + ".danificada-" + System.currentTimeMillis();
            if (file.isFile() && !file.renameTo(new File(aside))) AppDiagnostics.record(c, "notepad-damaged", new java.io.IOException("rename"));
            for (String end : new String[]{"-wal", "-journal", "-shm"}) { File f = new File(file.getPath() + end); if (f.isFile()) f.renameTo(new File(aside + end)); }
        }
    }
}
