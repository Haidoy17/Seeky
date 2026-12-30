package mz.bam.seeky.android;

import android.content.*;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import java.io.*;
import java.util.*;
import org.json.JSONObject;

/** 5.106 · As marcações deste telemóvel para a sincronização: livros da biblioteca e versículos coloridos na Bíblia. */
final class PhoneMarks implements MarkSync.Side {
    static final String TABLE = "CREATE TABLE IF NOT EXISTS marks(key TEXT PRIMARY KEY,name TEXT NOT NULL,bytes INTEGER NOT NULL,type TEXT NOT NULL,part INTEGER NOT NULL,text TEXT NOT NULL,kind TEXT NOT NULL,note TEXT NOT NULL,place TEXT NOT NULL,created INTEGER NOT NULL,updated INTEGER NOT NULL,gone INTEGER NOT NULL,placed INTEGER NOT NULL)";
    static final class Book { String uri, name, mime; long bytes; }
    final Context c; final SQLiteDatabase db; final Map<String, Book> shelf = new LinkedHashMap<>(); final Map<String, Book> byUri = new HashMap<>(); final Map<String, List<Highlights.Entry>> mine = new HashMap<>();
    PhoneMarks(Context c, SQLiteDatabase db) {
        this.c = c; this.db = db;
        try (StudyStore s = new StudyStore(c); Cursor r = s.getReadableDatabase().rawQuery("SELECT id,name,bytes,mime FROM materials", null)) {
            while (r.moveToNext()) { Book b = new Book(); b.uri = StudyFileProvider.uri(c, r.getLong(0)).toString(); b.name = r.getString(1); b.bytes = r.getLong(2); b.mime = r.getString(3) == null ? "" : r.getString(3); byUri.put(b.uri, b); String k = MarkSync.bookKey(b.name, b.bytes); if (!shelf.containsKey(k)) shelf.put(k, b); }
        }
        if (!shelf.isEmpty()) rehome();
    }
    /** A book taken off the shelf and added again has another address: its marks follow it (by name). */
    void rehome() {
        Map<String, String> names = new HashMap<>(); for (Book b : shelf.values()) { String n = Rules.normalize(b.name).trim(); names.put(n, names.containsKey(n) ? "" : b.uri); }
        String mark = c.getPackageName() + ".study"; Map<String, String> moved = new LinkedHashMap<>();
        try (Highlights.Store s = new Highlights.Store(c); Cursor r = s.getReadableDatabase().rawQuery("SELECT uri,name FROM books", null)) {
            while (r.moveToNext()) { String uri = r.getString(0); if (byUri.containsKey(uri) || !mark.equals(Uri.parse(uri).getAuthority())) continue; String to = names.get(Rules.normalize(r.getString(1) == null ? "" : r.getString(1)).trim()); if (to != null && !to.isEmpty()) moved.put(uri, to); }
        }
        for (Map.Entry<String, String> m : moved.entrySet()) {
            try { ReaderStore.relocate(c, m.getKey(), m.getValue()); } catch (RuntimeException kept) { AppDiagnostics.record(c, "marks-rehome", kept); continue; }
            try (Highlights.Store s = new Highlights.Store(c)) { SQLiteDatabase d = s.getWritableDatabase(); ContentValues v = new ContentValues(); v.put("uri", m.getValue()); for (String t : new String[]{"pdf_marks", "web_marks"}) d.update(t, v, "uri=?", new String[]{m.getKey()}); d.updateWithOnConflict("text_times", v, "uri=?", new String[]{m.getKey()}, SQLiteDatabase.CONFLICT_IGNORE); d.updateWithOnConflict("books", v, "uri=?", new String[]{m.getKey()}, SQLiteDatabase.CONFLICT_REPLACE); }
        }
    }
    static String type(Book b) { String t = MarkSync.type(b.name); if (!t.equals("other")) return t; String k = MediaFormats.kind(b.name, b.mime); return k.equals("pdf") || k.equals("epub") || k.equals("docx") || k.equals("text") ? k : "other"; }

