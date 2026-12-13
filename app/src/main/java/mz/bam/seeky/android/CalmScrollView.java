package mz.bam.seeky.android;

import android.content.Context;
import android.graphics.Rect;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * 5.84 · The scroll of a book or of the Bible. A selectable text inside a ScrollView takes the focus when it is
 * touched and Android then "brings the cursor into view" — the page shook during a drag and jumped back to the
 * top where the cursor was. Here the page moves only with the finger: requests to show the cursor are honoured
 * only while words are being selected (so the selection handles still carry the page), and never for the whole
 * text at once. {@link #touched} tells a late "restore the place" that the reader has already moved on.
 */
class CalmScrollView extends ScrollView {
    boolean touched;
    CalmScrollView(Context c) { super(c); }
    @Override public boolean dispatchTouchEvent(MotionEvent e) { if (e.getActionMasked() == MotionEvent.ACTION_DOWN) touched = true; return super.dispatchTouchEvent(e); }
    static boolean selecting(View v) { if (!(v instanceof TextView)) return false; TextView t = (TextView) v; int a = t.getSelectionStart(), b = t.getSelectionEnd(); return a >= 0 && b >= 0 && a != b; }
    @Override public boolean requestChildRectangleOnScreen(View child, Rect rect, boolean immediate) { return selecting(child) && super.requestChildRectangleOnScreen(child, rect, immediate); }
    @Override protected int computeScrollDeltaToGetChildRectOnScreen(Rect rect) {
        if (rect == null || rect.height() >= getHeight() - getPaddingTop() - getPaddingBottom()) return 0; // the whole text: nothing to bring into view
        return super.computeScrollDeltaToGetChildRectOnScreen(rect);
    }
    /** A place restored after the text is laid out, unless the reader already started moving the page. */
    static void restoreTo(ScrollView s, int y) { if (!(s instanceof CalmScrollView && ((CalmScrollView) s).touched)) s.scrollTo(0, y); }
}
