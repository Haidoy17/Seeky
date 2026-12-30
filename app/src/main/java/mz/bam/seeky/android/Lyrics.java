package mz.bam.seeky.android;

import android.content.Context;
import android.net.Uri;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Letras das músicas, procuradas por esta ordem: letra guardada ou editada no Seeky, ficheiro
 * .lrc/.txt com o mesmo nome ao lado da música, letra incorporada no ficheiro (ID3 USLT, FLAC
 * LYRICS, MP4 ©lyr) e, se permitido, LRCLIB e Lyrics.ovh na internet (só envia título, artista,
 * álbum e duração). O que não for encontrado pode ser transcrito pela IA (TranscribeWork). O
 * resultado fica guardado no telefone.
 */
final class Lyrics extends LyricsCore {
    private Lyrics() {}

    static boolean online(Context c) { return c.getSharedPreferences("lyrics", 0).getBoolean("online", true); }
    static void setOnline(Context c, boolean on) { c.getSharedPreferences("lyrics", 0).edit().putBoolean("online", on).apply(); }

    // ---- cache ----

    static File dir(Context c) { File d = new File(c.getFilesDir(), "lyrics"); d.mkdirs(); return d; }

    static String key(String uri) {
        try {
            byte[] h = MessageDigest.getInstance("SHA-1").digest(uri.getBytes(StandardCharsets.UTF_8));
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < 12; i++) b.append(String.format(Locale.ROOT, "%02x", h[i] & 255));
            return b.toString();
        } catch (Exception e) { return Integer.toHexString(uri.hashCode()); }
    }

    static void store(Context c, String uri, String text, String source) {
        try (Writer w = new OutputStreamWriter(new FileOutputStream(new File(dir(c), key(uri) + ".lrc")), StandardCharsets.UTF_8)) { w.write("[re:" + source + "]\n" + text); }
        catch (IOException ignored) {}
        new File(dir(c), key(uri) + ".none").delete();
    }

    static Result cached(Context c, String uri) {
        File f = new File(dir(c), key(uri) + ".lrc");
        if (!f.isFile()) return null;
        try {
            String text = new String(java.nio.file.Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
            String source = "Seeky";
            Matcher m = Pattern.compile("^\\[re:([^\\]]*)\\]\\n").matcher(text);
            if (m.find()) { source = m.group(1); text = text.substring(m.end()); }
            return result(text, source);
        } catch (IOException e) { return null; }
    }

    static void forget(Context c, String uri) {
        new File(dir(c), key(uri) + ".lrc").delete();
        new File(dir(c), key(uri) + ".none").delete();
    }

    // ---- procura ----

    static Result find(Context c, Uri uri, String title, String artist, String album, long durationMs, boolean allowOnline) { return find(c, uri, title, artist, album, durationMs, allowOnline, null); }
    /**
     * Guardada → .lrc ao lado → incorporada → internet (várias tentativas com o nome limpo; só aceita
     * resultados com título, artista e duração coerentes). Pregações, aulas e notas de voz não são
     * procuradas como músicas: ficam para a transcrição automática.
     */
    static Result find(Context c, Uri uri, String title, String artist, String album, long durationMs, boolean allowOnline, String file) {
        Result r = cached(c, uri.toString());
        if (r != null) return r;
        String side = sidecar(uri);
        if (side != null) return result(side, "Ficheiro LRC");
        String embedded = embedded(c, uri);
        if (embedded != null && !embedded.trim().isEmpty()) return result(embedded, "Incorporada no ficheiro");
        File none = new File(dir(c), key(uri.toString()) + ".none");
        boolean nameless = (title == null || title.trim().isEmpty()) && (file == null || file.trim().isEmpty());
        if (!allowOnline || nameless || LyricsText.speech(title, file, durationMs) || (none.isFile() && System.currentTimeMillis() - none.lastModified() < 7 * 86400000L)) return new Result();
        try {
            Result net = online(title, artist, album, durationMs, file);
            if (net.found()) { store(c, uri.toString(), net.isSynced() ? lrcText(net) : net.text, net.source); return net; }
            try { none.createNewFile(); none.setLastModified(System.currentTimeMillis()); } catch (IOException ignored) {}
        } catch (Exception ignored) {}
        return new Result();
    }
    /** Procurado já e não encontrado na internet (nos últimos 7 dias). */
    static boolean missing(Context c, String uri) { File none = new File(dir(c), key(uri) + ".none"); return none.isFile() && System.currentTimeMillis() - none.lastModified() < 7 * 86400000L; }

    /** Ficheiro .lrc (ou .txt) com o mesmo nome ao lado da música. */
    static String sidecar(Uri uri) { return "file".equals(uri.getScheme()) && uri.getPath() != null ? sidecar(uri.getPath()) : null; }

    // ---- letra incorporada ----

    static String embedded(Context c, Uri uri) {
        try (InputStream in = c.getContentResolver().openInputStream(uri)) { return in == null ? null : embedded(in); }
        catch (Exception e) { return null; }
    }
}
