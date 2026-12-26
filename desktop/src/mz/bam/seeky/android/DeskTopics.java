package mz.bam.seeky.android;

import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import java.util.*;

/**
 * 5.80 · Temas bíblicos on the computer: the subjects on the left (search, A to Z) and, on the right, every passage
 * of the subject chosen, with its words from the Bible imported (same subjects and passages as on the phone).
 */
final class DeskTopics {
    final DeskMain d;
    String query = ""; BibleTopics.Topic chosen; boolean bibleOrder;
    DeskTopics(DeskMain d) { this.d = d; }

    Node view() {
        if (chosen == null) { BibleTopics.Topic last = BibleTopics.named(d.store.get("topic_last", "Agradecimento")); chosen = last != null ? last : BibleTopics.all().get(0); }
        Button back = DeskUi.iconButton("back", "Voltar ao Estudo bíblico", () -> d.open("study"));
        VBox page = DeskUi.page(DeskUi.row(back, DeskUi.title("Temas bíblicos"), DeskUi.grow(), DeskUi.muted(BibleTopics.all().size() + " temas · as palavras vêm da Bíblia importada")));
        TextField search = new DeskSearch(query); search.setPromptText("Procurar tema (ex.: perdão, ansiedade)");
        ListView<BibleTopics.Topic> list = new ListView<>(); list.getStyleClass().add("library-list"); VBox.setVgrow(list, Priority.ALWAYS);
        list.setCellFactory(v -> new ListCell<BibleTopics.Topic>() {
            @Override protected void updateItem(BibleTopics.Topic t, boolean empty) {
                super.updateItem(t, empty); setText(null); getStyleClass().remove("track-cell");
                if (empty || t == null) { setGraphic(null); return; }
                Label badge = new Label(t.initials()); badge.getStyleClass().add("topic-badge"); badge.setMinSize(40, 40); badge.setMaxSize(40, 40); badge.setAlignment(Pos.CENTER);
                Label name = DeskUi.heading(t.name); name.setStyle("-fx-font-size: 14.5px;"); name.setWrapText(false);
                VBox words = new VBox(1, name, DeskUi.muted(t.refs.size() + " passagens")); words.setMinWidth(0);
                HBox row = new HBox(12, badge, words); row.setAlignment(Pos.CENTER_LEFT); setGraphic(row); getStyleClass().add("track-cell");
            }
        });
        list.setPlaceholder(DeskUi.muted("Nenhum tema com esse nome."));
        Runnable fill = () -> { List<BibleTopics.Topic> found = BibleTopics.search(query); list.setItems(FXCollections.observableArrayList(found)); if (found.contains(chosen)) list.getSelectionModel().select(chosen); };
        VBox right = new VBox(12); right.setPadding(new Insets(0, 4, 12, 4));
        ScrollPane scroll = DeskUi.scroll(right); HBox.setHgrow(scroll, Priority.ALWAYS);
        list.getSelectionModel().selectedItemProperty().addListener((o, a, t) -> { if (t != null && t != chosen) { chosen = t; d.store.put("topic_last", t.name); show(right, scroll); } });
        search.textProperty().addListener((o, a, b) -> { query = b.trim(); fill.run(); });
        VBox left = new VBox(10, search, list); left.setPrefWidth(300); left.setMinWidth(260); left.setMaxWidth(320);
        HBox body = new HBox(18, left, scroll); VBox.setVgrow(body, Priority.ALWAYS); body.setMinHeight(520);
        page.getChildren().add(body);
        fill.run(); show(right, scroll);
        return page;
    }
    /** The subject on the right: title, order, copy, then one card per passage (words read in the background). */
    void show(VBox right, ScrollPane scroll) {
        BibleTopics.Topic t = chosen; List<BibleReferences.Reference> refs = BibleTopics.passages(t, bibleOrder);
        List<String[]> loaded = new ArrayList<>();
        ToggleButton order = new ToggleButton(bibleOrder ? "Ordem bíblica" : "Mais directas primeiro"); order.getStyleClass().addAll("chip", "small"); order.setSelected(false);
        order.setOnAction(e -> { bibleOrder = !bibleOrder; show(right, scroll); });
        Button copyAll = DeskUi.button("Copiar tudo", false, () -> { if (!loaded.isEmpty()) { DeskBible.copy(BibleTopics.shareText(t, loaded)); d.status("Tema copiado: " + t.name + "."); } });
        Label title = DeskUi.title(t.name);
        right.getChildren().setAll(DeskUi.row(title, DeskUi.grow(), order, copyAll), DeskUi.muted(refs.size() + " passagens · A abrir…"));
        scroll.setVvalue(0);
        d.worker.execute(() -> {
            List<String> texts = new ArrayList<>(); for (BibleReferences.Reference r : refs) texts.add(DeskFindPassage.text(d, r));
            long bible = d.store.bible(); String version = ""; try { if (bible > 0) { List<Object[]> v = d.store.rows("SELECT title FROM bibles WHERE id=?", bible); if (!v.isEmpty()) version = v.get(0)[0] + ""; } } catch (Exception ignored) {}
            final String ver = version;
            javafx.application.Platform.runLater(() -> {
                if (chosen != t) return;
                for (int i = 0; i < refs.size(); i++) loaded.add(new String[]{refs.get(i).title, texts.get(i)});
                List<Node> cards = new ArrayList<>();
                cards.add(right.getChildren().get(0));
                cards.add(DeskUi.muted(refs.size() + " passagens" + (ver.isEmpty() ? "" : " · " + ver)));
                if (bible == 0) cards.add(DeskUi.card(DeskUi.heading("Sem Bíblia importada"), DeskUi.text("Vê só as referências. Importe uma Bíblia na Bíblia para ler aqui as palavras de cada passagem."), DeskUi.row(DeskUi.button("Ir para a Bíblia", true, () -> d.open("bible")))));
                for (int i = 0; i < refs.size(); i++) cards.add(card(refs.get(i), texts.get(i)));
                right.getChildren().setAll(cards);
            });
        });
    }
    Node card(BibleReferences.Reference ref, String words) {
        Label head = new Label(ref.title); head.getStyleClass().add("topic-ref");
        VBox card = DeskUi.card(head); card.getStyleClass().add("topic-card");
        if (!words.isEmpty()) { Label w = new Label(words); w.getStyleClass().add("topic-text"); w.setWrapText(true); card.getChildren().add(w); }
        else card.getChildren().add(DeskUi.muted("Clique em Abrir para ver a passagem."));
        Button open = DeskUi.button("Abrir", false, () -> DeskPassage.show(d, ref)); open.setGraphic(DeskUi.icon("book", 16));
        HBox actions = DeskUi.row(DeskUi.grow(), open);
        if (!words.isEmpty()) {
            Button learn = DeskUi.button("Decorar", false, () -> { d.study.addCard(ref.title, words); d.status("Cartão criado: " + ref.title + "."); });
            Button copy = DeskUi.button("Copiar", false, () -> { DeskBible.copy(ref.title + "\n" + words); d.status("Copiado: " + ref.title + "."); });
            actions.getChildren().addAll(learn, copy);
        }
        card.getChildren().add(actions);
        return card;
    }
}
