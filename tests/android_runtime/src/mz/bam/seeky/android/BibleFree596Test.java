package mz.bam.seeky.android;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;
import android.app.Application;
import android.content.ClipData;
import android.content.Intent;
import android.net.Uri;
import android.os.Looper;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;

/** 5.96: Bíblias livres em destaque e importação de vários ficheiros de uma vez. */
@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 33, application = Application.class, qualifiers = "w360dp-h800dp-xhdpi", shadows = {ReferenceDesign5150Test.LocalStorage.class})
@LooperMode(LooperMode.Mode.PAUSED)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class BibleFree596Test {
    ReferenceDesign5150Test f;
    @Before public void before() throws Exception { f = new ReferenceDesign5150Test(); f.before(); }
    @After public void after() throws Exception { UiPanel.dismissAll(f.a); f.after(); }

    @Test public void titlesComeFromTheFileAndCompanionsAreSkipped() {
        assertEquals("A21", BibleFree.title("A21.SQLite3"));
        assertEquals("ACF 07", BibleFree.title("/x/ACF_07.SQLite3"));
        for (String s : new String[]{"A.commentaries.SQLite3", "A.dictionary.sqlite3", "A.subheadings.SQLite3", "", null}) assertEquals("", BibleFree.title(s));
    }

    @Test public void panelOffersFreeBiblesWithTheirLicence() throws Exception {
        ToolsActivity a = Robolectric.buildActivity(ToolsActivity.class).setup().get();
        BibleCatalog.featured(a);
        shadowOf(Looper.getMainLooper()).idleFor(400, TimeUnit.MILLISECONDS);
        String labels = BooksToolsTest.labels(UiPanel.open.get(a).iterator().next().root);
        for (BibleFree.Item v : BibleFree.featured()) { assertTrue(v.title, labels.contains(v.title)); assertTrue(v.license, labels.contains(v.license)); }
        assertTrue(labels.contains("Tenho os ficheiros"));
        f.capture(UiPanel.open.get(a).iterator().next().root, "biblias-livres-596", 720, 1700);
    }

    @Test public void newInstallOffersTheBiblesOnceAndNeverOverAnotherPanel() throws Exception {
        f.a.prefs.edit().remove(WhatsNew.KEY).apply();
        UiPanel other = new UiPanel(f.a, "Outro", null, "book"); other.show();
        WhatsNew.maybeShow(f.a); settle();
        assertEquals(1, UiPanel.open.get(f.a).size());
        assertTrue(f.a.prefs.getBoolean(WhatsNew.OFFER, false));
        UiPanel.dismissAll(f.a); settle();
        f.controller.windowFocusChanged(true); settle();
        assertTrue(f.a.hasWindowFocus());
        WhatsNew.maybeShow(f.a); settle();
        assertTrue(BooksToolsTest.labels(UiPanel.open.get(f.a).iterator().next().root).contains("Escolha a sua Bíblia"));
        assertFalse(f.a.prefs.getBoolean(WhatsNew.OFFER, false));
        UiPanel.dismissAll(f.a);
        WhatsNew.maybeShow(f.a); settle();
        assertTrue(UiPanel.open.get(f.a) == null || UiPanel.open.get(f.a).isEmpty());
    }
    void settle() throws Exception { PlusUi.WORK.submit(() -> {}).get(15, TimeUnit.SECONDS); shadowOf(Looper.getMainLooper()).idleFor(900, TimeUnit.MILLISECONDS); }

    @Test public void pickerAcceptsSeveralAndQueuesOneTaskEach() throws Exception {
        ToolsActivity a = Robolectric.buildActivity(ToolsActivity.class).setup().get();
        a.pickBibles();
        Intent asked = shadowOf(a).getNextStartedActivity();
        assertTrue(asked.getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE, false));
        ClipData clip = ClipData.newRawUri("b", Uri.parse("content://x/A21.SQLite3"));
        for (String s : new String[]{"ARM67.SQLite3", "A21.SQLite3", "A21.commentaries.SQLite3"}) clip.addItem(new ClipData.Item(Uri.parse("content://x/" + s)));
        Intent data = new Intent(); data.setClipData(clip);
        a.onActivityResult(ToolsActivity.BIBLES, android.app.Activity.RESULT_OK, data);
        Set<String> titles = new TreeSet<>();
        for (int i = 0; i < 100 && titles.size() < 3; i++) {
            Thread.sleep(50); shadowOf(Looper.getMainLooper()).idle(); titles.clear();
            try (TaskStore db = new TaskStore(a); android.database.Cursor c = db.getReadableDatabase().rawQuery("SELECT title FROM jobs", null)) { while (c.moveToNext()) titles.add(c.getString(0)); }
        }
        assertEquals(new TreeSet<>(Arrays.asList("Importar Bíblia · A21", "Importar Bíblia · ARM67", "Importar comentário · A21")), titles);
    }
}
