package mz.bam.seeky.android;

import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import org.json.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;

/** 5.108 (DADOS-02, SEG-04): the whole copy carries the state of the notes, and a locked note only leaves the phone encrypted. */
@RunWith(RobolectricTestRunner.class) @Config(manifest = Config.NONE, sdk = 33, application = android.app.Application.class) @LooperMode(LooperMode.Mode.PAUSED)
public class Backup5108Test {
    static final String SECRET = "segredo-da-copia-4410"; static final char[] WORD = "palavra certa 1".toCharArray();
    WorkTestSupport w; Context c; long locked, open;
    @Before public void setup() throws Exception {
        w = new WorkTestSupport(); c = w.app; for (String p : new String[]{"seeky", "notepad", "studies", "note_locks", "task_alarms", "auto_backup_vault"}) c.getSharedPreferences(p, 0).edit().clear().commit();
        Files.write(NotepadStore.media(c, "aberta.jpg").toPath(), new byte[]{1, 2, 3}); Files.write(NotepadStore.media(c, "fechada.jpg").toPath(), ("IMG" + SECRET).getBytes());
        NotepadStore.Note n = new NotepadStore.Note(); n.title = "Aula"; n.body = "Texto\n![Foto](note-img:aberta.jpg)"; n.folder = "Faculdade"; n.pinned = true; n.color = 3; n.reminder = System.currentTimeMillis() + 86400000L; open = NotepadStore.save(c, n);
        NotepadStore.Note s = new NotepadStore.Note(); s.title = "Diário"; s.body = SECRET + "\n![Foto](note-img:fechada.jpg)"; s.locked = true; locked = NotepadStore.save(c, s);
        try (Highlights.Store db = new Highlights.Store(c)) { db.getWritableDatabase().execSQL("INSERT INTO pdf_marks(uri,page,start,finish,kind,created) VALUES('content://x/1',2,3,9,'highlight',5)"); }
        try (BibleStudyStore db = new BibleStudyStore(c)) { db.getWritableDatabase().execSQL("INSERT INTO readings(day,book,chapter,at) VALUES('2026-01-02','JHN',3,7)"); }
        try (PhoneSync.Ids ids = new PhoneSync.Ids(c)) { ids.link(open, "uuid-aula"); }
    }
    @After public void close() { w.close(); BackupPassword.clear("x"); }
    File copy(char[] word) throws Exception {
        File out = new File(c.getCacheDir(), "copy-" + UUID.randomUUID()); BackupExtras.Options o = new BackupExtras.Options(false, false, word != null);
        try (FileOutputStream raw = new FileOutputStream(out)) { if (word == null) WorkspaceBackup.write(c, raw, false, () -> false, s -> {}, o); else try (OutputStream shut = BackupCrypt.output(raw, word)) { WorkspaceBackup.write(c, shut, false, () -> false, s -> {}, o); } }
        return out;
    }
    File opened(File sealed, char[] word) throws Exception { File out = new File(c.getCacheDir(), "opened-" + UUID.randomUUID() + ".zip"); try (InputStream in = new FileInputStream(sealed); OutputStream to = new FileOutputStream(out)) { BackupCrypt.open(in, to, word, 1L << 30, () -> false); } return out; }
    void wipe() throws Exception {
        for (NotepadStore.Note n : NotepadStore.all(c)) { NotepadStore.trash(c, n.id); } try (NotepadStore p = new NotepadStore(c)) { p.getWritableDatabase().delete("trash", null, null); p.getWritableDatabase().delete("meta", null, null); }
        c.getSharedPreferences("note_locks", 0).edit().clear().commit(); for (File f : NotepadStore.media(c).listFiles()) f.delete();
        try (Highlights.Store db = new Highlights.Store(c)) { db.getWritableDatabase().delete("pdf_marks", null, null); } try (BibleStudyStore db = new BibleStudyStore(c)) { db.getWritableDatabase().delete("readings", null, null); } try (PhoneSync.Ids ids = new PhoneSync.Ids(c)) { ids.getWritableDatabase().delete("ids", null, null); }
    }
    void restore(File zip, boolean openNotes) throws Exception { try (WorkspaceBackup.Staged s = WorkspaceBackup.stage(c, zip, false, () -> false, x -> {})) { if (openNotes) s.manifest.put("open_notes", true); WorkspaceBackup.restore(c, s, () -> false, x -> {}); } }
    NotepadStore.Note titled(String title) { for (NotepadStore.Note n : NotepadStore.all(c)) { NotepadStore.Note full = NotepadStore.load(c, n.id); if (full.title.equals(title)) return full; } return null; }
    static boolean has(byte[] in, String text) { return new String(in, java.nio.charset.StandardCharsets.ISO_8859_1).contains(text); }

