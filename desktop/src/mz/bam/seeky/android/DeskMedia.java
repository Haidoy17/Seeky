package mz.bam.seeky.android;

import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.scene.Cursor;
import javafx.scene.Scene;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.media.*;
import javafx.stage.DirectoryChooser;
import javafx.stage.FileChooser;
import javafx.util.Duration;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;

/**
 * The player shared by Música and Vídeos: queue, a "now playing" bar at the bottom of both screens,
 * the video in the window and plays counted for "mais ouvidas" (after 30 seconds or at the end).
 * 5.103: a música tem o seu próprio leitor grande ({@link DeskPlayer}), com capa, letra ({@link DeskLyrics}),
 * fila e equalizador; a barra de baixo fica só para os vídeos e para janelas estreitas.
 */
final class DeskMedia {
    final DeskMain d;
    final List<DeskLibrary.Track> queue = new ArrayList<>(); int index = -1;
    MediaPlayer player; final MediaView video = new MediaView();
    final Label now = DeskUi.heading("Nada a tocar"), who = DeskUi.muted(""), time = DeskUi.muted("0:00 / 0:00");
    final Slider seek = new Slider(0, 1, 0), volume = new Slider(0, 1, 0.8);
    final ListView<String> list = new ListView<>();
    final Button play = DeskUi.iconButton("play", "Tocar / pausa", this::toggle);
    boolean seeking, counted;
    /** A tocar agora; todos os botões de tocar/pausa seguem isto. */
    final javafx.beans.property.SimpleBooleanProperty playing = new javafx.beans.property.SimpleBooleanProperty();
    /** Posição e duração (ms) do que está a tocar. */
    final javafx.beans.property.SimpleLongProperty at = new javafx.beans.property.SimpleLongProperty(), total = new javafx.beans.property.SimpleLongProperty();
    final DeskLyrics lyrics; final DeskEqualizer equalizer; final DeskPlayer screen;
    double rate = 1; boolean muted;
    DeskLibrary.Track track() { return index >= 0 && index < queue.size() ? queue.get(index) : null; }
    long position() { return at.get(); }
    long length() { return total.get(); }
    void seek(long ms) { if (player == null) return; player.seek(Duration.millis(Math.max(0, total.get() > 400 ? Math.min(ms, total.get() - 200) : ms))); at.set(ms); }
    void rate(double r) { rate = r; if (player != null) player.setRate(r); }
    /** Volume escolhido, menos o espaço que o equalizador pede e o fim suave do temporizador. */
    double fade = 1; void applyVolume() { if (player != null) player.setVolume(muted ? 0 : volume.getValue() * (isVideo() ? 1 : DeskEqualizer.room(equalizer.s)) * fade); }
    static void follow(Button b, javafx.beans.property.SimpleBooleanProperty playing, double size) { Runnable r = () -> b.setGraphic(DeskUi.icon(playing.get() ? "pause" : "play", size)); r.run(); playing.addListener((o, x, y) -> r.run()); }
    // 5.55: aleatório, repetir (desligado / tudo / esta faixa) e saltos de 10, 15 ou 30 s escolhidos nas Definições.
    boolean shuffle; int repeat; final List<Integer> history = new ArrayList<>(); final Random random = new Random();
    int skipSeconds() { try { int s = Integer.parseInt(d.store.get("media_skip", "15")); return s == 10 || s == 30 ? s : 15; } catch (NumberFormatException e) { return 15; } }
    void jump(int sign) { if (player == null) return; Duration t = player.getCurrentTime().add(Duration.seconds(sign * skipSeconds())); Duration total = player.getTotalDuration(); if (t.lessThan(Duration.ZERO)) t = Duration.ZERO; if (total != null && !total.isUnknown() && t.greaterThan(total)) t = total.subtract(Duration.millis(200)); player.seek(t); }
    /** The next track: in order, or at random (not the same one), wrapping round when "repetir tudo" is on. */
    int nextIndex() {
        if (queue.isEmpty()) return -1;
        if (shuffle && queue.size() > 1) { int n; do n = random.nextInt(queue.size()); while (n == index); return n; }
        if (index + 1 < queue.size()) return index + 1;
        return repeat == 1 ? 0 : -1;
    }
    void next() { int n = nextIndex(); if (n >= 0) { if (index >= 0) history.add(index); start(n); } }
    /** Previous: back to the start of this track after 3 s; otherwise the track played before (or the one above). */
    void previous() {
        if (player != null && player.getCurrentTime().toSeconds() > 3) { player.seek(Duration.ZERO); return; }
        if (!history.isEmpty()) { start(history.remove(history.size() - 1)); return; }
        if (index > 0) start(index - 1); else if (repeat == 1 && !queue.isEmpty()) start(queue.size() - 1); else if (player != null) player.seek(Duration.ZERO);
    }
    void ended() { count(); if (sleepAtEnd) { sleepAtEnd = false; sleepAt = 0; toggleOff(); return; } if (repeat == 2 && player != null) { player.seek(Duration.ZERO); player.play(); return; } int n = nextIndex(); if (n >= 0) { if (index >= 0) history.add(index); start(n); } else playing.set(false); }
    DeskMedia(DeskMain d) {
        this.d = d; video.setPreserveRatio(true); video.setFitHeight(340);
        seek.valueChangingProperty().addListener((o, a, b) -> { seeking = b; if (!b && player != null) player.seek(player.getTotalDuration().multiply(seek.getValue())); });
        seek.setOnMouseReleased(e -> { if (player != null) player.seek(player.getTotalDuration().multiply(seek.getValue())); });
        volume.valueProperty().addListener((o, a, b) -> { muted = false; applyVolume(); d.store.put("volume", String.format(Locale.ROOT, "%.2f", b.doubleValue())); });
        try { volume.setValue(Double.parseDouble(d.store.get("volume", "0.8"))); } catch (Exception ignored) {}
        list.setOnMouseClicked(e -> { if (e.getClickCount() == 2 && list.getSelectionModel().getSelectedIndex() >= 0) start(list.getSelectionModel().getSelectedIndex()); });
        shuffle = "1".equals(d.store.get("media_shuffle", "0")); try { repeat = Math.max(0, Math.min(2, Integer.parseInt(d.store.get("media_repeat", "0")))); } catch (NumberFormatException e) { repeat = 0; }
        now.setWrapText(false); now.setMinWidth(60); follow(play, playing, 20); play.getStyleClass().add("lens-button");
        equalizer = new DeskEqualizer(this); lyrics = new DeskLyrics(d, this); screen = new DeskPlayer(d, this); at.addListener((o, a, b) -> lyrics.at(b.longValue()));
    }
    // ---- 5.103: temporizador ----
    long sleepAt; boolean sleepAtEnd; private PauseTransition sleeper;
    /** Pára ao fim de tantos minutos (0 desliga, −1 no fim da música), baixando o som nos últimos segundos. */
    void sleep(int minutes) {
        if (sleeper != null) sleeper.stop(); sleeper = null; sleepAtEnd = minutes < 0; sleepAt = minutes > 0 ? System.currentTimeMillis() + minutes * 60000L : 0; fade = 1; applyVolume(); if (minutes <= 0) return;
        sleeper = new PauseTransition(Duration.minutes(minutes).subtract(Duration.seconds(8)));
        sleeper.setOnFinished(e -> { javafx.beans.property.SimpleDoubleProperty v = new javafx.beans.property.SimpleDoubleProperty(1); long mine = sleepAt; v.addListener((o, a, b) -> { if (sleepAt == mine) { fade = b.doubleValue(); applyVolume(); } }); javafx.animation.Timeline down = new javafx.animation.Timeline(new javafx.animation.KeyFrame(Duration.seconds(8), new javafx.animation.KeyValue(v, 0))); down.setOnFinished(x -> { if (sleepAt != mine) return; sleepAt = 0; toggleOff(); fade = 1; applyVolume(); }); down.play(); });
        sleeper.play();
    }
    void toggleOff() { if (player != null) player.pause(); playing.set(false); }
    String currentPath() { return index >= 0 && index < queue.size() ? queue.get(index).path : ""; }
    boolean isVideo() { return player != null && index >= 0 && index < queue.size() && DeskLibrary.accepts(DeskLibrary.VIDEO, queue.get(index).path); }

