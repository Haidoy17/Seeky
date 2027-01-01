package mz.bam.seeky.android;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteException;
import android.database.sqlite.SQLiteOpenHelper;
import android.net.Uri;
import java.io.*;
import java.util.*;
import org.json.*;

/**
 * 5.108 (DADOS-02) · What a whole copy carries besides the library, and the state of the notes.
 *
 * <ul><li>In the copy: studies, reader, collections and Bible (the three of always); the looks of the notes (lock, colour,
 * folder, pin, reminder, paper, spacing, bin); the identities used by the computer; the marks; the Bible study, comments,
 * titles and dictionaries; the pictures and recordings of the notes; preferences.</li>
 * <li>Rebuilt on the phone: file catalogue, library search, music library, running tasks, lyrics, covers of albums.</li>
 * <li>Left out on purpose: keys and passwords, the pairing with the computer, the private folder, caches.</li></ul>
 */
final class BackupInventory {
    private BackupInventory() {}
    static final String NOTES = "seeky-notepad.db", SYNC = "seeky-sync.db", MARKS = "seeky-marks.db", MEDIA = "notepad-media";
    /** Databases of the second format, after the three of {@link WorkspaceBackup#DATABASES}. */
    static final String[] BESIDE = {NOTES, SYNC, MARKS, "seeky-bible-study.db", "seeky-bible-comments.db", "seeky-bible-titles.db", "seeky-bible-dictionaries.db"};

    static SQLiteOpenHelper helper(Context c, String name) {
        switch (name) {
            case NOTES: return new NotepadStore(c);
            case SYNC: return new PhoneSync.Ids(c);
            case MARKS: return new Highlights.Store(c);
            case "seeky-bible-study.db": return new BibleStudyStore(c);
            case "seeky-bible-comments.db": return new BibleComments(c);
            case "seeky-bible-titles.db": return new BibleTitles(c);
            case "seeky-bible-dictionaries.db": return new BibleDictionaries(c);
            default: throw new IllegalArgumentException(name);
        }
    }
    static String label(String name) { switch (name) { case NOTES: return "estado das notas"; case SYNC: return "ligação das notas ao computador"; case MARKS: return "marcações"; default: return "estudo da Bíblia"; } }
    static Set<String> databases(boolean second) { Set<String> out = new LinkedHashSet<>(Arrays.asList(WorkspaceBackup.DATABASES)); if (second) out.addAll(Arrays.asList(BESIDE)); return out; }

    static List<String> columns(SQLiteDatabase db, String schema, String table) {
        List<String> out = new ArrayList<>(); WorkspaceBackup.quote(table);
        try (Cursor c = db.rawQuery("PRAGMA " + schema + ".table_info(" + WorkspaceBackup.quote(table) + ")", null)) { while (c.moveToNext()) out.add(WorkspaceBackup.quote(c.getString(1))); }
        return out;
    }
    /** An older copy may have fewer tables or columns (they take their usual value); never unknown ones. */
    static void validate(Context c, String name, File file) throws Exception {
        try (SQLiteOpenHelper helper = helper(c, name); SQLiteDatabase db = SQLiteDatabase.openDatabase(file.getPath(), null, SQLiteDatabase.OPEN_READONLY)) {
            try (Cursor check = db.rawQuery("PRAGMA quick_check", null)) { if (!check.moveToFirst() || !check.getString(0).equals("ok")) throw new IOException("Base de dados danificada."); }
            try (Cursor more = db.rawQuery("SELECT COUNT(*) FROM sqlite_master WHERE type IN ('trigger','view')", null)) { more.moveToFirst(); if (more.getLong(0) != 0) throw new IOException("A cópia contém estruturas não permitidas."); }
            SQLiteDatabase here = helper.getWritableDatabase(); Set<String> known = WorkspaceBackup.schema(here, "").keySet();
            for (String table : WorkspaceBackup.schema(db, "").keySet()) if (!known.contains(table) || !new HashSet<>(columns(here, "main", table)).containsAll(columns(db, "main", table))) throw new IOException("Esta cópia exige uma versão mais recente do Seeky.");
            if (name.equals(NOTES)) {
                if (!WorkspaceBackup.schema(db, "").containsKey("meta")) throw new IOException("Falta o estado das notas na cópia.");
                try (Cursor r = db.rawQuery("SELECT 1 FROM meta WHERE locked NOT IN (0,1) OR note<=0 OR length(folder)>1000 OR length(source)>12000 LIMIT 1", null)) { if (r.moveToFirst()) throw new IOException("Estado de notas inválido na cópia."); }
                try (Cursor r = db.rawQuery("SELECT data,meta FROM trash", null)) { while (r.moveToNext()) { if (r.getString(0).length() > 1048576) throw new IOException("Nota eliminada demasiado extensa."); new JSONObject(r.getString(0)); new JSONObject(r.getString(1)); } }
            }
        }
    }

