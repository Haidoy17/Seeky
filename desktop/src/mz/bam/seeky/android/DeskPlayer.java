package mz.bam.seeky.android;

import javafx.animation.*;
import javafx.application.Platform;
import javafx.geometry.*;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.*;
import javafx.scene.image.*;
import javafx.scene.input.*;
import javafx.scene.layout.*;
import javafx.util.Duration;
import java.io.File;
import java.util.*;

/**
 * 5.103 · O leitor de música do computador, ao lado da biblioteca e com tudo o que há no telemóvel: a capa inteira sobre
 * uma cópia desfocada dela própria, a letra em grande, a fila, o equalizador, a velocidade e o temporizador. É sempre
 * uma sala escura, com a cor do tema escolhido.
 */
final class DeskPlayer {
    static final String[] TABS = {"Capa", "Letra", "Fila", "Equalizador"};
    static final int COVER = 0, LYRICS = 1, QUEUE = 2, SOUND = 3;
    static final double[] SPEEDS = {.5, .75, .9, 1, 1.1, 1.25, 1.5, 1.75, 2}; static final int[] TIMERS = {15, 30, 45, 60, 90};

    final DeskMain d; final DeskMedia m; final StackPane pane = new StackPane(); final Backdrop back = new Backdrop(); final Region veil = new Region();
    final HBox top = new HBox(6), tabs = new HBox(2); final Stage stage = new Stage(); final VBox foot = new VBox(6); final Cover cover = new Cover(); final Label verse = new Label();
    final Label title = new Label(), who = new Label(), passed = new Label("0:00"), whole = new Label("0:00"); final Slider seek = new Slider(0, 1, 0), volume = new Slider(0, 1, .8); boolean seeking;
    final DeskArt.Thumb small = new DeskArt.Thumb(52, 14); final Button heart = new Button("♡"), play = new Button(), mix, again, mute, speed = new Button("1×"), timer = new Button(); final Button smaller, bigger, write, options, more, leave;
    final ListView<DeskLibrary.Track> queue = new ListView<>(); int tab; DeskThemes.Theme night; Runnable onBack; private int cols = -1; private String art = "";

