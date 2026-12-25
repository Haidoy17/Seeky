package mz.bam.seeky.android;

import javafx.animation.*;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.util.Duration;

/**
 * 5.87 · «Vidro líquido» no computador, igual ao telemóvel: uma lente de vidro atrás do separador escolhido que,
 * ao mudar, desliza até ao novo e estica-se como uma gota (a borda da frente vai à frente com um pequeno ressalto,
 * a de trás segue mais devagar) e fica mais fina e transparente a meio do caminho.
 */
final class DeskGlass {
    private DeskGlass() {}

    /** Mola da borda da frente: passa um pouco do sítio e volta (a mesma curva do Android). */
    static final Interpolator LEAD = new Interpolator() { @Override protected double curve(double t) { double u = t - 1; return 1 + u * u * (2.4 * u + 1.4); } };
    static final Interpolator TRAIL = new Interpolator() { @Override protected double curve(double t) { t = Math.max(0, Math.min(1, (t - .12) / .88)); return t * t * (3 - 2 * t); } };

    /** A lente de uma barra (vertical ou horizontal). Fica atrás dos botões: é o primeiro filho do contentor. */
    static final class Lens {
        final Region view = new Region();
        final boolean vertical;
        final DoubleProperty a = new SimpleDoubleProperty(), b = new SimpleDoubleProperty(), squeeze = new SimpleDoubleProperty();
        double cross, crossSize;
        Timeline travel;
        boolean placed;

        Lens(Pane parent, boolean vertical) {
            this.vertical = vertical;
            view.getStyleClass().add("glass-lens");
            view.setManaged(false);
            view.setMouseTransparent(true);
            view.setVisible(false);
            parent.getChildren().add(0, view);
            a.addListener(o -> place()); b.addListener(o -> place()); squeeze.addListener(o -> place());
        }

        void place() {
            double start = Math.min(a.get(), b.get() - 12), end = b.get(), s = squeeze.get();
            if (vertical) view.resizeRelocate(cross + s, start, Math.max(0, crossSize - 2 * s), Math.max(0, end - start));
            else view.resizeRelocate(start, cross + s, Math.max(0, end - start), Math.max(0, crossSize - 2 * s));
            view.setOpacity(1 - s / Math.max(1, crossSize) * 2.2);
        }

        /** Move a lente para o nó (um botão do mesmo contentor); sem animação na primeira vez. */
        void moveTo(Node target, boolean animate) {
            if (target == null) { view.setVisible(false); return; }
            Bounds t = target.getBoundsInParent();
            if (t.getWidth() <= 0 || t.getHeight() <= 0) { javafx.application.Platform.runLater(() -> { Bounds again = target.getBoundsInParent(); if (again.getWidth() > 0) moveTo(target, false); }); return; }
            double to0 = vertical ? t.getMinY() : t.getMinX(), to1 = vertical ? t.getMaxY() : t.getMaxX();
            cross = vertical ? t.getMinX() : t.getMinY();
            crossSize = vertical ? t.getWidth() : t.getHeight();
            view.setVisible(true);
            if (travel != null) travel.stop();
            if (!placed || !animate) { placed = true; a.set(to0); b.set(to1); squeeze.set(0); return; }
            boolean forward = to0 > a.get();
            Interpolator front = LEAD, back = TRAIL;
            double d = 480;
            travel = new Timeline(
                new KeyFrame(Duration.ZERO, new KeyValue(squeeze, 0)),
                new KeyFrame(Duration.millis(d * .5), new KeyValue(squeeze, Math.min(4, crossSize * .1), Interpolator.EASE_OUT)),
                new KeyFrame(Duration.millis(d), new KeyValue(a, to0, forward ? back : front), new KeyValue(b, to1, forward ? front : back), new KeyValue(squeeze, 0, Interpolator.EASE_IN)));
            travel.play();
        }
    }

    /** Separadores que voltam a ser construídos a cada escolha: a lente parte do anterior desta barra. */
    static final java.util.Map<String, Integer> lastOf = new java.util.HashMap<>();
    /** Põe uma lente de vidro atrás dos botões do contentor e fá-la deslizar do separador anterior para o escolhido. */
    static void tabs(Pane box, String key, java.util.List<? extends Node> buttons, int selected) {
        box.getStyleClass().add("glass-tabs");
        Lens lens = new Lens(box, box instanceof javafx.scene.layout.VBox);
        int from = lastOf.getOrDefault(key, -1);
        lastOf.put(key, selected);
        if (selected < 0 || selected >= buttons.size()) return;
        javafx.beans.InvalidationListener[] once = new javafx.beans.InvalidationListener[1];
        once[0] = o -> {
            if (buttons.get(selected).getBoundsInParent().getWidth() <= 0) return;
            box.layoutBoundsProperty().removeListener(once[0]);
            javafx.application.Platform.runLater(() -> {
                if (from >= 0 && from < buttons.size() && from != selected) { lens.moveTo(buttons.get(from), false); lens.moveTo(buttons.get(selected), true); }
                else lens.moveTo(buttons.get(selected), false);
            });
        };
        box.layoutBoundsProperty().addListener(once[0]);
    }
}
