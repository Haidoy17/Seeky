package mz.bam.seeky.android;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 5.103 · A curva do equalizador, igual no telemóvel e no computador: as dez bandas, as curvas prontas, os graves e
 * agudos e a linha suave que passa por todas elas. {@link AudioEffects} leva-a ao som do Android.
 */
class EqCurve {
    static final int[] FREQ = {31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000};
    static final String[] LABELS = {"31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k"};
    static final float MAX_DB = 15f;
    static final float[] BASS_WEIGHT = {1f, .85f, .55f, .2f, 0, 0, 0, 0, 0, 0}, TREBLE_WEIGHT = {0, 0, 0, 0, 0, 0, .2f, .55f, .85f, 1f};
    static final Map<String, float[]> PRESETS = new LinkedHashMap<>();
    static {
        PRESETS.put("Plano", new float[]{0, 0, 0, 0, 0, 0, 0, 0, 0, 0});
        PRESETS.put("Graves", new float[]{6, 5, 4, 2, 0, 0, 0, 0, 0, 0});
        PRESETS.put("Graves extremos", new float[]{9, 8, 6, 3, 1, 0, 0, 0, 0, 0});
        PRESETS.put("Agudos", new float[]{0, 0, 0, 0, 0, 1, 2, 4, 5, 6});
        PRESETS.put("Rock", new float[]{5, 4, 3, 1, -1, -1, 1, 3, 4, 5});
        PRESETS.put("Pop", new float[]{-1, 0, 2, 4, 5, 4, 2, 0, -1, -1});
        PRESETS.put("Jazz", new float[]{4, 3, 1, 2, -2, -2, 0, 1, 3, 4});
        PRESETS.put("Clássica", new float[]{5, 4, 3, 2, -1, -1, 0, 2, 3, 4});
        PRESETS.put("Gospel", new float[]{3, 3, 2, 0, 1, 3, 3, 2, 2, 2});
        PRESETS.put("Vocal", new float[]{-2, -3, -2, 1, 4, 5, 4, 2, 0, -1});
        PRESETS.put("Voz falada", new float[]{-5, -4, -1, 2, 4, 5, 4, 2, -1, -3});
        PRESETS.put("Electrónica", new float[]{6, 5, 1, 0, -2, 2, 1, 1, 5, 6});
        PRESETS.put("Hip-hop", new float[]{5, 5, 2, 3, -1, -1, 1, -1, 2, 3});
        PRESETS.put("Kizomba", new float[]{6, 5, 3, 1, 0, 1, 2, 2, 3, 3});
        PRESETS.put("Marrabenta", new float[]{3, 4, 3, 1, 0, 2, 3, 4, 3, 2});
        PRESETS.put("Amapiano", new float[]{7, 7, 4, 0, -1, 0, 1, 2, 4, 4});
        PRESETS.put("Acústico", new float[]{4, 4, 3, 1, 2, 2, 3, 3, 2, 1});
    }

    static final class Settings {
        boolean enabled = true, limiter = true, level = true;
        float[] gains = new float[10];
        float preamp, treble;
        int bass, virtualizer, boost, balance;
        String preset = "Plano";
    }

    /** Graves de 0–100 → até +12 dB nas bandas baixas. */
    static float bassDb(int bass) { return bass * .12f; }

    /** Ganhos efectivos de cada banda (curva + graves + agudos), limitados a ±15 dB. */
    static float[] effective(Settings s) {
        float[] out = new float[10];
        float b = bassDb(s.bass);
        for (int i = 0; i < 10; i++) out[i] = Math.max(-MAX_DB, Math.min(MAX_DB, s.gains[i] + b * BASS_WEIGHT[i] + s.treble * TREBLE_WEIGHT[i]));
        return out;
    }

    /**
     * Resposta (dB) numa frequência: curva suave que passa em todas as bandas e nunca sobe nem desce para lá delas
     * (Fritsch–Carlson). É a que se desenha e a que se ouve.
     */
    static float response(float[] g, float freq) {
        if (freq <= FREQ[0]) return g[0];
        if (freq >= FREQ[9]) return g[9];
        int i = 0;
        while (freq > FREQ[i + 1]) i++;
        double a = Math.log(FREQ[i]), t = (Math.log(freq) - a) / (Math.log(FREQ[i + 1]) - a), t2 = t * t, t3 = t2 * t;
        return (float) ((2 * t3 - 3 * t2 + 1) * g[i] + (t3 - 2 * t2 + t) * slope(g, i) + (3 * t2 - 2 * t3) * g[i + 1] + (t3 - t2) * slope(g, i + 1));
    }

    private static double slope(float[] g, int i) {
        if (i == 0 || i == 9) return 0;
        double before = g[i] - g[i - 1], after = g[i + 1] - g[i];
        return before * after <= 0 ? 0 : 2 * before * after / (before + after);
    }

    /**
     * Quanto o nível desce (dB, 0 ou menos) para dar espaço ao que foi reforçado. Não desce tudo: a música raramente
     * está no máximo em todas as bandas ao mesmo tempo, e o limitador trata do resto.
     */
    static float room(Settings s) {
        if (!s.level) return 0;
        float top = 0;
        for (float g : effective(s)) top = Math.max(top, g);
        return -.6f * top;
    }
}
