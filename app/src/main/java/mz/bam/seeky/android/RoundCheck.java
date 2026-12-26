package mz.bam.seeky.android;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;

/** 5.93 · Visto redondo das listas: círculo fino por marcar, círculo cheio com ✓ quando marcado. */
final class RoundCheck extends Drawable {
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    final float d;
    final int accent, on, idle;
    boolean checked;

    RoundCheck(Context c) {
        AppPalette look = AppPalette.of(c);
        d = c.getResources().getDisplayMetrics().density;
        accent = look.accent;
        on = look.onAccent;
        idle = look.muted & 0xffffff | 0x73000000;
    }

    @Override public boolean isStateful() { return true; }
    @Override protected boolean onStateChange(int[] state) {
        boolean now = false;
        for (int s : state) if (s == android.R.attr.state_checked) now = true;
        if (now == checked) return false;
        checked = now;
        invalidateSelf();
        return true;
    }

    @Override public void draw(Canvas c) {
        float x = getBounds().exactCenterX(), y = getBounds().exactCenterY(), r = 10 * d;
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStyle(checked ? Paint.Style.FILL : Paint.Style.STROKE);
        p.setStrokeWidth(1.4f * d);
        p.setColor(checked ? accent : idle);
        c.drawCircle(x, y, r, p);
        if (!checked) return;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2 * d);
        p.setColor(on);
        c.drawLine(x - 4.2f * d, y + .3f * d, x - 1.2f * d, y + 3.3f * d, p);
        c.drawLine(x - 1.2f * d, y + 3.3f * d, x + 4.4f * d, y - 3 * d, p);
    }

    @Override public int getIntrinsicWidth() { return Math.round(32 * d); }
    @Override public int getIntrinsicHeight() { return Math.round(32 * d); }
    @Override public void setAlpha(int alpha) {}
    @Override public void setColorFilter(ColorFilter filter) {}
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
