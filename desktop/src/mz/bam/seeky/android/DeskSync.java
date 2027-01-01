package mz.bam.seeky.android;

import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;
import java.io.File;
import java.net.*;
import java.nio.file.Files;
import java.sql.SQLException;
import java.text.DateFormat;
import java.util.*;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Seeky ligado no computador: emparelha telemóveis com um código de 6 dígitos, junta notas, leitura,
 * estudo bíblico, marcações e música com o telemóvel, recebe ficheiros (Transferências\Seeky) e guarda os que vão
 * para o telemóvel até à próxima sincronização.
 */
final class DeskSync implements SyncServer.Host {
    final DeskMain d; final DeskStore s;
    SyncServer server; String code; long codeUntil; String lastError = "";
    final Map<String, byte[]> tokens = new HashMap<>();
    DeskSync(DeskMain d, DeskStore s) { this.d = d; this.s = s; }
    void ui(Runnable r) { if (d != null) Platform.runLater(r); }

    // ================================================================ servidor
    boolean enabled() { return "1".equals(s.get("sync_on", "0")); }
    void start() {
        if (server != null) return;
        try { SyncServer sv = new SyncServer(this, SyncWire.TCP_PORT, SyncWire.UDP_PORT); sv.start(); server = sv; s.put("sync_on", "1"); lastError = ""; if (d != null) startOnline(); }
        catch (Exception e) { lastError = "A porta " + SyncWire.TCP_PORT + " está ocupada: feche outro Seeky aberto e tente outra vez."; }
    }
    void stop() { if (net != null) net.cancel(); net = null; if (server != null) server.close(); server = null; }

