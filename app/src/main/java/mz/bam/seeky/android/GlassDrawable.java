package mz.bam.seeky.android;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/**
 * 5.87 · Fundo de «vidro líquido» para cápsulas e botões redondos (leitores de música e vídeo, barras de ferramentas):
 * base translúcida, brilho por cima, rebordo claro que se apaga para baixo e um fio escuro por fora. Com {@code dark}
 * fica vidro fumado (por cima de vídeo); {@code lens} é a lente mais opaca do botão principal.
 */
final class GlassDrawable extends Drawable {
    int base;
    final boolean light, lens;
    final float density, radius;
    final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), rim = new Paint(Paint.ANTI_ALIAS_FLAG);
    final RectF r = new RectF();

    /** radiusDp < 0: cápsula/círculo (metade da altura). */
    GlassDrawable(android.content.Context c, boolean dark, boolean lens, float radiusDp) {
        AppPalette look = AppPalette.of(c);
        density = c.getResources().getDisplayMetrics().density;
        light = !dark && look.light;
        this.lens = lens;
        radius = radiusDp;
        if (dark) base = lens ? 0xf2ffffff : 0x59262a30;
        else if (lens) base = light ? 0xfaffffff : ThemeColors.blend(look.surface, 0xffffffff, .16f) | 0xff000000;
        else base = (light ? ThemeColors.blend(look.surface, 0xffffffff, .45f) : ThemeColors.blend(look.surface, 0xffffffff, .05f)) & 0x00ffffff | (light ? 0xd9000000 : 0xd0000000);
    }

    /** 5.88: cápsula funda para dentro de painéis (vidro mais escuro do que a folha, para a lente sobressair). */
    static int wellColor(AppPalette p) { return ThemeColors.blend(p.surface, p.ink, p.light ? .07f : .05f); }
    GlassDrawable well(android.content.Context c) { base = wellColor(AppPalette.of(c)) | 0xff000000; return this; }

    @Override public void draw(Canvas c) {
        Rect b = getBounds();
        r.set(b);
        float rr = radius < 0 ? Math.min(r.width(), r.height()) / 2f : radius * density;
        fill.setShader(null);
        fill.setColor(base);
        if (lens) fill.setShadowLayer(6 * density, 0, 1.5f * density, light ? 0x26000000 : 0x66000000);
        c.drawRoundRect(r, rr, rr, fill);
        fill.clearShadowLayer();
        if (!lens || !light) {
            fill.setShader(new LinearGradient(0, r.top, 0, r.bottom, new int[]{light ? 0x66ffffff : 0x26ffffff, 0x00ffffff}, new float[]{0, .6f}, Shader.TileMode.CLAMP));
            c.drawRoundRect(r, rr, rr, fill);
            fill.setShader(null);
        }
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth(Math.max(1, density * .9f));
        rim.setShader(new LinearGradient(0, r.top, 0, r.bottom, light ? 0xddffffff : 0x66ffffff, light ? 0x26ffffff : 0x0dffffff, Shader.TileMode.CLAMP));
        RectF edge = new RectF(r);
        edge.inset(density * .5f, density * .5f);
        c.drawRoundRect(edge, rr, rr, rim);
        rim.setShader(null);
        if (!lens) {
            rim.setStrokeWidth(Math.max(1, density * .6f));
            rim.setColor(light ? 0x14000000 : 0x40000000);
            c.drawRoundRect(r, rr, rr, rim);
        }
    }

    @Override public void setAlpha(int alpha) {}
    @Override public void setColorFilter(ColorFilter filter) {}
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
