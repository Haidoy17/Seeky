package mz.bam.seeky.android;

import javafx.application.Platform;
import javafx.scene.control.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.*;

/**
 * Updates of Seeky for Windows, published together with the Android ones. entrega/windows/latest.json
 * is for versions before 5.108; since then the notice is entrega/windows/update.json, signed ({@link UpdateManifest}),
 * and a notice without the right signature is refused, never replaced by the old one. The package goes to
 * %LOCALAPPDATA%\Seeky\app\<version>; Seeky.exe starts the one named in current.txt, so Java is not downloaded again.
 * The version before is kept: if the new one does not open, {@link #guard} goes back to it.
 */
final class DeskUpdates {
    private DeskUpdates() {}
    static final String HOST = "raw.githubusercontent.com";
    /** With seeky.home set (tests), never the real versions of this computer. */
    static File apps() { String local = System.getProperty("seeky.home") != null ? null : System.getenv("LOCALAPPDATA"); File base = local != null ? new File(local, "Seeky") : DeskStore.home(); File f = new File(base, "app"); f.mkdirs(); return f; }
    static void check(DeskMain d, boolean manual) {
        try {
            if (!manual) { long last = Long.parseLong(d.store.get("update_check", "0")); if (System.currentTimeMillis() - last < 6 * 3600_000L) return; }
            d.store.put("update_check", String.valueOf(System.currentTimeMillis()));
            UpdateManifest m = UpdateManifest.verify(get(UpdateManifest.URL + "?t=" + System.currentTimeMillis() / 60000, 65536), UpdateManifest.KEYS);
            long highest = Math.max(DeskVersion.CODE, Long.parseLong(d.store.get("update_highest", "0")));
            if (m.code < highest) throw UpdateManifest.refused("é de uma versão mais antiga do que a já anunciada"); // an old notice shown again
            d.store.put("update_highest", String.valueOf(m.code));
            if (m.code <= DeskVersion.CODE) { if (manual) Platform.runLater(() -> DeskUi.info("O Seeky está actualizado", "Versão " + DeskMain.VERSION + ".")); return; }
            // 5.73: the size, and the download shown to the end, as on the phone
            Platform.runLater(() -> { if (DeskUi.confirm("Nova versão: Seeky " + m.name, m.notes + "\n\nTamanho: " + Rules.bytes(m.bytes) + ". Os seus dados mantêm-se. Actualizar agora?")) progress(d, m); });
        } catch (Exception e) { if (manual) Platform.runLater(() -> DeskUi.info("Não foi possível procurar actualizações", (e instanceof java.net.UnknownHostException || e instanceof java.net.SocketException || e instanceof java.net.SocketTimeoutException ? "Verifique a Internet." : e.getMessage() == null ? e.toString() : e.getMessage()))); }
    }
    /** 5.73 · Progress of the update: the bar, MB of MB, %, speed, time left, the step (descarregar, verificar, instalar) and Cancelar. */
    interface Step { void at(String step, long done, long total); }
    static void progress(DeskMain d, UpdateManifest m) {
        String name = m.name; long expected = m.bytes;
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
                install(m, watch, cancel::get);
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
    // ================================================================ instalar
    static final int MAX_FILES = 2000; static final long MAX_EXPANDED = 600L << 20;
    static final String LIST = "ficheiros.sha256", CURRENT = "current.txt", PREVIOUS = "anterior.txt";
    static File install(UpdateManifest m, Step watch, java.util.function.BooleanSupplier cancel) throws Exception {
        File down = new File(apps(), "descarregar"); down.mkdirs(); File zip = new File(down, m.name + ".zip");
        try {
            if (apps().getUsableSpace() < m.bytes * 4 + (20L << 20)) throw new IOException("Falta espaço no disco: são precisos " + Rules.bytes(m.bytes * 4 + (20L << 20)) + ".");
            download(m, zip, watch, cancel); return install(m, zip, watch, cancel);
        } finally { Files.deleteIfExists(zip.toPath()); }
    }
    /** Unpacks a package already on the disk. Until the last two steps nothing of the version in use is touched. */
    static File install(UpdateManifest m, File zip, Step watch, java.util.function.BooleanSupplier cancel) throws Exception {
        if (watch != null) watch.at("A verificar o pacote (SHA-256)…", m.bytes, m.bytes);
        if (zip.length() != m.bytes || !sha(zip).equals(m.sha256)) throw new IOException("O pacote descarregado não corresponde (SHA-256). Nada foi instalado.");
        File dir = new File(apps(), m.name), tmp = new File(apps(), m.name + ".partial"); deleteTree(tmp); if (!tmp.mkdirs()) throw new IOException("Não foi possível escrever na pasta das versões.");
        try {
            unpack(zip, tmp, watch, cancel);
            if (!new File(tmp, "seeky-desktop.jar").isFile()) throw new IOException("Pacote incompleto.");
            Files.write(new File(tmp, LIST).toPath(), list(tmp).getBytes(StandardCharsets.UTF_8)); Files.write(new File(tmp, "update.json").toPath(), m.source);
            if (cancel.getAsBoolean()) throw new IOException("Cancelado.");
            File aside = new File(apps(), m.name + ".antiga"); deleteTree(aside); if (dir.exists() && !dir.renameTo(aside)) throw new IOException("Esta versão já está a ser usada. Feche o Seeky e volte a abri-lo.");
            if (!tmp.renameTo(dir)) { aside.renameTo(dir); throw new IOException("Não foi possível instalar a actualização."); }
            deleteTree(aside);
        } catch (Exception e) { deleteTree(tmp); throw e; }
        String now = text(CURRENT); if (!now.isEmpty() && !now.equals(m.name)) write(PREVIOUS, now);
        write(CURRENT, m.name); return dir;
    }
    /** Only plain files with plain names, each once, and never more than a package of Seeky can have. */
    static void unpack(File zip, File to, Step watch, java.util.function.BooleanSupplier cancel) throws IOException {
        Path root = to.toPath().toAbsolutePath().normalize(); Set<String> seen = new HashSet<>(); long expanded = 0;
        try (ZipFile in = new ZipFile(zip, StandardCharsets.UTF_8)) {
            int all = in.size(), files = 0; if (all == 0 || all > MAX_FILES) throw new IOException("Pacote inválido.");
            for (Enumeration<? extends ZipEntry> list = in.entries(); list.hasMoreElements(); ) {
                if (cancel.getAsBoolean()) throw new IOException("Cancelado.");
                ZipEntry e = list.nextElement(); String name = e.getName(); if (watch != null) watch.at("A instalar (" + (++files) + " de " + all + " ficheiros)…", files, all);
                if (!safe(name) || !seen.add(name.toLowerCase(Locale.ROOT))) throw new IOException("Pacote inválido.");
                Path out = root.resolve(name).normalize(); if (!out.startsWith(root) || out.equals(root)) throw new IOException("Pacote inválido.");
                if (e.isDirectory()) { Files.createDirectories(out); continue; } Files.createDirectories(out.getParent());
                try (InputStream data = in.getInputStream(e); OutputStream o = Files.newOutputStream(out, StandardOpenOption.CREATE_NEW)) { byte[] buf = new byte[65536]; for (int n; (n = data.read(buf)) != -1; ) { expanded += n; if (expanded > MAX_EXPANDED) throw new IOException("Pacote demasiado grande."); o.write(buf, 0, n); } }
            }
        } catch (ZipException | IllegalArgumentException e) { throw new IOException("Pacote inválido."); }
    }
    static boolean safe(String name) {
        if (!name.matches("[A-Za-z0-9._+/-]{1,200}") || name.startsWith("/")) return false;
        for (String part : name.split("/")) if (part.isEmpty() || part.startsWith(".") || part.endsWith(".") || part.matches("(?i)(con|prn|aux|nul|com[0-9]|lpt[0-9])(\\..*)?")) return false;
        return true;
    }
    static String sha(File f) throws Exception { MessageDigest d = MessageDigest.getInstance("SHA-256"); try (InputStream in = new FileInputStream(f)) { byte[] buf = new byte[65536]; for (int n; (n = in.read(buf)) != -1; ) d.update(buf, 0, n); } return hex(d.digest()); }
    static String list(File dir) throws Exception { StringBuilder out = new StringBuilder(); List<Path> all = new ArrayList<>(); try (java.util.stream.Stream<Path> w = Files.walk(dir.toPath())) { w.filter(Files::isRegularFile).sorted().forEach(all::add); } for (Path p : all) out.append(sha(p.toFile())).append(' ').append(Files.size(p)).append(' ').append(dir.toPath().relativize(p).toString().replace('\\', '/')).append('\n'); return out.toString(); }
    /** Whether an installed version still has every file: quick (sizes) before opening, whole (SHA-256) after. Versions from before 5.108 have no list. */
    static boolean complete(File dir, boolean whole) {
        File list = new File(dir, LIST); if (!new File(dir, "seeky-desktop.jar").isFile()) return false; if (!list.isFile()) return true;
        try { for (String line : Files.readAllLines(list.toPath(), StandardCharsets.UTF_8)) { String[] p = line.split(" ", 3); if (p.length != 3 || !safe(p[2])) return false; File f = new File(dir, p[2]); if (!f.isFile() || f.length() != Long.parseLong(p[1]) || whole && !sha(f).equals(p[0])) return false; } return true; } catch (Exception e) { return false; }
    }
    static String text(String name) { try { File f = new File(apps(), name); String v = f.isFile() && f.length() < 64 ? new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8).trim() : ""; return v.matches("[0-9][0-9.]{0,20}") ? v : ""; } catch (IOException e) { return ""; } }
    static void write(String name, String value) throws IOException {
        File to = new File(apps(), name), part = new File(apps(), name + ".part"); try (FileOutputStream o = new FileOutputStream(part)) { o.write(value.getBytes(StandardCharsets.UTF_8)); o.getFD().sync(); }
        try { Files.move(part.toPath(), to.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); } catch (AtomicMoveNotSupportedException e) { Files.move(part.toPath(), to.toPath(), StandardCopyOption.REPLACE_EXISTING); }
    }

