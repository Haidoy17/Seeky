package mz.bam.seeky.android;

import android.animation.*;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.view.*;

/** 5.99 · Fotografia sobre a própria cor desfocada, com cantos redondos quando está inteira; o dedo passa para a vizinha. */
final class PhotoView extends ZoomImageView {
    /** Quem sabe se há fotografia antes (-1) ou depois (1), e a abre. */
    interface Turner { boolean has(int step); void turn(int step); }
    final Turner turner;
    final float density, slop;
    final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path round = new Path();
    final RectF shown = new RectF();
    Bitmap glow;
    float slide, startX, startY;
    boolean sliding, several, framed = true;
    ValueAnimator motion;

    PhotoView(ReaderActivity a, Turner turner) {
        super(a);
        this.turner = turner;
        density = a.getResources().getDisplayMetrics().density;
        slop = ViewConfiguration.get(a).getScaledTouchSlop();
        line.setStyle(Paint.Style.STROKE); line.setStrokeWidth(density); line.setColor(0x40ffffff);
        setContentDescription(AppLanguage.text(a, "Fotografia. Dois dedos para ampliar; deslize para ver a seguinte."));
    }

    /** {@code small}: cópia pequena, que se reduz ainda mais para ficar só a mancha de cor. */
    void show(Drawable photo, Bitmap small) {
        if (motion != null) motion.cancel();
        glow = small == null ? null : ScanImage.soften(small);
        slide = 0; turns = 0;
        setImageDrawable(photo);
        fit();
    }

    /** Com as barras à vista a fotografia fica entre elas; sem barras ocupa o ecrã todo. */
    void frame(boolean bars, int top, int bottom) {
        framed = bars;
        int side = bars ? Math.round(12 * density) : 0;
        Rect to = bars ? new Rect(side, top, side, bottom) : new Rect(), from = new Rect(room);
        if (to.equals(from)) return;
        boolean whole = scale <= base * 1.02f;
        if (!whole || getWidth() == 0 || !ValueAnimator.areAnimatorsEnabled()) { room.set(to); if (whole) fit(); else apply(); return; }
        run(ValueAnimator.ofFloat(0, 1), v -> { room.set(mix(from.left, to.left, v), mix(from.top, to.top, v), mix(from.right, to.right, v), mix(from.bottom, to.bottom, v)); fit(); }, null);
    }
    private static int mix(int a, int b, float t) { return Math.round(a + (b - a) * t); }

    private interface Step { void at(float value); }
    private void run(ValueAnimator a, Step step, Runnable end) {
        if (motion != null) motion.end();
        motion = a;
        a.setDuration(190);
        a.setInterpolator(new android.view.animation.DecelerateInterpolator());
        a.addUpdateListener(x -> step.at((Float) x.getAnimatedValue()));
        a.addListener(new AnimatorListenerAdapter() {
            boolean stopped;
            @Override public void onAnimationCancel(Animator x) { stopped = true; }
            @Override public void onAnimationEnd(Animator x) { if (motion == a) motion = null; if (!stopped && end != null) end.run(); }
        });
        a.start();
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) { startX = e.getX(); startY = e.getY(); sliding = several = false; }
        if (e.getPointerCount() > 1) { several = true; if (sliding) { sliding = false; slide = 0; invalidate(); } }
        if (!several && scale <= base * 1.02f) {
            float dx = e.getX() - startX, dy = e.getY() - startY;
            if (action == MotionEvent.ACTION_MOVE && !sliding && Math.abs(dx) > slop * 1.5f && Math.abs(dx) > Math.abs(dy) * 1.4f) sliding = true;
            if (sliding && action == MotionEvent.ACTION_MOVE) { slide = turner.has(dx < 0 ? 1 : -1) ? dx : dx * .25f; invalidate(); }
            if (sliding && (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL)) {
                sliding = false;
                int step = dx < 0 ? 1 : -1;
                boolean go = action == MotionEvent.ACTION_UP && Math.abs(dx) > 60 * density && turner.has(step);
                run(ValueAnimator.ofFloat(slide, go ? -step * getWidth() : 0), v -> { slide = v; invalidate(); }, go ? () -> turner.turn(step) : null);
            }
        }
        return super.onTouchEvent(e);
    }

    @Override protected void onDraw(Canvas c) {
        c.drawColor(0xff0b0d12);
        if (glow != null) {
            float s = Math.max(getWidth() / (float) glow.getWidth(), getHeight() / (float) glow.getHeight());
            shown.set(0, 0, glow.getWidth() * s, glow.getHeight() * s);
            shown.offset((getWidth() - shown.width()) / 2, (getHeight() - shown.height()) / 2);
            paint.setAlpha(0x66);
            c.drawBitmap(glow, null, shown, paint);
        }
        Drawable d = getDrawable();
        if (d == null) return;
        shown.set(0, 0, d.getIntrinsicWidth(), d.getIntrinsicHeight());
        matrix.mapRect(shown);
        // ampliada, a curva desfaz-se: os cantos já estão fora do ecrã
        float r = framed && base > 0 ? 18 * density * Math.max(0, 1 - (scale / base - 1) * 4) : 0;
        r = Math.min(r, Math.min(shown.width(), shown.height()) / 4);
        int save = c.save();
        c.translate(slide, 0);
        if (r > 0) { round.reset(); round.addRoundRect(shown, r, r, Path.Direction.CW); c.clipPath(round); }
        super.onDraw(c);
        c.restoreToCount(save);
        if (r > 0) { float in = density / 2; c.drawRoundRect(shown.left + in + slide, shown.top + in, shown.right - in + slide, shown.bottom - in, r, r, line); }
    }
    @Override protected void onDetachedFromWindow() { if (motion != null) motion.cancel(); super.onDetachedFromWindow(); }
}