    // ================================================================ guardar
    /** Notes that are locked now, with the pictures and recordings that only they use. */
    static final class Locked { final Set<Long> ids = new LinkedHashSet<>(); final Set<String> media = new HashSet<>(); int trash; }
    static Locked locked(Context c) throws Exception {
        Locked out = new Locked(); Set<Long> ids = NoteVault.locked(c); if (ids == null) throw new IOException("Não foi possível confirmar as notas bloqueadas. A cópia não foi feita.");
        Set<String> open = new HashSet<>();
        try (StudyStore db = new StudyStore(c); NotepadStore pad = new NotepadStore(c)) {
            for (StudyStore.Row r : db.raw("notes", null, null, null, 10000)) { boolean shut = ids.contains(r.id()); if (shut) out.ids.add(r.id()); (shut ? out.media : open).addAll(NotepadDoc.media(r.s("body"))); }
            try (Cursor r = pad.getReadableDatabase().rawQuery("SELECT data,meta FROM trash", null)) { while (r.moveToNext()) { boolean shut = new JSONObject(r.getString(1)).optBoolean("locked"); if (shut) out.trash++; (shut ? out.media : open).addAll(NotepadDoc.media(new JSONObject(r.getString(0)).optString("body"))); } }
        }
        out.media.removeAll(open); return out;
    }
    /** Takes the locked notes out of the snapshots of a copy without a password; VACUUM leaves nothing of them in free pages. */
    static void omit(File studies, File notes, Locked locked) {
        try (SQLiteDatabase db = SQLiteDatabase.openDatabase(studies.getPath(), null, SQLiteDatabase.OPEN_READWRITE)) { for (long id : locked.ids) db.delete("notes", "id=?", new String[]{"" + id}); db.execSQL("VACUUM"); }
        try (SQLiteDatabase db = SQLiteDatabase.openDatabase(notes.getPath(), null, SQLiteDatabase.OPEN_READWRITE)) {
            for (long id : locked.ids) db.delete("meta", "note=?", new String[]{"" + id});
            List<Long> gone = new ArrayList<>(); try (Cursor r = db.rawQuery("SELECT id,meta FROM trash", null)) { while (r.moveToNext()) try { if (new JSONObject(r.getString(1)).optBoolean("locked")) gone.add(r.getLong(0)); } catch (JSONException e) { gone.add(r.getLong(0)); } }
            for (long id : gone) db.delete("trash", "id=?", new String[]{"" + id}); db.execSQL("VACUUM");
        }
    }
    /** The tasks with alarm and the drafts of locked notes are text of those notes too. */
    static void omit(JSONObject preferences, Locked locked) throws JSONException {
        JSONObject studies = preferences.optJSONObject("studies"); if (studies != null) { studies.remove("export_note"); for (long id : locked.ids) studies.remove("note_draft_note_" + id); }
        JSONObject alarms = preferences.optJSONObject(TaskAlarms.PREFS), list = alarms == null ? null : alarms.optJSONObject("list"); if (list == null) return;
        JSONArray all = new JSONArray(list.optString("value", "[]")), kept = new JSONArray(); for (int i = 0; i < all.length(); i++) if (!locked.ids.contains(all.getJSONObject(i).optLong("note"))) kept.put(all.getJSONObject(i)); list.put("value", kept.toString());
    }

