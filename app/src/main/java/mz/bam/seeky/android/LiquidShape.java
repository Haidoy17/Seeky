package mz.bam.seeky.android;

import android.graphics.*;
import android.graphics.drawable.GradientDrawable;

/**
 * 5.105 · A forma lisa de sempre (cor, cantos, contorno), mas em vidro líquido: clarão por cima e uma luz que entra pelo
 * canto e se apaga a meio da borda, como na barra de navegação. Quem criava um {@link GradientDrawable} cria isto e o
 * resto fica igual. Riscas, pontos e fundos transparentes continuam lisos; com contorno próprio só leva o clarão.
 */
final class LiquidShape extends GradientDrawable {
    private static final float D = android.content.res.Resources.getSystem().getDisplayMetrics().density;
    private int tone = Color.TRANSPARENT; private float corner; private float[] corners; private boolean oval, framed;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG); private final RectF r = new RectF(); private final Path path = new Path();
    private Shader shine, glint;

    LiquidShape() {}
    LiquidShape(Orientation way, int[] colors) { super(way, colors); if (colors != null && colors.length > 0) tone = colors[0]; }
    @Override public void setColor(int color) { super.setColor(color); tone = color; shine = null; }
    @Override public void setColors(int[] colors) { super.setColors(colors); if (colors != null && colors.length > 0) tone = colors[0]; shine = null; }
    @Override public void setCornerRadius(float radius) { super.setCornerRadius(radius); corner = radius; corners = null; }
    @Override public void setCornerRadii(float[] radii) { super.setCornerRadii(radii); corners = radii == null ? null : radii.clone(); }
    @Override public void setShape(int shape) { super.setShape(shape); oval = shape == OVAL; }
    @Override public void setStroke(int width, int color) { super.setStroke(width, color); framed = width > 0 && Color.alpha(color) > 0; }
    @Override protected void onBoundsChange(Rect b) { super.onBoundsChange(b); shine = null; }

    /** Só leva luz o que tem corpo: nem riscas e pontos, nem fundos quase transparentes, nem rectângulos de canto vivo. */
    boolean glassy() { Rect b = getBounds(); return Math.min(b.width(), b.height()) >= 20 * D && Color.alpha(tone) >= 0x18 && (oval || corner > 0 || corners != null); }

    @Override public void draw(Canvas c) {
        super.draw(c);
        if (!glassy()) return;
        Rect b = getBounds();
        if (shine == null) {
            boolean light = AppPalette.luminance(tone | 0xff000000) > .5; float force = Color.alpha(tone) / 255f;
            /* num cartão alto o clarão fica em cima, não se estica pelo cartão todo */
            float reach = Math.min(b.height() * .6f, 120 * D);
            shine = new LinearGradient(0, b.top, 0, b.top + reach, white(light ? 0x73 : 0x1f, force), 0x00ffffff, Shader.TileMode.CLAMP);
            glint = new LinearGradient(b.left, b.top, b.left + Math.min(b.width(), b.height() * 3), b.bottom, light ? new int[]{ink(0x0f, force), ink(0x14, force), ink(0x24, force)} : new int[]{white(0x66, force), white(0x08, force), white(0x26, force)}, new float[]{0, .55f, 1}, Shader.TileMode.CLAMP);
        }
        paint.setStyle(Paint.Style.FILL); paint.setShader(shine); shape(c, b, 0);
        if (!framed) { paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(Math.max(1, .9f * D)); paint.setShader(glint); shape(c, b, .5f * D); }
        paint.setShader(null);
    }
    /** Em claro o reflexo branco não se vê sobre branco: a borda é uma sombra muito ténue, mais funda em baixo. */
    private static int ink(int alpha, float force) { return Math.round(alpha * force) << 24 | 0x141a2a; }
    private static int white(int alpha, float force) { return Math.round(alpha * force) << 24 | 0xffffff; }
    private void shape(Canvas c, Rect b, float in) {
        r.set(b); r.inset(in, in);
        if (oval) { c.drawOval(r, paint); return; }
        if (corners != null) { path.reset(); path.addRoundRect(r, corners, Path.Direction.CW); c.drawPath(path, paint); return; }
        float k = Math.min(corner, Math.min(r.width(), r.height()) / 2); c.drawRoundRect(r, k, k, paint);
    }
}