    /** The bar at the bottom of Música and Vídeos, hidden while nothing was played. 5.56: one bar that is redrawn
     *  in place (shuffle, repeat, lyrics), instead of building the whole screen again. */
    final VBox barBox = new VBox(10);
    /** Told when the track changes, so the list shows which one is playing (set by the screen shown). */
    Runnable changed, changedToo = () -> {};
    Node bar() { fillBar(); return barBox; }
    /** 5.92: mostra na lista a faixa que está a tocar, seja qual for o separador ou a pesquisa aberta. */
    void locate() { String path = currentPath(); if (!path.isEmpty()) (DeskLibrary.accepts(DeskLibrary.VIDEO, path) ? d.videos : d.music).locate(path); }
    void fillBar() {
        boolean shown = !queue.isEmpty(); barBox.setVisible(shown); barBox.setManaged(shown);
        if (!barBox.getStyleClass().contains("now-playing")) { barBox.getStyleClass().add("now-playing"); barBox.setPadding(new javafx.geometry.Insets(10, 16, 10, 16)); }
        if (!shown) { barBox.getChildren().clear(); return; }
        seek.setMaxWidth(Double.MAX_VALUE); HBox.setHgrow(seek, Priority.ALWAYS); volume.setPrefWidth(110);
        VBox words = new VBox(1, now, who); words.setMinWidth(120); words.setPrefWidth(260); words.setMaxWidth(320);
        Button queueB = DeskUi.iconButton("queue", "Fila", this::showQueue);
        int s = skipSeconds();
        Button mix = DeskUi.iconButton("shuffle", shuffle ? "Aleatório: ligado" : "Aleatório: desligado", () -> { shuffle = !shuffle; d.store.put("media_shuffle", shuffle ? "1" : "0"); d.status(shuffle ? "Aleatório ligado" : "Aleatório desligado"); fillBar(); });
        Button again = DeskUi.iconButton(repeat == 2 ? "repeat1" : "repeat", repeat == 0 ? "Repetir: desligado" : repeat == 1 ? "Repetir: tudo" : "Repetir: esta faixa", () -> { repeat = (repeat + 1) % 3; d.store.put("media_repeat", "" + repeat); d.status(repeat == 0 ? "Repetir desligado" : repeat == 1 ? "Repetir tudo" : "Repetir esta faixa"); fillBar(); });
        if (shuffle) mix.getStyleClass().add("on"); if (repeat > 0) again.getStyleClass().add("on");
        Button back = DeskUi.iconButton("rewind", "Recuar " + s + " s", () -> jump(-1)), fwd = DeskUi.iconButton("forward", "Avançar " + s + " s", () -> jump(1));
        HBox controls = DeskUi.row(mix, DeskUi.iconButton("prev", "Anterior", this::previous), back, play, fwd, DeskUi.iconButton("next", "Seguinte", this::next), again);
        // 5.92: controlos sem cápsula; só tocar/pausa tem cor
        controls.getStyleClass().add("bare-controls"); controls.setPadding(new javafx.geometry.Insets(4, 8, 4, 8));
        HBox row = new HBox(14, words, controls, new VBox(2, seek, time), DeskUi.icon("speaker", 18), volume, DeskUi.iconButton("locate", isVideo() ? "Ir para o vídeo que está a tocar" : "Ir para a música que está a tocar", this::locate), queueB);
        if (isVideo()) row.getChildren().add(DeskUi.iconButton("expand", "Ecrã inteiro", this::fullScreen)); row.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        HBox.setHgrow(row.getChildren().get(2), Priority.ALWAYS);
        barBox.getChildren().setAll(row);
    }
    /** The video, above the list in Vídeos. */
    Node videoCard() {
        video.fitWidthProperty().unbind();
        // 5.78: double click on the video, or the button in its corner, shows it over the whole screen
        video.setOnMouseClicked(e -> { if (e.getClickCount() == 2) fullScreen(); });
        Button expand = DeskUi.iconButton("expand", "Ecrã inteiro (duplo clique no vídeo)", this::fullScreen); expand.getStyleClass().add("video-expand");
        StackPane stack = new StackPane(video, expand); StackPane.setAlignment(expand, javafx.geometry.Pos.BOTTOM_RIGHT); StackPane.setMargin(expand, new javafx.geometry.Insets(8));
        VBox box = DeskUi.card(stack); box.setAlignment(javafx.geometry.Pos.CENTER); return box;
    }
    void showQueue() {
        refreshList(); Dialog<ButtonType> dlg = new Dialog<>(); dlg.setTitle("Seeky"); dlg.setHeaderText("Fila · " + queue.size()); DeskUi.style(dlg.getDialogPane());
        list.setPrefSize(460, 380); dlg.getDialogPane().setContent(list); dlg.getDialogPane().getButtonTypes().add(ButtonType.CLOSE); dlg.show();
    }