    DeskPlayer(DeskMain d, DeskMedia m) {
        this.d = d; this.m = m; try { tab = Math.max(0, Math.min(3, Integer.parseInt(d.store.get("player_tab", "1")))); } catch (NumberFormatException e) { tab = LYRICS; }
        pane.getStyleClass().add("player-pane"); pane.setMinSize(0, 0); veil.setMouseTransparent(true);
        // topo: separadores, tamanho da letra e menus
        tabs.setAlignment(Pos.CENTER_LEFT); tabs.setPadding(new Insets(3)); top.setAlignment(Pos.CENTER_LEFT);
        smaller = text("A−", "Letra mais pequena", () -> m.lyrics.resize(-2)); bigger = text("A+", "Letra maior", () -> m.lyrics.resize(2)); options = DeskUi.iconButton("lyrics", "Letra: procurar, transcrever, editar", () -> {}); options.setOnAction(e -> m.lyrics.menu().show(options, Side.BOTTOM, 0, 4));
        write = DeskUi.iconButton("sparkle", "Transcrever com IA: escreve a letra a partir do som", () -> { if (m.lyrics.writer.running(m.lyrics.song)) m.lyrics.writer.cancel(); else m.lyrics.transcribe(); });
        more = DeskUi.iconButton("more", "Mais opções", () -> {}); more.setOnAction(e -> menu().show(more, Side.BOTTOM, 0, 4)); leave = DeskUi.iconButton("back", "Voltar à biblioteca", () -> { if (onBack != null) onBack.run(); }); leave.setVisible(false); leave.setManaged(false);
        // meio
        verse.getStyleClass().add("player-verse"); verse.setWrapText(true); verse.setAlignment(Pos.CENTER); verse.setTextAlignment(javafx.scene.text.TextAlignment.CENTER); verse.textProperty().bind(m.lyrics.verse); queue(); VBox.setVgrow(stage, Priority.ALWAYS);
        // em baixo: título, tempo e comandos
        title.getStyleClass().add("player-title"); title.textProperty().bind(m.now.textProperty()); who.getStyleClass().add("muted"); who.textProperty().bind(m.who.textProperty()); heart.getStyleClass().add("heart"); heart.setTooltip(new Tooltip("Favorita")); heart.setAccessibleText("Favorita"); heart.setOnAction(e -> favorite());
        seek.setMaxWidth(Double.MAX_VALUE); seek.setAccessibleText("Posição na música"); HBox.setHgrow(seek, Priority.ALWAYS); track(seek); passed.getStyleClass().add("muted"); whole.getStyleClass().add("muted"); passed.setMinWidth(38); whole.setMinWidth(38); passed.setAlignment(Pos.CENTER_RIGHT);
        seek.valueChangingProperty().addListener((o, a, b) -> { seeking = b; if (!b) go(); }); seek.setOnMousePressed(e -> seeking = true); seek.setOnMouseReleased(e -> { seeking = false; go(); }); seek.setOnKeyReleased(e -> { if (e.getCode().isArrowKey()) go(); }); seek.valueProperty().addListener((o, a, b) -> { if (seeking) passed.setText(clock((long) (b.doubleValue() * m.length()))); });
        m.at.addListener((o, a, b) -> time()); m.total.addListener((o, a, b) -> time());
        volume.valueProperty().bindBidirectional(m.volume.valueProperty()); volume.setAccessibleText("Volume"); volume.setPrefWidth(110); volume.setMinWidth(60); track(volume);
        play.setMinSize(56, 56); foot.setMinHeight(Region.USE_PREF_SIZE); play.getStyleClass().addAll("round", "play-big"); play.setTooltip(new Tooltip("Tocar / pausa (espaço)")); play.setAccessibleText("Tocar ou pausa"); play.setOnAction(e -> m.toggle()); DeskMedia.follow(play, m.playing, 26);
        mix = DeskUi.iconButton("shuffle", "Aleatório", () -> { m.shuffle = !m.shuffle; d.store.put("media_shuffle", m.shuffle ? "1" : "0"); d.status(m.shuffle ? "Aleatório ligado" : "Aleatório desligado"); states(); });
        again = DeskUi.iconButton("repeat", "Repetir", () -> { m.repeat = (m.repeat + 1) % 3; d.store.put("media_repeat", "" + m.repeat); d.status(m.repeat == 0 ? "Repetir desligado" : m.repeat == 1 ? "Repetir tudo" : "Repetir esta faixa"); states(); });
        mute = DeskUi.iconButton("speaker", "Sem som", () -> { m.muted = !m.muted; m.applyVolume(); states(); });
        speed.getStyleClass().add("flat"); speed.setTooltip(new Tooltip("Velocidade")); speed.setAccessibleText("Velocidade"); speed.setOnAction(e -> speeds().show(speed, Side.TOP, 0, -4)); timer.getStyleClass().add("flat"); timer.setGraphic(DeskUi.icon("timer", 18)); timer.setTooltip(new Tooltip("Temporizador: parar de tocar daqui a pouco")); timer.setAccessibleText("Temporizador"); timer.setOnAction(e -> timers().show(timer, Side.TOP, 0, -4));
        Timeline clock = new Timeline(new KeyFrame(Duration.seconds(10), e -> states())); clock.setCycleCount(Animation.INDEFINITE); clock.play(); m.playing.addListener((o, a, b) -> cover.spin()); m.volume.valueProperty().addListener(o -> states());

        VBox body = new VBox(12, top, stage, foot); body.setPadding(new Insets(12, 22, 16, 22)); body.setMinSize(0, 0); pane.getChildren().addAll(back, veil, body); pane.widthProperty().addListener((o, a, b) -> arrange()); pane.sceneProperty().addListener((o, a, b) -> { cover.spin(); listen(); });
        theme(); choose(tab); trackChanged();
    }
    static Button text(String label, String tip, Runnable run) { Button b = new Button(label); b.getStyleClass().addAll("round", "letter"); b.setTooltip(new Tooltip(tip)); b.setAccessibleText(tip); b.setOnAction(e -> run.run()); return b; }
    static String clock(long ms) { return LyricsText.clock(ms); }
    /** Pinta a parte já percorrida de uma barra. */
    static void track(Slider s) {
        s.getStyleClass().add("filled"); Runnable paint = () -> { Node t = s.lookup(".track"); if (t == null) return; double w = s.getWidth(), p = (s.getValue() - s.getMin()) / Math.max(1e-6, s.getMax() - s.getMin()); boolean middle = s.getMin() < 0; double px = w > 20 ? (6 + p * (w - 12)) / w * 100 : p * 100, a = middle ? Math.min(50, px) : 0, b = middle ? Math.max(50, px) : px;
            t.setStyle(String.format(Locale.ROOT, "-fx-background-color: linear-gradient(to right, -seeky-line 0%%, -seeky-line %1$.2f%%, -seeky-accent %1$.2f%%, -seeky-accent %2$.2f%%, -seeky-line %2$.2f%%, -seeky-line 100%%);", a, b)); };
        s.valueProperty().addListener(o -> paint.run()); s.widthProperty().addListener(o -> paint.run()); s.skinProperty().addListener(o -> Platform.runLater(paint));
    }

