package mz.bam.seeky.android;

import android.content.Context;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.widget.ListView;

/**
 * 5.92 · Lista de faixas com deslocação rápida. O Android reserva 48 dp à direita para essa barra e ficava
 * com todos os toques nos ⋮ das listas longas. Aqui, tocar é do botão; só arrastar é que move a barra.
 */
final class TrackList extends ListView {
    final int zone, slop;
    MotionEvent held;
    boolean moving;

    TrackList(Context c) {
        super(c);
        zone = Math.round(48 * c.getResources().getDisplayMetrics().density);
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
    }

    void drop() { if (held != null) { held.recycle(); held = null; } }

    @Override public boolean onInterceptTouchEvent(MotionEvent e) {
        int what = e.getActionMasked();
        if (what == MotionEvent.ACTION_DOWN) {
            drop();
            if (isFastScrollEnabled() && !moving && e.getX() > getWidth() - zone) { held = MotionEvent.obtain(e); return false; }
        } else if (held != null) {
            if (what == MotionEvent.ACTION_UP || what == MotionEvent.ACTION_CANCEL) { drop(); return false; }
            if (Math.abs(e.getY() - held.getY()) <= slop) return false;
            boolean taken = super.onInterceptTouchEvent(held);
            drop();
            if (taken) return true;
        }
        return super.onInterceptTouchEvent(e);
    }
}
