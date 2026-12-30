package mz.bam.seeky.android;

import javafx.application.Platform;
import javafx.embed.swing.SwingFXUtils;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.canvas.*;
import javafx.scene.image.*;
import javafx.scene.layout.*;
import javafx.scene.paint.*;
import javafx.scene.shape.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;
import javax.imageio.ImageIO;

/**
 * 5.103 · As capas das músicas no computador: a imagem dentro do ficheiro ou a que está na pasta do álbum, guardada em
 * %APPDATA%\Seeky\capas-musica para abrir depressa. Também o disco de vinil para músicas sem capa, como no telemóvel.
 */
final class DeskArt {
    private DeskArt() {}
    static final ExecutorService WORK = Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "seeky-capas-musica"); t.setDaemon(true); t.setPriority(Thread.MIN_PRIORITY + 1); return t; });
    static final int SIDE = 720;
    static final Map<String, javafx.scene.image.Image> MEMORY = Collections.synchronizedMap(new LinkedHashMap<String, javafx.scene.image.Image>(64, .75f, true) { protected boolean removeEldestEntry(Map.Entry<String, javafx.scene.image.Image> e) { return size() > 250; } });
    /** Ficheiros sem capa, para não os voltar a abrir a cada passagem da lista. */
    static final Set<String> NONE = ConcurrentHashMap.newKeySet();
    static final String[] BESIDE = {"cover", "folder", "front", "album", "capa", "albumart", "albumartsmall"};

    /** A capa em JPEG (até 720 px), ou null quando a música não tem nenhuma. */
    static File file(File song) { String key = DeskCovers.key(song); synchronized (LOCKS[(key.hashCode() & 0x7fffffff) % LOCKS.length]) { return file(song, key); } }
    /** A lista e o leitor podem pedir a mesma capa ao mesmo tempo: só um a prepara. */
    private static final Object[] LOCKS = new Object[16]; static { for (int i = 0; i < LOCKS.length; i++) LOCKS[i] = new Object(); }
    private static File file(File song, String key) {
        File dir = DeskStore.folder("capas-musica"), jpg = new File(dir, key + ".jpg"), no = new File(dir, key + ".none");
        if (jpg.isFile()) return jpg;
        if (no.isFile() && System.currentTimeMillis() - no.lastModified() < 30L * 86400000L) return null;
        try {
            byte[] raw = DeskTags.picture(song); BufferedImage img = raw == null ? null : decode(raw);
            if (img == null) { File near = beside(song); if (near != null) img = decode(java.nio.file.Files.readAllBytes(near.toPath())); }
            if (img != null) {
                double k = Math.min(1, SIDE / (double) Math.min(img.getWidth(), img.getHeight())); int w = Math.max(1, (int) Math.round(img.getWidth() * k)), h = Math.max(1, (int) Math.round(img.getHeight() * k));
                BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB); Graphics2D g = out.createGraphics(); g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC); g.setColor(java.awt.Color.WHITE); g.fillRect(0, 0, w, h); g.drawImage(img, 0, 0, w, h, null); g.dispose();
                File part = new File(dir, key + ".part"); if (ImageIO.write(out, "jpg", part) && part.renameTo(jpg)) return jpg;
            } else { no.createNewFile(); no.setLastModified(System.currentTimeMillis()); }
        } catch (Exception | OutOfMemoryError ignored) {}
        return null;
    }
    static BufferedImage decode(byte[] raw) {
        try { BufferedImage b = ImageIO.read(new ByteArrayInputStream(raw)); if (b != null) return b; } catch (Exception ignored) {}
        try { javafx.scene.image.Image i = new javafx.scene.image.Image(new ByteArrayInputStream(raw)); return i.isError() || i.getWidth() < 1 ? null : SwingFXUtils.fromFXImage(i, null); } catch (Exception e) { return null; }
    }
    /** cover.jpg, folder.jpg… na pasta da música. */
    static File beside(File song) {
        File dir = song.getParentFile(); if (dir == null) return null;
        for (String n : BESIDE) for (String e : new String[]{".jpg", ".jpeg", ".png"}) { File f = new File(dir, n + e); if (f.isFile() && f.length() < 20 << 20) return f; f = new File(dir, Character.toUpperCase(n.charAt(0)) + n.substring(1) + e); if (f.isFile() && f.length() < 20 << 20) return f; }
        return null;
    }
    /**
     * Procura a capa em segundo plano (a primeira que existir entre estas músicas) e entrega-a no ecrã, já com o tamanho
     * pedido; null quando não há. O que já saiu do ecrã é saltado.
     */
    static void load(java.util.List<String> songs, int px, BooleanSupplier still, Consumer<javafx.scene.image.Image> done) {
        boolean all = true;
        for (String s : songs) { javafx.scene.image.Image i = MEMORY.get(px + "|" + s); if (i != null) { done.accept(i); return; } all &= NONE.contains(s); }
        if (all) { done.accept(null); return; }
        WORK.execute(() -> {
            if (!still.getAsBoolean()) return; javafx.scene.image.Image found = null;
            for (String s : songs) {
                File f = new File(s), jpg = f.isFile() ? file(f) : null; if (jpg == null) { NONE.add(s); continue; }
                found = sized(jpg, px); if (found != null) { if (px <= 300) MEMORY.put(px + "|" + s, found); break; }
            }
            javafx.scene.image.Image image = found; Platform.runLater(() -> { if (still.getAsBoolean()) done.accept(image); });
        });
    }
    /** O lado mais curto fica com {@code px} pontos, para se poder cortar em quadrado sem perder nitidez. */
    static javafx.scene.image.Image sized(File jpg, int px) {
        if (px < 1) return null;
        try {
            BufferedImage b = ImageIO.read(jpg); if (b == null) return null; b = trimmed(b); double k = Math.min(1, px / (double) Math.min(b.getWidth(), b.getHeight()));
            for (; k < .5; k *= 2) b = scale(b, .5); // por metades: sem serrilhado
            return SwingFXUtils.toFXImage(k < 1 ? scale(b, k) : b, null);
        } catch (Exception | OutOfMemoryError e) { return null; }
    }
    /**
     * 5.103.1: as capas tiradas de vídeos trazem barras lisas em cima e em baixo (ou dos lados) para ficarem quadradas.
     * Corta-as quando são mesmo barras: iguais dos dois lados, de uma só cor e com a imagem a começar numa linha direita.
     */
    static BufferedImage trimmed(BufferedImage b) {
        int w = b.getWidth(), h = b.getHeight(), y = bar(b, true), x = y > 0 ? 0 : bar(b, false); return y + x == 0 ? b : b.getSubimage(x, y, w - 2 * x, h - 2 * y);
    }
    private static int at(BufferedImage b, boolean rows, int line, int i) { return rows ? b.getRGB(i, line) : b.getRGB(line, i); }
    private static boolean near(int a, int b) { return Math.abs((a >> 16 & 255) - (b >> 16 & 255)) < 20 && Math.abs((a >> 8 & 255) - (b >> 8 & 255)) < 20 && Math.abs((a & 255) - (b & 255)) < 20; }
    /** Quantos pontos desta linha têm a cor {@code c} (0 a 1). */
    private static double same(BufferedImage b, boolean rows, int line, int c) { int n = rows ? b.getWidth() : b.getHeight(), k = 0, all = 0; for (int i = 0; i < n; i += 3, all++) if (near(at(b, rows, line, i), c)) k++; return k / (double) all; }
    private static int bar(BufferedImage b, boolean rows) {
        int n = rows ? b.getHeight() : b.getWidth(), c = at(b, rows, 0, 0), first = 0, last = 0; if (n < 60) return 0;
        while (first < n * .3 && same(b, rows, first, c) > .985) first++; while (last < n * .3 && same(b, rows, n - 1 - last, c) > .985) last++;
        if (Math.min(first, last) < n * .03 || first >= n * .3 || last >= n * .3 || Math.abs(first - last) > Math.max(3, n * .015)) return 0;
        int cut = Math.max(first, last) + 2; return same(b, rows, cut, c) < .4 && same(b, rows, n - 1 - cut, c) < .4 ? cut : 0;
    }
    static BufferedImage scale(BufferedImage b, double k) {
        int w = Math.max(1, (int) Math.round(b.getWidth() * k)), h = Math.max(1, (int) Math.round(b.getHeight() * k)); BufferedImage o = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB); Graphics2D g = o.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR); g.drawImage(b, 0, 0, w, h, null); g.dispose(); return o;
    }

    /** As pastas mudaram: volta a procurar as capas que faltavam. */
    static void forget() { NONE.clear(); }
    /** Quadro quadrado (ou redondo) que mostra um ícone até chegar a capa. */
    static final class Thumb extends StackPane {
        final ImageView image = new ImageView(); final StackPane icon = new StackPane(), playing = new StackPane(); final double size; volatile String wanted = ""; String symbol = "";
        Thumb(double size, double arc) {
            this.size = size; setMinSize(size, size); setPrefSize(size, size); setMaxSize(size, size); getStyleClass().add("cover-thumb");
            javafx.scene.shape.Rectangle clip = new javafx.scene.shape.Rectangle(size, size); clip.setArcWidth(arc); clip.setArcHeight(arc); setClip(clip);
            image.setFitWidth(size); image.setFitHeight(size); image.setSmooth(true); playing.getStyleClass().add("cover-playing"); playing.getChildren().add(DeskUi.icon("play", size * .42)); playing.setVisible(false); getChildren().addAll(icon, image, playing);
        }
        void show(java.util.List<String> songs, String symbol) {
            if (!symbol.equals(this.symbol)) { this.symbol = symbol; icon.getChildren().setAll(DeskUi.icon(symbol, size * .42)); }
            String key = String.join("\n", songs); if (key.equals(wanted) && image.getImage() != null) return;
            wanted = key; image.setImage(null); if (!songs.isEmpty()) load(songs, (int) Math.max(48, Math.min(260, Math.round(size * 2))), () -> key.equals(wanted), i -> { if (key.equals(wanted)) square(image, i); });
        }
    }
    static void square(ImageView v, javafx.scene.image.Image i) {
        v.setImage(i); if (i == null) return; double s = Math.min(i.getWidth(), i.getHeight()); v.setViewport(new Rectangle2D((i.getWidth() - s) / 2, (i.getHeight() - s) / 2, s, s));
    }

    // ---------------------------------------------------------------- leitor
    static final float FEATHER = .16f;
    /** A capa inteira, com os lados a desaparecer no fundo (a mesma parte que no telemóvel). */
    static WritableImage feathered(javafx.scene.image.Image src) {
        int w = (int) src.getWidth(), h = (int) src.getHeight(), edge = Math.max(1, Math.round(Math.min(w, h) * FEATHER)); int[] px = new int[w * h];
        src.getPixelReader().getPixels(0, 0, w, h, PixelFormat.getIntArgbInstance(), px, 0, w); float[] fx = ramp(w, edge);
        for (int y = 0, i = 0; y < h; y++) for (int x = 0; x < w; x++, i++) px[i] = Math.round((px[i] >>> 24) * fx[x]) << 24 | px[i] & 0xffffff;
        WritableImage out = new WritableImage(w, h); out.getPixelWriter().setPixels(0, 0, w, h, PixelFormat.getIntArgbInstance(), px, 0, w); return out;
    }
    /** Em cima e em baixo, a capa e as cores à volta dela desaparecem juntas. */
    static LinearGradient upright() { Stop[] s = new Stop[10]; for (int i = 0; i < 5; i++) { double t = i / 4.0, a = t * t * (3 - 2 * t); s[i] = new Stop(FEATHER * t, javafx.scene.paint.Color.gray(0, a)); s[9 - i] = new Stop(1 - FEATHER * t, javafx.scene.paint.Color.gray(0, a)); } return new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE, s); }
    static float[] ramp(int n, int edge) { float[] f = new float[n]; for (int i = 0; i < n; i++) { float t = Math.min(1, Math.min(i + .5f, n - i - .5f) / edge); f[i] = t * t * (3 - 2 * t); } return f; }
    /**
     * As cores da capa a continuar para lá das bordas dela, muito desfocadas, até se perderem no fundo: é o que faz a
     * imagem encher o leitor sem se ver o quadrado. {@code side} é o que sobra de cada lado, em larguras da capa.
     */
    static WritableImage halo(javafx.scene.image.Image src, double side) {
        int n = 64, sw = (int) src.getWidth(), sh = (int) src.getHeight(); PixelReader r = src.getPixelReader(); float[][] c = new float[3][n * n];
        for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) {
            int cr = 0, cg = 0, cb = 0;
            for (int k = 0; k < 9; k++) { double u = ((x + (k % 3 + .5) / 3) / n) * (1 + 2 * side) - side, v = (y + (k / 3 + .5) / 3) / n; int p = r.getArgb((int) Math.max(sw * .02, Math.min(sw * .98 - 1, u * sw)), Math.min(sh - 1, (int) (v * sh))); cr += p >> 16 & 255; cg += p >> 8 & 255; cb += p & 255; }
            c[0][y * n + x] = cr / 9f; c[1][y * n + x] = cg / 9f; c[2][y * n + x] = cb / 9f;
        }
        for (float[] a : c) for (int pass = 0; pass < 3; pass++) { blur(a, n, 2, 1, n); blur(a, n, 2, n, 1); }
        float[] fx = ramp(n, Math.max(1, (int) Math.round(n * Math.max(FEATHER, side / (1 + 2 * side) * 1.15))));
        WritableImage out = new WritableImage(n, n); PixelWriter w = out.getPixelWriter();
        for (int i = 0; i < n * n; i++) w.setArgb(i % n, i / n, Math.round(255 * fx[i % n]) << 24 | Math.round(c[0][i]) << 16 | Math.round(c[1][i]) << 8 | Math.round(c[2][i]));
        return out;
    }
    static void blur(float[] a, int n, int radius, int step, int line) {
        float[] o = new float[n]; for (int l = 0; l < n; l++) { for (int i = 0; i < n; i++) { float s = 0; for (int k = -radius; k <= radius; k++) s += a[l * line + Math.max(0, Math.min(n - 1, i + k)) * step]; o[i] = s / (2 * radius + 1); } for (int i = 0; i < n; i++) a[l * line + i * step] = o[i]; }
    }
    static double luminance(int c) { double t = 0; double[] k = {.2126, .7152, .0722}; for (int i = 0; i < 3; i++) { double v = (c >> 16 - 8 * i & 255) / 255.0; t += k[i] * (v <= .04045 ? v / 12.92 : Math.pow((v + .055) / 1.055, 2.4)); } return t; }
    static double contrast(int a, int b) { double x = luminance(a), y = luminance(b); return (Math.max(x, y) + .05) / (Math.min(x, y) + .05); }
    /** Disco de vinil para quando não há capa. */
    static void disc(GraphicsContext g, double size, int accent) {
        double c = size / 2, r = size * .49; g.clearRect(0, 0, size, size);
        g.setFill(javafx.scene.paint.Color.web("#0c0c0f")); g.fillOval(c - r, c - r, 2 * r, 2 * r);
        for (double q = .97; q > .40; q -= .022) { g.setStroke(javafx.scene.paint.Color.gray(1, .035 + .03 * Math.abs(Math.sin(q * 47)))); g.setLineWidth(Math.max(.6, size * .0022)); g.strokeOval(c - r * q, c - r * q, 2 * r * q, 2 * r * q); }
        for (double a : new double[]{35, 215}) for (int i = 0; i < 14; i++) { double wide = 26 - i * 1.7; g.setFill(javafx.scene.paint.Color.gray(1, .008)); g.fillArc(c - r, c - r, 2 * r, 2 * r, a - wide, 2 * wide, ArcType.ROUND); }
        double l = r * .36; g.setFill(new LinearGradient(0, 0, 1, 1, true, CycleMethod.NO_CYCLE, new Stop(0, color(DeskThemes.blend(accent, 0xffffff, .18f))), new Stop(1, color(DeskThemes.blend(accent, 0x000000, .28f))))); g.fillOval(c - l, c - l, 2 * l, 2 * l);
        g.setStroke(javafx.scene.paint.Color.gray(0, .25)); g.setLineWidth(Math.max(1, size * .004)); g.strokeOval(c - l * .72, c - l * .72, 1.44 * l, 1.44 * l);
        g.setFill(javafx.scene.paint.Color.web("#0c0c0f")); double h = r * .045; g.fillOval(c - h, c - h, 2 * h, 2 * h);
    }
    static javafx.scene.paint.Color color(int c) { return javafx.scene.paint.Color.rgb(c >> 16 & 255, c >> 8 & 255, c & 255); }
}