    void play(List<DeskLibrary.Track> tracks, int at) { queue.clear(); queue.addAll(tracks); history.clear(); refreshList(); start(at); }
    /** Several chosen tracks, in their order, right after the one playing. */
    void playNext(List<DeskLibrary.Track> ts) { if (ts.isEmpty()) return; if (queue.isEmpty()) { play(ts, 0); return; } queue.addAll(Math.min(queue.size(), index + 1), ts); refreshList(); d.status(ts.size() == 1 ? "A seguir: " + ts.get(0).title : ts.size() + " músicas a seguir"); }
    void enqueue(List<DeskLibrary.Track> ts) { if (ts.isEmpty()) return; if (queue.isEmpty()) { play(ts, 0); return; } queue.addAll(ts); refreshList(); d.status(ts.size() == 1 ? "Na fila: " + ts.get(0).title : ts.size() + " músicas na fila"); }
    void playNext(DeskLibrary.Track t) { if (queue.isEmpty()) { play(Collections.singletonList(t), 0); return; } queue.add(Math.min(queue.size(), index + 1), t); refreshList(); d.status("A seguir: " + t.title); }
    void enqueue(DeskLibrary.Track t) { if (queue.isEmpty()) { play(Collections.singletonList(t), 0); return; } queue.add(t); refreshList(); d.status("Na fila: " + t.title); }
    /** Files opened from Ficheiros. */
    void playFiles(List<File> files, int at) {
        List<DeskLibrary.Track> list = new ArrayList<>();
        for (File f : files) { DeskLibrary.Track t = new DeskLibrary.Track(); t.path = f.getAbsolutePath(); DeskTags tags = DeskLibrary.accepts(DeskLibrary.AUDIO, f.getName()) ? DeskTags.read(f) : DeskLibrary.video(f); t.title = tags.title; t.artist = tags.artist; t.album = tags.album; list.add(t); }
        play(list, at); d.open(DeskLibrary.accepts(DeskLibrary.VIDEO, files.get(at).getName()) ? "videos" : "music");
    }
    void refreshList() { List<String> names = new ArrayList<>(); for (DeskLibrary.Track t : queue) names.add(t.title + (t.artist.isEmpty() ? "" : " — " + t.artist)); list.setItems(FXCollections.observableArrayList(names)); if (index >= 0 && index < names.size()) list.getSelectionModel().select(index); screen.queueChanged(); }
    void start(int which) {
        if (queue.isEmpty() || which < 0 || which >= queue.size()) return;
        stop(); DeskLibrary.Track t = queue.get(which); File f = new File(t.path); show(which);
        if (!DeskLibrary.playable(f.getName())) { DeskFiles.system(f); DeskLibrary.played(d.store, t.path); d.status(f.getName() + " abriu no leitor do Windows."); return; }
        try {
            Media m = new Media(f.toURI().toString()); player = new MediaPlayer(m); MediaPlayer own = player; player.setRate(rate); fade = 1; counted = false; try { equalizer.apply(isVideo() ? null : player); } catch (Exception ignored) {} applyVolume(); screen.listen();
            video.setMediaPlayer(player);
            player.currentTimeProperty().addListener((o, a, tm) -> tick(tm));
            player.setOnEndOfMedia(this::ended);
            // 5.78: while a video plays the screen stays on (Windows turned it off in the middle of a film)
            player.statusProperty().addListener((o, a, st) -> { if (player != own) return; awake(); if (st == MediaPlayer.Status.PLAYING) playing.set(true); else if (st == MediaPlayer.Status.PAUSED || st == MediaPlayer.Status.STOPPED || st == MediaPlayer.Status.HALTED) playing.set(false); });
            player.totalDurationProperty().addListener((o, a, b) -> { if (b != null && !b.isUnknown()) total.set((long) b.toMillis()); });
            player.setOnError(() -> d.status("Não foi possível tocar " + f.getName() + ": " + player.getError().getMessage()));
            player.play(); playing.set(true); refreshList();
            if (fullView != null) { if (isVideo()) { video.setMediaPlayer(null); fullView.setMediaPlayer(player); } else exitFull(); }
            if (isVideo() && (d.current.equals("music") || d.current.equals("videos"))) { if (!d.current.equals("videos") || !video.isVisible() || video.getScene() == null) d.open("videos"); }
            fillBar(); if (changed != null) changed.run();
        } catch (Exception e) { d.status("Formato não suportado: " + f.getName() + ". Use MP3, M4A, WAV ou MP4, ou abra-o com o Windows."); }
    }
    /** Põe esta faixa no leitor (título, capa e letra), sem começar o som. */
    void show(int which) {
        index = which; DeskLibrary.Track t = queue.get(which); at.set(0); total.set(0); seek.setValue(0); time.setText("0:00 / 0:00"); now.setText(t.title); who.setText(t.artist.isEmpty() ? t.album : t.artist + (t.album.isEmpty() ? "" : " · " + t.album));
        if (DeskLibrary.accepts(DeskLibrary.AUDIO, t.path)) lyrics.open(new File(t.path)); else lyrics.close(); screen.trackChanged(); changedToo.run();
    }
    void count() { if (!counted && index >= 0 && index < queue.size()) { counted = true; DeskLibrary.played(d.store, queue.get(index).path); } }
    void toggle() { if (player == null) { if (!queue.isEmpty()) start(Math.max(0, index)); else if (d.current.equals("music")) { List<DeskLibrary.Track> all = DeskLibrary.tracks(d.store, DeskLibrary.AUDIO, "", null, "title COLLATE NOCASE", 0); if (all.isEmpty()) d.status("Junte primeiro a sua música: Adicionar pasta."); else play(all, shuffle ? random.nextInt(all.size()) : 0); } return; } if (player.getStatus() == MediaPlayer.Status.PLAYING) { player.pause(); playing.set(false); } else { player.play(); playing.set(true); } }
    void stop() { if (player != null) { player.stop(); player.dispose(); player = null; } playing.set(false); DeskAwake.hold(false); }
    /** 5.78: the screen stays on while a video plays, and may rest again on pause, at the end or with music. */
    void awake() { DeskAwake.hold(player != null && isVideo() && player.getStatus() == MediaPlayer.Status.PLAYING); }

