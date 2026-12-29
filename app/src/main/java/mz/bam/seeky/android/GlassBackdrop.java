package mz.bam.seeky.android;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;

/**
 * 5.99 · Fundo dos ecrãs em vidro: a cor do ecrã com duas luzes ténues da cor do tema, para os cartões e as cápsulas de
 * vidro terem o que deixar passar. As luzes apagam-se antes do cimo e do fundo, onde ficam as barras do sistema.
 */
final class GlassBackdrop extends Drawable {
    final int base, glow, strength;
    final float corner;
    final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    Shader high, low;

    GlassBackdrop(int base, int glow, float cornerPx) {
        this.base = base | 0xff000000;
        this.glow = vivid(glow) & 0xffffff;
        corner = cornerPx;
        strength = AppPalette.luminance(this.base) > .5 ? 0x30 : 0x2b;
    }
    static GlassBackdrop of(Context c) { AppPalette p = AppPalette.of(c); return new GlassBackdrop(p.bg, p.accent, 0); }

    /** Um tema de cor quase preta daria uma mancha cinzenta: a luz usa o mesmo tom, mais claro e mais vivo. */
    static int vivid(int color) {
        float[] v = new float[3]; Color.colorToHSV(color, v);
        if (v[1] > .06f) v[1] = Math.max(v[1], .5f);
        v[2] = Math.max(v[2], .82f);
        return Color.HSVToColor(v);
    }
    private Shader light(float x, float y, float r, float force) {
        int a = Math.round(strength * force);
        return new RadialGradient(x, y, Math.max(1, r), new int[]{a << 24 | glow, (int) (a * .42f) << 24 | glow, glow}, new float[]{0, .5f, 1}, Shader.TileMode.CLAMP);
    }
    @Override protected void onBoundsChange(Rect b) {
        float h = b.height();
        high = light(b.right, b.top + h * .31f, h * .30f, 1);
        low = light(b.left, b.top + h * .70f, h * .28f, .85f);
    }
    @Override public void draw(Canvas c) {
        RectF r = new RectF(getBounds());
        paint.setShader(null); paint.setColor(base); c.drawRoundRect(r, corner, corner, paint);
        paint.setColor(0xff000000);
        paint.setShader(high); c.drawRoundRect(r, corner, corner, paint);
        paint.setShader(low); c.drawRoundRect(r, corner, corner, paint);
        paint.setShader(null);
    }
    @Override public void getOutline(Outline o) { o.setRoundRect(getBounds(), corner); }
    @Override public void setAlpha(int a) {}
    @Override public void setColorFilter(ColorFilter f) {}
    @Override public int getOpacity() { return corner > 0 ? PixelFormat.TRANSLUCENT : PixelFormat.OPAQUE; }
}
