package mz.bam.seeky.android;

import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.view.*;
import android.widget.*;

/**
 * 5.105 · O que se desloca desfaz-se nas pontas, como fumo, em vez de ser cortado por uma linha recta. Serve para
 * qualquer lista ou página que role na vertical ({@link #scan} percorre um ecrã inteiro): a vista passa a ter uma
 * camada própria e as pontas dessa camada ficam transparentes, por isso vê-se o fundo que lá estiver, seja ele qual for.
 * Em repouso no princípio (ou no fim) nada se apaga.
 */
final class EdgeSmoke extends Drawable implements ViewTreeObserver.OnScrollChangedListener, View.OnAttachStateChangeListener {
    /** Quanto fica de cada linha, da ponta para dentro: começa em nada e acaba inteiro, sem se notar onde. */
    private static final int[] SHADE = {0xff000000, 0xeb000000, 0xad000000, 0x5c000000, 0x1f000000, 0x00000000};
    private static final float[] AT = {0, .16f, .38f, .62f, .84f, 1};
    private final View view; private final int most;
    private final Paint paint = new Paint(); private final Matrix place = new Matrix();
    private final LinearGradient smoke = new LinearGradient(0, 0, 0, 1, SHADE, AT, Shader.TileMode.CLAMP);
    int above, below;

    private EdgeSmoke(View v) {
        view = v; most = PlusUi.dp(v.getContext(), v instanceof CalmScrollView ? 26 : 46); /* no texto de um livro, só um pouco */
        paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT)); paint.setShader(smoke);
    }

    /** Todas as listas e páginas dentro de {@code root}; pode ser chamado as vezes que for preciso. */
    static void scan(View root) { scan(root, 0); }
    private static void scan(View v, int depth) {
        if (v == null || depth > 24 || v.getVisibility() == View.GONE) return;
        if (v instanceof ScrollView || v instanceof AbsListView) attach(v);
        if (v instanceof AbsListView || !(v instanceof ViewGroup) || v instanceof android.webkit.WebView) return;
        ViewGroup g = (ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) scan(g.getChildAt(i), depth + 1);
    }
    static void attach(View v) {
        Drawable now = v.getForeground();
        if (now instanceof EdgeSmoke) { ((EdgeSmoke) now).update(); return; }
        if (now != null || v.isVerticalFadingEdgeEnabled() || v.getBackground() != null) return; // com fundo próprio, apagava-se também o fundo
        EdgeSmoke s = new EdgeSmoke(v); v.setForeground(s); v.addOnAttachStateChangeListener(s);
        if (v.isAttachedToWindow()) s.onViewAttachedToWindow(v);
        s.update();
    }
    @Override public void onViewAttachedToWindow(View v) { v.getViewTreeObserver().removeOnScrollChangedListener(this); v.getViewTreeObserver().addOnScrollChangedListener(this); update(); }
    @Override public void onViewDetachedFromWindow(View v) { v.getViewTreeObserver().removeOnScrollChangedListener(this); }
    @Override public void onScrollChanged() { update(); }

    /** Quanto há escondido de cada lado, até ao comprimento do fumo. */
    void update() {
        int up = 0, down = 0, h = view.getHeight(), limit = Math.min(most, h / 5);
        if (h > 0 && view instanceof AbsListView) {
            AbsListView list = (AbsListView) view; int n = list.getChildCount();
            if (n > 0) {
                up = list.getFirstVisiblePosition() > 0 ? limit : list.getPaddingTop() - list.getChildAt(0).getTop();
                down = list.getLastVisiblePosition() < list.getCount() - 1 ? limit : list.getChildAt(n - 1).getBottom() - (h - list.getPaddingBottom());
            }
        } else if (h > 0 && ((ViewGroup) view).getChildCount() > 0) {
            up = view.getScrollY();
            down = ((ViewGroup) view).getChildAt(0).getHeight() + view.getPaddingTop() + view.getPaddingBottom() - h - up;
        }
        up = Math.max(0, Math.min(limit, up)); down = Math.max(0, Math.min(limit, down));
        if (up == above && down == below) return;
        above = up; below = down;
        int layer = up + down > 0 ? View.LAYER_TYPE_HARDWARE : View.LAYER_TYPE_NONE; if (view.getLayerType() != layer) view.setLayerType(layer, null);
        view.invalidate();
    }

    @Override public void draw(Canvas c) {
        if (above + below == 0 || view.getLayerType() == View.LAYER_TYPE_NONE) return;
        boolean clipped = ((ViewGroup) view).getClipToPadding();
        int w = view.getWidth(), top = clipped ? view.getPaddingTop() : 0, bottom = view.getHeight() - (clipped ? view.getPaddingBottom() : 0);
        int kept = c.save(); c.translate(view.getScrollX(), view.getScrollY()); // o sistema desenha isto junto com o conteúdo já deslocado
        if (above > 0) { place.setScale(1, above); place.postTranslate(0, top); smoke.setLocalMatrix(place); c.drawRect(0, top, w, top + above, paint); }
        if (below > 0) { place.setScale(1, -below); place.postTranslate(0, bottom); smoke.setLocalMatrix(place); c.drawRect(0, bottom - below, w, bottom, paint); }
        c.restoreToCount(kept);
    }
    @Override public void setAlpha(int alpha) {}
    @Override public void setColorFilter(ColorFilter filter) {}
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