    @Test public void theStateOfTheNotesMarksAndBibleComesBack() throws Exception {
        File zip = copy(null); wipe(); restore(zip, false);
        NotepadStore.Note n = titled("Aula"); assertNotNull(n); assertEquals("Faculdade", n.folder); assertTrue(n.pinned); assertEquals(3, n.color); assertTrue(n.reminder > 0); assertFalse(n.locked);
        assertTrue("a imagem mantém o nome", n.body.contains("note-img:aberta.jpg")); assertArrayEquals(new byte[]{1, 2, 3}, Files.readAllBytes(NotepadStore.media(c, "aberta.jpg").toPath()));
        try (Highlights.Store db = new Highlights.Store(c); Cursor r = db.getReadableDatabase().rawQuery("SELECT page,finish FROM pdf_marks", null)) { assertTrue(r.moveToFirst()); assertEquals(2, r.getInt(0)); assertEquals(9, r.getInt(1)); }
        try (BibleStudyStore db = new BibleStudyStore(c); Cursor r = db.getReadableDatabase().rawQuery("SELECT book FROM readings", null)) { assertTrue(r.moveToFirst()); assertEquals("JHN", r.getString(0)); }
        try (PhoneSync.Ids ids = new PhoneSync.Ids(c)) { assertEquals(n.id, ids.local("uuid-aula")); }
    }
    @Test public void withoutPasswordALockedNoteStaysOutAndOnThePhone() throws Exception {
        long gone; { NotepadStore.Note t = new NotepadStore.Note(); t.title = "Velha"; t.body = "lixo " + SECRET; t.locked = true; gone = NotepadStore.save(c, t); NotepadStore.trash(c, gone); }
        File zip = copy(null);
        try (ZipFile z = new ZipFile(zip)) { Enumeration<? extends ZipEntry> all = z.entries(); while (all.hasMoreElements()) { ZipEntry e = all.nextElement(); byte[] b = z.getInputStream(e).readAllBytes(); assertFalse(e.getName(), has(b, SECRET)); } }
        try (WorkspaceBackup.Staged s = WorkspaceBackup.stage(c, zip, false, () -> false, x -> {})) { WorkspaceBackup.Info i = WorkspaceBackup.inspect(c, s); assertEquals(1, i.notes); assertEquals(1, i.omitted); }
        restore(zip, false); NotepadStore.Note n = NotepadStore.load(c, locked); assertNotNull("a nota bloqueada deste telemóvel continua", n); assertTrue(n.locked); assertTrue(n.body.contains(SECRET)); assertTrue(NoteVault.locked(c, locked));
        try (NotepadStore p = new NotepadStore(c); Cursor r = p.getReadableDatabase().rawQuery("SELECT data FROM trash", null)) { assertTrue("e a que estava no lixo", r.moveToFirst() && r.getString(0).contains(SECRET)); }
    }
    @Test public void withPasswordTheLockedNoteTravelsEncryptedAndComesBackLocked() throws Exception {
        File sealed = copy(WORD); byte[] raw = Files.readAllBytes(sealed.toPath()); assertTrue(BackupCrypt.encrypted(raw)); assertFalse(has(raw, "PK\u0003\u0004")); assertFalse(has(raw, "workspace.json"));
        File zip = opened(sealed, WORD); wipe(); restore(zip, false);
        NotepadStore.Note n = titled("Diário"); assertNotNull(n); assertTrue(n.locked); assertTrue(n.body.contains(SECRET)); assertTrue(NoteVault.mirror(c).contains(n.id)); assertTrue(has(Files.readAllBytes(NotepadStore.media(c, "fechada.jpg").toPath()), SECRET));
    }
    @Test public void wrongPasswordChangeAndCutAreRefused() throws Exception {
        byte[] data = new byte[BackupCrypt.BLOCK * 2 + 77]; new Random(4).nextBytes(data); ByteArrayOutputStream raw = new ByteArrayOutputStream(); try (OutputStream o = BackupCrypt.output(raw, WORD)) { o.write(data); } byte[] good = raw.toByteArray();
        assertArrayEquals(data, plain(good, WORD)); int block = BackupCrypt.BLOCK + BackupCrypt.TAG, h = BackupCrypt.HEADER;
        refused(good, "outra palavra".toCharArray(), BackupCrypt.WRONG);
        for (int at : new int[]{8, 24, h - 1, h, h + block + 5, good.length - 1}) { byte[] bad = good.clone(); bad[at] ^= 1; refused(bad, WORD, null); }
        refused(Arrays.copyOf(good, h + block), WORD, null); refused(Arrays.copyOf(good, h + block * 2), WORD, null); refused(Arrays.copyOf(good, h), WORD, null); refused(Arrays.copyOf(good, 10), WORD, null);
        byte[] swapped = good.clone(); System.arraycopy(good, h, swapped, h + block, block); System.arraycopy(good, h + block, swapped, h, block); refused(swapped, WORD, null);
        byte[] more = Arrays.copyOf(good, good.length + 40); refused(more, WORD, null);
        for (int size : new int[]{0, 1, BackupCrypt.BLOCK}) { ByteArrayOutputStream o = new ByteArrayOutputStream(); try (OutputStream x = BackupCrypt.output(o, WORD)) { x.write(new byte[size]); } assertEquals(size, plain(o.toByteArray(), WORD).length); }
        assertFalse(BackupCrypt.problem("curta".toCharArray()).isEmpty()); assertFalse(BackupCrypt.problem("aaaaaaaaaa".toCharArray()).isEmpty());
    }
    static byte[] plain(byte[] in, char[] word) throws Exception { ByteArrayOutputStream out = new ByteArrayOutputStream(); BackupCrypt.open(new ByteArrayInputStream(in), out, word, 1 << 30, () -> false); return out.toByteArray(); }
    static void refused(byte[] in, char[] word, String why) throws Exception { try { plain(in, word); fail("abriu"); } catch (IOException e) { if (why != null) assertEquals(why, e.getMessage()); } }

