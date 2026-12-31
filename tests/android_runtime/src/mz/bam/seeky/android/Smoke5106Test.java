package mz.bam.seeky.android;

import android.app.*;
import android.graphics.*;
import android.net.Uri;
import android.os.Looper;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.file.Files;
import java.util.*;
import org.json.JSONObject;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

/** 5.106: as marcações passam entre o telemóvel e o computador; tudo passa também pela Internet, cifrado. */
@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 33, application = Application.class, qualifiers = "w360dp-h800dp-xhdpi", shadows = {ReferenceDesign5150Test.LocalStorage.class})
@LooperMode(LooperMode.Mode.PAUSED)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Smoke5106Test {
    final Application app = RuntimeEnvironment.getApplication(); long clock = System.currentTimeMillis();
    @Before public void shelf() { StudyFileProvider p = new StudyFileProvider(); android.content.pm.ProviderInfo i = new android.content.pm.ProviderInfo(); i.authority = app.getPackageName() + ".study"; i.grantUriPermissions = true; p.attachInfo(app, i); org.robolectric.shadows.ShadowContentResolver.registerProviderInternal(i.authority, p); }
    /** A book on the shelf; returns its address in the reader. */
    String book(String name, String mime, String content) throws Exception {
        File f = new File(StudyFileProvider.directory(app), UUID.randomUUID() + ".bin"); Files.write(f.toPath(), content.getBytes("UTF-8"));
        try (StudyStore s = new StudyStore(app)) { long g = s.save("subjects", 0, StudyStore.values("title", "M " + name, "color", 0, "created", 1)); return StudyFileProvider.uri(app, s.save("materials", 0, StudyStore.values("subject", g, "title", name, "name", name, "mime", mime, "hash", StudyFiles.hash(f), "path", f.getPath(), "bytes", f.length(), "progress", 0, "created", 1, "updated", 1))).toString(); }
    }
    static MarkSync.Mark mark(String name, long bytes, int part, String text, String kind, String note, long at) { MarkSync.Mark m = new MarkSync.Mark(); m.name = name; m.bytes = bytes; m.type = MarkSync.type(name); m.part = part; m.text = text; m.kind = kind; m.note = note; m.created = m.updated = at; m.key = MarkSync.key(m); return m; }
    static MarkSync.Mark of(SyncState st, String words) { for (MarkSync.Mark m : st.marks) if (m.text.contains(words)) return m; return null; }
    List<Highlights.Entry> all() { return Highlights.all(app, null); }

    @Test public void theMarksTravelBothWays() throws Exception {
        String pdf = book("Romanos.pdf", "application/pdf", "conteudo do pdf"), epub = book("Livro.epub", "application/epub+zip", "conteudo do epub"), txt = book("Notas.txt", "text/plain", "Porque Deus amou\no mundo de tal maneira.\nSegunda linha.");
        Highlights.addPdf(app, pdf, "Romanos.pdf", "application/pdf", 4, 10, 30, "highlight-green", "minha nota", "justificados pela fé");
        app.getSharedPreferences(BibleReaderActivity.PREFS, 0).edit().putString("marks", new JSONObject().put("João:3:16", BibleReaderActivity.MARKS[2]).toString()).apply();
        PhoneSync phone = new PhoneSync(app); SyncState sent = SyncState.parse(phone.state(0).json().toString());
        MarkSync.Mark mine = of(sent, "justificados"); assertEquals(2, sent.marks.size()); assertEquals("minha nota", mine.note); assertEquals(4, mine.part); assertEquals("bible", of(sent, "João:3:16").type);

        // From the computer: one mark in each kind of book, a verse, and one for a book that is not here.
        SyncState pc = new SyncState(); long now = clock + 5000;
        pc.marks.add(mark("Romanos.pdf", 15, 7, "a graça e a paz", "underline-blue", "do PC", now)); pc.marks.add(mark("Livro.epub", 16, 2, "no capítulo três", "highlight-pink", "", now));
        pc.marks.add(mark("Notas.txt", "Porque Deus amou\no mundo de tal maneira.\nSegunda linha.".length(), 0, "Deus amou o mundo", "highlight", "no texto", now)); pc.marks.add(mark("Ausente.pdf", 99, 1, "ainda não chegou", "highlight", "", now)); MarkSync.Mark v = MarkSync.verse("Génesis:1:1", "blue", now); v.updated = now; pc.marks.add(v);
        SyncState.Changes ch = phone.apply(SyncState.parse(pc.json().toString())); assertEquals(5, ch.marks.size());
        Highlights.Entry p = null, w = null, t = null; for (Highlights.Entry e : all()) { if (e.note.equals("do PC")) p = e; if (e.web) w = e; if (e.uri.equals(txt)) t = e; assertFalse(e.text.contains("ainda")); }
        assertEquals(pdf, p.uri); assertEquals(7, p.part); assertEquals("underline-blue", p.kind); assertEquals(epub, w.uri); assertEquals("Deus amou o mundo", t.text); assertEquals("no texto", t.note);
        JSONObject verses = new JSONObject(app.getSharedPreferences(BibleReaderActivity.PREFS, 0).getString("marks", "{}")); assertEquals(2, verses.length()); assertTrue(verses.has("Génesis:1:1"));

        // The page opens: the words find their place, with other line breaks.
        String page = "Paulo, servo.\nGraça a todos: a graça e\na paz sejam convosco"; List<Highlights.Entry> marks = Highlights.pdf(app, pdf, 7); assertTrue(Highlights.unsettled(marks)); assertTrue(Highlights.settle(app, marks, false, page));
        Highlights.Entry set = Highlights.pdf(app, pdf, 7).get(0); assertEquals("a graça e\na paz", page.substring(set.start, set.end));
        // Nothing changed: nothing is new, and the book that is not here still waits instead of being deleted.
        sent = phone.state(0); assertEquals(7, sent.marks.size()); for (MarkSync.Mark m : sent.marks) assertFalse(m.text, m.gone); assertTrue(phone.apply(pc).marks.isEmpty());

        // The book arrives: its mark appears.
        File late = new File(app.getCacheDir(), "x"); StringBuilder bytes = new StringBuilder(); for (int i = 0; i < 99; i++) bytes.append('x'); String arrived = book("Ausente.pdf", "application/pdf", bytes.toString()); phone.state(0);
        boolean here = false; for (Highlights.Entry e : all()) here |= e.uri.equals(arrived) && e.text.equals("ainda não chegou"); assertTrue("a marca esperava pelo livro", here);

        // Changed and deleted on the computer.
        MarkSync.Mark other = mine.copy(); other.kind = "highlight-orange"; other.note = "corrigida"; other.updated = clock + 90000; MarkSync.Mark gone = of(phone.state(0), "Deus amou").copy(); gone.gone = true; gone.updated = clock + 90000;
        SyncState later = new SyncState(); later.marks.add(other); later.marks.add(gone); phone.apply(SyncState.parse(later.json().toString()));
        Highlights.Entry after = null; for (Highlights.Entry e : all()) { if (e.text.startsWith("justificados")) after = e; assertNotEquals("apagada no computador", txt, e.uri); }
        assertEquals("highlight-orange", after.kind); assertEquals("corrigida", after.note); assertEquals("o lugar mantém-se", 10, after.start);
        // Deleted here: the computer is told.
        Highlights.change(app, after, null); MarkSync.Mark told = of(phone.state(0), "justificados"); assertTrue(told == null || told.gone); boolean tomb = false; for (MarkSync.Mark m : phone.state(0).marks) tomb |= m.key.equals(mine.key) && m.gone; assertTrue(tomb);
        // A computer with an older Seeky sends no marks: nothing is lost here.
        int before = all().size(); JSONObject old = new SyncState().json(); old.remove("marks"); phone.apply(SyncState.parse(old.toString())); assertEquals(before, all().size());
    }

    static final class Mem implements OnlineBox.Memory { final Map<String, String> m = new HashMap<>(); public String get(String k, String f) { return m.containsKey(k) ? m.get(k) : f; } public void put(String k, String v) { m.put(k, v); } }
    static final class Server { final Map<String, Object[]> items = new HashMap<>(); boolean open, closed; long version; final StringBuilder seen = new StringBuilder(); }
    static final class Box extends OnlineBox {
        final Server s; Box(Server s, byte[] token, String side) throws Exception { super(new String[]{"", ""}, token, side); this.s = s; }
        @Override String call(String f, JSONObject b) throws IOException {
            s.seen.append(b); if (f.endsWith("open")) { s.open = true; s.closed = false; return ""; } if (!s.open) throw new FileNotFoundException("x"); if (s.closed) throw new Closed(); String k = b.optString("p_slot");
            if (f.endsWith("put")) { s.items.put(k, new Object[]{++s.version, b.optString("p_data")}); return "" + s.version; } if (f.endsWith("close")) { s.items.clear(); s.closed = true; return ""; }
            Object[] i = s.items.get(k); return i == null ? "{\"version\":0,\"data\":null}" : "{\"version\":" + i[0] + ",\"data\":" + ((Long) i[0] == b.optLong("p_known") ? "null" : "\"" + i[1] + "\"") + "}";
        }
    }
    @Test public void theInternetCarriesNotesAndMarksButNeverALockedNote() throws Exception {
        String pdf = book("Romanos.pdf", "application/pdf", "conteudo do pdf"); Highlights.addPdf(app, pdf, "Romanos.pdf", "application/pdf", 4, 10, 30, "highlight", "", "justificados pela fé");
        Files.write(NotepadStore.media(app, "img_viagem.png").toPath(), new byte[]{1, 2, 3});
        NotepadStore.Note n = new NotepadStore.Note(); n.title = "Em viagem"; n.body = "Texto ![f](note-img:img_viagem.png)"; NotepadStore.save(app, n);
        NotepadStore.Note secret = new NotepadStore.Note(); secret.title = "Cofre"; secret.body = "nunca sai"; secret.locked = true; NotepadStore.save(app, secret);
        Server s = new Server(); byte[] token = SyncWire.random(32); PhoneSync phone = new PhoneSync(app); Mem m = new Mem();
        OnlineBox.Result r = new Box(s, token, "phone").sync(phone, m); assertTrue(r.sent); assertFalse(r.received);
        // What the computer opens with the pairing secret.
        Box pc = new Box(s, token, "pc"); SyncState got = SyncState.parse(new JSONObject(new String(OnlineBox.unzip(SyncWire.open(pc.theirs, (byte[]) pc.get("phone", 0)[1])), "UTF-8")).getJSONObject("state").toString());
        assertEquals("só a nota aberta", 1, got.notes.size()); assertEquals("Em viagem", got.notes.get(0).title); assertEquals(1, got.marks.size()); assertArrayEquals(new byte[]{1, 2, 3}, SyncWire.open(pc.media, (byte[]) pc.get(pc.slot("img_viagem.png"), 0)[1]));
        for (String word : new String[]{"viagem", "Cofre", "nunca", "Romanos", "justificados", SyncWire.b64(token)}) assertFalse("o servidor viu «" + word + "»", s.seen.toString().contains(word));
        try { SyncWire.open(pc.mine, (byte[]) pc.get("phone", 0)[1]); fail("cada sentido tem a sua chave"); } catch (Exception expected) {}
        // The computer leaves an answer with a picture; the phone fetches both.
        SyncState back = new SyncState(); SyncState.Note a = new SyncState.Note(); a.uuid = SyncState.uuid(); a.title = "Do escritório"; a.body = "![f](note-img:img_pc.png)"; a.created = 1; a.updated = clock; back.notes.add(a); back.marks.add(mark("Romanos.pdf", 15, 2, "do outro lado", "strike", "", clock));
        pc.put(pc.slot("img_pc.png"), SyncWire.seal(pc.media, new byte[]{9})); pc.put("pc", SyncWire.seal(pc.mine, OnlineBox.zip(new JSONObject().put("at", clock).put("state", back.json()).toString().getBytes("UTF-8"))));
        r = new Box(s, token, "phone").sync(phone, m); assertTrue(r.received); assertEquals(1, r.changes.notes()); assertNotNull(Link549Test.find(app, "Do escritório")); assertArrayEquals(new byte[]{9}, Files.readAllBytes(NotepadStore.media(app, "img_pc.png").toPath())); assertEquals(2, all().size());
        new Box(s, token, "phone").sync(phone, m); r = new Box(s, token, "phone").sync(phone, m); assertFalse("sem mudanças nada se envia", r.sent || r.received);
        new Box(s, token, "phone").close(); assertTrue(s.items.isEmpty()); try { pc.get("phone", 0); fail(); } catch (OnlineBox.Closed e) { assertTrue(e.getMessage().contains("desligada")); }
    }

    @Test public void itIsOffUntilSwitchedOnAndTheServerIsOnlySeekys() throws Exception {
        assertFalse(PhoneSync.online(app)); assertNull(OnlineBox.server(PhoneSync.memory(app)));
        String key = "sb_publishable_abcdefghijklmnop"; assertNull(OnlineBox.parse("{}")); assertNull(OnlineBox.parse("{\"enabled\":true,\"url\":\"http://abcdefghijklmnopqrst.supabase.co\",\"key\":\"" + key + "\"}")); assertNull(OnlineBox.parse("{\"enabled\":true,\"url\":\"https://abcdefghijklmnopqrst.supabase.co.evil.com\",\"key\":\"" + key + "\"}")); assertNull("nunca uma chave secreta", OnlineBox.parse("{\"enabled\":true,\"url\":\"https://abcdefghijklmnopqrst.supabase.co\",\"key\":\"sb_secret_abcdefghijklmnop\"}"));
    }

    static void texts(View v, List<String> out) { if (v instanceof TextView) out.add(((TextView) v).getText().toString()); if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) texts(((ViewGroup) v).getChildAt(i), out); }
    @Test public void thePanelShowsTheSwitchOnlyWithAServer() throws Exception {
        ReferenceDesign5150Test f = new ReferenceDesign5150Test(); f.before();
        try {
            SyncClient.Computer c = new SyncClient.Computer(); c.id = "pc"; c.name = "Portátil"; c.host = "127.0.0.1"; c.port = 9; c.token = SyncWire.random(32); c.key = SyncWire.ephemeral().getPublic().getEncoded(); PhoneSync.remember(f.a, c);
            for (int round = 0; round < 2; round++) {
                PhoneSync.show(f.a); shadowOf(Looper.getMainLooper()).idle(); List<String> seen = new ArrayList<>(); View root = null; for (UiPanel p : UiPanel.open.get(f.a)) { root = p.dialog.getWindow().getDecorView(); texts(root, seen); }
                assertEquals(seen.toString(), round == 1, seen.contains("Sincronizar pela Internet"));
                if (round == 1) { root.measure(View.MeasureSpec.makeMeasureSpec(720, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1600, View.MeasureSpec.EXACTLY)); root.layout(0, 0, 720, 1600); Bitmap b = Bitmap.createBitmap(720, 1600, Bitmap.Config.ARGB_8888); Canvas k = new Canvas(b); k.drawColor(0xffeef1f6); root.draw(k); try (FileOutputStream out = new FileOutputStream(System.getProperty("seeky.screenshot") + "-5106-painel.png")) { b.compress(Bitmap.CompressFormat.PNG, 100, out); } }
                UiPanel.dismissAll(f.a); OnlineBox.Memory m = PhoneSync.memory(f.a); m.put("online_url", "https://abcdefghijklmnopqrst.supabase.co"); m.put("online_key", "sb_publishable_abcdefghijklmnop");
            }
        } finally { UiPanel.dismissAll(f.a); f.after(); }
    }
}