    // ---- 5.78: ecrã inteiro ----
    Stage full; MediaView fullView; final Slider fullSeek = new Slider(0, 1, 0); final Label fullTime = new Label("0:00 / 0:00"); Button fullPlay;
    boolean fullShown() { return full != null; }
    /** The video over the whole screen: its own window (the main one keeps its place), controls that hide while
     *  watching, Esc / F / double click to come back, space to pause, arrows to jump. */
    void fullScreen() {
        if (full != null) { exitFull(); return; }
        if (player == null || !isVideo()) { d.status("Escolha um vídeo para ver em ecrã inteiro."); return; }
        fullView = new MediaView(player); fullView.setPreserveRatio(true); fullView.setSmooth(true);
        fullPlay = new Button(); fullPlay.getStyleClass().add("round"); fullPlay.setGraphic(DeskUi.icon(player.getStatus() == MediaPlayer.Status.PLAYING ? "pause" : "play", 22)); fullPlay.setOnAction(e -> { toggle(); fullPlay.setGraphic(DeskUi.icon(player != null && player.getStatus() == MediaPlayer.Status.PLAYING ? "pause" : "play", 22)); });
        Button back = DeskUi.iconButton("rewind", "Recuar", () -> jump(-1)), fwd = DeskUi.iconButton("forward", "Avançar", () -> jump(1)), out = DeskUi.iconButton("shrink", "Sair do ecrã inteiro (Esc)", this::exitFull);
        fullSeek.setMaxWidth(Double.MAX_VALUE); HBox.setHgrow(fullSeek, Priority.ALWAYS);
        fullSeek.setOnMouseReleased(e -> { if (player != null) player.seek(player.getTotalDuration().multiply(fullSeek.getValue())); });
        fullSeek.valueChangingProperty().addListener((o, a, b) -> { seeking = b; if (!b && player != null) player.seek(player.getTotalDuration().multiply(fullSeek.getValue())); });
        Label name = new Label(now.getText()); name.setStyle("-fx-text-fill: white; -fx-font-size: 15px; -fx-font-weight: bold;"); fullTime.setStyle("-fx-text-fill: #e6e6e6;");
        HBox controls = new HBox(12, back, fullPlay, fwd, fullSeek, fullTime, out); controls.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        VBox bar = new VBox(6, name, controls); bar.setPadding(new javafx.geometry.Insets(18, 28, 22, 28)); bar.setMaxHeight(Region.USE_PREF_SIZE);
        bar.setStyle("-fx-background-color: linear-gradient(to bottom, transparent, rgba(0,0,0,0.78));");
        StackPane root = new StackPane(fullView, bar); StackPane.setAlignment(bar, javafx.geometry.Pos.BOTTOM_CENTER);
        root.getStyleClass().addAll("root-pane", DeskThemes.current.light ? "light" : "dark"); root.setStyle(DeskThemes.current.css() + "-fx-background-color: black;");
        Scene sc = new Scene(root, 960, 540, javafx.scene.paint.Color.BLACK); sc.getStylesheets().add(DeskMain.class.getResource("/seeky.css").toExternalForm());
        fullView.fitWidthProperty().bind(sc.widthProperty()); fullView.fitHeightProperty().bind(sc.heightProperty());
        full = new Stage(StageStyle.UNDECORATED); if (d.stage != null) { full.initOwner(d.stage); full.setX(d.stage.getX() + 20); full.setY(d.stage.getY() + 20); }
        full.setTitle("Seeky · " + now.getText()); full.setScene(sc);
        full.setFullScreenExitHint("Esc, F ou duplo clique para sair do ecrã inteiro");
        full.setFullScreenExitKeyCombination(KeyCombination.NO_MATCH);
        // the controls go away after 2.5 s without moving the mouse, and the pointer with them
        PauseTransition idle = new PauseTransition(Duration.millis(2500));
        idle.setOnFinished(e -> { if (full != null && player != null && player.getStatus() == MediaPlayer.Status.PLAYING) { bar.setOpacity(0); sc.setCursor(Cursor.NONE); } });
        Runnable wake = () -> { bar.setOpacity(1); sc.setCursor(Cursor.DEFAULT); idle.playFromStart(); };
        sc.setOnMouseMoved(e -> wake.run()); sc.setOnMousePressed(e -> wake.run());
        fullView.setOnMouseClicked(e -> { if (e.getClickCount() == 2) exitFull(); else if (e.getClickCount() == 1) { toggle(); fullPlay.setGraphic(DeskUi.icon(player != null && player.getStatus() == MediaPlayer.Status.PLAYING ? "pause" : "play", 22)); } });
        sc.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            switch (e.getCode()) {
                case ESCAPE: case F: case F11: exitFull(); e.consume(); break;
                case SPACE: case K: fullPlay.fire(); e.consume(); break;
                case LEFT: case J: jump(-1); wake.run(); e.consume(); break;
                case RIGHT: case L: jump(1); wake.run(); e.consume(); break;
                case UP: volume.setValue(Math.min(1, volume.getValue() + 0.05)); e.consume(); break;
                case DOWN: volume.setValue(Math.max(0, volume.getValue() - 0.05)); e.consume(); break;
                default: wake.run();
            }
        });
        full.fullScreenProperty().addListener((o, a, b) -> { if (!b && full != null) Platform.runLater(this::exitFull); });
        full.setOnCloseRequest(e -> exitFull());
        video.setMediaPlayer(null); // one picture at a time: the small one waits while the big one plays
        full.show(); full.setFullScreen(true); full.toFront(); wake.run(); awake();
        tick(player.getCurrentTime());
    }
    void exitFull() {
        if (full == null) return; Stage s = full; full = null;
        if (fullView != null) { fullView.setMediaPlayer(null); fullView = null; }
        s.setFullScreen(false); s.close(); fullPlay = null; if (player != null && isVideo()) video.setMediaPlayer(player);
    }
    static String clock(Duration t) { if (t == null || t.isUnknown()) return "0:00"; long s = (long) t.toSeconds(); return s / 60 + ":" + String.format(Locale.ROOT, "%02d", s % 60); }
    long lastTick = -1;
    void tick(Duration t) {
        if (player == null) return; Duration total = player.getTotalDuration();
        // 5.56: the clock moves many times a second; redraw a few times a second only (lighter while music plays).
        long step = (long) (t.toMillis() / 250); if (step == lastTick) return; lastTick = step;
        if (!counted && t.toSeconds() >= 30) count();
        time.setText(clock(t) + " / " + clock(total)); if (!seeking && total != null && total.toMillis() > 0) seek.setValue(t.toMillis() / total.toMillis());
        if (full != null) { fullTime.setText(time.getText()); if (!seeking && total != null && total.toMillis() > 0) fullSeek.setValue(t.toMillis() / total.toMillis()); }
        at.set((long) t.toMillis());
    }
    // ---- lyrics ----
    static File saved(File song) { return new File(DeskStore.folder("letras"), Integer.toHexString(song.getAbsolutePath().hashCode()) + ".lrc"); }
    /** Guarda a letra com a origem na primeira linha, como no telemóvel; vazia quer dizer «apagada por si». */
    static void store(File song, String text, String source) throws IOException { Files.write(saved(song).toPath(), text.trim().isEmpty() ? new byte[0] : ("[re:" + source + "]\n" + text).getBytes(StandardCharsets.UTF_8)); }
    /** Guardada → ficheiro .lrc ao lado → dentro da música. {@code gone[0]} fica verdadeiro quando foi apagada de propósito. */
    static LyricsCore.Result lyrics(File song, boolean[] gone) {
        try {
            File mine = saved(song); if (mine.isFile()) {
                String text = new String(Files.readAllBytes(mine.toPath()), StandardCharsets.UTF_8); if (text.trim().isEmpty()) { gone[0] = true; return new LyricsCore.Result(); }
                java.util.regex.Matcher m = java.util.regex.Pattern.compile("^\\[re:([^\\]]*)\\]\n").matcher(text); boolean named = m.find(); return LyricsCore.result(named ? text.substring(m.end()) : text, named ? m.group(1) : "Guardada no Seeky");
            }
            String side = LyricsCore.sidecar(song.getPath()); if (side != null && !side.trim().isEmpty()) return LyricsCore.result(side, "Ficheiro ao lado da música");
            try (InputStream in = new BufferedInputStream(new FileInputStream(song))) { String inside = LyricsCore.embedded(in); if (inside != null && !inside.trim().isEmpty()) return LyricsCore.result(inside, "Incorporada no ficheiro"); }
        } catch (IOException ignored) {}
        return new LyricsCore.Result();
    }
}
