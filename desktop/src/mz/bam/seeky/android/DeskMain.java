package mz.bam.seeky.android;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.layout.*;
import javafx.stage.Stage;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;

/**
 * Seeky Desktop for Windows: the same Seeky (Bible and study, notes, books, files and media) on
 * the computer. The logic is shared with the Android app; the screens are JavaFX.
 */
public final class DeskMain extends Application {
    static DeskMain instance;
    static final String VERSION = DeskVersion.NAME;
    final ExecutorService worker = Executors.newFixedThreadPool(3, r -> { Thread t = new Thread(r, "seeky-desk"); t.setDaemon(true); return t; });
    DeskStore store;
    Stage stage; Scene scene; BorderPane root;
    final StackPane content = new StackPane();
    final Label status = new Label();
    final StackPane stack = new StackPane();
    DeskWindow window;
    int busy;
    javafx.animation.PauseTransition hideStatus;
    DeskNav nav;
    String current = "";
    final Button resume = new Button("Voltar à leitura");
    /** Marks a module as the one shown (a book opened from the Flash, a mark or the start screen is in Livros). */
    void selectNav(String id) {
        current = id; nav.select(id); resumeButton();
    }
    /** Shows "Voltar à leitura" in the side bar while a book is open and another screen is shown. */
    void resumeButton() {
        boolean open = reader.openView != null; Object[] last = open ? null : reader.last(); // 5.71: also after closing the Seeky, as on the phone
        boolean show = (open || last != null) && !(current.equals("reader") && reader.inBook);
        resume.setVisible(show); resume.setManaged(show);
        if (show) { resume.setText(open ? "Voltar à leitura" : "Continuar a ler"); resume.setTooltip(new Tooltip(open ? reader.openTitle : last[1] + "")); }
    }
    DeskPages pages; DeskBible bible; DeskStudy study; DeskNotes notes; DeskReader reader; DeskFiles files; DeskMedia media; DeskFocus focus; DeskLibrary music, videos; DeskFlash flash; DeskSync sync; DeskStudies studies; DeskAiHub ai; DeskTopics topics;


