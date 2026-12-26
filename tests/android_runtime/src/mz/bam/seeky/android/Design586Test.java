package mz.bam.seeky.android;

import android.app.Application;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.io.FileOutputStream;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;

/** 5.86: thin monochrome line icons and calmer themes — an icon sheet and the home screen in every theme. */
@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 33, application = Application.class, qualifiers = "w360dp-h800dp-xhdpi", shadows = {ReferenceDesign5150Test.LocalStorage.class})
@LooperMode(LooperMode.Mode.PAUSED)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Design586Test {
    static final String[] ICONS = {"home","search","folder","book","course","more","pdf","document","word","excel","slides","image","video","audio","collection","android","dot","grid",
        "storage","refresh","settings","palette","note","tasks","calendar","clock","timer","star","heart","bookmark","pin","share","copy","paste","trash","edit","add","minus","close","check",
        "back","arrow","chevron","expand","collapse","undo","redo","play","pause","stop","skipnext","skipprev","shuffle","repeat","queue","lyrics","speaker","mic","tune","speed",
        "wifi","phone","usb","globe","lock","shield","eye","account","flash","sparkle","translate","dictionary","scan","camera","import","restore","widget","chart","filters","tools",
        "info","power","cards","quiz","contents","type","fit","aspect","rotate","screenrotate","float","motion","pdfbook","playfill","pausefill","heartfill"};
    ReferenceDesign5150Test f;
    MainActivity a;
    @Before public void before() throws Exception { f = new ReferenceDesign5150Test(); f.before(); a = f.a; }
    @After public void after() throws Exception { UiPanel.dismissAll(a); f.after(); }

    void save(View v, String name, int wdp, int hdp) throws Exception {
        float d = a.getResources().getDisplayMetrics().density; int w = Math.round(wdp * d), h = hdp < 0 ? 0 : Math.round(hdp * d);
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), hdp < 0 ? View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED) : View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        if (hdp < 0) h = v.getMeasuredHeight();
        v.layout(0, 0, w, h); Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); v.draw(new Canvas(b));
        try (FileOutputStream out = new FileOutputStream(System.getProperty("seeky.screenshot") + "-586-" + name + ".png")) { b.compress(Bitmap.CompressFormat.PNG, 100, out); }
        b.recycle();
    }

    @Test public void iconSheet() throws Exception {
        AppPalette look = AppPalette.of(a);
        LinearLayout sheet = new LinearLayout(a); sheet.setOrientation(LinearLayout.VERTICAL); sheet.setBackgroundColor(look.bg); sheet.setPadding(a.dp(8), a.dp(8), a.dp(8), a.dp(8));
        LinearLayout row = null;
        for (int i = 0; i < ICONS.length; i++) {
            if (i % 6 == 0) { row = new LinearLayout(a); sheet.addView(row, new LinearLayout.LayoutParams(-1, a.dp(64))); }
            LinearLayout cell = new LinearLayout(a); cell.setOrientation(LinearLayout.VERTICAL); cell.setGravity(Gravity.CENTER);
            cell.addView(new Icons(a, ICONS[i], look.ink), new LinearLayout.LayoutParams(a.dp(24), a.dp(24)));
            TextView t = new TextView(a); t.setText(ICONS[i]); t.setTextSize(8); t.setTextColor(look.muted); t.setGravity(Gravity.CENTER); cell.addView(t);
            row.addView(cell, new LinearLayout.LayoutParams(0, -1, 1));
        }
        save(sheet, "icones", 360, -1);
    }

    @Test public void homeInEveryTheme() throws Exception {
        for (String name : AppPalette.NAMES) {
            if (name.equals(AppPalette.SYSTEM) || name.equals(AppPalette.SCHEDULE)) continue;
            a.prefs.edit().putString("theme", name).apply(); a.colors(); a.render(); f.drain();
            AppPalette look = AppPalette.of(a);
            assertTrue(name + ": texto legível", AppPalette.contrast(look.ink, look.bg) >= 7);
            assertTrue(name + ": texto secundário legível", AppPalette.contrast(look.muted, look.bg) >= 4.5);
            View top = ((ViewGroup) a.shell).getChildAt(0); assertNull(name + ": 5.90, cabeçalho sem rectângulo de cor", top.getBackground()); assertFalse(name + ": sem descrição por baixo do logótipo", BooksToolsTest.labels(top).contains("O SEU ARQUIVO"));
            save(a.shell, "inicio-" + Modern5200Test.slug(name).replace(' ', '-'), 360, 800);
        }
    }

    @Test public void menusUseQuietLineIcons() throws Exception {
        for (String name : new String[]{AppPalette.SAGE, "Noite", "Âmbar"}) {
            a.prefs.edit().putString("theme", name).apply(); a.colors(); a.render(); f.drain();
            a.moreNavigation(); org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
            UiPanel panel = UiPanel.open.get(a).iterator().next();
            save(panel.root, "mais-" + Modern5200Test.slug(name), 360, 760);
            UiPanel.dismissAll(a);
            a.tab = "Ferramentas"; a.render(); f.drain();
            save(a.shell, "ferramentas-" + Modern5200Test.slug(name), 360, 800);
        }
    }

    @Test public void glassBarSlidesItsLensLikeADrop() throws Exception {
        String[] names = {"Início", "Pesquisa", "Explorar", "Livros", "Estudos", "Mais"}, icons = {"home", "search", "folder", "book", "course", "more"};
        LinearLayout sheet = new LinearLayout(a); sheet.setOrientation(LinearLayout.VERTICAL); sheet.setPadding(a.dp(12), a.dp(12), a.dp(12), a.dp(12));
        for (String theme : new String[]{AppPalette.SAGE, AppPalette.SAND, "Noite", AppPalette.GLASS, "Claro"}) {
            a.prefs.edit().putString("theme", theme).apply();
            GlassNav.last = -1;
            FrameLayout cell = new FrameLayout(a); cell.setBackgroundColor(AppPalette.of(a).bg); cell.setPadding(a.dp(10), a.dp(10), a.dp(10), a.dp(10));
            cell.addView(new GlassNav(a, names, icons, 0, i -> {}));
            sheet.addView(cell, new LinearLayout.LayoutParams(-1, -2));
        }
        a.prefs.edit().putString("theme", AppPalette.SAGE).apply();
        // the lens on its way from Início to Livros: stretched in the middle, settled at the end
        GlassNav.last = 0;
        GlassNav moving = new GlassNav(a, names, icons, 3, i -> {});
        assertEquals("parte do separador anterior", 0, moving.from);
        assertEquals("só o escolhido mostra o nome", android.view.View.VISIBLE, moving.names[3].getVisibility());
        assertEquals(android.view.View.GONE, moving.names[1].getVisibility());
        float d = a.getResources().getDisplayMetrics().density;
        moving.measure(View.MeasureSpec.makeMeasureSpec(Math.round(336 * d), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        moving.layout(0, 0, moving.getMeasuredWidth(), moving.getMeasuredHeight());
        android.graphics.RectF start = new android.graphics.RectF(), mid = new android.graphics.RectF(), end = new android.graphics.RectF();
        moving.lensAt(0, start); moving.lensAt(.45f, mid); moving.lensAt(1, end);
        assertTrue("a gota estica a meio caminho", mid.width() > start.width() && mid.width() > end.width() * 1.2f);
        assertTrue("e achata um pouco", mid.height() < end.height());
        assertEquals("termina no separador escolhido", moving.items[3].getLeft(), end.left, 2 * d);
        for (float t : new float[]{0, .25f, .45f, .7f, 1}) {
            moving.progress = t;
            FrameLayout cell = new FrameLayout(a); cell.setBackgroundColor(AppPalette.of(a).bg); cell.setPadding(a.dp(10), a.dp(6), a.dp(10), a.dp(6));
            Bitmap frame = Bitmap.createBitmap(moving.getWidth(), moving.getHeight(), Bitmap.Config.ARGB_8888); moving.draw(new Canvas(frame));
            android.widget.ImageView shot = new android.widget.ImageView(a); shot.setImageBitmap(frame); cell.addView(shot);
            sheet.addView(cell, new LinearLayout.LayoutParams(-1, -2));
        }
        save(sheet, "barra-vidro", 360, -1);
    }
}
