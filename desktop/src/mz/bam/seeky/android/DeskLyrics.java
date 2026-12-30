package mz.bam.seeky.android;

import javafx.animation.*;
import javafx.application.Platform;
import javafx.geometry.*;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.input.*;
import javafx.scene.layout.*;
import javafx.scene.paint.*;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.*;
import javafx.util.Duration;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;

/**
 * 5.103 · A letra em grande no computador, como no telemóvel: o verso cantado acende palavra a palavra e fica ao centro,
 * um clique num verso salta para lá. Procura-se por esta ordem: guardada no Seeky, ficheiro .lrc ao lado, dentro da
 * música, internet (LRCLIB e Lyrics.ovh) e, por fim, a transcrição com IA.
 */
final class DeskLyrics {
    final DeskMain d; final DeskMedia m; final DeskTranscribe writer;
    final VBox lines = new VBox(); final ScrollPane scroll = new ScrollPane(lines); final StackPane view = new StackPane(); final VBox empty = new VBox(10);
    final Label emptyTitle = new Label(), emptyHint = new Label(), foot = new Label(); final ProgressBar bar = new ProgressBar(0);
    /** O verso em curso, para o mostrar por baixo da capa. */
    final javafx.beans.property.SimpleStringProperty verse = new javafx.beans.property.SimpleStringProperty("");
    File song; LyricsCore.Result result = new LyricsCore.Result(); long[] times = new long[0]; LyricFlow flow; long flowLength; int current = -1, serial; boolean searching, removed; String note = "";
    int size; boolean follow; long holdUntil; private Timeline glide;

