package mz.bam.seeky.android;

import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;
import javafx.application.Platform;
import javafx.embed.swing.SwingFXUtils;
import javafx.geometry.*;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.image.*;
import javafx.scene.input.*;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;
import org.apache.pdfbox.io.MemoryUsageSetting;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.pdmodel.graphics.image.*;
import org.apache.pdfbox.rendering.PDFRenderer;

/** 5.107 · Organizar as páginas de um PDF: ordem, rodar, substituir, inserir, duplicar, apagar, extrair e dividir. */
final class DeskPages {
    static final PageWriter.Pictures PICTURES = (doc, f) -> {
        BufferedImage b = javax.imageio.ImageIO.read(f); if (b == null) throw new IOException("Não foi possível ler a imagem " + f.getName() + "."); int side = Math.max(b.getWidth(), b.getHeight()); double k = Math.min(1, 2400.0 / side);
        BufferedImage flat = new BufferedImage(Math.max(1, (int) (b.getWidth() * k)), Math.max(1, (int) (b.getHeight() * k)), BufferedImage.TYPE_INT_RGB); java.awt.Graphics2D g = flat.createGraphics(); g.setColor(java.awt.Color.WHITE); g.fillRect(0, 0, flat.getWidth(), flat.getHeight()); g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BICUBIC); g.drawImage(b, 0, 0, flat.getWidth(), flat.getHeight(), null); g.dispose();
        return JPEGFactory.createFromImage(doc, flat, .88f);
    };
    static final int CELL = 172, THUMB = 200; static final String[] IMAGES = {"*.jpg", "*.jpeg", "*.png", "*.bmp", "*.gif"};
    final DeskMain d; File file; PageDeck deck; final List<PageWriter.Source> sources = new CopyOnWriteArrayList<>(); final Thumbs thumbs = new Thumbs(); Grid grid; String saved = ""; boolean numbers; Label info; Button undo, redo, save; final List<Button> needs = new ArrayList<>();
    DeskPages(DeskMain d) { this.d = d; }

    static boolean pdf(File f) { return f != null && f.isFile() && f.getName().toLowerCase(Locale.ROOT).endsWith(".pdf"); }
    static boolean picture(File f) { return f.getName().toLowerCase(Locale.ROOT).matches(".*\\.(jpe?g|png|bmp|gif)"); }
    static String why(Throwable e) { return e instanceof InvalidPasswordException ? "Este PDF está protegido com palavra-passe." : e.getMessage() == null ? "Não foi possível abrir o ficheiro." : e.getMessage(); }
    static PageWriter.Source read(File f) throws IOException {
        if (picture(f)) { // the size is read before the picture: a small file can open into gigabytes
            try (javax.imageio.stream.ImageInputStream in = javax.imageio.ImageIO.createImageInputStream(f)) { Iterator<javax.imageio.ImageReader> all = javax.imageio.ImageIO.getImageReaders(in); if (!all.hasNext()) throw new IOException("Não foi possível ler a imagem " + f.getName() + "."); javax.imageio.ImageReader r = all.next(); try { r.setInput(in, true, true); if ((long) r.getWidth(0) * r.getHeight(0) > 200_000_000L) throw new IOException("A imagem " + f.getName() + " é demasiado grande."); } finally { r.dispose(); } }
            return new PageWriter.Source(f, true, f.getName(), 1);
        }
        int count;
        try (PDDocument p = PDDocument.load(f, MemoryUsageSetting.setupMixed(24L << 20))) { count = p.getNumberOfPages(); } catch (IOException e) { throw new IOException(why(e)); }
        if (count == 0) throw new IOException("Este PDF não tem páginas."); if (count > PageDeck.MAX) throw new IOException("Este PDF tem mais de " + PageDeck.MAX + " páginas. Divida-o primeiro."); return new PageWriter.Source(f, false, f.getName(), count);
    }
    boolean dirty() { return deck != null && !deck.save().equals(saved); }

    /** Opens the PDF here; the same file with work not saved yet comes back as it was. */
    void open(File f, List<File> more) {
        if (file != null && f.equals(file) && dirty() && more.isEmpty()) { d.show(view()); return; }
        if (dirty() && !DeskUi.confirm("Deixar as mudanças de " + file.getName() + "?", "As páginas foram organizadas mas ainda não guardou o PDF novo.")) return;
        d.run("A abrir as páginas…", () -> { List<PageWriter.Source> l = new ArrayList<>(); l.add(read(f)); for (File m : more) l.add(read(m)); return l; }, l -> {
            thumbs.close(); sources.clear(); sources.addAll(l); file = f; deck = new PageDeck(0, l.get(0).pages); saved = deck.save(); numbers = false; for (int i = 1; i < l.size(); i++) deck.insert(deck.size(), pages(i)); if (l.size() > 1) deck.none(); if (more.isEmpty()) resume(); d.show(view());
        });
    }

    // ---- rascunho (5.108): o que ficou por guardar volta se o Seeky ou o computador se desligarem ----
    private static final String DRAFT = "paginas_rascunho"; private javafx.animation.PauseTransition soon;
    /** What was being organised, with the size and date of each file; empty when there is nothing to keep. */
    String sketch() {
        if (file == null || !dirty()) return ""; org.json.JSONArray l = new org.json.JSONArray(); for (PageWriter.Source s : sources) l.put(new org.json.JSONObject().put("path", s.file.getPath()).put("bytes", s.file.length()).put("at", s.file.lastModified()).put("picture", s.picture).put("pages", s.pages));
        return new org.json.JSONObject().put("sources", l).put("deck", deck.save()).put("numbers", numbers).toString();
    }
    void draft() { if (soon == null) { soon = new javafx.animation.PauseTransition(javafx.util.Duration.millis(700)); soon.setOnFinished(e -> { String s = sketch(); d.worker.execute(() -> d.store.put(DRAFT, s)); }); } soon.playFromStart(); }
    void forget() { if (soon != null) soon.stop(); d.store.put(DRAFT, ""); }
    /** The sources of a draft of this file, or null when one of them changed or went away. */
    static List<PageWriter.Source> recover(org.json.JSONObject o, File f) {
        org.json.JSONArray l = o.optJSONArray("sources"); List<PageWriter.Source> out = new ArrayList<>(); if (l == null || l.length() == 0 || l.length() > 1000) return null;
        for (int i = 0; i < l.length(); i++) { org.json.JSONObject s = l.getJSONObject(i); File x = new File(s.getString("path")); if (i == 0 && !x.equals(f) || !x.isFile() || x.length() != s.getLong("bytes") || x.lastModified() != s.getLong("at")) return null; out.add(new PageWriter.Source(x, s.getBoolean("picture"), x.getName(), s.getInt("pages"))); }
        PageDeck p = PageDeck.load(o.optString("deck")); if (p == null || p.size() == 0) return null; for (PageDeck.Page q : p.all()) if (q.source >= out.size() || !q.blank() && (q.page < 0 || q.page >= out.get(q.source).pages)) return null; return out;
    }
    private void resume() {
        String t = d.store.get(DRAFT, ""); if (t.isEmpty()) return; org.json.JSONObject o; List<PageWriter.Source> l; try { o = new org.json.JSONObject(t); l = recover(o, file); } catch (RuntimeException e) { return; } if (l == null) return;
        if (!DeskUi.confirm("Continuar a organização de " + file.getName() + "?", "Ficaram mudanças por guardar da última vez.")) { forget(); return; }
        sources.clear(); sources.addAll(l); deck = PageDeck.load(o.getString("deck")); numbers = o.optBoolean("numbers");
    }
    List<PageDeck.Page> pages(int source) { List<PageDeck.Page> l = new ArrayList<>(); for (int i = 0; i < sources.get(source).pages; i++) l.add(new PageDeck.Page(source, i, 0)); return l; }

    // ---- miniaturas ----
    /** Pictures of the pages, drawn one at a time behind the screen; the last few hundred are kept. */
    final class Thumbs {
        final Map<Long, Image> done = new LinkedHashMap<>(64, .75f, true) { protected boolean removeEldestEntry(Map.Entry<Long, Image> e) { return size() > 400; } };
        final Map<Integer, PDDocument> open = new HashMap<>(); final Deque<Object[]> wanted = new ArrayDeque<>(); final Set<Long> asked = new HashSet<>(); ExecutorService worker = Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "seeky-paginas"); t.setDaemon(true); return t; }); int round;
        long key(PageDeck.Page p) { return ((long) p.source << 32) | p.page; }
        Image get(PageDeck.Page p, Runnable ready) {
            Image i = done.get(key(p)); if (i != null) return i; if (!asked.add(key(p))) return null; int mine = round; synchronized (wanted) { wanted.push(new Object[]{p, ready}); }
            worker.execute(() -> { Object[] w; synchronized (wanted) { w = wanted.poll(); } if (w == null) return; PageDeck.Page q = (PageDeck.Page) w[0]; Image img = null; try { img = SwingFXUtils.toFXImage(render(q, THUMB), null); } catch (Throwable broken) { DeskMain.log("paginas", broken instanceof Exception ? (Exception) broken : new Exception(broken)); } Image got = img; Platform.runLater(() -> { if (mine != round) return; asked.remove(key(q)); if (got != null) { done.put(key(q), got); ((Runnable) w[1]).run(); } }); });
            return null;
        }
        BufferedImage render(PageDeck.Page p, int side) throws IOException {
            PageWriter.Source s = sources.get(p.source); if (s.picture) { BufferedImage b = javax.imageio.ImageIO.read(s.file); if (b == null) throw new IOException("imagem"); double k = Math.min(1, (double) side / Math.max(b.getWidth(), b.getHeight())); BufferedImage t = new BufferedImage(Math.max(1, (int) (b.getWidth() * k)), Math.max(1, (int) (b.getHeight() * k)), BufferedImage.TYPE_INT_RGB); java.awt.Graphics2D g = t.createGraphics(); g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR); g.drawImage(b, 0, 0, t.getWidth(), t.getHeight(), java.awt.Color.WHITE, null); g.dispose(); return t; }
            PDDocument doc = open.get(p.source); if (doc == null) open.put(p.source, doc = PDDocument.load(s.file, MemoryUsageSetting.setupMixed(24L << 20))); org.apache.pdfbox.pdmodel.common.PDRectangle b = doc.getPage(p.page).getCropBox();
            return new PDFRenderer(doc).renderImage(p.page, Math.min(4, side / Math.max(1, Math.max(b.getWidth(), b.getHeight()))));
        }
        void close() { round++; done.clear(); asked.clear(); synchronized (wanted) { wanted.clear(); } worker.execute(() -> { for (PDDocument p : open.values()) try { p.close(); } catch (IOException ignored) {} open.clear(); }); }
    }

    // ---- a grelha ----
    /** Rows of pages in a list, so a book of a thousand pages opens as fast as a small one. */
    final class Grid extends ListView<Integer> {
        final PageDeck deck; final boolean picking; final Runnable changed; int columns = 5, anchor = -1, drop = -1; int[] dragged;
        Grid(PageDeck deck, boolean picking, Runnable changed) {
            this.deck = deck; this.picking = picking; this.changed = changed; getStyleClass().add("page-grid"); setFocusTraversable(true); setCellFactory(l -> new Row());
            widthProperty().addListener((o, a, b) -> { int c = Math.max(2, (int) ((b.doubleValue() - 28) / CELL)); if (c != columns) { columns = c; fill(); } }); fill(); listen();
            setOnKeyPressed(e -> { if (e.isShortcutDown() && e.getCode() == KeyCode.A) { deck.every(); again(); e.consume(); } else if (e.getCode() == KeyCode.ESCAPE && deck.count() > 0) { deck.none(); again(); e.consume(); } });
        }
        int pressed = -1;
        /** The page under the mouse. The grid listens, not each page: a page may be drawn again between press and release. */
        int under(MouseEvent e) { Node n = e.getPickResult().getIntersectedNode(); while (n != null && n != this) { if (n.getUserData() instanceof Integer) return (Integer) n.getUserData(); n = n.getParent(); } return -1; }
        void listen() {
            addEventFilter(MouseEvent.MOUSE_PRESSED, e -> pressed = under(e));
            addEventFilter(MouseEvent.MOUSE_CLICKED, e -> {
                int i = under(e); if (i < 0 || i != pressed || i >= deck.size()) return; requestFocus(); if (e.getButton() == MouseButton.SECONDARY) { if (!deck.chosen(i)) { deck.none(); deck.toggle(i); again(); } if (!picking) actions().show(this, e.getScreenX(), e.getScreenY()); return; } if (e.getButton() != MouseButton.PRIMARY || !e.isStillSincePress()) return;
                if (e.getClickCount() == 2 && !picking) { deck.none(); deck.toggle(i); again(); preview(i); return; }
                if (e.isShiftDown() && anchor >= 0) deck.choose(anchor, i, true); else if (e.isShortcutDown() || picking) { deck.toggle(i); anchor = i; } else { boolean only = deck.chosen(i) && deck.count() == 1; deck.none(); if (!only) deck.toggle(i); anchor = i; } again();
            });
            if (!picking) addEventFilter(MouseEvent.DRAG_DETECTED, e -> { int i = pressed; if (i < 0 || i >= deck.size() || e.getButton() != MouseButton.PRIMARY) return; if (!deck.chosen(i)) { deck.none(); deck.toggle(i); } Image look = deck.get(i).blank() ? null : thumbs.done.get(thumbs.key(deck.get(i))); dragged = new int[]{i}; Dragboard b = startDragAndDrop(TransferMode.MOVE); ClipboardContent x = new ClipboardContent(); x.putString("seeky-paginas"); b.setContent(x); if (look != null) b.setDragView(look, 40, 40); again(); e.consume(); });
            setOnDragDone(e -> { dragged = null; drop = -1; again(); });
        }
        void fill() { int n = (deck.size() + columns - 1) / columns; List<Integer> rows = new ArrayList<>(); for (int i = 0; i < n; i++) rows.add(i); getItems().setAll(rows); changed.run(); }
        void again() { if (getItems().size() != (deck.size() + columns - 1) / columns) fill(); else { refresh(); changed.run(); } }
        final class Row extends ListCell<Integer> {
            final HBox box = new HBox(0); Row() { box.setAlignment(Pos.TOP_LEFT); setPadding(Insets.EMPTY); setGraphic(box); setContentDisplay(ContentDisplay.GRAPHIC_ONLY); }
            @Override protected void updateItem(Integer row, boolean empty) { super.updateItem(row, empty); box.getChildren().clear(); if (empty || row == null) return; for (int i = row * columns; i < Math.min(deck.size(), (row + 1) * columns); i++) box.getChildren().add(cell(i)); }
        }
        Node cell(int i) {
            PageDeck.Page p = deck.get(i); StackPane sheet = new StackPane(); sheet.getStyleClass().add("page-sheet"); sheet.setMinSize(CELL - 24, 190); sheet.setPrefSize(CELL - 24, 190); sheet.setMaxSize(CELL - 24, 190);
            if (p.blank()) { Region r = new Region(); r.getStyleClass().add("page-blank"); r.setMaxSize(p.turn % 180 == 0 ? 116 : 140, p.turn % 180 == 0 ? 164 : 100); sheet.getChildren().addAll(r, DeskUi.muted("Em branco")); }
            else {
                Image img = thumbs.get(p, this::refresh); if (img == null) sheet.getChildren().add(DeskUi.muted("…"));
                else { ImageView v = new ImageView(img); boolean lying = p.turn % 180 != 0; double w = lying ? img.getHeight() : img.getWidth(), h = lying ? img.getWidth() : img.getHeight(), k = Math.min((CELL - 40) / w, 174 / h); v.setFitWidth(img.getWidth() * k); v.setFitHeight(img.getHeight() * k); v.setSmooth(true); v.setRotate(p.turn); sheet.getChildren().add(new javafx.scene.Group(v)); }
            }
            Label number = new Label(String.valueOf(i + 1)); number.getStyleClass().add("page-number"); Label from = DeskUi.muted(p.blank() ? "" : p.source > 0 ? sources.get(p.source).name : p.page != i ? "era a " + (p.page + 1) : ""); from.setWrapText(false); from.setMaxWidth(CELL - 74);
            HBox foot = new HBox(6, number, from); foot.setAlignment(Pos.CENTER_LEFT); VBox c = new VBox(6, sheet, foot); c.setPadding(new Insets(8)); c.getStyleClass().add("page-cell"); if (deck.chosen(i)) c.getStyleClass().add("chosen"); if (drop == i) c.getStyleClass().add("drop-before"); else if (drop == deck.size() && i == deck.size() - 1) c.getStyleClass().add("drop-after");
            HBox.setMargin(c, new Insets(4, 2, 4, 6)); c.setMinWidth(CELL - 8); c.setMaxWidth(CELL - 8); c.setAccessibleText("Página " + (i + 1));
            c.setUserData(i); if (picking) return c;
            c.setOnDragOver(e -> { boolean files = e.getDragboard().hasFiles(); if (dragged == null && !files) return; e.acceptTransferModes(files ? TransferMode.COPY : TransferMode.MOVE); int at = e.getX() > c.getWidth() / 2 ? i + 1 : i; if (at != drop) { drop = at; refresh(); } edge(e.getSceneY()); e.consume(); });
            c.setOnDragDropped(e -> { int at = Math.max(0, drop); drop = -1; if (dragged != null) { deck.moveChosen(at); e.setDropCompleted(true); again(); } else if (e.getDragboard().hasFiles()) { List<File> l = new ArrayList<>(e.getDragboard().getFiles()); e.setDropCompleted(true); Platform.runLater(() -> bring(l, false, at)); } e.consume(); });
            return c;
        }
        long last; /** Near the top or the bottom, the list goes on while dragging. */
        void edge(double sceneY) { Bounds b = localToScene(getBoundsInLocal()); int way = sceneY < b.getMinY() + 60 ? -1 : sceneY > b.getMaxY() - 60 ? 1 : 0; long now = System.currentTimeMillis(); if (way == 0 || now - last < 220) return; last = now; for (Node n : lookupAll(".scroll-bar")) if (n instanceof ScrollBar && ((ScrollBar) n).getOrientation() == Orientation.VERTICAL) { ScrollBar s = (ScrollBar) n; s.setValue(Math.max(s.getMin(), Math.min(s.getMax(), s.getValue() + way * .6 / Math.max(1, getItems().size())))); } }
    }

    // ---- o ecrã ----
    Button tool(String icon, String text, boolean selection, Runnable r) { Button b = DeskUi.button(text, false, r); b.setGraphic(DeskUi.icon(icon, 16)); b.setMinWidth(Region.USE_PREF_SIZE); if (selection) needs.add(b); return b; }
    static MenuItem item(String text, Runnable r) { MenuItem i = new MenuItem(text); i.setOnAction(e -> r.run()); return i; }
    Node view() {
        needs.clear(); info = DeskUi.muted(""); undo = DeskUi.iconButton("undo", "Anular (Ctrl+Z)", () -> { deck.undo(); grid.again(); }); redo = DeskUi.iconButton("redo", "Refazer (Ctrl+Y)", () -> { deck.redo(); grid.again(); }); save = DeskUi.button("Guardar PDF…", true, this::save); save.setMinWidth(Region.USE_PREF_SIZE);
        Label title = DeskUi.title("Organizar páginas"); VBox names = new VBox(2, title, info); HBox.setHgrow(names, Priority.ALWAYS); names.setMinWidth(0);
        HBox top = new HBox(10, DeskUi.iconButton("back", "Voltar", this::leave), names, undo, redo, save); top.setAlignment(Pos.CENTER_LEFT);
        Button replace = tool("swap", "Substituir", true, () -> {}), insert = tool("add", "Inserir", false, () -> {}), more = tool("more", "Mais", false, () -> {});
        replace.setOnAction(e -> menu(replace, item("Por páginas de outro PDF…", () -> choose(true, true)), item("Por imagens…", () -> choose(true, false)), item("Por uma página em branco", () -> { deck.replace(Collections.singletonList(new PageDeck.Page(-1, 0, 0))); grid.again(); })));
        insert.setOnAction(e -> menu(insert, item("Páginas de outro PDF…", () -> choose(false, true)), item("Imagens…", () -> choose(false, false)), item("Página em branco", () -> { deck.insert(place(), Collections.singletonList(new PageDeck.Page(-1, 0, 0))); grid.again(); })));
        more.setOnAction(e -> { CheckMenuItem n = new CheckMenuItem("Numerar as páginas ao guardar"); n.setSelected(numbers); n.setOnAction(x -> { numbers = n.isSelected(); paint(); }); menu(more, item("Seleccionar todas (Ctrl+A)", () -> { deck.every(); grid.again(); }), item("Seleccionar intervalo…", this::range), item("Seleccionar ímpares", () -> { deck.alternate(true); grid.again(); }), item("Seleccionar pares", () -> { deck.alternate(false); grid.again(); }), item("Inverter a selecção", () -> { deck.invert(); grid.again(); }), new SeparatorMenuItem(), item("Pôr pela ordem contrária", () -> { deck.reverse(); grid.again(); }), item("Dividir em vários PDF…", this::split), n); });
        FlowPane tools = new FlowPane(8, 8, tool("rotate", "Rodar", true, () -> turn(90)), replace, insert, tool("move", "Mover para…", true, this::move), tool("copy", "Duplicar", true, () -> { deck.duplicate(); grid.again(); }), tool("export", "Extrair…", true, this::extract), tool("trash", "Apagar", true, this::delete), more);
        grid = new Grid(deck, false, this::paint); VBox.setVgrow(grid, Priority.ALWAYS); VBox page = new VBox(14, top, tools, grid, DeskUi.muted("Arraste para mudar a ordem. Ctrl e Shift escolhem várias. Duplo clique mostra a página. Pode largar aqui PDF e imagens. O original nunca é alterado.")); page.setPadding(new Insets(24, 28, 16, 28)); page.getStyleClass().add("page");
        page.addEventFilter(KeyEvent.KEY_PRESSED, e -> { if (e.isShortcutDown() && e.getCode() == KeyCode.Z) { deck.undo(); grid.again(); e.consume(); } else if (e.isShortcutDown() && e.getCode() == KeyCode.Y) { deck.redo(); grid.again(); e.consume(); } else if (e.isShortcutDown() && e.getCode() == KeyCode.S) { save(); e.consume(); } else if (e.getCode() == KeyCode.DELETE) { delete(); e.consume(); } });
        paint(); Platform.runLater(grid::requestFocus); return page;
    }
    void menu(Node under, MenuItem... items) { ContextMenu m = new ContextMenu(items); m.show(under, Side.BOTTOM, 0, 4); }
    ContextMenu actions() { return new ContextMenu(item("Rodar para a direita", () -> turn(90)), item("Rodar para a esquerda", () -> turn(-90)), item("Rodar 180°", () -> turn(180)), new SeparatorMenuItem(), item("Substituir por páginas de outro PDF…", () -> choose(true, true)), item("Substituir por imagens…", () -> choose(true, false)), item("Mover para…", this::move), item("Duplicar", () -> { deck.duplicate(); grid.again(); }), item("Extrair para um PDF novo…", this::extract), new SeparatorMenuItem(), item("Apagar", this::delete)); }
    void paint() {
        draft();
        if (info == null || deck == null) return; int n = deck.count(); info.setText(file.getName() + " · " + deck.size() + (deck.size() == 1 ? " página" : " páginas") + (n == 0 ? "" : " · " + n + (n == 1 ? " escolhida: " : " escolhidas: ") + deck.label()) + (numbers ? " · numeradas ao guardar" : ""));
        undo.setDisable(!deck.canUndo()); redo.setDisable(!deck.canRedo()); for (Button b : needs) b.setDisable(n == 0); save.setDisable(!numbers && deck.save().equals(saved));
    }
    int place() { int last = -1; for (int i = 0; i < deck.size(); i++) if (deck.chosen(i)) last = i; return last < 0 ? deck.size() : last + 1; }
    void turn(int by) { deck.turn(by); grid.again(); }
    void delete() { if (deck.count() == 0) return; if (!deck.delete()) { d.status("O documento tem de ficar com pelo menos uma página."); return; } grid.again(); d.status("Páginas apagadas. Ctrl+Z anula."); }
    void range() { String t = DeskUi.ask("Seleccionar páginas", "Por exemplo 1-3, 7, 10-", deck.count() == 0 ? "" : deck.label()); if (t == null) return; if (!deck.choose(t)) DeskUi.info("Intervalo inválido", "O documento tem " + deck.size() + " páginas. Escreva por exemplo 1-3, 7."); grid.again(); }
    void move() { String t = DeskUi.ask("Mover para a posição", "Posição da primeira página (1 a " + (deck.size() - deck.count() + 1) + ")", "1"); if (t == null) return; try { int to = Integer.parseInt(t.trim()); int max = deck.size() - deck.count() + 1; if (to < 1 || to > max) throw new NumberFormatException(); int rest = 0, before = 0; while (before < deck.size() && rest < to - 1) if (!deck.chosen(before++)) rest++; deck.moveChosen(before); grid.again(); } catch (NumberFormatException e) { DeskUi.info("Posição inválida", "Escreva um número de 1 a " + (deck.size() - deck.count() + 1) + "."); } }
    void preview(int i) {
        PageDeck.Page p = deck.get(i); if (p.blank()) return; d.run("A abrir a página…", () -> thumbs.worker.submit(() -> thumbs.render(p, 1100)).get(), b -> {
            ImageView v = new ImageView(SwingFXUtils.toFXImage(b, null)); v.setRotate(p.turn); v.setPreserveRatio(true); double h = Math.max(300, d.stage.getHeight() - 220); if (p.turn % 180 == 0) v.setFitHeight(h); else v.setFitWidth(h);
            Dialog<Void> box = new Dialog<>(); box.setTitle("Seeky"); box.setHeaderText("Página " + (i + 1)); box.getDialogPane().setContent(new StackPane(new javafx.scene.Group(v))); box.getDialogPane().getButtonTypes().add(ButtonType.CLOSE); DeskUi.style(box.getDialogPane()); box.initOwner(d.stage); box.show();
        });
    }

    // ---- páginas de fora ----
    void choose(boolean replace, boolean pdf) {
        FileChooser c = new FileChooser(); c.setTitle(pdf ? "Escolher PDF" : "Escolher imagens"); c.setInitialDirectory(file.getParentFile()); c.getExtensionFilters().add(pdf ? new FileChooser.ExtensionFilter("PDF", "*.pdf") : new FileChooser.ExtensionFilter("Imagens", IMAGES)); List<File> l = c.showOpenMultipleDialog(d.stage); if (l != null && !l.isEmpty()) bring(l, replace, place());
    }
    void bring(List<File> files, boolean replace, int at) {
        List<File> good = new ArrayList<>(); for (File f : files) if (pdf(f) || picture(f)) good.add(f); if (good.isEmpty()) { DeskUi.info("Nada para juntar", "Escolha ficheiros PDF ou imagens."); return; }
        d.run("A ler…", () -> { List<PageWriter.Source> l = new ArrayList<>(); for (File f : good) l.add(read(f)); return l; }, l -> {
            int first = sources.size(); sources.addAll(l); List<PageDeck.Page> all = new ArrayList<>(); for (int i = first; i < sources.size(); i++) all.addAll(pages(i));
            if (l.size() == 1 && !l.get(0).picture && all.size() > 1) { all = pick(l.get(0).name, all, replace); if (all == null || all.isEmpty()) return; }
            if (!(replace ? deck.replace(all) : deck.insert(at, all))) { d.status("O documento ficaria com páginas a mais."); return; } grid.again();
        });
    }
    /** The pages of the other PDF, to choose with the mouse; null when cancelled. */
    List<PageDeck.Page> pick(String name, List<PageDeck.Page> all, boolean replace) {
        PageDeck other = new PageDeck(); other.insert(0, all); other.none(); return picker(name, other, replace).showAndWait().filter(b -> b.getButtonData() == ButtonBar.ButtonData.OK_DONE).isPresent() ? other.selection() : null;
    }
    Alert picker(String name, PageDeck other, boolean replace) {
        Alert box = new Alert(Alert.AlertType.NONE); box.initOwner(d.stage); box.setTitle("Seeky"); ButtonType use = new ButtonType("Usar", ButtonBar.ButtonData.OK_DONE); box.getDialogPane().getButtonTypes().addAll(use, ButtonType.CANCEL); Button ok = (Button) box.getDialogPane().lookupButton(use);
        box.setHeaderText((replace ? "Páginas que entram" : "Páginas a inserir") + " · " + name); Grid g = new Grid(other, true, () -> { ok.setDisable(other.count() == 0); ok.setText(other.count() == 0 ? "Usar" : "Usar " + other.count() + (other.count() == 1 ? " página" : " páginas")); }); g.setPrefSize(Math.min(900, d.stage.getWidth() - 160), Math.min(560, d.stage.getHeight() - 260));
        TextField which = new TextField(); which.setPromptText("1-3, 7"); which.textProperty().addListener((o, x, t) -> { if (other.choose(t)) g.again(); }); Button every = DeskUi.button("Todas", false, () -> { other.every(); g.again(); });
        box.getDialogPane().setContent(new VBox(10, DeskUi.row(DeskUi.text("Páginas"), which, every), g)); DeskUi.style(box.getDialogPane()); return box;
    }

    // ---- guardar ----
    String base() { return file.getName().replaceFirst("(?i)\\.pdf$", ""); }
    File ask(String name) {
        FileChooser c = new FileChooser(); c.setTitle("Guardar o PDF novo"); c.setInitialDirectory(file.getParentFile()); c.setInitialFileName(name); c.getExtensionFilters().add(new FileChooser.ExtensionFilter("PDF", "*.pdf")); File to = c.showSaveDialog(d.stage); if (to == null) return null; if (!to.getName().toLowerCase(Locale.ROOT).endsWith(".pdf")) to = new File(to.getPath() + ".pdf");
        if (original(to, sources)) { DeskUi.info("Escolha outro nome", "«" + to.getName() + "» é um dos originais, que ficam como estão."); return null; } return to;
    }
    /** The same file by another name, letter case, shortcut or link is still the original. */
    static boolean original(File to, List<PageWriter.Source> sources) {
        for (PageWriter.Source s : sources) { if (s.file.getAbsoluteFile().equals(to.getAbsoluteFile())) return true; if (to.exists()) try { if (Files.isSameFile(s.file.toPath(), to.toPath())) return true; } catch (IOException | RuntimeException e) { return true; } } return false;
    }
    /** Written beside its place first: a failure half-way never leaves a broken PDF. */
    static List<String> write(List<PageDeck.Page> pages, List<PageWriter.Source> sources, File to, int numbers) throws IOException {
        File part = File.createTempFile("seeky-", ".part", to.getAbsoluteFile().getParentFile()); try { List<String> notes = PageWriter.write(pages, sources, part, numbers, PICTURES, null); if (original(to, sources)) throw new IOException("«" + to.getName() + "» é um dos originais, que ficam como estão."); Files.move(part.toPath(), to.toPath(), StandardCopyOption.REPLACE_EXISTING); return notes; } finally { part.delete(); }
    }
    void save() {
        if (save.isDisabled()) return; File to = ask(base() + " (organizado).pdf"); if (to == null) return; List<PageDeck.Page> pages = new ArrayList<>(deck.all()); List<PageWriter.Source> from = new ArrayList<>(sources); int n = numbers ? 1 : 0; String mark = deck.save();
        d.run("A guardar " + to.getName() + "…", () -> write(pages, from, to, n), notes -> { saved = mark; draft(); paint(); look(notes); done(to); });
    }
    void done(File f) { ButtonType open = new ButtonType("Abrir", ButtonBar.ButtonData.OK_DONE), folder = new ButtonType("Mostrar na pasta", ButtonBar.ButtonData.OTHER); Alert a = new Alert(Alert.AlertType.INFORMATION, f.getPath() + (deck != null && !sources.isEmpty() && PageDeck.leavesOut(deck.all(), sources.get(0).pages) ? "\n\n" + PageDeck.SECRET : ""), open, folder, ButtonType.CLOSE); a.setTitle("Seeky"); a.setHeaderText("PDF guardado"); DeskUi.style(a.getDialogPane()); a.initOwner(d.stage); ButtonType got = a.showAndWait().orElse(ButtonType.CLOSE); if (got == open) { d.open("reader"); d.reader.open(f); } else if (got == folder) DeskFiles.system(f.getParentFile()); }
    void extract() { if (deck.count() == 0) return; File to = ask(base() + " (p. " + deck.label().replace(", ", " ") + ").pdf"); if (to == null) return; List<PageDeck.Page> pages = deck.selection(); List<PageWriter.Source> from = new ArrayList<>(sources); d.run("A guardar " + to.getName() + "…", () -> write(pages, from, to, 0), notes -> { look(notes); done(to); }); }
    static void look(List<String> notes) { if (!notes.isEmpty()) DeskUi.info("Confirme o PDF novo", String.join("\n\n", notes)); }
    /** All the parts, or none: they are written together and only then take their names. */
    static List<File> split(List<PageDeck.Page> pages, List<PageWriter.Source> from, File dir, String base, List<int[]> parts) throws IOException {
        Path stage = Files.createTempDirectory(dir.toPath(), ".seeky-dividir-"); List<File> made = new ArrayList<>(); boolean good = false;
        try { for (int i = 0; i < parts.size(); i++) { int[] p = parts.get(i); PageWriter.write(pages.subList(p[0], p[1] + 1), from, stage.resolve("" + i).toFile(), 0, PICTURES, null); }
            for (int i = 0; i < parts.size(); i++) { int[] p = parts.get(i); File to = SyncWire.unique(dir, base + " (p. " + (p[0] + 1) + "-" + (p[1] + 1) + ").pdf"); Files.move(stage.resolve("" + i), to.toPath()); made.add(to); } good = true; return made;
        } finally { if (!good) for (File f : made) f.delete(); DeskUpdates.deleteTree(stage.toFile()); }
    }
    void split() {
        String t = DeskUi.ask("Dividir em vários PDF", "Quantas páginas em cada um?", "10"); if (t == null) return; int each; try { each = Integer.parseInt(t.trim()); } catch (NumberFormatException e) { each = 0; } if (each < 1 || each >= deck.size()) { DeskUi.info("Número inválido", "Escreva um número de 1 a " + (deck.size() - 1) + "."); return; }
        javafx.stage.DirectoryChooser c = new javafx.stage.DirectoryChooser(); c.setTitle("Pasta para os PDF"); c.setInitialDirectory(file.getParentFile()); File dir = c.showDialog(d.stage); if (dir == null) return; List<PageDeck.Page> pages = new ArrayList<>(deck.all()); List<PageWriter.Source> from = new ArrayList<>(sources); List<int[]> parts = PageDeck.parts(pages.size(), each); String base = base();
        d.run("A dividir em " + parts.size() + " ficheiros…", () -> split(pages, from, dir, base, parts), x -> { d.status(parts.size() + " ficheiros guardados em " + dir.getName() + "."); DeskFiles.system(dir); });
    }
    void leave() { if (dirty() && !DeskUi.confirm("Sair sem guardar?", "As páginas foram organizadas mas ainda não guardou o PDF novo.")) return; forget(); thumbs.close(); file = null; deck = null; info = null; d.open(d.current == null || d.current.isEmpty() ? "files" : d.current); }
}
