package mz.bam.seeky.android;

import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.DirectoryChooser;
import javafx.stage.FileChooser;
import java.io.File;
import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.sql.SQLException;
import java.util.*;

/**
 * Música e Vídeos, separados e organizados como no telemóvel: pastas adicionadas (procuradas outra vez
 * sozinhas), Início com adicionadas recentemente, mais ouvidas (hoje, esta semana, este mês, sempre),
 * ouvidas recentemente e favoritas; Faixas, Álbuns, Artistas, Pastas, Géneros e Anos.
 */
final class DeskLibrary {
    static final String AUDIO = "audio", VIDEO = "video";
    static final String[] AUDIO_TYPES = {"mp3", "m4a", "aac", "wav", "aif", "aiff"};
    static final String[] VIDEO_TYPES = {"mp4", "m4v", "flv", "mkv", "avi", "mov", "wmv", "webm", "mpg", "mpeg", "3gp", "ts"};
    static final Set<String> PLAYABLE_VIDEO = new HashSet<>(Arrays.asList("mp4", "m4v", "flv"));
    static final String[] AUDIO_TABS = {"Início", "Faixas", "Álbuns", "Artistas", "Pastas", "Géneros", "Anos", "Favoritas"};
    static final String[] VIDEO_TABS = {"Início", "Vídeos", "Pastas", "Anos", "Favoritos"};
    static final String[] PERIODS = {"Hoje", "Esta semana", "Este mês", "Sempre"};
    static final int TODAY = 0, WEEK = 1, MONTH = 2, EVER = 3;

    final DeskMain d; final String kind;
    String tab = "Início", groupColumn, groupValue, groupLabel, special, query = "";
    int period = WEEK;
    /** Lista do ecrã aberto e faixa a encontrar quando ele se abrir. */
    ListView<Object> shown; String wanted;
    static int rowOf(List<Object> rows, String path) { for (int i = 0; i < rows.size(); i++) if (rows.get(i) instanceof Track && ((Track) rows.get(i)).path.equals(path)) return i; return -1; }
    void locate(String path) {
        if (shown != null && shown.getScene() != null && reveal(path)) return;
        try { if (d.store.count("SELECT COUNT(*) FROM tracks WHERE kind=? AND path=?", kind, path) == 0) { d.status(video() ? "Este vídeo não está na biblioteca." : "Esta música não está na biblioteca."); return; } } catch (SQLException e) { return; }
        tab = (video() ? VIDEO_TABS : AUDIO_TABS)[1]; groupColumn = groupValue = special = null; query = ""; wanted = path; reopen();
    }
    boolean reveal(String path) {
        int at = rowOf(shown.getItems(), path); if (at < 0) return false;
        shown.scrollTo(Math.max(0, at - 2)); return true;
    }
    volatile boolean scanning;
    DeskLibrary(DeskMain d, String kind) { this.d = d; this.kind = kind; }
    boolean video() { return kind.equals(VIDEO); }

    // ================================================================ dados
    static final class Track { String path = "", title = "", artist = "", album = "", genre = "", folder = ""; int year, track, plays; boolean favorite; long added, last; }
    static final class Group { final String value, label; final int count; String detail = ""; List<String> songs = Collections.emptyList(); Group(String v, String l, int c) { value = v; label = l; count = c; } }
    static final class Section { final String title, action; final Runnable run; Section(String t, String a, Runnable r) { title = t; action = a; run = r; } }
    /** 5.103: uma fila de álbuns ou artistas, com as capas lado a lado. */
    static final class Tiles { final List<Group> groups; Tiles(List<Group> g) { groups = g; } }
    static List<Object> tiles(List<Group> groups, int across) { List<Object> out = new ArrayList<>(); for (int i = 0; i < groups.size(); i += across) out.add(new Tiles(new ArrayList<>(groups.subList(i, Math.min(groups.size(), i + across))))); return out; }
    static final Object PERIOD_ROW = new Object();

    static String ext(String name) { int i = name.lastIndexOf('.'); return i < 0 ? "" : name.substring(i + 1).toLowerCase(Locale.ROOT); }
    static boolean accepts(String kind, String name) { String e = ext(name); return Arrays.asList(kind.equals(AUDIO) ? AUDIO_TYPES : VIDEO_TYPES).contains(e); }
    static boolean playable(String name) { String e = ext(name); return Arrays.asList(AUDIO_TYPES).contains(e) || PLAYABLE_VIDEO.contains(e); }

    List<String> folders() { List<String> out = new ArrayList<>(); for (String f : d.store.get("folders_" + kind, "").split("\n")) if (!f.trim().isEmpty()) out.add(f.trim()); return out; }
    void folders(List<String> list) { d.store.put("folders_" + kind, String.join("\n", list)); }