    // ---------------------------------------------------------------- estado
    void theme() {
        night = DeskArt.night(DeskThemes.current); pane.setStyle(night.css()); m.equalizer.theme = night; m.equalizer.graph.draw(); cover.disc(); shade();
    }
    void shade() { Image soft = back.view.getImage(); double a = soft == null ? 1 : DeskArt.veil(soft, night.bg, night.muted); int bg = night.bg; String c = (bg >> 16 & 255) + "," + (bg >> 8 & 255) + "," + (bg & 255); veil.setStyle(String.format(Locale.ROOT, "-fx-background-color: linear-gradient(to bottom, rgba(%s,%.3f), rgba(%s,%.3f));", c, a, c, Math.min(1, a + .10))); }
    void trackChanged() {
        DeskLibrary.Track t = m.track(); String path = t == null ? "" : t.path; states(); time(); queueChanged(); arrange(); if (path.equals(art) && t != null) return; art = path;
        small.show(t == null ? List.of() : List.of(path), "music"); cover.set(null); if (t == null) { back.set(null); shade(); return; }
        DeskArt.WORK.execute(() -> {
            if (!path.equals(art)) return; File jpg = new File(path).isFile() ? DeskArt.file(new File(path)) : null; Image big = jpg == null ? null : DeskArt.sized(jpg, DeskArt.SIDE), edges = big == null ? null : DeskArt.feathered(big), soft = big == null ? null : DeskArt.soft(big);
            Platform.runLater(() -> { if (!path.equals(art)) return; cover.set(edges); back.set(soft); shade(); });
        });
    }
    private boolean liked(DeskLibrary.Track t) { try { return t != null && d.store.count("SELECT COUNT(*) FROM tracks WHERE path=? AND favorite=1", t.path) > 0; } catch (java.sql.SQLException e) { return false; } }
    void favorite() {
        DeskLibrary.Track t = m.track(); if (t == null) return; boolean on = !liked(t); try { d.store.update("UPDATE tracks SET favorite=? WHERE path=?", on ? 1 : 0, t.path); } catch (java.sql.SQLException ignored) {}
        t.favorite = on; states(); if (d.music.shown != null) { for (Object o : d.music.shown.getItems()) if (o instanceof DeskLibrary.Track && ((DeskLibrary.Track) o).path.equals(t.path)) ((DeskLibrary.Track) o).favorite = on; d.music.shown.refresh(); }
    }
    void states() {
        DeskLibrary.Track t = m.track(); boolean on = liked(t); heart.setText(on ? "♥" : "♡"); heart.setVisible(t != null); mark(mix, m.shuffle); mix.getTooltip().setText(m.shuffle ? "Aleatório: ligado" : "Aleatório: desligado"); mark(again, m.repeat > 0); again.setGraphic(DeskUi.icon(m.repeat == 2 ? "repeat1" : "repeat", 20)); again.getTooltip().setText(m.repeat == 0 ? "Repetir: desligado" : m.repeat == 1 ? "Repetir: tudo" : "Repetir: esta faixa");
        boolean silent = m.muted || m.volume.getValue() < .005; mute.setGraphic(DeskUi.icon(silent ? "mute" : "speaker", 18)); mark(mute, m.muted); speed.setText(number(m.rate) + "×"); mark(speed, m.rate != 1);
        long left = m.sleepAt - System.currentTimeMillis(); timer.setText(m.sleepAtEnd ? "no fim" : m.sleepAt > 0 ? Math.max(1, (left + 59999) / 60000) + " min" : ""); mark(timer, m.sleepAtEnd || m.sleepAt > 0);
    }
    static void mark(Button b, boolean on) { b.getStyleClass().remove("on"); if (on) b.getStyleClass().add("on"); }
    static String number(double v) { String s = String.format(Locale.ROOT, "%.2f", v).replaceAll("0+$", "").replaceAll("\\.$", ""); return s.replace('.', ','); }
    void time() { long at = m.position(), all = m.length(); if (!seeking) { passed.setText(clock(at)); seek.setValue(all > 0 ? Math.min(1, at / (double) all) : 0); } whole.setText(clock(all)); seek.setDisable(all <= 0); }
    void go() { if (m.length() > 0) m.seek((long) (seek.getValue() * m.length())); }
    void listen() { m.equalizer.listen(tab == SOUND && pane.getScene() != null); }

