package mz.bam.seeky.android;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.widget.ImageView;

/**
 * 5.98 · Imagem do digitalizador: os cantos arredondados são os da própria imagem, que nunca passa da borda, com um fio de
 * luz a toda a volta. Com {@link #ambient} o espaço que sobra enche-se com a própria imagem muito desfocada e escurecida.
 */
final class ScanImage extends ImageView {
    final float density, corner;
    Bitmap bitmap, soft;
    boolean ambient;
    int ring;
    final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);
    final RectF area = new RectF(), shown = new RectF();
    final Matrix matrix = new Matrix();

    ScanImage(Context c, float cornerDp) {
        super(c);
        density = c.getResources().getDisplayMetrics().density;
        corner = cornerDp * density;
        line.setStyle(Paint.Style.STROKE);
    }

    ScanImage ambient() { ambient = true; return this; }
    /** Contorno da escolhida, com uma folga entre ele e a imagem (0: nenhum). */
    ScanImage ring(int color) { ring = color; return this; }

    /** Duas reduções seguidas: ao ampliar fica desfocada, sem pedir nada ao processador gráfico. */
    static Bitmap soften(Bitmap b) {
        Bitmap mid = Bitmap.createScaledBitmap(b, Math.min(24, b.getWidth()), Math.min(32, b.getHeight()), true);
        Bitmap out = Bitmap.createScaledBitmap(mid, 6, 8, true);
        // a dobrar aos poucos não se vêem os quadrados da cópia pequena
        for (int w = 12; w <= 96; w *= 2) out = Bitmap.createScaledBitmap(out, w, w * 4 / 3, true);
        return out;
    }
    @Override public void setImageBitmap(Bitmap b) {
        bitmap = b;
        soft = null;
        if (ambient && b != null) {
            soft = soften(b);
        }
        invalidate();
    }
    @Override public void setImageDrawable(Drawable d) { bitmap = null; soft = null; super.setImageDrawable(d); }

    /** Onde a imagem fica: inteira ({@code FIT_CENTER}) ou a encher a moldura ({@code CENTER_CROP}). */
    RectF place() {
        area.set(getPaddingLeft(), getPaddingTop(), getWidth() - getPaddingRight(), getHeight() - getPaddingBottom());
        shown.set(area);
        if (bitmap != null && getScaleType() != ScaleType.CENTER_CROP) {
            float s = Math.min(area.width() / bitmap.getWidth(), area.height() / bitmap.getHeight()), w = bitmap.getWidth() * s / 2, h = bitmap.getHeight() * s / 2;
            shown.set(area.centerX() - w, area.centerY() - h, area.centerX() + w, area.centerY() + h);
        }
        return shown;
    }

    private void fill(Canvas c, Bitmap b, RectF to, float r, int alpha) {
        float s = Math.max(to.width() / b.getWidth(), to.height() / b.getHeight());
        matrix.setScale(s, s);
        matrix.postTranslate(to.centerX() - b.getWidth() * s / 2, to.centerY() - b.getHeight() * s / 2);
        BitmapShader shader = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        shader.setLocalMatrix(matrix);
        paint.setShader(shader);
        paint.setAlpha(alpha);
        c.drawRoundRect(to, r, r, paint);
        paint.setShader(null);
        paint.setAlpha(255);
    }

    @Override protected void onDraw(Canvas c) {
        place();
        if (area.width() <= 0 || area.height() <= 0) return;
        if (ambient) {
            paint.setColor(0xff1b1d20);
            c.drawRoundRect(area, corner, corner, paint);
            if (soft != null) fill(c, soft, area, corner, 0x58);
        }
        float r = Math.min(corner, Math.min(shown.width(), shown.height()) / 2);
        // solta no meio da moldura, a folha leva cantos mais pequenos; perto da borda segue a curva dela, para não sair
        if (ambient && Math.max(shown.left - area.left, shown.top - area.top) >= corner) r *= .5f;
        if (bitmap != null) fill(c, bitmap, shown, r, 255);
        if (ambient) rim(c, area, corner, 0x40ffffff, 0x14ffffff);
        if (bitmap != null) rim(c, shown, r, 0x59ffffff, 0x1fffffff);
        if (ring != 0) {
            float gap = 3 * density;
            line.setShader(null);
            line.setStrokeWidth(2 * density);
            line.setColor(ring);
            shown.inset(-gap, -gap);
            c.drawRoundRect(shown, r + gap, r + gap, line);
        }
    }

    private void rim(Canvas c, RectF at, float r, int top, int bottom) {
        float in = density * .5f;
        line.setStrokeWidth(density);
        line.setShader(new LinearGradient(0, at.top, 0, at.bottom, top, bottom, Shader.TileMode.CLAMP));
        c.drawRoundRect(at.left + in, at.top + in, at.right - in, at.bottom - in, r - in, r - in, line);
        line.setShader(null);
    }

    /** Fundo do digitalizador: quase preto com duas luzes muito ténues, para o vidro ter o que deixar passar. */
    static final class Backdrop extends Drawable {
        final int accent;
        final Paint paint = new Paint();
        Shader high, low;
        Backdrop(int accent) { this.accent = accent & 0xffffff; }
        @Override protected void onBoundsChange(Rect b) {
            float w = Math.max(1, b.width()), h = Math.max(1, b.height()), r = Math.max(w, h) * .45f;
            high = new RadialGradient(b.left + w, b.top + h * .42f, r, 0x2e000000 | accent, accent, Shader.TileMode.CLAMP);
            low = new RadialGradient(b.left, b.top + h * .74f, r * .8f, 0x24000000 | accent, accent, Shader.TileMode.CLAMP);
        }
        @Override public void draw(Canvas c) {
            c.drawColor(0xff101010);
            paint.setShader(high); c.drawRect(getBounds(), paint);
            paint.setShader(low); c.drawRect(getBounds(), paint);
        }
        @Override public void setAlpha(int a) {}
        @Override public void setColorFilter(ColorFilter f) {}
        @Override public int getOpacity() { return PixelFormat.OPAQUE; }
    }
}
