package mz.bam.seeky.android;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.view.*;
import android.view.animation.LinearInterpolator;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * 5.86 · Barra de navegação em «vidro líquido», ao estilo iOS: uma cápsula de vidro fosco com rebordo claro, os
 * separadores só com o ícone e o escolhido numa lente de vidro com ícone preenchido e nome. Ao mudar de separador
 * a lente desliza do anterior para o novo e estica-se pelo caminho como uma gota (a borda da frente vai mais
 * depressa do que a de trás), achatando-se um pouco a meio.
 */
final class GlassNav extends LinearLayout {
    /** Separador mostrado da última vez: a lente parte daí. */
    static int last = -1;
    AppPalette look;
    final float d;
    final int selected, from;
    final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), rim = new Paint(Paint.ANTI_ALIAS_FLAG);
    final RectF pill = new RectF(), lens = new RectF();
    /** 0 → 1 enquanto a lente viaja; 1 parada. */
    float progress;
    ValueAnimator travel;
    final View[] items;
    final TextView[] names;

    /** Dentro de um painel: cápsula mais funda, para a lente se ver. */
    boolean well;
    /** 5.92: só os nomes, com um traço curto por baixo do escolhido; sem cápsula nem lente. */
    boolean bare;
    GlassNav bare() { bare = true; setElevation(0); setOutlineProvider(null); if (selected >= 0 && selected < names.length) names[selected].setTypeface(ThemeStyle.BOLD); return this; }

    /** 5.101: as cores de um ecrã que não segue o tema (o leitor de música, sobre a capa). */
    GlassNav dress(AppPalette p) { look = p; for (int i = 0; i < names.length; i++) names[i].setTextColor(i == selected ? p.ink : p.muted); return this; }

    interface Pick { void tab(int index); }

    /** Lente de cada barra de separadores (Notas/Tarefas, Música, Estudos…), para partir do anterior. */
    static final java.util.Map<String, Integer> lastOf = new java.util.HashMap<>();
    final String key;

    GlassNav(Context c, String[] labels, String[] icons, int selected, Pick pick) { this(c, "nav", labels, icons, selected, true, pick); }

    /** Barra de separadores de texto em vidro (icons null): todos com o nome, a lente desliza entre eles. */
    static GlassNav tabs(Context c, String key, String[] labels, int selected, boolean fillWidth, Pick pick) { return new GlassNav(c, key, labels, null, selected, fillWidth, pick); }

    /** 5.88: escolha em vidro para painéis: volta a desenhar-se com a lente a deslizar e avisa da escolha. */
    static android.widget.FrameLayout choice(Context c, String key, String[] labels, int selected, Pick pick) {
        android.widget.FrameLayout box = new android.widget.FrameLayout(c);
        lastOf.remove(key);
        fillChoice(box, key, labels, selected, pick);
        return box;
    }
    private static void fillChoice(android.widget.FrameLayout box, String key, String[] labels, int selected, Pick pick) {
        box.removeAllViews();
        GlassNav nav = tabs(box.getContext(), key, labels, selected, true, i -> { if (i != selected) { fillChoice(box, key, labels, i, pick); pick.tab(i); } });
        nav.well = true;
        box.addView(nav, new android.widget.FrameLayout.LayoutParams(-1, -2));
    }

    GlassNav(Context c, String key, String[] labels, String[] icons, int selected, boolean fillWidth, Pick pick) {
        super(c);
        this.key = key;
        int last = key.equals("nav") ? GlassNav.last : lastOf.getOrDefault(key, -1);
        look = AppPalette.of(c);
        d = c.getResources().getDisplayMetrics().density;
        this.selected = selected;
        from = last >= 0 && last < labels.length && last != selected ? last : -1;
        boolean moves = from >= 0 && Motion.enabled(c);
        progress = moves ? 0 : 1;
        if (key.equals("nav")) GlassNav.last = selected; else lastOf.put(key, selected);
        boolean text = icons == null;
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setWillNotDraw(false);
        setClipToPadding(false);
        int pad = dp(text ? 4 : 5);
        setPadding(pad, pad, pad, pad);
        setElevation(text ? 0 : dp(8)); /* 5.90: nos separadores a sombra era cortada pela faixa que desliza */
        setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), v.getHeight() / 2f); o.setAlpha(.55f); }
        });
        boolean roomForName = text || c.getResources().getConfiguration().screenWidthDp >= 340;
        items = new View[labels.length];
        names = new TextView[labels.length];
        for (int i = 0; i < labels.length; i++) {
            boolean on = i == selected;
            LinearLayout item = new LinearLayout(c);
            item.setOrientation(HORIZONTAL);
            item.setGravity(Gravity.CENTER);
            if (!text) item.addView(new Icons(c, icons[i], on ? look.glyph() : look.muted).filled(on), new LayoutParams(dp(22), dp(22)));
            TextView name = new TextView(c);
            name.setText(AppLanguage.text(c, labels[i]));
            name.setTextSize(13);
            name.setTextColor(on || !text ? look.ink : look.muted);
            name.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            name.setSingleLine(true);
            name.setVisibility(text || on && roomForName ? VISIBLE : GONE);
            LayoutParams np = new LayoutParams(-2, -2);
            np.leftMargin = text ? 0 : dp(7);
            item.addView(name, np);
            if (text) item.setPadding(dp(16), 0, dp(16), 0); else if (on && roomForName) item.setPadding(dp(14), 0, dp(16), 0);
            item.setContentDescription(labels[i]);
            final int index = i;
            item.setOnClickListener(v -> pick.tab(index));
            Motion.touch(item);
            int h = dp(text ? 36 : 44);
            addView(item, text ? (fillWidth ? new LayoutParams(0, h, 1) : new LayoutParams(-2, h)) : on && roomForName ? new LayoutParams(-2, h) : new LayoutParams(0, h, 1));
            items[i] = item;
            names[i] = name;
            if (on && moves && roomForName && !text) { name.setAlpha(0); name.animate().alpha(1).setStartDelay(160).setDuration(220); }
        }
    }

    int dp(int v) { return Math.round(v * d); }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        if (progress < 1 && travel == null) {
            travel = ValueAnimator.ofFloat(0, 1);
            travel.setDuration(480);
            travel.setInterpolator(new LinearInterpolator());
            travel.addUpdateListener(a -> { progress = (float) a.getAnimatedValue(); invalidate(); });
            travel.start();
        }
    }

    @Override protected void onDetachedFromWindow() { if (travel != null) travel.cancel(); super.onDetachedFromWindow(); }

    static float ease(float t) { t = Math.max(0, Math.min(1, t)); return t * t * (3 - 2 * t); }
    /** Borda da frente: rápida, passa um pouco do sítio e volta (efeito de mola). */
    static float lead(float t) { t = Math.max(0, Math.min(1, t)); float u = t - 1; return 1 + u * u * (2.4f * u + 1.4f); }

    /** Posição da lente num instante da viagem: só a área do separador, com a gota esticada a meio. */
    void lensAt(float t, RectF out) {
        View to = items[selected];
        float inset = dp(1);
        float tl = to.getLeft() + inset, tr = to.getRight() - inset, top = to.getTop() + inset, bottom = to.getBottom() - inset;
        if (from < 0 || t >= 1) { out.set(tl, top, tr, bottom); return; }
        View start = items[from];
        float fl = start.getLeft() + inset, fr = start.getRight() - inset;
        boolean right = tl > fl;
        float front = lead(t * 1.15f), back = ease((t - .12f) / .88f);
        float left = right ? fl + (tl - fl) * back : fl + (tl - fl) * front;
        float rightEdge = right ? fr + (tr - fr) * front : fr + (tr - fr) * back;
        float squash = (float) Math.sin(Math.PI * Math.min(1, t)) * dp(3);
        out.set(Math.min(left, rightEdge - dp(20)), top + squash, rightEdge, bottom - squash);
    }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        if (bare) {
            if (selected < 0 || selected >= items.length) return;
            lensAt(progress, lens);
            float half = Math.max(dp(9), lens.width() * .5f - Math.min(lens.width() * .38f, dp(26))), bottom = getHeight() - dp(2);
            fill.setShader(null);
            fill.setColor(look.accent);
            c.drawRoundRect(lens.centerX() - half, bottom - d * 2.5f, lens.centerX() + half, bottom, dp(2), dp(2), fill);
            return;
        }
        float w = getWidth(), h = getHeight(), r = h / 2f;
        pill.set(0, 0, w, h);
        // vidro: base translúcida da superfície, brilho por cima e rebordo claro que se apaga para baixo
        fill.setShader(null);
        fill.setColor(well ? GlassDrawable.wellColor(look) | 0xff000000 : (look.light ? ThemeColors.blend(look.surface, 0xffffffff, .45f) : ThemeColors.blend(look.surface, 0xffffffff, .05f)) & 0x00ffffff | (look.light ? 0xeb000000 : 0xe6000000));
        c.drawRoundRect(pill, r, r, fill);
        fill.setShader(new LinearGradient(0, 0, 0, h, new int[]{look.light ? 0x66ffffff : 0x1fffffff, 0x00ffffff}, new float[]{0, .6f}, Shader.TileMode.CLAMP));
        c.drawRoundRect(pill, r, r, fill);
        fill.setShader(null);
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth(Math.max(1, d * .9f));
        rim.setShader(new LinearGradient(0, 0, 0, h, look.light ? 0xccffffff : 0x55ffffff, look.light ? 0x26ffffff : 0x0dffffff, Shader.TileMode.CLAMP));
        RectF edge = new RectF(pill);
        edge.inset(d * .5f, d * .5f);
        c.drawRoundRect(edge, r, r, rim);
        rim.setShader(null);
        rim.setStrokeWidth(Math.max(1, d * .6f));
        rim.setColor(look.light ? 0x14000000 : 0x33000000);
        c.drawRoundRect(pill, r, r, rim);
        // lente (nenhuma quando não há separador escolhido)
        if (selected < 0 || selected >= items.length) return;
        lensAt(progress, lens);
        float lr = lens.height() / 2f;
        /* a meio da viagem a lente fica mais transparente, como vidro em movimento */
        int base = look.light ? 0xffffffff : ThemeColors.blend(look.surface, 0xffffffff, .15f);
        float clear = progress < 1 ? (float) Math.sin(Math.PI * progress) * .38f : 0;
        fill.setColor((base & 0x00ffffff) | (Math.round(255 * (look.light ? .98f : 1f) * (1 - clear)) << 24));
        fill.setShadowLayer(dp(6), 0, d * 1.5f, look.light ? 0x22000000 : 0x55000000);
        c.drawRoundRect(lens, lr, lr, fill);
        fill.clearShadowLayer();
        rim.setStrokeWidth(Math.max(1, d * .8f));
        rim.setShader(new LinearGradient(0, lens.top, 0, lens.bottom, look.light ? 0xffffffff : 0x66ffffff, look.light ? 0x33ffffff : 0x0dffffff, Shader.TileMode.CLAMP));
        RectF lensEdge = new RectF(lens);
        lensEdge.inset(d * .4f, d * .4f);
        c.drawRoundRect(lensEdge, lr, lr, rim);
        rim.setShader(null);
    }
}