    // ---------------------------------------------------------------- separadores e disposição
    void choose(int which) {
        tab = which; d.store.put("player_tab", "" + which); tabs.getChildren().clear(); List<ToggleButton> all = new ArrayList<>();
        for (int i = 0; i < TABS.length; i++) { int n = i; ToggleButton b = new ToggleButton(TABS[i]); b.getStyleClass().add("chip"); b.setSelected(i == tab); b.setOnAction(e -> choose(n)); all.add(b); } tabs.getChildren().addAll(all); DeskGlass.tabs(tabs, "player", all, tab);
        top.getChildren().setAll(leave, tabs, DeskUi.grow()); if (tab == LYRICS) top.getChildren().addAll(smaller, bigger, write, options); top.getChildren().add(more); if (tab == QUEUE) queueChanged(); listen(); arrange();
    }
    /** Capa ao lado do resto quando há largura; senão, uma coisa de cada vez. */
    boolean side() { return pane.getWidth() - 44 >= 640 && (tab == LYRICS || tab == QUEUE); }
    void arrange() {
        double w = pane.getWidth() - 44; if (w <= 0) return; boolean side = side(); Node content = tab == LYRICS ? m.lyrics.view : tab == QUEUE ? queue : tab == SOUND ? m.equalizer.view : null;
        List<Node> want = new ArrayList<>(); if (side || tab == COVER) want.add(cover); if (tab == COVER) want.add(verse); if (content != null) want.add(content); if (!stage.getChildren().equals(want)) stage.getChildren().setAll(want); stage.requestLayout(); cover.spin();
        int form = (w >= 620 ? 2 : 1) + (side || tab == COVER ? 0 : 10); if (form == cols) return; cols = form; boolean covered = form < 10;
        VBox words = new VBox(1, title, who); words.setMinWidth(0); HBox.setHgrow(words, Priority.ALWAYS); HBox head = new HBox(12); head.setAlignment(Pos.CENTER_LEFT); if (!covered) head.getChildren().add(small); head.getChildren().addAll(words, heart); head.setMinHeight(52);
        HBox line = new HBox(10, passed, seek, whole); line.setAlignment(Pos.CENTER); int s = m.skipSeconds();
        HBox keys = new HBox(w < 420 ? 2 : 8, mix, DeskUi.iconButton("prev", "Anterior (Ctrl+←)", m::previous), DeskUi.iconButton("rewind", "Recuar " + s + " s (←)", () -> m.jump(-1)), play, DeskUi.iconButton("forward", "Avançar " + s + " s (→)", () -> m.jump(1)), DeskUi.iconButton("next", "Seguinte (Ctrl+→)", m::next), again); keys.setAlignment(Pos.CENTER);
        HBox left = new HBox(4, speed, timer), right = new HBox(4, mute, volume); left.setAlignment(Pos.CENTER_LEFT); right.setAlignment(Pos.CENTER_RIGHT); foot.getChildren().setAll(head, line);
        if (form % 10 == 2) { left.setPrefWidth(150); right.setPrefWidth(150); left.setMinWidth(0); right.setMinWidth(0); HBox.setHgrow(left, Priority.ALWAYS); HBox.setHgrow(right, Priority.ALWAYS); HBox row = new HBox(left, keys, right); row.setAlignment(Pos.CENTER); foot.getChildren().add(row); }
        else foot.getChildren().addAll(keys, new HBox(left, DeskUi.grow(), right));
    }
    /** O meio do leitor: a capa (e o verso por baixo), ou a capa à esquerda e a letra ou a fila à direita. */
    final class Stage extends Pane {
        Stage() { setMinSize(0, 0); javafx.scene.shape.Rectangle clip = new javafx.scene.shape.Rectangle(); clip.widthProperty().bind(widthProperty()); clip.heightProperty().bind(heightProperty()); setClip(clip); }
        @Override protected double computePrefHeight(double w) { return 300; }
        @Override protected void layoutChildren() {
            double w = getWidth(), h = getHeight(), x = 0; boolean side = side();
            if (tab == COVER) { double under = h > 260 ? 58 : 0, s = Math.max(0, Math.min(w, h - under)); cover.resizeRelocate((w - s) / 2, (h - under - s) / 2, s, s); verse.setVisible(under > 0); verse.resizeRelocate(0, h - under + 4, w, Math.max(0, under - 6)); return; }
            if (side) { double s = Math.min(h, w * .40); cover.resizeRelocate(0, (h - s) / 2, s, s); x = s + 30; }
            for (Node n : getChildren()) if (n != cover) n.resizeRelocate(x, 0, Math.max(0, w - x), h);
        }
    }
    /** O fundo: a capa muito desfocada a encher o leitor. */
    static final class Backdrop extends Region {
        final ImageView view = new ImageView(); Backdrop() { getChildren().add(view); view.setSmooth(true); setMouseTransparent(true); setMinSize(0, 0); }
        void set(Image i) { view.setImage(i); requestLayout(); }
        @Override protected void layoutChildren() { Image i = view.getImage(); double w = getWidth(), h = getHeight(); if (i == null || w <= 0 || h <= 0) return; double k = Math.max(w / i.getWidth(), h / i.getHeight()), vw = w / k, vh = h / k; view.setViewport(new Rectangle2D((i.getWidth() - vw) / 2, (i.getHeight() - vh) / 2, vw, vh)); view.setFitWidth(w); view.setFitHeight(h); }
    }
    /** A capa com as bordas esbatidas; sem capa, um disco que roda enquanto a música toca. */
    final class Cover extends Region {
        final ImageView view = new ImageView(); final Canvas vinyl = new Canvas(640, 640); final RotateTransition turn = new RotateTransition(Duration.seconds(9), vinyl);
        Cover() { getChildren().addAll(vinyl, view); view.setPreserveRatio(true); view.setSmooth(true); turn.setByAngle(360); turn.setInterpolator(Interpolator.LINEAR); turn.setCycleCount(Animation.INDEFINITE); setMinSize(0, 0); setCursor(javafx.scene.Cursor.HAND); setOnMouseClicked(e -> { if (e.getButton() == MouseButton.PRIMARY) choose(tab == COVER ? LYRICS : COVER); }); vinyl.setCache(true); vinyl.setCacheHint(javafx.scene.CacheHint.ROTATE); setAccessibleText("Capa"); }
        void disc() { DeskArt.disc(vinyl.getGraphicsContext2D(), 640, night.accent); }
        void set(Image i) { view.setImage(i); vinyl.setVisible(i == null); requestLayout(); spin(); if (i != null && d.nav != null && d.nav.animate) { FadeTransition f = new FadeTransition(Duration.millis(360), view); f.setFromValue(0); f.setToValue(1); f.play(); } }
        void spin() { boolean go = m.playing.get() && vinyl.isVisible() && getParent() != null && pane.getScene() != null; if (go) turn.play(); else turn.pause(); }
        @Override protected void layoutChildren() {
            double w = getWidth(), h = getHeight(), s = Math.min(w, h) * .94; vinyl.setScaleX(s / 640); vinyl.setScaleY(s / 640); vinyl.relocate((w - 640) / 2, (h - 640) / 2); Image i = view.getImage(); if (i == null) return;
            double k = Math.min(w / i.getWidth(), h / i.getHeight()); view.setFitWidth(i.getWidth() * k); view.setFitHeight(i.getHeight() * k); view.relocate((w - i.getWidth() * k) / 2, (h - i.getHeight() * k) / 2);
        }
    }

