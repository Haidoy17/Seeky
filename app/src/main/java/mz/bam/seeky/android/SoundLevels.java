package mz.bam.seeky.android;

import android.content.Context;
import android.content.pm.PackageManager;
import android.media.audiofx.Visualizer;

/**
 * 5.101 · A força do som em cada banda do equalizador, para as barras que acompanham a batida. O Android só a dá com
 * a autorização do microfone; nada é gravado e o microfone não é aberto: lê-se a música que o próprio Seeky toca.
 */
final class SoundLevels {
    private Visualizer eye;
    private byte[] fft;
    /** 0–1 por banda: sobe com a batida e cai devagar. */
    final float[] bars = new float[10];

    static boolean allowed(Context c) { return c.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED; }

    boolean start(Context c, int session) {
        stop();
        if (session <= 0 || !allowed(c)) return false;
        try {
            eye = new Visualizer(session);
            eye.setEnabled(false);
            eye.setCaptureSize(Math.min(2048, Visualizer.getCaptureSizeRange()[1]));
            fft = new byte[eye.getCaptureSize()];
            eye.setEnabled(true);
            return true;
        } catch (Throwable e) { stop(); return false; }
    }

    boolean running() { return eye != null; }

    /** Lê o som deste instante; false quando já não há nada para mostrar. */
    boolean read() {
        if (eye == null) return false;
        float[] now = new float[10];
        try { if (eye.getFft(fft) == Visualizer.SUCCESS) levels(fft, eye.getSamplingRate() / 1000, now); } catch (Throwable e) { stop(); return false; }
        for (int i = 0; i < 10; i++) bars[i] = follow(bars[i], now[i]);
        return true;
    }

    static float follow(float shown, float now) { return now > shown ? shown + (now - shown) * .7f : Math.max(now, shown - .045f); }

    /** Pico de cada banda no espectro do Visualizer (pares real/imaginário de 8 bits), de −42 dB a 0 dB → 0 a 1. */
    static void levels(byte[] fft, int hertz, float[] out) {
        int n = fft.length;
        for (int band = 0; band < 10; band++) {
            float low = band == 0 ? 20 : AudioEffects.cutoff(band - 1), high = AudioEffects.cutoff(band);
            int from = Math.max(1, Math.round(low * n / hertz)), to = Math.min(n / 2 - 1, Math.max(from, Math.round(high * n / hertz) - 1));
            double peak = 0;
            for (int k = from; k <= to; k++) peak = Math.max(peak, Math.hypot(fft[2 * k], fft[2 * k + 1]));
            out[band] = peak < 1 ? 0 : (float) Math.max(0, Math.min(1, 1 + 20 * Math.log10(peak / 128) / 42));
        }
    }

    void stop() {
        if (eye != null) try { eye.setEnabled(false); eye.release(); } catch (Throwable ignored) {}
        eye = null;
        java.util.Arrays.fill(bars, 0);
    }
}
