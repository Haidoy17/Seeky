package mz.bam.seeky.android;

import java.io.File;
import java.sql.*;
import java.util.*;

/**
 * Seeky Desktop's own data (Windows: %APPDATA%\Seeky\seeky.db): Bibles and verses, notes, books
 * and reading progress, Bible study (chapters read, memory cards, game records) and settings.
 * One SQLite file, the same kind of storage as on Android.
 */
final class DeskStore implements AutoCloseable {
    static File home() {
        String appData = System.getenv("APPDATA");
        File dir = appData != null && !appData.isEmpty() ? new File(appData, "Seeky") : new File(System.getProperty("user.home"), ".seeky-desktop");
        String override = System.getProperty("seeky.home");
        if (override != null && !override.isEmpty()) dir = new File(override);
        if (!dir.isDirectory()) dir.mkdirs();
        return dir;
    }
    static File folder(String name) { File f = new File(home(), name); if (!f.isDirectory()) f.mkdirs(); return f; }

    final Connection db;
    DeskStore() throws SQLException {
        try { Class.forName("org.sqlite.JDBC"); } catch (ClassNotFoundException e) { throw new SQLException("SQLite em falta.", e); }
        db = DriverManager.getConnection("jdbc:sqlite:" + new File(home(), "seeky.db").getPath());
        try (Statement s = db.createStatement()) {
            s.execute("PRAGMA journal_mode=WAL");
            s.execute("CREATE TABLE IF NOT EXISTS bibles(id INTEGER PRIMARY KEY,title TEXT NOT NULL,source TEXT NOT NULL DEFAULT '',created INTEGER NOT NULL)");
            s.execute("CREATE TABLE IF NOT EXISTS verses(bible INTEGER NOT NULL,book TEXT NOT NULL,chapter INTEGER NOT NULL,verse INTEGER NOT NULL,text TEXT NOT NULL,PRIMARY KEY(bible,book,chapter,verse))");
            s.execute("CREATE TABLE IF NOT EXISTS notes(id INTEGER PRIMARY KEY,title TEXT NOT NULL DEFAULT '',body TEXT NOT NULL DEFAULT '',folder TEXT NOT NULL DEFAULT '',pinned INTEGER NOT NULL DEFAULT 0,book TEXT NOT NULL DEFAULT '',created INTEGER NOT NULL,updated INTEGER NOT NULL)");
            s.execute("CREATE TABLE IF NOT EXISTS books(path TEXT PRIMARY KEY,title TEXT NOT NULL,kind TEXT NOT NULL,position INTEGER NOT NULL DEFAULT 0,total INTEGER NOT NULL DEFAULT 0,opened INTEGER NOT NULL)");
            s.execute("CREATE TABLE IF NOT EXISTS readings(day TEXT NOT NULL,book TEXT NOT NULL,chapter INTEGER NOT NULL,PRIMARY KEY(book,chapter))");
            s.execute("CREATE TABLE IF NOT EXISTS cards(id INTEGER PRIMARY KEY,reference TEXT NOT NULL,text TEXT NOT NULL,interval INTEGER NOT NULL DEFAULT 0,ease INTEGER NOT NULL DEFAULT 250,due INTEGER NOT NULL)");
            s.execute("CREATE TABLE IF NOT EXISTS records(level INTEGER NOT NULL,name TEXT NOT NULL,points INTEGER NOT NULL,correct INTEGER NOT NULL,played INTEGER NOT NULL)");
            s.execute("CREATE TABLE IF NOT EXISTS settings(key TEXT PRIMARY KEY,value TEXT NOT NULL)");
            s.execute("CREATE TABLE IF NOT EXISTS marks(id INTEGER PRIMARY KEY,path TEXT NOT NULL,title TEXT NOT NULL DEFAULT '',chapter INTEGER NOT NULL,place TEXT NOT NULL DEFAULT '',text TEXT NOT NULL,color INTEGER NOT NULL,note TEXT NOT NULL DEFAULT '',created INTEGER NOT NULL)");
            s.execute("CREATE INDEX IF NOT EXISTS marks_book ON marks(path,chapter)");
            // 5.106: how the phone made the mark (underline, strike, note) and the coloured verses
            column(db, "marks", "kind", "TEXT NOT NULL DEFAULT ''");
            s.execute("CREATE TABLE IF NOT EXISTS verse_marks(ref TEXT PRIMARY KEY,color INTEGER NOT NULL,created INTEGER NOT NULL)");
            s.execute("CREATE TABLE IF NOT EXISTS titles(bible INTEGER NOT NULL,book TEXT NOT NULL,chapter INTEGER NOT NULL,verse INTEGER NOT NULL,ord INTEGER NOT NULL,text TEXT NOT NULL,PRIMARY KEY(bible,book,chapter,verse,ord))");
            s.execute("CREATE TABLE IF NOT EXISTS commentaries(id INTEGER PRIMARY KEY,title TEXT NOT NULL,source TEXT NOT NULL DEFAULT '',created INTEGER NOT NULL)");
            s.execute("CREATE TABLE IF NOT EXISTS comments(commentary INTEGER NOT NULL,book TEXT NOT NULL,chapter INTEGER NOT NULL,verse INTEGER NOT NULL,chapter_to INTEGER NOT NULL,verse_to INTEGER NOT NULL,text TEXT NOT NULL)");
            s.execute("CREATE TABLE IF NOT EXISTS dictionaries(id INTEGER PRIMARY KEY,title TEXT NOT NULL,entries INTEGER NOT NULL,created INTEGER NOT NULL)");
            s.execute("CREATE TABLE IF NOT EXISTS entries(id INTEGER PRIMARY KEY,dictionary INTEGER NOT NULL,topic TEXT NOT NULL,word TEXT NOT NULL,value TEXT NOT NULL)");
            s.execute("CREATE INDEX IF NOT EXISTS entries_word ON entries(word)");
            s.execute("CREATE INDEX IF NOT EXISTS entries_of ON entries(dictionary)");
            s.execute("CREATE INDEX IF NOT EXISTS comments_at ON comments(book,chapter)");
            s.execute("CREATE TABLE IF NOT EXISTS tracks(path TEXT PRIMARY KEY,kind TEXT NOT NULL,title TEXT NOT NULL,artist TEXT NOT NULL DEFAULT '',album TEXT NOT NULL DEFAULT '',album_artist TEXT NOT NULL DEFAULT '',genre TEXT NOT NULL DEFAULT '',year INTEGER NOT NULL DEFAULT 0,track INTEGER NOT NULL DEFAULT 0,folder TEXT NOT NULL,size INTEGER NOT NULL DEFAULT 0,modified INTEGER NOT NULL DEFAULT 0,added INTEGER NOT NULL,favorite INTEGER NOT NULL DEFAULT 0,plays INTEGER NOT NULL DEFAULT 0,last_played INTEGER NOT NULL DEFAULT 0)");
            s.execute("CREATE INDEX IF NOT EXISTS tracks_kind ON tracks(kind,title)");
            s.execute("CREATE TABLE IF NOT EXISTS plays(path TEXT NOT NULL,at INTEGER NOT NULL)");
            s.execute("CREATE INDEX IF NOT EXISTS plays_at ON plays(at)");
            s.execute("CREATE TABLE IF NOT EXISTS focus(id INTEGER PRIMARY KEY,day TEXT NOT NULL,subject TEXT NOT NULL DEFAULT '',minutes INTEGER NOT NULL,ended INTEGER NOT NULL)");
        }
        loadSettings();
    }
    /** 5.108: a column that is missing is added; one that is there is left alone. Any other failure is a real one and is not hidden. */
    static void column(Connection db, String table, String name, String type) throws SQLException {
        try (Statement s = db.createStatement()) {
            try (ResultSet r = s.executeQuery("PRAGMA table_info(" + table + ")")) { while (r.next()) if (r.getString("name").equalsIgnoreCase(name)) return; }
            s.execute("ALTER TABLE " + table + " ADD COLUMN " + name + " " + type);
        }
    }
    @Override public void close() { writer.shutdown(); try { writer.awaitTermination(10, java.util.concurrent.TimeUnit.SECONDS); } catch (InterruptedException ignored) {} try { db.close(); } catch (SQLException ignored) {} }

