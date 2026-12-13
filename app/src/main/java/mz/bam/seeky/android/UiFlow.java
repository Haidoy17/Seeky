package mz.bam.seeky.android;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;

/** 5.82 · Children side by side that wrap onto the next line when the row is full (chips that are never cut). */
final class UiFlow extends ViewGroup {
    final int hGap, vGap;
    UiFlow(Context c, int hGap, int vGap) { super(c); this.hGap = hGap; this.vGap = vGap; }
    @Override protected void onMeasure(int w, int h) {
        int max = MeasureSpec.getSize(w) - getPaddingLeft() - getPaddingRight(); boolean bounded = MeasureSpec.getMode(w) != MeasureSpec.UNSPECIFIED;
        int x = 0, y = 0, line = 0, widest = 0;
        for (int i = 0; i < getChildCount(); i++) {
            View v = getChildAt(i); if (v.getVisibility() == GONE) continue;
            LayoutParams lp = v.getLayoutParams(); v.measure(MeasureSpec.makeMeasureSpec(bounded ? max : 0, bounded ? MeasureSpec.AT_MOST : MeasureSpec.UNSPECIFIED), lp != null && lp.height > 0 ? MeasureSpec.makeMeasureSpec(lp.height, MeasureSpec.EXACTLY) : MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
            int cw = v.getMeasuredWidth(), ch = v.getMeasuredHeight();
            if (bounded && x > 0 && x + cw > max) { x = 0; y += line + vGap; line = 0; }
            x += cw + hGap; line = Math.max(line, ch); widest = Math.max(widest, x - hGap);
        }
        setMeasuredDimension(resolveSize(widest + getPaddingLeft() + getPaddingRight(), w), resolveSize(y + line + getPaddingTop() + getPaddingBottom(), h));
    }
    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int max = r - l - getPaddingLeft() - getPaddingRight(), x = 0, y = 0, line = 0;
        for (int i = 0; i < getChildCount(); i++) {
            View v = getChildAt(i); if (v.getVisibility() == GONE) continue;
            int cw = v.getMeasuredWidth(), ch = v.getMeasuredHeight();
            if (x > 0 && x + cw > max) { x = 0; y += line + vGap; line = 0; }
            v.layout(getPaddingLeft() + x, getPaddingTop() + y, getPaddingLeft() + x + cw, getPaddingTop() + y + ch);
            x += cw + hGap; line = Math.max(line, ch);
        }
    }
}