    // ================================================================ recuperar
    static String key(String title, String body, long created) { try { return ReaderStore.digest(title + "\u0000" + created + "\u0000" + body); } catch (Exception e) { throw new IllegalStateException(e); } }
    /** What the phone knows of its notes, kept before they are replaced. */
    static final class Before { final Map<String, ContentValues> looks = new HashMap<>(); final Map<Long, ContentValues> locked = new LinkedHashMap<>(); final Map<Long, ContentValues> lockedLooks = new HashMap<>(); final List<ContentValues> lockedTrash = new ArrayList<>(); }
    static ContentValues values(Cursor r) { ContentValues v = new ContentValues(); for (int i = 0; i < r.getColumnCount(); i++) if (!r.isNull(i)) { if (r.getType(i) == Cursor.FIELD_TYPE_INTEGER) v.put(r.getColumnName(i), r.getLong(i)); else v.put(r.getColumnName(i), r.getString(i)); } return v; }
    /** {@code known} is read before the transaction: inside it no other connection can read the notes. */
    static Before before(Set<Long> known, SQLiteDatabase sql) throws Exception {
        if (known == null) throw new IOException("Não foi possível confirmar as notas bloqueadas. Nada foi alterado.");
        Set<Long> ids = new HashSet<>(known); Before out = new Before(); Map<Long, ContentValues> looks = new HashMap<>();
        try (Cursor r = sql.rawQuery("SELECT * FROM current_notes.meta", null)) { while (r.moveToNext()) { ContentValues v = values(r); long id = v.getAsLong("note"); looks.put(id, v); Long shut = v.getAsLong("locked"); if (shut != null && shut != 0) ids.add(id); } }
        try (Cursor r = sql.rawQuery("SELECT * FROM main.notes", null)) { while (r.moveToNext()) {
            ContentValues v = values(r); long id = v.getAsLong("id"); ContentValues look = looks.get(id); if (look == null) { look = new ContentValues(); look.put("note", id); } if (ids.contains(id)) look.put("locked", 1);
            out.looks.put(key(v.getAsString("title"), v.getAsString("body"), v.getAsLong("created")), look); if (ids.contains(id)) { out.locked.put(id, v); out.lockedLooks.put(id, look); }
        } }
        try (Cursor r = sql.rawQuery("SELECT data,meta,deleted FROM current_notes.trash", null)) { while (r.moveToNext()) if (new JSONObject(r.getString(1)).optBoolean("locked")) out.lockedTrash.add(values(r)); }
        return out;
    }
    /** The looks of the restored notes, inside the same transaction as their text. */
    static void notes(SQLiteDatabase sql, WorkspaceBackup.Staged staged, Before before) throws Exception {
        boolean second = staged.entries.containsKey("databases/" + NOTES);
        if (second) {
            for (String table : new String[]{"meta", "trash"}) { String names = String.join(",", columns(sql, "incoming_notes", table)); sql.execSQL("DELETE FROM current_notes." + table); if (!names.isEmpty()) sql.execSQL("INSERT INTO current_notes." + table + "(" + names + ") SELECT " + names + " FROM incoming_notes." + table); }
            sql.execSQL("DELETE FROM current_notes.meta WHERE note NOT IN (SELECT id FROM main.notes)");
            JSONArray locked = staged.manifest.optJSONArray("locked"); // locked while the copy was being made
            for (int i = 0; locked != null && i < locked.length(); i++) { long id = locked.getLong(i); sql.execSQL("INSERT OR IGNORE INTO current_notes.meta(note,locked) SELECT id,1 FROM main.notes WHERE id=?", new Object[]{id}); }
            JSONArray omitted = staged.manifest.optJSONArray("omitted"); // the copy says it left these out: the phone keeps its own
            for (int i = 0; omitted != null && i < omitted.length(); i++) {
                long id = omitted.getLong(i); ContentValues note = before.locked.get(id); if (note == null) continue;
                try (Cursor r = sql.rawQuery("SELECT 1 FROM main.notes WHERE id=?", new String[]{"" + id})) { if (r.moveToFirst()) continue; }
                sql.insertOrThrow("notes", null, note); sql.insertWithOnConflict("current_notes.meta", null, before.lockedLooks.get(id), SQLiteDatabase.CONFLICT_REPLACE);
            }
            if (staged.manifest.optInt("omitted_trash") > 0) for (ContentValues row : before.lockedTrash) sql.insertOrThrow("current_notes.trash", null, row);
            sql.execSQL("UPDATE main.notes SET subject=0 WHERE subject NOT IN (SELECT id FROM main.subjects)"); sql.execSQL("UPDATE main.notes SET material=0 WHERE material NOT IN (SELECT id FROM main.materials)");
        } else {
            // an old copy does not say which notes were locked: known ones keep their state, the others stay locked unless the person chose otherwise
            boolean open = staged.manifest.optBoolean("open_notes"); sql.execSQL("DELETE FROM current_notes.meta"); List<ContentValues> looks = new ArrayList<>();
            try (Cursor r = sql.rawQuery("SELECT id,title,body,created FROM main.notes", null)) { while (r.moveToNext()) { ContentValues known = before.looks.get(key(r.getString(1), r.getString(2), r.getLong(3))), v = known == null ? new ContentValues() : new ContentValues(known); v.put("note", r.getLong(0)); if (known == null) v.put("locked", open ? 0 : 1); looks.add(v); } }
            for (ContentValues v : looks) sql.insertWithOnConflict("current_notes.meta", null, v, SQLiteDatabase.CONFLICT_REPLACE);
        }
        sql.execSQL("INSERT OR IGNORE INTO current_notes.meta(note) SELECT id FROM main.notes");
    }
    /** Notes of an old copy whose lock cannot be known. */
    static int unknown(Context c, WorkspaceBackup.Staged staged) throws Exception {
        if (staged.entries.containsKey("databases/" + NOTES)) return 0;
        Set<String> here = new HashSet<>(); int out = 0; try (StudyStore db = new StudyStore(c)) { for (StudyStore.Row r : db.raw("notes", null, null, null, 10000)) here.add(key(r.s("title"), r.s("body"), r.n("created"))); }
        try (SQLiteDatabase db = SQLiteDatabase.openDatabase(staged.entries.get("databases/" + WorkspaceBackup.DATABASES[0]).getPath(), null, SQLiteDatabase.OPEN_READONLY); Cursor r = db.rawQuery("SELECT title,body,created FROM notes", null)) { while (r.moveToNext()) if (!here.contains(key(r.getString(0), r.getString(1), r.getLong(2)))) out++; }
        return out;
    }

