package mz.bam.seeky.android;

import javafx.animation.*;
import javafx.beans.property.*;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.*;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;
import java.util.*;
import java.util.function.*;

/**
 * The side menu: a narrow bar of icons that widens to show the names when the mouse stays on it (or the
 * keyboard reaches it), floating over the screen so nothing moves. The top button keeps it open, and then
 * the screen makes room for it. Entries with sub-screens open in place (Bíblia, Livros). Whether it is kept
 * open and which groups are open are remembered.
 */
final class DeskNav {
    static final double NARROW = 68, WIDE = 232;
    /** Waits: a mouse just passing by does not open the bar; leaving for a moment does not close it. */
    static final Duration ENTER = Duration.millis(130), LEAVE = Duration.millis(220), SLIDE = Duration.millis(190);
    private static final Interpolator EASE = Interpolator.SPLINE(0.2, 0, 0, 1);

    /** An entry with sub-screens under it. */
    private static final class Group { VBox box; Button head; Node arrow; boolean open; final List<String> children = new ArrayList<>(); Timeline slide; }

    private final BiFunction<String, String, String> get; private final BiConsumer<String, String> put; private final Consumer<String> open;
    /** False for the build's screenshots: every change is immediate. */
    boolean animate = true;
    final Map<String, Button> buttons = new LinkedHashMap<>();
    private final Map<String, Group> groups = new LinkedHashMap<>();
    final Button toggle = new Button();
    final VBox bar = new VBox(4);
    /** The top row (button and name): the window is dragged by it. */
    final HBox head = new HBox(4);
    private final VBox entries = new VBox(4);
    /** 5.88: the glass lens behind the screen shown; one slides among the entries, the other sits at the bottom. */
    final DeskGlass.Lens lens = new DeskGlass.Lens(entries, true), footLens = new DeskGlass.Lens(bar, true);
    private final DoubleProperty width = new SimpleDoubleProperty(NARROW);
    private final PauseTransition enter = new PauseTransition(ENTER), leave = new PauseTransition(LEAVE);
    private Timeline slide;
    private Region main;
    private boolean pinned, wide, over;
    private String current = "";