    // ================================================================ arrancar
    /** The folder this Seeky runs from when it came by an update, otherwise {@code null} (the one of the installer). */
    static File running() { try { File f = new File(DeskUpdates.class.getProtectionDomain().getCodeSource().getLocation().toURI()).getCanonicalFile(); File dir = f.isFile() ? f.getParentFile() : null; return dir != null && dir.getParentFile().equals(apps().getCanonicalFile()) ? dir : null; } catch (Exception e) { return null; } }
    /**
     * Before the window opens: a version with files missing, or that began three times and never managed to open, gives
     * its place to the one before (or to the one of the installer). {@code true} when Seeky must start again.
     */
    static boolean guard(File dir) {
        if (dir == null) return false;
        try {
            File mark = new File(apps(), "a-abrir.txt"); String[] seen = mark.isFile() && mark.length() < 64 ? new String(Files.readAllBytes(mark.toPath()), StandardCharsets.UTF_8).split(" ") : new String[0];
            int tries = seen.length == 2 && seen[0].equals(dir.getName()) && seen[1].matches("[0-9]{1,3}") ? Integer.parseInt(seen[1]) : 0;
            if (tries < 3 && complete(dir, false)) { write("a-abrir.txt", dir.getName() + " " + (tries + 1)); return false; }
            back(dir); mark.delete(); return true;
        } catch (Exception e) { return false; }
    }
    static void back(File bad) throws IOException {
        if (!text(CURRENT).equals(bad.getName())) return; String before = text(PREVIOUS);
        if (!before.isEmpty() && !before.equals(bad.getName()) && complete(new File(apps(), before), true)) write(CURRENT, before); else Files.deleteIfExists(new File(apps(), CURRENT).toPath());
        write("recusada.txt", bad.getName());
    }
    /** The window is open: this version works. Checks it whole, and takes away the versions that are neither this one nor the one before. */
    static void opened(DeskMain d) {
        File dir = running(); new File(apps(), "a-abrir.txt").delete(); String refused = text("recusada.txt");
        if (!refused.isEmpty()) { new File(apps(), "recusada.txt").delete(); Platform.runLater(() -> DeskUi.info("O Seeky " + refused + " não abriu", "Voltou a ficar a versão " + DeskVersion.NAME + ". Os seus dados não mudaram. Pode tentar actualizar de novo em Definições → Actualizações.")); }
        if (dir == null) return;
        if (!complete(dir, true)) { try { back(dir); } catch (IOException e) { DeskMain.log("actualização", e); } Platform.runLater(() -> DeskUi.info("Ficheiros do Seeky alterados", "Um ficheiro desta versão não está como foi instalado. Feche e volte a abrir o Seeky: abre a versão anterior, e pode actualizar de novo.")); return; }
        tidy(dir.getName());
    }
    static void tidy(String now) {
        String before = text(PREVIOUS); File[] all = apps().listFiles(); if (all == null) return;
        for (File f : all) { String n = f.getName(); if (!f.isDirectory() || n.equals(now) || n.equals(before) || n.equals(text(CURRENT))) continue; if (n.matches("[0-9]+(\\.[0-9]+){1,3}(\\.partial|\\.antiga)?") && (n.endsWith(".partial") || n.endsWith(".antiga") || new File(f, "seeky-desktop.jar").isFile())) deleteTree(f); }
    }
    /** The package, in 64 KB pieces, straight to the disk. */
    static void download(UpdateManifest m, File to, Step watch, java.util.function.BooleanSupplier cancel) throws IOException {
        URL u = new URL(m.url); if (!"https".equals(u.getProtocol()) || !HOST.equals(u.getHost())) throw new IOException("Ligação de actualização recusada.");
        HttpURLConnection c = (HttpURLConnection) u.openConnection(); c.setInstanceFollowRedirects(false); c.setUseCaches(false); c.setConnectTimeout(15000); c.setReadTimeout(60000); c.setRequestProperty("User-Agent", "Seeky-Desktop");
        try {
            if (c.getResponseCode() != 200) throw new IOException("O servidor respondeu " + c.getResponseCode() + ".");
            try (InputStream in = c.getInputStream(); OutputStream out = new FileOutputStream(to)) { read(in, out, m.bytes, watch, cancel); }
        } finally { c.disconnect(); }
    }
    static void read(InputStream in, OutputStream out, long total, Step watch, java.util.function.BooleanSupplier cancel) throws IOException {
        byte[] buf = new byte[65536]; long done = 0; if (watch != null) watch.at("A descarregar a actualização…", 0, total);
        for (int n; (n = in.read(buf)) != -1; ) {
            if (cancel.getAsBoolean()) throw new IOException("Cancelado.");
            done += n; if (done > total) throw new IOException("O pacote é maior do que o anunciado."); out.write(buf, 0, n);
            if (watch != null) watch.at("A descarregar a actualização…", done, total);
        }
        if (done != total) throw new IOException("A ligação caiu a meio. Tente de novo.");
    }
    static String hex(byte[] b) { StringBuilder s = new StringBuilder(); for (byte x : b) s.append(String.format("%02x", x)); return s.toString(); }
    static void deleteTree(File f) { File[] k = f.listFiles(); if (k != null) for (File x : k) deleteTree(x); f.delete(); }
}
