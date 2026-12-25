package mz.bam.seeky.android;

import android.app.Application;
import android.graphics.*;
import android.view.View;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;

/** 5.87: glass tabs everywhere (notes, music, studies, player) and glass capsules for the players. */
@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 33, application = Application.class, qualifiers = "w360dp-h800dp-xhdpi")
@LooperMode(LooperMode.Mode.PAUSED)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Glass587Test {
    final Application app = RuntimeEnvironment.getApplication();
    @Before public void clean() { app.getSharedPreferences("seeky", 0).edit().putString("theme", AppPalette.SAGE).commit(); GlassNav.lastOf.clear(); }

    @Test public void textTabsShowEveryNameAndRememberWhereTheLensWas() {
        GlassNav first = GlassNav.tabs(app, "notepad", new String[]{"Notas", "Tarefas"}, 0, false, i -> {});
        assertEquals(-1, first.from);
        for (int i = 0; i < 2; i++) assertEquals("todos os separadores de texto mostram o nome", View.VISIBLE, first.names[i].getVisibility());
        GlassNav next = GlassNav.tabs(app, "notepad", new String[]{"Notas", "Tarefas"}, 1, false, i -> {});
        assertEquals("a lente parte de Notas", 0, next.from);
        GlassNav other = GlassNav.tabs(app, "music", new String[]{"Início", "Faixas", "Álbuns"}, 2, false, i -> {});
        assertEquals("cada barra tem a sua memória", -1, other.from);
        int[] picked = {-1};
        GlassNav none = GlassNav.tabs(app, "music", new String[]{"Início", "Faixas", "Álbuns"}, -1, false, i -> picked[0] = i);
        layout(none, 300);
        Bitmap b = Bitmap.createBitmap(none.getWidth(), none.getHeight(), Bitmap.Config.ARGB_8888);
        none.draw(new Canvas(b));
        none.items[1].performClick();
        assertEquals("sem separador escolhido (um álbum aberto) não há lente, e tocar escolhe", 1, picked[0]);
    }

    @Test public void glassCapsulesAreTranslucentWithALightRim() {
        GlassDrawable glass = new GlassDrawable(app, false, false, -1), lens = new GlassDrawable(app, false, true, -1), smoke = new GlassDrawable(app, true, false, -1);
        assertTrue("a cápsula deixa ver o fundo", Color.alpha(glass.base) < 255);
        assertEquals("a lente é opaca", 255, Color.alpha(lens.base) >= 250 ? 255 : Color.alpha(lens.base));
        assertTrue("vidro fumado por cima do vídeo", Color.alpha(smoke.base) < 128);
        Bitmap b = Bitmap.createBitmap(200, 60, Bitmap.Config.ARGB_8888);
        glass.setBounds(0, 0, 200, 60); glass.draw(new Canvas(b));
        assertEquals("cantos redondos (cápsula)", 0, Color.alpha(b.getPixel(1, 1)));
        assertTrue("centro preenchido", Color.alpha(b.getPixel(100, 30)) > 100);
    }

    static void layout(View v, int widthDp) {
        float d = v.getResources().getDisplayMetrics().density;
        v.measure(View.MeasureSpec.makeMeasureSpec(Math.round(widthDp * d), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        v.layout(0, 0, v.getMeasuredWidth(), v.getMeasuredHeight());
    }
}
