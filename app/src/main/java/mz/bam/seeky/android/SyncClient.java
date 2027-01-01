package mz.bam.seeky.android;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import org.json.JSONArray;
import org.json.JSONObject;

/** Seeky ligado, do lado do telemóvel: encontra o computador, emparelha, sincroniza e troca ficheiros. */
final class SyncClient {
    private SyncClient() {}
    interface Local { SyncState state(long since) throws Exception; SyncState.Changes apply(SyncState computer) throws Exception; }
    static final class Computer { String id = "", name = "", host = ""; int port = SyncWire.TCP_PORT; byte[] token, key; }
    static final class Result { int notesHere, otherHere, notesThere, otherThere; }

    /** Asks the local network who has Seeky open on a computer (a second or two). */
    static List<Computer> discover(int millis) {
        List<Computer> out = new ArrayList<>(); Set<String> seen = new HashSet<>();
        try (DatagramSocket s = new DatagramSocket()) {
            s.setBroadcast(true); s.setSoTimeout(300); byte[] hello = SyncWire.HELLO.getBytes(StandardCharsets.UTF_8);
            Set<InetAddress> targets = new LinkedHashSet<>(); targets.add(InetAddress.getByName("255.255.255.255"));
            try { for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) if (n.isUp() && !n.isLoopback()) for (InterfaceAddress a : n.getInterfaceAddresses()) if (a.getBroadcast() != null) targets.add(a.getBroadcast()); } catch (Exception ignored) {}
            long end = System.currentTimeMillis() + millis, nextSend = 0;
            while (System.currentTimeMillis() < end) {
                if (System.currentTimeMillis() >= nextSend) { for (InetAddress t : targets) try { s.send(new DatagramPacket(hello, hello.length, t, SyncWire.UDP_PORT)); } catch (IOException ignored) {} nextSend = System.currentTimeMillis() + 700; }
                try {
                    byte[] buf = new byte[512]; DatagramPacket p = new DatagramPacket(buf, buf.length); s.receive(p);
                    String text = new String(p.getData(), 0, p.getLength(), StandardCharsets.UTF_8); if (!text.startsWith(SyncWire.ANSWER)) continue;
                    JSONObject o = new JSONObject(text.substring(SyncWire.ANSWER.length())); Computer c = new Computer();
                    c.id = o.optString("id"); c.name = o.optString("name", "Computador"); c.port = o.optInt("port", SyncWire.TCP_PORT); c.host = p.getAddress().getHostAddress();
                    if (seen.add(c.id)) out.add(c);
                } catch (SocketTimeoutException ignored) {}
            }
        } catch (Exception ignored) {}
        if (out.isEmpty()) out.addAll(scan(millis + 1500)); // 5.71: routers that drop the UDP question
        return out;
    }
    /** 5.71: asks every address of this phone's Wi-Fi (x.y.z.1–254) "is this a Seeky?" over TCP, many at a time. */
    static List<Computer> scan(int millis) {
        List<Computer> out = Collections.synchronizedList(new ArrayList<>()); Set<String> seen = Collections.synchronizedSet(new HashSet<>());
        List<String> prefixes = new ArrayList<>(); Set<String> mine = new HashSet<>();
        try { for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) if (n.isUp() && !n.isLoopback()) for (InterfaceAddress a : n.getInterfaceAddresses()) if (a.getAddress() instanceof Inet4Address && a.getAddress().isSiteLocalAddress()) { String ip = a.getAddress().getHostAddress(); mine.add(ip); String p = ip.substring(0, ip.lastIndexOf('.') + 1); if (!prefixes.contains(p)) prefixes.add(p); } } catch (Exception ignored) {}
        if (prefixes.isEmpty()) return out;
        ExecutorService pool = Executors.newFixedThreadPool(48);
        try {
            for (String p : prefixes) for (int i = 1; i < 255; i++) { String host = p + i; if (mine.contains(host)) continue; pool.execute(() -> { Computer c = hello(host, SyncWire.TCP_PORT, 350); if (c != null && seen.add(c.id)) out.add(c); }); }
            pool.shutdown(); pool.awaitTermination(Math.max(1000, millis), TimeUnit.MILLISECONDS);
        } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
        finally { pool.shutdownNow(); }
        return new ArrayList<>(out);
    }
    /** The Seeky at this address, or null. */
    static Computer hello(String host, int port, int timeout) {
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress(host, port), timeout); s.setSoTimeout(1500);
            SyncWire.Channel ch = new SyncWire.Channel(s.getInputStream(), s.getOutputStream(), s);
            ch.plain(new JSONObject().put("op", "hello").put("device", "probe").toString());
            JSONObject o = new JSONObject(ch.plain()); if (!o.optBoolean("seeky")) return null;
            Computer c = new Computer(); c.id = o.optString("id"); c.name = o.optString("name", "Computador"); c.port = o.optInt("port", port); c.host = host; return c.id.isEmpty() ? null : c;
        } catch (Exception e) { return null; }
    }
    static SyncWire.Channel connect(String host, int port) throws IOException {
        Socket s = new Socket(); s.connect(new InetSocketAddress(host, port), 6000); s.setSoTimeout(120000);
        return new SyncWire.Channel(s.getInputStream(), s.getOutputStream(), s);
    }
    static void failIfError(String plain) throws IOException { JSONObject o; try { o = new JSONObject(plain); } catch (Exception e) { return; } if (o.has("error")) throw new IOException(o.optString("error")); }

    /**
     * Pairs with the 6-digit code shown on the computer (5.55). An ephemeral ECDH exchange gives the key; the code is
     * checked bit by bit with commitments, so nobody can test codes away from the connection. The phone keeps the
     * computer's own public key and refuses any other computer afterwards.
     */
    /** 5.108: a code is for one try. Typing it again after it failed would let somebody in the middle find it bit by bit. */
    private static String spent = ""; static final String SPENT = "Código errado. No computador, escolha Código novo e escreva o que aparecer.";
    static Computer pair(String host, int port, String device, String deviceName, String code) throws Exception {
        int value; try { value = SyncWire.codeValue(code); } catch (IllegalArgumentException e) { throw new IOException("Escreva os 6 números que aparecem no computador."); }
        synchronized (SyncClient.class) { if (code.replaceAll("\\D", "").equals(spent)) throw new IOException(SPENT); }
        try (SyncWire.Channel ch = connect(host, port)) {
            java.security.KeyPair mine = SyncWire.ephemeral(); byte[] myPub = mine.getPublic().getEncoded();
            ch.plain(new JSONObject().put("op", "pair2").put("device", device).put("name", deviceName).put("epk", SyncWire.b64(myPub)).toString());
            JSONObject hi = new JSONObject(ch.plain()); if (hi.has("error")) throw new IOException(hi.optString("error"));
            byte[] theirEph = SyncWire.unb64(hi.getString("epk")), theirStatic = SyncWire.unb64(hi.getString("spk"));
            byte[] transcript = SyncWire.sha(SyncWire.ascii("seeky-pair-2"), SyncWire.ascii(device), myPub, theirEph, theirStatic);
            for (int i = 0; i < SyncWire.CODE_BITS; i++) {
                byte[] nc = SyncWire.random(16); int b = SyncWire.bit(value, i);
                ch.plain(new JSONObject().put("c", SyncWire.b64(SyncWire.commit(nc, "phone", i, b, transcript))).toString());
                JSONObject cb = new JSONObject(ch.plain()); if (cb.has("error")) throw new IOException(cb.optString("error"));
                synchronized (SyncClient.class) { spent = code.replaceAll("\\D", ""); } // from here on the other side may know part of the code
                ch.plain(new JSONObject().put("n", SyncWire.b64(nc)).toString());
                JSONObject nb = new JSONObject(ch.plain()); if (nb.has("error")) throw new IOException(nb.optString("error"));
                if (!SyncWire.same(SyncWire.commit(SyncWire.unb64(nb.getString("n")), "pc", i, b, transcript), SyncWire.unb64(cb.getString("c")))) throw new IOException(SPENT);
            }
            synchronized (SyncClient.class) { spent = ""; }
            java.security.PublicKey eph = SyncWire.publicKey(theirEph), stat = SyncWire.publicKey(theirStatic);
            ch.key = SyncWire.hkdf(transcript, SyncWire.concat(SyncWire.agree(mine.getPrivate(), eph), SyncWire.agree(mine.getPrivate(), stat)), "seeky-pair-key-2");
            JSONObject o = new JSONObject(ch.text());
            Computer c = new Computer(); c.host = host; c.port = port; c.id = o.optString("id"); c.name = o.optString("name", "Computador"); c.token = SyncWire.unb64(o.getString("token")); c.key = theirStatic;
            if (c.token.length < 32) throw new IOException("Resposta inválida do computador.");
            return c;
        } catch (IOException e) { throw e; } catch (SecurityException e) { throw new IOException("Código errado ou computador desconhecido."); } catch (Exception e) { String m = e.getMessage(); throw new IOException(m == null ? "Não foi possível ligar ao computador." : m); }
    }
    /** A session (5.55): fresh ECDH keys each time, bound to the computer's pinned key and to the pairing secret. */
    static SyncWire.Channel session(Computer c, String device, String deviceName) throws Exception {
        if (c.key == null || c.key.length == 0) throw new IOException("Por segurança, volte a ligar o telemóvel ao computador (código novo no computador).");
        SyncWire.Channel ch = connect(c.host, c.port);
        try {
            java.security.KeyPair mine = SyncWire.ephemeral(); byte[] myPub = mine.getPublic().getEncoded(), nc = SyncWire.random(16);
            ch.plain(new JSONObject().put("op", "session2").put("device", device).put("name", deviceName).put("epk", SyncWire.b64(myPub)).put("n", SyncWire.b64(nc)).toString());
            JSONObject hi = new JSONObject(ch.plain()); if (hi.has("error")) throw new IOException(hi.optString("error"));
            byte[] theirEph = SyncWire.unb64(hi.getString("epk")), ns = SyncWire.unb64(hi.getString("n"));
            byte[] transcript = SyncWire.sha(SyncWire.ascii("seeky-session-2"), SyncWire.ascii(device), myPub, theirEph, c.key, nc, ns);
            byte[] secret = SyncWire.concat(SyncWire.concat(SyncWire.agree(mine.getPrivate(), SyncWire.publicKey(theirEph)), SyncWire.agree(mine.getPrivate(), SyncWire.publicKey(c.key))), c.token);
            ch.key = SyncWire.hkdf(transcript, secret, "seeky-session-key-2");
            // Only the computer that was paired (its private key and the pairing secret) can answer this.
            JSONObject ok; try { ch.send("{\"hello\":\"seeky\"}"); ok = new JSONObject(ch.text()); } catch (Exception e) { throw new SecurityException("other computer"); }
            if (!ok.optBoolean("ok")) throw new SecurityException("other computer");
            return ch;
        }
        catch (SecurityException e) { ch.close(); throw new IOException("O computador não é o mesmo que foi ligado. Volte a ligar o telemóvel."); }
        catch (Exception e) { ch.close(); throw e; }
    }
    /** Both sides end up with the same notes, study and music; returns what changed on each side. */
    static Result sync(Computer c, String device, String deviceName, Local local, long since) throws Exception {
        try (SyncWire.Channel ch = session(c, device, deviceName)) {
            SyncState mine = local.state(since); mine.device = device; mine.name = deviceName; mine.since = since;
            ch.send("{\"req\":\"sync\"}"); ch.send(mine.json().toString()); mine.sendMedia(ch);
            JSONObject there = new JSONObject(ch.text()); failIfError(there.toString());
            SyncState computer = SyncState.parse(ch.text()); computer.receiveMedia(ch);
            SyncState.Changes here = local.apply(computer);
            ch.send("{\"req\":\"bye\"}");
            Result r = new Result(); r.notesThere = there.optInt("notes"); r.otherThere = there.optInt("other"); r.notesHere = here.notes(); r.otherHere = here.progress.size() + here.readings.size() + here.cards.size() + here.records.size() + here.plays.size() + here.favorites.size() + here.study();
            return r;
        }
    }
    /** Sends one file to the computer (it lands in Transferências\Seeky there). */
    /** 5.72 · What the phone shows while files go across (a progress bar, "2 de 5", Cancelar). */
    interface Watch {
        void file(String name, boolean upload, int index, int count, long size);
        /** Throwing (Cancelar) stops the transfer. */
        void at(long done, long total) throws IOException;
        void end(String name, boolean ok);
    }
    static SyncWire.Progress progress(Watch w) { return w == null ? null : w::at; }
    static String send(Computer c, String device, String deviceName, String name, long size, InputStream data) throws Exception { return send(c, device, deviceName, name, size, data, null, 1, 1); }
    static String send(Computer c, String device, String deviceName, String name, long size, InputStream data, Watch w, int index, int count) throws Exception {
        if (w != null) w.file(name, true, index, count, size); boolean ok = false;
        try (SyncWire.Channel ch = session(c, device, deviceName)) {
            ch.send(new JSONObject().put("req", "put").put("name", name).put("size", size).toString());
            SyncWire.sendFile(ch, data, size, progress(w)); ok = true;
            JSONObject o = new JSONObject(ch.text()); failIfError(o.toString()); ch.send("{\"req\":\"bye\"}");
            return o.optString("saved", name);
        } finally { if (w != null) w.end(name, ok); }
    }
    interface Sink { OutputStream open(String name, long size) throws IOException; void done(String name, boolean ok) throws IOException; }

    /** 5.71 · Livros em leitura: what this phone has and can read, receive or send. */
    interface Books {
        /** Every book of the phone: {key, name, size, kind, position, total, at}. */
        List<String[]> mine();
        InputStream open(String key) throws IOException;
        OutputStream create(String name, long size) throws IOException;
        void received(String name, boolean ok, String kind, int position, int total, long at) throws IOException;
    }
    static final class BookResult { int sent, received; final List<String> names = new ArrayList<>(); }
    /** Books read in the last 60 days on one side and missing on the other go across, with where they stopped (5 each way, up to 300 MB each). */
    static BookResult books(Computer c, String device, String deviceName, Books local) throws Exception { return books(c, device, deviceName, local, null); }
    static BookResult books(Computer c, String device, String deviceName, Books local, Watch w) throws Exception {
        BookResult out = new BookResult(); long since = System.currentTimeMillis() - 60L * 86400000L, max = 300L << 20;
        try (SyncWire.Channel ch = session(c, device, deviceName)) {
            ch.send("{\"req\":\"books\"}"); JSONObject answer = new JSONObject(ch.text());
            if (answer.has("error")) { ch.send("{\"req\":\"bye\"}"); return out; }
            JSONArray theirs = answer.optJSONArray("books"); Set<String> theirKeys = new HashSet<>(), myKeys = new HashSet<>();
            List<String[]> mine = local.mine(); for (String[] b : mine) myKeys.add(b[0]);
            for (int i = 0; theirs != null && i < theirs.length(); i++) theirKeys.add(theirs.getJSONObject(i).optString("key"));
            mine.sort((x, y) -> Long.compare(Long.parseLong(y[6]), Long.parseLong(x[6])));
            for (String[] b : mine) {
                if (out.sent >= 5) break; long size = Long.parseLong(b[2]), at = Long.parseLong(b[6]);
                if (at < since || size <= 0 || size > max || theirKeys.contains(b[0])) continue;
                try (InputStream in = local.open(b[0])) {
                    if (in == null) continue;
                    ch.send(new JSONObject().put("req", "putbook").put("name", b[1]).put("size", size).put("kind", b[3]).put("position", Integer.parseInt(b[4])).put("total", Integer.parseInt(b[5])).put("at", at).toString());
                    boolean ok = false; if (w != null) w.file("📖 " + b[1], true, out.sent + 1, 0, size);
                    try { SyncWire.sendFile(ch, in, size, progress(w)); JSONObject o = new JSONObject(ch.text()); if (!o.has("error")) { out.sent++; out.names.add(b[1]); ok = true; } }
                    finally { if (w != null) w.end("📖 " + b[1], ok); }
                }
            }
            List<JSONObject> wanted = new ArrayList<>(); for (int i = 0; theirs != null && i < theirs.length(); i++) wanted.add(theirs.getJSONObject(i));
            wanted.sort((x, y) -> Long.compare(y.optLong("at"), x.optLong("at")));
            for (JSONObject b : wanted) {
                if (out.received >= 5) break;
                if (b.optLong("at") < since || b.optLong("size") <= 0 || b.optLong("size") > max || myKeys.contains(b.optString("key"))) continue;
                ch.send(new JSONObject().put("req", "getbook").put("key", b.optString("key")).toString());
                JSONObject head = new JSONObject(ch.text()); if (head.has("error")) continue;
                String name = SyncWire.cleanName(head.optString("name")); long size = head.optLong("size"); boolean ok = false;
                if (w != null) w.file("📖 " + name, false, out.received + 1, 0, size);
                try (OutputStream o = local.create(name, size)) { SyncWire.receiveFile(ch, o, size, progress(w)); ok = true; }
                finally { local.received(name, ok, b.optString("kind"), b.optInt("position"), b.optInt("total"), b.optLong("at")); if (w != null) w.end("📖 " + name, ok); }
                out.received++; out.names.add(name);
            }
            ch.send("{\"req\":\"bye\"}");
        }
        return out;
    }
    /** Receives the files the computer put in "Enviar para o telemóvel"; returns how many arrived. */
    static int receive(Computer c, String device, String deviceName, Sink sink) throws Exception { return receive(c, device, deviceName, sink, null); }
    /** 5.72: how many files the computer has waiting for this phone (a short visit). */
    static int waiting(Computer c, String device, String deviceName) throws Exception {
        try (SyncWire.Channel ch = session(c, device, deviceName)) { ch.send("{\"req\":\"outbox\"}"); JSONArray files = new JSONObject(ch.text()).optJSONArray("files"); ch.send("{\"req\":\"bye\"}"); return files == null ? 0 : files.length(); }
    }
    static int receive(Computer c, String device, String deviceName, Sink sink, Watch w) throws Exception {
        int n = 0;
        try (SyncWire.Channel ch = session(c, device, deviceName)) {
            ch.send("{\"req\":\"outbox\"}"); JSONArray files = new JSONObject(ch.text()).optJSONArray("files");
            for (int i = 0; files != null && i < files.length(); i++) {
                JSONObject f = files.getJSONObject(i); ch.send(new JSONObject().put("req", "get").put("id", f.getString("id")).toString());
                JSONObject head = new JSONObject(ch.text()); if (head.has("error")) { ch.send(new JSONObject().put("req", "taken").put("id", f.getString("id")).toString()); ch.text(); continue; }
                String name = SyncWire.cleanName(head.optString("name")); long size = head.optLong("size");
                boolean ok = false; if (w != null) w.file(name, false, i + 1, files.length(), size);
                try (OutputStream out = sink.open(name, size)) { SyncWire.receiveFile(ch, out, size, progress(w)); ok = true; }
                finally { sink.done(name, ok); if (w != null) w.end(name, ok); }
                ch.send(new JSONObject().put("req", "taken").put("id", f.getString("id")).toString()); ch.text(); n++;
            }
            ch.send("{\"req\":\"bye\"}");
        }
        return n;
    }
}
