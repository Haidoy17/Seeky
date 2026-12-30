package mz.bam.seeky.android;

import javafx.application.Platform;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.function.*;
import org.json.*;

/**
 * 5.103 · Transcrever com IA no computador, como no telemóvel: a música vai em pedaços de 2 minutos para o Google
 * Gemini, com a chave da própria pessoa, e os versos aparecem com os tempos à medida que chegam. O que já foi feito
 * fica guardado e continua-se daí se a quota acabar, a ligação cair ou o Seeky fechar.
 */
final class DeskTranscribe {
    static SeekyAiClient.Transport transport = new SeekyAiClient.Network();
    /** Pausa entre tentativas (segundos); nos testes é 0. */
    static int[] waits = {5, 20};

    final DeskMain d;
    volatile File song; volatile String status = ""; volatile double progress; private volatile boolean stop; private volatile SeekyAiClient.Call call; private volatile Thread thread;
    /** Avisa o ecrã (na thread da interface): o texto do estado ou os versos mudaram. */
    Runnable changed = () -> {}; Consumer<File> lines = f -> {};
    DeskTranscribe(DeskMain d) { this.d = d; }

    boolean busy() { return thread != null; }
    boolean running(File f) { return busy() && f != null && f.equals(song); }
    static File state(File song) { return new File(DeskStore.folder("letras"), DeskMedia.saved(song).getName().replace(".lrc", ".partes.json")); }
    static String ownKey(DeskStore s) { try { return DeskSecret.reveal(s.get("gemini_key", "")); } catch (Exception e) { return ""; } }
    static boolean consent(DeskStore s) { return "1".equals(s.get("transcribe_ok", "0")); }
    static boolean automatic(DeskStore s) { return consent(s) && "1".equals(s.get("transcribe_auto", "0")) && !s.get("gemini_key", "").isEmpty(); }

    void cancel() { stop = true; SeekyAiClient.Call c = call; if (c != null) c.cancel(); }
    void say(String text, double done) { status = text; progress = done; Platform.runLater(changed); }

    void start(File f, String title) {
        if (busy()) { if (!running(f)) d.status("Já está a ser transcrita outra música. Espere que termine."); return; }
        song = f; stop = false; status = "A preparar o áudio…"; progress = 0;
        Thread t = new Thread(() -> {
            String end; boolean good = false;
            try {
                String key = ownKey(d.store); if (key.isEmpty()) throw new IOException("Ligue primeiro a IA com a sua chave do Google Gemini.");
                long[] mine = {-1};
                Outcome o = run(f, title, key, state(f), () -> stop, this::say, c -> call = c, (list, finished) -> {
                    File out = DeskMedia.saved(f); if (mine[0] >= 0 && out.lastModified() != mine[0]) throw new IOException("A letra foi alterada por si; a transcrição parou.");
                    DeskMedia.store(f, LyricsText.lrc(list), finished ? TranscribeCore.SOURCE : TranscribeCore.PARTIAL); mine[0] = out.lastModified(); Platform.runLater(() -> lines.accept(f));
                });
                end = o.message; good = o.lines > 0;
            } catch (InterruptedIOException e) { end = stop ? "Transcrição parada. O que já foi feito ficou guardado." : "A ligação ao Gemini demorou demasiado. Tente outra vez: continua de onde parou."; }
            catch (Throwable e) { end = e.getMessage() == null ? "Não foi possível transcrever." : e.getMessage(); }
            String message = end; boolean ok = good;
            Platform.runLater(() -> { thread = null; call = null; status = message; progress = 0; lines.accept(f); changed.run(); if (!ok || !d.current.equals("music")) d.status(message); });
        }, "seeky-transcrever");
        t.setDaemon(true); thread = t; t.start(); changed.run();
    }

    // ---------------------------------------------------------------- trabalho (sem interface, testável)
    static final class Outcome { final int lines, blocked; final String message; Outcome(int lines, int blocked, String message) { this.lines = lines; this.blocked = blocked; this.message = message; } }
    interface Progress { void at(String text, double done); }
    interface Publish { void lines(List<LyricsText.Timed> all, boolean finished) throws IOException; }

