package mz.bam.seeky.android;

import javafx.application.Platform;
import javafx.event.Event;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;
import java.util.*;
import java.util.concurrent.*;

/** "--nav-test": opens the side menu in a real window and checks how it behaves (needs a screen; xvfb-run on Linux). */
final class DeskNavTest {
    private DeskNavTest() {}
    static int failed, passed;
    static final Map<String, String> memory = new HashMap<>();
    static final List<String> opened = new ArrayList<>();
    static DeskNav nav; static Stage stage; static VBox main; static TextField field; static boolean tall;

    static void check(boolean v, String name) { System.out.println((v ? "PASS " : "FAIL ") + name); if (v) passed++; else failed++; }
    static <T> T fx(Callable<T> c) throws Exception { FutureTask<T> t = new FutureTask<>(c); Platform.runLater(t); return t.get(10, TimeUnit.SECONDS); }
    static void act(Runnable r) throws Exception { fx(() -> { r.run(); return null; }); }
    static void pause(int ms) throws Exception { Thread.sleep(ms); act(() -> stage.getScene().getRoot().layout()); }
    static void mouse(javafx.event.EventType<MouseEvent> type) throws Exception {
        act(() -> Event.fireEvent(nav.bar, new MouseEvent(type, 20, 200, 20, 200, MouseButton.NONE, 0, false, false, false, false, false, false, false, false, false, true, null)));
    }
    static void key(KeyCode code) throws Exception {
        act(() -> { Node n = stage.getScene().getFocusOwner(); for (javafx.event.EventType<KeyEvent> t : List.of(KeyEvent.KEY_PRESSED, KeyEvent.KEY_RELEASED)) Event.fireEvent(n == null ? stage.getScene() : n, new KeyEvent(t, "", "", code, false, false, false, false)); });
    }
    static void window(double height) throws Exception {
        act(() -> {
            if (stage != null) stage.close();
            nav = new DeskNav(memory::getOrDefault, memory::put, opened::add);
            nav.item("home", "Início", "home");
            nav.group("bible", "Bíblia", "book", true, new String[]{"study", "Estudo bíblico", "study"}, new String[]{"game", "Jogo da Bíblia", "game"});
            nav.group("reader", "Livros", "reader", false, new String[]{"marks", "As minhas marcações", "marker"});
            for (int i = 0; i < 8; i++) nav.item("x" + i, "Entrada " + i, "note");
            nav.footer("settings", "Definições", "settings");
            field = new TextField(); main = new VBox(field); if (tall) main.setMinHeight(900); // a screen that does not shrink to the window
            BorderPane root = new BorderPane(nav.shell(main)); root.getStyleClass().addAll("root-pane", "dark");
            stage = new Stage(); stage.setScene(new Scene(root, 900, height)); stage.getScene().getStylesheets().add(DeskMain.class.getResource("/seeky.css").toExternalForm()); stage.show(); field.requestFocus();
        });
        pause(150);
    }
    static boolean near(double a, double b) { return Math.abs(a - b) < 1; }
    static boolean selected(String id) { return nav.buttons.get(id).getStyleClass().contains("selected"); }
    /** The lens lies exactly behind the button of the screen shown. */
    static boolean lensOn(DeskGlass.Lens lens, String id) throws Exception { return fx(() -> { Button b = nav.buttons.get(id); Bounds x = b.localToScene(b.getLayoutBounds()), y = lens.view.localToScene(lens.view.getLayoutBounds()); return lens.view.isVisible() && near(x.getMinY(), y.getMinY()) && near(x.getMaxY(), y.getMaxY()) && near(x.getMinX(), y.getMinX()) && near(x.getWidth(), y.getWidth()); }); }
    static double top(String id) throws Exception { return fx(() -> nav.buttons.get(id).localToScene(nav.buttons.get(id).getBoundsInLocal()).getMinY()); }

