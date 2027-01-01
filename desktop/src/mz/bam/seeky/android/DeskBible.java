package mz.bam.seeky.android;

import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.*;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;
import javafx.stage.FileChooser;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.util.*;
import java.util.zip.ZipFile;

/** Bible: import (MyBible, USX, USFM, CSV/TSV, text, EPUB), read by chapter, passages, search, listen. */
final class DeskBible {
    final DeskMain d;
    String book = "Génesis"; int chapter = 1;
    /** 5.60: the passage that opened the Bible (from the Flash, Seeky IA or a passage window): marked and shown first. */
    String targetBook = ""; int targetChapter, targetFrom, targetTo;
    DeskBible(DeskMain d) { this.d = d; book = d.store.get("bible_book", "Génesis"); try { chapter = Integer.parseInt(d.store.get("bible_chapter", "1")); } catch (Exception e) { chapter = 1; } }

    Node view() {
        long bible = d.store.bible();
        VBox page = DeskUi.page();
        HBox top = DeskUi.row(DeskUi.title("Bíblia"), DeskUi.grow());
        ComboBox<String> versions = new ComboBox<>();
        List<Object[]> list = new ArrayList<>();
        try { list = d.store.rows("SELECT id,title FROM bibles ORDER BY created"); } catch (SQLException ignored) {}
        for (Object[] r : list) versions.getItems().add(r[1] + "");
        for (int i = 0; i < list.size(); i++) if (((Number) list.get(i)[0]).longValue() == bible) versions.getSelectionModel().select(i);
        final List<Object[]> all = list;
        versions.setOnAction(e -> { int i = versions.getSelectionModel().getSelectedIndex(); if (i >= 0) { d.store.put("bible", all.get(i)[0] + ""); d.open("bible"); } });
        if (!list.isEmpty()) top.getChildren().add(versions);
        if (!list.isEmpty()) top.getChildren().add(extrasMenu(bible));
        if (!list.isEmpty()) top.getChildren().add(DeskUi.button("Descarregar", false, this::free));
        top.getChildren().add(DeskUi.button("Importar", false, this::importBible));
        if (!list.isEmpty()) top.getChildren().add(DeskUi.iconButton("trash", "Remover esta Bíblia", () -> remove(bible)));
        page.getChildren().add(top);
        if (bible == 0) {
            VBox cards = freeCards(BibleFree.featured(), this::download);
            page.getChildren().addAll(DeskUi.heading("Escolha a sua Bíblia"), DeskUi.text("Bíblias livres em português. Descarregue uma vez e leia sem internet."), cards);
            authorized(more -> cards.getChildren().addAll(freeCards(more, this::download).getChildren()));
            page.getChildren().add(DeskUi.card(DeskUi.heading("Já tem Bíblias no computador?"), DeskUi.text("Importe uma ou várias de uma vez: módulos MyBible (.SQLite3), USX, USFM, CSV/TSV, texto (.txt) ou EPUB. Ficam só neste computador."), DeskUi.button("Importar Bíblias", false, this::importBible)));
            return DeskUi.scroll(page);
        }
        // Passage and search
        TextField query = new TextField(); query.setPromptText("Passagem (João 3:16, Salmo 23) ou palavras a procurar"); HBox.setHgrow(query, Priority.ALWAYS);
        VBox results = new VBox(8);
        Runnable go = () -> find(bible, query.getText(), results);
        query.setOnAction(e -> go.run());
        page.getChildren().addAll(DeskUi.row(query, DeskUi.button("Procurar", true, go)), results);
        // Book and chapter
        ComboBox<String> books = new ComboBox<>(FXCollections.observableArrayList(booksOf(bible)));
        if (!books.getItems().contains(book) && !books.getItems().isEmpty()) book = books.getItems().get(0);
        books.getSelectionModel().select(book);
        Spinner<Integer> chap = new Spinner<>(1, Math.max(1, chaptersOf(bible, book)), Math.min(chapter, Math.max(1, chaptersOf(bible, book)))); chap.setEditable(true); chap.setPrefWidth(90);
        VBox text = new VBox(10);
        Runnable show = () -> { book = books.getValue(); chapter = chap.getValue(); d.store.put("bible_book", book); d.store.put("bible_chapter", chapter + ""); chapterView(bible, text); };
        books.setOnAction(e -> { int max = Math.max(1, chaptersOf(bible, books.getValue())); chap.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(1, max, 1)); show.run(); });
        chap.valueProperty().addListener((o, a, b) -> show.run());
        // 5.67: book and chapter in one capsule (a grid of books, Antigo / Novo Testamento, and of chapters)
        Button bookPick = new Button(books.getValue() + "  ▾"), chapterPick = new Button(chap.getValue() + "  ▾");
        bookPick.getStyleClass().addAll("bible-capsule-book"); chapterPick.getStyleClass().add("bible-capsule-chapter");
        bookPick.setOnAction(e -> bookGrid(books.getItems(), books.getValue(), b -> books.setValue(b)).show(bookPick, javafx.geometry.Side.BOTTOM, 0, 6));
        chapterPick.setOnAction(e -> chapterGrid(Math.max(1, chaptersOf(bible, books.getValue())), chap.getValue(), n -> chap.getValueFactory().setValue(n)).show(chapterPick, javafx.geometry.Side.BOTTOM, 0, 6));
        books.valueProperty().addListener((o, a, b) -> bookPick.setText(b + "  ▾")); chap.valueProperty().addListener((o, a, b) -> chapterPick.setText(b + "  ▾"));
        HBox capsule = new HBox(0, bookPick, chapterPick); capsule.getStyleClass().add("bible-capsule");
        HBox nav = DeskUi.row(capsule, DeskUi.iconButton("back", "Capítulo anterior", () -> { if (chap.getValue() > 1) chap.decrement(); }), DeskReader.nextButton(chap::increment), DeskUi.grow(),
            DeskUi.iconButton("speaker", "Ouvir o capítulo", () -> DeskSpeech.toggle(d, plainChapter(bible))), DeskUi.button("Marcar como lido", false, () -> { d.study.markRead(book, chapter); d.status(book + " " + chapter + " marcado como lido hoje."); }));
        page.getChildren().addAll(nav, text);
        chapterView(bible, text);
        ScrollPane scroll = DeskUi.scroll(page); reveal(scroll);
        if (firstTarget != null) d.status("A passagem está marcada no capítulo.");
        return scroll;
    }
    List<String> booksOf(long bible) { List<String> out = new ArrayList<>(); try { Set<String> have = new HashSet<>(); for (Object[] r : d.store.rows("SELECT DISTINCT book FROM verses WHERE bible=?", bible)) have.add(r[0] + ""); for (String b : BibleReferences.books(true)) if (have.remove(b)) out.add(b); out.addAll(new TreeSet<>(have)); } catch (SQLException ignored) {} return out; }
    int chaptersOf(long bible, String b) { try { return (int) d.store.count("SELECT MAX(chapter) FROM verses WHERE bible=? AND book=?", bible, b); } catch (SQLException e) { return 1; } }
    String plainChapter(long bible) { StringBuilder s = new StringBuilder(book + ", capítulo " + chapter + ". "); try { for (Object[] v : d.store.chapter(bible, book, chapter)) s.append(v[1]).append(' '); } catch (SQLException ignored) {} return s.toString(); }
    /** The chapter with its section titles and, beside it, the comments of the chosen commentary. */
    void chapterView(long bible, VBox box) {
        box.getChildren().clear(); firstTarget = null;
        // 5.67: the book in spaced capitals, the chapter number large in the accent colour
        Label bookName = new Label(spaced(book.toUpperCase(Locale.ROOT))); bookName.getStyleClass().add("chapter-book");
        Label number = new Label(String.valueOf(chapter)); number.getStyleClass().add("chapter-number");
        int last = Math.max(1, chaptersOf(bible, book));
        Label of = new Label("Capítulo " + chapter + " de " + last); of.getStyleClass().add("chapter-of");
        Region bar = new Region(); bar.getStyleClass().add("chapter-progress"); bar.setPrefHeight(3); bar.setMaxWidth(260 * chapter / (double) last); bar.setPrefWidth(260 * chapter / (double) last);
        StackPane track = new StackPane(bar); track.getStyleClass().add("chapter-track"); track.setMaxWidth(260); track.setPrefHeight(3); StackPane.setAlignment(bar, javafx.geometry.Pos.CENTER_LEFT);
        VBox head = new VBox(2, bookName, number, of, track); head.setAlignment(javafx.geometry.Pos.CENTER); head.setPadding(new Insets(6, 0, 10, 0)); box.getChildren().add(head);
        verseSpans.clear(); TextFlow flow = new TextFlow(); flow.getStyleClass().add("scripture"); flow.setLineSpacing(6);
        boolean showTitles = !"0".equals(d.store.get("show_titles", "1")), showComments = !"0".equals(d.store.get("show_comments", "1"));
        long commentary = showComments ? commentary() : 0;
        List<Object[]> comments = commentary > 0 ? commentsOf(commentary, book, chapter) : new ArrayList<>();
        VBox side = new VBox(10); side.getStyleClass().add("comment-panel"); side.setPadding(new Insets(14)); side.setPrefWidth(330); side.setMinWidth(260);
        try {
            List<Object[]> verses = d.store.chapter(bible, book, chapter);
            if (verses.isEmpty()) { box.getChildren().add(DeskUi.muted("Este capítulo não está nesta Bíblia.")); return; }
            Map<Integer, List<String>> heads = new HashMap<>();
            if (showTitles) for (Object[] t : d.store.rows("SELECT verse,text FROM titles WHERE bible=? AND book=? AND chapter=? AND ord>=0 ORDER BY verse,ord", bible, book, chapter)) heads.computeIfAbsent(((Number) t[0]).intValue(), k -> new ArrayList<>()).add(t[1] + "");
            Map<Integer, int[]> red = new HashMap<>();
            if (!"0".equals(d.store.get("show_jesus", "1"))) for (Object[] t : d.store.rows("SELECT verse,text FROM titles WHERE bible=? AND book=? AND chapter=? AND ord=-1", bible, book, chapter)) {
                String v = t[1] + ""; if (!v.startsWith("J:")) continue; String[] parts = v.substring(2).split("[,-]"); int[] n = new int[parts.length - parts.length % 2];
                try { for (int i = 0; i < n.length; i++) n[i] = Integer.parseInt(parts[i]); red.put(((Number) t[0]).intValue(), n); } catch (NumberFormatException ignored) {}
            }
            String jesus = JESUS[Math.max(0, Math.min(JESUS.length - 1, parse(d.store.get("jesus_color", "0"))))];
            boolean first = true;
            for (Object[] v : verses) {
                final int num = ((Number) v[0]).intValue(); final String body = v[1] + "";
                for (String title : heads.getOrDefault(num, Collections.emptyList())) {
                    Text t = new Text((first ? "" : "\n\n") + title + "\n"); t.getStyleClass().add("verse-heading"); flow.getChildren().add(t); first = true;
                }
                Text n = new Text((first ? "" : " ") + num + " "); n.getStyleClass().add("verse-number");
                Text t = new Text(body); t.getStyleClass().add("verse-text");
                int[] words = red.get(num); List<Text> pieces = new ArrayList<>();
                if (words != null) { // 5.67: the words of Jesus in their own colour
                    int at = 0;
                    for (int k = 0; k + 1 < words.length; k += 2) { int a = Math.max(at, Math.min(words[k], body.length())), z = Math.min(words[k + 1], body.length()); if (z <= a) continue;
                        if (a > at) { Text p = new Text(body.substring(at, a)); p.getStyleClass().add("verse-text"); pieces.add(p); }
                        Text j = new Text(body.substring(a, z)); j.getStyleClass().addAll("verse-text", "verse-jesus"); j.setStyle("-fx-fill: " + jesus + ";"); pieces.add(j); at = z; }
                    if (at < body.length()) { Text p = new Text(body.substring(at)); p.getStyleClass().add("verse-text"); pieces.add(p); }
                }
                int from = 0; for (Node before : flow.getChildren()) from += ((Text) before).getText().length();
                verseSpans.put(num, new int[]{from + n.getText().length(), from + n.getText().length() + body.length()});
                boolean target = book.equals(targetBook) && chapter == targetChapter && targetFrom > 0 && num >= targetFrom && num <= Math.max(targetFrom, targetTo);
                if (target) { t.getStyleClass().add("verse-target"); n.getStyleClass().add("verse-target-number"); if (firstTarget == null) firstTarget = n; }
                t.setOnMouseClicked(e -> verseMenu(num, body).show(t, e.getScreenX(), e.getScreenY()));
                if (pieces.isEmpty()) flow.getChildren().addAll(n, t);
                else { flow.getChildren().add(n); for (Text p : pieces) { if (target) p.getStyleClass().add("verse-target"); p.setOnMouseClicked(e -> verseMenu(num, body).show(p, e.getScreenX(), e.getScreenY())); flow.getChildren().add(p); } }
                List<Object[]> mine = new ArrayList<>(); for (Object[] cm : comments) if (covers(cm, chapter, num)) mine.add(cm);
                if (!mine.isEmpty()) {
                    Text mark = new Text(" ✎"); mark.getStyleClass().add("verse-comment"); Tooltip.install(mark, new Tooltip("Comentário"));
                    mark.setOnMouseClicked(e -> showComments(side, num, mine));
                    flow.getChildren().add(mark);
                }
                first = false;
            }
        } catch (SQLException e) { box.getChildren().add(DeskUi.muted(e.getMessage())); return; }
        // 5.106: coloured verses, the same as on the phone; painted behind the words
        Pane tint = new Pane(); tint.setMouseTransparent(true); StackPane page = new StackPane(tint, flow); page.setAlignment(javafx.geometry.Pos.TOP_LEFT);
        paintVerses = () -> paintVerses(tint, flow); flow.layoutBoundsProperty().addListener((o, a, b) -> javafx.application.Platform.runLater(paintVerses)); javafx.application.Platform.runLater(paintVerses);
        VBox card = DeskUi.card(page); HBox.setHgrow(card, Priority.ALWAYS);
        if (comments.isEmpty()) { box.getChildren().add(card); return; }
        String name = ""; try { List<Object[]> r = d.store.rows("SELECT title FROM commentaries WHERE id=?", commentary); if (!r.isEmpty()) name = r.get(0)[0] + ""; } catch (SQLException ignored) {}
        side.getChildren().setAll(DeskUi.heading("Comentário"), DeskUi.muted(name), DeskUi.text(comments.size() + (comments.size() == 1 ? " nota neste capítulo. Toque em ✎ junto a um versículo." : " notas neste capítulo. Toque em ✎ junto a um versículo.")));
        Object[] firstComment = comments.get(0); showComments(side, ((Number) firstComment[0]).intValue(), Collections.singletonList(firstComment));
        HBox both = new HBox(14, card, side); box.getChildren().add(both);
    }
    Text firstTarget;
    final Map<Integer, int[]> verseSpans = new HashMap<>(); Runnable paintVerses = () -> {};
    void paintVerses(Pane tint, TextFlow flow) {
        tint.getChildren().clear(); boolean light = DeskThemes.current == null || DeskThemes.current.light;
        try {
            for (Object[] r : d.store.rows("SELECT ref,color FROM verse_marks WHERE ref LIKE ?", book + ":" + chapter + ":%")) {
                String ref = r[0] + ""; if (!ref.startsWith(book + ":" + chapter + ":")) continue; int[] at = verseSpans.get(parse(ref.substring(ref.lastIndexOf(':') + 1))); if (at == null) continue;
                javafx.scene.shape.Path p = new javafx.scene.shape.Path(flow.rangeShape(at[0], at[1])); p.setStroke(null); p.setFill(DeskSettings.color(((Number) r[1]).intValue())); p.setOpacity(light ? 0.75 : 0.38); p.setManaged(false); p.getStyleClass().add("verse-mark"); tint.getChildren().add(p);
            }
        } catch (SQLException ignored) {}
    }
    void colourVerse(int verse, int color) {
        String ref = book + ":" + chapter + ":" + verse;
        try { if (color < 0) d.store.update("DELETE FROM verse_marks WHERE ref=?", ref); else d.store.update("INSERT OR REPLACE INTO verse_marks(ref,color,created) VALUES(?,?,?)", ref, color, System.currentTimeMillis()); } catch (SQLException e) { d.status(e.getMessage()); }
        paintVerses.run();
    }
    static final String[] JESUS = {"#d32f2f", "#9b1b30", "#1565c0", "#00796b", "#7b1fa2"};
    static final String[] JESUS_NAMES = {"Vermelho clássico", "Vinho", "Azul", "Verde-azulado", "Roxo"};
    static int parse(String n) { try { return Integer.parseInt(n.trim()); } catch (Exception e) { return 0; } }
    static String spaced(String s) { StringBuilder b = new StringBuilder(); for (int i = 0; i < s.length(); i++) { if (i > 0 && s.charAt(i) != ' ' && s.charAt(i - 1) != ' ') b.append('\u2009'); b.append(s.charAt(i)); } return b.toString(); }
    /** A popup is its own window: it takes the theme of the Seeky window (colours and the -seeky-… values). */
    void themed(Region r) { r.getStyleClass().addAll("root-pane", DeskThemes.current != null && DeskThemes.current.light ? "light" : "dark"); if (DeskThemes.current != null) r.setStyle(DeskThemes.current.css()); }
    /** 5.67: the books as tiles, Antigo / Novo Testamento. */
    ContextMenu bookGrid(List<String> books, String current, java.util.function.Consumer<String> chosen) {
        ContextMenu menu = new ContextMenu(); VBox all = new VBox(8); all.setPadding(new Insets(10)); themed(all); all.getStyleClass().add("bible-grid");
        List<String> canon = BibleReferences.books(true); int nt = canon.indexOf("Mateus");
        for (int part = 0; part < 2; part++) {
            javafx.scene.layout.FlowPane tiles = new javafx.scene.layout.FlowPane(6, 6); tiles.setPrefWrapLength(560);
            for (String b : books) { int at = canon.indexOf(b); if ((at >= 0 && nt >= 0 && at >= nt ? 1 : 0) != part) continue;
                Button t = new Button(b); t.getStyleClass().add(b.equals(current) ? "bible-tile-on" : "bible-tile"); t.setPrefWidth(132); t.setOnAction(e -> { menu.hide(); chosen.accept(b); }); tiles.getChildren().add(t); }
            if (tiles.getChildren().isEmpty()) continue;
            Label h = new Label(part == 0 ? "ANTIGO TESTAMENTO" : "NOVO TESTAMENTO"); h.getStyleClass().add("bible-grid-head");
            all.getChildren().addAll(h, tiles);
        }
        ScrollPane sp = new ScrollPane(all); sp.setFitToWidth(true); sp.setPrefViewportWidth(580); sp.setPrefViewportHeight(Math.min(520, 60 + books.size() / 4 * 42 + 90)); sp.getStyleClass().add("bible-grid-scroll");
        CustomMenuItem item = new CustomMenuItem(sp, false); menu.getItems().add(item); return menu;
    }
    ContextMenu chapterGrid(int last, int current, java.util.function.IntConsumer chosen) {
        ContextMenu menu = new ContextMenu(); javafx.scene.layout.FlowPane tiles = new javafx.scene.layout.FlowPane(6, 6); tiles.setPrefWrapLength(360); tiles.setPadding(new Insets(10)); themed(tiles); tiles.getStyleClass().add("bible-grid");
        for (int n = 1; n <= last; n++) { final int c = n; Button t = new Button(String.valueOf(n)); t.getStyleClass().add(n == current ? "bible-tile-on" : "bible-tile"); t.setPrefWidth(52); t.setOnAction(e -> { menu.hide(); chosen.accept(c); }); tiles.getChildren().add(t); }
        ScrollPane sp = new ScrollPane(tiles); sp.setFitToWidth(true); sp.setPrefViewportWidth(380); sp.setPrefViewportHeight(Math.min(420, 30 + (last / 6 + 1) * 44)); sp.getStyleClass().add("bible-grid-scroll");
        menu.getItems().add(new CustomMenuItem(sp, false)); return menu;
    }
    /** Scrolls the page so the marked verse is in view (after the page is laid out). */
    void reveal(ScrollPane scroll) {
        javafx.application.Platform.runLater(() -> javafx.application.Platform.runLater(() -> {
            Text t = firstTarget; if (t == null || scroll.getContent() == null) return;
            javafx.geometry.Bounds b = scroll.getContent().sceneToLocal(t.localToScene(t.getBoundsInLocal()));
            double content = scroll.getContent().getBoundsInLocal().getHeight(), view = scroll.getViewportBounds().getHeight();
            if (content > view) scroll.setVvalue(Math.max(0, Math.min(1, (b.getMinY() - view / 3) / (content - view))));
        }));
    }
    void showComments(VBox side, int verse, List<Object[]> list) {
        String name = side.getChildren().size() > 1 && side.getChildren().get(1) instanceof Label ? ((Label) side.getChildren().get(1)).getText() : "";
        side.getChildren().setAll(DeskUi.heading("Comentário"), DeskUi.muted(name));
        for (Object[] cm : list) {
            int c1 = ((Number) cm[3]).intValue(), c2 = ((Number) cm[4]).intValue(), v1 = ((Number) cm[0]).intValue(), v2 = ((Number) cm[1]).intValue();
            String where = v1 == 0 ? book + " " + c1 + (c2 > c1 ? "–" + c2 : "") : book + " " + c1 + ":" + v1 + (c2 > c1 ? "–" + c2 + ":" + v2 : v2 > v1 ? "–" + v2 : "");
            Label text = DeskUi.text(cm[2] + ""); text.setWrapText(true);
            side.getChildren().addAll(DeskUi.heading(where), text, DeskUi.row(DeskUi.button("Copiar", false, () -> copy(where + "\n" + cm[2])), DeskUi.button("Nota", false, () -> d.notes.newWith("Comentário · " + where, "> " + where + "\n\n" + cm[2] + "\n\n"))));
        }
    }
    ContextMenu verseMenu(int verse, String text) {
        String ref = book + " " + chapter + ":" + verse;
        MenuItem copy = new MenuItem("Copiar " + ref); copy.setOnAction(e -> copy(ref + " — " + text));
        MenuItem card = new MenuItem("Guardar para decorar"); card.setOnAction(e -> { d.study.addCard(ref, text); d.status(ref + " guardado para decorar."); });
        MenuItem note = new MenuItem("Criar nota com este versículo"); note.setOnAction(e -> d.notes.newWith(ref, "> " + ref + "\n> " + text + "\n\n"));
        MenuItem listen = new MenuItem("Ouvir"); listen.setOnAction(e -> DeskSpeech.say(d, ref + ". " + text));
        MenuItem study = new MenuItem("Estudar este versículo"); study.setOnAction(e -> { try { DeskDictionary.dialog(ref, DeskDictionary.study(d.store, book, chapter, verse, text)).show(); } catch (SQLException x) { d.status(x.getMessage()); } });
        ContextMenu menu = new ContextMenu();
        HBox dots = DeskMarks.dots(c -> { menu.hide(); colourVerse(verse, c); }); Button none = DeskUi.button("Sem cor", false, () -> { menu.hide(); colourVerse(verse, -1); }); dots.getChildren().add(none);
        CustomMenuItem colours = new CustomMenuItem(dots, false);
        menu.getItems().addAll(colours, new SeparatorMenuItem(), study, new SeparatorMenuItem(), copy, card, note, listen); return menu;
    }
    static void copy(String s) { ClipboardContent c = new ClipboardContent(); c.putString(s); Clipboard.getSystemClipboard().setContent(c); }

    /** A passage ("João 3:16") or a word search in the chosen Bible. */
    void find(long bible, String q, VBox out) {
        out.getChildren().clear(); if (q == null || q.trim().isEmpty()) return;
        BibleReferences.Reference ref = BibleReferences.lookup(q.trim());
        if (ref != null) {
            try {
                String text = d.store.passage(bible, ref);
                Button open = DeskUi.button("Abrir o capítulo", false, () -> { book = ref.book; chapter = ref.chapter; d.store.put("bible_book", book); d.store.put("bible_chapter", chapter + ""); d.open("bible"); });
                out.getChildren().add(DeskUi.card(DeskUi.heading(ref.title), text.isEmpty() ? DeskUi.muted("Esta passagem não está nesta Bíblia.") : DeskUi.text(text),
                    DeskUi.row(open, DeskUi.button("Copiar", false, () -> copy(ref.title + " — " + text.replaceAll("\\[\\d+\\] ", ""))), DeskUi.button("Ouvir", false, () -> DeskSpeech.say(d, ref.title + ". " + text.replaceAll("\\[\\d+\\] ", ""))), DeskUi.button("Nota", false, () -> d.notes.newWith(ref.title, "> " + ref.title + "\n> " + text.replaceAll("\\[\\d+\\] ", "") + "\n\n")))));
            } catch (SQLException e) { out.getChildren().add(DeskUi.muted(e.getMessage())); }
            return;
        }
        String needle = q.trim();
        // 5.97: uma palavra que está nos dicionários mostra logo a definição
        try { List<BibleWords.Entry> defined = DeskDictionary.find(d.store, needle, false); if (!defined.isEmpty()) { VBox top = new VBox(8, DeskUi.heading("No dicionário")); for (BibleWords.Entry e : defined.subList(0, Math.min(4, defined.size()))) top.getChildren().add(DeskDictionary.card(e)); out.getChildren().add(top); } } catch (SQLException ignored) {}
        // 5.60: a remembered phrase (other translations, any order) finds its verse first.
        if (BibleFinder.looksLikeWords(needle)) d.run(null, () -> DeskFindPassage.local(d, needle, 3), hits -> {
            if (hits.isEmpty()) return; VBox top = new VBox(8, DeskUi.heading(BibleFinder.confident(hits) ? "Passagem encontrada" : "Passagens parecidas"));
            for (BibleFinder.Hit h : hits) { BibleReferences.Reference r = h.reference(); if (r != null) top.getChildren().add(DeskFindPassage.card(d, r, Math.round(h.score * 100) + "% das palavras")); }
            out.getChildren().add(0, top);
        });
        d.run("A procurar…", () -> d.store.rows("SELECT book,chapter,verse,text FROM verses WHERE bible=? AND text LIKE ? LIMIT 200", bible, "%" + needle.replace("%", "") + "%"), rows -> {
            out.getChildren().add(DeskUi.muted(rows.size() + (rows.size() == 200 ? "+ " : " ") + "versículos com \"" + needle + "\""));
            for (Object[] r : rows) { Label l = DeskUi.text(r[0] + " " + r[1] + ":" + r[2] + " — " + r[3]); l.getStyleClass().add("result"); l.setOnMouseClicked(e -> { book = r[0] + ""; chapter = ((Number) r[1]).intValue(); d.store.put("bible_book", book); d.store.put("bible_chapter", chapter + ""); d.open("bible"); }); out.getChildren().add(l); }
        });
    }

    void remove(long bible) {
        if (!DeskUi.confirm("Remover esta Bíblia?", "Os versículos desta tradução são apagados do Seeky (o ficheiro original fica onde estava).")) return;
        d.run("A remover…", () -> { d.store.update("DELETE FROM verses WHERE bible=?", bible); d.store.update("DELETE FROM titles WHERE bible=?", bible); d.store.update("DELETE FROM bibles WHERE id=?", bible); d.store.put("bible", "0"); return null; }, v -> d.open("bible"));
    }

    /** Uma ou várias Bíblias de uma vez. Com uma só pergunta-se o nome; com várias o nome vem do ficheiro. */
    void importBible() {
        FileChooser fc = new FileChooser(); fc.setTitle("Importar Bíblias, comentários e dicionários (Ctrl ou Shift escolhe vários)");
        fc.getExtensionFilters().addAll(new FileChooser.ExtensionFilter("Bíblias", "*.SQLite3", "*.sqlite3", "*.sqlite", "*.db", "*.usx", "*.xml", "*.usfm", "*.sfm", "*.txt", "*.csv", "*.tsv", "*.epub", "*.zip"), new FileChooser.ExtensionFilter("Todos os ficheiros", "*.*"));
        List<File> files = fc.showOpenMultipleDialog(d.stage); if (files == null || files.isEmpty()) return;
        if (files.size() > 1 || !BibleWords.kind(files.get(0).getName()).isEmpty()) {
            List<File> chosen = new ArrayList<>(files);
            d.run("A importar " + chosen.size() + (chosen.size() == 1 ? " ficheiro…" : " ficheiros…"), () -> importAll(d.store, chosen, n -> d.status("A importar " + n + "…")), report -> { d.open("bible"); DeskUi.info("Importação terminada", report); });
            return;
        }
        File f = files.get(0);
        String title = DeskUi.ask("Nome da tradução", "Como quer chamar esta Bíblia?", f.getName().replaceFirst("\\.[^.]+$", "")); if (title == null) return;
        importOne(f, title, false);
    }
    private void importOne(File f, String title, boolean temporary) {
        d.run("A importar " + title + "…", () -> { try { return importFile(d.store, f, title, () -> false); } finally { if (temporary) f.delete(); } }, n -> { d.status(n + " versículos importados."); d.open("bible"); long b = d.store.bible(), heads = 0, jesus = 0; try { heads = d.store.count("SELECT COUNT(*) FROM titles WHERE bible=? AND ord>=0", b); jesus = d.store.count("SELECT COUNT(*) FROM titles WHERE bible=? AND ord<0", b); } catch (SQLException ignored) {}
            DeskUi.info("Bíblia importada", title + ": " + n + " versículos · " + heads + " títulos · " + (jesus > 0 ? jesus + " versículos com palavras de Jesus" : "esta tradução não marca as palavras de Jesus") + "."); });
    }
    /** Cada ficheiro é importado por inteiro ou não entra; um que falhe não pára os outros. Devolve o resumo. */
    static String importAll(DeskStore store, List<File> files, java.util.function.Consumer<String> progress) { return importAll(store, files, false, progress); }
    /** Os comentários e dicionários reconhecem-se pelo nome; com modules, todos os ficheiros são tratados como tal, pelo conteúdo. */
    static String importAll(DeskStore store, List<File> files, boolean modules, java.util.function.Consumer<String> progress) {
        int done = 0, skipped = 0, comments = 0, dictionaries = 0; String inUse = store.get("commentary", "0"); boolean keep = false;
        try { keep = store.count("SELECT COUNT(*) FROM commentaries WHERE id=?", parse(inUse)) > 0; } catch (SQLException ignored) {} StringBuilder failed = new StringBuilder();
        for (File f : files) {
            if (modules || !BibleWords.kind(f.getName()).isEmpty()) {
                progress.accept(BibleWords.title(f.getName()));
                try {
                    if (DeskDictionary.kind(f).equals(BibleWords.DICTIONARY)) { DeskDictionary.load(store, f, () -> false); dictionaries++; }
                    else { long id = commentsInto(store, f, () -> false)[0]; comments++; if (!keep) { inUse = id + ""; keep = true; } }
                } catch (Exception e) { failed.append("\n• ").append(f.getName()).append(": ").append(e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()); }
                continue;
            }
            String title = BibleFree.title(f.getName());
            if (title.isEmpty()) { skipped++; continue; }
            progress.accept(title);
            try { importFile(store, f, title, () -> false); done++; }
            catch (Exception e) { failed.append("\n• ").append(f.getName()).append(": ").append(e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()); }
        }
        if (comments > 0) try { if (store.count("SELECT COUNT(*) FROM commentaries WHERE id=?", parse(inUse)) > 0) store.put("commentary", inUse); } catch (SQLException ignored) {}
        List<String> lines = new ArrayList<>();
        if (done > 0 || comments + dictionaries == 0) lines.add(done + (done == 1 ? " Bíblia importada." : " Bíblias importadas."));
        if (comments > 0) lines.add(comments + (comments == 1 ? " comentário importado." : " comentários importados."));
        if (dictionaries > 0) lines.add(dictionaries + (dictionaries == 1 ? " dicionário importado." : " dicionários importados."));
        return String.join("\n", lines) + (skipped == 0 ? "" : "\n" + skipped + " ficheiro(s) não reconhecido(s) ignorado(s) (planos, títulos ou índices).") + (failed.length() == 0 ? "" : "\n\nNão foi possível importar:" + failed);
    }

    // ---- 5.96: Bíblias livres em português, num clique ----

    /** Janela com as Bíblias em destaque; as autorizadas pelas editoras juntam-se quando a lista chega. */
    void free() {
        Dialog<ButtonType> dlg = new Dialog<>(); dlg.setTitle("Seeky"); dlg.setHeaderText("Escolha a sua Bíblia"); DeskUi.style(dlg.getDialogPane());
        VBox list = freeCards(BibleFree.featured(), v -> { dlg.setResult(ButtonType.CLOSE); dlg.close(); download(v); }); list.setPrefWidth(480);
        dlg.getDialogPane().setContent(list); dlg.getDialogPane().getButtonTypes().add(new ButtonType("Fechar", ButtonBar.ButtonData.CANCEL_CLOSE));
        authorized(more -> { list.getChildren().addAll(freeCards(more, v -> { dlg.setResult(ButtonType.CLOSE); dlg.close(); download(v); }).getChildren()); dlg.getDialogPane().getScene().getWindow().sizeToScene(); });
        dlg.show();
    }
    private VBox freeCards(List<BibleFree.Item> items, java.util.function.Consumer<BibleFree.Item> pick) {
        VBox box = new VBox(10);
        for (BibleFree.Item v : items) {
            VBox words = new VBox(3, DeskUi.heading(v.title)); if (!v.detail.isEmpty()) words.getChildren().add(DeskUi.text(v.detail)); words.getChildren().add(DeskUi.muted(v.license)); HBox.setHgrow(words, Priority.ALWAYS);
            Button get = DeskUi.button("Descarregar", true, () -> pick.accept(v)); get.setMinWidth(Region.USE_PREF_SIZE); get.setAccessibleText("Descarregar " + v.title);
            box.getChildren().add(DeskUi.card(DeskUi.row(words, get)));
        }
        return box;
    }
    private void authorized(java.util.function.Consumer<List<BibleFree.Item>> done) {
        Thread t = new Thread(() -> {
            try { List<BibleFree.Item> more = BibleFree.authorized(new String(DeskUpdates.get(BibleFree.AUTHORIZED, 262144), StandardCharsets.UTF_8)); if (!more.isEmpty()) javafx.application.Platform.runLater(() -> done.accept(more)); }
            catch (Exception ignored) {} // sem internet ficam as Bíblias livres
        }, "seeky-biblias"); t.setDaemon(true); t.start();
    }
    void download(BibleFree.Item v) {
        d.run("A descarregar " + v.title + "…", () -> fetch(v), f -> importOne(f, v.title, true));
    }
    /** Descarrega e prepara o ficheiro de importação (USFM limpo ou o módulo MyBible autorizado). */
    static File fetch(BibleFree.Item v) throws Exception {
        if (!v.url.startsWith(BibleFree.EBIBLE) && !v.url.startsWith(BibleFree.FILES)) throw new IOException("Endereço não permitido.");
        File raw = File.createTempFile("seeky-biblia", ".zip"), out = File.createTempFile("seeky-biblia", v.module() ? ".SQLite3" : ".usfm");
        boolean ok = false;
        try {
            java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(v.url).openConnection();
            c.setInstanceFollowRedirects(false); c.setConnectTimeout(15000); c.setReadTimeout(60000); c.setRequestProperty("User-Agent", "Seeky-Desktop");
            try {
                int code = c.getResponseCode(); if (code != 200) throw new IOException("A Bíblia não está disponível agora (" + code + "). Tente mais tarde.");
                try (InputStream in = c.getInputStream(); OutputStream o = new FileOutputStream(raw)) { byte[] b = new byte[65536]; long total = 0; for (int n; (n = in.read(b)) != -1; ) { total += n; if (total > BibleFree.MAX_ZIP) throw new IOException("Ficheiro demasiado grande."); o.write(b, 0, n); } }
            } finally { c.disconnect(); }
            prepare(v, raw, out); ok = true; return out;
        } catch (java.net.UnknownHostException e) { throw new IOException("Sem ligação à Internet."); }
        finally { raw.delete(); if (!ok) out.delete(); }
    }
    static void prepare(BibleFree.Item v, File raw, File out) throws IOException {
        if (!v.sha256.isEmpty() && !v.sha256.equals(BibleFree.sha256(raw))) throw new IOException("A descarga chegou incompleta ou alterada. Tente novamente.");
        if (v.module()) { java.nio.file.Files.copy(raw.toPath(), out.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING); return; }
        int books; try (InputStream in = new BufferedInputStream(new FileInputStream(raw)); Writer w = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(out), StandardCharsets.UTF_8))) { books = BibleFree.combine(in, w); }
        if (books == 0) throw new IOException("Esta versão não tem livros bíblicos reconhecidos.");
    }
    /** Imports a Bible file into the store; returns the number of verses. Nothing is kept when it fails. */
    static int importFile(DeskStore store, File f, String title, java.util.function.BooleanSupplier stop) throws Exception {
        String name = f.getName().toLowerCase(Locale.ROOT);
        Connection db = store.db; db.setAutoCommit(false);
        try {
            long id = store.update("INSERT INTO bibles(title,source,created) VALUES(?,?,?)", title, f.getPath(), System.currentTimeMillis());
            PreparedStatement insert = db.prepareStatement("INSERT OR REPLACE INTO verses(bible,book,chapter,verse,text) VALUES(?,?,?,?,?)");
            int[] stored = {0};
            BibleText.Sink sink = (b, c, v, t) -> { insert.setLong(1, id); insert.setString(2, b); insert.setInt(3, c); insert.setInt(4, v); insert.setString(5, t); insert.addBatch(); if (++stored[0] % 2000 == 0) insert.executeBatch(); };
            boolean mybible = head(f).startsWith("SQLite format 3");
            // 5.67: words of Jesus (MyBible <J>, USX wj, USFM \\wj) kept beside the titles, order -1, "J:a-b,…"
            PreparedStatement red = db.prepareStatement("INSERT OR REPLACE INTO titles(bible,book,chapter,verse,ord,text) VALUES(?,?,?,?,-1,?)");
            BibleText.RED.set((b, c, v, r) -> { red.setLong(1, id); red.setString(2, b); red.setInt(3, c); red.setInt(4, v); red.setString(5, "J:" + r); red.addBatch(); });
            // 5.68: section titles of USX (para s1…) and USFM (\\s1…)
            PreparedStatement heads = db.prepareStatement("INSERT OR REPLACE INTO titles(bible,book,chapter,verse,ord,text) VALUES(?,?,?,?,?,?)");
            BibleText.TITLE.set((b, c, v, o, t) -> { heads.setLong(1, id); heads.setString(2, b); heads.setInt(3, c); heads.setInt(4, v); heads.setInt(5, o); heads.setString(6, t); heads.addBatch(); });
            if (mybible) DeskMyBible.read(f, sink, stop);
            else if (name.endsWith(".usx") || name.endsWith(".xml")) { try (InputStream in = new FileInputStream(f)) { BibleUsx.read(in, sink, stop, () -> {}); } }
            else if (name.endsWith(".epub")) { try (BookArchive book = new BookArchive(f, true)) { BiblePlainText parser = new BiblePlainText(sink); for (int part = 0; part < book.chapters.size(); part++) BibleEpubText.read(book, part, parser, stop, () -> {}); parser.flush(); } }
            else if (name.endsWith(".zip")) { try (ZipFile zip = new ZipFile(f)) { for (java.util.Enumeration<? extends java.util.zip.ZipEntry> e = zip.entries(); e.hasMoreElements(); ) { java.util.zip.ZipEntry z = e.nextElement(); String base = z.getName().substring(z.getName().lastIndexOf('/') + 1); boolean junk = base.startsWith(".") || z.getName().contains("__MACOSX/"); /* 5.66: the "._GEN.usx" copies of macOS are not USX */ if (!junk && z.getName().toLowerCase(Locale.ROOT).endsWith(".usx")) { boolean usx; try (InputStream probe = zip.getInputStream(z)) { usx = BibleUsx.isUsx(probe); } if (usx) try (InputStream in = zip.getInputStream(z)) { BibleUsx.read(in, sink, stop, () -> {}); } } } } }
            else BibleEncoding.parse(() -> new FileInputStream(f), sink, () -> { insert.clearBatch(); stored[0] = 0; try (PreparedStatement del = db.prepareStatement("DELETE FROM verses WHERE bible=?")) { del.setLong(1, id); del.executeUpdate(); } }, stop);
            insert.executeBatch(); insert.close(); red.executeBatch(); red.close(); heads.executeBatch(); heads.close(); BibleText.RED.remove(); BibleText.TITLE.remove();
            long n = store.count("SELECT COUNT(*) FROM verses WHERE bible=?", id);
            if (n == 0) throw new IOException("Nenhum versículo reconhecido neste ficheiro.");
            if (mybible) {
                titlesInto(store, id, f, stop); // os títulos que vêm dentro do módulo
                File sub = DeskMyBible.companion(f, "subheadings"); if (sub != null) titlesInto(store, id, sub, stop);
            }
            db.commit(); store.put("bible", id + "");
            if (mybible) { File com = DeskMyBible.companion(f, "commentaries"); if (com != null) try { commentsInto(store, com, stop); } catch (Exception ignored) {} }
            return (int) n;
        } catch (Exception e) { db.rollback(); throw e; }
        finally { db.setAutoCommit(true); BibleText.RED.remove(); BibleText.TITLE.remove(); }
    }
    /** Section titles of a MyBible module (or a .subheadings module) into a Bible; returns how many. */
    static int titlesInto(DeskStore store, long bible, File f, java.util.function.BooleanSupplier stop) throws Exception {
        try (PreparedStatement p = store.db.prepareStatement("INSERT OR REPLACE INTO titles(bible,book,chapter,verse,ord,text) VALUES(?,?,?,?,?,?)")) {
            int[] n = {0};
            DeskMyBible.titles(f, (b, c, v, o, t) -> { p.setLong(1, bible); p.setString(2, b); p.setInt(3, c); p.setInt(4, v); p.setInt(5, o); p.setString(6, t); p.addBatch(); if (++n[0] % 2000 == 0) p.executeBatch(); }, stop);
            p.executeBatch(); return n[0];
        }
    }
    /** A MyBible commentary module; returns {commentary id, comments}. */
    static long[] commentsInto(DeskStore store, File f, java.util.function.BooleanSupplier stop) throws Exception {
        boolean auto = store.db.getAutoCommit(); store.db.setAutoCommit(false);
        try {
            long id = store.update("INSERT INTO commentaries(title,source,created) VALUES(?,?,?)", DeskMyBible.description(f), f.getPath(), System.currentTimeMillis());
            int[] n = {0};
            try (PreparedStatement p = store.db.prepareStatement("INSERT INTO comments(commentary,book,chapter,verse,chapter_to,verse_to,text) VALUES(?,?,?,?,?,?,?)")) {
                DeskMyBible.comments(f, (b, c, v, c2, v2, t) -> { p.setLong(1, id); p.setString(2, b); p.setInt(3, c); p.setInt(4, v); p.setInt(5, c2); p.setInt(6, v2); p.setString(7, t); p.addBatch(); if (++n[0] % 2000 == 0) p.executeBatch(); }, stop);
                p.executeBatch();
            }
            // 5.97: o mesmo comentário outra vez substitui a cópia anterior
            for (Object[] old : store.rows("SELECT id FROM commentaries WHERE title=(SELECT title FROM commentaries WHERE id=?) AND id<>? AND (SELECT COUNT(*) FROM comments WHERE commentary=commentaries.id)=?", id, id, n[0])) { store.update("DELETE FROM comments WHERE commentary=?", old[0]); store.update("DELETE FROM commentaries WHERE id=?", old[0]); }
            store.db.commit(); store.put("commentary", id + "");
            return new long[]{id, n[0]};
        } catch (Exception e) { store.db.rollback(); throw e; }
        finally { store.db.setAutoCommit(auto); }
    }
    void loadTitles(long bible) {
        FileChooser fc = new FileChooser(); fc.setTitle("Carregar títulos (MyBible)");
        fc.getExtensionFilters().addAll(new FileChooser.ExtensionFilter("Módulos MyBible", "*.SQLite3", "*.sqlite3", "*.sqlite"), new FileChooser.ExtensionFilter("Todos os ficheiros", "*.*"));
        File f = fc.showOpenDialog(d.stage); if (f == null) return;
        d.run("A carregar títulos…", () -> {
            if (!head(f).startsWith("SQLite format 3")) throw new IOException("Escolha um módulo MyBible (.SQLite3): a Bíblia com títulos ou o ficheiro .subheadings.");
            int n; Connection db = d.store.db; db.setAutoCommit(false);
            try { d.store.update("DELETE FROM titles WHERE bible=? AND ord>=0", bible); /* 5.69: the words of Jesus stay */ n = titlesInto(d.store, bible, f, () -> false); if (n == 0) throw new IOException("Este módulo não tem títulos (tabelas stories ou subheadings)."); db.commit(); }
            catch (Exception e) { db.rollback(); throw e; } finally { db.setAutoCommit(true); }
            return n;
        }, n -> { d.store.put("show_titles", "1"); d.open("bible"); DeskUi.info("Títulos carregados", n + " títulos de secção nesta Bíblia."); });
    }
    /** 5.97: vários comentários e dicionários de uma vez, reconhecidos pelo conteúdo. */
    void loadComments() {
        FileChooser fc = new FileChooser(); fc.setTitle("Importar comentários e dicionários (Ctrl ou Shift escolhe vários)");
        fc.getExtensionFilters().addAll(new FileChooser.ExtensionFilter("Módulos MyBible", "*.SQLite3", "*.sqlite3", "*.sqlite"), new FileChooser.ExtensionFilter("Todos os ficheiros", "*.*"));
        List<File> files = fc.showOpenMultipleDialog(d.stage); if (files == null || files.isEmpty()) return;
        List<File> chosen = new ArrayList<>(files);
        d.run("A importar…", () -> importAll(d.store, chosen, true, n -> d.status("A importar " + n + "…")), report -> { d.store.put("show_comments", "1"); d.open("bible"); DeskUi.info("Importação terminada", report + "\n\nToque num versículo e escolha Estudar este versículo."); });
    }
    long commentary() { try { long c = Long.parseLong(d.store.get("commentary", "0")); if (c > 0 && d.store.count("SELECT COUNT(*) FROM commentaries WHERE id=?", c) > 0) return c; List<Object[]> r = d.store.rows("SELECT id FROM commentaries ORDER BY created DESC LIMIT 1"); return r.isEmpty() ? 0 : ((Number) r.get(0)[0]).longValue(); } catch (Exception e) { return 0; } }
    /** Comments of the chosen commentary that touch this chapter: {verse, verse_to (or 999), text, chapter, chapter_to}. */
    List<Object[]> commentsOf(long commentary, String b, int c) {
        try { return d.store.rows("SELECT verse,verse_to,text,chapter,chapter_to FROM comments WHERE commentary=? AND book=? AND chapter<=? AND chapter_to>=? ORDER BY chapter,verse", commentary, b, c, c); } catch (SQLException e) { return new ArrayList<>(); }
    }
    /** A comment is shown at its first verse (verse 1 when it starts in an earlier chapter or covers the whole chapter). */
    static boolean covers(Object[] cm, int chapter, int verse) {
        int c1 = ((Number) cm[3]).intValue(), v1 = ((Number) cm[0]).intValue();
        return chapter == c1 ? verse == Math.max(1, v1) : verse == 1;
    }
    MenuButton extrasMenu(long bible) {
        MenuButton m = new MenuButton("Estudo");
        CheckMenuItem titles = new CheckMenuItem("Mostrar títulos de secção"); titles.setSelected(!"0".equals(d.store.get("show_titles", "1")));
        titles.setOnAction(e -> { d.store.put("show_titles", titles.isSelected() ? "1" : "0"); d.open("bible"); });
        CheckMenuItem comments = new CheckMenuItem("Mostrar comentários"); comments.setSelected(!"0".equals(d.store.get("show_comments", "1")));
        comments.setOnAction(e -> { d.store.put("show_comments", comments.isSelected() ? "1" : "0"); d.open("bible"); });
        MenuItem loadT = new MenuItem("Carregar títulos (MyBible)…"); loadT.setOnAction(e -> loadTitles(bible));
        MenuItem loadC = new MenuItem("Importar comentários e dicionários…"); loadC.setOnAction(e -> loadComments());
        CheckMenuItem jesus = new CheckMenuItem("Palavras de Jesus em cor"); jesus.setSelected(!"0".equals(d.store.get("show_jesus", "1")));
        jesus.setOnAction(e -> { d.store.put("show_jesus", jesus.isSelected() ? "1" : "0"); d.open("bible"); });
        Menu colour = new Menu("Cor das palavras de Jesus"); ToggleGroup cg = new ToggleGroup(); int chosenColour = parse(d.store.get("jesus_color", "0"));
        for (int i = 0; i < JESUS.length; i++) { final int k = i; RadioMenuItem r = new RadioMenuItem(JESUS_NAMES[i]); r.setToggleGroup(cg); r.setSelected(i == chosenColour); Region dot = new Region(); dot.setPrefSize(12, 12); dot.setStyle("-fx-background-color: " + JESUS[i] + "; -fx-background-radius: 6;"); r.setGraphic(dot); r.setOnAction(e -> { d.store.put("jesus_color", k + ""); d.open("bible"); }); colour.getItems().add(r); }
        m.getItems().addAll(titles, comments, jesus, colour, new SeparatorMenuItem(), loadT, loadC);
        List<Object[]> dictionaries = DeskDictionary.all(d.store);
        if (!dictionaries.isEmpty()) {
            MenuItem look = new MenuItem("Procurar no dicionário…"); look.setOnAction(e -> DeskDictionary.ask(d));
            Menu drop = new Menu("Remover dicionário");
            for (Object[] r : dictionaries) { MenuItem i = new MenuItem(r[1] + " (" + r[2] + " entradas)"); i.setMnemonicParsing(false); i.setOnAction(e -> { if (DeskUi.confirm("Remover este dicionário?", "O ficheiro original fica onde estava.")) d.run("A remover…", () -> { DeskDictionary.delete(d.store, ((Number) r[0]).longValue()); return null; }, v -> d.open("bible")); }); drop.getItems().add(i); }
            m.getItems().addAll(new SeparatorMenuItem(), look, drop);
        }
        try {
            List<Object[]> all = d.store.rows("SELECT id,title FROM commentaries ORDER BY created"); long chosen = commentary();
            if (all.size() > 1) { m.getItems().add(new SeparatorMenuItem()); ToggleGroup g = new ToggleGroup(); for (Object[] r : all) { RadioMenuItem i = new RadioMenuItem("Comentário: " + r[1]); i.setToggleGroup(g); i.setSelected(((Number) r[0]).longValue() == chosen); i.setOnAction(e -> { d.store.put("commentary", r[0] + ""); d.open("bible"); }); m.getItems().add(i); } }
            if (!all.isEmpty()) { MenuItem del = new MenuItem("Remover o comentário escolhido"); del.setOnAction(e -> { long c = commentary(); if (c > 0 && DeskUi.confirm("Remover este comentário?", "O ficheiro original fica onde estava.")) { try { d.store.update("DELETE FROM comments WHERE commentary=?", c); d.store.update("DELETE FROM commentaries WHERE id=?", c); d.store.put("commentary", "0"); } catch (SQLException unsaved) { DeskMain.lost(unsaved); } d.open("bible"); } }); m.getItems().add(del); }
        } catch (SQLException unsaved) { DeskMain.lost(unsaved); }
        return m;
    }
    static String head(File f) { try (InputStream in = new FileInputStream(f)) { byte[] b = new byte[16]; int n = in.read(b); return n <= 0 ? "" : new String(b, 0, n, StandardCharsets.ISO_8859_1); } catch (IOException e) { return ""; } }
}