    DeskNav(BiFunction<String, String, String> get, BiConsumer<String, String> put, Consumer<String> open) {
        this.get = get; this.put = put; this.open = open;
        pinned = "1".equals(get.apply("nav_pinned", "0"));
        toggle.setGraphic(DeskUi.icon("menu", 20)); toggle.getStyleClass().addAll("nav-item", "nav-toggle"); toggle.setOnAction(e -> pin(!pinned));
        Label brand = new Label("Seeky"); brand.getStyleClass().add("brand"); brand.setMinWidth(0); brand.setTextOverrun(OverrunStyle.CLIP); brand.visibleProperty().bind(width.greaterThan(NARROW + 40));
        head.getChildren().addAll(toggle, brand); head.setAlignment(Pos.CENTER_LEFT); head.setPadding(new Insets(0, 0, 8, 0)); toggle.setMinWidth(NARROW - 20);
        ScrollPane middle = new ScrollPane(entries); middle.setFitToWidth(true); middle.getStyleClass().add("nav-scroll"); middle.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER); middle.setVbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        middle.setMinHeight(0); middle.setFocusTraversable(false); VBox.setVgrow(middle, Priority.ALWAYS); DeskUi.smooth(middle);
        bar.getStyleClass().add("nav"); bar.setPadding(new Insets(14, 9, 14, 9)); bar.getChildren().addAll(head, middle);
        bar.minWidthProperty().bind(width); bar.prefWidthProperty().bind(width); bar.maxWidthProperty().bind(width);
        enter.setOnFinished(e -> widen(true)); leave.setOnFinished(e -> { if (!over && !keyboardInside) widen(false); });
        bar.addEventHandler(MouseEvent.MOUSE_ENTERED, e -> { over = true; leave.stop(); if (!wide) enter.playFromStart(); });
        bar.addEventHandler(MouseEvent.MOUSE_EXITED, e -> { over = false; enter.stop(); if (wide && !pinned) leave.playFromStart(); });
        bar.sceneProperty().addListener((o, a, s) -> { if (s != null) keyboard(s); });
        wide = pinned; width.set(pinned ? WIDE : NARROW); names(); look();
    }

    // ---- entries ----
    void item(String id, String label, String icon) { entries.getChildren().add(button(id, label, icon, 20)); }
    /** An entry that opens its screen and, with its arrow, shows more screens under it: {id, name, icon}. */
    void group(String id, String label, String icon, boolean openAtFirst, String[]... children) {
        Group g = new Group(); g.head = button(id, label, icon, 20); g.open = "1".equals(get.apply("nav_group_" + id, openAtFirst ? "1" : "0")); groups.put(id, g);
        g.box = new VBox(2); g.box.getStyleClass().add("nav-group"); g.box.setMinHeight(0);
        for (String[] c : children) { Button b = button(c[0], c[1], c[2], 17); b.getStyleClass().add("nav-child"); g.children.add(c[0]); g.box.getChildren().add(b); }
        Rectangle clip = new Rectangle(); clip.widthProperty().bind(g.box.widthProperty()); clip.heightProperty().bind(g.box.heightProperty()); g.box.setClip(clip);
        g.arrow = DeskUi.icon("chevron", 16); StackPane hit = new StackPane(g.arrow); hit.getStyleClass().add("nav-arrow"); hit.setMinSize(32, 32); hit.setMaxSize(32, 32);
        hit.visibleProperty().bind(width.greaterThan(WIDE - 40)); hit.setOnMouseClicked(e -> { toggleGroup(id); e.consume(); });
        StackPane row = new StackPane(g.head, hit); StackPane.setAlignment(hit, Pos.CENTER_RIGHT); StackPane.setMargin(hit, new Insets(0, 6, 0, 0));
        g.head.addEventHandler(KeyEvent.KEY_PRESSED, e -> { if (e.getCode() == KeyCode.RIGHT && !g.open || e.getCode() == KeyCode.LEFT && g.open) toggleGroup(id); if (e.getCode() == KeyCode.RIGHT || e.getCode() == KeyCode.LEFT) e.consume(); });
        entries.getChildren().addAll(row, g.box); place(g, false);
    }
    /** An entry that stays at the bottom. */
    void footer(String id, String label, String icon) { bar.getChildren().add(button(id, label, icon, 20)); }
    void footer(Button b, String icon) { dress(b, icon, 20); bar.getChildren().add(b); }

    private Button button(String id, String label, String icon, double size) {
        Button b = new Button(label); dress(b, icon, size); b.setOnAction(e -> open.accept(id)); buttons.put(id, b); return b;
    }
    private void dress(Button b, String icon, double size) {
        StackPane box = new StackPane(DeskUi.icon(icon, size)); box.setMinWidth(20); box.setPrefWidth(20); // one column of icons, wide or narrow
        b.setGraphic(box); b.getStyleClass().add("nav-item"); b.setMinWidth(0); b.setMaxWidth(Double.MAX_VALUE); b.setAlignment(Pos.CENTER_LEFT); b.setGraphicTextGap(12); b.setTextOverrun(OverrunStyle.CLIP);
        b.setContentDisplay(wide ? ContentDisplay.LEFT : ContentDisplay.GRAPHIC_ONLY); dressed.add(b);
    }
    private final List<Button> dressed = new ArrayList<>();

    /** The menu beside (or over) the rest of the window. */
    StackPane shell(Region main) {
        this.main = main; bar.setViewOrder(-1); // first for the Tab key, but drawn on top
        StackPane s = new StackPane(bar, main); StackPane.setAlignment(bar, Pos.TOP_LEFT); StackPane.setAlignment(main, Pos.TOP_LEFT); s.setMinSize(0, 0); room(); return s;
    }
    private void room() { if (main != null) StackPane.setMargin(main, new Insets(0, 0, 0, pinned ? WIDE : NARROW)); }

    // ---- which screen is shown ----
    void select(String id) {
        current = id;
        for (Map.Entry<String, Group> g : groups.entrySet()) if (g.getValue().children.contains(id) && !g.getValue().open) toggleGroup(g.getKey());
        mark();
    }
    /** Marks the screen shown, or its group while that is closed. */
    private void mark() {
        String id = current; for (Map.Entry<String, Group> g : groups.entrySet()) if (!g.getValue().open && g.getValue().children.contains(id)) { id = g.getKey(); break; }
        for (Map.Entry<String, Button> b : buttons.entrySet()) { b.getValue().getStyleClass().remove("selected"); if (b.getKey().equals(id)) b.getValue().getStyleClass().add("selected"); }
        Button shown = buttons.get(id); boolean low = shown != null && shown.getParent() == bar;
        lens.moveTo(low ? null : shown, animate); footLens.moveTo(low ? shown : null, animate);
        for (Group g : groups.values()) { g.arrow.getStyleClass().remove("on"); if (g.head.getStyleClass().contains("selected")) g.arrow.getStyleClass().add("on"); }
    }

    // ---- groups ----
    boolean isOpen(String group) { return groups.get(group).open; }
    void toggleGroup(String id) { Group g = groups.get(id); g.open = !g.open; put.accept("nav_group_" + id, g.open ? "1" : "0"); place(g, true); mark(); }
    private void place(Group g, boolean moving) {
        if (g.slide != null) g.slide.stop();
        double from = g.box.isVisible() ? g.box.getHeight() : 0; g.box.setVisible(true); g.box.setManaged(true);
        Runnable end = () -> { g.box.setPrefHeight(Region.USE_COMPUTED_SIZE); g.box.setVisible(g.open); g.box.setManaged(g.open); g.arrow.setRotate(g.open ? 90 : 0); };
        if (!moving || !animate || g.box.getScene() == null) { end.run(); return; }
        g.box.setPrefHeight(Region.USE_COMPUTED_SIZE); double to = g.open ? g.box.prefHeight(-1) : 0; g.box.setPrefHeight(from);
        g.slide = new Timeline(new KeyFrame(SLIDE, new KeyValue(g.box.prefHeightProperty(), to, EASE), new KeyValue(g.arrow.rotateProperty(), g.open ? 90 : 0, EASE)));
        g.slide.setOnFinished(e -> end.run()); g.slide.play();
    }

    // ---- narrow, wide, kept open ----
    boolean pinned() { return pinned; }
    double width() { return width.get(); }
    /** Keeps the menu open beside the screen, or lets it go back to a bar of icons. */
    void pin(boolean keep) { pinned = keep; put.accept("nav_pinned", keep ? "1" : "0"); enter.stop(); leave.stop(); keyboardInside = false; room(); widen(keep); look(); }
    /** Widens the bar over the screen, or narrows it (never while it is kept open). */
    void widen(boolean to) {
        if (pinned) to = true;
        if (slide != null) slide.stop();
        wide = to; if (to) names(); look(); double target = to ? WIDE : NARROW;
        if (!animate || bar.getScene() == null) { width.set(target); names(); return; }
        slide = new Timeline(new KeyFrame(SLIDE, new KeyValue(width, target, EASE))); slide.setOnFinished(e -> names()); slide.play();
    }
    private void names() { for (Button b : dressed) b.setContentDisplay(wide ? ContentDisplay.LEFT : ContentDisplay.GRAPHIC_ONLY); }
    private void look() {
        bar.getStyleClass().remove("floating"); if (wide && !pinned) bar.getStyleClass().add("floating");
        String tip = pinned ? "Recolher o menu" : "Manter o menu aberto"; toggle.setAccessibleText(tip);
        if (toggle.getTooltip() == null) toggle.setTooltip(new Tooltip(tip)); else toggle.getTooltip().setText(tip);
    }

    // ---- keyboard ----
    private boolean keyboardInside;
    /** Reaching the menu with Tab or the arrows widens it (a click, or focus given by the program, does not). */
    private void keyboard(Scene s) {
        s.addEventFilter(KeyEvent.KEY_RELEASED, e -> { if ((e.getCode() == KeyCode.TAB || e.getCode().isArrowKey()) && inside(s.getFocusOwner())) { keyboardInside = true; if (!wide) widen(true); } });
        s.focusOwnerProperty().addListener((o, a, n) -> { if (keyboardInside && !inside(n)) { keyboardInside = false; if (!over && wide && !pinned) leave.playFromStart(); } });
    }
    private boolean inside(Node n) { for (; n != null; n = n.getParent()) if (n == bar) return true; return false; }
}
