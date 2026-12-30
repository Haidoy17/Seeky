package mz.bam.seeky.android;

import java.lang.invoke.MethodHandle;
import java.lang.reflect.Array;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.*;
import javafx.scene.layout.Region;
import javafx.stage.Stage;

/**
 * 5.103.1 · Cantos redondos numa janela opaca. Uma janela transparente é redesenhada pelo processador a cada tecla e
 * bloqueava o Flash (5.78); aqui é o Windows que recorta a janela (SetWindowRgn), uma vez por abertura, sem custo
 * depois. A ligação ao Windows vem com o Java 21 (chamada por reflexão, para não pedir opções no arranque). Se falhar,
 * ou noutro sistema, a janela fica como era, com cantos direitos.
 */
final class DeskCorners {
    private DeskCorners() {}
    private static final Map<String, MethodHandle> CALLS = new HashMap<>();
    private static Class<?> c(String n) throws ClassNotFoundException { return Class.forName("java.lang.foreign." + n); }

    /** Função do Windows com resultado e argumentos inteiros: 'l' de 64 bits (também os endereços), 'i' de 32. */
    static Object call(String dll, String name, String types, Object... args) throws Throwable {
        MethodHandle h = CALLS.get(name);
        if (h == null) {
            Class<?> layout = c("MemoryLayout"), values = c("ValueLayout"), linkerType = c("Linker"), description = c("FunctionDescriptor"), segment = c("MemorySegment"), arena = c("Arena"), lookup = c("SymbolLookup");
            Object rest = Array.newInstance(layout, types.length() - 1), options = Array.newInstance(c("Linker$Option"), 0), result = values.getField(types.charAt(0) == 'l' ? "JAVA_LONG" : "JAVA_INT").get(null);
            for (int i = 1; i < types.length(); i++) Array.set(rest, i - 1, values.getField(types.charAt(i) == 'l' ? "JAVA_LONG" : "JAVA_INT").get(null));
            Object library = lookup.getMethod("libraryLookup", String.class, arena).invoke(null, dll, arena.getMethod("global").invoke(null)), symbol = ((Optional<?>) lookup.getMethod("find", String.class).invoke(library, name)).orElseThrow();
            h = (MethodHandle) linkerType.getMethod("downcallHandle", segment, description, options.getClass()).invoke(linkerType.getMethod("nativeLinker").invoke(null), symbol, description.getMethod("of", layout, rest.getClass()).invoke(null, result, rest), options);
            CALLS.put(name, h);
        }
        return h.invokeWithArguments(args);
    }
    /** Memória que o Windows pode ler e escrever; [0] é o endereço e [1] o mesmo espaço visto do Java. */
    static Object[] memory(int bytes) throws Exception {
        Object arena = c("Arena").getMethod("ofAuto").invoke(null), segment = c("Arena").getMethod("allocate", long.class, long.class).invoke(arena, (long) bytes, 8L);
        return new Object[]{c("MemorySegment").getMethod("address").invoke(segment), ((java.nio.ByteBuffer) c("MemorySegment").getMethod("asByteBuffer").invoke(segment)).order(ByteOrder.LITTLE_ENDIAN), segment};
    }
    static long window(String title) throws Throwable {
        byte[] text = (title + "\0").getBytes(StandardCharsets.UTF_16LE); Object[] m = memory(text.length); ((java.nio.ByteBuffer) m[1]).put(text);
        long w = (Long) call("user32.dll", "FindWindowW", "lll", 0L, m[0]); java.lang.ref.Reference.reachabilityFence(m[2]); return w;
    }
    /** Recorta a janela com este título (tem de ser única); {@code radius} em pontos da janela. Diz se conseguiu. */
    static boolean round(Stage stage, double radius) {
        System.out.println("D round showing=" + stage.isShowing() + " " + stage.getTitle()); if (!DeskSecret.windows() || !stage.isShowing()) return false;
        try {
            long w = window(stage.getTitle()); System.out.println("D hwnd " + w + " flash " + window("Seeky Flash")); if (w == 0) return false; Object[] m = memory(16); if ((Integer) call("user32.dll", "GetWindowRect", "ill", w, m[0]) == 0) return false;
            java.nio.ByteBuffer r = (java.nio.ByteBuffer) m[1]; int wide = r.getInt(8) - r.getInt(0), high = r.getInt(12) - r.getInt(4), arc = (int) Math.round(2 * radius * wide / stage.getWidth()); java.lang.ref.Reference.reachabilityFence(m[2]);
            long shape = (Long) call("gdi32.dll", "CreateRoundRectRgn", "liiiiii", 0, 0, wide + 1, high + 1, arc, arc); System.out.println("D rect " + r.getInt(0) + "," + r.getInt(4) + " " + wide + "x" + high + " arc " + arc + " shape " + shape); if (shape == 0) return false;
            if ((Integer) call("user32.dll", "SetWindowRgn", "illi", w, shape, 1) != 0) return true; // a forma passa a ser do Windows
            call("gdi32.dll", "DeleteObject", "il", shape); return false;
        } catch (Throwable e) { e.printStackTrace(System.out); return false; }
    }
    /**
     * Cantos redondos sempre que a janela abrir ou mudar para um ecrã com outra escala. No próprio instante em que abre, o
     * Windows ainda não a conhece pelo título: corta-se logo a seguir, com mais umas tentativas se for preciso.
     */
    static void keep(Stage stage, Region root, double radius) {
        stage.addEventHandler(javafx.stage.WindowEvent.WINDOW_SHOWN, e -> cut(stage, root, radius, 12)); stage.outputScaleXProperty().addListener(o -> { if (stage.isShowing()) cut(stage, root, radius, 3); });
    }
    private static void cut(Stage stage, Region root, double radius, int tries) {
        javafx.application.Platform.runLater(() -> {
            if (!stage.isShowing() || !DeskSecret.windows()) return; boolean done = round(stage, radius); root.getStyleClass().remove("rounded"); if (done) { root.getStyleClass().add("rounded"); return; }
            if (tries > 1) { javafx.animation.PauseTransition again = new javafx.animation.PauseTransition(javafx.util.Duration.millis(40)); again.setOnFinished(e -> cut(stage, root, radius, tries - 1)); again.play(); }
        });
    }

