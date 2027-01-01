package mz.bam.seeky.android;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.widget.EditText;
import java.io.*;
import java.nio.file.Files;
import java.text.DateFormat;
import java.util.*;
import org.json.JSONObject;

/**
 * Seeky no computador (telemóvel): liga-se ao Seeky para Windows na mesma rede Wi-Fi, sincroniza notas,
 * onde ficou a leitura dos livros da biblioteca, capítulos lidos, versículos para decorar, recordes do
 * jogo, marcações dos livros e versículos, músicas favoritas e audições, e troca ficheiros. Sincroniza também sozinho ao abrir o Seeky.
 * Notas bloqueadas nunca saem do telemóvel.
 */
final class PhoneSync implements OnlineBox.Local {
    static final String PREFS = "seeky_sync";
    final Context c;
    PhoneSync(Context c) { this.c = c.getApplicationContext(); }

    // ================================================================ identidade e computador
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences(PREFS, 0); }
    static String device(Context c) { String id = prefs(c).getString("device", ""); if (id.isEmpty()) { id = SyncState.uuid(); prefs(c).edit().putString("device", id).apply(); } return id; }
    static String deviceName() { String m = (Build.MANUFACTURER == null ? "" : Build.MANUFACTURER) + " " + (Build.MODEL == null ? "" : Build.MODEL); m = m.trim(); return m.isEmpty() ? "Telemóvel" : Character.toUpperCase(m.charAt(0)) + m.substring(1); }
    static SyncClient.Computer computer(Context c) {
        SharedPreferences p = prefs(c); String token = p.getString("token", ""); if (token.isEmpty()) return null;
        SyncClient.Computer pc = new SyncClient.Computer(); pc.id = p.getString("pc_id", ""); pc.name = p.getString("pc_name", "Computador"); pc.host = p.getString("pc_host", ""); pc.port = p.getInt("pc_port", SyncWire.TCP_PORT); pc.token = SyncWire.unb64(token); String key = p.getString("pc_key", ""); if (key.isEmpty()) return null; /* paired before 5.55: pair again with the new, safer method */ pc.key = SyncWire.unb64(key); return pc;
    }
    static void remember(Context c, SyncClient.Computer pc) { prefs(c).edit().putString("pc_id", pc.id).putString("pc_name", pc.name).putString("pc_host", pc.host).putInt("pc_port", pc.port).putString("token", SyncWire.b64(pc.token)).putString("pc_key", pc.key == null ? "" : SyncWire.b64(pc.key)).apply(); }
    static void forget(Context c) { closeOnline(c); prefs(c).edit().remove("pc_id").remove("pc_name").remove("pc_host").remove("pc_port").remove("token").remove("pc_key").remove("last").apply(); }

    // ================================================================ notas: identidades e apagadas
    static final class Ids extends SQLiteOpenHelper {
        Ids(Context c) { super(c.getApplicationContext(), "seeky-sync.db", null, 1); }
        @Override public void onCreate(SQLiteDatabase d) {
            d.execSQL("CREATE TABLE ids(kind TEXT NOT NULL,local INTEGER NOT NULL,uuid TEXT NOT NULL,PRIMARY KEY(kind,local),UNIQUE(kind,uuid))");
            d.execSQL("CREATE TABLE deleted(kind TEXT NOT NULL,uuid TEXT NOT NULL,at INTEGER NOT NULL,PRIMARY KEY(kind,uuid))");
        }
        @Override public void onUpgrade(SQLiteDatabase d, int o, int n) {}
        @Override public void onOpen(SQLiteDatabase d) { super.onOpen(d); if (!d.isReadOnly()) d.execSQL("CREATE TABLE IF NOT EXISTS stamps(key TEXT PRIMARY KEY,fp TEXT NOT NULL,at INTEGER NOT NULL)"); if (!d.isReadOnly()) d.execSQL(PhoneMarks.TABLE); }
        /** When a course or subject last changed (phone tables keep only "created"): the time its contents were first seen as they are now. */
        long stamp(String key, String fp, long base) {
            try (Cursor r = getReadableDatabase().rawQuery("SELECT fp,at FROM stamps WHERE key=?", new String[]{key})) { if (r.moveToFirst()) { if (r.getString(0).equals(fp)) return Math.max(base, r.getLong(1)); } else { set(key, fp, base); return base; } }
            long now = System.currentTimeMillis(); set(key, fp, now); return now;
        }
        void set(String key, String fp, long at) { ContentValues v = new ContentValues(); v.put("key", key); v.put("fp", fp); v.put("at", at); getWritableDatabase().insertWithOnConflict("stamps", null, v, SQLiteDatabase.CONFLICT_REPLACE); }
        String uuid(long local) {
            try (Cursor r = getReadableDatabase().rawQuery("SELECT uuid FROM ids WHERE kind='note' AND local=?", new String[]{"" + local})) { if (r.moveToFirst()) return r.getString(0); }
            String u = SyncState.uuid(); ContentValues v = new ContentValues(); v.put("kind", "note"); v.put("local", local); v.put("uuid", u); getWritableDatabase().insertWithOnConflict("ids", null, v, SQLiteDatabase.CONFLICT_REPLACE); return u;
        }
        long local(String uuid) { try (Cursor r = getReadableDatabase().rawQuery("SELECT local FROM ids WHERE kind='note' AND uuid=?", new String[]{uuid})) { return r.moveToFirst() ? r.getLong(0) : 0; } }
        void link(long local, String uuid) { getWritableDatabase().delete("ids", "kind='note' AND uuid=?", new String[]{uuid}); ContentValues v = new ContentValues(); v.put("kind", "note"); v.put("local", local); v.put("uuid", uuid); getWritableDatabase().insertWithOnConflict("ids", null, v, SQLiteDatabase.CONFLICT_REPLACE); }
        void tomb(String uuid, long at) { ContentValues v = new ContentValues(); v.put("kind", "note"); v.put("uuid", uuid); v.put("at", at); getWritableDatabase().insertWithOnConflict("deleted", null, v, SQLiteDatabase.CONFLICT_REPLACE); }
        void gone(String key, long at) { ContentValues v = new ContentValues(); v.put("kind", "study"); v.put("uuid", key); v.put("at", at); getWritableDatabase().insertWithOnConflict("deleted", null, v, SQLiteDatabase.CONFLICT_REPLACE); }
        Map<String, Long> goneMap() { Map<String, Long> out = new LinkedHashMap<>(); try (Cursor r = getReadableDatabase().rawQuery("SELECT uuid,at FROM deleted WHERE kind='study'", null)) { while (r.moveToNext()) out.put(r.getString(0), r.getLong(1)); } return out; }
        Map<String, Long> tombs() { Map<String, Long> out = new LinkedHashMap<>(); try (Cursor r = getReadableDatabase().rawQuery("SELECT uuid,at FROM deleted WHERE kind='note'", null)) { while (r.moveToNext()) out.put(r.getString(0), r.getLong(1)); } return out; }
    }
    /** A subject, card, question or task was deleted in Estudos: the computer deletes it too. */
    static void studyDeleted(Context c, StudyStore db, String table, long id) {
        try {
            StudyStore.Row r = db.get(table, id); if (r == null) return; String key = null;
            String subject = ""; if (!table.equals("subjects") && r.n("subject") > 0) { StudyStore.Row s = db.get("subjects", r.n("subject")); if (s != null) subject = s.s("title"); }
            switch (table) {
                case "subjects": key = "subject:" + SyncState.norm(r.s("title")); break;
                case "courses": key = "course:" + SyncState.norm(r.s("title")); break;
                case "cards": key = "card:" + SyncState.studyKey(subject, r.s("front")); break;
                case "questions": key = "question:" + SyncState.studyKey(subject, r.s("prompt")); break;
                case "tasks": key = "task:" + SyncState.taskKey(subject, r.s("title"), r.n("due")); break;
                default:
            }
            if (key != null) try (Ids ids = new Ids(c)) { ids.gone(key, System.currentTimeMillis()); }
        } catch (Exception ignored) {}
    }
    /** A note went to the bin: the computer removes it too at the next sync. */
    static void noteDeleted(Context c, long id) {
        try (Ids ids = new Ids(c); Cursor r = ids.getReadableDatabase().rawQuery("SELECT uuid FROM ids WHERE kind='note' AND local=?", new String[]{"" + id})) {
            if (r.moveToFirst()) { ids.tomb(r.getString(0), System.currentTimeMillis()); ids.getWritableDatabase().delete("ids", "kind='note' AND local=?", new String[]{"" + id}); }
        } catch (Exception ignored) {}
    }

    // ================================================================ estado do telemóvel
    @Override public SyncState state(long since) {
        applyPending(c); // 5.71: books that came from the computer start where they stopped there
        SyncState st = new SyncState();
        try (Ids ids = new Ids(c)) {
            for (NotepadStore.Note n : NotepadStore.all(c)) {
                if (n.locked) continue; // fica só no telemóvel
                SyncState.Note x = new SyncState.Note(); x.uuid = ids.uuid(n.id); x.title = n.title; x.body = n.body; x.folder = n.folder; x.source = n.book(); x.pinned = n.pinned; x.color = n.color; x.spacing = n.spacing; x.created = n.created; x.updated = n.updated; st.notes.add(x);
            }
            st.deleted.putAll(ids.tombs());
        }
        SyncState.attach(st, since, name -> { File f = NotepadStore.media(c, name); try { return f != null && f.isFile() && f.length() < (16 << 20) ? Files.readAllBytes(f.toPath()) : null; } catch (IOException e) { return null; } });
        SharedPreferences seeky = c.getSharedPreferences("seeky", 0);
        try (StudyStore db = new StudyStore(c); Cursor r = db.getReadableDatabase().rawQuery("SELECT id,name,bytes,mime FROM materials", null)) {
            while (r.moveToNext()) {
                String uri = StudyFileProvider.uri(c, r.getLong(0)).toString(); long at = seeky.getLong("reader_at_" + uri, 0); if (at == 0) continue;
                boolean pdf = "application/pdf".equals(r.getString(3)) || r.getString(1).toLowerCase(Locale.ROOT).endsWith(".pdf");
                SyncState.Progress p = new SyncState.Progress(); p.name = r.getString(1); p.bytes = r.getLong(2); p.kind = pdf ? "pdf" : "epub"; p.position = seeky.getInt((pdf ? "reader_page_" : "reader_chapter_") + uri, 0); p.at = at; st.progress.add(p);
            }
        } catch (Exception ignored) {}
        try (BibleStudyStore b = new BibleStudyStore(c)) {
            SQLiteDatabase d = b.getReadableDatabase();
            try (Cursor r = d.rawQuery("SELECT day,book,chapter FROM readings", null)) { while (r.moveToNext()) st.readings.add(SyncState.reading(r.getString(0), r.getString(1), r.getInt(2))); }
            try (Cursor r = d.rawQuery("SELECT title,text,interval,ease,due FROM cards", null)) { while (r.moveToNext()) { SyncState.Card x = new SyncState.Card(); x.reference = r.getString(0); x.text = r.getString(1); x.interval = r.getInt(2); x.ease = r.getInt(3); x.due = r.getLong(4); st.cards.add(x); } }
            try (Cursor r = d.rawQuery("SELECT name,level,score,correct,at FROM records", null)) { while (r.moveToNext()) { SyncState.Record x = new SyncState.Record(); x.name = r.getString(0); x.level = r.getInt(1); x.points = r.getInt(2); x.correct = r.getInt(3); x.at = r.getLong(4); st.records.add(x); } }
        } catch (Exception ignored) {}
        try (StudyStore db = new StudyStore(c)) {
            SQLiteDatabase d = db.getReadableDatabase(); Map<Long, String> names = new HashMap<>(), courseNames = new HashMap<>();
            try (Ids ids = new Ids(c)) {
                try (Cursor r = d.rawQuery("SELECT id,title,description,created FROM courses", null)) { while (r.moveToNext()) { SyncState.Course x = new SyncState.Course(); x.title = r.getString(1); x.description = r.getString(2); x.created = r.getLong(3); x.updated = ids.stamp(x.key(), courseFp(x.title, x.description), x.created); st.courses.add(x); courseNames.put(r.getLong(0), x.title); } }
                try (Cursor r = d.rawQuery("SELECT id,title,color,created,course,kind FROM subjects", null)) { while (r.moveToNext()) { SyncState.Subject x = new SyncState.Subject(); x.title = r.getString(1); x.color = r.getInt(2) & 0xffffff; x.created = r.getLong(3); x.course = courseNames.getOrDefault(r.getLong(4), ""); x.kind = SyncState.kind(r.getString(5)); x.updated = ids.stamp(x.key(), subjectFp(x), x.created); st.subjects.add(x); names.put(r.getLong(0), x.title); } }
            }
            try (Cursor r = d.rawQuery("SELECT subject,front,back,due,interval,reps,lapses,updated FROM cards WHERE suspended=0", null)) { while (r.moveToNext()) { SyncState.StudyCard x = new SyncState.StudyCard(); x.subject = names.getOrDefault(r.getLong(0), ""); x.front = r.getString(1); x.back = r.getString(2); x.due = r.getLong(3); x.interval = r.getInt(4); x.reps = r.getInt(5); x.lapses = r.getInt(6); x.updated = r.getLong(7); st.studyCards.add(x); } }
            try (Cursor r = d.rawQuery("SELECT subject,prompt,answer,choices,correct,explanation,updated FROM questions", null)) { while (r.moveToNext()) { SyncState.Question x = new SyncState.Question(); x.subject = names.getOrDefault(r.getLong(0), ""); x.prompt = r.getString(1); x.answer = r.getString(2); x.choices = r.getString(3); x.correct = r.getInt(4); x.explanation = r.getString(5); x.updated = r.getLong(6); st.questions.add(x); } }
            try (Cursor r = d.rawQuery("SELECT subject,title,due,estimate,priority,done,updated FROM tasks", null)) { while (r.moveToNext()) { SyncState.Task x = new SyncState.Task(); x.subject = names.getOrDefault(r.getLong(0), ""); x.title = r.getString(1); x.due = r.getLong(2); x.estimate = r.getInt(3); x.priority = r.getInt(4); x.done = r.getInt(5) == 1; x.updated = r.getLong(6); st.tasks.add(x); } }
        } catch (Exception ignored) {}
        try (Ids ids = new Ids(c)) { st.gone.putAll(ids.goneMap()); } catch (Exception ignored) {}
        try (MediaLibrary m = new MediaLibrary(c)) {
            SQLiteDatabase d = m.getReadableDatabase();
            try (Cursor r = d.rawQuery("SELECT t.artist,t.title,p.at FROM plays p JOIN tracks t ON t.uri=p.uri WHERE t.kind='audio' AND p.at>?", new String[]{"" + Math.max(0, since - 86400000L)})) { while (r.moveToNext()) { SyncState.Play x = new SyncState.Play(); x.song = SyncState.song(r.getString(0), r.getString(1)); x.at = r.getLong(2); st.plays.add(x); } }
            try (Cursor r = d.rawQuery("SELECT artist,title FROM tracks WHERE kind='audio' AND favorite=1", null)) { while (r.moveToNext()) st.favorites.add(SyncState.song(r.getString(0), r.getString(1))); }
        } catch (Exception ignored) {}
        long now = System.currentTimeMillis(); // 5.106
        synchronized (MARKS) { try (Ids ids = new Ids(c)) { st.marks.addAll(MarkSync.export(MarkSync.scan(new PhoneMarks(c, ids.getWritableDatabase()), now), now)); } catch (Exception e) { AppDiagnostics.record(c, "seeky-ligado-marcas", e); } }
        return st;
    }
    static final Object MARKS = new Object();

    @Override public SyncState.Changes apply(SyncState pc) throws Exception {
        SyncState mine = state(Long.MAX_VALUE); SyncState.Changes ch = SyncState.merge(mine, pc);
        try (Ids ids = new Ids(c)) {
            for (Map.Entry<String, String> e : ch.relink.entrySet()) { long local = ids.local(e.getKey()); if (local > 0) ids.link(local, e.getValue()); }
            for (Map.Entry<String, byte[]> m : pc.media.entrySet()) { File f = NotepadStore.media(c, m.getKey()); if (f != null && !f.isFile()) Files.write(f.toPath(), m.getValue()); }
            for (SyncState.Note n : ch.upsert) {
                long local = ids.local(n.uuid); NotepadStore.Note note = local > 0 ? NotepadStore.load(c, local) : null;
                if (note != null && note.locked) continue;
                if (note == null) note = new NotepadStore.Note();
                note.title = n.title; note.body = n.body; note.folder = n.folder; note.pinned = n.pinned; note.color = n.color; note.spacing = n.spacing; note.created = n.created; if (note.sourceTitle.isEmpty() && note.book().isEmpty()) note.sourceTitle = n.source;
                long id = NotepadStore.save(c, note);
                try (StudyStore db = new StudyStore(c)) { ContentValues v = new ContentValues(); v.put("updated", n.updated); v.put("created", n.created); db.getWritableDatabase().update("notes", v, "id=?", new String[]{"" + id}); }
                ids.link(id, n.uuid);
            }
            for (String u : ch.delete) { long local = ids.local(u); if (local > 0) { try { NotepadStore.trash(c, local); } catch (Exception e) { AppDiagnostics.record(c, "sync-trash", e); continue; } } // stays linked: the next synchronisation tries again
                 ids.getWritableDatabase().delete("ids", "kind='note' AND uuid=?", new String[]{u}); }
            for (Map.Entry<String, Long> t : ch.tombs.entrySet()) ids.tomb(t.getKey(), t.getValue());
        }
        if (!ch.progress.isEmpty()) {
            SharedPreferences.Editor e = c.getSharedPreferences("seeky", 0).edit();
            try (StudyStore db = new StudyStore(c); Cursor r = db.getReadableDatabase().rawQuery("SELECT id,name,bytes FROM materials", null)) {
                while (r.moveToNext()) { String key = SyncState.Progress.key(r.getString(1), r.getLong(2)); for (SyncState.Progress p : ch.progress) if (p.key().equals(key)) { String uri = StudyFileProvider.uri(c, r.getLong(0)).toString(); e.putInt((p.kind.equals("pdf") ? "reader_page_" : "reader_chapter_") + uri, p.position).putLong("reader_at_" + uri, p.at); } }
            }
            e.apply();
        }
        if (!ch.readings.isEmpty() || !ch.cards.isEmpty() || !ch.records.isEmpty()) try (BibleStudyStore b = new BibleStudyStore(c)) {
            SQLiteDatabase d = b.getWritableDatabase(); d.beginTransaction();
            try {
                for (String[] r : ch.readings) { ContentValues v = new ContentValues(); v.put("day", r[0]); v.put("book", r[1]); v.put("chapter", Integer.parseInt(r[2])); v.put("at", System.currentTimeMillis()); d.insertWithOnConflict("readings", null, v, SQLiteDatabase.CONFLICT_IGNORE); }
                for (SyncState.Card x : ch.cards) {
                    ContentValues v = new ContentValues(); v.put("text", x.text); v.put("interval", x.interval); v.put("ease", x.ease); v.put("due", x.due);
                    if (d.update("cards", v, "title=?", new String[]{x.reference}) == 0) {
                        BibleReferences.Reference ref = BibleReferences.lookup(x.reference);
                        v.put("title", x.reference); v.put("book", ref == null ? "" : ref.book); v.put("chapter", ref == null ? 0 : ref.chapter);
                        int verse = 0, last = 0; if (ref != null && !ref.ranges.isEmpty()) { verse = ref.ranges.get(0)[1]; last = Math.min(ref.ranges.get(0)[3], 999); }
                        v.put("verse", verse); v.put("last_verse", Math.max(verse, last)); v.put("created", System.currentTimeMillis()); d.insert("cards", null, v);
                    }
                }
                for (SyncState.Record x : ch.records) { ContentValues v = new ContentValues(); v.put("name", x.name); v.put("level", x.level); v.put("score", x.points); v.put("correct", x.correct); v.put("seconds", 0); v.put("at", x.at); d.insert("records", null, v); }
                d.setTransactionSuccessful();
            } finally { d.endTransaction(); }
        }
        if (!ch.plays.isEmpty() || !ch.favorites.isEmpty()) try (MediaLibrary m = new MediaLibrary(c)) {
            SQLiteDatabase d = m.getWritableDatabase(); Map<String, String> uris = new HashMap<>();
            try (Cursor r = d.rawQuery("SELECT uri,artist,title FROM tracks WHERE kind='audio'", null)) { while (r.moveToNext()) uris.putIfAbsent(SyncState.song(r.getString(1), r.getString(2)), r.getString(0)); }
            d.beginTransaction();
            try {
                for (SyncState.Play p : ch.plays) { String uri = uris.get(p.song); if (uri == null || heard(d, uri, p.at)) continue; ContentValues v = new ContentValues(); v.put("uri", uri); v.put("at", p.at); d.insert("plays", null, v); d.execSQL("UPDATE tracks SET plays=plays+1,last_played=MAX(last_played,?) WHERE uri=?", new Object[]{p.at, uri}); }
                for (String f : ch.favorites) { String uri = uris.get(f); if (uri != null) d.execSQL("UPDATE tracks SET favorite=1 WHERE uri=?", new Object[]{uri}); }
                d.setTransactionSuccessful();
            } finally { d.endTransaction(); }
        }
        if (ch.study() > 0 || !ch.goneTombs.isEmpty()) applyStudy(ch);
        if (!ch.marks.isEmpty()) synchronized (MARKS) { try (Ids ids = new Ids(c)) { PhoneMarks side = new PhoneMarks(c, ids.getWritableDatabase()); side.here(); MarkSync.apply(side, ch.marks); } }
        if (ch.notes() > 0 || !ch.cards.isEmpty() || !ch.readings.isEmpty() || ch.study() > 0) StudyEvents.changed();
        return ch;
    }

    /** 5.106: a play already here is not counted again (every sync brings the last day's). */
    static boolean heard(SQLiteDatabase d, String uri, long at) { try (Cursor r = d.rawQuery("SELECT 1 FROM plays WHERE uri=? AND at=? LIMIT 1", new String[]{uri, "" + at})) { return r.moveToFirst(); } }
    static String courseFp(String title, String description) { return title + "\u0001" + description; }
    static String subjectFp(SyncState.Subject x) { return x.title + "\u0001" + (x.color & 0xffffff) + "\u0001" + SyncState.norm(x.course) + "\u0001" + SyncState.kind(x.kind); }
    /** Estudos from the computer: courses and subjects by name, cards/questions/tasks (newest wins), deletions. */
    void applyStudy(SyncState.Changes ch) throws Exception {
        try (StudyStore db = new StudyStore(c); Ids ids = new Ids(c)) {
            SQLiteDatabase d = db.getWritableDatabase(); Map<String, Long> subjects = new HashMap<>(), courses = new HashMap<>();
            try (Cursor r = d.rawQuery("SELECT id,title FROM courses", null)) { while (r.moveToNext()) courses.put(SyncState.norm(r.getString(1)), r.getLong(0)); }
            for (SyncState.Course x : ch.courses) { Long id = courses.get(SyncState.norm(x.title)); if (id == null) courses.put(SyncState.norm(x.title), db.save("courses", 0, StudyStore.values("title", x.title, "description", x.description, "created", x.created > 0 ? x.created : System.currentTimeMillis()))); else d.execSQL("UPDATE courses SET title=?,description=? WHERE id=?", new Object[]{x.title, x.description, id}); ids.set(x.key(), courseFp(x.title, x.description), x.updated); }
            java.util.function.Function<String, Long> courseId = t -> { if (t == null || t.trim().isEmpty()) return 0L; Long id = courses.get(SyncState.norm(t)); if (id != null) return id; long n = db.save("courses", 0, StudyStore.values("title", t, "description", "", "created", System.currentTimeMillis())); courses.put(SyncState.norm(t), n); return n; };
            try (Cursor r = d.rawQuery("SELECT id,title FROM subjects", null)) { while (r.moveToNext()) subjects.put(SyncState.norm(r.getString(1)), r.getLong(0)); }
            for (SyncState.Subject x : ch.subjects) { long cid = courseId.apply(x.course); String kind = SyncState.kind(x.kind); if (!subjects.containsKey(SyncState.norm(x.title))) subjects.put(SyncState.norm(x.title), db.save("subjects", 0, StudyStore.values("title", x.title, "color", x.color | 0xff000000, "created", x.created > 0 ? x.created : System.currentTimeMillis(), "course", cid, "kind", kind))); else d.execSQL("UPDATE subjects SET title=?,color=?,course=?,kind=? WHERE id=?", new Object[]{x.title, x.color | 0xff000000, cid, kind, subjects.get(SyncState.norm(x.title))}); ids.set(x.key(), subjectFp(x), x.updated); }
            java.util.function.Function<String, Long> subjectId = t -> { if (t == null || t.trim().isEmpty()) return 0L; Long id = subjects.get(SyncState.norm(t)); if (id != null) return id; long n = db.save("subjects", 0, StudyStore.values("title", t, "color", 0xff3f6b4f, "created", System.currentTimeMillis())); subjects.put(SyncState.norm(t), n); return n; };
            Map<String, Long> cards = new HashMap<>(), questions = new HashMap<>(), tasks = new HashMap<>();
            try (Cursor r = d.rawQuery("SELECT c.id,COALESCE(s.title,''),c.front FROM cards c LEFT JOIN subjects s ON s.id=c.subject", null)) { while (r.moveToNext()) cards.put("card:" + SyncState.studyKey(r.getString(1), r.getString(2)), r.getLong(0)); }
            try (Cursor r = d.rawQuery("SELECT q.id,COALESCE(s.title,''),q.prompt FROM questions q LEFT JOIN subjects s ON s.id=q.subject", null)) { while (r.moveToNext()) questions.put("question:" + SyncState.studyKey(r.getString(1), r.getString(2)), r.getLong(0)); }
            try (Cursor r = d.rawQuery("SELECT t.id,COALESCE(s.title,''),t.title,t.due FROM tasks t LEFT JOIN subjects s ON s.id=t.subject", null)) { while (r.moveToNext()) tasks.put("task:" + SyncState.taskKey(r.getString(1), r.getString(2), r.getLong(3)), r.getLong(0)); }
            for (SyncState.StudyCard x : ch.studyCards) { Long id = cards.get(x.key()); android.content.ContentValues v = StudyStore.values("back", x.back, "due", x.due, "interval", x.interval, "reps", x.reps, "lapses", x.lapses, "updated", x.updated); if (id != null) d.update("cards", v, "id=?", new String[]{"" + id}); else { v.put("subject", subjectId.apply(x.subject)); v.put("front", x.front); db.save("cards", 0, v); } }
            for (SyncState.Question x : ch.questions) { Long id = questions.get(x.key()); android.content.ContentValues v = StudyStore.values("answer", x.answer, "choices", x.choices, "correct", x.correct, "explanation", x.explanation, "updated", x.updated); if (id != null) d.update("questions", v, "id=?", new String[]{"" + id}); else { v.put("subject", subjectId.apply(x.subject)); v.put("prompt", x.prompt); db.save("questions", 0, v); } }
            for (SyncState.Task x : ch.tasks) { Long id = tasks.get(x.key()); android.content.ContentValues v = StudyStore.values("estimate", x.estimate, "priority", x.priority, "done", x.done ? 1 : 0, "updated", x.updated); if (id != null) d.update("tasks", v, "id=?", new String[]{"" + id}); else { v.put("subject", subjectId.apply(x.subject)); v.put("title", x.title); v.put("due", x.due); db.save("tasks", 0, v); } }
            for (String k : ch.remove) {
                Long id = k.startsWith("card:") ? cards.get(k) : k.startsWith("question:") ? questions.get(k) : k.startsWith("task:") ? tasks.get(k) : k.startsWith("subject:") ? subjects.get(k.substring(8)) : k.startsWith("course:") ? courses.get(k.substring(7)) : null;
                if (id == null) continue;
                try { if (k.startsWith("course:")) db.deleteCourse(id); else if (k.startsWith("subject:")) db.deleteSubject(id); else db.delete(k.startsWith("card:") ? "cards" : k.startsWith("question:") ? "questions" : "tasks", id); } catch (Exception ignored) {}
            }
            for (Map.Entry<String, Long> t : ch.goneTombs.entrySet()) ids.gone(t.getKey(), t.getValue());
        }
    }

    // ================================================================ rede
    /** The saved computer; if its address changed (new Wi-Fi), finds it again by its identity. */
    static SyncClient.Computer reach(Context c) throws IOException {
        SyncClient.Computer pc = computer(c); if (pc == null) throw new IOException("Ligue primeiro o telemóvel ao computador.");
        try (java.net.Socket s = new java.net.Socket()) { s.connect(new java.net.InetSocketAddress(pc.host, pc.port), 2500); return pc; }
        catch (IOException e) {
            for (SyncClient.Computer found : SyncClient.discover(2500)) if (found.id.equals(pc.id)) { pc.host = found.host; pc.port = found.port; remember(c, pc); return pc; }
            throw new IOException("O computador \"" + pc.name + "\" não respondeu. Abra o Seeky no computador e use a mesma rede Wi-Fi.");
        }
    }
    static final class Summary { int notesHere, otherHere, notesThere, otherThere, files, booksSent, booksReceived; }
    /** Sync + files waiting on the computer. */
    static Summary now(Context c) throws Exception {
        SyncClient.Computer pc = reach(c); long since = prefs(c).getLong("last", 0);
        SyncClient.Result r = SyncClient.sync(pc, device(c), deviceName(), new PhoneSync(c), since);
        Summary s = new Summary(); s.notesHere = r.notesHere; s.otherHere = r.otherHere; s.notesThere = r.notesThere; s.otherThere = r.otherThere;
        TransferWatch watch = new TransferWatch(c, null); // 5.72: files and books on their way, in a notification
        try {
        s.files = receive(c, pc, watch);
        try { SyncClient.BookResult b = SyncClient.books(pc, device(c), deviceName(), new Books(c), watch); s.booksSent = b.sent; s.booksReceived = b.received; } // 5.71
        catch (Exception old) { AppDiagnostics.record(c, "seeky-ligado-livros", old); } // a computer with an older Seeky: the rest of the sync stands
        } finally { watch.finish(s.files + " " + AppLanguage.text(c, s.files == 1 ? "ficheiro recebido" : "ficheiros recebidos") + " · " + (s.booksReceived + s.booksSent) + " " + AppLanguage.text(c, "livros")); }
        prefs(c).edit().putLong("last", System.currentTimeMillis()).apply();
        return s;
    }
    // ================================================================ 5.71 · livros em leitura
    /** The books of the phone's shelf (Livros) for the computer; books from the computer go to Transferências/Seeky/Livros and onto the shelf. */
    static final class Books implements SyncClient.Books {
        final Context c; final List<String> saved = new ArrayList<>(); File current;
        Books(Context c) { this.c = c; }
        public List<String[]> mine() {
            List<String[]> out = new ArrayList<>(); SharedPreferences seeky = c.getSharedPreferences("seeky", 0);
            try (StudyStore db = new StudyStore(c); Cursor r = db.getReadableDatabase().rawQuery("SELECT id,name,bytes,mime FROM materials", null)) {
                while (r.moveToNext()) {
                    String uri = StudyFileProvider.uri(c, r.getLong(0)).toString(); boolean pdf = "application/pdf".equals(r.getString(3)) || r.getString(1).toLowerCase(Locale.ROOT).endsWith(".pdf");
                    out.add(new String[]{SyncState.Progress.key(r.getString(1), r.getLong(2)), r.getString(1), r.getLong(2) + "", pdf ? "pdf" : "epub", seeky.getInt((pdf ? "reader_page_" : "reader_chapter_") + uri, 0) + "", "0", seeky.getLong("reader_at_" + uri, 0) + ""});
                }
            } catch (Exception e) { AppDiagnostics.record(c, "seeky-ligado-livros", e); }
            return out;
        }
        public InputStream open(String key) throws IOException {
            try (StudyStore db = new StudyStore(c); Cursor r = db.getReadableDatabase().rawQuery("SELECT id,name,bytes FROM materials", null)) {
                while (r.moveToNext()) if (SyncState.Progress.key(r.getString(1), r.getLong(2)).equals(key)) return c.getContentResolver().openInputStream(StudyFileProvider.uri(c, r.getLong(0)));
            }
            return null;
        }
        public OutputStream create(String name, long size) throws IOException {
            File dir = new File(downloads(), "Livros"); dir.mkdirs();
            if (dir.getUsableSpace() < size + (64 << 20)) throw new IOException("Sem espaço no telemóvel para " + name + ".");
            current = SyncWire.unique(dir, name); return new BufferedOutputStream(new FileOutputStream(current));
        }
        public void received(String name, boolean ok, String kind, int position, int total, long at) {
            File f = current; current = null; if (f == null) return;
            if (!ok) { f.delete(); return; }
            saved.add(f.getPath());
            // where it stopped on the computer, applied once the book is on the shelf (the key is the name and size the shelf keeps)
            try { JSONObject pending = new JSONObject(prefs(c).getString("book_pending", "{}")); pending.put(SyncState.Progress.key(name, f.length()), new JSONObject().put("kind", kind).put("position", position).put("at", at)); prefs(c).edit().putString("book_pending", pending.toString()).apply(); } catch (Exception ignored) {}
            ImportWork.enqueueBooks(c, Collections.singletonList(Uri.fromFile(f)));
        }
    }
    /** Positions of books that came from the computer, written once the book is on the shelf. */
    static void applyPending(Context c) {
        try {
            JSONObject pending = new JSONObject(prefs(c).getString("book_pending", "{}")); if (pending.length() == 0) return;
            SharedPreferences.Editor e = c.getSharedPreferences("seeky", 0).edit(); SharedPreferences seeky = c.getSharedPreferences("seeky", 0); boolean changed = false;
            try (StudyStore db = new StudyStore(c); Cursor r = db.getReadableDatabase().rawQuery("SELECT id,name,bytes FROM materials", null)) {
                while (r.moveToNext()) {
                    String key = SyncState.Progress.key(r.getString(1), r.getLong(2)); JSONObject p = pending.optJSONObject(key); if (p == null) continue;
                    String uri = StudyFileProvider.uri(c, r.getLong(0)).toString(); boolean pdf = "pdf".equals(p.optString("kind")) || r.getString(1).toLowerCase(Locale.ROOT).endsWith(".pdf");
                    if (seeky.getLong("reader_at_" + uri, 0) < p.optLong("at")) { e.putInt((pdf ? "reader_page_" : "reader_chapter_") + uri, p.optInt("position")).putLong("reader_at_" + uri, p.optLong("at")); changed = true; }
                    pending.remove(key);
                }
            }
            if (changed) e.apply();
            prefs(c).edit().putString("book_pending", pending.toString()).apply();
        } catch (Exception ignored) {}
    }
    static File downloads() { File d = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Seeky"); d.mkdirs(); return d; }
    static int receive(Context c, SyncClient.Computer pc) throws Exception { return receive(c, pc, null); }
    static int receive(Context c, SyncClient.Computer pc, SyncClient.Watch watch) throws Exception {
        File dir = downloads(); List<String> saved = new ArrayList<>(); File[] current = {null};
        int n = SyncClient.receive(pc, device(c), deviceName(), new SyncClient.Sink() {
            public OutputStream open(String name, long size) throws IOException { if (dir.getUsableSpace() < size + (64 << 20)) throw new IOException("Sem espaço no telemóvel para " + name + "."); current[0] = SyncWire.unique(dir, name); return new BufferedOutputStream(new FileOutputStream(current[0])); }
            public void done(String name, boolean ok) { if (!ok && current[0] != null) current[0].delete(); else if (current[0] != null) saved.add(current[0].getPath()); }
        }, watch);
        if (!saved.isEmpty()) android.media.MediaScannerConnection.scanFile(c, saved.toArray(new String[0]), null, null);
        return n;
    }
    /** At start: if this phone has a computer and the last sync is older than 10 minutes, sync quietly. */
    static void auto(Context c) {
        long now = System.currentTimeMillis(); boolean wifi = now - prefs(c).getLong("last", 0) >= 600000L, net = online(c) && now - prefs(c).getLong("online_tried", 0) >= 120000L;
        if (computer(c) == null || !(wifi || net) || running) return; Context app = c.getApplicationContext();
        running = true;
        new Thread(() -> { try {
            OnlineBox.refresh(memory(app)); closePending(app); boolean done = false; if (wifi) try { now(app); done = true; } catch (Exception away) {}
            if (!done && net) onlineNow(app); // 5.106: not on the same network
        } catch (Exception ignored) {} finally { running = false; } }, "seeky-ligado").start();
    }
    // ================================================================ 5.106 · pela Internet
    static boolean online(Context c) { return prefs(c).getBoolean("online", false); }
    static OnlineBox.Memory memory(Context c) {
        SharedPreferences p = prefs(c.getApplicationContext());
        return new OnlineBox.Memory() { public String get(String k, String f) { return p.getString("net_" + k, f); } public void put(String k, String v) { p.edit().putString("net_" + k, v).apply(); } };
    }
    static OnlineBox box(Context c) throws Exception {
        SyncClient.Computer pc = computer(c); if (pc == null) throw new IOException("Ligue primeiro o telemóvel ao computador."); String[] server = OnlineBox.server(memory(c));
        if (server == null) throw new IOException("A sincronização pela Internet não está disponível agora."); return new OnlineBox(server, pc.token, "phone");
    }
    static void resetOnline(Context c) { OnlineBox.Memory m = memory(c); for (String k : new String[]{"known", "sent", "pictures", "wanted", "wanted_at", "theirs", "last"}) m.put(k, ""); }
    static void openOnline(Context c) throws Exception { prefs(c).edit().remove("online_close").apply(); box(c).open(); resetOnline(c); prefs(c).edit().putBoolean("online", true).apply(); }
    /** Off: nothing more is sent, and what was on the server is deleted (tried again at the next start if there is no Internet now). */
    static void closeOnline(Context c) {
        if (!online(c)) return; prefs(c).edit().putBoolean("online", false).apply();
        prefs(c).edit().putString("online_close", prefs(c).getString("token", "")).apply(); Context app = c.getApplicationContext(); new Thread(() -> closePending(app), "seeky-internet").start();
    }
    static void closePending(Context c) {
        String token = prefs(c).getString("online_close", ""); if (token.isEmpty()) return;
        try { String[] server = OnlineBox.server(memory(c)); if (server != null) new OnlineBox(server, SyncWire.unb64(token), "phone").close(); if (token.equals(prefs(c).getString("online_close", ""))) prefs(c).edit().remove("online_close").apply(); } catch (Exception offline) { AppDiagnostics.record(c, "seeky-internet-desligar", offline); }
    }
    static OnlineBox.Result onlineNow(Context c) throws Exception {
        prefs(c).edit().putLong("online_tried", System.currentTimeMillis()).apply();
        try { return box(c).sync(new PhoneSync(c), memory(c)); }
        catch (OnlineBox.Closed off) { prefs(c).edit().putBoolean("online", false).apply(); throw off; }
    }
    /** The Seeky left the screen: what changed goes to the server while Android still lets it. */
    static void leaving(Context c) {
        if (!online(c) || running || computer(c) == null || System.currentTimeMillis() - prefs(c).getLong("online_tried", 0) < 20000L) return; running = true; Context app = c.getApplicationContext();
        new Thread(() -> { try { onlineNow(app); } catch (Exception ignored) {} finally { running = false; } }, "seeky-internet").start();
    }
    @Override public byte[] picture(String name) { File f = NotepadStore.media(c, name); try { return f != null && f.isFile() && f.length() < (16 << 20) ? Files.readAllBytes(f.toPath()) : null; } catch (IOException e) { return null; } }
    @Override public void picture(String name, byte[] data) throws Exception { File f = NotepadStore.media(c, name); if (f != null && !f.isFile()) Files.write(f.toPath(), data); }
    static void toggleOnline(Activity a) {
        if (online(a)) { new UiDialog.Builder(a).setTitle("Desligar a sincronização pela Internet?").setMessage("O que está no servidor é apagado. Os dados ficam no telemóvel e no computador, que continuam a sincronizar na mesma rede Wi-Fi.").setPositiveButton("Desligar", (d, w) -> { closeOnline(a); PlusUi.toast(a, "Sincronização pela Internet desligada."); }).setNegativeButton("Cancelar", null).show(); return; }
        new UiDialog.Builder(a).setTitle("Sincronizar pela Internet").setMessage("Notas, marcações, estudos e leitura passam entre o telemóvel e o computador mesmo em redes diferentes e sem estarem ligados ao mesmo tempo.\n\nSem conta nem palavra-passe. Tudo é cifrado neste telemóvel antes de sair, e o servidor não consegue ler o conteúdo: vê só o tamanho, a hora e o endereço de Internet.\n\nAs notas bloqueadas ficam no telemóvel. Os livros, a música e os ficheiros continuam só pela rede Wi-Fi.\n\nLigue a mesma opção no Seeky para Windows, em Telemóvel.")
            .setPositiveButton("Ligar", (d, w) -> PlusUi.run(a, () -> { String error = null; try { openOnline(a); onlineNow(a); } catch (Exception e) { error = e.getMessage(); } final String why = error; PlusUi.post(a, () -> PlusUi.toast(a, why == null ? "Ligado. Ligue também no computador, em Telemóvel." : tr(a, why))); })).setNegativeButton("Agora não", null).show();
    }
    static volatile boolean running;
    /** 5.72: while the Seeky is open, every minute: files waiting on the computer come at once (with the bar), without a full sync. */
    static final android.os.Handler LOOP = new android.os.Handler(android.os.Looper.getMainLooper());
    static Runnable poll;
    static void watchOutbox(Context c) {
        stopWatching(); if (computer(c) == null) return; Context app = c.getApplicationContext();
        poll = new Runnable() { public void run() {
            if (!running) { running = true; new Thread(() -> { try { SyncClient.Computer pc = reach(app); if (SyncClient.waiting(pc, device(app), deviceName()) > 0) { TransferWatch w = new TransferWatch(app, null); int n = 0; try { n = receive(app, pc, w); } finally { w.finish(n + " " + AppLanguage.text(app, n == 1 ? "ficheiro recebido em Transferências/Seeky" : "ficheiros recebidos em Transferências/Seeky")); } } } catch (Exception ignored) {} finally { running = false; } }, "seeky-ligado-ficheiros").start(); }
            LOOP.postDelayed(this, 60000);
        } };
        LOOP.postDelayed(poll, 15000);
    }
    static void stopWatching() { if (poll != null) LOOP.removeCallbacks(poll); poll = null; }

    // ================================================================ ecrã
    static final int FILES = 98;
    static String tr(Context c, String s) { return AppLanguage.text(c, s); }
    static void show(Activity a) {
        SyncClient.Computer pc = computer(a); long last = prefs(a).getLong("last", 0);
        UiPanel p = new UiPanel(a, "Seeky no computador", pc == null ? tr(a, "Notas, marcações, leitura, estudo e música iguais no telemóvel e no Seeky para Windows") : tr(a, "Ligado a") + " " + pc.name + (last == 0 ? "" : " · " + tr(a, "sincronizado") + " " + DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(new Date(last))), "phone");
        if (pc == null) p.action("phone", "Ligar ao computador", tr(a, "No computador: Seeky → Telemóvel mostra o código"), false, () -> connect(a));
        else {
            p.action("refresh", "Sincronizar agora", tr(a, "Notas, marcações, leitura, estudo, música e ficheiros à espera"), false, () -> syncNow(a));
            if (online(a) || OnlineBox.server(memory(a)) != null) { // 5.106
                long at = OnlineBox.number(memory(a).get("last", "")), theirs = OnlineBox.number(memory(a).get("theirs", ""));
                p.action("globe", "Sincronizar pela Internet", !online(a) ? tr(a, "Desligado · para quando não estão na mesma rede") : tr(a, "Ligado") + (at == 0 ? "" : " · " + tr(a, "última vez") + " " + DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(new Date(at))) + (theirs == 0 ? " · " + tr(a, "à espera do computador") : ""), false, () -> toggleOnline(a));
            }
            p.action("share", "Enviar ficheiros para o computador", tr(a, "Chegam a Transferências\\Seeky no computador"), false, () -> { try { a.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*").putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true), FILES); } catch (Exception e) { PlusUi.error(a, e); } });
            p.action("phone", "Ligar a outro computador", null, false, () -> connect(a));
            p.danger("Desligar deste computador", () -> new UiDialog.Builder(a).setTitle("Desligar do computador?").setMessage("Os dados ficam nos dois; deixam só de sincronizar.").setPositiveButton("Desligar", (d, w) -> { forget(a); PlusUi.toast(a, "Desligado."); }).setNegativeButton("Cancelar", null).show());
        }
        p.show();
    }
    static void syncNow(Activity a) {
        PlusUi.toast(a, "A sincronizar com o computador…");
        PlusUi.run(a, () -> {
            try { Summary s = now(a); PlusUi.post(a, () -> PlusUi.toast(a, tr(a, "Sincronizado") + ": " + s.notesHere + " " + tr(a, s.notesHere == 1 ? "nota recebida" : "notas recebidas") + ", " + s.notesThere + " " + tr(a, s.notesThere == 1 ? "enviada" : "enviadas") + (s.files > 0 ? ", " + s.files + " " + tr(a, s.files == 1 ? "ficheiro em Transferências/Seeky" : "ficheiros em Transferências/Seeky") : "") + (s.booksReceived > 0 ? ", " + s.booksReceived + " " + tr(a, s.booksReceived == 1 ? "livro recebido" : "livros recebidos") : "") + (s.booksSent > 0 ? ", " + s.booksSent + " " + tr(a, s.booksSent == 1 ? "livro enviado ao computador" : "livros enviados ao computador") : "") + ".")); }
            catch (Exception e) {
                String m = e.getMessage();
                if (online(a)) try { OnlineBox.Result r = onlineNow(a); PlusUi.post(a, () -> PlusUi.toast(a, tr(a, "Sincronizado pela Internet") + (r.theirs == 0 ? ". " + tr(a, "O computador ainda não ligou a opção.") : ": " + r.changes.notes() + " " + tr(a, r.changes.notes() == 1 ? "nota recebida" : "notas recebidas") + ", " + r.changes.marks.size() + " " + tr(a, r.changes.marks.size() == 1 ? "marcação" : "marcações") + "."))); return; }
                catch (Exception net) { m = net.getMessage(); }
                final String why = m; PlusUi.post(a, () -> PlusUi.toast(a, why == null ? tr(a, "Não foi possível sincronizar.") : tr(a, why)));
            }
        });
    }
    /** Finds the computers with Seeky open, then asks for the code shown there. */
    static void connect(Activity a) {
        PlusUi.toast(a, "A procurar o computador na rede Wi-Fi (até 5 segundos)…");
        PlusUi.run(a, () -> {
            List<SyncClient.Computer> found = SyncClient.discover(2500);
            PlusUi.post(a, () -> {
                UiPanel p = new UiPanel(a, "Ligar ao computador", found.isEmpty() ? tr(a, "Nenhum encontrado. No computador abra Seeky → Telemóvel e toque em Permitir na firewall do Windows; use a mesma rede Wi-Fi, ou escreva o endereço que aparece lá.") : tr(a, "Escolha o computador"), "phone");
                for (SyncClient.Computer pc : found) p.action("phone", pc.name, pc.host, false, () -> askCode(a, pc.host, pc.port, pc.name));
                p.action("edit", "Escrever o endereço do computador", tr(a, "Aparece no computador, em Seeky → Telemóvel"), false, () -> {
                    EditText host = PlusUi.input(a, "Ex.: 192.168.1.20", "", 60);
                    new UiDialog.Builder(a).setTitle("Endereço do computador").setView(host).setPositiveButton("Seguinte", (d, w) -> { String h = host.getText().toString().trim(); if (!h.isEmpty()) askCode(a, h, SyncWire.TCP_PORT, h); }).setNegativeButton("Cancelar", null).show();
                });
                p.action("refresh", "Procurar outra vez", null, false, () -> connect(a));
                p.show();
            });
        });
    }
    static void askCode(Activity a, String host, int port, String name) {
        EditText code = PlusUi.input(a, "123 456", "", 7); code.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        new UiDialog.Builder(a).setTitle(tr(a, "Código de") + " " + name).setMessage("Escreva os 6 números que aparecem no computador, em Seeky → Telemóvel.").setView(code).setPositiveButton("Ligar", (d, w) -> {
            String value = code.getText().toString();
            PlusUi.run(a, () -> {
                try { SyncClient.Computer pc = SyncClient.pair(host, port, device(a), deviceName(), value); remember(a, pc); prefs(a).edit().putLong("last", 0).apply(); PlusUi.post(a, () -> { PlusUi.toast(a, tr(a, "Ligado a") + " " + pc.name + "."); syncNow(a); }); }
                catch (Exception e) { String m = e.getMessage(); PlusUi.post(a, () -> PlusUi.toast(a, m == null ? tr(a, "Não foi possível ligar.") : m)); }
            });
        }).setNegativeButton("Cancelar", null).show();
    }
    /** Files chosen in "Enviar ficheiros para o computador". */
    static void sendFiles(Activity a, Intent data) {
        List<Uri> uris = new ArrayList<>();
        if (data.getClipData() != null) for (int i = 0; i < data.getClipData().getItemCount(); i++) uris.add(data.getClipData().getItemAt(i).getUri());
        else if (data.getData() != null) uris.add(data.getData());
        if (uris.isEmpty()) return;
        TransferWatch watch = new TransferWatch(a, a); // 5.72: the bar, the file, "2 de 5", Cancelar
        PlusUi.run(a, () -> {
            int ok = 0, at = 0; String error = null;
            try {
                SyncClient.Computer pc = reach(a);
                for (Uri u : uris) {
                    at++; if (TransferWatch.cancel) break;
                    String name = "ficheiro"; long size = -1;
                    try (Cursor r = a.getContentResolver().query(u, new String[]{android.provider.OpenableColumns.DISPLAY_NAME, android.provider.OpenableColumns.SIZE}, null, null, null)) { if (r != null && r.moveToFirst()) { if (!r.isNull(0)) name = r.getString(0); if (!r.isNull(1)) size = r.getLong(1); } }
                    if (size < 0) { error = name + ": " + tr(a, "tamanho desconhecido."); continue; }
                    try (InputStream in = a.getContentResolver().openInputStream(u)) { if (in == null) throw new IOException(name); SyncClient.send(pc, device(a), deviceName(), name, size, in, watch, at, uris.size()); ok++; }
                    catch (IOException e) { if (TransferWatch.cancel) break; error = name + ": " + e.getMessage(); }
                }
            } catch (Exception e) { error = e.getMessage(); }
            final int sent = ok; final String problem = TransferWatch.cancel ? tr(a, "Envio cancelado.") : error;
            watch.finish(sent + " " + tr(a, sent == 1 ? "ficheiro enviado para o computador." : "ficheiros enviados para o computador.") + (problem == null ? "" : " " + problem));
            PlusUi.post(a, () -> PlusUi.toast(a, sent + " " + tr(a, sent == 1 ? "ficheiro enviado para o computador." : "ficheiros enviados para o computador.") + (problem == null ? "" : " " + problem)));
        });
    }
}
