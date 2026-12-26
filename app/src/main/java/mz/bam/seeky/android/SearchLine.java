package mz.bam.seeky.android;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;

/** 5.92 · Campo de pesquisa sem moldura: a lupa e um fio fino que mostra onde tocar e escrever. */
final class SearchLine extends Drawable {
    /** Espaço que a lupa ocupa quando é o próprio fundo a desenhá-la. */
    static final int ICON = 32;
    final float d;
    final int line, ink;
    final boolean icon;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    /** {@code icon}: desenha também a lupa, para campos que são só o texto. */
    SearchLine(Context c, boolean icon) {
        AppPalette look = AppPalette.of(c);
        d = c.getResources().getDisplayMetrics().density;
        line = look.ink & 0xffffff | 0x3d000000;
        ink = look.glyph();
        this.icon = icon;
    }

    @Override public void draw(Canvas c) {
        Rect b = getBounds();
        p.setStyle(Paint.Style.FILL);
        p.setColor(line);
        c.drawRect(b.left, b.bottom - Math.max(1, d), b.right, b.bottom, p);
        if (!icon) return;
        float x = b.left + 12 * d, y = b.exactCenterY() - d;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.6f * d);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(ink);
        c.drawCircle(x, y, 6 * d, p);
        c.drawLine(x + 4.4f * d, y + 4.4f * d, x + 8.6f * d, y + 8.6f * d, p);
    }
    @Override public void setAlpha(int alpha) {}
    @Override public void setColorFilter(ColorFilter filter) {}
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
