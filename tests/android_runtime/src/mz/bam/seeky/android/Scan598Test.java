package mz.bam.seeky.android;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;
import android.app.Application;
import android.graphics.*;
import android.os.Looper;
import android.view.*;
import java.util.concurrent.TimeUnit;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.*;

/** 5.98: digitalizador em vidro, com as páginas dentro da moldura e o efeito escolhido à vista. */
@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 33, application = Application.class, qualifiers = "w360dp-h800dp-xhdpi", shadows = {ReferenceDesign5150Test.LocalStorage.class})
@LooperMode(LooperMode.Mode.PAUSED)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Scan598Test {
    ReferenceDesign5150Test f; ActivityController<ScanActivity> c; ScanActivity s;
    @Before public void before() throws Exception {
        f = new ReferenceDesign5150Test(); f.before(); c = Robolectric.buildActivity(ScanActivity.class); s = c.get();
        s.setTheme(android.R.style.Theme_Material_NoActionBar); c.create().start().resume().visible(); ScanProvider.dir(s).mkdirs();
    }
    @After public void after() throws Exception { UiPanel.dismissAll(s); c.pause().stop().destroy(); f.after(); }

    ScanActivity.Page page(String name, int w, int h, int top) throws Exception {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); Canvas cv = new Canvas(b); cv.drawColor(0xfff4f1ea); Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(top); cv.drawRect(0, 0, w, h * .28f, p); p.setColor(0xff33383d); for (int y = (int) (h * .36f); y < h * .9f; y += h / 14) cv.drawRect(w * .1f, y, w * .85f, y + h / 90f, p);
        ScanActivity.Page out = new ScanActivity.Page(); out.photo = Features5240Test.jpeg(ScanProvider.dir(s), name, b); out.corners = ScanActivity.full(b); out.settings = new ScanFilters.Settings(); out.settings.filter = 1; return out;
    }
    void settle() throws Exception { for (int i = 0; i < 2; i++) { s.work.submit(() -> {}).get(30, TimeUnit.SECONDS); shadowOf(Looper.getMainLooper()).idleFor(600, TimeUnit.MILLISECONDS); } }
    static View find(View v, String description) {
        if (description.equals(String.valueOf(v.getContentDescription()))) return v;
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) { View r = find(((ViewGroup) v).getChildAt(i), description); if (r != null) return r; }
        return null;
    }
    static void inside(ViewGroup g) {
        for (int i = 0; i < g.getChildCount(); i++) { View v = g.getChildAt(i); assertTrue("dentro do cartão: " + v, v.getLeft() >= 0 && v.getTop() >= 0 && v.getRight() <= g.getWidth() && v.getBottom() <= g.getHeight()); if (v instanceof ViewGroup) inside((ViewGroup) v); }
    }

    @Test public void theThreeScreensInGlass() throws Exception {
        s.pages.add(page("shot_1.jpg", 700, 1050, 0xff0f9fbf)); s.pages.add(page("shot_2.jpg", 400, 1050, 0xff8a5a3c)); s.pages.add(page("shot_3.jpg", 1000, 640, 0xff3f6f4f));
        s.show(ScanActivity.PAGES); settle();
        View root = ((ViewGroup) s.findViewById(android.R.id.content)).getChildAt(0);
        f.capture(root, "vidro-paginas-598", 720, 1500);
        for (int i = 1; i <= 3; i++) { ViewGroup card = (ViewGroup) find(root, "Página " + i + ". " + ScanFilters.NAMES[1]); assertNotNull("" + i, card); inside(card); }
        s.pages.get(0).settings.filter = 5; s.editPage(0, ScanActivity.EDIT); settle();
        f.capture(root, "vidro-efeitos-598", 720, 1500); shadowOf(Looper.getMainLooper()).idleFor(300, TimeUnit.MILLISECONDS); f.capture(root, "vidro-efeitos-598", 720, 1500);
        View chip = find(root, ScanFilters.NAMES[5]); assertTrue(chip.isSelected());
        Rect seen = new Rect(); assertTrue("o efeito escolhido está à vista", chip.getGlobalVisibleRect(seen) && seen.width() == chip.getWidth());
        s.show(ScanActivity.CROP); f.capture(root, "vidro-recortar-598", 720, 1500);
        s.exportPanel(); settle(); f.capture(UiPanel.open.get(s).iterator().next().root, "vidro-exportar-598", 672, 1180);
    }
}