    // ---- settings ----
    /** 5.78: the settings live in memory too. Reading one never waits for the database (the window, the Flash button
     *  and the player asked for settings on the screen's thread, and froze while a long query held the connection);
     *  saving goes to the database on a writer of its own, in order. */
    final java.util.concurrent.ConcurrentHashMap<String, String> settings = new java.util.concurrent.ConcurrentHashMap<>();
    volatile boolean settingsLoaded;
    final java.util.concurrent.ExecutorService writer = java.util.concurrent.Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "seeky-settings"); t.setDaemon(true); return t; });
    void loadSettings() {
        if (settingsLoaded) return;
        synchronized (this) {
            if (settingsLoaded) return;
            try (Statement st = db.createStatement(); ResultSet r = st.executeQuery("SELECT key,value FROM settings")) { while (r.next()) settings.putIfAbsent(r.getString(1), r.getString(2) == null ? "" : r.getString(2)); } catch (SQLException ignored) {}
            settingsLoaded = true;
        }
    }
    String get(String key, String fallback) { loadSettings(); String v = settings.get(key); return v == null ? fallback : v; }
    void put(String key, String value) {
        loadSettings(); String v = value == null ? "" : value;
        if (v.equals(settings.put(key, v))) return; // unchanged: nothing to write
        try { writer.execute(() -> write(key, v)); } catch (java.util.concurrent.RejectedExecutionException closed) { write(key, v); }
    }
    synchronized void write(String key, String value) { try (PreparedStatement p = db.prepareStatement("INSERT OR REPLACE INTO settings(key,value) VALUES(?,?)")) { p.setString(1, key); p.setString(2, value); p.executeUpdate(); } catch (SQLException unsaved) { DeskMain.lost(unsaved); } }
    /** Waits for the settings still being saved (tests and closing). */
    void flush() { try { writer.submit(() -> {}).get(10, java.util.concurrent.TimeUnit.SECONDS); } catch (Exception ignored) {} }

    // ---- small query helpers ----
    /** 5.71: synchronized — the window and Seeky ligado (network threads) share this one connection. */
    synchronized List<Object[]> rows(String sql, Object... args) throws SQLException {
        try (PreparedStatement p = db.prepareStatement(sql)) {
            for (int i = 0; i < args.length; i++) p.setObject(i + 1, args[i]);
            try (ResultSet r = p.executeQuery()) {
                int n = r.getMetaData().getColumnCount(); List<Object[]> out = new ArrayList<>();
                while (r.next()) { Object[] row = new Object[n]; for (int i = 0; i < n; i++) row[i] = r.getObject(i + 1); out.add(row); }
                return out;
            }
        }
    }
    synchronized long update(String sql, Object... args) throws SQLException {
        try (PreparedStatement p = db.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            for (int i = 0; i < args.length; i++) p.setObject(i + 1, args[i]);
            p.executeUpdate();
            try (ResultSet k = p.getGeneratedKeys()) { return k.next() ? k.getLong(1) : 0; }
        }
    }
    long count(String sql, Object... args) throws SQLException { List<Object[]> r = rows(sql, args); return r.isEmpty() || r.get(0)[0] == null ? 0 : ((Number) r.get(0)[0]).longValue(); }

    // ---- Bibles ----
    long bible() { try { long chosen = Long.parseLong(get("bible", "0")); if (chosen > 0 && count("SELECT COUNT(*) FROM bibles WHERE id=?", chosen) > 0) return chosen; List<Object[]> r = rows("SELECT id FROM bibles ORDER BY created LIMIT 1"); return r.isEmpty() ? 0 : ((Number) r.get(0)[0]).longValue(); } catch (Exception e) { return 0; } }
    String verse(long bible, String book, int chapter, int verse) {
        try { List<Object[]> r = rows("SELECT text FROM verses WHERE bible=? AND book=? AND chapter=? AND verse=?", bible, book, chapter, verse); return r.isEmpty() ? "" : (String) r.get(0)[0]; } catch (SQLException e) { return ""; }
    }
    /** {verse, text} of a chapter. */
    List<Object[]> chapter(long bible, String book, int chapter) throws SQLException { return rows("SELECT verse,text FROM verses WHERE bible=? AND book=? AND chapter=? ORDER BY verse", bible, book, chapter); }
    /** The text of a reference ("João 3:16-18"), verse numbers in brackets when there are several. */
    String passage(long bible, BibleReferences.Reference ref) throws SQLException {
        StringBuilder out = new StringBuilder();
        for (BibleReferences.Part part : ref.parts) {
            List<Object[]> verses = chapter(bible, ref.book, part.chapter);
            for (Object[] v : verses) {
                int n = ((Number) v[0]).intValue(); boolean in = part.whole || part.verses.isEmpty();
                for (int[] range : part.verses) if (n >= range[0] && (n <= range[1] || range.length > 2 && range[2] == 1)) in = true;
                if (in) { if (out.length() > 0) out.append(' '); out.append('[').append(n).append("] ").append(v[1]); }
            }
        }
        return out.toString();
    }
}
