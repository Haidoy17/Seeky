package mz.bam.seeky.android;

import android.app.Activity;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.view.*;
import java.util.WeakHashMap;

/**
 * 5.90 · Barras do sistema (hora, rede, navegação), num só sítio e para todas as marcas. A partir do Android 15 o
 * sistema desenha a aplicação por baixo das barras e ignora setStatusBarColor: sem isto o conteúdo tapa a hora e a rede.
 * Cada ecrã diz só as cores ({@link #paint}); aqui reserva-se o espaço das barras, do recorte da câmara e do teclado,
 * pinta-se por baixo delas e escolhem-se símbolos claros ou escuros conforme a cor.
 */
final class SystemBars {
    private static final WeakHashMap<Activity, int[]> COLORS = new WeakHashMap<>();
    private static final WeakHashMap<Activity, Boolean> INSTALLED = new WeakHashMap<>(), FULL = new WeakHashMap<>();

    static void paint(Activity a, int top, int bottom) {
        COLORS.put(a, new int[]{top, bottom});
        Window w = a.getWindow();
        w.setStatusBarColor(top);
        w.setNavigationBarColor(bottom);
        if (Build.VERSION.SDK_INT >= 29) w.setNavigationBarContrastEnforced(false);
        boolean darkTop = bright(top), darkBottom = bright(bottom);
        View decor = w.getDecorView();
        int flags = decor.getSystemUiVisibility();
        flags = darkTop ? flags | View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR : flags & ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        flags = darkBottom ? flags | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : flags & ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        decor.setSystemUiVisibility(flags);
        if (Build.VERSION.SDK_INT >= 30 && w.getInsetsController() != null) {
            int both = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            w.getInsetsController().setSystemBarsAppearance((darkTop ? WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS : 0) | (darkBottom ? WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS : 0), both);
        }
        View content = a.findViewById(android.R.id.content);
        if (content != null) content.invalidate();
    }

    /** O fundo pede símbolos escuros. */
    static boolean bright(int color) { return AppPalette.contrast(color | 0xff000000, 0xff000000) > AppPalette.contrast(color | 0xff000000, 0xffffffff); }

    /** O vídeo ocupa o ecrã inteiro e trata ele próprio das margens dos controlos. */
    static void fullScreen(Activity a) { FULL.put(a, true); }

    static void install(Activity a) {
        if (Build.VERSION.SDK_INT < 35 || INSTALLED.containsKey(a) || a instanceof FlashActivity || a instanceof PassageActivity) return; // estas duas são transparentes: só mostram uma folha
        View content = a.findViewById(android.R.id.content);
        if (content == null) return;
        INSTALLED.put(a, true);
        content.setBackground(new Strips(a, content));
        int mode = a.getWindow().getAttributes().softInputMode;
        if ((mode & WindowManager.LayoutParams.SOFT_INPUT_MASK_ADJUST) == WindowManager.LayoutParams.SOFT_INPUT_ADJUST_UNSPECIFIED) a.getWindow().setSoftInputMode(mode | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        content.setOnApplyWindowInsetsListener((v, insets) -> {
            if (FULL.containsKey(a)) { v.setPadding(0, 0, 0, 0); return insets; }
            android.graphics.Insets b = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            int bottom = b.bottom;
            /* gestos: só há o traço fino, não é preciso reservar a faixa toda no ecrã principal */
            if (a instanceof MainActivity && insets.getInsets(WindowInsets.Type.tappableElement()).bottom == 0) bottom = Math.min(bottom, PlusUi.dp(a, 16));
            int adjust = a.getWindow().getAttributes().softInputMode & WindowManager.LayoutParams.SOFT_INPUT_MASK_ADJUST;
            if (adjust != WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING && adjust != WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN) bottom = Math.max(bottom, insets.getInsets(WindowInsets.Type.ime()).bottom);
            v.setPadding(b.left, b.top, b.right, bottom);
            v.invalidate();
            /* os ecrãs por dentro já não precisam de reservar nada */
            android.graphics.Insets none = android.graphics.Insets.NONE;
            return new WindowInsets.Builder(insets).setInsets(WindowInsets.Type.systemBars(), none).setInsets(WindowInsets.Type.displayCutout(), none).setInsets(WindowInsets.Type.ime(), none).build();
        });
        content.requestApplyInsets();
    }

    /** Pinta só as faixas das barras; o resto fica como o ecrã o desenhou. */
    static final class Strips extends Drawable {
        final java.lang.ref.WeakReference<Activity> owner; final View view; final Paint paint = new Paint();
        Strips(Activity a, View view) { owner = new java.lang.ref.WeakReference<>(a); this.view = view; }
        @Override public void draw(Canvas c) {
            Activity a = owner.get(); int[] color = a == null ? null : COLORS.get(a);
            if (a != null && color == null) { int bg = AppPalette.of(a).bg; color = new int[]{bg, bg}; }
            if (color == null) return;
            int w = view.getWidth(), h = view.getHeight(), top = view.getPaddingTop(), bottom = h - view.getPaddingBottom();
            paint.setColor(color[1]);
            c.drawRect(0, top, view.getPaddingLeft(), bottom, paint);
            c.drawRect(w - view.getPaddingRight(), top, w, bottom, paint);
            c.drawRect(0, bottom, w, h, paint);
            paint.setColor(color[0]);
            c.drawRect(0, 0, w, top, paint);
        }
        @Override public boolean getPadding(Rect p) { return false; }
        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(ColorFilter filter) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
    private SystemBars() {}
}
