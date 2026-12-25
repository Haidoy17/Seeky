package mz.bam.seeky.android;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.view.*;
import android.view.animation.LinearInterpolator;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * 5.88 · Escolhas em grelha sobre vidro (ícone e nome): a lente desliza na horizontal e na vertical até à escolha
 * nova e estica-se como uma gota, com a mesma mola da barra de baixo.
 */
final class GlassGrid extends ViewGroup {
    final AppPalette look;
    final float d;
    final int columns;
    final View[] items;
    final Icons[] icons;
    final TextView[] names;
    final GlassDrawable lensPaint;
    final RectF origin = new RectF(), lens = new RectF();
    int selected;
    float progress = 1;
    ValueAnimator travel;

    GlassGrid(Context c, String[] labels, String[] symbols, int columns, int selected, GlassNav.Pick pick) {
        super(c);
        look = AppPalette.of(c);
        d = c.getResources().getDisplayMetrics().density;
        this.columns = columns;
        this.selected = selected;
        setWillNotDraw(false);
        int pad = dp(5);
        setPadding(pad, pad, pad, pad);
        setBackground(new GlassDrawable(c, false, false, 22).well(c));
        lensPaint = new GlassDrawable(c, false, true, 17);
        items = new View[labels.length];
        icons = new Icons[labels.length];
        names = new TextView[labels.length];
        for (int i = 0; i < labels.length; i++) {
            LinearLayout item = new LinearLayout(c);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            icons[i] = new Icons(c, symbols[i], look.muted);
            item.addView(icons[i], new LinearLayout.LayoutParams(dp(24), dp(24)));
            names[i] = new TextView(c);
            names[i].setText(AppLanguage.text(c, labels[i]));
            names[i].setTextSize(12);
            names[i].setSingleLine(true);
            names[i].setPadding(0, dp(5), 0, 0);
            item.addView(names[i], new LinearLayout.LayoutParams(-2, -2));
            item.setContentDescription(AppLanguage.text(c, labels[i]));
            final int index = i;
            item.setOnClickListener(v -> { if (index != this.selected) { select(index); pick.tab(index); } });
            Motion.touch(item);
            items[i] = item;
            addView(item);
        }
        paint();
    }

    int dp(int v) { return Math.round(v * d); }

    void paint() {
        for (int i = 0; i < items.length; i++) {
            boolean on = i == selected;
            icons[i].setSymbol(icons[i].name, on ? look.ink : look.muted);
            names[i].setTextColor(on ? look.ink : look.muted);
            names[i].setTypeface(Typeface.create("sans-serif-medium", on ? Typeface.BOLD : Typeface.NORMAL));
            items[i].setSelected(on);
        }
    }

    /** Muda a escolha; a lente parte de onde estiver, mesmo a meio de uma viagem. */
    void select(int index) {
        lensAt(progress, origin);
        selected = index;
        paint();
        if (travel != null) travel.cancel();
        if (!Motion.enabled(getContext()) || !isLaidOut()) { progress = 1; invalidate(); return; }
        progress = 0;
        travel = ValueAnimator.ofFloat(0, 1);
        travel.setDuration(460);
        travel.setInterpolator(new LinearInterpolator());
        travel.addUpdateListener(a -> { progress = (float) a.getAnimatedValue(); invalidate(); });
        travel.start();
    }

    void lensAt(float t, RectF out) {
        View to = items[selected];
        if (t >= 1) { out.set(to.getLeft(), to.getTop(), to.getRight(), to.getBottom()); return; }
        float front = GlassNav.lead(t * 1.15f), back = GlassNav.ease((t - .12f) / .88f);
        boolean right = to.getLeft() > origin.left, down = to.getTop() > origin.top;
        out.set(mix(origin.left, to.getLeft(), right ? back : front), mix(origin.top, to.getTop(), down ? back : front),
                mix(origin.right, to.getRight(), right ? front : back), mix(origin.bottom, to.getBottom(), down ? front : back));
    }
    static float mix(float a, float b, float t) { return a + (b - a) * t; }

    @Override protected void onMeasure(int w, int h) {
        int width = MeasureSpec.getSize(w), cell = (width - getPaddingLeft() - getPaddingRight()) / columns, rows = (items.length + columns - 1) / columns, tall = dp(66);
        for (View v : items) v.measure(MeasureSpec.makeMeasureSpec(cell, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(tall, MeasureSpec.EXACTLY));
        setMeasuredDimension(width, rows * tall + getPaddingTop() + getPaddingBottom());
    }
    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        for (int i = 0; i < items.length; i++) {
            View v = items[i];
            int x = getPaddingLeft() + i % columns * v.getMeasuredWidth(), y = getPaddingTop() + i / columns * v.getMeasuredHeight();
            v.layout(x, y, x + v.getMeasuredWidth(), y + v.getMeasuredHeight());
        }
    }
    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        lensAt(progress, lens);
        lensPaint.setBounds(Math.round(lens.left), Math.round(lens.top), Math.round(lens.right), Math.round(lens.bottom));
        lensPaint.draw(c);
    }
    @Override protected void onDetachedFromWindow() { if (travel != null) travel.cancel(); progress = 1; super.onDetachedFromWindow(); }
}
