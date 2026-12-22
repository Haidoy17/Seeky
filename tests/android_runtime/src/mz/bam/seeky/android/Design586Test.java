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
            if (!look.modern) { BrandSurface head = new BrandSurface(a, BrandSurface.HEADER); assertTrue(name + ": logótipo branco legível no cabeçalho", AppPalette.contrast(head.start, 0xffffffff) >= 7 && AppPalette.contrast(head.end, 0xffffffff) >= 7); }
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
}
