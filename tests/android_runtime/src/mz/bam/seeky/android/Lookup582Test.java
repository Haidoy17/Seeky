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

/** 5.82: Consultar passagem — instant and offline, into the note in use (asking on close), in the Flash, and the note's header chips. */
@RunWith(RobolectricTestRunner.class)
@Config(manifest=Config.NONE,sdk=33,application=Application.class,qualifiers="w360dp-h800dp-mdpi")
@LooperMode(LooperMode.Mode.PAUSED)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Lookup582Test {
    BibleStudyActivity a;ActivityController<BibleStudyActivity> controller;Application app;long noteId;final List<ActivityController<?>> others=new ArrayList<>();

    @Before public void setup()throws Exception{
        WorkspaceEpoch.value=0;WorkspaceEpoch.restoring=false;
        app=RuntimeEnvironment.getApplication();
        app.getSharedPreferences("seeky",0).edit().clear().apply();app.getSharedPreferences("notepad",0).edit().clear().apply();
        try(PlusStore db=new PlusStore(app)){
            long id=db.save("bible_sources",StudyStore.values("title","Almeida Teste","created",1));
            db.save("bible_verses",StudyStore.values("source",id,"book","Hebreus","chapter",10,"verse",25,"value","Não deixando a nossa congregação, como é costume de alguns."));
            db.save("bible_verses",StudyStore.values("source",id,"book","João","chapter",3,"verse",16,"value","Porque Deus amou o mundo de tal maneira que deu o seu Filho."));
            db.save("bible_verses",StudyStore.values("source",id,"book","Salmos","chapter",23,"verse",1,"value","O Senhor é o meu pastor; nada me faltará."));
        }
        NotepadStore.Note n=new NotepadStore.Note();n.title="Sunday Service";n.body="Reverendo Dawood";n.folder="Sermões";n.pinned=true;noteId=NotepadStore.save(app,n);
        NotepadActivity.markInUse(app,noteId,"Sunday Service");
        controller=Robolectric.buildActivity(BibleStudyActivity.class);a=controller.get();a.setTheme(android.R.style.Theme_Material_NoActionBar);controller.create().start().resume().visible();drain();
    }
    @After public void close(){UiDialog.dismissAll(a);for(ActivityController<?> c:others)c.pause().stop().destroy();controller.pause().stop().destroy();}
    void drain()throws Exception{for(int i=0;i<6;i++){PlusUi.WORK.submit(()->{}).get(20,TimeUnit.SECONDS);PassageLookup.WORK.submit(()->{}).get(20,TimeUnit.SECONDS);shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(200));}}
    static String labels(View v){return BooksToolsTest.labels(v);}
    void capture(View v,String name,int height)throws Exception{
        v.measure(View.MeasureSpec.makeMeasureSpec(360,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(height,View.MeasureSpec.AT_MOST));v.layout(0,0,360,v.getMeasuredHeight());
        Bitmap b=Bitmap.createBitmap(360,Math.max(1,v.getMeasuredHeight()),Bitmap.Config.ARGB_8888);new Canvas(b).drawColor(0xff2a2d33);v.draw(new Canvas(b));
        try(FileOutputStream out=new FileOutputStream(System.getProperty("seeky.screenshot")+"-5820-"+name+".png")){b.compress(Bitmap.CompressFormat.PNG,100,out);}
    }
    View dialogView(){Dialog d=ShadowDialog.getLatestDialog();assertNotNull(d);return d.getWindow().getDecorView();}

    @Test public void typingShowsThePassageAtOnceAndItGoesIntoTheNoteInUse()throws Exception{
        PassageLookup lookup=new PassageLookup(a,null,null);lookup.open("Hb 10:25");drain();
        String l=labels(dialogView());
        assertTrue(l,l.contains("Hebreus 10:25")&&l.contains("Não deixando a nossa congregação")&&l.contains("Almeida Teste"));
        assertTrue(l,l.contains("Nota em uso: Sunday Service")&&l.contains("Guardar na nota «Sunday Service»"));
        assertTrue(l,l.contains("Copiar")&&l.contains("Partilhar")&&l.contains("Capítulo inteiro")&&l.contains("Mais opções")&&l.contains("Decorar")&&l.contains("Guardar")&&l.contains("Ler na Bíblia"));
        capture(dialogView(),"consultar",800);
        lookup.toNote.performClick();drain();
        assertTrue(NotepadStore.load(app,noteId).body,NotepadStore.load(app,noteId).body.contains("> Hebreus 10:25 (Almeida Teste)\n> Não deixando a nossa congregação"));
        lookup.input.setText("Jo 3:16");drain();
        assertTrue(labels(dialogView()).contains("Porque Deus amou o mundo"));
        lookup.dialog.dismiss();drain();
        String ask=labels(dialogView());assertTrue(ask,ask.contains("Guardar na nota?")&&ask.contains("João 3:16")&&ask.contains("Não guardar"));
        capture(dialogView(),"perguntar",400);
        View save=PageTurnTest.findDescription(dialogView(),"Guardar");if(save==null)save=findText(dialogView(),"Guardar");assertNotNull(save);save.performClick();drain();
        String body=NotepadStore.load(app,noteId).body;assertTrue(body,body.contains("> João 3:16 (Almeida Teste)")&&body.indexOf("Hebreus")<body.indexOf("João"));
        assertEquals(Arrays.asList("João 3:16","Hebreus 10:25"),PassageLookup.recent(app).subList(0,2));
    }
    @Test public void withoutANoteInUseItOffersANewNoteAndClosesWithoutAsking()throws Exception{
        NotepadActivity.clearInUse(app);
        PassageLookup lookup=new PassageLookup(a,null,null);lookup.open("Sl 23:1");drain();
        String l=labels(dialogView());assertTrue(l,l.contains("O Senhor é o meu pastor")&&l.contains("Nova nota com a passagem")&&!l.contains("Nota em uso"));
        int before=ShadowDialog.getShownDialogs().size();lookup.dialog.dismiss();drain();assertEquals(before,ShadowDialog.getShownDialogs().size());
    }
    @Test public void theFlashHasAPassageButtonAndTheNoteHeaderChipsWrap()throws Exception{
        int[] asked={0};
        FlashPanelView panel=new FlashPanelView(a,new FlashPanelView.Actions(){public void close(){}public void open(){}public void stop(){}public void mode(boolean f){}public void folders(){}public void category(String c){}public void passage(){asked[0]++;}});
        View b=PageTurnTest.findDescription(panel,"Consultar passagem bíblica");assertNotNull(b);b.performClick();assertEquals(1,asked[0]);
        ActivityController<NotepadActivity> c=Robolectric.buildActivity(NotepadActivity.class,new Intent(app,NotepadActivity.class).putExtra("note",noteId));NotepadActivity n=c.get();n.setTheme(android.R.style.Theme_Material_NoActionBar);c.create().start().resume().visible();others.add(c);for(int i=0;i<4;i++){n.worker.submit(()->{}).get(20,TimeUnit.SECONDS);drain();}
        assertTrue(String.valueOf(n.contextRow),n.contextRow instanceof UiFlow);
        View root=n.getWindow().getDecorView();root.measure(View.MeasureSpec.makeMeasureSpec(360,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(800,View.MeasureSpec.EXACTLY));root.layout(0,0,360,800);
        int[] chips=new int[2],title=new int[2];n.contextRow.getLocationInWindow(chips);n.title.getLocationInWindow(title);
        assertTrue("o título fica abaixo das etiquetas",title[1]>=chips[1]+n.contextRow.getHeight());
        for(int i=0;i<n.contextRow.getChildCount();i++)assertTrue("etiqueta "+i+": "+n.contextRow.getChildAt(i).getHeight(),n.contextRow.getChildAt(i).getHeight()>=n.dp(34)-1);
        assertTrue(labels(root).contains("Sermões")&&labels(root).contains("Fixada"));
        assertEquals(noteId,NotepadActivity.inUse(app).id);
        capture(root,"nota-cabecalho",420);
        n.onBackPressed();for(int i=0;i<3;i++){n.worker.submit(()->{}).get(20,TimeUnit.SECONDS);drain();}assertNull("ao sair da nota deixa de estar em uso",NotepadActivity.inUse(app));
    }
    static View findText(View v,String text){if(v instanceof TextView&&((TextView)v).getText().toString().equals(text))return v;if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++){View f=findText(((ViewGroup)v).getChildAt(i),text);if(f!=null)return f;}return null;}
}
