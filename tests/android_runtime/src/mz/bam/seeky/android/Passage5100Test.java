package mz.bam.seeky.android;

import android.app.Application;
import android.app.Dialog;
import android.content.Intent;
import android.graphics.*;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import java.io.FileOutputStream;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowDialog;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

/** 5.100: qualquer trecho encontra a passagem (curto, comprido, com erros) e o menu Inserir passagem fica alinhado. */
@RunWith(RobolectricTestRunner.class)
@Config(manifest=Config.NONE,sdk=33,application=Application.class,qualifiers="w360dp-h800dp-mdpi")
@LooperMode(LooperMode.Mode.PAUSED)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Passage5100Test {
    BibleStudyActivity a;ActivityController<BibleStudyActivity> controller;Application app;long noteId;final List<ActivityController<?>> others=new ArrayList<>();

    @Before public void setup()throws Exception{
        BibleFinder.forget();WorkspaceEpoch.value=0;WorkspaceEpoch.restoring=false;
        app=RuntimeEnvironment.getApplication();
        app.getSharedPreferences("seeky",0).edit().clear().apply();app.getSharedPreferences("notepad",0).edit().clear().apply();
        try(PlusStore db=new PlusStore(app)){
            long id=db.save("bible_sources",StudyStore.values("title","Almeida Teste","created",1));
            String[][] v={{"Génesis","1","1","No princípio criou Deus os céus e a terra."},{"João","1","1","No princípio era o Verbo, e o Verbo estava com Deus, e o Verbo era Deus."},{"João","3","14","E, como Moisés levantou a serpente no deserto, assim importa que o Filho do Homem seja levantado,"},
                {"João","3","15","Para que todo aquele que nele crê não pereça, mas tenha a vida eterna."},{"João","3","16","Porque Deus amou o mundo de tal maneira que deu o seu Filho unigénito, para que todo aquele que nele crê não pereça, mas tenha a vida eterna."},
                {"João","3","17","Porque Deus enviou o seu Filho ao mundo não para que condenasse o mundo, mas para que o mundo fosse salvo por ele."},{"João","14","4","Mesmo vós sabeis para onde vou e conheceis o caminho."},{"João","14","6","Disse-lhe Jesus: Eu sou o caminho, e a verdade, e a vida. Ninguém vem ao Pai senão por mim."},
                {"Salmos","23","1","O Senhor é o meu pastor; nada me faltará."},{"Salmos","23","2","Deitar-me faz em verdes pastos, guia-me mansamente a águas tranquilas."},{"Salmos","100","3","Sabei que o Senhor é Deus; somos povo seu e ovelhas do seu pasto."},{"Hebreus","10","25","Não deixando a nossa congregação, como é costume de alguns."}};
            for(String[] x:v)db.save("bible_verses",StudyStore.values("source",id,"book",x[0],"chapter",Integer.parseInt(x[1]),"verse",Integer.parseInt(x[2]),"value",x[3]));
        }
        NotepadStore.Note n=new NotepadStore.Note();n.title="Sunday Service";n.body="Reverendo Dawood";n.folder="Sermões";n.pinned=true;noteId=NotepadStore.save(app,n);
        NotepadActivity.markInUse(app,noteId,"Sunday Service");
        controller=Robolectric.buildActivity(BibleStudyActivity.class);a=controller.get();a.setTheme(android.R.style.Theme_Material_NoActionBar);controller.create().start().resume().visible();drain();
    }
    @After public void close(){UiDialog.dismissAll(a);for(ActivityController<?> c:others)c.pause().stop().destroy();controller.pause().stop().destroy();}
    void drain()throws Exception{for(int i=0;i<6;i++){PlusUi.WORK.submit(()->{}).get(20,TimeUnit.SECONDS);PassageLookup.SEARCH.submit(()->{}).get(20,TimeUnit.SECONDS);PassageLookup.WORK.submit(()->{}).get(20,TimeUnit.SECONDS);shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(200));}}
    static String labels(View v){return BooksToolsTest.labels(v);}
    /** O painel com a altura que pede, no dobro da resolução. */
    void capture(UiDialog d,String name)throws Exception{
        View v=d.root;int w=336,h=Math.min(d.desired,680);v.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));v.layout(0,0,w,h);
        Bitmap b=Bitmap.createBitmap(w*2,h*2,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(b);c.drawColor(0xffb4b0ad);c.scale(2,2);v.draw(c);
        try(FileOutputStream out=new FileOutputStream(System.getProperty("seeky.screenshot")+"-51000-"+name+".png")){b.compress(Bitmap.CompressFormat.PNG,100,out);}
    }
    View dialogView(){Dialog d=ShadowDialog.getLatestDialog();assertNotNull(d);return d.getWindow().getDecorView();}

    static List<String> titles(PassageLookup l){List<String> out=new ArrayList<>();for(int i=0;i<l.hits.getChildCount();i++){CharSequence d=l.hits.getChildAt(i).getContentDescription();if(d!=null)out.add(d.toString().split("\\. ")[0]);}return out;}
    void type(PassageLookup l,String text)throws Exception{l.input.setText(text);drain();}

    @Test public void anySnippetFindsItsPassage()throws Exception{
        PassageLookup l=new PassageLookup(a,null,null);l.open("");drain();
        String[][] asked={{"pastor","Salmos 23:1"},{"eu sou o caminho","João 14:6"},{"eu sou","João 14:6"},{"no princípio era","João 1:1"},{"nada me falt","Salmos 23:1"},{"o senhor e meu pastro","Salmos 23:1"},{"amou o mundo","João 3:16"},
            {"não deixando a congregassão","Hebreus 10:25"},{"Porque Deus amou o mundo de tal maneira que deu o seu Filho unigénito, para que todo aquele que nele crê não pereça, mas tenha a vida eterna","João 3:16"},
            {"O Senhor é meu pastor, nada me faltará. Deitar-me faz em verdes pastos, guia-me mansamente a águas tranquilas","Salmos 23:1-2"}};
        for(String[] q:asked){type(l,q[0]);assertFalse(q[0],titles(l).isEmpty());assertEquals(q[0],q[1],titles(l).get(0));}
        type(l,"xyzw qwrt");assertTrue(titles(l).isEmpty());assertTrue(labels(l.hits),labels(l.hits).contains("Não há nada parecido"));
        assertFalse("uma palavra só não é certeza",BibleFinder.confident(BibleFind.local(app,"mundo",5)));
    }
    @Test public void aSnippetOpensAndTheListIsOneTouchBack()throws Exception{
        PassageLookup l=new PassageLookup(a,null,null);l.open("filho");drain();int many=titles(l).size();assertTrue(many>=3);
        l.hits.getChildAt(1).performClick();drain();
        assertEquals(View.GONE,l.hits.getVisibility());assertEquals(View.VISIBLE,l.result.getVisibility());assertEquals(View.VISIBLE,l.back.getVisibility());assertNotNull(l.ref);assertEquals("o trecho continua escrito","filho",l.input.getText().toString());
        l.back.performClick();drain();assertEquals(View.VISIBLE,l.hits.getVisibility());assertEquals(View.GONE,l.result.getVisibility());assertEquals(many,titles(l).size());assertNull(l.ref);
        type(l,"Jo 3:16");assertEquals(View.VISIBLE,l.result.getVisibility());assertEquals(View.GONE,l.back.getVisibility());assertEquals("João 3:16",l.ref.title);
    }
    @Test public void severalVersesGoIntoTheNoteTogether()throws Exception{
        PassageLookup l=new PassageLookup(a,null,null);l.open("O Senhor é meu pastor, nada me faltará. Deitar-me faz em verdes pastos, guia-me mansamente");drain();
        assertEquals("Salmos 23:1-2",titles(l).get(0));l.hits.getChildAt(1).performClick();drain();l.toNote.performClick();drain();
        String body=NotepadStore.load(app,noteId).body;assertTrue(body,body.contains("> Salmos 23:1-2")&&body.contains("nada me faltará")&&body.contains("verdes pastos"));
    }
    @Test public void theMenuIsAligned()throws Exception{
        for(String look:new String[]{"Claro","Escuro"}){
            app.getSharedPreferences("seeky",0).edit().putString("theme",look).apply();
            PassageLookup l=new PassageLookup(a,null,null);l.open("");drain();capture(l.dialog,"vazio-"+look);
            View name=l.noteLine.getChildAt(1);assertEquals("a letra fica ao meio da etiqueta",l.noteLine.getHeight()/2f,name.getTop()+name.getHeight()/2f,1.5f);assertTrue(l.noteLine.getChildAt(0).getLeft()>=11);
            assertEquals("o exemplo cabe",1,l.input.getLineCount());assertTrue(l.input.getPaint().measureText(l.input.getHint().toString())<=l.input.getWidth()-l.input.getPaddingLeft()-l.input.getPaddingRight());
            type(l,"amou o mundo");capture(l.dialog,"curto-"+look);
            type(l,"O Senhor é meu pastor, nada me faltará. Deitar-me faz em verdes pastos, guia-me mansamente a águas tranquilas");capture(l.dialog,"comprido-"+look);assertTrue(l.input.getLineCount()>1);
            l.hits.getChildAt(1).performClick();drain();capture(l.dialog,"passagem-"+look);l.savedToNote=true;l.dialog.dismiss();drain();
        }
    }
}
