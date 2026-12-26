package mz.bam.seeky.android;

import javafx.scene.Node;
import javafx.scene.control.TextField;

/** 5.92: campo de pesquisa sem moldura, com a lupa e um fio por baixo (como no telemóvel). */
final class DeskSearch extends TextField {
    final Node glass = DeskUi.icon("search", 18);
    DeskSearch() { this(""); }
    DeskSearch(String text) {
        super(text); getStyleClass().add("search-line"); glass.setManaged(false); glass.setMouseTransparent(true);
        skinProperty().addListener((o, a, b) -> { if (b != null && !getChildren().contains(glass)) getChildren().add(glass); });
    }
    @Override protected void layoutChildren() { super.layoutChildren(); glass.resizeRelocate(6, Math.round((getHeight() - 18) / 2), 18, 18); }
}