    /** "--corner-test=imagem.png": abre o painel do Flash sobre um fundo vermelho e confirma no ecrã verdadeiro que os cantos deixam ver o fundo. */
    static boolean test(DeskMain d, String to) throws Exception {
        javafx.stage.Window p = d.flash.panel; double s = p.getOutputScaleX();
        java.awt.image.BufferedImage shot = javafx.embed.swing.SwingFXUtils.fromFXImage(new javafx.scene.robot.Robot().getScreenCapture(null, p.getX(), p.getY(), p.getWidth(), p.getHeight(), false), null);
        javax.imageio.ImageIO.write(shot, "png", new java.io.File(to)); int n = 0, w = shot.getWidth(), h = shot.getHeight();
        for (int y : new int[]{1, 3, h / 2, h - 2}) { StringBuilder b = new StringBuilder("D y" + y); for (int x : new int[]{1, 3, 8, 30, w / 2, w - 2}) b.append(" " + Integer.toHexString(shot.getRGB(x, y))); System.out.println(b); } System.out.println("D " + w + "x" + h + " painel " + p.getX() + "," + p.getY() + " " + p.getWidth() + " css " + p.getScene().getRoot().getStyleClass()); for (int[] c : new int[][]{{1, 1}, {w - 2, 1}, {1, h - 2}, {w - 2, h - 2}}) if ((shot.getRGB(c[0], c[1]) & 0xffffff) == 0xff0000) n++;
        boolean inside = (shot.getRGB(w / 2, 3) & 0xffffff) != 0xff0000; System.out.println((n == 4 && inside ? "PASS " : "FAIL ") + "painel do Flash com os 4 cantos redondos no ecrã (" + n + ", escala " + s + ")"); return n == 4 && inside;
    }
}