    @Override public List<MarkSync.Mark> rows() {
        List<MarkSync.Mark> out = new ArrayList<>();
        try (Cursor r = db.rawQuery("SELECT key,name,bytes,type,part,text,kind,note,place,created,updated,gone,placed FROM marks", null)) {
            while (r.moveToNext()) { MarkSync.Mark m = new MarkSync.Mark(); m.key = r.getString(0); m.name = r.getString(1); m.bytes = r.getLong(2); m.type = r.getString(3); m.part = r.getInt(4); m.text = r.getString(5); m.kind = r.getString(6); m.note = r.getString(7); m.place = r.getString(8); m.created = r.getLong(9); m.updated = r.getLong(10); m.gone = r.getInt(11) == 1; m.placed = r.getInt(12) == 1; out.add(m); }
        }
        return out;
    }
    @Override public void row(MarkSync.Mark m) {
        ContentValues v = new ContentValues(); v.put("key", m.key); v.put("name", m.name); v.put("bytes", m.bytes); v.put("type", m.type); v.put("part", m.part); v.put("text", m.text); v.put("kind", m.kind); v.put("note", m.note); v.put("place", m.place); v.put("created", m.created); v.put("updated", m.updated); v.put("gone", m.gone ? 1 : 0); v.put("placed", m.placed ? 1 : 0);
        db.insertWithOnConflict("marks", null, v, SQLiteDatabase.CONFLICT_REPLACE);
    }
    @Override public Set<String> books() { Set<String> out = new HashSet<>(shelf.keySet()); out.add(MarkSync.BIBLE); return out; }
    @Override public List<MarkSync.Mark> here() {
        List<MarkSync.Mark> out = new ArrayList<>(); mine.clear();
        for (Highlights.Entry e : Highlights.all(c, null)) {
            Book b = byUri.get(e.uri); if (b == null || !MarkSync.valid(e.kind)) continue; MarkSync.Mark m = new MarkSync.Mark();
            m.name = b.name; m.bytes = b.bytes; m.type = type(b); m.part = e.part; m.text = e.text.length() > MarkSync.MAX_TEXT ? e.text.substring(0, MarkSync.MAX_TEXT) : e.text; m.kind = e.kind; m.note = e.note.length() > MarkSync.MAX_NOTE ? e.note.substring(0, MarkSync.MAX_NOTE) : e.note; m.created = e.created; m.place = e.where(); m.key = MarkSync.key(m);
            if (m.key.isEmpty()) continue; List<Highlights.Entry> same = mine.get(m.key); if (same == null) mine.put(m.key, same = new ArrayList<>()); same.add(e); out.add(m);
        }
        JSONObject verses = verses(); Iterator<String> it = verses.keys();
        while (it.hasNext()) { String ref = it.next(); int colour = verses.optInt(ref, 0); if (colour != 0) out.add(MarkSync.verse(ref, MarkSync.COLOURS[index(colour)], 0)); }
        return out;
    }
    JSONObject verses() { try { return new JSONObject(c.getSharedPreferences(BibleReaderActivity.PREFS, 0).getString("marks", "{}")); } catch (Exception e) { return new JSONObject(); } }
    static final int LILAC = 0xffd1c4e9;
    static int index(int colour) { for (int i = 0; i < BibleReaderActivity.MARKS.length; i++) if (BibleReaderActivity.MARKS[i] == colour) return i; return colour == LILAC ? 5 : 0; }
    void verse(String ref, String kind) {
        JSONObject all = verses(); try { if (kind == null) all.remove(ref); else { int i = MarkSync.colour(kind); all.put(ref, i < BibleReaderActivity.MARKS.length ? BibleReaderActivity.MARKS[i] : LILAC); } } catch (Exception ignored) {}
        c.getSharedPreferences(BibleReaderActivity.PREFS, 0).edit().putString("marks", all.toString()).apply();
    }
    @Override public boolean place(MarkSync.Mark m) throws Exception {
        if (m.type.equals(MarkSync.BIBLE)) { if (!m.text.matches("[^:]{1,60}:\\d{1,3}:\\d{1,3}")) return false; verse(m.text, m.kind); return true; }
        Book b = shelf.get(m.book()); if (b == null) return false; String type = type(b); long at = m.created > 0 ? m.created : System.currentTimeMillis();
        if (type.equals("pdf") || type.equals("epub") || type.equals("docx")) { Highlights.waiting(c, !type.equals("pdf"), b.uri, b.name, b.mime, type.equals("docx") ? 0 : m.part, m.kind, m.note, m.text, at); return true; }
        if (!type.equals("text")) return false;
        // A plain text file is one page here: the words are found at once.
        String source; try (InputStream in = c.getContentResolver().openInputStream(Uri.parse(b.uri))) { if (in == null) return false; source = ContentText.extract(new ByteArrayInputStream(ContentText.read(in, ContentText.LIMIT + 1)), b.name); }
        try (ReaderStore r = new ReaderStore(c)) {
            StudyText before = r.load(b.uri, 0, source), after = before.copy(); int[] range = MarkSync.find(after.text, m.text); if (range == null || after.marks.size() >= 1000) return false;
            after.mark(range[0], range[1], m.kind, m.note); r.saveEdit(b.uri, 0, source, before, after, "Marcação do computador", null); Highlights.textMarked(c, b.uri, b.name, b.mime, 0, range[0], range[1], m.kind); return true;
        }
    }
    @Override public void change(MarkSync.Mark m) {
        if (m.type.equals(MarkSync.BIBLE)) { verse(m.text, m.kind); return; }
        List<Highlights.Entry> same = mine.get(m.key); if (same != null) for (Highlights.Entry e : same) Highlights.edit(c, e, m.kind, m.note);
    }
    @Override public void remove(MarkSync.Mark m) {
        if (m.type.equals(MarkSync.BIBLE)) { verse(m.text, null); return; }
        List<Highlights.Entry> same = mine.get(m.key); if (same != null) for (Highlights.Entry e : same) Highlights.change(c, e, null);
    }
}