    /** The databases beside the library, each in its own transaction; may be repeated. Returns what could not be restored. */
    static List<String> beside(Context c, Map<String, File> files, Map<String, String> paths) {
        List<String> failed = new ArrayList<>();
        for (String name : BESIDE) {
            if (name.equals(NOTES)) continue;
            File file = files.get(name);
            try (SQLiteOpenHelper helper = helper(c, name)) {
                SQLiteDatabase db = helper.getWritableDatabase();
                if (file == null) { if (name.equals(SYNC)) db.delete("ids", "kind='note'", null); continue; } // old copy: the numbers of the notes changed, the computer matches them again by their text
                db.execSQL("ATTACH DATABASE ? AS incoming", new Object[]{file.getPath()});
                try {
                    db.beginTransaction();
                    try {
                        Set<String> there = WorkspaceBackup.schema(db, "incoming.").keySet();
                        for (String table : WorkspaceBackup.schema(db, "main.").keySet()) { db.execSQL("DELETE FROM main." + WorkspaceBackup.quote(table)); if (!there.contains(table)) continue; String names = String.join(",", columns(db, "incoming", table)); db.execSQL("INSERT INTO main." + WorkspaceBackup.quote(table) + "(" + names + ") SELECT " + names + " FROM incoming." + WorkspaceBackup.quote(table)); }
                        if (name.equals(MARKS)) for (Map.Entry<String, String> p : paths.entrySet()) { if (!p.getKey().startsWith("/")) continue; Object[] uris = {Uri.fromFile(new File(p.getValue())).toString(), Uri.fromFile(new File(p.getKey())).toString()}; for (String table : new String[]{"pdf_marks", "web_marks", "books", "text_times"}) db.execSQL("UPDATE OR REPLACE main." + table + " SET uri=? WHERE uri=?", uris); }
                        db.setTransactionSuccessful();
                    } finally { db.endTransaction(); }
                } finally { db.execSQL("DETACH DATABASE incoming"); }
            } catch (SQLiteException | IllegalArgumentException | IllegalStateException e) { AppDiagnostics.record(c, "backup-beside", e); if (!failed.contains(label(name))) failed.add(label(name)); }
        }
        return failed;
    }
}
