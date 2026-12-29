package mz.bam.seeky.android;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;

/**
 * 5.101 · A capa no leitor de música: sem quadrado. A imagem aparece inteira, a toda a largura, e as bordas
 * desfazem-se no fundo, que é a própria capa muito desfocada ({@link Scene}). Um áudio sem capa mostra um disco.
 * Deslizar para os lados muda de faixa.
 */
final class CoverArt extends View {
    /** Parte de cada borda que se desfaz no fundo. */
    static final float FEATHER = .16f;
    final AppPalette look;
    final float d;
    final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG), mask = new Paint();
    final RectF place = new RectF();
    final GestureDetector swipes;
    Runnable next, previous;
    Bitmap picture, glow;

    CoverArt(Context c, AppPalette look) {
        super(c);
        this.look = look;
        d = c.getResources().getDisplayMetrics().density;
        mask.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        swipes = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }
            @Override public boolean onFling(MotionEvent a, MotionEvent b, float vx, float vy) {
                if (Math.abs(vx) < 500 * d || Math.abs(vx) < 1.6f * Math.abs(vy)) return false;
                Runnable go = vx < 0 ? next : previous;
                if (go == null) return false;
                performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
                go.run();
                return true;
            }
        });
        setContentDescription(AppLanguage.text(c, "Capa"));
    }

    void show(Bitmap b) {
        if (b == picture) return;
        picture = b;
        glow = b == null ? null : ScanImage.soften(b);
        invalidate();
        if (Motion.enabled(getContext())) { setAlpha(0); animate().alpha(1).setDuration(320).start(); } else setAlpha(1);
    }

    @Override public boolean onTouchEvent(MotionEvent e) { return swipes.onTouchEvent(e) || super.onTouchEvent(e); }

    /** A imagem inteira, o maior que couber. */
    static void fit(int w, int h, int iw, int ih, RectF out) {
        float s = Math.min(w / (float) iw, h / (float) ih), x = (w - iw * s) / 2, y = (h - ih * s) / 2;
        out.set(x, y, w - x, h - y);
    }

    @Override protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        if (picture == null || picture.isRecycled()) { disc(c, w, h); return; }
        fit(w, h, picture.getWidth(), picture.getHeight(), place);
        float soft = Math.min(place.width(), place.height()) * FEATHER;
        /* uma capa larga ou estreita não fica numa faixa: a cor dela enche o que sobra até às pontas */
        if (place.top > soft || place.left > soft) {
            int halo = c.saveLayer(0, 0, w, h, null);
            paint.setAlpha(170);
            c.drawBitmap(glow, null, new RectF(0, 0, w, h), paint);
            paint.setAlpha(255);
            float high = Math.max(h * .3f, place.top);
            edge(c, 0, 0, 0, high, 0, 0, w, high);
            edge(c, 0, h, 0, h - high, 0, h - high, w, h);
            c.restoreToCount(halo);
        }
        int layer = c.saveLayer(place.left - 1, place.top - 1, place.right + 1, place.bottom + 1, null);
        c.drawBitmap(picture, null, place, paint);
        edge(c, place.left, place.top, place.left, place.top + soft, place.left, place.top, place.right, place.top + soft);
        edge(c, place.left, place.bottom, place.left, place.bottom - soft, place.left, place.bottom - soft, place.right, place.bottom);
        /* encostada aos lados do ecrã, a imagem não precisa de se desfazer aí */
        if (place.left > 1) {
            edge(c, place.left, 0, place.left + soft, 0, place.left, place.top, place.left + soft, place.bottom);
            edge(c, place.right, 0, place.right - soft, 0, place.right - soft, place.top, place.right, place.bottom);
        }
        c.restoreToCount(layer);
    }

    /** Apaga a faixa de (x0,y0), já transparente, até (x1,y1), ainda inteira; começa e acaba devagar para não se ver a linha. */
    void edge(Canvas c, float x0, float y0, float x1, float y1, float l, float t, float r, float b) {
        mask.setShader(new LinearGradient(x0, y0, x1, y1, new int[]{0, 0x28000000, 0x80000000, 0xd8000000, 0xff000000}, new float[]{0, .25f, .5f, .75f, 1}, Shader.TileMode.CLAMP));
        c.drawRect(l == place.left ? l - 1 : l, t == place.top ? t - 1 : t, r == place.right ? r + 1 : r, b == place.bottom ? b + 1 : b, mask);
    }

    /** Disco para os áudios sem capa, nas cores do tema. */
    void disc(Canvas c, int w, int h) {
        float r = Math.min(w, h) * .4f, x = w / 2f, y = h / 2f;
        paint.setShader(new RadialGradient(x, y + r * .1f, r * 1.22f, new int[]{0x66000000, 0x44000000, 0}, new float[]{0, .8f, 1}, Shader.TileMode.CLAMP));
        c.drawCircle(x, y + r * .1f, r * 1.22f, paint);
        paint.setShader(null);
        paint.setColor(0xff15161a);
        c.drawCircle(x, y, r, paint);
        /* a luz da sala apanha os sulcos em duas abas opostas */
        paint.setShader(new SweepGradient(x, y, new int[]{0x00ffffff, 0x2effffff, 0x00ffffff, 0x00ffffff, 0x2effffff, 0x00ffffff, 0x00ffffff}, new float[]{.02f, .125f, .25f, .52f, .625f, .75f, 1}));
        c.drawCircle(x, y, r, paint);
        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1, d * .7f));
        for (float k = .46f; k < .97f; k += .035f) { paint.setColor(k > .7f && k < .72f ? 0x55000000 : 0x14ffffff); c.drawCircle(x, y, r * k, paint); }
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xffffffff); // a transparência dos sulcos apagava o rótulo
        paint.setShader(new LinearGradient(x - r * .38f, y - r * .38f, x + r * .38f, y + r * .38f, look.accent, ThemeColors.blend(look.accent, 0xff000000, .45f), Shader.TileMode.CLAMP));
        c.drawCircle(x, y, r * .38f, paint);
        paint.setShader(null);
        paint.setColor(0xff15161a);
        c.drawCircle(x, y, r * .035f, paint);
        paint.setColor(0xffffffff);
    }

    // ---- fundo ----

    /** Fundo de todo o leitor: a capa desfocada por baixo de um véu escuro que chega sempre para se ler por cima. */
    static final class Scene extends Drawable {
        final AppPalette look;
        final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG), veil = new Paint();
        final Rect from = new Rect();
        Bitmap soft;
        int tone;
        /** Opacidade do véu em cima e em baixo. */
        float high, low;

        Scene(AppPalette look) { this.look = look; set(null); }

        void set(Bitmap picture) {
            soft = picture == null ? null : ScanImage.soften(picture);
            tone = look.bg;
            /* o tom da capa entra no véu enquanto o texto se ler com folga */
            if (picture != null) { int average = vivid(MediaActivity.averageColor(picture)); float k = .28f; do tone = ThemeColors.blend(look.bg, average, k); while (AppPalette.contrast(look.muted, tone) < 5.6 && (k -= .03f) > 0); }
            high = low = 1;
            if (soft != null) {
                int bright = brightest(soft);
                high = veil(bright, .5f);
                low = Math.max(high, veil(bright, .68f));
            }
            shade();
            invalidateSelf();
        }

        /** A média de uma capa puxa sempre para o castanho: devolve-lhe a cor. */
        static int vivid(int c) {
            float[] hsv = new float[3];
            Color.colorToHSV(c, hsv);
            hsv[1] = Math.min(.8f, hsv[1] * 1.6f);
            return Color.HSVToColor(hsv);
        }

        /** O véu mais leve, a partir de {@code least}, que deixa o texto secundário legível sobre o ponto mais claro. */
        float veil(int bright, float least) {
            float v = least;
            while (v < .98f && AppPalette.contrast(look.muted, ThemeColors.blend(bright, tone, v)) < 4.6) v += .02f;
            return v;
        }

        static int brightest(Bitmap b) {
            int best = 0xff000000;
            double most = -1;
            for (int y = 0; y < b.getHeight(); y += 4) for (int x = 0; x < b.getWidth(); x += 4) { int c = b.getPixel(x, y) | 0xff000000; double l = AppPalette.luminance(c); if (l > most) { most = l; best = c; } }
            return best;
        }

        /** Cor que se vê junto à borda de cima ou de baixo, para as barras do sistema. */
        int edge(boolean top) {
            if (soft == null) return tone;
            return ThemeColors.blend(soft.getPixel(soft.getWidth() / 2, top ? 2 : soft.getHeight() - 3) | 0xff000000, tone, top ? high : low);
        }

        void shade() {
            Rect b = getBounds();
            int c = tone & 0xffffff;
            veil.setShader(new LinearGradient(0, b.top, 0, Math.max(b.top + 1, b.bottom), Math.round(255 * high) << 24 | c, Math.round(255 * low) << 24 | c, Shader.TileMode.CLAMP));
        }

        @Override protected void onBoundsChange(Rect b) { shade(); }

        @Override public void draw(Canvas c) {
            Rect b = getBounds();
            if (soft != null) {
                int w = soft.getWidth(), h = soft.getHeight(), cw = Math.min(w, Math.round(h * b.width() / (float) Math.max(1, b.height()))), ch = Math.min(h, Math.round(w * b.height() / (float) Math.max(1, b.width())));
                from.set((w - cw) / 2, (h - ch) / 2, (w + cw) / 2, (h + ch) / 2);
                c.drawBitmap(soft, from, b, paint);
            }
            c.drawRect(b, veil);
        }

        @Override public void setAlpha(int a) {}
        @Override public void setColorFilter(ColorFilter f) {}
        @Override public int getOpacity() { return PixelFormat.OPAQUE; }
    }

    /** Cores do leitor e do equalizador: sempre uma sala escura, com o destaque do tema. */
    static AppPalette night(Context c) {
        AppPalette p = AppPalette.of(c);
        return new AppPalette(p.accent, ThemeColors.blend(0xff121317, p.heroStart, .10f));
    }

    /** Fundo dos cartões e avisos por cima dessas cores. */
    static int panel(AppPalette look) { return ThemeColors.blend(look.bg, look.ink, .075f); }

    /** Barra de posição com o caminho por andar à vista: fio de 5 dp e bola pequena. */
    static void slider(android.widget.SeekBar bar, AppPalette look) {
        float d = bar.getResources().getDisplayMetrics().density;
        android.graphics.drawable.GradientDrawable rest = new android.graphics.drawable.GradientDrawable(), done = new android.graphics.drawable.GradientDrawable(), knob = new android.graphics.drawable.GradientDrawable();
        rest.setColor(look.ink & 0xffffff | 0x3d000000);
        rest.setCornerRadius(3 * d);
        done.setColor(look.accent);
        done.setCornerRadius(3 * d);
        android.graphics.drawable.LayerDrawable track = new android.graphics.drawable.LayerDrawable(new Drawable[]{rest, new android.graphics.drawable.ClipDrawable(done, android.view.Gravity.START, android.graphics.drawable.ClipDrawable.HORIZONTAL)});
        track.setId(0, android.R.id.background);
        track.setId(1, android.R.id.progress);
        for (int i = 0; i < 2; i++) { track.setLayerHeight(i, Math.round(5 * d)); track.setLayerGravity(i, android.view.Gravity.CENTER_VERTICAL | android.view.Gravity.FILL_HORIZONTAL); }
        bar.setProgressDrawable(track);
        knob.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        knob.setColor(look.ink);
        knob.setSize(Math.round(16 * d), Math.round(16 * d));
        bar.setThumb(knob);
        bar.setThumbOffset(Math.round(8 * d));
        bar.setSplitTrack(false);
        bar.setPadding(Math.round(16 * d), 0, Math.round(16 * d), 0);
    }
}
