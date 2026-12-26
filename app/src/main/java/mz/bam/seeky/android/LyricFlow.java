package mz.bam.seeky.android;

import java.util.*;

/**
 * 5.91 · Letras sem tempos (copiadas da internet) também acompanham a música: o ritmo é calculado pela duração da faixa e
 * pelo tamanho de cada verso, com uma pausa entre estrofes. Cada verso que a pessoa acerta (toque) fica como ponto fixo e
 * o resto distribui-se entre os pontos.
 */
final class LyricFlow {
    final List<String> lines = new ArrayList<>();
    final List<Double> at = new ArrayList<>();
    double total;
    final TreeMap<Integer, Long> anchors = new TreeMap<>();

    LyricFlow(String text, String title, String artist) {
        boolean gap = false;
        int seen = 0;
        for (String raw : text.split("\n")) {
            String line = raw.trim();
            if (line.isEmpty() || line.matches("\\[[^\\]]*\\]|\\([^)]*\\d+x?\\)")) { gap = true; continue; }
            if (seen++ < 3 && lines.isEmpty() && heading(line, title, artist)) { gap = false; continue; }
            if (gap && !lines.isEmpty()) total += 16;
            gap = false;
            lines.add(line);
            at.add(total);
            total += Math.max(8, line.length()) + 6;
        }
    }

    /** O nome da música ou do artista no topo não é cantado. */
    static boolean heading(String line, String title, String artist) {
        String l = plain(line), t = plain(title), a = plain(artist);
        return l.length() > 1 && (t.contains(l) && l.length() * 2 >= t.length() || a.contains(l) && l.length() * 2 >= a.length() || !t.isEmpty() && !a.isEmpty() && l.contains(t) && l.contains(a));
    }
    static String plain(String s) { return s == null ? "" : java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", " ").replaceAll("^\\d+ ", "").trim(); }

    /** Este verso está a ser cantado agora; pontos antigos que o contradigam saem. */
    void anchor(int line, long time) {
        if (line < 0 || line >= lines.size()) return;
        anchors.entrySet().removeIf(e -> e.getKey() == line || e.getKey() < line && e.getValue() >= time || e.getKey() > line && e.getValue() <= time);
        anchors.put(line, Math.max(0, time));
    }

    long[] times(long duration) {
        long[] out = new long[lines.size()];
        if (out.length == 0 || duration <= 0) return out;
        double start = Math.min(20000, duration * .06), end = duration * .94;
        TreeMap<Double, Double> points = new TreeMap<>();
        if (!anchors.isEmpty()) {
            start = Math.min(start, anchors.firstEntry().getValue() * .5);
            long last = anchors.lastEntry().getValue();
            if (end <= last) end = (last + Math.max(last, duration)) / 2d;
        }
        points.put(0d, start);
        points.put(total, end);
        for (Map.Entry<Integer, Long> e : anchors.entrySet()) points.put(at.get(e.getKey()), (double) e.getValue());
        for (int i = 0; i < out.length; i++) {
            Map.Entry<Double, Double> a = points.floorEntry(at.get(i)), b = points.higherEntry(at.get(i));
            out[i] = Math.round(b == null ? a.getValue() : a.getValue() + (b.getValue() - a.getValue()) * (at.get(i) - a.getKey()) / (b.getKey() - a.getKey()));
        }
        return out;
    }

    /** Verso em curso; −1 antes do primeiro. */
    static int current(long[] times, long position) { int i = -1; while (i + 1 < times.length && times[i + 1] <= position) i++; return i; }
    /** Quanto demora a cantar um verso: o tempo até ao seguinte, sem arrastar pelas pausas instrumentais. */
    static long length(long[] times, int i, int chars) { long own = Math.max(1400, chars * 130L); return i + 1 < times.length ? Math.max(300, Math.min(own, times[i + 1] - times[i])) : own; }

    String save() { StringBuilder s = new StringBuilder(String.valueOf(lines.hashCode())); for (Map.Entry<Integer, Long> e : anchors.entrySet()) s.append(',').append(e.getKey()).append(':').append(e.getValue()); return s.toString(); }
    /** Só serve para a mesma letra: se o texto mudou, os pontos antigos são ignorados. */
    void restore(String saved) {
        if (saved == null) return;
        String[] parts = saved.split(",");
        if (!parts[0].equals(String.valueOf(lines.hashCode()))) return;
        try { for (int i = 1; i < parts.length; i++) { String[] p = parts[i].split(":"); anchor(Integer.parseInt(p[0]), Long.parseLong(p[1])); } } catch (RuntimeException e) { anchors.clear(); }
    }
}