    static Outcome run(File song, String title, String key, File state, BooleanSupplier stop, Progress progress, Consumer<SeekyAiClient.Call> calls, Publish publish) throws Exception {
        DeskAudioCut cut = DeskAudioCut.open(song); long size = TranscribeCore.CHUNK_MS; int total = cut.count(size); String mark = song.length() + "|" + song.lastModified() + "|" + size;
        JSONObject work = null; try { if (state.isFile()) work = new JSONObject(new String(Files.readAllBytes(state.toPath()), StandardCharsets.UTF_8)); } catch (JSONException ignored) {}
        if (work == null || !mark.equals(work.optString("mark"))) work = new JSONObject().put("mark", mark).put("parts", new JSONObject());
        JSONObject parts = work.getJSONObject("parts");
        for (int i = 0; i < total; i++) {
            if (parts.has("" + i)) continue; if (stop.getAsBoolean()) throw new InterruptedIOException();
            long from = i * size, to = i == total - 1 ? cut.durationMs : from + size;
            progress.at("A transcrever " + LyricsText.clock(from) + "–" + LyricsText.clock(to) + " · parte " + (i + 1) + " de " + total, i / (double) total);
            DeskAudioCut.Piece piece = cut.piece(i, size); if (piece.data.length > TranscribeCore.MAX_PIECE) throw new IOException("Parte de áudio demasiado grande.");
            JSONObject payload = TranscribeCore.payload(piece.data, piece.mime, LyricsText.prompt(title, piece.startMs, piece.startMs + piece.durationMs, false)); LyricsText.Reply reply;
            try { reply = ask(key, payload, stop, calls, again -> progress.at(again + " · parte " + (parts.length() + 1) + " de " + total, parts.length() / (double) total)); }
            catch (SeekyAiClient.HttpFailure e) {
                if (e.status == 429) throw new IOException("Quota do Gemini atingida. A parte já transcrita ficou guardada; toque em Transcrever com IA mais tarde para continuar.");
                throw e;
            }
            List<LyricsText.Timed> lines = LyricsText.parse(reply.text, piece.durationMs);
            parts.put("" + i, new JSONObject().put("start", piece.startMs).put("lrc", LyricsText.lrc(lines)).put("note", reply.reason));
            Files.write(state.toPath(), work.toString().getBytes(StandardCharsets.UTF_8)); publish(parts, total, i == total - 1, publish);
        }
        List<LyricsText.Timed> all = publish(parts, total, true, publish); int blocked = 0; for (String k : parts.keySet()) if ("RECITATION".equals(parts.getJSONObject(k).optString("note"))) blocked++;
        state.delete(); int n = all.size();
        return new Outcome(n, blocked, n == 0 ? (blocked > 0 ? "O Gemini não transcreve esta música (direitos de autor). Procure a letra online ou cole-a." : "Não foi encontrada voz para transcrever.") : n + (n == 1 ? " linha" : " linhas") + " de letra guardadas" + (blocked > 0 ? " · algumas partes de música protegida ficaram sem texto" : "") + ".");
    }
    static List<LyricsText.Timed> publish(JSONObject parts, int total, boolean finished, Publish to) throws Exception {
        List<List<LyricsText.Timed>> chunks = new ArrayList<>(); List<Long> starts = new ArrayList<>();
        for (int i = 0; i < total; i++) { JSONObject p = parts.optJSONObject("" + i); if (p == null) break; chunks.add(LyricsText.parse(p.getString("lrc"), 0)); starts.add(p.getLong("start")); }
        List<LyricsText.Timed> all = LyricsText.merge(chunks, starts); boolean voice = false; for (LyricsText.Timed t : all) voice |= !t.text.equals("♪");
        if (!voice) return Collections.emptyList(); to.lines(all, finished); return all;
    }
    static LyricsText.Reply ask(String key, JSONObject payload, BooleanSupplier stop, Consumer<SeekyAiClient.Call> calls, Consumer<String> retry) throws Exception {
        for (int attempt = 0; ; attempt++) {
            if (stop.getAsBoolean()) throw new InterruptedIOException();
            SeekyAiClient.Call call = new SeekyAiClient.Call(); call.readTimeoutMs = 180000; call.deadlineMs = 240000; calls.accept(call);
            try { String raw = transport.post(SeekyAiCore.GEMINI, key, payload, call); call.check(); return TranscribeCore.answer(raw); }
            catch (IOException e) {
                if (stop.getAsBoolean()) throw new InterruptedIOException();
                boolean http = e instanceof SeekyAiClient.HttpFailure; int status = http ? ((SeekyAiClient.HttpFailure) e).status : 0;
                if (http && status < 500 && status != 408 || attempt >= waits.length) throw e;
                retry.accept("Sem resposta do Gemini · nova tentativa " + (attempt + 2) + " de " + (waits.length + 1) + "…");
                for (int s = 0; s < waits[attempt] * 10; s++) { if (stop.getAsBoolean()) throw new InterruptedIOException(); Thread.sleep(100); }
            }
        }
    }
}