    static Track track(Object[] r) {
        Track t = new Track(); t.path = r[0] + ""; t.title = r[1] + ""; t.artist = r[2] + ""; t.album = r[3] + ""; t.genre = r[4] + ""; t.year = ((Number) r[5]).intValue(); t.track = ((Number) r[6]).intValue();
        t.folder = r[7] + ""; t.added = ((Number) r[8]).longValue(); t.favorite = ((Number) r[9]).intValue() == 1; t.plays = ((Number) r[10]).intValue(); t.last = ((Number) r[11]).longValue(); return t;
    }
    static final String COLUMNS = "path,title,artist,album,genre,year,track,folder,added,favorite,plays,last_played";
    static List<Track> tracks(DeskStore s, String kind, String where, List<Object> args, String order, int limit) {
        List<Track> out = new ArrayList<>();
        List<Object> all = new ArrayList<>(); all.add(kind); if (args != null) all.addAll(args);
        try { for (Object[] r : s.rows("SELECT " + COLUMNS + " FROM tracks WHERE kind=?" + (where == null || where.isEmpty() ? "" : " AND (" + where + ")") + " ORDER BY " + order + (limit > 0 ? " LIMIT " + limit : ""), all.toArray())) out.add(track(r)); } catch (SQLException ignored) {}
        return out;
    }
    /** Start of a period: today at midnight, the last 7 or 30 days, or always. */
    static long since(int period, long now) {
        if (period == TODAY) { Calendar c = Calendar.getInstance(); c.setTimeInMillis(now); c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0); return c.getTimeInMillis(); }
        return period == WEEK ? now - 7 * 86400000L : period == MONTH ? now - 30 * 86400000L : 0;
    }
    /** Most played in a period; plays becomes the number of plays in the period. */
    static List<Track> top(DeskStore s, String kind, int period, long now, int limit) {
        if (period == EVER) return tracks(s, kind, "plays>0", null, "plays DESC,last_played DESC", limit);
        List<Track> out = new ArrayList<>();
        try { for (Object[] r : s.rows("SELECT t.path,t.title,t.artist,t.album,t.genre,t.year,t.track,t.folder,t.added,t.favorite,COUNT(*) AS n,MAX(p.at) FROM plays p JOIN tracks t ON t.path=p.path WHERE t.kind=? AND p.at>=? GROUP BY p.path ORDER BY n DESC,MAX(p.at) DESC LIMIT " + Math.max(1, limit), kind, since(period, now))) out.add(track(r)); } catch (SQLException ignored) {}
        return out;
    }
    static void played(DeskStore s, String path) {
        long now = System.currentTimeMillis();
        try { s.update("INSERT INTO plays(path,at) VALUES(?,?)", path, now); s.update("UPDATE tracks SET plays=plays+1,last_played=? WHERE path=?", now, path); } catch (SQLException unsaved) { DeskMain.lost(unsaved); }
    }
    List<Group> groups(String column) {
        List<Group> out = new ArrayList<>();
        String q = query.trim().isEmpty() ? "" : " AND " + column + " LIKE ?";
        List<Object> args = new ArrayList<>(); args.add(kind); if (!q.isEmpty()) args.add("%" + query.trim() + "%");
        String order = column.equals("year") ? column + " DESC" : column + " COLLATE NOCASE";
        try {
            String extra = column.equals("album") ? "MAX(artist)" : column.equals("artist") ? "COUNT(DISTINCT album)" : "''";
            for (Object[] r : d.store.rows("SELECT " + column + ",COUNT(*)," + extra + ",MIN(path),MAX(path) FROM tracks WHERE kind=?" + q + " GROUP BY " + column + " ORDER BY " + order, args.toArray())) {
                String v = r[0] + ""; String label = v;
                if (column.equals("year")) label = v.equals("0") ? "Sem ano" : v;
                else if (column.equals("folder")) label = v.isEmpty() ? "Sem pasta" : new File(v).getName().isEmpty() ? v : new File(v).getName();
                else if (v.isEmpty()) label = column.equals("artist") ? "Artista desconhecido" : column.equals("album") ? "Álbum desconhecido" : "Sem género";
                Group g = new Group(v, label, ((Number) r[1]).intValue());
                if (column.equals("album") && r[2] != null && !(r[2] + "").isEmpty()) g.detail = r[2] + "";
                if (column.equals("artist") && r[2] instanceof Number && ((Number) r[2]).intValue() > 0) { int n = ((Number) r[2]).intValue(); g.detail = n + (n == 1 ? " álbum" : " álbuns"); }
                if (!video()) g.songs = Arrays.asList(r[3] + "", r[4] + ""); out.add(g);
            }
        } catch (SQLException ignored) {}
        return out;
    }

    /** Looks for music (or videos) in the added folders: new files come in, changed ones are re-read, missing ones leave. */
    static int[] scan(DeskStore s, String kind, List<String> folders) throws Exception {
        Set<String> seen = new HashSet<>(); int added = 0, total = 0;
        Map<String, Long> known = new HashMap<>();
        for (Object[] r : s.rows("SELECT path,modified FROM tracks WHERE kind=?", kind)) known.put(r[0] + "", ((Number) r[1]).longValue());
        boolean auto = s.db.getAutoCommit(); s.db.setAutoCommit(false);
        try {
            for (String folder : folders) {
                Path root = Paths.get(folder); if (!Files.isDirectory(root)) continue;
                List<Path> files = new ArrayList<>();
                Files.walkFileTree(root, EnumSet.noneOf(FileVisitOption.class), 24, new SimpleFileVisitor<Path>() {
                    @Override public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes a) { String n = dir.getFileName() == null ? "" : dir.getFileName().toString(); return !dir.equals(root) && (n.startsWith(".") || n.startsWith("$") || n.equalsIgnoreCase("System Volume Information")) ? FileVisitResult.SKIP_SUBTREE : FileVisitResult.CONTINUE; }
                    @Override public FileVisitResult visitFile(Path f, BasicFileAttributes a) { if (a.isRegularFile() && accepts(kind, f.getFileName().toString()) && files.size() < 100000) files.add(f); return FileVisitResult.CONTINUE; }
                    @Override public FileVisitResult visitFileFailed(Path f, IOException e) { return FileVisitResult.CONTINUE; }
                });
                for (Path p : files) {
                    File f = p.toFile(); String path = f.getAbsolutePath(); if (!seen.add(path)) continue; total++;
                    long modified = f.lastModified(); Long had = known.get(path);
                    if (had != null && had == modified) continue;
                    DeskTags t = kind.equals(AUDIO) ? DeskTags.read(f) : video(f);
                    String dir = f.getParent() == null ? "" : f.getParent();
                    if (had == null) { s.update("INSERT OR REPLACE INTO tracks(path,kind,title,artist,album,album_artist,genre,year,track,folder,size,modified,added) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)", path, kind, t.title, t.artist, t.album, t.albumArtist, t.genre, t.year, t.track, dir, f.length(), modified, System.currentTimeMillis()); added++; }
                    else s.update("UPDATE tracks SET title=?,artist=?,album=?,album_artist=?,genre=?,year=?,track=?,folder=?,size=?,modified=? WHERE path=?", t.title, t.artist, t.album, t.albumArtist, t.genre, t.year, t.track, dir, f.length(), modified, path);
                }
            }
            // Files that disappeared from the added folders leave the library (the others, added one by one, stay while they exist).
            for (String path : known.keySet()) if (!seen.contains(path) && !new File(path).isFile()) s.update("DELETE FROM tracks WHERE path=?", path);
            s.db.commit();
        } catch (Exception e) { s.db.rollback(); throw e; }
        finally { s.db.setAutoCommit(auto); }
        return new int[]{added, total};
    }
    /** Videos: the title is the file name; the year is the file's date. */
    static DeskTags video(File f) {
        DeskTags t = new DeskTags(); t.title = f.getName().replaceFirst("\\.[^.]+$", "").replace('_', ' ').trim();
        Calendar c = Calendar.getInstance(); c.setTimeInMillis(f.lastModified()); t.year = c.get(Calendar.YEAR); t.album = f.getParentFile() == null ? "" : f.getParentFile().getName();
        return t;
    }
    static void addFiles(DeskStore s, String kind, List<File> files) throws SQLException {
        for (File f : files) {
            if (!accepts(kind, f.getName())) continue;
            DeskTags t = kind.equals(AUDIO) ? DeskTags.read(f) : video(f);
            s.update("INSERT OR REPLACE INTO tracks(path,kind,title,artist,album,album_artist,genre,year,track,folder,size,modified,added) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)", f.getAbsolutePath(), kind, t.title, t.artist, t.album, t.albumArtist, t.genre, t.year, t.track, f.getParent() == null ? "" : f.getParent(), f.length(), f.lastModified(), System.currentTimeMillis());
        }
    }

    // ================================================================ ecrã
    Node view() { if (video()) return page(); if (room == null) room = new Room(); room.library(); return room; }

    /** 5.103: a música em duas partes: a biblioteca à esquerda e o leitor grande à direita. Numa janela estreita mostra
     *  uma de cada vez, com um pequeno leitor por baixo da lista. */
    Room room;
    final class Room extends StackPane {
        static final double BOTH = 820; final VBox left = new VBox(); final SplitPane both = new SplitPane(); final DeskPlayer player = d.media.screen; boolean alone, wide = true; HBox mini; DeskArt.Thumb miniArt;
        Room() {
            getStyleClass().add("page"); setMinSize(0, 0); left.setMinWidth(330); both.getStyleClass().add("music-split"); player.onBack = () -> { alone = false; arrange(); };
            widthProperty().addListener((o, a, b) -> { boolean now = b.doubleValue() >= BOTH; if (now != wide || getChildren().isEmpty()) { wide = now; arrange(); } });
            d.media.changedToo = () -> { if (mini != null) { Track t = d.media.track(); miniArt.show(t == null ? Collections.emptyList() : Collections.singletonList(t.path), "music"); mini.setVisible(t != null); mini.setManaged(t != null); } }; arrange();
        }
        void library() { left.getChildren().setAll(page()); }
        void arrange() {
            player.leave.setVisible(!wide); player.leave.setManaged(!wide); both.getItems().clear(); getChildren().clear(); bottom();
            if (!wide) { left.setMinWidth(0); player.pane.setMinWidth(0); getChildren().setAll(alone ? player.pane : left); return; }
            alone = false; left.setMinWidth(330); player.pane.setMinWidth(420); both.getItems().setAll(left, player.pane); getChildren().setAll(both); double at = .36; try { at = Double.parseDouble(d.store.get("music_split", "0.36")); } catch (NumberFormatException ignored) {}
            both.setDividerPositions(Math.max(.2, Math.min(.6, at))); both.getDividers().get(0).positionProperty().addListener((o, a, b) -> { if (both.getScene() != null && both.lookupAll(".split-pane-divider").stream().anyMatch(Node::isPressed)) d.store.put("music_split", String.format(Locale.ROOT, "%.3f", b.doubleValue())); });
        }
        /** O pequeno leitor por baixo da lista, só na janela estreita. */
        void bottom() {
            if (mini == null) {
                miniArt = new DeskArt.Thumb(44, 12); Label name = DeskUi.heading(""), by = DeskUi.muted(""); name.setWrapText(false); name.textProperty().bind(d.media.now.textProperty()); by.textProperty().bind(d.media.who.textProperty()); VBox words = new VBox(1, name, by); words.setMinWidth(0); HBox.setHgrow(words, Priority.ALWAYS);
                Button play = DeskUi.iconButton("play", "Tocar / pausa", d.media::toggle); DeskMedia.follow(play, d.media.playing, 20); mini = new HBox(12, miniArt, words, play, DeskUi.iconButton("next", "Seguinte", d.media::next), DeskUi.iconButton("lyrics", "Abrir o leitor e a letra", () -> { alone = true; arrange(); }));
                mini.setAlignment(Pos.CENTER_LEFT); mini.getStyleClass().add("now-playing"); mini.setPadding(new Insets(8, 14, 8, 14)); mini.setCursor(javafx.scene.Cursor.HAND); mini.setOnMouseClicked(e -> { alone = true; arrange(); }); d.media.changedToo.run();
            }
            if (left.getChildren().size() == 1 && left.getChildren().get(0) instanceof VBox) { VBox page = (VBox) left.getChildren().get(0); page.getChildren().remove(mini); if (!wide) page.getChildren().add(mini); }
        }
    }
    /** Abre um álbum, artista, género… a partir de outro sítio (menu do leitor). */
    void group(String column, String value) { tab = column.equals("album") ? "Álbuns" : "Artistas"; groupColumn = column; groupValue = value; groupLabel = value; special = null; query = ""; if (room != null) { room.alone = false; room.arrange(); } reopen(); }

    Node page() {
        VBox page = new VBox(video() ? 12 : 10); page.setPadding(video() ? new Insets(20, 28, 14, 28) : new Insets(18, 14, 10, 20)); VBox.setVgrow(page, Priority.ALWAYS); page.setMinWidth(0); page.getStyleClass().add("page");
        TextField search = new DeskSearch(query); search.setPromptText(video() ? "Pesquisar vídeos ou pastas" : "Pesquisar músicas, artistas ou álbuns"); search.setPrefWidth(300);
        MenuButton more = new MenuButton("Mais");
        MenuItem files = new MenuItem(video() ? "Adicionar vídeos…" : "Adicionar músicas…"); files.setOnAction(e -> addFiles());
        MenuItem managed = new MenuItem("Pastas adicionadas…"); managed.setOnAction(e -> manageFolders());
        MenuItem rescan = new MenuItem("Procurar de novo nas pastas"); rescan.setOnAction(e -> rescan(true));
        more.getItems().addAll(files, managed, rescan);
        HBox head = DeskUi.row(DeskUi.title(video() ? "Vídeos" : "Música"), DeskUi.grow(), search, DeskUi.button("Adicionar pasta", true, this::addFolder), more);
        if (!video()) { HBox.setHgrow(search, Priority.ALWAYS); search.setMaxWidth(Double.MAX_VALUE); Button add = DeskUi.iconButton("plus", "Adicionar pasta com música", this::addFolder); head.getChildren().setAll(DeskUi.title("Música"), DeskUi.grow(), add, more); }
        // Tabs like on the phone
        HBox tabs = new HBox(2); tabs.setAlignment(Pos.CENTER_LEFT); tabs.setPadding(new Insets(4));
        java.util.List<ToggleButton> tabButtons = new java.util.ArrayList<>(); int chosenTab = -1;
        for (String t : video() ? VIDEO_TABS : AUDIO_TABS) {
            ToggleButton b = new ToggleButton(t); b.getStyleClass().add("chip"); b.setSelected(t.equals(tab) && groupValue == null && special == null);
            if (b.isSelected()) chosenTab = tabButtons.size(); tabButtons.add(b);
            b.setOnAction(e -> { tab = t; groupColumn = null; groupValue = null; special = null; reopen(); });
            tabs.getChildren().add(b);
        }
        /* 5.87: separadores em vidro líquido; a lente desliza entre eles, como no telemóvel */
        GridPane grid = new GridPane(); grid.setHgap(4); grid.setVgap(4); if (video()) DeskGlass.tabs(tabs, "videos", tabButtons, chosenTab);
        if (!video()) { // duas filas de quatro, sempre todas à vista
            tabs.getChildren().clear(); tabs.getStyleClass().remove("glass-tabs"); grid.getStyleClass().add("tab-grid"); for (int i = 0; i < 4; i++) { ColumnConstraints c = new ColumnConstraints(); c.setPercentWidth(25); c.setHgrow(Priority.ALWAYS); grid.getColumnConstraints().add(c); }
            for (int i = 0; i < tabButtons.size(); i++) { ToggleButton b = tabButtons.get(i); b.setMaxWidth(Double.MAX_VALUE); b.setMinWidth(0); grid.add(b, i % 4, i / 4); }
        }
        ScrollPane tabScroll = new ScrollPane(tabs); tabScroll.setFitToHeight(true); tabScroll.getStyleClass().add("page-scroll"); tabScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.NEVER); tabScroll.setMinHeight(44);
        ListView<Object> list = new ListView<>(); list.getStyleClass().add("library-list"); VBox.setVgrow(list, Priority.ALWAYS);
        Label info = DeskUi.muted("");
        Map<Object, List<Track>> owners = new IdentityHashMap<>(); Set<Object> showPlays = Collections.newSetFromMap(new IdentityHashMap<>());
        list.setCellFactory(v -> new Cell(owners, showPlays));
        Runnable fill = () -> fill(list, owners, showPlays, info);
        // 5.56: one click selects (Ctrl/Shift for several), a double click or Enter plays; search waits for a pause in typing.
        list.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        list.setOnKeyPressed(e -> { if (e.getCode() == javafx.scene.input.KeyCode.ENTER) { Object o = list.getSelectionModel().getSelectedItem(); if (o instanceof Track) playFrom(list, owners, (Track) o); } });
        javafx.animation.PauseTransition typing = new javafx.animation.PauseTransition(javafx.util.Duration.millis(220)); typing.setOnFinished(e -> fill.run());
        search.textProperty().addListener((o, a, b) -> { query = b; typing.playFromStart(); });
        Label chosen = DeskUi.muted(""); HBox selection = DeskUi.row(chosen, DeskUi.grow(),
            DeskUi.button("Tocar", true, () -> { List<Track> sel = selected(list, null); if (!sel.isEmpty()) d.media.play(sel, 0); }),
            DeskUi.button("Tocar a seguir", false, () -> d.media.playNext(selected(list, null))),
            DeskUi.button("Adicionar à fila", false, () -> d.media.enqueue(selected(list, null))),
            DeskUi.button("Limpar selecção", false, () -> list.getSelectionModel().clearSelection()));
        selection.getStyleClass().add("selection-row"); selection.setVisible(false); selection.setManaged(false);
        list.getSelectionModel().getSelectedItems().addListener((javafx.collections.ListChangeListener<Object>) c -> {
            int n = selected(list, null).size(); selection.setVisible(n > 0); selection.setManaged(n > 0);
            chosen.setText(n == 0 ? "" : (n == 1 ? (video() ? "1 vídeo seleccionado" : "1 música seleccionada") : n + (video() ? " vídeos seleccionados" : " músicas seleccionadas")) + (video() ? " · duplo clique toca" : ""));
        });
        d.media.changed = list::refresh;
        if (video()) page.getChildren().addAll(head, tabScroll);
        else {
            page.getChildren().addAll(head, search, grid); int[] was = {0};
            list.widthProperty().addListener((o, a, b) -> { int now = across(list); if (was[0] != now) { was[0] = now; if ("album".equals(list.getUserData()) || "artist".equals(list.getUserData())) javafx.application.Platform.runLater(fill); } });
        }
        if (groupValue != null || special != null) {
            String title = groupValue != null ? groupLabel : special.equals("recent") ? (video() ? "Adicionados recentemente" : "Adicionadas recentemente") : special.equals("history") ? (video() ? "Vistos recentemente" : "Ouvidas recentemente") : (video() ? "Mais vistos" : "Mais ouvidas");
            page.getChildren().add(DeskUi.row(DeskUi.iconButton("back", "Voltar", () -> { groupValue = null; special = null; reopen(); }), DeskUi.heading(title), DeskUi.grow(), DeskUi.button(video() ? "Ver tudo" : "Tocar tudo", !video(), () -> playAll(list))));
            if (!video() && groupValue != null && !groupColumn.equals("folder") && !groupColumn.equals("year") && !groupColumn.equals("genre")) {
                HBox row = (HBox) page.getChildren().get(page.getChildren().size() - 1); DeskArt.Thumb art = new DeskArt.Thumb(64, groupColumn.equals("artist") ? 64 : 16); List<String> songs = new ArrayList<>(); for (Track t : tracks(d.store, kind, groupColumn + "=?", Collections.singletonList(groupValue), "track", 3)) songs.add(t.path); art.show(songs, groupColumn.equals("artist") ? "person" : "disc"); row.getChildren().add(1, art); ((Label) row.getChildren().get(2)).setMinWidth(0); HBox.setHgrow(row.getChildren().get(2), Priority.ALWAYS); row.getChildren().remove(3);
            }
        }
        if (video() && d.media.isVideo()) page.getChildren().add(d.media.videoCard());
        page.getChildren().addAll(info, selection, list);
        if (video()) page.getChildren().add(d.media.bar()); else { selection.getChildren().setAll(chosen, DeskUi.grow(), DeskUi.iconButton("play", "Tocar as seleccionadas", () -> { List<Track> sel = selected(list, null); if (!sel.isEmpty()) d.media.play(sel, 0); }), DeskUi.iconButton("queue", "Adicionar à fila", () -> d.media.enqueue(selected(list, null))), DeskUi.iconButton("close", "Limpar selecção", () -> list.getSelectionModel().clearSelection())); if (room != null && !room.wide) page.getChildren().add(room.mini); }
        shown = list; fill.run();
        if (wanted != null) { String path = wanted; wanted = null; javafx.application.Platform.runLater(() -> reveal(path)); }
        if (folders().isEmpty() && !scanning) countEmpty(list);
        else rescan(false);
        return page;
    }
    void countEmpty(ListView<Object> list) { try { if (d.store.count("SELECT COUNT(*) FROM tracks WHERE kind=?", kind) == 0) list.setPlaceholder(empty()); } catch (SQLException ignored) {} }
    Node empty() {
        VBox box = DeskUi.card(DeskUi.heading(video() ? "Junte os seus vídeos" : "Junte a sua música"),
            DeskUi.text(video() ? "Adicione as pastas onde guarda vídeos (por exemplo Vídeos ou Transferências). O Seeky volta a procurar nelas sempre que abrir este ecrã." : "Adicione as pastas onde guarda música (por exemplo Música ou Transferências). O Seeky organiza por faixas, álbuns, artistas, géneros e anos, e volta a procurar nelas sempre que abrir este ecrã."),
            DeskUi.row(DeskUi.button("Adicionar pasta", true, this::addFolder), DeskUi.button(video() ? "Adicionar vídeos" : "Adicionar músicas", false, this::addFiles)));
        box.setMaxWidth(560); box.setMaxHeight(Region.USE_PREF_SIZE);
        StackPane wrap = new StackPane(box); StackPane.setAlignment(box, Pos.TOP_CENTER); wrap.setPadding(new Insets(20, 0, 0, 0)); return wrap;
    }
    static int across(ListView<Object> list) { return Math.max(2, Math.min(6, (int) ((list.getWidth() - 26) / 142))); }
    void playAll(ListView<Object> list) { List<Track> all = new ArrayList<>(); for (Object o : list.getItems()) if (o instanceof Track) all.add((Track) o); if (!all.isEmpty()) d.media.play(all, 0); }

    String groupColumnOf(String t) {
        switch (t) { case "Artistas": return "artist"; case "Álbuns": return "album"; case "Géneros": return "genre"; case "Anos": return "year"; case "Pastas": return "folder"; default: return null; }
    }
    String search() { return "title LIKE ? OR artist LIKE ? OR album LIKE ? OR folder LIKE ?"; }
    List<Object> searchArgs() { String q = "%" + query.trim() + "%"; return Arrays.asList(q, q, q, q); }
    void fill(ListView<Object> list, Map<Object, List<Track>> owners, Set<Object> showPlays, Label info) {
        owners.clear(); showPlays.clear();
        List<Object> out = new ArrayList<>(); String q = query.trim(); long now = System.currentTimeMillis();
        String order = video() ? "added DESC" : "title COLLATE NOCASE";
        List<Track> tracks;
        if (special != null) {
            if (special.equals("recent")) tracks = tracks(d.store, kind, q.isEmpty() ? null : search(), q.isEmpty() ? null : searchArgs(), "added DESC", 300);
            else if (special.equals("history")) tracks = tracks(d.store, kind, "last_played>0", null, "last_played DESC", 200);
            else { out.add(PERIOD_ROW); tracks = top(d.store, kind, period, now, 200); showPlays.addAll(tracks); }
            for (Track t : tracks) owners.put(t, tracks);
            out.addAll(tracks); if (tracks.isEmpty()) out.add(new Section(period == TODAY ? (video() ? "Ainda não viu nada hoje." : "Ainda não ouviu nada hoje.") : "Nada neste período.", null, null));
            info.setText(count(tracks.size()));
        } else if (groupValue != null) {
            String ord = groupColumn.equals("album") ? "track,title COLLATE NOCASE" : groupColumn.equals("artist") ? "album COLLATE NOCASE,track,title COLLATE NOCASE" : order;
            List<Object> args = new ArrayList<>(); args.add(groupColumn.equals("year") ? (Object) Integer.parseInt(groupValue) : groupValue); if (!q.isEmpty()) args.addAll(searchArgs());
            tracks = tracks(d.store, kind, groupColumn + "=?" + (q.isEmpty() ? "" : " AND (" + search() + ")"), args, ord, 0);
            for (Track t : tracks) owners.put(t, tracks); out.addAll(tracks); info.setText(count(tracks.size()));
        } else if (tab.equals("Início") && q.isEmpty()) {
            List<Track> recent = tracks(d.store, kind, null, null, "added DESC", 6), top = top(d.store, kind, period, now, 8), history = tracks(d.store, kind, "last_played>0", null, "last_played DESC", 5), favs = tracks(d.store, kind, "favorite=1", null, "title COLLATE NOCASE", 5);
            section(out, owners, video() ? "Adicionados recentemente" : "Adicionadas recentemente", recent, () -> { special = "recent"; reopen(); });
            out.add(new Section(video() ? "Mais vistos" : "Mais ouvidas", "Ver todas", () -> { special = "top"; reopen(); })); out.add(PERIOD_ROW);
            showPlays.addAll(top); for (Track t : top) { out.add(t); owners.put(t, top); }
            if (top.isEmpty()) out.add(new Section(period == TODAY ? (video() ? "Ainda não viu nada hoje." : "Ainda não ouviu nada hoje.") : "Nada neste período.", null, null));
            if (!history.isEmpty()) section(out, owners, video() ? "Vistos recentemente" : "Ouvidas recentemente", history, () -> { special = "history"; reopen(); });
            if (!favs.isEmpty()) section(out, owners, video() ? "Favoritos" : "Favoritas", favs, () -> { tab = video() ? "Favoritos" : "Favoritas"; reopen(); });
            long all = 0; try { all = d.store.count("SELECT COUNT(*) FROM tracks WHERE kind=?", kind); } catch (SQLException ignored) {}
            info.setText(all == 0 ? "" : count((int) all) + " na biblioteca");
            if (all == 0) out.clear();
        } else if (groupColumnOf(tab) != null) {
            String column = groupColumnOf(tab); List<Group> groups = groups(column); if (!video() && (column.equals("album") || column.equals("artist"))) out.addAll(tiles(groups, across(list))); else out.addAll(groups);
            list.setUserData(column); info.setText(groups.size() + " " + tab.toLowerCase(Locale.ROOT));
        } else {
            String where = q.isEmpty() ? "" : search(); List<Object> args = q.isEmpty() ? null : new ArrayList<>(searchArgs());
            if (tab.startsWith("Favorit")) where = where.isEmpty() ? "favorite=1" : "favorite=1 AND (" + where + ")";
            tracks = tracks(d.store, kind, where, args, order, 0);
            for (Track t : tracks) owners.put(t, tracks); out.addAll(tracks); info.setText(count(tracks.size()));
        }
        list.setItems(FXCollections.observableArrayList(out));
        if (out.isEmpty()) { list.setPlaceholder(folders().isEmpty() && info.getText().isEmpty() ? empty() : DeskUi.muted(q.isEmpty() ? "Nada aqui ainda." : "Nada encontrado com \"" + q + "\".")); }
    }
    void section(List<Object> out, Map<Object, List<Track>> owners, String title, List<Track> tracks, Runnable all) {
        if (tracks.isEmpty()) return; out.add(new Section(title, "Ver todas", all)); for (Track t : tracks) { out.add(t); owners.put(t, tracks); }
    }
    String count(int n) { return video() ? n + (n == 1 ? " vídeo" : " vídeos") : n + (n == 1 ? " música" : " músicas"); }
    /** Desenha de novo só a biblioteca quando o ecrã já está aberto: o leitor ao lado não pisca nem perde o lugar da letra. */
    void reopen() { if (room != null && room.getScene() != null && d.current.equals("music")) room.library(); else d.open(kind.equals(AUDIO) ? "music" : "videos"); }

    /** The selected tracks in list order; with {@code t} not among them, just {@code t}. */
    static List<Track> selected(ListView<Object> list, Track t) {
        List<Track> out = new ArrayList<>(); for (Object o : list.getItems()) if (o instanceof Track && list.getSelectionModel().getSelectedItems().contains(o)) out.add((Track) o);
        if (t != null && !out.contains(t)) return Collections.singletonList(t);
        return out;
    }
    /** Plays {@code t}: with several selected, those; otherwise from it in the list it came from (its section). */
    void playFrom(ListView<Object> list, Map<Object, List<Track>> owners, Track t) {
        List<Track> sel = selected(list, t);
        if (sel.size() > 1) { d.media.play(sel, sel.indexOf(t)); return; }
        List<Track> owner = owners.getOrDefault(t, Collections.singletonList(t)); d.media.play(owner, Math.max(0, owner.indexOf(t)));
    }
    /** One row: a track, a group (album, artist…), a section heading or the periods. */
    final class Cell extends ListCell<Object> {
        final Map<Object, List<Track>> owners; final Set<Object> showPlays;
        Cell(Map<Object, List<Track>> owners, Set<Object> showPlays) { this.owners = owners; this.showPlays = showPlays; }
        // 5.56: a track row is built once per cell and only its words change when scrolling (much lighter in long lists).
        HBox trackRow; StackPane trackBadge; DeskArt.Thumb trackArt, groupArt; HBox tileRow; int tileCount; double tileSize; final List<Tile> tileList = new ArrayList<>(); HBox groupRow; Label groupName, groupSub; Label trackTitle, trackSub, trackPlays; Button trackFav; ContextMenu trackMenu; String badgeIcon = "";
        Track track() { Object o = getItem(); return o instanceof Track ? (Track) o : null; }
        void buildTrack() {
            trackBadge = new StackPane(); trackBadge.getStyleClass().add("badge"); trackBadge.setMinSize(40, 40); trackBadge.setMaxSize(40, 40);
            if (!video()) { trackArt = new DeskArt.Thumb(46, 14); prefWidthProperty().bind(getListView().widthProperty().subtract(24)); }
            trackTitle = DeskUi.heading(""); trackTitle.setWrapText(false); trackPlaysWidth(); trackSub = DeskUi.muted(""); trackSub.setWrapText(false);
            VBox words = new VBox(2, trackTitle, trackSub); HBox.setHgrow(words, Priority.ALWAYS); words.setMinWidth(0);
            trackFav = new Button("♡"); trackFav.getStyleClass().add("heart"); trackFav.setTooltip(new Tooltip(video() ? "Favorito" : "Favorita"));
            trackFav.setOnAction(e -> { Track t = track(); if (t == null) return; t.favorite = !t.favorite; try { d.store.update("UPDATE tracks SET favorite=? WHERE path=?", t.favorite ? 1 : 0, t.path); } catch (SQLException unsaved) { DeskMain.lost(unsaved); } trackFav.setText(t.favorite ? "♥" : "♡"); if (!video()) d.media.screen.states(); });
            trackRow = new HBox(video() ? 14 : 12, video() ? trackBadge : trackArt, words, trackPlays, trackFav); trackRow.setAlignment(Pos.CENTER_LEFT);
            MenuItem play = new MenuItem("Tocar"); play.setOnAction(e -> { Track t = track(); if (t != null) playFrom(getListView(), owners, t); });
            MenuItem next = new MenuItem("Tocar a seguir"); next.setOnAction(e -> { Track t = track(); if (t != null) d.media.playNext(selected(getListView(), t)); });
            MenuItem queue = new MenuItem("Adicionar à fila"); queue.setOnAction(e -> { Track t = track(); if (t != null) d.media.enqueue(selected(getListView(), t)); });
            MenuItem folder = new MenuItem("Abrir a pasta"); folder.setOnAction(e -> { Track t = track(); if (t != null) DeskFiles.system(new File(t.path).getParentFile()); });
            MenuItem external = new MenuItem("Abrir no Windows"); external.setOnAction(e -> { Track t = track(); if (t != null) DeskFiles.system(new File(t.path)); });
            MenuItem remove = new MenuItem("Remover da biblioteca"); remove.setOnAction(e -> { List<Track> gone = new ArrayList<>(selected(getListView(), track())); ListView<Object> lv = getListView(); for (Track t : gone) { try { d.store.update("DELETE FROM tracks WHERE path=?", t.path); } catch (SQLException unsaved) { DeskMain.lost(unsaved); } lv.getItems().remove(t); } });
            trackMenu = new ContextMenu(play, next, queue, new SeparatorMenuItem(), folder, external, remove);
        }
        void trackPlaysWidth() { trackPlays = DeskUi.muted(""); trackPlays.setMinWidth(Region.USE_PREF_SIZE); }
        void buildGroup() {
            groupArt = new DeskArt.Thumb(46, 14); groupName = DeskUi.heading(""); groupName.setWrapText(false); groupSub = DeskUi.muted(""); groupSub.setWrapText(false); VBox words = new VBox(2, groupName, groupSub); words.setMinWidth(0); HBox.setHgrow(words, Priority.ALWAYS); groupRow = new HBox(12, groupArt, words); groupRow.setAlignment(Pos.CENTER_LEFT);
            prefWidthProperty().unbind(); prefWidthProperty().bind(getListView().widthProperty().subtract(24));
        }
        /** Uma capa grande com o nome por baixo. */
        final class Tile extends Button {
            final DeskArt.Thumb art; final Label name = DeskUi.heading(""), more = DeskUi.muted(""); Group group; final String column;
            Tile(double size, String column) { this.column = column; art = new DeskArt.Thumb(size, column.equals("artist") ? size : 22); name.setWrapText(false); more.setWrapText(false); name.setMaxWidth(size); more.setMaxWidth(size); VBox v = new VBox(1, art, name, more); VBox.setMargin(name, new Insets(7, 0, 0, 0)); if (column.equals("artist")) v.setAlignment(Pos.TOP_CENTER); setGraphic(v); getStyleClass().add("cover-tile"); setOnAction(e -> { groupColumn = column; groupValue = group.value; groupLabel = group.label; reopen(); }); }
            void set(Group g) { group = g; setVisible(g != null); if (g == null) return; art.show(g.songs, column.equals("artist") ? "person" : "disc"); name.setText(g.label); more.setText(column.equals("album") && !g.detail.isEmpty() ? g.detail : count(g.count)); setAccessibleText(g.label + ", " + count(g.count)); }
        }
        void tiles(Tiles row) {
            String column = (String) getListView().getUserData(); int n = across(getListView()); double size = Math.max(60, Math.floor((getListView().getWidth() - 30 - (n - 1) * 12) / n)); if (tileRow == null || tileCount != n || tileSize != size || !tileList.get(0).column.equals(column)) { tileCount = n; tileSize = size; tileList.clear(); tileRow = new HBox(12); for (int i = 0; i < n; i++) tileList.add(new Tile(size, column)); tileRow.getChildren().addAll(tileList); }
            for (int i = 0; i < n; i++) tileList.get(i).set(i < row.groups.size() ? row.groups.get(i) : null); setGraphic(tileRow); setOnMouseClicked(null); setContextMenu(null); getStyleClass().add("section-cell");
        }
        @Override protected void updateItem(Object item, boolean empty) {
            super.updateItem(item, empty); setText(null); getStyleClass().removeAll("section-cell", "track-cell", "playing");
            if (empty || item == null) { setGraphic(null); setOnMouseClicked(null); setContextMenu(null); return; }
            if (item == PERIOD_ROW) {
                HBox row = new HBox(6); row.setPadding(new Insets(2, 0, 6, 0));
                for (int i = 0; i < PERIODS.length; i++) { final int p = i; ToggleButton b = new ToggleButton(PERIODS[i]); b.getStyleClass().addAll("chip", video() ? "wide" : "small"); b.setSelected(period == i); b.setOnAction(e -> { period = p; reopen(); }); row.getChildren().add(b); }
                setGraphic(row); setOnMouseClicked(null); setContextMenu(null); getStyleClass().add("section-cell"); return;
            }
            if (item instanceof Section) {
                Section s = (Section) item; HBox row = new HBox(10); row.setAlignment(Pos.CENTER_LEFT); row.setPadding(new Insets(12, 0, 4, 0));
                Label t = s.run == null ? DeskUi.muted(s.title) : DeskUi.heading(s.title); row.getChildren().addAll(t, DeskUi.grow());
                if (s.action != null) { Hyperlink l = new Hyperlink(s.action); l.getStyleClass().add("link"); l.setOnAction(e -> s.run.run()); row.getChildren().add(l); }
                setGraphic(row); setOnMouseClicked(null); setContextMenu(null); getStyleClass().add("section-cell"); return;
            }
            if (item instanceof Tiles) { tiles((Tiles) item); return; }
            if (item instanceof Group) {
                Group g = (Group) item; String column = (String) getListView().getUserData();
                if (!video()) {
                    if (groupRow == null) buildGroup(); groupArt.show(g.songs, "folder".equals(column) ? "folder" : "disc"); groupName.setText(g.label); groupSub.setText(count(g.count) + ("folder".equals(column) ? " · " + g.value : "")); setGraphic(groupRow); getStyleClass().add("track-cell"); setContextMenu(null);
                    setOnMouseClicked(e -> { groupColumn = column; groupValue = g.value; groupLabel = g.label; reopen(); }); return;
                }
                String icon = "folder".equals(column) ? "folder" : "year".equals(column) ? "study" : "artist".equals(column) ? "person" : "genre".equals(column) ? "game" : "disc";
                HBox row = new HBox(14, badge(icon), new VBox(2, DeskUi.heading(g.label), DeskUi.muted((g.detail.isEmpty() ? "" : g.detail + " · ") + count(g.count) + ("folder".equals(column) ? " · " + g.value : "")))); row.setAlignment(Pos.CENTER_LEFT);
                setGraphic(row); getStyleClass().add("track-cell"); setContextMenu(null);
                setOnMouseClicked(e -> { groupColumn = column; groupValue = g.value; groupLabel = g.label; reopen(); });
                return;
            }
            Track t = (Track) item; boolean current = t.path.equals(d.media.currentPath());
            String sub = video() ? (t.album.isEmpty() ? "" : t.album) + (t.year > 0 ? " · " + t.year : "") : (t.artist.isEmpty() ? "Artista desconhecido" : t.artist) + (t.album.isEmpty() ? "" : " · " + t.album);
            if (!playable(t.path)) sub += " · abre no leitor do Windows";
            if (trackRow == null) buildTrack();
            if (!video()) { trackArt.show(Collections.singletonList(t.path), "music"); trackArt.playing.setVisible(current); }
            String icon = current ? "play" : video() ? "video" : "music"; if (!icon.equals(badgeIcon)) { trackBadge.getChildren().setAll(DeskUi.icon(icon, 20)); badgeIcon = icon; }
            trackTitle.setText(t.title); trackSub.setText(sub);
            boolean plays = showPlays.contains(t) && t.plays > 0; trackPlays.setText(plays ? t.plays + (t.plays == 1 ? " vez" : " vezes") : ""); trackPlays.setVisible(plays); trackPlays.setManaged(plays);
            trackFav.setText(t.favorite ? "♥" : "♡");
            setGraphic(trackRow); getStyleClass().add("track-cell"); if (current) getStyleClass().add("playing");
            setOnMouseClicked(e -> { if (e.getButton() == javafx.scene.input.MouseButton.PRIMARY && e.getClickCount() == 2) { Track now = track(); if (now != null) playFrom(getListView(), owners, now); } });
            setContextMenu(trackMenu);
        }
    }
    static Node badge(String icon) { StackPane b = new StackPane(DeskUi.icon(icon, 20)); b.getStyleClass().add("badge"); b.setMinSize(40, 40); b.setMaxSize(40, 40); return b; }

    // ================================================================ pastas
    void addFolder() {
        DirectoryChooser c = new DirectoryChooser(); c.setTitle(video() ? "Pasta com vídeos" : "Pasta com música");
        String home = System.getProperty("user.home"); File guess = new File(home, video() ? "Videos" : "Music"); if (guess.isDirectory()) c.setInitialDirectory(guess);
        File dir = c.showDialog(d.stage); if (dir == null) return;
        List<String> all = folders(); if (!all.contains(dir.getAbsolutePath())) all.add(dir.getAbsolutePath()); folders(all);
        rescan(true);
    }
    void addFiles() {
        FileChooser fc = new FileChooser(); List<String> pats = new ArrayList<>(); for (String e : video() ? VIDEO_TYPES : AUDIO_TYPES) pats.add("*." + e);
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter(video() ? "Vídeos" : "Música", pats));
        List<File> f = fc.showOpenMultipleDialog(d.stage); if (f == null || f.isEmpty()) return;
        d.run("A juntar à biblioteca…", () -> { addFiles(d.store, kind, f); return f.size(); }, n -> { tab = video() ? "Vídeos" : "Faixas"; reopen(); });
    }
    void manageFolders() {
        Dialog<ButtonType> dialog = new Dialog<>(); dialog.setTitle("Seeky"); dialog.setHeaderText("Pastas adicionadas"); DeskUi.style(dialog.getDialogPane());
        VBox box = new VBox(8); box.setPrefWidth(520);
        Runnable[] draw = {null};
        draw[0] = () -> {
            box.getChildren().clear(); List<String> all = folders();
            if (all.isEmpty()) box.getChildren().add(DeskUi.muted("Ainda não adicionou pastas."));
            for (String f : all) box.getChildren().add(DeskUi.row(DeskUi.icon("folder", 18), DeskUi.text(f), DeskUi.grow(), DeskUi.button("Remover", false, () -> {
                List<String> left = folders(); left.remove(f); folders(left);
                try { d.store.update("DELETE FROM tracks WHERE kind=? AND (folder=? OR folder LIKE ?)", kind, f, f + File.separator + "%"); } catch (SQLException unsaved) { DeskMain.lost(unsaved); }
                draw[0].run();
            })));
            box.getChildren().add(DeskUi.button("Adicionar pasta", true, () -> { dialog.close(); addFolder(); }));
        };
        draw[0].run(); dialog.getDialogPane().setContent(box); dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        dialog.showAndWait(); reopen();
    }
    /** Searches the folders again in the background (at most every 2 minutes unless asked). */
    void rescan(boolean asked) {
        if (scanning || folders().isEmpty()) return;
        long last = Long.parseLong(d.store.get("scan_" + kind, "0"));
        if (!asked && System.currentTimeMillis() - last < 120000) return;
        scanning = true; d.store.put("scan_" + kind, System.currentTimeMillis() + "");
        d.run(asked ? (video() ? "A procurar vídeos…" : "A procurar música…") : null, () -> { try { return scan(d.store, kind, folders()); } finally { scanning = false; } }, r -> {
            if (asked) d.status(r[1] + (video() ? " vídeos" : " músicas") + " nas pastas" + (r[0] > 0 ? " · " + r[0] + " novas" : ""));
            if (asked || r[0] > 0) { DeskArt.forget(); String current = d.current; if (current.equals(kind.equals(AUDIO) ? "music" : "videos")) reopen(); }
        });
    }
}
