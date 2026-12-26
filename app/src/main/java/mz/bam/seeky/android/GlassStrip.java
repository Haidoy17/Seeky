package mz.bam.seeky.android;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.view.*;
import android.view.animation.LinearInterpolator;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 5.89 · Separadores de texto em vidro que ficam no sítio: só a lente viaja (Flash: categorias e modos). */
final class GlassStrip extends LinearLayout {
    final AppPalette look;
    final float d;
    final TextView[] names;
    final GlassDrawable lensPaint;
    final RectF origin = new RectF(), lens = new RectF();
    int selected = -1;
    float progress = 1;
    ValueAnimator travel;

    GlassStrip(Context c, String[] labels, boolean fillWidth, GlassNav.Pick pick) {
        super(c);
        look = AppPalette.of(c);
        d = c.getResources().getDisplayMetrics().density;
        setWillNotDraw(false);
        int pad = dp(3);
        setPadding(pad, pad, pad, pad);
        setBackground(new GlassDrawable(c, false, false, -1).well(c));
        lensPaint = new GlassDrawable(c, false, true, -1);
        names = new TextView[labels.length];
        for (int i = 0; i < labels.length; i++) {
            TextView t = new TextView(c);
            t.setText(AppLanguage.text(c, labels[i]));
            t.setTextSize(12.5f);
            t.setIncludeFontPadding(false);
            t.setGravity(Gravity.CENTER);
            t.setMaxLines(1);
            t.setEllipsize(android.text.TextUtils.TruncateAt.END);
            t.setPadding(dp(fillWidth ? 4 : 13), 0, dp(fillWidth ? 4 : 13), 0);
            t.setMinWidth(dp(44));
            t.setFocusable(true);
            final int index = i;
            t.setOnClickListener(v -> pick.tab(index));
            names[i] = t;
            addView(t, fillWidth ? new LayoutParams(0, -1, 1) : new LayoutParams(-2, -1));
        }
        paint();
    }

    int dp(int v) { return Math.round(v * d); }

    void paint() {
        for (int i = 0; i < names.length; i++) {
            boolean on = i == selected;
            names[i].setSelected(on);
            names[i].setTextColor(on ? look.ink : look.muted);
            names[i].setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        }
    }

    void select(int index) {
        if (index == selected) return;
        boolean slide = selected >= 0 && index >= 0 && isLaidOut() && Motion.enabled(getContext());
        if (slide) lensAt(progress, origin);
        selected = index;
        paint();
        if (travel != null) travel.cancel();
        progress = slide ? 0 : 1;
        invalidate();
        if (!slide) return;
        travel = ValueAnimator.ofFloat(0, 1);
        travel.setDuration(420);
        travel.setInterpolator(new LinearInterpolator());
        travel.addUpdateListener(a -> { progress = (float) a.getAnimatedValue(); invalidate(); });
        travel.start();
    }

    void lensAt(float t, RectF out) {
        View to = names[selected];
        if (t >= 1) { out.set(to.getLeft(), to.getTop(), to.getRight(), to.getBottom()); return; }
        boolean right = to.getLeft() > origin.left;
        float front = GlassNav.lead(t * 1.15f), back = GlassNav.ease((t - .12f) / .88f), squash = (float) Math.sin(Math.PI * t) * 2 * d;
        out.set(GlassGrid.mix(origin.left, to.getLeft(), right ? back : front), to.getTop() + squash, GlassGrid.mix(origin.right, to.getRight(), right ? front : back), to.getBottom() - squash);
    }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        if (selected < 0) return;
        lensAt(progress, lens);
        lensPaint.setBounds(Math.round(lens.left), Math.round(lens.top), Math.round(lens.right), Math.round(lens.bottom));
        lensPaint.draw(c);
    }
    @Override protected void onDetachedFromWindow() { if (travel != null) travel.cancel(); progress = 1; super.onDetachedFromWindow(); }
}