    // ================================================================ 5.106 · pela Internet
    Timer net; final Object netLock = new Object();
    OnlineBox.Memory memory(String device) { return new OnlineBox.Memory() { String at(String k) { return k.startsWith("online_") ? k : "online_" + k + "_" + device; } public String get(String k, String f) { return s.get(at(k), f); } public void put(String k, String v) { s.put(at(k), v); } }; }
    boolean online(String device) { return "1".equals(s.get("online_on_" + device, "0")); }
    /** Every 3 minutes with the Seeky open (and at the start): each phone that has it switched on. */
    void startOnline() {
        if (net != null) return; net = new Timer("seeky-internet", true);
        net.schedule(new TimerTask() { public void run() { try { boolean had = OnlineBox.server(memory("")) != null; OnlineBox.refresh(memory("")); if (!had && OnlineBox.server(memory("")) != null) ui(() -> { if (d.current.equals("phone")) d.open("phone"); }); closePending(); onlineAll(); } catch (Exception e) { DeskMain.log("seeky-internet", e); } } }, 8000, 180000);
    }
    void onlineAll() { JSONArray all = devices(); for (int i = 0; i < all.length(); i++) { JSONObject o = all.optJSONObject(i); if (o != null && online(o.optString("id"))) try { onlineNow(o.optString("id"), o.optString("name")); } catch (OnlineBox.Closed off) { ui(() -> { d.status(off.getMessage()); if (d.current.equals("phone")) d.open("phone"); }); } catch (Exception e) { netError = e.getMessage(); } } }
    volatile String netError = "";
    /** Closing the Seeky: what changed since the last time still goes (at most 5 seconds, with the window already closed). */
    void lastCall(javafx.stage.Stage stage) {
        boolean any = false; JSONArray all = devices(); for (int i = 0; i < all.length(); i++) any |= all.optJSONObject(i) != null && online(all.optJSONObject(i).optString("id")); if (!any) return;
        stage.hide(); Thread t = new Thread(this::onlineAll, "seeky-internet-fim"); t.setDaemon(true); t.start(); try { t.join(5000); } catch (InterruptedException ignored) {}
    }
    OnlineBox box(String device) throws Exception { String[] server = OnlineBox.server(memory(device)); byte[] token = token(device); if (server == null || token == null) throw new java.io.IOException("A sincronização pela Internet não está disponível agora."); return new OnlineBox(server, token, "pc"); }
    OnlineBox.Result onlineNow(String device, String deviceName) throws Exception {
        synchronized (netLock) {
            OnlineBox.Result r; try { r = box(device).sync(new Net(), memory(device)); } catch (OnlineBox.Closed off) { s.put("online_on_" + device, "0"); throw off; }
            netError = ""; if (r.received && !r.changes.empty()) synced(device, deviceName, r.changes); return r;
        }
    }
    void openOnline(String device) throws Exception { s.put("online_close", ""); box(device).open(); OnlineBox.Memory m = memory(device); for (String k : new String[]{"known", "sent", "pictures", "wanted", "wanted_at", "theirs", "last"}) m.put(k, ""); s.put("online_on_" + device, "1"); }
    /** Off: what was on the server is deleted (tried again later if there is no Internet now). */
    void closeOnline(String device) {
        if (!online(device)) return; byte[] token = token(device); s.put("online_on_" + device, "0"); if (token == null) return;
        try { s.put("online_close", DeskSecret.protect(SyncWire.b64(token))); } catch (Exception ignored) {} Thread t = new Thread(this::closePending, "seeky-internet-desligar"); t.setDaemon(true); t.start();
    }
    void closePending() {
        synchronized (netLock) { String kept = s.get("online_close", ""); if (kept.isEmpty()) return; try { String[] server = OnlineBox.server(memory("")); if (server != null) new OnlineBox(server, SyncWire.unb64(DeskSecret.reveal(kept)), "pc").close(); if (kept.equals(s.get("online_close", ""))) s.put("online_close", ""); } catch (Exception offline) { DeskMain.log("seeky-internet: desligar", offline); } }
    }
    final class Net implements OnlineBox.Local {
        public SyncState state(long since) throws Exception { return DeskSync.this.state("", since); }
        public SyncState.Changes apply(SyncState phone) throws Exception { return merge(s, phone); }
        public byte[] picture(String name) { File f = new File(DeskNotes.media(), name); try { return f.isFile() && f.length() < (16 << 20) ? Files.readAllBytes(f.toPath()) : null; } catch (Exception e) { return null; } }
        public void picture(String name, byte[] data) throws Exception { File f = new File(DeskNotes.media(), name); if (!f.isFile()) Files.write(f.toPath(), data); }
    }
    /** The switch of one phone, on the "Telemóvel" page. */
    Node onlineRow(String device, String deviceName) {
        boolean on = online(device); long at = OnlineBox.number(memory(device).get("last", "")), theirs = OnlineBox.number(memory(device).get("theirs", "")); DateFormat f = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT);
        String state = !on ? "Desligado · para quando não estão na mesma rede" : (at == 0 ? "Ligado" : "Ligado · última vez " + f.format(new Date(at))) + (theirs == 0 ? " · à espera do telemóvel (ligue lá a mesma opção)" : "") + (netError.isEmpty() ? "" : " · " + netError);
        HBox row = DeskUi.row(DeskUi.icon("export", 18), new VBox(2, DeskUi.text("Sincronizar pela Internet"), DeskUi.muted(state)), DeskUi.grow());
        if (on) row.getChildren().add(DeskUi.button("Sincronizar agora", false, () -> d.run("A sincronizar pela Internet…", () -> onlineNow(device, deviceName), r -> { d.status(r.theirs == 0 ? "Enviado. O telemóvel ainda não ligou a opção." : "Sincronizado pela Internet."); if (d.current.equals("phone")) d.open("phone"); })));
        row.getChildren().add(DeskUi.button(on ? "Desligar" : "Ligar", !on, () -> {
            if (on) { if (DeskUi.confirm("Desligar a sincronização pela Internet?", "O que está no servidor é apagado. Os dados ficam no telemóvel e no computador, que continuam a sincronizar na mesma rede Wi-Fi.")) { closeOnline(device); d.open("phone"); } return; }
            if (!DeskUi.confirm("Sincronizar pela Internet", "Notas, marcações, estudos e leitura passam entre o telemóvel e o computador mesmo em redes diferentes e sem estarem ligados ao mesmo tempo.\n\nSem conta nem palavra-passe. Tudo é cifrado neste computador antes de sair, e o servidor não consegue ler o conteúdo: vê só o tamanho, a hora e o endereço de Internet.\n\nOs livros, a música e os ficheiros continuam só pela rede Wi-Fi.\n\nLigue a mesma opção no telemóvel, em Seeky no computador.")) return;
            d.run("A ligar…", () -> { openOnline(device); return onlineNow(device, deviceName); }, r -> { d.status(r.theirs == 0 ? "Ligado. Ligue também no telemóvel, em Seeky no computador." : "Ligado e sincronizado."); d.open("phone"); });
        }));
        return row;
    }
    java.security.KeyPair identity;
    /** 5.55: this computer's own key pair; the private half is kept protected by Windows (DPAPI). */
    @Override public synchronized java.security.KeyPair identity() throws Exception {
        if (identity != null) return identity;
        String pub = s.get("sync_key_pub", ""), priv = s.get("sync_key_priv", "");
        if (!pub.isEmpty() && !priv.isEmpty()) try { identity = new java.security.KeyPair(SyncWire.publicKey(SyncWire.unb64(pub)), SyncWire.privateKey(SyncWire.unb64(DeskSecret.reveal(priv)))); return identity; } catch (Exception ignored) {}
        java.security.KeyPair k = SyncWire.ephemeral();
        s.put("sync_key_priv", DeskSecret.protect(SyncWire.b64(k.getPrivate().getEncoded()))); s.put("sync_key_pub", SyncWire.b64(k.getPublic().getEncoded()));
        identity = k; return k;
    }
    @Override public String id() { String id = s.get("sync_id", ""); if (id.isEmpty()) { id = SyncState.uuid(); s.put("sync_id", id); } return id; }
    @Override public String name() { String n = System.getenv("COMPUTERNAME"); if (n == null || n.isEmpty()) try { n = InetAddress.getLocalHost().getHostName(); } catch (Exception e) { n = "Computador"; } return n; }
    /** A new 6-digit code, valid for 5 minutes (shown big on the "Telemóvel" page, which changes it by itself). */
    static final int CODE_MINUTES = 5;
    synchronized String newCode() { String c = anotherCode(); if (server != null) synchronized (server) { server.failures = 0; } return c; }
    /** After a wrong try; five of them stop the pairing until the person asks for a new code. */
    private synchronized String anotherCode() { code = String.format(Locale.ROOT, "%06d", SyncWire.RANDOM.nextInt(1000000)); codeUntil = System.currentTimeMillis() + CODE_MINUTES * 60000L; return code; }
    @Override public synchronized String code() { return code != null && System.currentTimeMillis() < codeUntil ? code : null; }
    @Override public synchronized void codeUsed() { code = null; ui(() -> { if (d.current.equals("phone")) d.open("phone"); }); }
    @Override public void codeFailed() { anotherCode(); ui(() -> { d.status("Um telemóvel tentou um código errado. O código mudou."); if (d.current.equals("phone")) d.open("phone"); }); }

    JSONArray devices() { try { return new JSONArray(s.get("sync_devices", "[]")); } catch (Exception e) { return new JSONArray(); } }
    @Override public synchronized byte[] token(String device) {
        byte[] t = tokens.get(device); if (t != null) return t;
        JSONArray all = devices();
        for (int i = 0; i < all.length(); i++) { JSONObject o = all.optJSONObject(i); if (o != null && device.equals(o.optString("id"))) try { t = SyncWire.unb64(DeskSecret.reveal(o.optString("token"))); tokens.put(device, t); return t; } catch (Exception e) { return null; } }
        return null;
    }
    @Override public synchronized void paired(String device, String deviceName, byte[] token) {
        JSONArray all = devices(), out = new JSONArray();
        for (int i = 0; i < all.length(); i++) { JSONObject o = all.optJSONObject(i); if (o != null && !device.equals(o.optString("id"))) out.put(o); }
        try { out.put(new JSONObject().put("id", device).put("name", deviceName).put("token", DeskSecret.protect(SyncWire.b64(token))).put("paired", System.currentTimeMillis()).put("last", 0)); } catch (Exception e) { throw new RuntimeException(e); }
        s.put("sync_devices", out.toString()); tokens.put(device, token);
        ui(() -> d.status(deviceName + " ficou ligado a este computador."));
    }
    void forget(String device) { closeOnline(device); JSONArray all = devices(), out = new JSONArray(); for (int i = 0; i < all.length(); i++) { JSONObject o = all.optJSONObject(i); if (o != null && !device.equals(o.optString("id"))) out.put(o); } s.put("sync_devices", out.toString()); synchronized (this) { tokens.remove(device); } }
    long lastSync(String device) { JSONArray all = devices(); for (int i = 0; i < all.length(); i++) { JSONObject o = all.optJSONObject(i); if (o != null && device.equals(o.optString("id"))) return o.optLong("last"); } return 0; }
    @Override public void synced(String device, String deviceName, SyncState.Changes ch) {
        JSONArray all = devices();
        for (int i = 0; i < all.length(); i++) { JSONObject o = all.optJSONObject(i); if (o != null && device.equals(o.optString("id"))) try { o.put("last", System.currentTimeMillis()).put("name", deviceName); } catch (Exception ignored) {} }
        s.put("sync_devices", all.toString());
        ui(() -> { d.status(deviceName + " sincronizado" + (ch.empty() ? "." : ": " + ch.notes() + (ch.notes() == 1 ? " nota" : " notas") + " e " + (ch.progress.size() + ch.readings.size() + ch.cards.size() + ch.records.size() + ch.plays.size() + ch.favorites.size() + ch.marks.size()) + " outras mudanças.")); if (!ch.empty() && !d.current.equals("notes")) d.open(d.current); });
    }

    // ================================================================ estado deste computador
    static void schema(DeskStore s) {
        try (java.sql.Statement st = s.db.createStatement()) {
            st.execute("CREATE TABLE IF NOT EXISTS sync_ids(kind TEXT NOT NULL,local INTEGER NOT NULL,uuid TEXT NOT NULL,PRIMARY KEY(kind,local),UNIQUE(kind,uuid))");
            st.execute("CREATE TABLE IF NOT EXISTS sync_deleted(kind TEXT NOT NULL,uuid TEXT NOT NULL,at INTEGER NOT NULL,PRIMARY KEY(kind,uuid))");
            st.execute("CREATE TABLE IF NOT EXISTS sync_outbox(id TEXT PRIMARY KEY,path TEXT NOT NULL,name TEXT NOT NULL,size INTEGER NOT NULL,added INTEGER NOT NULL)");
            for (String c : new String[]{"color", "spacing"}) DeskStore.column(s.db, "notes", c, "INTEGER NOT NULL DEFAULT 0");
        } catch (SQLException e) { DeskMain.log("dados-ligado", e); }
        DeskStudies.schema(s);
    }
    /** Remembers a deleted note so the phone deletes it too. */
    static void deleted(DeskStore s, long note) {
        try { List<Object[]> r = s.rows("SELECT uuid FROM sync_ids WHERE kind='note' AND local=?", note); if (!r.isEmpty()) { s.update("INSERT OR REPLACE INTO sync_deleted(kind,uuid,at) VALUES('note',?,?)", r.get(0)[0], System.currentTimeMillis()); s.update("DELETE FROM sync_ids WHERE kind='note' AND local=?", note); } } catch (SQLException unsaved) { DeskMain.lost(unsaved); }
    }
    static String uuidOf(DeskStore s, long note) throws SQLException {
        List<Object[]> r = s.rows("SELECT uuid FROM sync_ids WHERE kind='note' AND local=?", note); if (!r.isEmpty()) return r.get(0)[0] + "";
        String u = SyncState.uuid(); s.update("INSERT INTO sync_ids(kind,local,uuid) VALUES('note',?,?)", note, u); return u;
    }
    static long localOf(DeskStore s, String uuid) throws SQLException { List<Object[]> r = s.rows("SELECT local FROM sync_ids WHERE kind='note' AND uuid=?", uuid); return r.isEmpty() ? 0 : ((Number) r.get(0)[0]).longValue(); }

    static SyncState export(DeskStore s, long since) throws SQLException {
        schema(s); SyncState st = new SyncState();
        for (Object[] r : s.rows("SELECT id,title,body,folder,pinned,book,created,updated,color,spacing FROM notes")) {
            SyncState.Note n = new SyncState.Note(); n.uuid = uuidOf(s, ((Number) r[0]).longValue()); n.title = r[1] + ""; n.body = r[2] + ""; n.folder = r[3] + ""; n.pinned = ((Number) r[4]).intValue() == 1; n.source = r[5] + "";
            n.created = ((Number) r[6]).longValue(); n.updated = ((Number) r[7]).longValue(); n.color = ((Number) r[8]).intValue(); n.spacing = ((Number) r[9]).intValue(); st.notes.add(n);
        }
        for (Object[] r : s.rows("SELECT uuid,at FROM sync_deleted WHERE kind='note'")) st.deleted.put(r[0] + "", ((Number) r[1]).longValue());
        SyncState.attach(st, since, name -> { File f = new File(DeskNotes.media(), name); try { return f.isFile() && f.length() < (16 << 20) ? Files.readAllBytes(f.toPath()) : null; } catch (Exception e) { return null; } });
        for (Object[] r : s.rows("SELECT path,kind,position,total,opened FROM books WHERE opened>0")) {
            File f = new File(r[0] + ""); if (!f.isFile()) continue;
            SyncState.Progress p = new SyncState.Progress(); p.name = f.getName(); p.bytes = f.length(); p.kind = r[1] + ""; p.position = ((Number) r[2]).intValue(); p.total = ((Number) r[3]).intValue(); p.at = ((Number) r[4]).longValue(); st.progress.add(p);
        }
        for (Object[] r : s.rows("SELECT day,book,chapter FROM readings")) st.readings.add(SyncState.reading(r[0] + "", r[1] + "", ((Number) r[2]).intValue()));
        for (Object[] r : s.rows("SELECT reference,text,interval,ease,due FROM cards")) { SyncState.Card c = new SyncState.Card(); c.reference = r[0] + ""; c.text = r[1] + ""; c.interval = ((Number) r[2]).intValue(); c.ease = ((Number) r[3]).intValue(); c.due = ((Number) r[4]).longValue(); st.cards.add(c); }
        for (Object[] r : s.rows("SELECT name,level,points,correct,played FROM records")) { SyncState.Record x = new SyncState.Record(); x.name = r[0] + ""; x.level = ((Number) r[1]).intValue(); x.points = ((Number) r[2]).intValue(); x.correct = ((Number) r[3]).intValue(); x.at = ((Number) r[4]).longValue(); st.records.add(x); }
        for (Object[] r : s.rows("SELECT t.artist,t.title,p.at FROM plays p JOIN tracks t ON t.path=p.path WHERE t.kind='audio' AND p.at>?", Math.max(0, since - 86400000L))) { SyncState.Play p = new SyncState.Play(); p.song = SyncState.song(r[0] + "", r[1] + ""); p.at = ((Number) r[2]).longValue(); st.plays.add(p); }
        for (Object[] r : s.rows("SELECT artist,title FROM tracks WHERE kind='audio' AND favorite=1")) st.favorites.add(SyncState.song(r[0] + "", r[1] + ""));
        Map<Long, String> names = new HashMap<>(), courseNames = new HashMap<>();
        for (Object[] r : s.rows("SELECT id,title,description,created,updated FROM st_courses")) { SyncState.Course x = new SyncState.Course(); x.title = r[1] + ""; x.description = r[2] + ""; x.created = ((Number) r[3]).longValue(); x.updated = ((Number) r[4]).longValue(); st.courses.add(x); courseNames.put(((Number) r[0]).longValue(), x.title); }
        for (Object[] r : s.rows("SELECT id,title,color,created,updated,course_id,kind FROM st_subjects")) { SyncState.Subject x = new SyncState.Subject(); x.title = r[1] + ""; x.color = ((Number) r[2]).intValue(); x.created = ((Number) r[3]).longValue(); x.updated = ((Number) r[4]).longValue(); x.course = courseNames.getOrDefault(((Number) r[5]).longValue(), ""); x.kind = SyncState.kind(r[6] + ""); st.subjects.add(x); names.put(((Number) r[0]).longValue(), x.title); }
        for (Object[] r : s.rows("SELECT subject,front,back,due,interval,reps,lapses,updated FROM st_cards")) { SyncState.StudyCard x = new SyncState.StudyCard(); x.subject = names.getOrDefault(((Number) r[0]).longValue(), ""); x.front = r[1] + ""; x.back = r[2] + ""; x.due = ((Number) r[3]).longValue(); x.interval = ((Number) r[4]).intValue(); x.reps = ((Number) r[5]).intValue(); x.lapses = ((Number) r[6]).intValue(); x.updated = ((Number) r[7]).longValue(); st.studyCards.add(x); }
        for (Object[] r : s.rows("SELECT subject,prompt,answer,choices,correct,explanation,updated FROM st_questions")) { SyncState.Question x = new SyncState.Question(); x.subject = names.getOrDefault(((Number) r[0]).longValue(), ""); x.prompt = r[1] + ""; x.answer = r[2] + ""; x.choices = r[3] + ""; x.correct = ((Number) r[4]).intValue(); x.explanation = r[5] + ""; x.updated = ((Number) r[6]).longValue(); st.questions.add(x); }
        for (Object[] r : s.rows("SELECT subject,title,due,estimate,priority,done,updated FROM st_tasks")) { SyncState.Task x = new SyncState.Task(); x.subject = names.getOrDefault(((Number) r[0]).longValue(), ""); x.title = r[1] + ""; x.due = ((Number) r[2]).longValue(); x.estimate = ((Number) r[3]).intValue(); x.priority = ((Number) r[4]).intValue(); x.done = ((Number) r[5]).intValue() == 1; x.updated = ((Number) r[6]).longValue(); st.tasks.add(x); }
        for (Object[] r : s.rows("SELECT key,at FROM sync_gone")) st.gone.put(r[0] + "", ((Number) r[1]).longValue());
        long now = System.currentTimeMillis(); // 5.106
        try { st.marks.addAll(MarkSync.export(MarkSync.scan(new DeskMarkSide(s), now), now)); } catch (SQLException e) { throw e; } catch (Exception e) { throw new SQLException(e); }
        return st;
    }
    /** Brings the phone's changes into this computer, in one transaction. */
    static SyncState.Changes merge(DeskStore s, SyncState phone) throws Exception {
        synchronized (s) {
            SyncState mine = export(s, Long.MAX_VALUE); SyncState.Changes ch = SyncState.merge(mine, phone);
            boolean auto = s.db.getAutoCommit(); s.db.setAutoCommit(false);
            try {
                for (Map.Entry<String, String> e : ch.relink.entrySet()) s.update("UPDATE sync_ids SET uuid=? WHERE kind='note' AND uuid=?", e.getValue(), e.getKey());
                for (Map.Entry<String, byte[]> m : phone.media.entrySet()) { File f = new File(DeskNotes.media(), m.getKey()); if (!f.isFile()) Files.write(f.toPath(), m.getValue()); }
                for (SyncState.Note n : ch.upsert) {
                    long local = localOf(s, n.uuid);
                    if (local > 0 && s.count("SELECT COUNT(*) FROM notes WHERE id=?", local) > 0) s.update("UPDATE notes SET title=?,body=?,folder=?,pinned=?,book=?,created=?,updated=?,color=?,spacing=? WHERE id=?", n.title, n.body, n.folder, n.pinned ? 1 : 0, n.source, n.created, n.updated, n.color, n.spacing, local);
                    else { long id = s.update("INSERT INTO notes(title,body,folder,pinned,book,created,updated,color,spacing) VALUES(?,?,?,?,?,?,?,?,?)", n.title, n.body, n.folder, n.pinned ? 1 : 0, n.source, n.created, n.updated, n.color, n.spacing); s.update("INSERT OR REPLACE INTO sync_ids(kind,local,uuid) VALUES('note',?,?)", id, n.uuid); }
                }
                for (String u : ch.delete) { long local = localOf(s, u); if (local > 0) s.update("DELETE FROM notes WHERE id=?", local); s.update("DELETE FROM sync_ids WHERE kind='note' AND uuid=?", u); }
                for (Map.Entry<String, Long> t : ch.tombs.entrySet()) s.update("INSERT OR REPLACE INTO sync_deleted(kind,uuid,at) VALUES('note',?,?)", t.getKey(), t.getValue());
                if (!ch.progress.isEmpty()) for (Object[] r : s.rows("SELECT path FROM books")) {
                    File f = new File(r[0] + ""); if (!f.isFile()) continue; String key = SyncState.Progress.key(f.getName(), f.length());
                    for (SyncState.Progress p : ch.progress) if (p.key().equals(key)) s.update("UPDATE books SET position=?,total=?,opened=? WHERE path=?", p.position, p.total, p.at, r[0]);
                }
                for (String[] r : ch.readings) s.update("INSERT OR IGNORE INTO readings(day,book,chapter) VALUES(?,?,?)", r[0], r[1], Integer.parseInt(r[2]));
                for (SyncState.Card c : ch.cards) { if (s.count("SELECT COUNT(*) FROM cards WHERE reference=?", c.reference) > 0) s.update("UPDATE cards SET text=?,interval=?,ease=?,due=? WHERE reference=?", c.text, c.interval, c.ease, c.due, c.reference); else s.update("INSERT INTO cards(reference,text,interval,ease,due) VALUES(?,?,?,?,?)", c.reference, c.text, c.interval, c.ease, c.due); }
                for (SyncState.Record r : ch.records) s.update("INSERT INTO records(level,name,points,correct,played) VALUES(?,?,?,?,?)", r.level, r.name, r.points, r.correct, r.at);
                if (!ch.plays.isEmpty() || !ch.favorites.isEmpty()) {
                    Map<String, String> paths = new HashMap<>(); for (Object[] r : s.rows("SELECT path,artist,title FROM tracks WHERE kind='audio'")) paths.putIfAbsent(SyncState.song(r[1] + "", r[2] + ""), r[0] + "");
                    for (SyncState.Play p : ch.plays) { String path = paths.get(p.song); if (path == null || s.count("SELECT COUNT(*) FROM plays WHERE path=? AND at=?", path, p.at) > 0) continue; s.update("INSERT INTO plays(path,at) VALUES(?,?)", path, p.at); s.update("UPDATE tracks SET plays=plays+1,last_played=MAX(last_played,?) WHERE path=?", p.at, path); }
                    for (String f : ch.favorites) { String path = paths.get(f); if (path != null) s.update("UPDATE tracks SET favorite=1 WHERE path=?", path); }
                }
                applyStudy(s, ch);
                if (!ch.marks.isEmpty()) { DeskMarkSide side = new DeskMarkSide(s); side.here(); MarkSync.apply(side, ch.marks); }
                s.db.commit(); return ch;
            } catch (Exception e) { s.db.rollback(); throw e; }
            finally { s.db.setAutoCommit(auto); }
        }
    }
    /** Estudos from the phone: subjects by name, then cards, questions and tasks (newest wins), then deletions. */
    static void applyStudy(DeskStore s, SyncState.Changes ch) throws SQLException {
        if (ch.study() == 0 && ch.goneTombs.isEmpty()) return;
        Map<String, Long> courses = new HashMap<>(); for (Object[] r : s.rows("SELECT id,title FROM st_courses")) courses.put(SyncState.norm(r[1] + ""), ((Number) r[0]).longValue());
        for (SyncState.Course x : ch.courses) { Long id = courses.get(SyncState.norm(x.title)); if (id != null) s.update("UPDATE st_courses SET title=?,description=?,updated=? WHERE id=?", x.title, x.description, x.updated, id); else courses.put(SyncState.norm(x.title), s.update("INSERT INTO st_courses(title,description,created,updated) VALUES(?,?,?,?)", x.title, x.description, x.created, x.updated)); }
        java.util.function.Function<String, Long> courseId = t -> { if (t == null || t.trim().isEmpty()) return 0L; Long id = courses.get(SyncState.norm(t)); if (id != null) return id; try { long n = s.update("INSERT INTO st_courses(title,description,created,updated) VALUES(?,?,?,?)", t, "", System.currentTimeMillis(), 0L); courses.put(SyncState.norm(t), n); return n; } catch (SQLException e) { return 0L; } };
        Map<String, Long> subjects = new HashMap<>(); for (Object[] r : s.rows("SELECT id,title FROM st_subjects")) subjects.put(SyncState.norm(r[1] + ""), ((Number) r[0]).longValue());
        for (SyncState.Subject x : ch.subjects) { Long id = subjects.get(SyncState.norm(x.title)); long cid = courseId.apply(x.course); if (id != null) s.update("UPDATE st_subjects SET title=?,color=?,updated=?,course_id=?,kind=? WHERE id=?", x.title, x.color, x.updated, cid, SyncState.kind(x.kind), id); else subjects.put(SyncState.norm(x.title), s.update("INSERT INTO st_subjects(title,color,created,updated,course_id,kind) VALUES(?,?,?,?,?,?)", x.title, x.color, x.created, x.updated, cid, SyncState.kind(x.kind))); }
        java.util.function.Function<String, Long> subjectId = t -> { if (t == null || t.trim().isEmpty()) return 0L; Long id = subjects.get(SyncState.norm(t)); if (id != null) return id; try { long n = s.update("INSERT INTO st_subjects(title,color,created,updated) VALUES(?,?,?,?)", t, DeskStudies.COLORS[subjects.size() % DeskStudies.COLORS.length], System.currentTimeMillis(), 0L); subjects.put(SyncState.norm(t), n); return n; } catch (SQLException e) { return 0L; } };
        Map<Long, String> names = new HashMap<>(); for (Map.Entry<String, Long> e : subjects.entrySet()) names.put(e.getValue(), e.getKey());
        Map<String, Long> cards = new HashMap<>(), questions = new HashMap<>(), tasks = new HashMap<>();
        for (Object[] r : s.rows("SELECT st_cards.id,COALESCE(st_subjects.title,''),front FROM st_cards LEFT JOIN st_subjects ON st_subjects.id=st_cards.subject")) cards.put("card:" + SyncState.studyKey(r[1] + "", r[2] + ""), ((Number) r[0]).longValue());
        for (Object[] r : s.rows("SELECT st_questions.id,COALESCE(st_subjects.title,''),prompt FROM st_questions LEFT JOIN st_subjects ON st_subjects.id=st_questions.subject")) questions.put("question:" + SyncState.studyKey(r[1] + "", r[2] + ""), ((Number) r[0]).longValue());
        for (Object[] r : s.rows("SELECT st_tasks.id,COALESCE(st_subjects.title,''),st_tasks.title,due FROM st_tasks LEFT JOIN st_subjects ON st_subjects.id=st_tasks.subject")) tasks.put("task:" + SyncState.taskKey(r[1] + "", r[2] + "", ((Number) r[3]).longValue()), ((Number) r[0]).longValue());
        for (SyncState.StudyCard x : ch.studyCards) { Long id = cards.get(x.key()); if (id != null) s.update("UPDATE st_cards SET back=?,due=?,interval=?,reps=?,lapses=?,updated=? WHERE id=?", x.back, x.due, x.interval, x.reps, x.lapses, x.updated, id); else s.update("INSERT INTO st_cards(subject,front,back,due,interval,reps,lapses,updated) VALUES(?,?,?,?,?,?,?,?)", subjectId.apply(x.subject), x.front, x.back, x.due, x.interval, x.reps, x.lapses, x.updated); }
        for (SyncState.Question x : ch.questions) { Long id = questions.get(x.key()); if (id != null) s.update("UPDATE st_questions SET answer=?,choices=?,correct=?,explanation=?,updated=? WHERE id=?", x.answer, x.choices, x.correct, x.explanation, x.updated, id); else s.update("INSERT INTO st_questions(subject,prompt,answer,choices,correct,explanation,updated) VALUES(?,?,?,?,?,?,?)", subjectId.apply(x.subject), x.prompt, x.answer, x.choices, x.correct, x.explanation, x.updated); }
        for (SyncState.Task x : ch.tasks) { Long id = tasks.get(x.key()); if (id != null) s.update("UPDATE st_tasks SET estimate=?,priority=?,done=?,updated=? WHERE id=?", x.estimate, x.priority, x.done ? 1 : 0, x.updated, id); else s.update("INSERT INTO st_tasks(subject,title,due,estimate,priority,done,updated) VALUES(?,?,?,?,?,?,?)", subjectId.apply(x.subject), x.title, x.due, x.estimate, x.priority, x.done ? 1 : 0, x.updated); }
        for (String k : ch.remove) {
            Long id = k.startsWith("card:") ? cards.get(k) : k.startsWith("question:") ? questions.get(k) : k.startsWith("task:") ? tasks.get(k) : null;
            if (id != null) s.update("DELETE FROM " + (k.startsWith("card:") ? "st_cards" : k.startsWith("question:") ? "st_questions" : "st_tasks") + " WHERE id=?", id);
            if (k.startsWith("course:")) { Long cid = courses.get(k.substring(7)); if (cid != null) { s.update("UPDATE st_subjects SET course_id=0 WHERE course_id=?", cid); s.update("DELETE FROM st_courses WHERE id=?", cid); } }
            if (k.startsWith("subject:")) { Long sid = subjects.get(k.substring(8)); if (sid != null) { for (String t : new String[]{"st_cards", "st_questions", "st_tasks", "st_quiz"}) s.update("UPDATE " + t + " SET subject=0 WHERE subject=?", sid); s.update("UPDATE notes SET subject=0 WHERE subject=?", sid); s.update("DELETE FROM st_materials WHERE subject=?", sid); s.update("DELETE FROM st_subjects WHERE id=?", sid); } }
        }
        for (Map.Entry<String, Long> t : ch.goneTombs.entrySet()) s.update("INSERT OR REPLACE INTO sync_gone(key,at) VALUES(?,?)", t.getKey(), t.getValue());
    }
    @Override public SyncState.Changes apply(String device, SyncState phone) throws Exception { return merge(s, phone); }
    @Override public SyncState state(String device, long since) throws Exception { synchronized (s) { SyncState st = export(s, since); st.device = id(); st.name = name(); return st; } }

    // ================================================================ ficheiros
    static File inbox() { File home = new File(System.getProperty("user.home")); File dl = new File(home, "Downloads"); if (!dl.isDirectory()) dl = new File(home, "Transferências"); if (!dl.isDirectory()) dl = home; File f = new File(dl, "Seeky"); f.mkdirs(); return f; }
    @Override public File incoming(String name) { return SyncWire.unique(inbox(), name); }
    @Override public void received(File f, String device) { ui(() -> d.status("Recebido de " + device + ": " + f.getName() + " (Transferências\\Seeky)")); }
    @Override public List<String[]> outbox() { List<String[]> out = new ArrayList<>(); try { for (Object[] r : s.rows("SELECT id,name,size,path FROM sync_outbox ORDER BY added")) if (new File(r[3] + "").isFile()) out.add(new String[]{r[0] + "", r[1] + "", r[2] + ""}); } catch (SQLException ignored) {} return out; }
    @Override public File outboxFile(String id) { try { List<Object[]> r = s.rows("SELECT path FROM sync_outbox WHERE id=?", id); return r.isEmpty() ? null : new File(r.get(0)[0] + ""); } catch (SQLException e) { return null; } }
    @Override public void taken(String id) { try { s.update("DELETE FROM sync_outbox WHERE id=?", id); } catch (SQLException unsaved) { DeskMain.lost(unsaved); } ui(() -> { try { if (d.current.equals("phone")) d.open("phone"); } catch (Exception e) { DeskMain.log("seeky-ligado: ecrã", e); } }); }
    // ================================================================ 5.71 · livros em leitura
    /** Every book on this computer's shelf (key = name|size), so the phone sends only what is missing and gets what is being read. */
    @Override public List<String[]> books() {
        List<String[]> out = new ArrayList<>();
        try { for (Object[] r : s.rows("SELECT path,kind,position,total,opened FROM books LIMIT 20000")) { File f = new File(r[0] + ""); if (!f.isFile()) continue; out.add(new String[]{SyncState.Progress.key(f.getName(), f.length()), f.getName(), f.length() + "", r[1] + "", r[2] + "", r[3] + "", r[4] + ""}); } }
        catch (Exception e) { DeskMain.log("seeky-ligado: livros", e); }
        return out;
    }
    @Override public File bookFile(String key) {
        try { for (Object[] r : s.rows("SELECT path FROM books")) { File f = new File(r[0] + ""); if (f.isFile() && SyncState.Progress.key(f.getName(), f.length()).equals(key)) return f; } } catch (Exception e) { DeskMain.log("seeky-ligado: livro", e); }
        return null;
    }
    /** Books from the phone: Documentos\\Seeky\\Livros. */
    static File booksFolder() { File home = new File(System.getProperty("user.home")); File docs = new File(home, "Documents"); if (!docs.isDirectory()) docs = new File(home, "Documentos"); if (!docs.isDirectory()) docs = home; File f = new File(new File(docs, "Seeky"), "Livros"); f.mkdirs(); return f; }
    @Override public File bookTarget(String name) { return SyncWire.unique(booksFolder(), name); }
    @Override public void receivedBook(File f, String kind, int position, int total, long at, String device) {
        String k = f.getName().replaceFirst(".*\\.", "").toLowerCase(Locale.ROOT), title = f.getName().replaceFirst("\\.[^.]+$", "").replace('_', ' ');
        try { s.update("INSERT OR REPLACE INTO books(path,title,kind,position,total,opened) VALUES(?,?,?,?,?,?)", f.getPath(), title, k, position, total, at > 0 ? at : System.currentTimeMillis()); } catch (Exception e) { DeskMain.log("seeky-ligado: livro recebido", e); }
        ui(() -> { d.status("Livro recebido de " + device + ": " + title + " (continua na página onde ficou)."); if (d.current.equals("reader") || d.current.equals("home")) d.open(d.current); else d.resumeButton(); });
    }

    // ================================================================ 5.72 · transferências à vista
    static final class Transfer { String key, name, device, why = ""; boolean toPhone; long done, total, started = System.currentTimeMillis(), ended; int state; }
    final Map<String, Transfer> transfers = new LinkedHashMap<>(); final Set<String> stop = Collections.synchronizedSet(new HashSet<>());
    VBox transfersBox; volatile boolean refreshQueued; long lastStatus;
    @Override public void transfer(String key, String name, boolean toPhone, long done, long total, String device) {
        boolean fresh;
        synchronized (transfers) {
            Transfer t = transfers.get(key); fresh = t == null;
            if (t == null) { t = new Transfer(); t.key = key; t.name = name; t.toPhone = toPhone; t.device = device; transfers.put(key, t); }
            t.done = done; t.total = total;
            transfers.values().removeIf(x -> x.state != 0 && System.currentTimeMillis() - x.ended > 600000); // finished ones stay 10 minutes
        }
        long now = System.currentTimeMillis();
        if (fresh || now - lastStatus > 1500) { lastStatus = now; int pct = total <= 0 ? 100 : (int) (done * 100 / total);
            ui(() -> d.status((toPhone ? "↑ A enviar para " : "↓ A receber de ") + device + ": " + name + " · " + pct + "%" + (d.current.equals("phone") ? "" : " (veja em Telemóvel)"))); }
        refresh();
    }
    @Override public void transferEnded(String key, boolean ok, String why) {
        Transfer t; synchronized (transfers) { t = transfers.get(key); if (t == null) return; t.state = ok ? 1 : 2; t.why = why == null ? "" : why; t.ended = System.currentTimeMillis(); if (ok) t.done = t.total; }
        stop.remove(key); final Transfer f = t;
        ui(() -> d.status((ok ? "✓ " : "✗ ") + f.name + (ok ? (f.toPhone ? " chegou ao telemóvel." : " chegou ao computador.") : " · " + (f.why.isEmpty() ? "não foi transferido." : f.why))));
        refresh();
    }
    @Override public boolean cancelled(String key) { return stop.contains(key); }
    /** Redraws the "A transferir" list (at most every 200 ms). */
    void refresh() {
        if (refreshQueued || d == null) return; refreshQueued = true;
        new Timer(true).schedule(new TimerTask() { public void run() { refreshQueued = false; ui(DeskSync.this::drawTransfers); } }, 200);
    }
    void drawTransfers() {
        VBox box = transfersBox; if (box == null) return;
        List<Transfer> list; synchronized (transfers) { list = new ArrayList<>(transfers.values()); }
        Collections.reverse(list); box.getChildren().clear();
        if (list.isEmpty()) { box.getChildren().add(DeskUi.muted("Nada a transferir agora. Os ficheiros e os livros aparecem aqui, com a barra, enquanto vão ou chegam.")); return; }
        for (Transfer t : list) {
            ProgressBar bar = new ProgressBar(t.total <= 0 ? 1 : (double) t.done / t.total); bar.setMaxWidth(Double.MAX_VALUE); HBox.setHgrow(bar, Priority.ALWAYS);
            long secs = Math.max(1, ((t.state == 0 ? System.currentTimeMillis() : t.ended) - t.started) / 1000);
            String detail = Rules.bytes(t.done) + " de " + Rules.bytes(t.total) + " · " + (t.total <= 0 ? 100 : t.done * 100 / t.total) + "%" + (t.state == 0 && t.done > 0 ? " · " + Rules.bytes(t.done / secs) + "/s" : "")
                + (t.state == 1 ? " · concluído" : t.state == 2 ? " · " + (t.why.isEmpty() ? "não terminou" : t.why) : "");
            Label name = DeskUi.heading((t.toPhone ? "↑ " : "↓ ") + t.name); name.setMinWidth(0);
            Node action = t.state == 0 ? DeskUi.button(stop.contains(t.key) ? "A parar…" : "Parar", false, () -> { stop.add(t.key); drawTransfers(); })
                : DeskUi.muted(t.state == 1 ? "✓" : "✗");
            VBox words = new VBox(4, DeskUi.row(name, DeskUi.grow(), DeskUi.muted((t.toPhone ? "para " : "de ") + t.device)), bar, DeskUi.muted(detail)); HBox.setHgrow(words, Priority.ALWAYS);
            box.getChildren().add(DeskUi.row(words, action));
        }
    }

    void send(List<File> files) {
        int n = 0; for (File f : files) if (f.isFile()) try { s.update("INSERT INTO sync_outbox(id,path,name,size,added) VALUES(?,?,?,?,?)", SyncState.uuid(), f.getAbsolutePath(), f.getName(), f.length(), System.currentTimeMillis()); n++; } catch (SQLException unsaved) { DeskMain.lost(unsaved); }
        start(); d.status(n + (n == 1 ? " ficheiro vai" : " ficheiros vão") + " para o telemóvel na próxima sincronização.");
    }
    /**
     * 5.71: lets phones on the same network reach the Seeky (TCP 47902, UDP 47901), also when Windows calls the Wi-Fi
     * "Pública" — only from the local network. Windows asks for permission (administrator) once.
     */
    void firewall() {
        if (!DeskSecret.windows()) { d.status("Só no Windows."); return; }
        String rules = "netsh advfirewall firewall delete rule name=\"Seeky ligado\" >nul & "
            + "netsh advfirewall firewall add rule name=\"Seeky ligado\" dir=in action=allow protocol=TCP localport=" + SyncWire.TCP_PORT + " remoteip=localsubnet profile=any & "
            + "netsh advfirewall firewall add rule name=\"Seeky ligado\" dir=in action=allow protocol=UDP localport=" + SyncWire.UDP_PORT + " remoteip=localsubnet profile=any";
        try {
            new ProcessBuilder("powershell.exe", "-NoProfile", "-WindowStyle", "Hidden", "-Command", "Start-Process cmd.exe -Verb RunAs -WindowStyle Hidden -Wait -ArgumentList '/c " + rules.replace("'", "''") + "'").start();
            d.status("Confirme no Windows (Sim) para permitir o Seeky na firewall. Depois, procure outra vez no telemóvel.");
        } catch (Exception e) { DeskUi.info("Não foi possível abrir a firewall", e.getMessage()); }
    }
    static List<String> addresses() {
        List<String> out = new ArrayList<>();
        try { for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) if (n.isUp() && !n.isLoopback() && !n.isVirtual()) for (InetAddress a : Collections.list(n.getInetAddresses())) if (a instanceof Inet4Address && !a.isLinkLocalAddress()) out.add(a.getHostAddress()); } catch (Exception ignored) {}
        return out;
    }

    // ================================================================ ecrã
    private javafx.animation.PauseTransition expiry;
    private void renew() {
        if (expiry != null) expiry.stop(); expiry = new javafx.animation.PauseTransition(javafx.util.Duration.millis(Math.max(1000, codeUntil - System.currentTimeMillis() + 500)));
        expiry.setOnFinished(e -> { if (d.current.equals("phone") && code() == null) d.open("phone"); }); expiry.playFromStart();
    }
    Node view() {
        start(); if (code() == null) newCode();
        renew(); VBox page = DeskUi.page(DeskUi.title("Telemóvel"));
        if (!lastError.isEmpty()) page.getChildren().add(DeskUi.card(DeskUi.heading("Não foi possível ligar"), DeskUi.text(lastError), DeskUi.button("Tentar outra vez", true, () -> { stop(); d.open("phone"); })));
        Label big = new Label(code().substring(0, 3) + " " + code().substring(3)); big.getStyleClass().add("pair-code");
        page.getChildren().add(DeskUi.card(DeskUi.heading("Ligar um telemóvel"),
            DeskUi.text("1. No telemóvel, abra o Seeky → Ferramentas → Seeky no computador → Ligar ao computador.\n2. Escolha \"" + name() + "\" e escreva este código:"), big,
            DeskUi.muted("O código muda sozinho de 5 em 5 minutos, e também quando alguém escreve um errado. O telemóvel e o computador têm de estar na mesma rede Wi-Fi. Se o telemóvel não encontrar o computador, toque em Permitir na firewall (uma vez) ou escreva no telemóvel o endereço abaixo."),
            DeskUi.row(DeskUi.button("Código novo", false, () -> { newCode(); d.open("phone"); }), DeskUi.button("Permitir na firewall do Windows", false, this::firewall), DeskUi.muted("Endereço deste computador: " + String.join(", ", addresses())))));
        VBox phones = new VBox(8); JSONArray all = devices();
        for (int i = 0; i < all.length(); i++) {
            JSONObject o = all.optJSONObject(i); if (o == null) continue; String id = o.optString("id"), nm = o.optString("name"); long last = o.optLong("last");
            phones.getChildren().add(DeskUi.row(DeskUi.icon("phone", 22), new VBox(2, DeskUi.heading(nm), DeskUi.muted(last == 0 ? "Ligado, ainda sem sincronizar" : "Sincronizado " + DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(new Date(last)))), DeskUi.grow(),
                DeskUi.button("Desligar", false, () -> { if (DeskUi.confirm("Desligar " + nm + "?", "O telemóvel deixa de sincronizar com este computador. Os dados ficam nos dois.")) { forget(id); d.open("phone"); } })));
            if (online(id) || OnlineBox.server(memory(id)) != null) phones.getChildren().add(onlineRow(id, nm));
        }
        if (all.length() == 0) phones.getChildren().add(DeskUi.muted("Ainda nenhum telemóvel ligado."));
        page.getChildren().add(DeskUi.card(DeskUi.heading("Telemóveis ligados"), DeskUi.muted("Os livros que está a ler (o ficheiro e a página onde ficou), notas, marcações nos livros e versículos coloridos, onde ficou a leitura dos livros, capítulos lidos, versículos para decorar, recordes do jogo e músicas favoritas e mais ouvidas ficam iguais nos dois. O telemóvel sincroniza ao abrir o Seeky e quando toca em Sincronizar agora."), phones));
        transfersBox = new VBox(10); drawTransfers();
        page.getChildren().add(1, DeskUi.card(DeskUi.heading("A transferir"), transfersBox));
        VBox queue = new VBox(6);
        for (String[] f : outbox()) queue.getChildren().add(DeskUi.row(DeskUi.icon("export", 18), DeskUi.text(f[1]), DeskUi.muted(Rules.bytes(Long.parseLong(f[2]))), DeskUi.grow(), DeskUi.button("Tirar", false, () -> { taken(f[0]); d.open("phone"); })));
        page.getChildren().add(DeskUi.card(DeskUi.heading("Enviar para o telemóvel"), DeskUi.muted("Com o Seeky aberto no telemóvel, os ficheiros vão em menos de um minuto; senão, quando o abrir. A barra aparece em A transferir, nos dois lados."), queue,
            DeskUi.row(DeskUi.button("Escolher ficheiros…", true, () -> { FileChooser fc = new FileChooser(); List<File> f = fc.showOpenMultipleDialog(d.stage); if (f != null) { send(f); d.open("phone"); } }))));
        page.getChildren().add(DeskUi.card(DeskUi.heading("Recebidos do telemóvel"), DeskUi.muted(inbox().getPath()), DeskUi.button("Abrir a pasta", false, () -> DeskFiles.system(inbox()))));
        return DeskUi.scroll(page);
    }
}