    @Override public void start(Stage stage) throws Exception {
        instance = this; this.stage = stage;
        // 5.71: an error in any part of the Seeky is written down and shown, and the window stays open
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> { DeskMain.log(t.getName(), e); if (!(e instanceof OutOfMemoryError)) Platform.runLater(() -> { try { status("Ocorreu um erro (" + e.getClass().getSimpleName() + "). O Seeky continua aberto; o registo está em erros.txt."); } catch (Exception ignored) {} }); });
        store = new DeskStore();
        pages = new DeskPages(this); bible = new DeskBible(this); study = new DeskStudy(this); notes = new DeskNotes(this); reader = new DeskReader(this); files = new DeskFiles(this); media = new DeskMedia(this); focus = new DeskFocus(this); music = new DeskLibrary(this, DeskLibrary.AUDIO); videos = new DeskLibrary(this, DeskLibrary.VIDEO); flash = new DeskFlash(this); sync = new DeskSync(this, store); DeskSync.schema(store); studies = new DeskStudies(this); ai = new DeskAiHub(this); topics = new DeskTopics(this);
        root = new BorderPane();
        root.getStyleClass().add("root-pane"); theme(store.get("theme", DeskThemes.DEFAULT));
        nav = new DeskNav(store::get, store::put, this::open); nav.animate = !getParameters().getNamed().containsKey("screenshots");
        nav.item("home", "Início", "home");
        nav.group("bible", "Bíblia", "book", true, new String[]{"study", "Estudo bíblico", "study"}, new String[]{"topics", "Temas bíblicos", "quote"}, new String[]{"game", "Jogo da Bíblia", "game"});
        nav.item("studies", "Estudos", "course"); nav.item("ai", "Seeky IA", "sparkle"); nav.item("notes", "Bloco de notas", "note");
        nav.group("reader", "Livros", "reader", false, new String[]{"marks", "As minhas marcações", "marker"});
        nav.item("focus", "Foco", "timer"); nav.item("files", "Ficheiros", "folder"); nav.item("music", "Música", "music"); nav.item("videos", "Vídeos", "video"); nav.item("phone", "Telemóvel", "phone");
        // 5.58: a book left open in Livros: back to it from any screen, as on the phone.
        nav.footer(resume, "book"); resume.getStyleClass().add("resume");
        resume.setOnAction(e -> { if (reader.openView != null) { reader.inBook = true; open("reader"); } else { Object[] last = reader.last(); if (last != null) { selectNav("reader"); reader.open(new java.io.File(last[0] + "")); } } }); resume.setVisible(false); resume.setManaged(false);
        nav.footer("settings", "Definições", "settings");
        // Avisos discretos no canto (sem barra de estado): aparecem e desaparecem sozinhos.
        status.getStyleClass().add("toast"); status.setPadding(new Insets(9, 16, 9, 16)); status.setWrapText(true); status.setMaxWidth(420);
        status.setOpacity(0); status.setVisible(false); status.setMouseTransparent(true);
        StackPane.setAlignment(status, Pos.BOTTOM_RIGHT); StackPane.setMargin(status, new Insets(0, 22, 20, 0));
        stack.getChildren().addAll(content, status); VBox.setVgrow(stack, Priority.ALWAYS);
        window = new DeskWindow(stage);
        window.bar.getChildren().add(0, focus.chip); HBox.setMargin(focus.chip, new Insets(0, 0, 0, 16));
        VBox main = new VBox(window.bar(), stack);
        HBox head = nav.head; head.setOnMousePressed(window.bar.getOnMousePressed()); head.setOnMouseDragged(window.bar.getOnMouseDragged()); head.setOnMouseReleased(window.bar.getOnMouseReleased()); head.setOnMouseClicked(window.bar.getOnMouseClicked());
        root.setCenter(nav.shell(main)); root.getStyleClass().add("window");
        stage.initStyle(javafx.stage.StageStyle.UNDECORATED);
        javafx.geometry.Rectangle2D screen = javafx.stage.Screen.getPrimary().getVisualBounds();
        scene = new Scene(root, Math.min(1240, screen.getWidth()), Math.min(800, screen.getHeight()));
        window.attach(scene);
        scene.getStylesheets().add(DeskMain.class.getResource("/seeky.css").toExternalForm());
        stage.setTitle("Seeky " + VERSION);
        try { stage.getIcons().add(new Image(DeskMain.class.getResourceAsStream("/seeky.png"))); } catch (Exception ignored) {}
        stage.setScene(scene); stage.setMinWidth(760); stage.setMinHeight(520);
        if (DeskThemes.SCHEDULE.equals(store.get("theme", ""))) { javafx.animation.Timeline schedule = new javafx.animation.Timeline(new javafx.animation.KeyFrame(javafx.util.Duration.minutes(5), e -> { if (DeskThemes.SCHEDULE.equals(store.get("theme", ""))) theme(DeskThemes.SCHEDULE); })); schedule.setCycleCount(javafx.animation.Animation.INDEFINITE); schedule.play(); }
        stage.setOnCloseRequest(e -> {
            store.put("maximized", window.maximized ? "1" : "0");
            // Com "Manter o Flash quando fechar", a janela esconde-se e o botão continua (ícone junto ao relógio).
            if (flash.enabled() && "1".equals(store.get("flash_keep", "1")) && !getParameters().getNamed().containsKey("screenshots")) { e.consume(); stage.hide(); DeskTray.show(this); if (!"1".equals(store.get("flash_told", "0"))) { store.put("flash_told", "1"); DeskTray.tell("O Seeky continua no botão Flash. Para sair: ícone do Seeky junto ao relógio → Sair."); } return; }
            quit();
        });
        open(store.get("last", "home"));
        boolean flashOnly = getParameters().getUnnamed().contains("--flash");
        Platform.setImplicitExit(false);
        scene.getAccelerators().put(new javafx.scene.input.KeyCodeCombination(javafx.scene.input.KeyCode.K, javafx.scene.input.KeyCombination.SHORTCUT_DOWN), () -> flash.open(""));
        // 5.103: espaço, setas e Ctrl+setas comandam a música quando o ecrã dela está aberto
        scene.addEventFilter(javafx.scene.input.KeyEvent.KEY_PRESSED, e -> { if (current.equals("music") && media.screen.key(e, scene.getFocusOwner())) e.consume(); });
        if (!flashOnly) stage.show();
        worker.execute(() -> { try { DeskAi.load(store); SeekyAiService.refresh(DeskAi.serviceStore(store)); } catch (Exception ignored) {} });
        worker.execute(() -> { try { DeskFindPassage.finder(this); } catch (Exception ignored) {} }); // 5.60: ready for the Flash
        if (getParameters().getNamed().get("screenshots") == null) { DeskTray.listen(this); flash.show(); if (sync.enabled()) sync.start(); if (flashOnly) DeskTray.show(this); }
        if ("1".equals(store.get("maximized", "0"))) window.maximize();
        stage.setOnHidden(e -> store.put("maximized", window.maximized ? "1" : "0"));
        String corners = getParameters().getNamed().get("corner-test");
        if (corners != null) { // teste no Windows verdadeiro: fundo vermelho, painel do Flash por cima e uma captura do ecrã
            Stage red = new Stage(javafx.stage.StageStyle.UNDECORATED); javafx.geometry.Rectangle2D all = javafx.stage.Screen.getPrimary().getBounds(); red.setScene(new Scene(new Pane(), all.getWidth(), all.getHeight(), javafx.scene.paint.Color.RED)); ((Pane) red.getScene().getRoot()).setStyle("-fx-background-color: #ff0000;"); red.setX(0); red.setY(0); red.setAlwaysOnTop(true); red.show();
            javafx.animation.PauseTransition first = new javafx.animation.PauseTransition(javafx.util.Duration.seconds(2)), then = new javafx.animation.PauseTransition(javafx.util.Duration.seconds(4)); first.setOnFinished(e -> { flash.open("Seeky"); then.play(); });
            then.setOnFinished(e -> { boolean good = false; try { good = DeskCorners.test(this, corners); } catch (Exception x) { System.out.println("FAIL cantos: " + x); } System.out.flush(); Runtime.getRuntime().halt(good ? 0 : 1); }); first.play(); return;
        }
        String shots = getParameters().getNamed().get("screenshots");
        if (shots != null && getParameters().getNamed().get("theme") != null) theme(getParameters().getNamed().get("theme")); // 5.87: capturas num tema escolhido
        if (shots != null) { demo(); screenshots(new java.io.File(shots), new ArrayList<>(getParameters().getNamed().get("only") != null ? Arrays.asList(getParameters().getNamed().get("only").split(",")) : Arrays.asList("home", "nav-wide", "nav-pinned", "nav-min", "bible", "bible-study", "study", "topics", "game", "notes", "studies", "studies-courses", "studies-course", "studies-subject", "ai", "ai-plan", "reader", "reader-grid", "reader-list", "book", "book-pdf", "book-search", "passage", "reader-resume", "marks", "ai-answer", "focus", "files", "music", "music-p-lyrics", "music-p-cover", "music-p-queue", "music-p-eq", "music-p-vinyl", "music-p-empty", "music-p-mini", "music-p-narrow", "music-albums", "videos", "flash", "flash-passage", "ai-find", "bible-target", "bible-jesus", "phone", "settings", "settings-voices", "dialog", "music-check", "music-locate"))); return; }
        worker.execute(() -> { DeskUpdates.opened(this); DeskUpdates.check(this, false); });
    }
    /** Example content for the build's screenshots only (a few verses written for the test, one note). */
    java.io.File demoBook;
    /** 5.71: errors go to %APPDATA%\\Seeky\\erros.txt (the last 200 KB), to know what happened. */
    /** ARQ-02: something the person did could not be written to the database. It is logged and said, never swallowed. */
    static void lost(Exception e) { log("gravar", e); DeskMain d = instance; if (d != null) d.status("Não foi possível guardar. Verifique o espaço no disco e tente de novo."); }
    static synchronized void log(String where, Throwable e) {
        try {
            java.io.File f = new java.io.File(DeskStore.home(), "erros.txt");
            if (f.length() > 200_000) { java.io.File old = new java.io.File(DeskStore.home(), "erros-anterior.txt"); old.delete(); f.renameTo(old); }
            java.io.StringWriter w = new java.io.StringWriter(); e.printStackTrace(new java.io.PrintWriter(w));
            java.nio.file.Files.write(f.toPath(), (new Date() + " · " + DeskVersion.NAME + " · " + where + "\n" + w + "\n").getBytes(java.nio.charset.StandardCharsets.UTF_8), java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
        } catch (Throwable ignored) {}
    }
    /** Leaves for good: stops sound, timers and the Flash, closes the data. */
    void quit() {
        try { sync.lastCall(stage); sync.stop(); focus.stop(); DeskSpeech.stop(); if (DeskEdge.instance != null) DeskEdge.instance.close(); media.stop(); flash.hide(); DeskTray.remove(); store.close(); worker.shutdownNow(); } catch (Exception ignored) {}
        Platform.exit(); System.exit(0);
    }
    /** Shows the main window (from the Flash, the tray icon or a second start). */
    void bringToFront() { if (!stage.isShowing()) stage.show(); if (stage.isIconified()) stage.setIconified(false); stage.toFront(); stage.requestFocus(); }
    void demo() {
        try {
            if (store.bible() == 0) {
                DeskBible.importFile(store, DeskSelfTest.myBible(DeskStore.folder("exemplo")), "Exemplo (teste)", () -> false);
                bible.book = "Génesis"; bible.chapter = 1;
                // 5.80: a few example verses (written for the screenshots) so Temas bíblicos shows words
                DeskSync.schema(store); store.put("sync_devices", "[{\"id\":\"demo\",\"name\":\"Telemóvel\"}]"); store.put("online_url", "https://abcdefghijklmnopqrst.supabase.co"); store.put("online_key", "sb_publishable_exemplo-exemplo"); store.put("online_on_demo", "1"); store.put("online_theirs_demo", "1"); store.put("online_last_demo", "" + System.currentTimeMillis()); store.update("INSERT OR REPLACE INTO verse_marks(ref,color,created) VALUES(?,?,?)", "Génesis:1:2", DeskMarks.COLORS[1], 1L); store.update("INSERT OR REPLACE INTO verse_marks(ref,color,created) VALUES(?,?,?)", "Génesis:1:26", DeskMarks.COLORS[5], 1L); long b = store.bible(); String[][] demo = {{"Salmos 92:1", "Bom é dar graças ao Senhor e cantar ao seu nome (exemplo)."}, {"Salmos 92:2", "Anunciar de manhã a sua bondade e de noite a sua fidelidade (exemplo)."}, {"Colossenses 3:15", "Que a paz de Cristo guie o coração; e sede agradecidos (exemplo)."}, {"Salmos 50:23", "Quem oferece louvor e gratidão honra a Deus (exemplo)."}};
                for (String[] v : demo) { BibleReferences.Reference r = BibleReferences.lookup(v[0]); store.update("INSERT OR REPLACE INTO verses(bible,book,chapter,verse,text) VALUES(?,?,?,?,?)", b, r.book, r.chapter, r.verse, v[1]); }
            }
            demoBook = new java.io.File(DeskStore.home(), "O caminho da fé.txt");
            if (!demoBook.isFile()) {
                java.nio.file.Files.write(demoBook.toPath(), ("O caminho da fé\n\nA fé começa com um passo pequeno. Abraão saiu sem saber para onde ia, mas confiou na promessa.\n\nComo diz Hebreus 11:1, a fé é a certeza das coisas que se esperam e a convicção dos factos que se não vêem.\n\nQuem caminha pela fé aprende a esperar, a ouvir e a perseverar, mesmo quando o caminho parece longo.\n\nNo fim, a fé não é um sentimento, mas uma confiança que se escolhe todos os dias.").getBytes(java.nio.charset.StandardCharsets.UTF_8));
                DeskMarks.add(store, demoBook.getPath(), "O caminho da fé", 0, "Parte 1", "Abraão saiu sem saber para onde ia", DeskMarks.COLORS[0], "Génesis 12");
                DeskMarks.add(store, demoBook.getPath(), "O caminho da fé", 0, "Parte 1", "uma confiança que se escolhe todos os dias", DeskMarks.COLORS[1], "");
                store.update("INSERT INTO focus(day,subject,minutes,ended) VALUES(?,?,?,?)", BibleStudyCore.day(System.currentTimeMillis()), "Estudo bíblico", 50, System.currentTimeMillis());
                store.update("INSERT INTO focus(day,subject,minutes,ended) VALUES(?,?,?,?)", BibleStudyCore.day(System.currentTimeMillis() - 86400000L), "Leitura", 25, System.currentTimeMillis() - 86400000L);
            }
            ai.docs.add(demoBook);
            if (store.count("SELECT COUNT(*) FROM tracks") == 0) {
                java.io.File m = DeskStore.folder("exemplo/musica"); List<java.io.File> songs = new ArrayList<>();
                String[][] demoSongs = {{"Grande é o Senhor", "Coro Seeky", "Louvores", "2019", "Gospel"}, {"Rocha eterna", "Coro Seeky", "Louvores", "2019", "Gospel"}, {"Aleluia", "Banda da Fé", "Ao vivo em Maputo", "2021", "Gospel"}, {"Graça", "Ana Mabunda", "Caminho", "2023", "Pop"}, {"Luz do mundo", "Ana Mabunda", "Caminho", "2023", "Pop"}, {"Salmo 23", "Banda da Fé", "Ao vivo em Maputo", "2021", "Gospel"}};
                for (int i = 0; i < demoSongs.length; i++) songs.add(DeskSelfTest.mp3(m, "faixa" + i + ".mp3", demoSongs[i][0], demoSongs[i][1], demoSongs[i][2], demoSongs[i][3], demoSongs[i][4], (i % 2 + 1) + "", i == 5 ? null : DeskSelfTest.art(new int[]{0, 0, 1, 2, 2, 1}[i])));
                DeskLibrary.addFiles(store, DeskLibrary.AUDIO, songs);
                for (int i = 0; i < 5; i++) DeskLibrary.played(store, songs.get(0).getAbsolutePath()); for (int i = 0; i < 3; i++) DeskLibrary.played(store, songs.get(3).getAbsolutePath()); DeskLibrary.played(store, songs.get(2).getAbsolutePath());
                store.update("UPDATE tracks SET favorite=1 WHERE path=?", songs.get(3).getAbsolutePath());
            }
            if (store.count("SELECT COUNT(*) FROM books") <= 1) {
                java.io.File shelf = DeskStore.folder("exemplo/livros"); List<java.io.File> books = new ArrayList<>();
                Object[][] demoBooks = {{"Confissões", 0x6b2f3f}, {"O peregrino", 0x2f4f6b}, {"Cartas de esperança", 0x7a5a2f}, {"Graça abundante", 0x2f5d50}, {"A cidade de Deus", 0x3f4b7a}, {"Mere christianity", 0x5b3a6b}, {"Salmos para cada dia", 0x4a6b3a}};
                for (int i = 0; i < demoBooks.length; i++) books.add(DeskSelfTest.epub(shelf, "livro" + i + ".epub", (String) demoBooks[i][0], (Integer) demoBooks[i][1]));
                java.io.File pdf = new java.io.File(shelf, "Estudo de Romanos.pdf"); try (java.io.OutputStream o = new java.io.FileOutputStream(pdf)) { DeskPdf.note("Estudo de Romanos", "# Estudo de Romanos\nCapítulo 1 a 8: a justiça de Deus.\n\nO evangelho é poder de Deus para salvação (Romanos 1:16). Todos pecaram, como diz Romanos 3:23, mas somos justificados pela fé.\n\nSabemos que todas as coisas contribuem juntamente para o bem daqueles que amam a Deus (Romanos 8:28). Compare com João 3:16 e Efésios 2:8-9.", shelf, o); }
                DeskMarks.add(store, pdf.getPath(), "Estudo de Romanos", 0, "Página 1", "somos justificados pela fé", DeskMarks.COLORS[1], "A base de tudo"); books.add(pdf);
                DeskReader.importBooks(store, books);
                store.update("UPDATE books SET position=3,total=10,opened=? WHERE path=?", System.currentTimeMillis() - 3600000, books.get(1).getPath());
                store.update("UPDATE books SET position=8,total=10,opened=? WHERE path=?", System.currentTimeMillis() - 7200000, books.get(3).getPath());
            }
            java.io.File docs = DeskStore.folder("exemplo/documentos");
            if (!new java.io.File(docs, "Relatório anual 2025.pdf").isFile()) {
                String[] names = {"Relatório anual 2025.pdf", "Relatório de vendas.xlsx", "Relatório do projecto Seeky.docx", "Fotos do retiro/relatório-foto.jpg", "Planeamento 2026.docx", "Sermão de domingo.pdf", "Música/Relato de fé.mp3"};
                for (String n : names) { java.io.File f = new java.io.File(docs, n); f.getParentFile().mkdirs(); java.nio.file.Files.write(f.toPath(), new byte[1200 + n.length() * 97]); }
            }
            flash.index.rebuild(Collections.singletonList(docs), () -> false);
            if (store.count("SELECT COUNT(*) FROM st_subjects") == 0) {
                long now = System.currentTimeMillis();
                long bt = store.update("INSERT INTO st_courses(title,description,created,updated) VALUES(?,?,?,?)", "Bacharelato em Teologia", "Curso de quatro anos: teologia, Bíblia e história.", now, now);
                long teo = store.update("INSERT INTO st_subjects(title,color,created,updated,course_id,kind) VALUES(?,?,?,?,?,?)", "Teologia Sistemática", DeskStudies.COLORS[0], now, now, bt, "subject");
                store.update("INSERT INTO st_subjects(title,color,created,updated,course_id,kind) VALUES(?,?,?,?,?,?)", "Módulo 1 · Introdução à Bíblia", DeskStudies.COLORS[3], now, now, bt, "module");
                long eng = store.update("INSERT INTO st_subjects(title,color,created,updated,course_id,kind) VALUES(?,?,?,?,?,?)", "Inglês", DeskStudies.COLORS[1], now, now, 0, "subject");
                store.update("INSERT INTO st_subjects(title,color,created,updated,course_id,kind) VALUES(?,?,?,?,?,?)", "História da Igreja", DeskStudies.COLORS[2], now, now, bt, "subject");
                String[][] cards = {{"O que é a graça?", "O favor de Deus que não merecemos."}, {"O que significa justificação?", "Ser declarado justo diante de Deus pela fé."}, {"Quantos livros tem a Bíblia protestante?", "66 livros."}};
                for (int i = 0; i < cards.length; i++) store.update("INSERT INTO st_cards(subject,front,back,due,interval,reps,updated) VALUES(?,?,?,?,?,?,?)", teo, cards[i][0], cards[i][1], now - (i == 2 ? -3 * 86400000L : 0), i == 2 ? 3 : 0, i == 2 ? 1 : 0, now);
                store.update("INSERT INTO st_cards(subject,front,back,due,updated) VALUES(?,?,?,?,?)", eng, "Faith", "Fé", now, now);
                store.update("INSERT INTO st_questions(subject,prompt,answer,choices,correct,explanation,updated) VALUES(?,?,?,?,?,?,?)", teo, "Quem escreveu a carta aos Romanos?", "Paulo", "[\"Pedro\",\"Paulo\",\"João\",\"Tiago\"]", 1, "Romanos 1:1", now);
                store.update("INSERT INTO st_tasks(subject,title,due,priority,updated) VALUES(?,?,?,?,?)", teo, "Ler o capítulo 3 de Grudem", now, 2, now);
                store.update("INSERT INTO st_tasks(subject,title,due,priority,updated) VALUES(?,?,?,?,?)", eng, "Rever o vocabulário da semana", now + 2 * 86400000L, 1, now);
                store.update("INSERT INTO st_tasks(subject,title,due,priority,updated) VALUES(?,?,?,?,?)", teo, "Resumo sobre a Reforma", now - 86400000L, 1, now);
                if (demoBook != null) store.update("INSERT OR IGNORE INTO st_materials(subject,path,title,added) VALUES(?,?,?,?)", teo, demoBook.getPath(), "O caminho da fé", now);
            }
            if (store.count("SELECT COUNT(*) FROM notes") == 0) store.update("INSERT INTO notes(title,body,folder,created,updated) VALUES(?,?,?,?,?)", "Sermão de domingo", "## Fé\nLer Hebreus 11:1 e João 3:16.\n[ ] Preparar slides\n[x] Escolher hinos", "Sermões", System.currentTimeMillis(), System.currentTimeMillis());
        } catch (Exception e) { System.out.println("demo: " + e); }
    }
    /** "--screenshots=<folder>": opens each area, saves a picture of the window and closes (build evidence). */
    void screenshots(java.io.File dir, List<String> left) {
        dir.mkdirs();
        if (left.isEmpty()) { Platform.exit(); System.exit(0); return; }
        String id = left.remove(0);
        javafx.scene.control.Alert[] shown = {null};
        if (id.equals("dialog")) { javafx.scene.control.Alert a = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.NONE, "A versão 5.55.0 já está no computador. Os seus dados ficam como estão.", new javafx.scene.control.ButtonType("Reiniciar agora", javafx.scene.control.ButtonBar.ButtonData.OK_DONE), new javafx.scene.control.ButtonType("Mais tarde", javafx.scene.control.ButtonBar.ButtonData.CANCEL_CLOSE)); a.setTitle("Seeky"); a.setHeaderText("Actualização pronta · Seeky 5.55.0"); DeskUi.style(a.getDialogPane()); a.show(); shown[0] = a; }
        else if (id.equals("book-pdf")) { java.io.File pdf = new java.io.File(DeskStore.folder("exemplo/livros"), "Estudo de Romanos.pdf"); reader.open(pdf, 0, 0); javafx.animation.PauseTransition sel = new javafx.animation.PauseTransition(javafx.util.Duration.millis(1100)); sel.setOnFinished(e -> System.out.println("seleccionar no PDF: " + reader.demoSelect.test("Sabemos que todas as coisas contribuem"))); sel.play(); }
        else if (id.startsWith("pages")) try { // 5.107
            java.io.File ex = DeskStore.folder("exemplo"), a = DeskPagesTest.pdf(new java.io.File(ex, "Relatório de campo.pdf"), "Página", 14), b = DeskPagesTest.pdf(new java.io.File(ex, "Anexos.pdf"), "Anexo", 3); pages.open(a, Collections.emptyList());
            if (id.equals("pages-pick")) { javafx.animation.PauseTransition t = new javafx.animation.PauseTransition(javafx.util.Duration.millis(400)); t.setOnFinished(e -> { pages.sources.add(DeskPagesTest.source(b, 3)); PageDeck o = new PageDeck(); o.insert(0, pages.pages(1)); o.choose("1, 3"); javafx.scene.control.Alert box = pages.picker("Anexos.pdf", o, true); box.show(); shown[0] = box; }); t.play(); }
            if (id.equals("pages")) { javafx.animation.PauseTransition t = new javafx.animation.PauseTransition(javafx.util.Duration.millis(500)); t.setOnFinished(e -> { pages.sources.add(DeskPagesTest.source(b, 3)); pages.deck.choose("2"); pages.deck.replace(Collections.singletonList(new PageDeck.Page(1, 0, 0))); pages.deck.choose("5"); pages.deck.turn(90); pages.deck.insert(3, Collections.singletonList(new PageDeck.Page(-1, 0, 0))); pages.deck.choose("2, 6-7"); pages.grid.again(); }); t.play(); }
        } catch (Exception e) { log("pages", e); }
        else if (id.equals("book-search")) { reader.inBook = true; open("reader"); reader.demoSearch.accept("Deus"); }
        else if (id.equals("ai-answer")) { javafx.scene.control.Alert a = DeskRich.dialog(this, "Explicar a selecção · Por que é difícil orar? — página 1", DeskRich.tidy("## Explicação do Excerto\n\n- O excerto [T1] refere-se à frase: \"Quando o coração quer falar com Deus mas a boca permanece em silêncio\".\n- Significa que muitas vezes existe uma vontade sincera e profunda de **comunicar com Deus**, mas a pessoa sente-se incapaz de exprimir em palavras o que vai no coração [T1].\n\n## Contexto Necessário\n\n- *Contexto Geral:* Na tradição cristã, a oração é vista como um diálogo essencial com Deus (Conhecimento Geral).\n\n## Passagens Bíblicas Relacionadas\n\n- *Romanos 8:26:* Da mesma forma o Espírito nos ajuda em nossa fraqueza (Conhecimento Geral).\n- *Salmos 39:2:* Fiquei em silêncio, calado.\n- *1 Samuel 1:12-13:* Ana falava no seu coração."), new javafx.scene.control.ButtonType("Guardar como nota", javafx.scene.control.ButtonBar.ButtonData.OK_DONE), new javafx.scene.control.ButtonType("Fechar", javafx.scene.control.ButtonBar.ButtonData.CANCEL_CLOSE)); a.show(); shown[0] = a; }
        else if (id.equals("reader-resume")) { reader.inBook = false; open("reader"); }
        else if (id.equals("passage")) { javafx.scene.control.Alert a = DeskPassage.dialog(this, BibleReferences.lookup("Génesis 1:1-3")); a.show(); shown[0] = a; }
        else if (id.equals("bible-study")) try { DeskDictionary.load(store, DeskSelfTest.dictionary(DeskStore.folder("exemplo")), () -> false); javafx.scene.control.Alert a = DeskDictionary.dialog("Génesis 1:1", DeskDictionary.study(store, "Génesis", 1, 1, "No princípio, Deus criou os céus e a terra.")); a.show(); shown[0] = a; } catch (Exception e) { e.printStackTrace(); }
        else if (id.equals("flash")) { flash.open(""); flash.input.setText("relat"); }
        else if (id.equals("flash-passage")) { flash.open(""); flash.input.setText("Deus disse que houvesse luz e houve luz"); }
        else if (id.equals("ai-find")) ai.findPassage("Deus disse que houvesse luz e houve luz");
        else if (id.equals("bible-target")) DeskFindPassage.openInBible(this, BibleReferences.lookup("Génesis 1:3"));
        else if (id.equals("bible-jesus")) { bible.book = "João"; bible.chapter = 3; bible.targetBook = ""; store.put("bible_book", "João"); store.put("bible_chapter", "3"); open("bible"); }
        else if (id.equals("book")) reader.open(demoBook, 0, 0);
        else if (id.startsWith("reader-")) { store.put("books_mode", id.endsWith("grid") ? "1" : "2"); open("reader"); store.put("books_mode", "0"); }
        else if (id.equals("settings-voices")) { open("settings"); javafx.application.Platform.runLater(() -> { javafx.scene.Node n = scene.lookup(".page-scroll"); if (n instanceof javafx.scene.control.ScrollPane) ((javafx.scene.control.ScrollPane) n).setVvalue(0.74); }); }
        else if (id.equals("studies-courses")) { studies.tab = "Cursos"; open("studies"); studies.tab = "Hoje"; }
        else if (id.equals("studies-course")) { List<Object[]> r = studies.rows("SELECT id FROM st_courses ORDER BY id LIMIT 1"); if (!r.isEmpty()) studies.course = ((Number) r.get(0)[0]).longValue(); open("studies"); studies.course = 0; }
        else if (id.equals("studies-subject")) { List<Object[]> r = studies.rows("SELECT id FROM st_subjects ORDER BY id LIMIT 1"); if (!r.isEmpty()) { studies.subject = ((Number) r.get(0)[0]).longValue(); studies.subjectTab = "Cartões"; } open("studies"); studies.subject = 0; }
        else if (id.equals("topics")) { topics.chosen = BibleTopics.named("Agradecimento"); open("topics"); }
        else if (id.equals("ai")) { ai.tab = "Perguntar"; open("ai"); }
        else if (id.equals("ai-plan")) { ai.tab = "Plano de estudo"; open("ai"); ai.tab = "Perguntar"; }
        else if (id.startsWith("music-p-")) { // o leitor grande: capa, letra, fila, equalizador, sem capa, estreito
            String what = id.substring(8); if (media.queue.isEmpty() || media.queue.size() < 3) { media.queue.clear(); media.queue.addAll(DeskLibrary.tracks(store, DeskLibrary.AUDIO, "path NOT LIKE '/demo%'", null, "album DESC,track", 20)); }
            String lrc = "[00:05.00] Grande é o Senhor\n[00:09.50] e mui digno de louvor\n[00:14.00] na cidade do nosso Deus\n[00:19.00] no seu monte santo\n[00:24.00] Formoso de sítio e alegria de toda a terra\n[00:30.00] é o monte de Sião\n[00:35.00] Grande é o Senhor\n[00:40.00] em quem nós temos a vitória\n[00:45.00] que nos ajuda contra o inimigo";
            int at = 0; for (int i = 0; i < media.queue.size(); i++) if (media.queue.get(i).title.equals(what.equals("vinyl") ? "Salmo 23" : what.equals("empty") ? "Graça" : "Grande é o Senhor")) at = i; music.tab = what.equals("mini") ? "Artistas" : "Faixas"; music.query = "";
            media.shuffle = true; media.repeat = 1; media.show(at); media.playing.set(true); media.total.set(214000);
            if (what.equals("eq")) { media.equalizer.s.enabled = true; float[] g = {5, 4, 2, 0, -2, -1, 1, 3, 4.5f, 5}; System.arraycopy(g, 0, media.equalizer.s.gains, 0, 10); media.equalizer.s.preset = ""; for (int i = 0; i < 40; i++) media.equalizer.heard[i] = (float) (.25 + .35 * Math.abs(Math.sin(i * .7)) * (1 - i / 60.0)); media.equalizer.fill(); }
            if (what.equals("mini") || what.equals("narrow")) stage.setWidth(780); media.screen.choose(what.equals("cover") || what.equals("vinyl") ? 0 : what.equals("queue") ? 2 : what.equals("eq") ? 3 : 1); open("music"); if (music.room != null) { music.room.alone = what.equals("narrow"); music.room.arrange(); }
            javafx.animation.PauseTransition later = new javafx.animation.PauseTransition(javafx.util.Duration.millis(500)); later.setOnFinished(e -> { if (!what.equals("empty")) { LyricsCore.Result r = LyricsCore.result(lrc, "Guardada no Seeky"); media.lyrics.serial++; media.lyrics.removed = false; media.lyrics.set(r); } media.at.set(26200); }); later.play();
        }
        else if (id.equals("music")) { open("music"); javafx.application.Platform.runLater(() -> { javafx.scene.Node n = scene.lookup(".library-list"); if (n instanceof javafx.scene.control.ListView) { javafx.scene.control.ListView<?> l = (javafx.scene.control.ListView<?>) n; int picked = 0; for (int i = 0; i < l.getItems().size() && picked < 2; i++) if (l.getItems().get(i) instanceof DeskLibrary.Track) { l.getSelectionModel().select(i); picked++; } } }); }
        else if (id.equals("music-locate")) { try { for (int i = 0; i < 80; i++) store.update("INSERT OR REPLACE INTO tracks(path,kind,title,artist,album,album_artist,genre,year,track,folder,size,modified,added) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)", "/demo/faixa" + i + ".mp3", "audio", String.format("Faixa %02d", i), "Coro Seeky", "Colectânea", "", "", 2024, i, "/demo", 1, 1, 1); } catch (java.sql.SQLException e) { throw new RuntimeException(e); }
            List<DeskLibrary.Track> t = DeskLibrary.tracks(store, DeskLibrary.AUDIO, "path=?", Arrays.asList((Object) "/demo/faixa60.mp3"), "title", 1); media.queue.clear(); media.queue.addAll(t); media.show(0); music.tab = "Álbuns"; music.query = "graça"; open("music"); media.locate();
            javafx.application.Platform.runLater(() -> javafx.application.Platform.runLater(() -> { boolean seen = false; for (javafx.scene.Node n : music.shown.lookupAll(".playing")) seen |= n.isVisible(); System.out.println((seen && music.tab.equals("Faixas") && music.query.isEmpty() ? "PASS " : "FAIL ") + "ir para a música que está a tocar, a partir de outro separador e pesquisa"); })); }
        else if (id.equals("music-check")) { // o que só se vê com o ecrã aberto
            media.queue.clear(); media.queue.addAll(DeskLibrary.tracks(store, DeskLibrary.AUDIO, "path NOT LIKE '/demo%'", null, "title", 20)); media.refreshList(); media.show(2); media.screen.choose(1); open("music"); Node player = media.screen.pane, room = music.room; String playing = media.track().path;
            media.lyrics.serial++; media.lyrics.set(LyricsCore.result("[00:01.00] Um verso\n[00:05.00] Outro verso\n[00:09.00] Fim", "Teste")); media.at.set(5200); boolean verse = media.lyrics.current == 1 && media.lyrics.verse.get().equals("Outro verso");
            root.applyCss(); root.layout(); music.tab = "Álbuns"; music.reopen(); boolean kept = room == music.room && player.getScene() != null && media.lyrics.current == 1; music.group("album", media.track().album); int rows = 0; for (Object o : music.shown.getItems()) if (o instanceof DeskLibrary.Track) rows++;
            media.screen.move(2, 0); boolean moved = media.index == 0 && media.track().path.equals(playing); media.screen.remove(1); media.screen.remove(0); boolean stays = media.queue.size() == 5 && media.track().path.equals(playing); boolean was = media.track().favorite; media.screen.favorite(); boolean liked = !media.screen.heart.getText().equals(was ? "♥" : "♡"); media.screen.favorite();
            media.sleep(30); media.screen.states(); boolean timer = media.screen.timer.getText().equals("30 min"); media.sleep(0); media.rate(1.25); media.screen.states(); timer &= media.screen.speed.getText().equals("1,25×"); media.rate(1);
            System.out.println((verse ? "PASS " : "FAIL ") + "verso certo ao tempo certo"); System.out.println((kept && rows > 0 ? "PASS " : "FAIL ") + "mudar de separador não mexe no leitor"); System.out.println((moved && stays ? "PASS " : "FAIL ") + "ordenar e tirar da fila sem parar a música"); System.out.println((liked && timer ? "PASS " : "FAIL ") + "favorita, temporizador e velocidade no leitor"); }
        else if (id.equals("music-albums")) { music.tab = "Álbuns"; music.query = ""; open("music"); }
        else if (id.equals("notes-edit")) notes.edit(0, "Estudo: o amor de Deus", "# O amor de Deus\nLer **João 3:16** e Romanos 5:8.\n\n- Deus amou o mundo\n- Deu o seu Filho\n\n[ ] Orar pela família\n[x] Ler 1 João 4\n\n> Porque Deus amou o mundo de tal maneira…");
        else if (id.startsWith("nav-")) { nav.pin(id.equals("nav-pinned")); open("topics"); if (id.equals("nav-wide")) nav.widen(true); if (id.equals("nav-min")) stage.setHeight(stage.getMinHeight()); }
        else open(id);
        javafx.animation.PauseTransition wait = new javafx.animation.PauseTransition(javafx.util.Duration.millis(1500));
        wait.setOnFinished(e -> {
            try { javax.imageio.ImageIO.write(javafx.embed.swing.SwingFXUtils.fromFXImage((id.startsWith("flash") ? flash.panelScene : shown[0] != null ? shown[0].getDialogPane().getScene() : scene).snapshot(null), null), "png", new java.io.File(dir, "desktop-" + id + ".png")); if (id.startsWith("flash")) flash.panel.hide(); if (shown[0] != null) shown[0].close(); } catch (Exception x) { System.out.println("screenshot " + id + ": " + x); }
            if (id.endsWith("mini") || id.endsWith("narrow")) stage.setWidth(1280);
            if (id.equals("nav-min")) { nav.pin(false); stage.setHeight(Math.min(800, javafx.stage.Screen.getPrimary().getVisualBounds().getHeight())); }
            if (id.equals("notes")) left.add(0, "notes-edit");
            screenshots(dir, left);
        });
        wait.play();
    }

    /** Shows a module. */
    void open(String id) {
        Node view; String entry = id; // Temas bíblicos and marks have their own entry in the menu
        switch (id) {
            case "bible": view = bible.view(); break;
            case "study": view = study.view(); break;
            case "game": view = study.game(); break;
            case "topics": view = topics.view(); id = "study"; break;
            case "notes": view = notes.view(); break;
            case "reader": view = reader.view(); break;
            case "files": view = files.view(); break;
            case "music": case "media": view = music.view(); id = "music"; break;
            case "videos": view = videos.view(); break;
            case "phone": view = sync.view(); break;
            case "studies": view = studies.view(); break;
            case "ai": view = ai.view(); break;
            case "focus": view = focus.view(); break;
            case "marks": view = DeskMarks.view(this); id = "reader"; break;
            case "settings": view = DeskSettings.view(this); break;
            default: id = "home"; entry = id; view = home();
        }
        current = id; store.put("last", id);
        resumeButton();
        nav.select(entry.equals("media") ? id : entry);
        show(view);
    }
    /** Shows something inside the current area (a book, a note…), with a short fade and rise. */
    void show(Node view) {
        content.getChildren().setAll(view);
        if (getParameters() != null && getParameters().getNamed().containsKey("screenshots")) return;
        view.setOpacity(0); view.setTranslateY(10);
        javafx.animation.FadeTransition fade = new javafx.animation.FadeTransition(javafx.util.Duration.millis(170), view); fade.setToValue(1);
        javafx.animation.TranslateTransition rise = new javafx.animation.TranslateTransition(javafx.util.Duration.millis(220), view); rise.setToY(0); rise.setInterpolator(javafx.animation.Interpolator.EASE_OUT);
        new javafx.animation.ParallelTransition(fade, rise).play();
    }

    Node home() {
        VBox page = DeskUi.page();
        page.getChildren().add(DeskUi.title(greeting()));
        // 5.71: "Continuar onde parou", as on the phone: the last book, its cover and where it stopped
        Object[] last = reader.openView != null ? null : reader.last();
        if (reader.openView != null || last != null) {
            java.io.File f = reader.openView != null ? reader.openFile : new java.io.File(last[0] + ""); String title = reader.openView != null ? reader.openTitle : last[1] + "";
            String where = reader.openView != null ? (reader.openWhere == null ? "" : reader.openWhere.getText()) : DeskReader.where(last);
            Button go = DeskUi.button(reader.openView != null ? "Voltar à leitura" : "Continuar a ler", true, () -> { if (reader.openView != null) { reader.inBook = true; open("reader"); } else { selectNav("reader"); reader.open(f); } }); go.setGraphic(DeskUi.icon("book", 18));
            Label what = DeskUi.heading(title); what.setWrapText(false); what.setMinWidth(0); HBox.setHgrow(what, Priority.ALWAYS);
            VBox words = new VBox(2, DeskUi.muted("Continuar onde parou" + (where.isEmpty() ? "" : " · " + where)), what); words.setMinWidth(0); HBox.setHgrow(words, Priority.ALWAYS);
            HBox banner = new HBox(14, f == null ? new Region() : DeskCovers.view(f, title, 44), words, go); banner.setAlignment(Pos.CENTER_LEFT); banner.getStyleClass().addAll("card", "resume-card"); banner.setPadding(new Insets(10, 14, 10, 10));
            page.getChildren().add(banner);
        }
        GridPane grid = new GridPane(); grid.setHgap(14); grid.setVgap(14);
        Object[][] tiles = {
            {"book", "Bíblia", "Ler, procurar passagens e importar Bíblias", "bible"},
            {"study", "Estudo bíblico", "Plano de leitura, sequência e versículos para decorar", "study"},
            {"game", "Jogo da Bíblia", "Quatro níveis, 60 s por pergunta, recordes", "game"},
            {"course", "Estudos", "Disciplinas, cartões, perguntas, tarefas e Seeky IA", "studies"},
            {"sparkle", "Seeky IA", "Perguntar a vários livros, resumir um livro inteiro, plano de estudo", "ai"},
            {"note", "Bloco de notas", "Texto rico, tarefas, passagens, Word, PDF e Seeky IA", "notes"},
            {"reader", "Livros", "PDF, EPUB, Word, TXT e outros formatos", "reader"},
            {"folder", "Ficheiros", "Explorar discos, procurar e organizar", "files"},
            {"music", "Música", "Faixas, álbuns, artistas, anos e mais ouvidas", "music"},
            {"video", "Vídeos", "Pastas, vistos recentemente e favoritos", "videos"},
            {"timer", "Foco", "Pomodoro por disciplina e tempo de estudo da semana", "focus"},
            {"marker", "Marcações", "Tudo o que realçou nos livros, com as suas notas", "marks"},
            {"settings", "Definições", "Tema, IA, voz e actualizações", "settings"}};
        List<Node> cells = new ArrayList<>();
        for (Object[] t : tiles) { Node tile = DeskUi.tile((String) t[0], (String) t[1], (String) t[2], () -> open((String) t[3])); GridPane.setHgrow(tile, Priority.ALWAYS); ((Region) tile).setMaxWidth(Double.MAX_VALUE); cells.add(tile); }
        DeskUi.responsive(grid, cells, 300);
        page.getChildren().add(grid);
        VBox today = study.todayCard(); if (today != null) page.getChildren().add(today);
        VBox recent = reader.recentCard(); if (recent != null) page.getChildren().add(recent);
        return DeskUi.scroll(page);
    }
    String greeting() { int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY); return h < 12 ? "Bom dia" : h < 19 ? "Boa tarde" : "Boa noite"; }

    // ---- threads and messages ----
    interface Job<T> { T call() throws Exception; }
    /** Runs work off the window and shows the result (or the error) back on it. */
    <T> void run(String what, Job<T> job, Consumer<T> done) {
        if (what != null) { busy++; status(what); }
        worker.execute(() -> {
            try { T v = job.call(); Platform.runLater(() -> { if (what != null) idle(); if (done != null) done.accept(v); }); }
            catch (Throwable e) { String m = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage(); Platform.runLater(() -> { if (what != null) idle(); DeskUi.info("Não foi possível concluir", m); }); }
        });
    }
    void idle() { busy = Math.max(0, busy - 1); if (busy == 0) hide(600); }
    /** A short notice in the corner; it fades away by itself (stays while work is running). */
    void status(String text) {
        if (!Platform.isFxApplicationThread()) { Platform.runLater(() -> status(text)); return; }
        if (text == null || text.trim().isEmpty()) { hide(0); return; }
        status.setText(text); status.setVisible(true);
        javafx.animation.FadeTransition in = new javafx.animation.FadeTransition(javafx.util.Duration.millis(150), status); in.setToValue(1); in.play();
        if (busy == 0) hide(3200); else if (hideStatus != null) hideStatus.stop();
    }
    void hide(int after) {
        if (hideStatus != null) hideStatus.stop();
        hideStatus = new javafx.animation.PauseTransition(javafx.util.Duration.millis(after));
        hideStatus.setOnFinished(e -> { javafx.animation.FadeTransition out = new javafx.animation.FadeTransition(javafx.util.Duration.millis(250), status); out.setToValue(0); out.setOnFinished(x -> { if (status.getOpacity() == 0) status.setVisible(false); }); out.play(); });
        hideStatus.play();
    }
    /** Applies a theme by name (Seeky escuro/claro, the phone's themes or Horário) and remembers it. */
    void theme(String name) {
        DeskThemes.current = DeskThemes.find(name);
        root.getStyleClass().removeAll("dark", "light"); root.getStyleClass().add(DeskThemes.current.light ? "light" : "dark");
        root.setStyle(DeskThemes.current.css()); store.put("theme", name); if (media != null) media.screen.theme();
    }
}
