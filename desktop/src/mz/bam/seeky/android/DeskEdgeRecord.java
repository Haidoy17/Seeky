package mz.bam.seeky.android;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;
import java.util.function.BooleanSupplier;

/**
 * 5.64 · Gravar com as vozes do Edge em tempo real, sem chave do Azure: Edge reads the chapter aloud (the
 * same bridge as the reading) and seeky-captura.exe records what Edge plays (Windows 10 21H2+ / 11: only Edge;
 * older Windows: the whole sound of the computer). The recording takes as long as the reading.
 */
final class DeskEdgeRecord {
    private DeskEdgeRecord() {}
    interface Progress { void at(int paragraph, int paragraphs); }
    /** How the sound was taken: "process" (only Edge) or "system" (all the computer). */
    static final class Result { String mode = ""; long frames, speaking; double seconds() { return frames / 48000.0; } }
    /** "OUTPUT yes|none" and "BUILD n": whether the computer has a sound output, and its Windows build. */
    static String info() { try { Process p = new ProcessBuilder(helper().getAbsolutePath(), "--info").redirectErrorStream(true).start(); String s = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim().replace("\r", "").replace('\n', ' '); p.waitFor(10, TimeUnit.SECONDS); return s; } catch (Exception e) { return e.getMessage(); } }

    static boolean available() { return DeskSecret.windows() && DeskEdge.available() && DeskEdgeRecord.class.getResource("/seeky-captura.exe") != null; }

    /** The capture program, taken out of the Seeky jar the first time (and again when it changes). */
    static File helper() throws IOException {
        File dir = DeskStore.folder("bin"), exe = new File(dir, "seeky-captura.exe");
        byte[] bytes; try (InputStream in = DeskEdgeRecord.class.getResourceAsStream("/seeky-captura.exe")) { if (in == null) throw new IOException("Falta o gravador do Seeky (seeky-captura.exe). Actualize o Seeky."); bytes = in.readAllBytes(); }
        if (!exe.isFile() || exe.length() != bytes.length) { File tmp = new File(dir, "seeky-captura.exe.part"); java.nio.file.Files.write(tmp.toPath(), bytes); exe.delete(); if (!tmp.renameTo(exe)) throw new IOException("Não foi possível preparar o gravador em " + dir); }
        return exe;
    }

    /** Edge reads {@code text} with {@code voice}; what it plays is written to {@code wav}. */
    static Result wav(String text, String voice, double rate, File wav, BooleanSupplier cancelled, Progress progress) throws Exception {
        DeskEdge e = DeskEdge.get(); e.open();
        // Edge must be listening before the capture asks for its sound
        long until = System.currentTimeMillis() + 20000; while (System.currentTimeMillis() - e.lastPoll > 5000 && System.currentTimeMillis() < until) Thread.sleep(200);
        Process edge = e.edge; if (edge == null) throw new IOException("O Edge não abriu.");
        Process cap = new ProcessBuilder(helper().getAbsolutePath(), String.valueOf(edge.pid()), wav.getAbsolutePath()).redirectErrorStream(true).start();
        BufferedReader out = new BufferedReader(new InputStreamReader(cap.getInputStream(), StandardCharsets.UTF_8));
        Result r = new Result();
        try {
            for (String line; (line = out.readLine()) != null; ) { if (line.startsWith("MODE ")) r.mode = line.substring(5).trim(); if (line.equals("READY")) break; }
            if (!cap.isAlive() || r.mode.isEmpty() || r.mode.equals("none")) throw new IOException("O Windows não deixou gravar o som (sem saída de áudio?).");
            int paragraphs = Math.max(1, text.split("\n+").length);
            CountDownLatch end = new CountDownLatch(1); long spoke = System.currentTimeMillis();
            synchronized (e) { e.open(); e.queue(text, voice, rate, end::countDown, p -> { if (progress != null) progress.at(p, paragraphs); }, false); }
            while (!end.await(300, TimeUnit.MILLISECONDS)) if (cancelled.getAsBoolean()) { e.stop(); break; }
            r.speaking = System.currentTimeMillis() - spoke;
            Thread.sleep(700); // the end of the last word
        } finally {
            try (Writer w = new OutputStreamWriter(cap.getOutputStream(), StandardCharsets.UTF_8)) { w.write("stop\n"); } catch (IOException ignored) {}
            if (!cap.waitFor(20, TimeUnit.SECONDS)) cap.destroyForcibly();
            for (String line; (line = out.readLine()) != null; ) if (line.startsWith("DONE ")) try { r.frames = Long.parseLong(line.substring(5).trim()); } catch (NumberFormatException ignored) {}
        }
        if (r.frames <= 0 && !cancelled.getAsBoolean()) throw new IOException((info().contains("OUTPUT none") ? "Este computador não tem saída de som (colunas ou auscultadores): o Edge não toca a voz e não há nada para gravar. " : "") + "Não se ouviu nada do Edge (modo " + r.mode + ", fala " + r.speaking + " ms). Verifique se o som do computador não está desligado e se a voz do Edge lê em voz alta.");
        return r;
    }

    /** One chapter: Edge reads it, the sound becomes an MP3 with its tags. Returns the seconds recorded. */
    static double mp3(String text, String voice, double rate, File mp3, Mp3Writer.Tags tags, BooleanSupplier cancelled, Progress progress) throws Exception {
        File wav = new File(DeskStore.folder("tmp-audio"), "edge-" + java.util.UUID.randomUUID() + ".wav");
        try {
            Result r = wav(text, voice, rate, wav, cancelled, progress);
            if (cancelled.getAsBoolean() || r.frames <= 0) return 0;
            return Mp3Writer.fromWav(wav, mp3, tags, cancelled, null);
        } finally { wav.delete(); }
    }
}