    // ---------------------------------------------------------------- fila
    private void queue() {
        queue.getStyleClass().add("library-list"); Label none = DeskUi.muted("A fila está vazia. Duplo clique numa música para a tocar, ou botão direito → Adicionar à fila."); queue.setPlaceholder(none);
        queue.setCellFactory(v -> new ListCell<DeskLibrary.Track>() {
            final DeskArt.Thumb art = new DeskArt.Thumb(42, 12); final Label name = DeskUi.heading(""), by = DeskUi.muted(""); final Button out = DeskUi.iconButton("close", "Tirar da fila", () -> remove(getIndex())); final HBox row;
            { name.setWrapText(false); by.setWrapText(false); out.getStyleClass().add("quiet"); VBox words = new VBox(1, name, by); words.setMinWidth(0); HBox.setHgrow(words, Priority.ALWAYS); row = new HBox(12, art, words, out); row.setAlignment(Pos.CENTER_LEFT); prefWidthProperty().bind(queue.widthProperty().subtract(24));
              setOnMouseClicked(e -> { if (!isEmpty() && e.getButton() == MouseButton.PRIMARY && e.getClickCount() == 2) { if (m.index >= 0) m.history.add(m.index); m.start(getIndex()); } });
              setOnDragDetected(e -> { if (isEmpty()) return; Dragboard b = startDragAndDrop(TransferMode.MOVE); ClipboardContent c = new ClipboardContent(); c.putString("fila:" + getIndex()); b.setContent(c); e.consume(); });
              setOnDragOver(e -> { if (!isEmpty() && from(e) >= 0) { e.acceptTransferModes(TransferMode.MOVE); setOpacity(.55); } e.consume(); }); setOnDragExited(e -> setOpacity(1)); setOnDragDropped(e -> { int a = from(e); if (a >= 0 && !isEmpty()) move(a, getIndex()); e.setDropCompleted(a >= 0); e.consume(); }); }
            @Override protected void updateItem(DeskLibrary.Track t, boolean none) {
                super.updateItem(t, none); getStyleClass().removeAll("track-cell", "playing"); if (none || t == null) { setGraphic(null); return; } boolean here = getIndex() == m.index; getStyleClass().add("track-cell"); if (here) getStyleClass().add("playing"); name.setText(t.title); by.setText(t.artist.isEmpty() ? "Artista desconhecido" : t.artist); art.show(List.of(t.path), "music"); art.playing.setVisible(here); setGraphic(row);
            }
        });
    }
    static int from(DragEvent e) { String s = e.getDragboard().getString(); try { return s != null && s.startsWith("fila:") ? Integer.parseInt(s.substring(5)) : -1; } catch (NumberFormatException x) { return -1; } }
    void queueChanged() { queue.getItems().setAll(m.queue); if (tab == QUEUE && m.index > 3) Platform.runLater(() -> queue.scrollTo(Math.max(0, m.index - 2))); }
    /** Muda uma música de lugar sem interromper a que está a tocar. */
    void move(int a, int b) {
        if (a == b || a < 0 || b < 0 || a >= m.queue.size() || b >= m.queue.size()) return; m.queue.add(b, m.queue.remove(a)); m.index = moved(m.index, a, b); m.history.clear(); queue.getItems().setAll(m.queue);
    }
    static int moved(int index, int a, int b) { return index == a ? b : a < index && b >= index ? index - 1 : a > index && b <= index ? index + 1 : index; }
    void remove(int i) {
        if (i < 0 || i >= m.queue.size()) return; if (i == m.index) { d.status("Esta música está a tocar. Passe à seguinte para a tirar da fila."); return; } m.queue.remove(i); if (i < m.index) m.index--; m.history.clear(); queue.getItems().setAll(m.queue);
    }

