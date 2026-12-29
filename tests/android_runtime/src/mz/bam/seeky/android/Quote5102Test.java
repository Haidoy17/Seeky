package mz.bam.seeky.android;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.text.*;
import android.view.*;
import java.io.*;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;

/** 5.102: numa citação da Bíblia, só a passagem e a versão ficam em negrito e itálico. */
@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 33, qualifiers = "w360dp-h800dp-xhdpi", application = Application.class, shadows = {ReferenceDesign5150Test.LocalStorage.class})
@LooperMode(LooperMode.Mode.PAUSED)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Quote5102Test {
    static final String NOTE = "Salmos\n> Salmos 3:5 (Bíblia Portuguesa Mundial, revista e corrigida)\n> Eu me deitei e dormi. Acordei, pois o SENHOR me sustenta.\n3.5 diz algo muito profundo\n\n> Uma frase de um amigo\n\n> Salmos 23\n> O Senhor é o meu pastor";
    Application app = RuntimeEnvironment.getApplication();

    @Test public void onlyThePassageAndItsVersionStandOut() throws Exception {
        app.getSharedPreferences("seeky", 0).edit().putString("theme", AppPalette.QUARTZ).commit();
        ActivityController<NotepadActivity> c = Robolectric.buildActivity(NotepadActivity.class, new Intent(app, NotepadActivity.class).putExtra("new", true)); NotepadActivity n = c.get(); n.setTheme(android.R.style.Theme_Material_NoActionBar); c.setup();
        n.title.setText("Estudo"); n.body.setText(NOTE); n.styleNow(); Music5101Test.idle(100);
        View root = ((ViewGroup) n.findViewById(android.R.id.content)).getChildAt(0); ((ViewGroup) root.getParent()).removeView(root); Player591Test.shot(root, 720, 1600, "5102-citacao");
        Editable e = n.body.getText(); assertEquals("a nota guardada não muda", NOTE, e.toString());
        look(e, "Salmos 3:5", Typeface.BOLD_ITALIC); look(e, "corrigida", Typeface.BOLD_ITALIC); look(e, "Eu me", Typeface.NORMAL); look(e, "sustenta", Typeface.NORMAL); look(e, "3.5 diz", Typeface.NORMAL);
        look(e, "Uma frase", Typeface.ITALIC); look(e, "Salmos 23", Typeface.BOLD_ITALIC); look(e, "O Senhor é", Typeface.NORMAL);
        /* a referência em duas linhas não leva o espaço de cima duas vezes */
        Layout l = n.body.getLayout(); int first = l.getLineForOffset(NOTE.indexOf("Salmos 3:5")), second = first + 1, verse = l.getLineForOffset(NOTE.indexOf("Eu me"));
        assertEquals("a referência ocupa duas linhas", verse, second + 1); int step = l.getLineBaseline(second) - l.getLineBaseline(first), normal = l.getLineBaseline(verse + 1) - l.getLineBaseline(verse);
        assertTrue(step + " e " + normal, Math.abs(step - normal) <= 3);
        c.pause().stop().destroy();
    }
    static void look(Spanned e, String words, int style) { assertEquals(words, style, Tasks563Test.look(e, e.toString().indexOf(words))); }

    @Test public void theSameInReadingPdfAndWord() throws Exception {
        Spanned s = (Spanned) NotepadRender.render(app, NOTE, 0xff000000, 0xff777777, 0xff336655, 1f, 600, null);
        look(s, "Salmos 3:5", Typeface.BOLD_ITALIC); look(s, "corrigida", Typeface.BOLD_ITALIC); look(s, "Eu me", Typeface.NORMAL); look(s, "Uma frase", Typeface.ITALIC);
    }
}