    static boolean run() {
        CountDownLatch up = new CountDownLatch(1); Platform.startup(up::countDown);
        try {
            up.await(); Platform.setImplicitExit(false);
            window(800);
            check(near(nav.width(), DeskNav.NARROW) && near(fx(() -> main.localToScene(0, 0).getX()), DeskNav.NARROW), "na primeira vez o menu começa estreito e o conteúdo fica ao lado");
            double before = top("reader");
            double[] off = fx(() -> { double[] o = new double[3]; int i = 0; for (Button b : List.of(nav.buttons.get("home"), nav.buttons.get("study"), nav.toggle)) { Bounds all = b.localToScene(b.getLayoutBounds()), ic = b.getGraphic().localToScene(b.getGraphic().getLayoutBounds()); o[i++] = Math.abs(all.getCenterX() - ic.getCenterX()) + Math.abs(all.getCenterX() - DeskNav.NARROW / 2); } return o; });
            check(off[0] < 1.1 && off[1] < 1.1 && off[2] < 1.1, "barra estreita: ícones ao centro " + Arrays.toString(off));

            mouse(MouseEvent.MOUSE_ENTERED); pause(40); mouse(MouseEvent.MOUSE_EXITED); pause(500);
            check(near(nav.width(), DeskNav.NARROW), "passar o rato de raspão não abre o menu");

            mouse(MouseEvent.MOUSE_ENTERED); pause(600);
            check(near(nav.width(), DeskNav.WIDE), "com o rato em cima o menu alarga");
            check(near(fx(() -> main.localToScene(0, 0).getX()), DeskNav.NARROW), "ao alargar com o rato o conteúdo não se mexe");
            check(near(top("reader"), before), "ao alargar as entradas ficam à mesma altura (o rato não muda de entrada)");
            mouse(MouseEvent.MOUSE_EXITED); pause(700);
            check(near(nav.width(), DeskNav.NARROW), "ao tirar o rato o menu recolhe");

            act(() -> nav.toggle.fire()); pause(400);
            check(nav.pinned() && near(nav.width(), DeskNav.WIDE) && near(fx(() -> main.localToScene(0, 0).getX()), DeskNav.WIDE), "fixado: fica aberto e o conteúdo dá-lhe lugar");
            mouse(MouseEvent.MOUSE_ENTERED); mouse(MouseEvent.MOUSE_EXITED); pause(700);
            check(near(nav.width(), DeskNav.WIDE), "fixado: não recolhe ao tirar o rato");
            window(800);
            check(nav.pinned() && near(nav.width(), DeskNav.WIDE), "ao reabrir o Seeky continua fixado");
            mouse(MouseEvent.MOUSE_ENTERED); act(() -> nav.toggle.fire()); pause(500);
            check(!nav.pinned() && near(nav.width(), DeskNav.NARROW), "recolher com o rato em cima recolhe logo");

            check(nav.isOpen("bible") && !nav.isOpen("reader") && fx(() -> nav.buttons.get("study").isVisible() && !nav.buttons.get("marks").getParent().isVisible()), "grupos começam como definido");
            act(() -> nav.toggleGroup("bible")); pause(400);
            check(!nav.isOpen("bible") && top("reader") < before - 60, "fechar um grupo esconde as entradas dele");
            act(() -> nav.select("study")); pause(400);
            check(nav.isOpen("bible") && selected("study") && !selected("bible"), "abrir um ecrã do grupo abre o grupo e destaca a entrada");
            act(() -> nav.toggleGroup("bible")); pause(400);
            check(selected("bible"), "grupo fechado: destaca-se o grupo do ecrã aberto");
            act(() -> nav.select("home")); window(800);
            check(!nav.isOpen("bible"), "os grupos ficam como estavam ao reabrir");

            act(() -> nav.select("home")); pause(300); act(() -> nav.select("x1")); pause(120); double way = fx(() -> nav.lens.view.getHeight()); pause(700);
            check(way > fx(() -> nav.lens.view.getHeight()) * 1.3 && lensOn(nav.lens, "x1"), "a lente estica pelo caminho e pára atrás da entrada escolhida");
            act(() -> nav.toggleGroup("bible")); pause(500); act(() -> nav.widen(true)); pause(400);
            check(lensOn(nav.lens, "x1"), "a lente segue a entrada quando um grupo abre e o menu alarga");
            act(() -> nav.select("study")); pause(800); check(lensOn(nav.lens, "study"), "a lente entra nos grupos");
            act(() -> nav.select("settings")); pause(300); check(lensOn(nav.footLens, "settings") && fx(() -> !nav.lens.view.isVisible()), "Definições tem a sua lente");
            act(() -> { nav.select("home"); if (nav.isOpen("bible")) nav.toggleGroup("bible"); nav.widen(false); }); pause(600);

            // tabs are built again on every choice: the lens must show at once and slide from the one before
            List<Button> tabs = new ArrayList<>(); DeskGlass.Lens[] tab = new DeskGlass.Lens[1];
            for (int chosen : new int[]{0, 2}) { act(() -> { tabs.clear(); HBox row = new HBox(2); for (String t : List.of("Início", "Faixas", "Álbuns")) { Button b = new Button(t); tabs.add(b); row.getChildren().add(b); } tab[0] = DeskGlass.tabs(row, "teste", tabs, chosen); main.getChildren().setAll(field, new ScrollPane(row)); }); pause(700);
                check(fx(() -> { Bounds x = tabs.get(chosen).getBoundsInParent(), y = tab[0].view.getBoundsInParent(); return tab[0].view.isVisible() && Math.abs(x.getCenterX() - y.getCenterX()) < 3 && y.getWidth() >= x.getWidth() - 1; }), "separadores: a lente está atrás de " + tabs.get(chosen).getText()); }

            opened.clear(); act(() -> { nav.buttons.get("bible").fire(); nav.buttons.get("marks").fire(); });
            check(opened.equals(List.of("bible", "marks")), "cada entrada abre o seu ecrã");

            act(() -> nav.buttons.get("home").requestFocus()); pause(400);
            check(near(nav.width(), DeskNav.NARROW), "ganhar o foco sem teclado não abre o menu");
            key(KeyCode.TAB); pause(400);
            check(near(nav.width(), DeskNav.WIDE), "com o Tab o menu alarga para se lerem os nomes");
            act(() -> field.requestFocus()); pause(700);
            check(near(nav.width(), DeskNav.NARROW), "ao sair com o teclado o menu recolhe");
            act(() -> nav.buttons.get("bible").requestFocus()); key(KeyCode.RIGHT); pause(300); boolean right = nav.isOpen("bible"); key(KeyCode.LEFT); pause(300);
            check(right && !nav.isOpen("bible"), "setas abrem e fecham o grupo");
            act(() -> field.requestFocus());

            act(() -> { nav.toggleGroup("bible"); nav.toggleGroup("reader"); }); tall = true; window(520);
            Bounds b = fx(() -> nav.buttons.get("settings").localToScene(nav.buttons.get("settings").getBoundsInLocal()));
            check(near(fx(() -> main.localToScene(0, 0).getY()), 0), "janela mínima: o ecrã começa no cimo");
            check(b.getMaxY() <= 520 && b.getMinY() > 0 && top("settings") > 440, "janela mínima: Definições continua à vista");
        } catch (Throwable e) { e.printStackTrace(System.out); failed++; }
        System.out.println((failed == 0 ? "PASS " : "FAIL ") + passed + " verificações do menu lateral, " + failed + " falhas");
        return failed == 0;
    }
}
