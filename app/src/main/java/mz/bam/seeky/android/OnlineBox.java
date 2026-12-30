package mz.bam.seeky.android;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * 5.106 · Sincronizar pela Internet, quando o telemóvel e o computador não estão na mesma rede (nem ligados ao mesmo
 * tempo). Cada um deixa o seu estado numa caixa no servidor e vai buscar o do outro. Tudo é cifrado aqui, com chaves
 * tiradas do segredo do emparelhamento, que nunca sai dos dois aparelhos: o servidor guarda blocos que não consegue ler
 * (vê só o tamanho, a hora e o endereço de quem pede). Desligado de origem; desligar apaga a caixa.
 */
class OnlineBox {
    static final String CONFIG = "https://raw.githubusercontent.com/Haidoy17/Seeky/main/entrega/online.json";
    static final long REFRESH = 12 * 3600_000L; static final int MAX_STATE = 6000000, MAX_IMAGE = 3000000, MAX_IMAGES = 15000000, MAX_PLAIN = 48000000;
    interface Memory { String get(String key, String fallback); void put(String key, String value); }
    /** The device's own data, and its notes' pictures by name. */
    interface Local extends SyncClient.Local { byte[] picture(String name); void picture(String name, byte[] data) throws Exception; }
    /** The other device switched it off. */
    static final class Closed extends IOException { Closed() { super("A sincronização pela Internet foi desligada no outro aparelho."); } }

    // ---- endereço do servidor (entrega/online.json) ----
    static boolean allowed(String url, String key) { return url.matches("https://[a-z0-9]{20}\\.supabase\\.co") && key.matches("sb_publishable_[A-Za-z0-9_-]{10,120}"); }
    static String[] parse(String json) { try { JSONObject o = new JSONObject(json); String u = o.optString("url", "").trim(), k = o.optString("key", "").trim(); return o.optBoolean("enabled", false) && allowed(u, k) ? new String[]{u, k} : null; } catch (Exception e) { return null; } }
    static String[] server(Memory m) { String u = m.get("online_url", ""), k = m.get("online_key", ""); return allowed(u, k) ? new String[]{u, k} : null; }
    /** Asks GitHub for the address at most every 12 hours; offline, keeps what was saved. */
    static String[] refresh(Memory m) {
        long last; try { last = Long.parseLong(m.get("online_checked", "0")); } catch (NumberFormatException e) { last = 0; }
        if (System.currentTimeMillis() - last >= REFRESH) try {
            HttpURLConnection c = (HttpURLConnection) new URL(CONFIG + "?t=" + System.currentTimeMillis() / 600000).openConnection();
            try {
                c.setInstanceFollowRedirects(false); c.setConnectTimeout(10000); c.setReadTimeout(15000); c.setRequestProperty("User-Agent", "Seeky"); int code = c.getResponseCode();
                if (code != 200 && code != 404) throw new IOException("HTTP " + code);
                String[] s = code == 404 ? null : parse(new String(all(c.getInputStream(), 8192), StandardCharsets.UTF_8));
                m.put("online_url", s == null ? "" : s[0]); m.put("online_key", s == null ? "" : s[1]); m.put("online_checked", "" + System.currentTimeMillis());
            } finally { c.disconnect(); }
        } catch (Exception ignored) {}
        return server(m);
    }