    /** The same copy as an earlier version wrote it: three databases, nothing about the notes. */
    File old() throws Exception {
        File from = opened(copy(WORD), WORD), out = new File(c.getCacheDir(), "old-" + UUID.randomUUID() + ".zip");
        try (ZipFile z = new ZipFile(from); ZipOutputStream o = new ZipOutputStream(new FileOutputStream(out))) {
            JSONObject m = new JSONObject(new String(z.getInputStream(z.getEntry("workspace.json")).readAllBytes(), "UTF-8")); m.put("format", "seeky-workspace-1"); m.remove("locked"); m.remove("omitted"); m.remove("omitted_trash"); JSONArray kept = new JSONArray(), all = m.getJSONArray("entries");
            for (int i = 0; i < all.length(); i++) { JSONObject e = all.getJSONObject(i); if (e.getString("kind").equals("database") && !Arrays.asList(WorkspaceBackup.DATABASES).contains(e.getString("database")) || e.optString("folder").equals("notepad-media")) continue; kept.put(e); o.putNextEntry(new ZipEntry(e.getString("entry"))); o.write(z.getInputStream(z.getEntry(e.getString("entry"))).readAllBytes()); o.closeEntry(); }
            m.put("entries", kept); o.putNextEntry(new ZipEntry("workspace.json")); o.write(m.toString().getBytes("UTF-8")); o.closeEntry();
        }
        return out;
    }
    @Test public void anOldCopyNeverOpensALockedNoteByItself() throws Exception {
        File zip = old(); restore(zip, false);
        assertTrue("o que o telemóvel sabia mantém-se", titled("Diário").locked); assertFalse(titled("Aula").locked); assertEquals("Faculdade", titled("Aula").folder);
        try (PhoneSync.Ids ids = new PhoneSync.Ids(c)) { assertEquals(0, ids.local("uuid-aula")); }
        wipe(); try (WorkspaceBackup.Staged s = WorkspaceBackup.stage(c, zip, false, () -> false, x -> {})) { assertEquals(2, WorkspaceBackup.inspect(c, s).unknown); }
        restore(zip, false); assertTrue(titled("Diário").locked); assertTrue(titled("Aula").locked); hiddenInStudies();
        wipe(); restore(zip, true); assertFalse(titled("Diário").locked);
    }
    void hiddenInStudies() { try (StudyStore db = new StudyStore(c)) { assertFalse(db.rows("notes", null, null, null, 50).toString().contains(SECRET)); } }
    @Test public void aNewerOrTamperedCopyChangesNothing() throws Exception {
        File zip = copy(null), bad = new File(c.getCacheDir(), "bad.zip");
        try (ZipFile z = new ZipFile(zip); ZipOutputStream o = new ZipOutputStream(new FileOutputStream(bad))) { Enumeration<? extends ZipEntry> all = z.entries(); while (all.hasMoreElements()) { ZipEntry e = all.nextElement(); byte[] b = z.getInputStream(e).readAllBytes(); if (e.getName().equals("databases/seeky-notepad.db")) b[b.length / 2] ^= 1; o.putNextEntry(new ZipEntry(e.getName())); o.write(b); o.closeEntry(); } }
        try { restore(bad, false); fail(); } catch (IOException expected) {} assertTrue(NotepadStore.load(c, locked).locked); assertEquals("Faculdade", titled("Aula").folder);
    }
    @Test public void aRestoreCutAfterTheLibraryIsFinishedAtTheNextStart() throws Exception {
        File zip = copy(null); wipe(); WorkspaceBackup.Staged s = WorkspaceBackup.stage(c, zip, false, () -> false, x -> {}); Map<String, File> beside = new LinkedHashMap<>(); for (String n : BackupInventory.BESIDE) if (!n.equals(BackupInventory.NOTES)) beside.put(n, s.entries.get("databases/" + n));
        String token = UUID.randomUUID().toString(); WorkspaceBackup.preparePending(c, token, WorkspaceBackup.preferences(c), Collections.emptyMap(), Collections.emptyList(), Collections.emptyMap(), beside); try (PlusStore db = new PlusStore(c)) { db.save("workspace_state", StudyStore.values("id", 1, "token", token)); }
        WorkspaceBackup.finishPending(c); try (Highlights.Store db = new Highlights.Store(c); Cursor r = db.getReadableDatabase().rawQuery("SELECT COUNT(*) FROM pdf_marks", null)) { r.moveToFirst(); assertEquals(1, r.getInt(0)); } assertFalse(WorkspaceBackup.pending(c).exists()); s.close();
    }
    String state(String id) { try (TaskStore db = new TaskStore(c)) { return db.job(id).s("state"); } }
    void step(String id) throws Exception { try { w.run(id); } catch (InterruptedIOException paused) {} }
    @Test public void theRecoveryTaskAsksForThePasswordAndNeverKeepsIt() throws Exception {
        File sealed = copy(WORD); Uri from = w.source("sealed", "Copia.seeky", sealed); String id = w.job("restore", new JSONObject().put("uri", from.toString())); step(id); assertEquals("paused", state(id));
        try (TaskStore db = new TaskStore(c)) { assertTrue(db.payload(id).getBoolean("needs_password")); }
        BackupPassword.put(id, "errada errada".toCharArray()); step(id); try (TaskStore db = new TaskStore(c)) { assertEquals(BackupCrypt.WRONG, db.job(id).s("message")); assertFalse(db.payload(id).optBoolean("verified")); } assertNull(BackupPassword.get(id));
        BackupPassword.put(id, WORD); step(id); JSONObject data; try (TaskStore db = new TaskStore(c)) { data = db.payload(id); assertTrue(data.getBoolean("verified")); assertFalse(data.toString().contains("palavra certa")); assertNull(BackupPassword.get(id)); db.payload(id, data.put("approved", true)); }
        assertFalse("nada em claro fica à espera", new File(BackupWork.directory(c, id), "opened.zip").exists()); wipe(); step(id); assertTrue(titled("Diário").locked);
    }
    @Test public void aProtectedCopyWithoutItsPasswordIsNotWrittenInTheClear() throws Exception {
        String id = w.job("backup", new JSONObject().put("uri", "content://seeky.work.input/out").put("sealed", true)); try { w.run(id); fail(); } catch (IOException e) { assertTrue(e.getMessage(), e.getMessage().contains("palavra-passe")); } assertFalse(new File(BackupWork.directory(c, id), "library.zip").exists());
    }
    @Test public void automaticPasswordIsKeptEncrypted() throws Exception {
        javax.crypto.KeyGenerator g = javax.crypto.KeyGenerator.getInstance("AES"); g.init(256); javax.crypto.SecretKey key = g.generateKey(); BackupPassword.Keys before = BackupPassword.keys;
        try {
            BackupPassword.keys = () -> key; assertNull(BackupPassword.loadAutomatic(c)); BackupPassword.saveAutomatic(c, WORD); assertTrue(BackupPassword.automatic(c)); assertFalse(c.getSharedPreferences("auto_backup_vault", 0).getAll().toString().contains("palavra")); assertArrayEquals(WORD, BackupPassword.loadAutomatic(c));
            BackupPassword.keys = () -> g.generateKey(); try { BackupPassword.loadAutomatic(c); fail("sem a chave não se faz uma cópia em claro às escondidas"); } catch (IOException expected) {}
            BackupPassword.saveAutomatic(c, null); assertFalse(BackupPassword.automatic(c));
        } finally { BackupPassword.keys = before; }
    }
}