    DeskLyrics(DeskMain d, DeskMedia m) {
        this.d = d; this.m = m; writer = new DeskTranscribe(d); writer.changed = this::refresh; writer.lines = f -> { if (f.equals(song)) reload(); };
        try { size = Math.max(16, Math.min(46, Integer.parseInt(d.store.get("lyrics_size", "26")))); } catch (NumberFormatException e) { size = 26; } follow = !"0".equals(d.store.get("lyrics_follow", "1"));
        lines.getStyleClass().add("verses"); lines.setFillWidth(true); scroll.setFitToWidth(true); scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER); scroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.NEVER); scroll.getStyleClass().add("clear-scroll"); scroll.setPannable(false); DeskUi.smooth(scroll);
        scroll.addEventFilter(ScrollEvent.SCROLL, e -> { holdUntil = System.currentTimeMillis() + 5000; if (glide != null) glide.stop(); });
        scroll.viewportBoundsProperty().addListener((o, a, b) -> { if (a.getHeight() != b.getHeight() || a.getWidth() != b.getWidth()) { pad(); Platform.runLater(() -> center(false)); } });
        lines.heightProperty().addListener(o -> { if (System.currentTimeMillis() >= holdUntil) Platform.runLater(() -> center(false)); });
        // os versos desaparecem suavemente em cima e em baixo
        Rectangle fade = new Rectangle(); fade.widthProperty().bind(scroll.widthProperty()); fade.heightProperty().bind(scroll.heightProperty());
        fade.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE, new Stop(0, Color.TRANSPARENT), new Stop(.10, Color.BLACK), new Stop(.88, Color.BLACK), new Stop(1, Color.TRANSPARENT))); scroll.setClip(fade);
        emptyTitle.getStyleClass().add("player-title"); emptyTitle.setWrapText(true); emptyHint.getStyleClass().add("muted"); emptyHint.setWrapText(true); foot.getStyleClass().add("muted"); foot.setWrapText(true); bar.setMaxWidth(320); bar.getStyleClass().add("thin");
        empty.setAlignment(Pos.CENTER_LEFT); empty.setMaxWidth(460); view.getChildren().addAll(scroll, empty); view.setMinSize(0, 0); view.getStyleClass().add("lyrics"); style(); render();
    }
    void style() { lines.setStyle("-fx-font-size: " + size + "px; -fx-spacing: " + Math.round(size * .62) + "px;"); }
    void resize(int by) { size = Math.max(16, Math.min(46, size + by)); d.store.put("lyrics_size", "" + size); style(); Platform.runLater(() -> center(false)); }
    void pad() { double h = scroll.getViewportBounds().getHeight(); boolean plain = !timed(); lines.setPadding(new Insets(plain ? 28 : h * .34, 14, plain ? 40 : h * .55, 4)); }
    boolean timed() { return times.length > 0; }
    boolean shownAny() { return !result.text.trim().isEmpty(); }

    // ---------------------------------------------------------------- carregar e procurar
    /** Música nova: o que já existe aparece logo; o resto procura-se em segundo plano. */
    void open(File f) { song = f; note = ""; searching = false; load(f, true); }
    /** Um vídeo não tem letra. */
    void close() { song = null; serial++; searching = false; note = ""; set(new LyricsCore.Result()); }
    void reload() { if (song != null) load(song, false); }
    private void load(File f, boolean fresh) {
        int run = ++serial; if (fresh) set(new LyricsCore.Result());
        d.worker.execute(() -> { boolean[] gone = {false}; LyricsCore.Result r = DeskMedia.lyrics(f, gone); Platform.runLater(() -> { if (run != serial) return; removed = gone[0]; set(r); if (fresh && !r.found()) later(run); }); });
    }
    /** Espera pela duração da música (ajuda a escolher a versão certa) antes de ir à internet. */
    private void later(int run) {
        if (removed) return; PauseTransition wait = new PauseTransition(Duration.millis(1500)); wait.setOnFinished(e -> { if (run == serial) seek(false); }); wait.play();
    }
    boolean online() { return !"0".equals(d.store.get("lyrics_online", "1")); }
    static File missing(File f) { return new File(DeskStore.folder("letras"), DeskMedia.saved(f).getName().replace(".lrc", ".none")); }
    /** Procura na internet; pedida pela pessoa ou sozinha (nesse caso respeita as opções e não repete durante 7 dias). */
    void seek(boolean asked) {
        DeskLibrary.Track t = m.track(); if (t == null || song == null || searching) return; File f = song; long ms = m.length(); String name = f.getName();
        boolean speech = LyricsText.speech(t.title, name, ms), tried = missing(f).isFile() && System.currentTimeMillis() - missing(f).lastModified() < 7 * 86400000L;
        if (!asked && (!online() || speech || tried)) { auto(f, t); return; }
        int run = serial; searching = true; note = ""; refresh();
        d.worker.execute(() -> {
            LyricsCore.Result r = null; String wrong = "";
            try { r = LyricsCore.online(t.title, t.artist, t.album, ms, name); if (r.found()) { DeskMedia.store(f, r.isSynced() ? LyricsCore.lrcText(r) : r.text, r.source); missing(f).delete(); } else { missing(f).createNewFile(); missing(f).setLastModified(System.currentTimeMillis()); } }
            catch (Exception e) { wrong = "Sem ligação à internet ou serviço de letras indisponível."; }
            LyricsCore.Result got = r; String error = wrong;
            Platform.runLater(() -> { if (run != serial) return; searching = false; if (got != null && got.found()) { set(got); if (asked) d.status("Letra encontrada · " + got.source); return; } note = error; refresh(); if (asked) d.status(error.isEmpty() ? "Não encontrámos esta letra na internet." : error); else auto(f, t); });
        });
    }
    private void auto(File f, DeskLibrary.Track t) { if (!shownAny() && DeskTranscribe.automatic(d.store) && !writer.busy() && !f.equals(tried)) { tried = f; writer.start(f, t.title); } }
    private File tried;

    void set(LyricsCore.Result r) {
        result = r; flow = null; flowLength = 0; current = -1; verse.set(""); DeskLibrary.Track t = m.track();
        if (r.isSynced()) { times = new long[r.synced.size()]; for (int i = 0; i < times.length; i++) times[i] = r.synced.get(i).time; }
        else { times = new long[0]; if (shownAny() && follow) { LyricFlow f = new LyricFlow(r.text, t == null ? "" : t.title, t == null ? "" : t.artist); if (f.lines.size() > 1) { flow = f; times = f.times(Math.max(1, m.length())); flowLength = m.length(); } } }
        render(); at(m.position());
    }

    // ---------------------------------------------------------------- mostrar
    void render() {
        lines.getChildren().clear(); boolean any = shownAny(); scroll.setVisible(any || result.instrumental); scroll.setVvalue(0);
        if (any || result.instrumental) {
            if (result.isSynced()) for (int i = 0; i < result.synced.size(); i++) add(result.synced.get(i).text.isEmpty() ? "♪" : result.synced.get(i).text, i);
            else if (flow != null) for (int i = 0; i < flow.lines.size(); i++) add(flow.lines.get(i), i);
            else for (String l : (any ? result.text : "♪ Instrumental ♪").split("\n")) { TextFlow f = flow(l.isEmpty() ? " " : l); f.setOpacity(.92); lines.getChildren().add(f); }
            foot.setText(source()); VBox.setMargin(foot, new Insets(18, 0, 0, 0)); lines.getChildren().add(foot);
        }
        pad(); refresh();
    }
    String source() {
        if (result.source.equals(TranscribeCore.PARTIAL)) return writer.running(song) ? "A letra continua a chegar enquanto a IA transcreve o resto do áudio." : "Transcrição por terminar: toque em Transcrever com IA para continuar de onde parou.";
        if (result.source.equals(TranscribeCore.SOURCE)) return "Transcrição automática (Gemini): pode ter pequenos erros. Corrija em Editar letra.";
        return result.source + (result.isSynced() ? " · sincronizada" : flow != null ? " · ritmo calculado; clique no verso que está a ouvir para o acertar" : "");
    }
    TextFlow flow(String text) { Text t = new Text(text); t.getStyleClass().add("verse"); TextFlow f = new TextFlow(t); f.setMinHeight(Region.USE_PREF_SIZE); return f; }
    void add(String text, int i) {
        TextFlow f = flow(text); f.setUserData(text); f.setOpacity(dim(i, -1)); f.setCursor(javafx.scene.Cursor.HAND); f.setOnMouseClicked(e -> { if (e.getButton() == MouseButton.PRIMARY) tap(i); }); lines.getChildren().add(f);
    }
    static double dim(int i, int at) { if (at < 0) return i == 0 ? .8 : i == 1 ? .6 : .46; int far = i - at; return far == 0 ? 1 : far == 1 ? .68 : far == 2 ? .58 : far > 0 ? .52 : far == -1 ? .52 : .44; }
    /** Estado vazio, progresso da procura e da transcrição. */
    void refresh() {
        boolean any = shownAny() || result.instrumental, writing = writer.running(song); empty.setVisible(!any); if (any) { foot.setText(source() + (writing && !writer.status.isEmpty() ? "\n" + writer.status : "")); return; }
        DeskLibrary.Track t = m.track(); boolean speech = t != null && song != null && LyricsText.speech(t.title, song.getName(), m.length()); empty.getChildren().setAll(emptyTitle, emptyHint);
        if (t == null || song == null) { emptyTitle.setText("A letra aparece aqui"); emptyHint.setText("Faça duplo clique numa música da lista. O Seeky procura a letra e acompanha-a verso a verso."); return; }
        if (writing) {
            emptyTitle.setText("A escrever a letra com IA…"); emptyHint.setText(writer.status + "\nPode continuar a ouvir ou mudar de ecrã: os versos aparecem aqui aos poucos, já com os tempos."); bar.setProgress(writer.progress <= 0 ? ProgressBar.INDETERMINATE_PROGRESS : writer.progress); empty.getChildren().addAll(bar, DeskUi.button("Parar", false, writer::cancel)); return;
        }
        if (searching) { emptyTitle.setText("A procurar a letra…"); emptyHint.setText("LRCLIB e Lyrics.ovh"); bar.setProgress(ProgressBar.INDETERMINATE_PROGRESS); empty.getChildren().add(bar); return; }
        emptyTitle.setText(speech ? "Este áudio parece uma pregação, aula ou conversa." : removed ? "A letra desta música foi apagada." : "Ainda não há letra para esta música.");
        String last = song != null && song.equals(writer.song) && !writer.status.isEmpty() ? writer.status : note;
        emptyHint.setText((last.isEmpty() ? "" : last + "\n") + (speech ? "Estes áudios não têm letra na internet. A IA escreve tudo o que é dito, com os tempos." : "Procure-a na internet, peça à IA que a escreva a partir do som, ou cole-a."));
        FlowPane actions = new FlowPane(10, 10, DeskUi.button("Procurar letra", !speech, () -> seek(true)), DeskUi.button("Transcrever com IA", speech, this::transcribe), DeskUi.button("Escrever ou colar", false, this::edit)); VBox.setMargin(actions, new Insets(8, 0, 0, 0)); empty.getChildren().add(actions);
    }

    // ---------------------------------------------------------------- acompanhar
    void at(long ms) {
        if (times.length == 0) return; if (flow != null && m.length() > 0 && m.length() != flowLength) { flowLength = m.length(); times = flow.times(flowLength); }
        int i = LyricFlow.current(times, ms); if (i != current) { move(i); } if (current >= 0) sing(current, ms);
    }
    TextFlow row(int i) { return (TextFlow) lines.getChildren().get(i); }
    private void move(int to) {
        int was = current; current = to; if (was >= 0 && was < times.length) { TextFlow old = row(was); Text t = new Text((String) old.getUserData()); t.getStyleClass().add("verse"); old.getChildren().setAll(t); }
        for (int i = 0; i < times.length; i++) { double o = dim(i, to); TextFlow f = row(i); if (Math.abs(f.getOpacity() - o) < .005) continue; if (Math.abs(i - to) <= 3 && Math.abs(to - was) <= 3) { FadeTransition x = new FadeTransition(Duration.millis(320), f); x.setToValue(o); x.play(); } else f.setOpacity(o); }
        if (to < 0) { verse.set(""); return; } String text = (String) row(to).getUserData(); verse.set(text);
        List<Text> words = new ArrayList<>(); for (String w : text.split("(?<=\\s)")) { Text t = new Text(w); t.getStyleClass().add("verse"); t.setOpacity(.54); words.add(t); } row(to).getChildren().setAll(words);
        if (System.currentTimeMillis() >= holdUntil) center(true);
    }
    private void sing(int i, long ms) {
        String text = (String) row(i).getUserData(); long own = LyricFlow.length(times, i, text.length()); double sung = (ms - times[i] + 250) / (double) Math.max(1, own) * text.length(); int at = 0;
        for (Node n : row(i).getChildren()) { Text t = (Text) n; boolean lit = sung > at; at += t.getText().length(); boolean was = Boolean.TRUE.equals(t.getProperties().put("lit", lit)); if (lit == was) continue;
            if (!lit) { t.setOpacity(.54); continue; } FadeTransition x = new FadeTransition(Duration.millis(200), t); x.setToValue(1); x.play(); }
    }
    /** Põe o verso em curso um pouco acima do meio. */
    void center(boolean smooth) {
        if (!follow || current < 0 || current >= times.length || scroll.getScene() == null) return; double content = lines.getBoundsInLocal().getHeight(), port = scroll.getViewportBounds().getHeight(); if (content <= port || port <= 0) return;
        Bounds b = row(current).getBoundsInParent(); double v = Math.max(0, Math.min(1, ((b.getMinY() + b.getMaxY()) / 2 - port * .40) / (content - port))); if (glide != null) glide.stop();
        if (!smooth || !d.nav.animate) { scroll.setVvalue(v); return; } glide = new Timeline(new KeyFrame(Duration.millis(520), new KeyValue(scroll.vvalueProperty(), v, Interpolator.SPLINE(.3, 0, .2, 1)))); glide.play();
    }
    /** Clique num verso: com tempos vai para lá; sem tempos acerta o ritmo por ele. */
    void tap(int i) {
        if (i >= times.length) return; holdUntil = 0; if (flow == null) { m.seek(times[i]); at(times[i]); return; }
        flow.anchor(i, m.position()); times = flow.times(Math.max(1, m.length())); d.status("Ritmo acertado por este verso."); at(m.position());
    }

    // ---------------------------------------------------------------- opções
    ContextMenu menu() {
        ContextMenu c = new ContextMenu(); boolean any = shownAny(), song = m.track() != null;
        c.getItems().addAll(item("Procurar letra na internet", song, () -> seek(true)), item("Escolher outra versão…", song, this::versions), item(writer.running(this.song) ? "Parar a transcrição" : "Transcrever com IA", song, () -> { if (writer.running(this.song)) writer.cancel(); else transcribe(); }), item("Procurar no Google", song, this::web), new SeparatorMenuItem(),
            item("Editar letra", song, this::edit), item("Colar letra copiada", song, this::paste), item("Copiar letra", any, () -> { copy(result.text); d.status("Letra copiada."); }), new SeparatorMenuItem());
        if (flow != null) c.getItems().add(item("Repor o ritmo calculado", true, () -> set(result)));
        c.getItems().addAll(check("Acompanhar a música", follow, on -> { follow = on; d.store.put("lyrics_follow", on ? "1" : "0"); set(result); }), check("Procurar a letra sozinho", online(), on -> { d.store.put("lyrics_online", on ? "1" : "0"); if (on && !shownAny()) seek(false); }), check("Transcrever sozinho quando não houver letra", DeskTranscribe.automatic(d.store), on -> { if (on && !ask()) return; d.store.put("transcribe_auto", on ? "1" : "0"); if (on && !shownAny() && this.song != null) transcribe(); }));
        return c;
    }
    static MenuItem item(String text, boolean enabled, Runnable run) { MenuItem i = new MenuItem(text); i.setDisable(!enabled); i.setOnAction(e -> run.run()); return i; }
    static CheckMenuItem check(String text, boolean on, java.util.function.Consumer<Boolean> run) { CheckMenuItem i = new CheckMenuItem(text); i.setSelected(on); i.setOnAction(e -> run.accept(i.isSelected())); return i; }
    static void copy(String text) { ClipboardContent c = new ClipboardContent(); c.putString(text); Clipboard.getSystemClipboard().setContent(c); }

    /** A chave própria e a autorização para enviar o som; pedidas uma só vez. */
    boolean ask() {
        if (d.store.get("gemini_key", "").isEmpty()) {
            if (!DeskUi.confirm("Transcrever com IA", "Para escrever a letra de qualquer áudio (pregações, aulas, músicas sem letra na internet), ligue o Seeky ao Gemini com uma chave gratuita do Google AI Studio.")) return false;
            DeskAi.settings(d); if (d.store.get("gemini_key", "").isEmpty()) return false;
        }
        if (DeskTranscribe.consent(d.store)) return true;
        Alert a = new Alert(Alert.AlertType.CONFIRMATION, "O som desta faixa é enviado ao Google Gemini, comprimido, com a sua chave, para escrever o que é dito ou cantado com os tempos. Usa a quota gratuita da sua conta. A letra fica guardada neste computador e acompanha a música. Em músicas protegidas por direitos de autor, o Gemini pode recusar algumas partes."); a.setTitle("Seeky"); a.setHeaderText("Transcrever com IA");
        ButtonType once = new ButtonType("Só esta vez", ButtonBar.ButtonData.OK_DONE), always = new ButtonType("Sempre automático", ButtonBar.ButtonData.LEFT); a.getButtonTypes().setAll(once, always, ButtonType.CANCEL); DeskUi.style(a.getDialogPane()); ButtonType b = a.showAndWait().orElse(ButtonType.CANCEL);
        if (b == ButtonType.CANCEL) return false; d.store.put("transcribe_ok", "1"); if (b == always) d.store.put("transcribe_auto", "1"); return true;
    }
    void transcribe() {
        DeskLibrary.Track t = m.track(); File f = song; if (t == null || f == null || !ask()) return;
        if (shownAny() && !result.source.equals(TranscribeCore.PARTIAL) && !DeskUi.confirm("Substituir a letra?", "Esta música já tem letra (" + result.source + "). A transcrição fica no lugar dela.")) return;
        writer.start(f, t.title);
    }
    void save(String text, String source) {
        File f = song; if (f == null) return; try { DeskMedia.store(f, text, source); missing(f).delete(); reload(); d.status(text.trim().isEmpty() ? "Letra apagada desta música." : "Letra guardada."); } catch (IOException e) { DeskUi.info("Não foi possível guardar a letra", e.getMessage()); }
    }
    void paste() {
        String text = LyricsCore.cleanPasted(Clipboard.getSystemClipboard().getString()); if (text.isEmpty()) { d.status("Copie primeiro a letra e depois escolha Colar letra copiada."); return; } save(text, "Colada por si");
    }
    String pasted = null;
    /** Abre a pesquisa no navegador; ao voltar com a letra copiada, o Seeky oferece-se para a pôr. */
    void web() {
        DeskLibrary.Track t = m.track(); if (t == null) return; String was = Clipboard.getSystemClipboard().getString(); pasted = was == null ? "" : was; File f = song;
        try { d.getHostServices().showDocument("https://www.google.com/search?q=" + java.net.URLEncoder.encode((t.title + " " + t.artist + " letra").trim(), "UTF-8")); } catch (Exception e) { d.status("Não foi possível abrir o navegador."); return; }
        d.stage.focusedProperty().addListener(new javafx.beans.value.ChangeListener<Boolean>() { @Override public void changed(javafx.beans.value.ObservableValue<? extends Boolean> o, Boolean a, Boolean b) {
            if (!b || pasted == null) return; if (!f.equals(song)) { o.removeListener(this); return; } String now = Clipboard.getSystemClipboard().getString(); if (now == null || now.equals(pasted) || !LyricsCore.looksLikeLyrics(now)) return;
            o.removeListener(this); pasted = null; Platform.runLater(() -> { if (DeskUi.confirm("Usar a letra copiada?", now.length() > 300 ? now.substring(0, 300) + "…" : now)) save(LyricsCore.cleanPasted(now), "Colada por si"); });
        } });
        d.status("Copie a letra no navegador e volte ao Seeky.");
    }
    void versions() {
        DeskLibrary.Track t = m.track(); if (t == null) return; File f = song; Dialog<ButtonType> dlg = new Dialog<>(); dlg.setTitle("Seeky"); dlg.setHeaderText("Escolher a letra"); DeskUi.style(dlg.getDialogPane());
        TextField q = new DeskSearch(LyricsText.clean((t.title + " " + t.artist).trim())); q.setPromptText("Título, artista ou parte da letra"); HBox.setHgrow(q, Priority.ALWAYS); ListView<LyricsCore.Candidate> list = new ListView<>(); list.getStyleClass().add("library-list"); list.setPrefSize(560, 340); Label wait = DeskUi.muted(""); list.setPlaceholder(wait);
        list.setCellFactory(v -> new ListCell<LyricsCore.Candidate>() { @Override protected void updateItem(LyricsCore.Candidate c, boolean none) { super.updateItem(c, none); getStyleClass().remove("track-cell"); if (none || c == null) { setGraphic(null); return; } getStyleClass().add("track-cell"); VBox words = new VBox(2, DeskUi.heading(c.track), DeskUi.muted(c.detail())); HBox.setHgrow(words, Priority.ALWAYS); setGraphic(DeskUi.row(words, DeskUi.muted(c.synced ? "Sincronizada" : c.instrumental ? "Instrumental" : "Só texto"))); } });
        Runnable go = () -> { wait.setText("A procurar…"); list.getItems().clear(); String text = q.getText(); d.worker.execute(() -> { List<LyricsCore.Candidate> r = new ArrayList<>(); String error = ""; try { r = LyricsCore.search(text); } catch (Exception e) { error = "Sem ligação à internet ou serviço indisponível."; } List<LyricsCore.Candidate> got = r; String why = error; Platform.runLater(() -> { list.getItems().setAll(got); wait.setText(why.isEmpty() ? "Nenhuma letra encontrada. Tente só o título." : why); }); }); };
        q.setOnAction(e -> go.run()); ButtonType use = new ButtonType("Usar esta letra", ButtonBar.ButtonData.OK_DONE); dlg.getDialogPane().getButtonTypes().addAll(use, ButtonType.CANCEL); Node ok = dlg.getDialogPane().lookupButton(use); ok.disableProperty().bind(list.getSelectionModel().selectedItemProperty().isNull());
        ((Button) ok).setDefaultButton(false); list.setOnMouseClicked(e -> { if (e.getClickCount() == 2 && list.getSelectionModel().getSelectedItem() != null) ((Button) ok).fire(); });
        dlg.getDialogPane().setContent(new VBox(10, DeskUi.row(q, DeskUi.button("Procurar", false, go)), list)); go.run();
        if (dlg.showAndWait().orElse(ButtonType.CANCEL) == use && f.equals(song)) { LyricsCore.Result r = LyricsCore.fromJson(list.getSelectionModel().getSelectedItem().json); save(r.isSynced() ? LyricsCore.lrcText(r) : r.text, r.source); }
    }
    /** Corrigir ou escrever à mão: texto simples, ou linhas "[mm:ss.cc] verso" para acompanhar a música. */
    void edit() {
        DeskLibrary.Track t = m.track(); File f = song; if (t == null || f == null) return; String now = result.isSynced() ? LyricsCore.lrcText(result) : result.text;
        Dialog<ButtonType> dlg = new Dialog<>(); dlg.setTitle("Seeky"); dlg.setHeaderText("Editar letra · " + t.title); DeskUi.style(dlg.getDialogPane());
        TextArea text = new TextArea(now); text.setWrapText(true); text.setPrefSize(560, 420); text.setPromptText("Escreva ou cole a letra. Para acompanhar a música use linhas como [01:02.30] verso.");
        Button stamp = DeskUi.button("Marcar o tempo actual na linha", false, () -> {
            long ms = m.position(); String tag = String.format(Locale.ROOT, "[%02d:%02d.%02d]", ms / 60000, ms / 1000 % 60, ms / 10 % 100), all = text.getText(); int start = all.lastIndexOf('\n', Math.max(0, text.getCaretPosition() - 1)) + 1, end = all.indexOf('\n', start) < 0 ? all.length() : all.indexOf('\n', start);
            text.replaceText(start, end, tag + all.substring(start, end).replaceFirst("^\\[\\d+:\\d+(?:[.:]\\d+)?\\]\\s?", "")); int nl = text.getText().indexOf('\n', start); text.positionCaret(nl < 0 ? text.getLength() : nl + 1); text.requestFocus();
        });
        dlg.getDialogPane().setContent(new VBox(8, text, DeskUi.row(stamp, DeskUi.muted("Toque enquanto a música toca para pôr o tempo no início da linha."))));
        ButtonType save = new ButtonType("Guardar", ButtonBar.ButtonData.OK_DONE), remove = new ButtonType("Apagar letra", ButtonBar.ButtonData.LEFT); dlg.getDialogPane().getButtonTypes().addAll(save, remove, ButtonType.CANCEL); ((Button) dlg.getDialogPane().lookupButton(save)).setDefaultButton(false);
        dlg.showAndWait().ifPresent(b -> { if (!f.equals(song)) return; if (b == save) save(text.getText(), "Editada por si"); else if (b == remove) save("", ""); });
    }
}