    // ---- a caixa ----
    final String url, key, box, secret, side, other; final byte[] mine, theirs, media, names;
    /** side: "phone" or "pc". Each direction has its own key; the pictures have another. */
    OnlineBox(String[] server, byte[] token, String side) throws Exception {
        url = server[0]; key = server[1]; this.side = side; other = side.equals("pc") ? "phone" : "pc"; byte[] salt = SyncWire.ascii("seeky-online-1");
        box = hex(SyncWire.hkdf(salt, token, "caixa"), 32); secret = hex(SyncWire.hkdf(salt, token, "segredo"), 32);
        mine = SyncWire.hkdf(salt, token, "estado " + side); theirs = SyncWire.hkdf(salt, token, "estado " + other); media = SyncWire.hkdf(salt, token, "imagens"); names = SyncWire.hkdf(salt, token, "nomes");
    }
    static String hex(byte[] b, int n) { StringBuilder s = new StringBuilder(); for (int i = 0; i < n; i++) s.append(String.format(Locale.ROOT, "%02x", b[i] & 255)); return s.toString(); }
    String slot(String picture) throws Exception { return "m" + hex(SyncWire.hmac(names, SyncWire.ascii(picture)), 20); }
    static byte[] all(InputStream in, int max) throws IOException { try (InputStream i = in; ByteArrayOutputStream out = new ByteArrayOutputStream()) { byte[] b = new byte[16384]; for (int n; (n = i.read(b)) != -1; ) { out.write(b, 0, n); if (out.size() > max) throw new IOException("Resposta demasiado grande."); } return out.toByteArray(); } }
    static byte[] zip(byte[] b) throws IOException { ByteArrayOutputStream out = new ByteArrayOutputStream(); try (GZIPOutputStream z = new GZIPOutputStream(out)) { z.write(b); } return out.toByteArray(); }
    static byte[] unzip(byte[] b) throws IOException { return all(new GZIPInputStream(new ByteArrayInputStream(b)), MAX_PLAIN); }

