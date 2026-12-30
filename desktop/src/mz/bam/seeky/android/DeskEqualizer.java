package mz.bam.seeky.android;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.canvas.*;
import javafx.scene.control.*;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.*;
import javafx.scene.media.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.*;
import javafx.scene.text.*;
import java.util.*;

/**
 * 5.103 · Equalizador do computador com as mesmas curvas do telemóvel ({@link EqCurve}): dez pontos que se arrastam numa
 * linha suave, com o som da música a mexer por trás. O leitor do Java aceita de −24 a +12 dB por banda.
 */
final class DeskEqualizer {
    static final float TOP = 12;
    final DeskMedia m; final EqCurve.Settings s = new EqCurve.Settings(); final Region view; final Graph graph = new Graph();
    final FlowPane presets = new FlowPane(6, 6); final CheckBox on = new CheckBox("Ligado"), level = new CheckBox("Evitar distorção"); final Slider bass = new Slider(0, 100, 0), treble = new Slider(-12, 12, 0), balance = new Slider(-100, 100, 0);
    boolean filling; DeskThemes.Theme theme = DeskArt.night(DeskThemes.current); final float[] heard = new float[40];

    DeskEqualizer(DeskMedia m) {
        this.m = m; read(); graph.setMinHeight(170); graph.setPrefHeight(230); VBox.setVgrow(graph, Priority.ALWAYS);
        ToggleGroup group = new ToggleGroup();
        for (String p : EqCurve.PRESETS.keySet()) { ToggleButton b = new ToggleButton(p); b.getStyleClass().addAll("chip", "small"); b.setToggleGroup(group); b.setUserData(p); b.setOnAction(e -> { float[] g = EqCurve.PRESETS.get(p); System.arraycopy(g, 0, s.gains, 0, 10); s.preset = p; s.enabled = true; changed(); }); presets.getChildren().add(b); }
        on.setOnAction(e -> { s.enabled = on.isSelected(); changed(); }); level.setOnAction(e -> { s.level = level.isSelected(); changed(); }); level.setTooltip(new Tooltip("Baixa um pouco o volume geral quando se reforçam bandas, para o som não estalar."));
        bass.valueProperty().addListener((o, a, b) -> { if (!filling) { s.bass = b.intValue(); changed(); } }); treble.valueProperty().addListener((o, a, b) -> { if (!filling) { s.treble = Math.round(b.floatValue() * 2) / 2f; changed(); } });
        balance.valueProperty().addListener((o, a, b) -> { if (!filling) { s.balance = Math.abs(b.intValue()) < 5 ? 0 : b.intValue(); changed(); } });
        for (Slider x : new Slider[]{bass, treble, balance}) DeskPlayer.track(x);
        HBox knobs = new HBox(22, knob("Graves", bass), knob("Agudos", treble), knob("Balanço", balance));
        VBox box = new VBox(12, DeskUi.row(on, level, DeskUi.grow(), DeskUi.button("Repor", false, () -> { Arrays.fill(s.gains, 0); s.bass = 0; s.treble = 0; s.balance = 0; s.preset = "Plano"; changed(); })), graph, presets, knobs); box.setPadding(new Insets(4, 4, 10, 4));
        ScrollPane scroll = new ScrollPane(box); scroll.setFitToWidth(true); scroll.setFitToHeight(true); scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER); scroll.getStyleClass().add("clear-scroll"); view = scroll; fill();
    }
    static VBox knob(String name, Slider s) { Label l = DeskUi.muted(name); s.setAccessibleText(name); VBox v = new VBox(4, l, s); HBox.setHgrow(v, Priority.ALWAYS); s.setMaxWidth(Double.MAX_VALUE); v.setMinWidth(70); v.setPrefWidth(120); return v; }

    void read() {
        s.enabled = "1".equals(m.d.store.get("eq_on", "0")); s.level = !"0".equals(m.d.store.get("eq_level", "1")); s.preset = m.d.store.get("eq_preset", "Plano");
        String[] g = m.d.store.get("eq_gains", "").split(","); if (g.length == 10) for (int i = 0; i < 10; i++) try { s.gains[i] = limit(Float.parseFloat(g[i])); } catch (NumberFormatException ignored) {}
        s.bass = number("eq_bass", 0, 100); s.treble = number("eq_treble", -24, 24) / 2f; s.balance = number("eq_balance", -100, 100);
    }
    int number(String key, int lo, int hi) { try { return Math.max(lo, Math.min(hi, Integer.parseInt(m.d.store.get(key, "0")))); } catch (NumberFormatException e) { return 0; } }
    static float limit(float v) { return Math.max(-TOP, Math.min(TOP, v)); }
    final javafx.animation.PauseTransition save = new javafx.animation.PauseTransition(javafx.util.Duration.millis(400));
    void changed() {
        fill(); apply(m.player);
        save.setOnFinished(e -> { DeskStore st = m.d.store; StringJoiner g = new StringJoiner(","); for (float v : s.gains) g.add("" + v); st.put("eq_on", s.enabled ? "1" : "0"); st.put("eq_level", s.level ? "1" : "0"); st.put("eq_preset", s.preset); st.put("eq_gains", g.toString()); st.put("eq_bass", "" + s.bass); st.put("eq_treble", "" + Math.round(s.treble * 2)); st.put("eq_balance", "" + s.balance); });
        save.playFromStart();
    }
    void fill() {
        filling = true; on.setSelected(s.enabled); level.setSelected(s.level); bass.setValue(s.bass); treble.setValue(s.treble); balance.setValue(s.balance);
        for (Node n : presets.getChildren()) ((ToggleButton) n).setSelected(s.preset.equals(n.getUserData())); filling = false; graph.draw();
    }
    /** Ganhos que o leitor recebe: a curva com graves e agudos, dentro do que ele aceita. */
    static float[] gains(EqCurve.Settings s) { float[] g = EqCurve.effective(s); for (int i = 0; i < 10; i++) g[i] = s.enabled ? limit(g[i]) : 0; return g; }
    /** Quanto o volume baixa para dar espaço ao reforço (1 = nada). */
    static double room(EqCurve.Settings s) { return s.enabled ? Math.pow(10, EqCurve.room(s) / 20) : 1; }
    void apply(MediaPlayer p) {
        if (p == null) return; m.applyVolume(); p.setBalance(s.enabled ? s.balance / 100.0 : 0);
        AudioEqualizer eq = p.getAudioEqualizer(); float[] g = gains(s); List<EqualizerBand> bands = eq.getBands();
        if (bands.size() != 10 || bands.get(0).getCenterFrequency() != EqCurve.FREQ[0]) { bands.clear(); for (int i = 0; i < 10; i++) bands.add(new EqualizerBand(EqCurve.FREQ[i], EqCurve.FREQ[i] * .7, g[i])); }
        else for (int i = 0; i < 10; i++) bands.get(i).setGain(g[i]);
        eq.setEnabled(s.enabled);
    }
    /** As barras do som só são pedidas ao leitor enquanto o equalizador está à vista. */
    void listen(boolean shown) {
        MediaPlayer p = m.player; if (p == null) return; if (!shown) { p.setAudioSpectrumListener(null); Arrays.fill(heard, 0); return; }
        p.setAudioSpectrumNumBands(256); p.setAudioSpectrumInterval(.06);
        p.setAudioSpectrumListener((at, length, magnitudes, phases) -> { hear(magnitudes, p.getAudioSpectrumThreshold()); graph.draw(); });
    }
    void hear(float[] magnitudes, int floor) {
        for (int i = 0; i < heard.length; i++) {
            double lo = 31 * Math.pow(16000 / 31.0, i / (double) heard.length), hi = 31 * Math.pow(16000 / 31.0, (i + 1) / (double) heard.length); int a = Math.min(magnitudes.length - 1, (int) (lo / 22050 * magnitudes.length)), b = Math.max(a + 1, Math.min(magnitudes.length, (int) Math.ceil(hi / 22050 * magnitudes.length)));
            float top = floor; for (int k = a; k < b; k++) top = Math.max(top, magnitudes[k]); float v = Math.max(0, Math.min(1, (top - floor) / -floor)); heard[i] = v > heard[i] ? v : heard[i] * .82f + v * .18f;
        }
    }

    /** A curva: arrastar um ponto muda a banda; duplo clique repõe; com o teclado, setas. */
    final class Graph extends Region {
        final Canvas canvas = new Canvas(); int held = -1, focus = 4;
        Graph() {
            getChildren().add(canvas); setFocusTraversable(true); setAccessibleText("Curva do equalizador: setas para os lados escolhem a banda, para cima e para baixo mudam o ganho"); getStyleClass().add("eq-graph");
            setOnMousePressed(e -> { requestFocus(); held = nearest(e.getX()); focus = held; if (e.getClickCount() == 2) { set(held, 0); held = -1; } else set(held, value(e.getY()) - extra(held)); });
            setOnMouseDragged(e -> { if (held >= 0) set(held, value(e.getY()) - extra(held)); }); setOnMouseReleased(e -> { held = -1; draw(); }); focusedProperty().addListener(o -> draw());
            setOnKeyPressed(e -> { KeyCode k = e.getCode(); if (k == KeyCode.LEFT) focus = Math.max(0, focus - 1); else if (k == KeyCode.RIGHT) focus = Math.min(9, focus + 1); else if (k == KeyCode.UP) set(focus, s.gains[focus] + .5f); else if (k == KeyCode.DOWN) set(focus, s.gains[focus] - .5f); else return; e.consume(); draw(); });
        }
        @Override protected void layoutChildren() { canvas.setWidth(getWidth()); canvas.setHeight(getHeight()); draw(); }
        static final double L = 34, R = 16, T = 24, B = 24;
        double x(int band) { return L + (getWidth() - L - R) * band / 9.0; }
        double y(double db) { return T + (getHeight() - T - B) * (1 - (db + TOP) / (2 * TOP)); }
        float value(double y) { return (float) ((1 - (y - T) / (getHeight() - T - B)) * 2 * TOP - TOP); }
        /** O que os graves e os agudos já somam nesta banda (o ponto mostra a soma). */
        float extra(int i) { return EqCurve.bassDb(s.bass) * EqCurve.BASS_WEIGHT[i] + s.treble * EqCurve.TREBLE_WEIGHT[i]; }
        int nearest(double x) { return (int) Math.max(0, Math.min(9, Math.round((x - L) / (getWidth() - L - R) * 9))); }
        void set(int band, float db) { float v = limit(Math.round(db * 2) / 2f); if (Math.abs(v) < .5f) v = 0; s.gains[band] = v; s.preset = ""; for (Map.Entry<String, float[]> p : EqCurve.PRESETS.entrySet()) if (Arrays.equals(p.getValue(), s.gains)) s.preset = p.getKey(); s.enabled = true; changed(); }
        void draw() {
            double w = getWidth(), h = getHeight(); if (w < 80 || h < 60) return; GraphicsContext g = canvas.getGraphicsContext2D(); g.clearRect(0, 0, w, h);
            Color accent = DeskArt.color(theme.accent), ink = DeskArt.color(theme.ink), muted = DeskArt.color(theme.muted); g.setFont(Font.font(11)); g.setTextBaseline(javafx.geometry.VPos.CENTER);
            for (int db = -12; db <= 12; db += 6) { double y = y(db); g.setStroke(ink.deriveColor(0, 1, 1, db == 0 ? .28 : .10)); g.setLineWidth(1); g.strokeLine(L, Math.round(y) + .5, w - R, Math.round(y) + .5); g.setFill(muted); g.setTextAlign(TextAlignment.RIGHT); g.fillText((db > 0 ? "+" : "") + db, L - 8, y); }
            double base = h - B, step = (w - L - R) / heard.length; g.setFill(accent.deriveColor(0, 1, 1, .22)); for (int i = 0; i < heard.length; i++) { double tall = heard[i] * (base - T); if (tall > 1) g.fillRoundRect(L + i * step + 1, base - tall, step - 2, tall, 3, 3); }
            float[] all = gains(s); double alpha = s.enabled ? 1 : .4; int n = 120; double[] xs = new double[n + 3], ys = new double[n + 3];
            for (int i = 0; i <= n; i++) { double t = i / (double) n; xs[i] = L + (w - L - R) * t; double at = t * 9; int k = (int) Math.min(8, at); ys[i] = y(EqCurve.response(all, (float) (EqCurve.FREQ[k] * Math.pow(EqCurve.FREQ[k + 1] / (double) EqCurve.FREQ[k], at - k)))); }
            xs[n + 1] = w - R; ys[n + 1] = y(0); xs[n + 2] = L; ys[n + 2] = y(0); g.setFill(accent.deriveColor(0, 1, 1, .16 * alpha)); g.fillPolygon(xs, ys, n + 3);
            g.setStroke(accent.deriveColor(0, 1, 1, alpha)); g.setLineWidth(2.6); g.setLineCap(StrokeLineCap.ROUND); g.setLineJoin(StrokeLineJoin.ROUND); g.strokePolyline(xs, ys, n + 1);
            for (int i = 0; i < 10; i++) {
                double x = x(i), y = y(all[i]), r = i == held ? 9 : 7; boolean near = i == held || isFocused() && i == focus;
                g.setFill(DeskArt.color(theme.bg)); g.fillOval(x - r - 2, y - r - 2, 2 * r + 4, 2 * r + 4); g.setFill((near ? ink : accent).deriveColor(0, 1, 1, s.enabled ? 1 : .6)); g.fillOval(x - r, y - r, 2 * r, 2 * r);
                g.setTextAlign(TextAlignment.CENTER); g.setFill(near ? ink : muted); g.fillText(EqCurve.LABELS[i], x, h - 9);
                if (all[i] != 0 || near) { g.setFill(ink.deriveColor(0, 1, 1, s.enabled ? .92 : .5)); g.fillText((all[i] > 0 ? "+" : "") + String.format(Locale.ROOT, all[i] == Math.rint(all[i]) ? "%.0f" : "%.1f", all[i]).replace('-', '−'), x, Math.max(10, y - 19)); }
            }
        }
    }
}
