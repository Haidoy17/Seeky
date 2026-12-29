package mz.bam.seeky.android;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.text.Layout;
import android.view.animation.DecelerateInterpolator;
import android.widget.TextView;

/** 5.91 · Um verso da letra, sem fundo: apagado enquanto espera, acende da esquerda para a direita enquanto é cantado e esbate-se quando o seguinte entra. */
final class LyricLine extends TextView {
    static final float REST = .9f;
    final int ink;
    final Matrix place = new Matrix();
    float dim = .3f, glow, from, rate;
    long base;
    boolean current;
    ValueAnimator move;
    LinearGradient edge;

    LyricLine(Context c, String text, int size, int ink) {
        super(c);
        this.ink = ink & 0xffffff;
        setText(text);
        setTextSize(size);
        setTypeface(ThemeStyle.BOLD);
        /* 5.101: um verso em duas linhas reparte-se a meio, sem deixar uma palavra sozinha */
        setBreakStrategy(Layout.BREAK_STRATEGY_BALANCED);
        setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE);
        setLineSpacing(0, 1.06f);
        setScaleX(REST);
        setScaleY(REST);
        float soft = 36 * getResources().getDisplayMetrics().density;
        edge = new LinearGradient(-soft, 0, 0, 0, 0xff000000 | this.ink, this.ink, Shader.TileMode.CLAMP);
        tint();
    }

    void tint() { setTextColor(Math.round(255 * dim) << 24 | ink); }

    /** Distância ao verso cantado: 0 é o próprio, positivo ainda vem, negativo já passou. */
    static float dimFor(int distance, boolean browsing) { if (browsing) return .8f; if (distance == 0) return .46f; if (distance < 0) return distance == -1 ? .34f : .26f; return distance == 1 ? .5f : distance == 2 ? .4f : .32f; }

    void place(int distance, boolean browsing, boolean animate) {
        boolean now = distance == 0;
        float dimTo = dimFor(distance, browsing), glowTo = now ? 1 : 0, scaleTo = now ? 1 : REST;
        if (now && !current) { from = 0; rate = 0; }
        current = now;
        if (move != null) move.cancel();
        if (!animate) { dim = dimTo; glow = glowTo; setScaleX(scaleTo); setScaleY(scaleTo); tint(); return; }
        if (dim == dimTo && glow == glowTo && getScaleX() == scaleTo) return;
        final float d0 = dim, g0 = glow, s0 = getScaleX();
        move = ValueAnimator.ofFloat(0, 1).setDuration(now ? 520 : 680);
        move.setInterpolator(new DecelerateInterpolator(1.7f));
        move.addUpdateListener(a -> { float f = (float) a.getAnimatedValue(), s = s0 + (scaleTo - s0) * f; dim = d0 + (dimTo - d0) * f; glow = g0 + (glowTo - g0) * f; setScaleX(s); setScaleY(s); tint(); });
        move.start();
    }

    /** Parte já cantada (0–1) e quanto avança por milissegundo; é acertada pelo leitor quatro vezes por segundo. */
    void sing(float fraction, float perMs) {
        float shown = sung();
        /* um pequeno atraso não faz a luz recuar */
        from = fraction < shown && shown - fraction < .08f ? shown : fraction;
        rate = perMs;
        base = SystemClock.uptimeMillis();
        invalidate();
    }
    float sung() { return Math.max(0, Math.min(1, from + (SystemClock.uptimeMillis() - base) * rate)); }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) { super.onSizeChanged(w, h, ow, oh); setPivotX(0); setPivotY(h / 2f); }
    @Override protected void onDetachedFromWindow() { if (move != null) move.cancel(); super.onDetachedFromWindow(); }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        Layout l = getLayout();
        if (glow <= 0 || l == null) return;
        float f = sung(), total = 0, soft = 36 * getResources().getDisplayMetrics().density;
        int n = l.getLineCount();
        for (int i = 0; i < n; i++) total += l.getLineWidth(i);
        float left = f * (total + soft);
        Paint p = getPaint();
        int color = p.getColor();
        c.save();
        c.translate(getCompoundPaddingLeft(), getExtendedPaddingTop());
        for (int i = 0; i < n && left > 0; i++) {
            float w = l.getLineWidth(i), x = l.getLineLeft(i);
            c.save();
            c.clipRect(0, l.getLineTop(i), l.getWidth(), l.getLineBottom(i));
            place.setTranslate(x + left, 0);
            edge.setLocalMatrix(place);
            p.setColor(Math.round(255 * glow) << 24 | ink);
            p.setShader(edge);
            l.draw(c);
            c.restore();
            left -= w;
        }
        p.setShader(null);
        p.setColor(color);
        c.restore();
        if (rate > 0 && f < 1) postInvalidateOnAnimation();
    }
}
