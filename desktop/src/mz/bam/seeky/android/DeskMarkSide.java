package mz.bam.seeky.android;

import java.io.File;
import java.sql.SQLException;
import java.util.*;

/** 5.106 · As marcações deste computador para a sincronização: livros da estante e versículos coloridos na Bíblia. */
final class DeskMarkSide implements MarkSync.Side {
    final DeskStore s; final Map<String, File> shelf = new LinkedHashMap<>(); final Map<String, List<Long>> mine = new HashMap<>(); final Map<File, DeskReader.Book> read = new HashMap<>();
    DeskMarkSide(DeskStore s) throws SQLException {
        this.s = s; schema(s); Map<String, String> byName = new HashMap<>();
        for (Object[] r : s.rows("SELECT path FROM books UNION SELECT DISTINCT path FROM marks")) { File f = new File(r[0] + ""); if (!f.isFile()) continue; shelf.putIfAbsent(MarkSync.bookKey(f.getName(), f.length()), f); String n = f.getName().toLowerCase(Locale.ROOT); byName.put(n, byName.containsKey(n) && !byName.get(n).equals(f.getPath()) ? "" : f.getPath()); }
        // A book moved to another folder: its marks follow it (by name).
        for (Object[] r : s.rows("SELECT DISTINCT path FROM marks")) { File f = new File(r[0] + ""); if (f.isFile()) continue; String to = byName.get(f.getName().toLowerCase(Locale.ROOT)); if (to != null && !to.isEmpty()) s.update("UPDATE marks SET path=? WHERE path=?", to, r[0]); }
    }
    static void schema(DeskStore s) throws SQLException {
        s.update("CREATE TABLE IF NOT EXISTS sync_marks(key TEXT PRIMARY KEY,name TEXT NOT NULL,bytes INTEGER NOT NULL,type TEXT NOT NULL,part INTEGER NOT NULL,text TEXT NOT NULL,kind TEXT NOT NULL,note TEXT NOT NULL,place TEXT NOT NULL,created INTEGER NOT NULL,updated INTEGER NOT NULL,gone INTEGER NOT NULL,placed INTEGER NOT NULL)");
    }
    static long n(Object o) { return ((Number) o).longValue(); }
    @Override public List<MarkSync.Mark> rows() throws SQLException {
        List<MarkSync.Mark> out = new ArrayList<>();
        for (Object[] r : s.rows("SELECT key,name,bytes,type,part,text,kind,note,place,created,updated,gone,placed FROM sync_marks")) { MarkSync.Mark m = new MarkSync.Mark(); m.key = r[0] + ""; m.name = r[1] + ""; m.bytes = n(r[2]); m.type = r[3] + ""; m.part = (int) n(r[4]); m.text = r[5] + ""; m.kind = r[6] + ""; m.note = r[7] + ""; m.place = r[8] + ""; m.created = n(r[9]); m.updated = n(r[10]); m.gone = n(r[11]) == 1; m.placed = n(r[12]) == 1; out.add(m); }
        return out;
    }
    @Override public void row(MarkSync.Mark m) throws SQLException { s.update("INSERT OR REPLACE INTO sync_marks(key,name,bytes,type,part,text,kind,note,place,created,updated,gone,placed) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)", m.key, m.name, m.bytes, m.type, m.part, m.text, m.kind, m.note, m.place, m.created, m.updated, m.gone ? 1 : 0, m.placed ? 1 : 0); }
    @Override public Set<String> books() { Set<String> out = new HashSet<>(shelf.keySet()); out.add(MarkSync.BIBLE); return out; }
    @Override public List<MarkSync.Mark> here() throws SQLException {
        List<MarkSync.Mark> out = new ArrayList<>(); mine.clear(); Map<String, File> files = new HashMap<>();
        for (Object[] r : s.rows("SELECT id,path,chapter,place,text,color,note,created,kind FROM marks ORDER BY created,id")) {
            File f = files.computeIfAbsent(r[1] + "", File::new); if (!f.isFile()) continue; MarkSync.Mark m = new MarkSync.Mark(); String text = r[4] + "", note = r[6] + "";
            m.name = f.getName(); m.bytes = f.length(); m.type = MarkSync.type(f.getName()); m.part = (int) n(r[2]); m.place = r[3] + ""; m.text = text.length() > MarkSync.MAX_TEXT ? text.substring(0, MarkSync.MAX_TEXT) : text; m.note = note.length() > MarkSync.MAX_NOTE ? note.substring(0, MarkSync.MAX_NOTE) : note; m.created = n(r[7]); m.kind = DeskMarks.kind(r[8] + "", (int) n(r[5])); m.key = MarkSync.key(m);
            if (m.key.isEmpty()) continue; mine.computeIfAbsent(m.key, k -> new ArrayList<>()).add(n(r[0])); out.add(m);
        }
        for (Object[] r : s.rows("SELECT ref,color,created FROM verse_marks")) out.add(MarkSync.verse(r[0] + "", DeskMarks.KEYS[DeskMarks.index((int) n(r[1]))], n(r[2])));
        return out;
    }
    void verse(MarkSync.Mark m) throws SQLException { s.update("INSERT OR REPLACE INTO verse_marks(ref,color,created) VALUES(?,?,?)", m.text, DeskMarks.color(m.kind), m.created > 0 ? m.created : System.currentTimeMillis()); }
    @Override public boolean place(MarkSync.Mark m) throws SQLException {
        if (m.type.equals(MarkSync.BIBLE)) { if (!m.text.matches("[^:]{1,60}:\\d{1,3}:\\d{1,3}")) return false; verse(m); return true; }
        File f = shelf.get(m.book()); if (f == null) return false; int part = m.part; String place = m.type.equals("pdf") ? "Página " + (part + 1) : m.place, title = f.getName().replaceFirst("\\.[^.]+$", "").replace('_', ' ');
        List<Object[]> known = s.rows("SELECT title FROM books WHERE path=?", f.getPath()); if (!known.isEmpty() && !(known.get(0)[0] + "").isEmpty()) title = known.get(0)[0] + "";
        if (!m.type.equals("pdf")) try { // the chapter (or part) with these words, as this computer divides the book
            DeskReader.Book b = read.get(f); if (b == null) read.put(f, b = DeskReader.chapters(f)); int found = m.type.equals("epub") && part < b.texts.size() && MarkSync.find(b.texts.get(part), m.text) != null ? part : -1;
            for (int i = 0; found < 0 && i < b.texts.size(); i++) if (MarkSync.find(b.texts.get(i), m.text) != null) found = i;
            if (m.type.equals("epub")) { if (part < b.names.size()) place = b.names.get(part); } else { part = Math.max(0, found); place = b.names.get(part); }
        } catch (Exception unreadable) { if (!m.type.equals("epub")) return false; }
        s.update("INSERT INTO marks(path,title,chapter,place,text,color,note,created,kind) VALUES(?,?,?,?,?,?,?,?,?)", f.getPath(), title, part, place, m.text, DeskMarks.color(m.kind), m.note, m.created > 0 ? m.created : System.currentTimeMillis(), m.kind); return true;
    }
    @Override public void change(MarkSync.Mark m) throws SQLException {
        if (m.type.equals(MarkSync.BIBLE)) { verse(m); return; }
        for (Long id : mine.getOrDefault(m.key, Collections.emptyList())) s.update("UPDATE marks SET color=?,note=?,kind=? WHERE id=?", DeskMarks.color(m.kind), m.note, m.kind, id);
    }
    @Override public void remove(MarkSync.Mark m) throws SQLException {
        if (m.type.equals(MarkSync.BIBLE)) { s.update("DELETE FROM verse_marks WHERE ref=?", m.text); return; }
        for (Long id : mine.getOrDefault(m.key, Collections.emptyList())) s.update("DELETE FROM marks WHERE id=?", id);
    }
}