    String call(String function, JSONObject body) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url + "/rest/v1/rpc/" + function).openConnection();
        try {
            body.put("p_box", box).put("p_secret", secret); byte[] raw = body.toString().getBytes(StandardCharsets.UTF_8);
            c.setInstanceFollowRedirects(false); c.setConnectTimeout(15000); c.setReadTimeout(60000); c.setRequestMethod("POST"); c.setDoOutput(true); c.setRequestProperty("User-Agent", "Seeky"); c.setRequestProperty("Content-Type", "application/json"); c.setRequestProperty("apikey", key); c.setFixedLengthStreamingMode(raw.length);
            try (OutputStream out = c.getOutputStream()) { out.write(raw); }
            int code = c.getResponseCode();
            if (code == 200 || code == 204) return code == 204 ? "" : new String(all(c.getInputStream(), 12000000), StandardCharsets.UTF_8);
            if (code == 410) throw new Closed(); if (code == 404) throw new FileNotFoundException("O servidor não encontrou esta ligação.");
            throw new IOException(code == 413 ? "As notas e imagens passam o limite da sincronização pela Internet. Use a mesma rede Wi-Fi." : code == 429 || code == 507 ? "O servidor não aceita mais ligações agora. Tente mais tarde." : "O servidor de sincronização não respondeu (" + code + ").");
        } catch (org.json.JSONException e) { throw new IOException(e); } finally { c.disconnect(); }
    }
    /** Creates the box, or opens it again after it was switched off. */
    void open() throws Exception { call("seeky_box_open", new JSONObject()); }
    /** Deletes everything on the server; the other device sees it was switched off. */
    void close() throws Exception { try { call("seeky_box_close", new JSONObject()); } catch (Closed | FileNotFoundException already) {} }
    long put(String slot, byte[] sealed) throws Exception { return Long.parseLong(call("seeky_box_put", new JSONObject().put("p_slot", slot).put("p_data", SyncWire.b64(sealed))).trim()); }
    /** {version, data}; data is null when it is the known version or there is nothing yet. */
    Object[] get(String slot, long known) throws Exception { JSONObject o = new JSONObject(call("seeky_box_get", new JSONObject().put("p_slot", slot).put("p_known", known))); return new Object[]{o.optLong("version"), o.isNull("data") ? null : SyncWire.unb64(o.getString("data"))}; }

    // ---- sincronizar ----
    static final class Result { SyncState.Changes changes = new SyncState.Changes(); boolean sent, received; /** when the other device last left its state */ long theirs; }
    /** Reads what the other device left, joins it here, and leaves this device's state when it changed. */
    Result sync(Local local, Memory m) throws Exception {
        try { return once(local, m); }
        catch (FileNotFoundException expired) { open(); for (String k : new String[]{"known", "sent", "pictures"}) m.put(k, ""); return once(local, m); } // unused for months: the server cleaned it
    }
    private Result once(Local local, Memory m) throws Exception {
        Result r = new Result(); Set<String> wanted = set(m.get("wanted", ""));
        Object[] got = get(other, number(m.get("known", ""))); r.theirs = number(m.get("theirs", ""));
        if (got[1] != null) {
            JSONObject o = new JSONObject(new String(unzip(SyncWire.open(theirs, (byte[]) got[1])), StandardCharsets.UTF_8));
            SyncState st = SyncState.parse(o.getJSONObject("state").toString()); r.theirs = o.optLong("at");
            for (SyncState.Note n : st.notes) for (String name : NotesTransfer.media(n.body)) if (local.picture(name) == null) wanted.add(name);
            fetch(local, wanted); r.changes = local.apply(st); r.received = true; m.put("known", "" + got[0]); m.put("theirs", "" + r.theirs);
        } else if (System.currentTimeMillis() - number(m.get("wanted_at", "")) > 3600_000L) fetch(local, wanted); // pictures too big for the server stay for the Wi-Fi
        m.put("wanted", text(wanted)); if (got[1] != null || wanted.isEmpty()) m.put("wanted_at", "" + System.currentTimeMillis());

        SyncState st = local.state(Long.MAX_VALUE); st.media.clear(); st.plays.clear(); st.favorites.clear(); st.device = side; st.name = ""; st.since = 0; // music stays on the Wi-Fi
        JSONObject state = st.json(); String print = hex(SyncWire.sha(state.toString().getBytes(StandardCharsets.UTF_8)), 32);
        if (!print.equals(m.get("sent", ""))) {
            // The pictures first, so the notes never arrive without them.
            Set<String> there = set(m.get("pictures", "")); long total = 0;
            for (SyncState.Note n : st.notes) for (String name : NotesTransfer.media(n.body)) { byte[] b = there.contains(name) ? null : local.picture(name); if (b == null || b.length > MAX_IMAGE || (total += b.length) > MAX_IMAGES) continue; try { put(slot(name), SyncWire.seal(media, b)); } catch (FileNotFoundException | Closed e) { throw e; } catch (IOException full) { break; } there.add(name); m.put("pictures", text(there)); }
            byte[] sealed = SyncWire.seal(mine, zip(new JSONObject().put("at", System.currentTimeMillis()).put("state", state).toString().getBytes(StandardCharsets.UTF_8)));
            if (sealed.length > MAX_STATE) throw new IOException("As notas e imagens passam o limite da sincronização pela Internet. Use a mesma rede Wi-Fi.");
            put(side, sealed); m.put("sent", print); r.sent = true;
        }
        m.put("last", "" + System.currentTimeMillis()); return r;
    }
    private void fetch(Local local, Set<String> wanted) throws Exception {
        for (Iterator<String> it = wanted.iterator(); it.hasNext(); ) { String name = it.next(); if (local.picture(name) != null) { it.remove(); continue; } Object[] p = get(slot(name), -1); if (p[1] == null) continue; local.picture(name, SyncWire.open(media, (byte[]) p[1])); it.remove(); }
    }
    static long number(String s) { try { return Long.parseLong(s); } catch (NumberFormatException e) { return 0; } }
    static Set<String> set(String json) { Set<String> out = new LinkedHashSet<>(); try { JSONArray a = new JSONArray(json); for (int i = 0; i < a.length(); i++) if (NotesTransfer.NAME.matcher(a.optString(i)).matches()) out.add(a.optString(i)); } catch (Exception ignored) {} return out; }
    static String text(Set<String> s) { return new JSONArray(s).toString(); }
}
