package mz.bam.seeky.android;

import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.os.Looper;
import java.io.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.json.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

/** 5.108 (DADOS-01): a locked note cannot be read, edited or exported by any way other than the notebook, after the person confirms. */
@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 33, application = Application.class, qualifiers = "w360dp-h800dp-mdpi")
@LooperMode(LooperMode.Mode.PAUSED)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Security5108Test {
    static final String SECRET = "segredo-da-nota-7731";
    final Application app = RuntimeEnvironment.getApplication(); long locked, open;
    @Before public void before() {
        WorkspaceEpoch.value = 0; WorkspaceEpoch.restoring = false;
        for (String p : new String[]{"seeky", "notepad", "studies", "note_locks"}) app.getSharedPreferences(p, 0).edit().clear().commit();
        locked = NotepadStore.save(app, note("Diário", "Início " + SECRET + " fim", true)); open = NotepadStore.save(app, note("Aula", "Texto aberto", false));
    }
    @After public void after() { UiDialog.dismissAll(null); PlusUi.MAIN.removeCallbacksAndMessages(null); }
    static NotepadStore.Note note(String title, String body, boolean locked) { NotepadStore.Note n = new NotepadStore.Note(); n.title = title; n.body = body; n.tags = locked ? "etiqueta-" + SECRET : ""; n.locked = locked; return n; }
    void hidden(String where, Object value) { assertFalse(where + ": " + value, String.valueOf(value).contains(SECRET) || String.valueOf(value).contains("Diário")); }

    @Test public void theStudiesStoreNeverReturnsALockedNote() {
        try (StudyStore db = new StudyStore(app)) {
            hidden("get", db.get("notes", locked)); hidden("rows", db.rows("notes", null, null, null, 100)); hidden("page", db.page("notes", null, null, "id", 50, 0));
            assertEquals("1", db.get("notes", locked).s("locked")); assertEquals("Texto aberto", db.get("notes", open).s("body"));
            assertEquals("a pesquisa não adivinha o conteúdo", 0, db.rows("notes", "body LIKE ?" + NoteVault.exclude(app, "id"), new String[]{"%" + SECRET + "%"}, null, 10).size());
            try { db.save("notes", locked, StudyStore.values("body", "mudado")); fail("editou"); } catch (IllegalStateException expected) {}
            try { db.delete("notes", locked); fail("apagou"); } catch (IllegalStateException expected) {}
            db.save("notes", open, StudyStore.values("body", "novo"));
        }
        assertTrue(NotepadStore.load(app, locked).body.contains(SECRET)); assertEquals("novo", NotepadStore.load(app, open).body);
    }
    @Test public void listsPdfNotebookStudyCopyAndAiStayClosed() throws Exception {
        for (NotepadStore.Note n : NotepadStore.all(app)) if (n.id == locked) { assertTrue(n.locked); assertFalse(n.body.contains(SECRET)); }
        Activity host = Robolectric.buildActivity(Activity.class).setup().get();
        RevisionNotebook book = new RevisionNotebook(host, "", 0, 0, "Estudos"); List<String> titles = new ArrayList<>(); for (RevisionNotebook.Choice c : book.choices()) titles.add(c.title); hidden("caderno", titles); assertTrue(titles.contains("Aula"));
        RevisionNotebook.Choice direct = new RevisionNotebook.Choice("Nota", locked, "x", ""); direct.uri = "notes"; try { hidden("caderno directo", book.body(direct)); fail("leu a nota bloqueada"); } catch (IOException expected) {}
        ByteArrayOutputStream out = new ByteArrayOutputStream(); try (StudyStore db = new StudyStore(app)) { StudyBackup.write(app, db, out); }
        File zip = new File(app.getCacheDir(), "study.zip"); java.nio.file.Files.write(zip.toPath(), out.toByteArray());
        JSONObject root = StudySnapshot.manifest(zip); hidden("cópia de Estudos", root); assertEquals(1, root.getJSONObject("tables").getJSONArray("notes").length());
        ActivityController<StudyAssistantActivity> c = Robolectric.buildActivity(StudyAssistantActivity.class, new Intent(app, StudyAssistantActivity.class).putExtra("note", locked)); StudyAssistantActivity a = c.get(); a.setTheme(android.R.style.Theme_Material_NoActionBar); c.create().start().resume();
        for (int i = 0; i < 6; i++) { a.work.submit(() -> {}).get(20, TimeUnit.SECONDS); shadowOf(Looper.getMainLooper()).idleFor(300, TimeUnit.MILLISECONDS); }
        hidden("IA", a.fullSource + a.sourceTitle); c.pause().stop().destroy();
    }
    @Test public void cloudRecoveryKeepsTheLockedNoteOfThisPhone() throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream(); File zip = new File(app.getCacheDir(), "cloud.zip");
        try (StudyStore db = new StudyStore(app)) { StudyBackup.write(app, db, out); java.nio.file.Files.write(zip.toPath(), out.toByteArray()); StudySnapshot.restore(app, db, zip, StudyState.revision(db), "", 0, ""); }
        NotepadStore.Note kept = NotepadStore.load(app, locked); assertNotNull("a nota bloqueada não se perde", kept); assertTrue(kept.locked && kept.body.contains(SECRET)); assertEquals("Texto aberto", NotepadStore.load(app, open).body);
    }
    @Test public void lockSurvivesTheLossOfTheLooksDatabaseAndTheBin() throws Exception {
        NotepadStore.trash(app, locked); List<NotepadStore.Trashed> bin = NotepadStore.trashed(app); assertEquals(1, bin.size()); hidden("lixo", bin.get(0).body); long back = NotepadStore.restore(app, bin.get(0).id); assertTrue(NotepadStore.load(app, back).locked);
        app.deleteDatabase("seeky-notepad.db"); // missing looks: refuse, do not open
        assertTrue(NotepadStore.load(app, back).locked); try (StudyStore db = new StudyStore(app)) { hidden("sem metadados", db.get("notes", back)); }
        try (NotepadStore pad = new NotepadStore(app)) { pad.getWritableDatabase(); } java.nio.file.Files.write(app.getDatabasePath("seeky-notepad.db").toPath(), new byte[8192]);
        try (StudyStore db = new StudyStore(app)) { hidden("metadados estragados", db.get("notes", back)); }
        NotepadStore.Note n = NotepadStore.load(app, back); n.locked = false; NotepadStore.save(app, n); try (StudyStore db = new StudyStore(app)) { assertTrue(db.get("notes", back).s("body").contains(SECRET)); }
    }
    @Test public void picturesOfLockedNotesAreNotCleanedAndRemindersDoNotTell() throws Exception {
        File image = NotepadStore.media(app, "note-1.jpg"); java.nio.file.Files.write(image.toPath(), new byte[]{1}); image.setLastModified(1000);
        NotepadStore.Note n = NotepadStore.load(app, locked); n.body = "![Foto](note-img:note-1.jpg)\n[ ] tarefa " + SECRET + "\n" + n.body; NotepadStore.save(app, n);
        NotepadStore.cleanMedia(app); assertTrue("a imagem da nota bloqueada fica", image.isFile());
        TaskAlarms.set(app, locked, "tarefa " + SECRET, System.currentTimeMillis() + 60000, TaskTime.ONCE); TaskAlarms.fire(app, TaskAlarms.find(app, locked, "tarefa " + SECRET).id);
        for (Notification shown : shadowOf(app.getSystemService(NotificationManager.class)).getAllNotifications()) hidden("notificação", shown.extras.get(Notification.EXTRA_TEXT) + " " + shown.extras.get(Notification.EXTRA_TITLE) + " " + shown.extras.get(Notification.EXTRA_BIG_TEXT));
    }
    @Test public void lockingRemovesCopiesLeftInPreferences() {
        SharedPreferences p = app.getSharedPreferences("studies", 0); p.edit().putString("note_draft_note_" + open, "[\"rascunho\"]").putString("export_note", "texto").commit();
        NotepadStore.Note n = NotepadStore.load(app, open); n.locked = true; NotepadStore.save(app, n); assertFalse(p.contains("note_draft_note_" + open)); assertFalse(p.contains("export_note"));
    }
    /** ARQ-02: a damaged entry in the bin used to be skipped, and the pictures it might use were deleted for good. */
    @Test public void aDamagedBinNeverCostsAPicture() throws Exception {
        File image = NotepadStore.media(app, "note-antiga.jpg"); try (FileOutputStream out = new FileOutputStream(image)) { out.write(7); } assertTrue(image.setLastModified(System.currentTimeMillis() - 7200000L));
        ContentValues v = new ContentValues(); v.put("data", "{estragado"); v.put("deleted", 1L);
        try (NotepadStore pad = new NotepadStore(app)) { pad.getWritableDatabase().insertOrThrow("trash", null, v); }
        NotepadStore.cleanMedia(app); assertTrue("na dúvida fica", image.isFile());
        try (NotepadStore pad = new NotepadStore(app)) { pad.getWritableDatabase().delete("trash", null, null); }
        NotepadStore.cleanMedia(app); assertFalse("sem uso sai", image.isFile());
    }
}
