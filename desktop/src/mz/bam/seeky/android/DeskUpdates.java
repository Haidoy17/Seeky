package mz.bam.seeky.android;

import javafx.application.Platform;
import javafx.scene.control.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.zip.*;
import org.json.JSONObject;

/**
 * Updates of Seeky for Windows, published together with the Android ones. entrega/windows/latest.json
 * names the version, the application package (a few MB) and its SHA-256. The package goes to
 * %LOCALAPPDATA%\Seeky\app\<version>; Seeky.exe starts the newest valid one, so Java is not downloaded again.
 */
final class DeskUpdates {
    private DeskUpdates() {}
    static final String MANIFEST = "https://raw.githubusercontent.com/Haidoy17/Seeky/main/entrega/windows/latest.json";
    static final String HOST = "raw.githubusercontent.com";
    static File apps() { String local = System.getenv("LOCALAPPDATA"); File base = local != null ? new File(local, "Seeky") : DeskStore.home(); File f = new File(base, "app"); f.mkdirs(); return f; }
    static void check(DeskMain d, boolean manual) {
        try {
            if (!manual) { long last = Long.parseLong(d.store.get("update_check", "0")); if (System.currentTimeMillis() - last < 6 * 3600_000L) return; }
            d.store.put("update_check", String.valueOf(System.currentTimeMillis()));
            JSONObject m = new JSONObject(new String(get(MANIFEST + "?t=" + System.currentTimeMillis() / 60000, 65536), StandardCharsets.UTF_8));
            long code = m.getLong("versionCode"); String name = m.getString("versionName"), url = m.getString("app"), sha = m.getString("sha256").toLowerCase();
            if (code <= DeskVersion.CODE) { if (manual) Platform.runLater(() -> DeskUi.info("O Seeky está actualizado", "Versão " + DeskMain.VERSION + ".")); return; }
            long bytes = m.optLong("bytes", 0); // 5.73: the size, and the download shown to the end, as on the phone
            Platform.runLater(() -> { if (DeskUi.confirm("Nova versão: Seeky " + name, m.optString("notes", "") + "\n\nTamanho: " + (bytes > 0 ? Rules.bytes(bytes) : "alguns MB") + ". Os seus dados mantêm-se. Actualizar agora?")) progress(d, name, url, sha, bytes); });
        } catch (Exception e) { if (manual) Platform.runLater(() -> DeskUi.info("Não foi possível procurar actualizações", "Verifique a Internet. (" + e.getMessage() + ")")); }
    }
    /** 5.73 · Progress of the update: the bar, MB of MB, %, speed, time left, the step (descarregar, verificar, instalar) and Cancelar. */
    interface Step { void at(String step, long done, long total); }
    static void progress(DeskMain d, String name, String url, String sha, long expected) {
        Dialog<ButtonType> dlg = new Dialog<>(); dlg.setTitle("Seeky"); dlg.setHeaderText("A actualizar para o Seeky " + name); DeskUi.style(dlg.getDialogPane());
        ProgressBar bar = new ProgressBar(0); bar.setPrefWidth(460); bar.setMaxWidth(Double.MAX_VALUE);
        Label step = DeskUi.heading("A ligar…"), detail = DeskUi.muted(expected > 0 ? "0 B de " + Rules.bytes(expected) : "");
        dlg.getDialogPane().setContent(new javafx.scene.layout.VBox(10, step, bar, detail)); ButtonType stop = new ButtonType("Cancelar", ButtonBar.ButtonData.CANCEL_CLOSE); dlg.getDialogPane().getButtonTypes().add(stop);
        java.util.concurrent.atomic.AtomicBoolean cancel = new java.util.concurrent.atomic.AtomicBoolean(); dlg.setOnCloseRequest(e -> cancel.set(true));
        long started = System.currentTimeMillis(); long[] shown = {0};
        Step watch = (what, done, total) -> {
            long now = System.currentTimeMillis(); if (now - shown[0] < 150 && done < total) return; shown[0] = now;
            long secs = Math.max(1, (now - started) / 1000), speed = done / secs, left = speed > 0 && total > done ? (total - done) / speed : 0;
            String text = Rules.bytes(done) + " de " + Rules.bytes(total) + " · " + (total > 0 ? done * 100 / total : 0) + "%" + (what.startsWith("A descarregar") && done < total ? " · " + Rules.bytes(speed) + "/s" + (left > 0 ? " · faltam " + (left >= 60 ? left / 60 + " min " + left % 60 + " s" : left + " s") : "") : "");
            Platform.runLater(() -> { step.setText(what); bar.setProgress(total > 0 ? (double) done / total : -1); detail.setText(text); });
        };
        d.worker.execute(() -> {
            try {
                install(name, url, sha, expected, watch, cancel::get);
                Platform.runLater(() -> { dlg.setResult(ButtonType.OK); dlg.close(); ready(d, name); });
            } catch (Exception e) {
                Platform.runLater(() -> { dlg.setResult(ButtonType.CANCEL); dlg.close(); if (cancel.get()) d.status("Actualização cancelada. Nada foi instalado."); else DeskUi.info("Não foi possível actualizar", (e.getMessage() == null ? e.toString() : e.getMessage()) + "\n\nNada foi instalado; o Seeky continua na versão " + DeskMain.VERSION + "."); });
            }
        });
        dlg.show();
    }
    /** 5.55: "Actualização pronta" in the Seeky style, with Reiniciar agora (the new version opens by itself). */
    static void ready(DeskMain d, String name) {
        Alert a = new Alert(Alert.AlertType.NONE, "A versão " + name + " já está no computador. Os seus dados ficam como estão.", new ButtonType("Reiniciar agora", ButtonBar.ButtonData.OK_DONE), new ButtonType("Mais tarde", ButtonBar.ButtonData.CANCEL_CLOSE));
        a.setTitle("Seeky"); a.setHeaderText("Actualização pronta · Seeky " + name); DeskUi.style(a.getDialogPane());
        a.showAndWait().filter(b -> b.getButtonData() == ButtonBar.ButtonData.OK_DONE).ifPresent(b -> restart(d));
    }
    /** The Seeky.exe this window was started from (the launcher passes it), or the usual install place. */
    static File launcher() {
        String given = System.getProperty("seeky.launcher", ""); if (!given.isEmpty() && new File(given).isFile()) return new File(given);
        String local = System.getenv("LOCALAPPDATA"); File exe = local == null ? null : new File(local, "Programs\\Seeky\\Seeky.exe");
        return exe != null && exe.isFile() ? exe : null;
    }
    /**
     * Opens Seeky again after this one has closed. 5.57: the new Seeky is started at once with "--after=<this process>"
     * and waits until this one has really gone before opening (before, a fixed 2-second wait sometimes let the new one
     * find the old one still running, hand itself over to it and close: nothing opened).
     */
    static void restart(DeskMain d) {
        File exe = launcher();
        if (exe == null) { d.status("Feche e volte a abrir o Seeky para usar a nova versão."); return; }
        try {
            ProcessBuilder pb = new ProcessBuilder(exe.getAbsolutePath(), "--after=" + ProcessHandle.current().pid());
            pb.directory(exe.getParentFile()); pb.redirectOutput(ProcessBuilder.Redirect.DISCARD); pb.redirectError(ProcessBuilder.Redirect.DISCARD); pb.redirectInput(ProcessBuilder.Redirect.from(new File("NUL")));
            pb.start();
        } catch (IOException e) { d.status("Feche e volte a abrir o Seeky para usar a nova versão."); return; }
        d.quit();
    }
    /** "--after=<pid>": waits (at most 60 s) for that Seeky to close. */
    static void waitFor(String[] args) {
        for (String a : args) if (a.startsWith("--after=")) {
            try { long pid = Long.parseLong(a.substring(8)); ProcessHandle.of(pid).ifPresent(h -> { try { h.onExit().get(60, java.util.concurrent.TimeUnit.SECONDS); } catch (Exception ignored) {} }); } catch (NumberFormatException ignored) {}
        }
    }
    static byte[] get(String url, int max) throws IOException {
        URL u = new URL(url); if (!"https".equals(u.getProtocol()) || !HOST.equals(u.getHost())) throw new IOException("Ligação de actualização recusada.");
        HttpURLConnection c = (HttpURLConnection) u.openConnection(); c.setInstanceFollowRedirects(false); c.setUseCaches(false); c.setConnectTimeout(15000); c.setReadTimeout(60000); c.setRequestProperty("User-Agent", "Seeky-Desktop");
        if (c.getResponseCode() != 200) throw new IOException("O servidor respondeu " + c.getResponseCode() + ".");
        try (InputStream in = c.getInputStream()) { return ContentText.read(in, max); }
    }
    static File install(String name, String url, String sha) throws Exception { return install(name, url, sha, 0, null, () -> false); }
    /** Downloads the package piece by piece (to show how far it is), checks it, unpacks it; {@code cancel} stops it with nothing installed. */
    static File install(String name, String url, String sha, long expected, Step watch, java.util.function.BooleanSupplier cancel) throws Exception {
        if (!name.matches("[0-9][0-9.]{0,20}")) throw new IOException("Versão inválida.");
        byte[] zip = download(url, 200 << 20, expected, watch, cancel);
        if (watch != null) watch.at("A verificar o pacote (SHA-256)…", zip.length, zip.length);
        String hash = hex(MessageDigest.getInstance("SHA-256").digest(zip)); if (!hash.equals(sha)) throw new IOException("O pacote descarregado não corresponde (SHA-256). Nada foi instalado.");
        File dir = new File(apps(), name), tmp = new File(apps(), name + ".partial"); deleteTree(tmp); tmp.mkdirs();
        int files = 0, all = 0; try (ZipInputStream count = new ZipInputStream(new ByteArrayInputStream(zip))) { while (count.getNextEntry() != null) all++; }
        try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(zip))) {
            for (ZipEntry e; (e = in.getNextEntry()) != null; ) {
                if (cancel.getAsBoolean()) { deleteTree(tmp); throw new IOException("Cancelado."); }
                if (watch != null) watch.at("A instalar (" + (++files) + " de " + all + " ficheiros)…", files, all);
                Path out = tmp.toPath().resolve(e.getName()).normalize(); if (!out.startsWith(tmp.toPath())) throw new IOException("Pacote inválido.");
                if (e.isDirectory()) Files.createDirectories(out); else { Files.createDirectories(out.getParent()); Files.copy(in, out, StandardCopyOption.REPLACE_EXISTING); }
            }
        }
        if (!new File(tmp, "seeky-desktop.jar").isFile()) throw new IOException("Pacote incompleto.");
        deleteTree(dir); if (!tmp.renameTo(dir)) throw new IOException("Não foi possível instalar a actualização.");
        Files.write(new File(apps(), "current.txt").toPath(), name.getBytes(StandardCharsets.UTF_8));
        return dir;
    }
    /** The package, read in 64 KB pieces with the size from the server (or latest.json). */
    static byte[] download(String url, int max, long expected, Step watch, java.util.function.BooleanSupplier cancel) throws IOException {
        URL u = new URL(url); if (!"https".equals(u.getProtocol()) || !HOST.equals(u.getHost())) throw new IOException("Ligação de actualização recusada.");
        HttpURLConnection c = (HttpURLConnection) u.openConnection(); c.setInstanceFollowRedirects(false); c.setUseCaches(false); c.setConnectTimeout(15000); c.setReadTimeout(60000); c.setRequestProperty("User-Agent", "Seeky-Desktop");
        if (c.getResponseCode() != 200) throw new IOException("O servidor respondeu " + c.getResponseCode() + ".");
        long total = c.getContentLengthLong() > 0 ? c.getContentLengthLong() : expected; if (total > max) throw new IOException("Pacote demasiado grande.");
        try (InputStream in = c.getInputStream()) { return read(in, total, max, watch, cancel); } finally { c.disconnect(); }
    }
    static byte[] read(InputStream in, long total, int max, Step watch, java.util.function.BooleanSupplier cancel) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream((int) Math.max(1 << 16, Math.min(total, max)));
        byte[] buf = new byte[65536]; long done = 0; if (watch != null) watch.at("A descarregar a actualização…", 0, total);
        for (int n; (n = in.read(buf)) != -1; ) {
            if (cancel.getAsBoolean()) throw new IOException("Cancelado.");
            out.write(buf, 0, n); done += n; if (done > max) throw new IOException("Pacote demasiado grande.");
            if (watch != null) watch.at("A descarregar a actualização…", done, Math.max(total, done));
        }
        return out.toByteArray();
    }
    static String hex(byte[] b) { StringBuilder s = new StringBuilder(); for (byte x : b) s.append(String.format("%02x", x)); return s.toString(); }
    static void deleteTree(File f) { File[] k = f.listFiles(); if (k != null) for (File x : k) deleteTree(x); f.delete(); }
}