    // ---------------------------------------------------------------- menus
    ContextMenu speeds() { ContextMenu c = new ContextMenu(); for (double v : SPEEDS) c.getItems().add(DeskLyrics.check(number(v) + "×" + (v == 1 ? " · normal" : ""), Math.abs(m.rate - v) < .001, on -> { m.rate(v); states(); })); return c; }
    ContextMenu timers() {
        ContextMenu c = new ContextMenu(); for (int t : TIMERS) c.getItems().add(DeskLyrics.item("Parar daqui a " + t + " minutos", true, () -> { m.sleep(t); states(); d.status("O som pára daqui a " + t + " minutos."); }));
        c.getItems().add(DeskLyrics.item("Parar no fim desta música", m.track() != null, () -> { m.sleep(-1); states(); d.status("O som pára no fim desta música."); })); if (m.sleepAtEnd || m.sleepAt > 0) c.getItems().addAll(new SeparatorMenuItem(), DeskLyrics.item("Desligar o temporizador", true, () -> { m.sleep(0); states(); })); return c;
    }
    ContextMenu menu() {
        DeskLibrary.Track t = m.track(); boolean on = t != null; ContextMenu c = new ContextMenu();
        c.getItems().addAll(DeskLyrics.item("Mostrar na biblioteca", on, () -> { if (onBack != null && leave.isVisible()) onBack.run(); m.locate(); }), DeskLyrics.item("Ver o álbum", on && !t.album.isEmpty(), () -> d.music.group("album", t.album)), DeskLyrics.item("Ver o artista", on && !t.artist.isEmpty(), () -> d.music.group("artist", t.artist)), new SeparatorMenuItem(),
            DeskLyrics.item("Detalhes", on, this::details), DeskLyrics.item("Abrir a pasta", on, () -> DeskFiles.system(new File(t.path).getParentFile())), DeskLyrics.item("Abrir no Windows", on, () -> DeskFiles.system(new File(t.path))), new SeparatorMenuItem(), DeskLyrics.item("Limpar a fila", m.queue.size() > 1, () -> { m.queue.clear(); if (t != null) { m.queue.add(t); m.index = 0; } m.history.clear(); m.refreshList(); }));
        return c;
    }
    void details() {
        DeskLibrary.Track t = m.track(); if (t == null) return; File f = new File(t.path); StringBuilder b = new StringBuilder(); String[][] rows = {{"Artista", t.artist}, {"Álbum", t.album}, {"Género", t.genre}, {"Ano", t.year > 0 ? "" + t.year : ""}, {"Duração", m.length() > 0 ? clock(m.length()) : ""}, {"Tamanho", f.isFile() ? String.format(new Locale("pt", "PT"), "%.1f MB", f.length() / 1048576.0) : ""}, {"Letra", m.lyrics.shownAny() ? m.lyrics.result.source : "sem letra"}, {"Ficheiro", t.path}};
        for (String[] r : rows) if (!r[1].isEmpty()) b.append(r[0]).append(": ").append(r[1]).append('\n'); DeskUi.info(t.title, b.toString().trim());
    }
    /** Teclas do ecrã de música: espaço, setas, Ctrl+setas; quem escreve ou usa um botão não é interrompido. */
    boolean key(KeyEvent e, Node focus) {
        if (focus instanceof TextInputControl || m.track() == null) return false; boolean arrows = focus instanceof Slider || focus instanceof DeskEqualizer.Graph;
        switch (e.getCode()) {
            case SPACE: if (focus instanceof ButtonBase) return false; m.toggle(); return true;
            case LEFT: if (e.isShortcutDown()) m.previous(); else if (arrows) return false; else m.jump(-1); return true;
            case RIGHT: if (e.isShortcutDown()) m.next(); else if (arrows) return false; else m.jump(1); return true;
            default: return false;
        }
    }
}
