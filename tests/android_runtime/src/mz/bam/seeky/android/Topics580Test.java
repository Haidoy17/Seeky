package mz.bam.seeky.android;

import android.app.Application;
import android.content.*;
import android.graphics.*;
import android.os.Looper;
import android.view.View;
import android.widget.EditText;
import java.io.FileOutputStream;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

/** 5.80: Temas bíblicos in the Bible study — subjects A to Z, search, and the passages of a subject in the person's Bible. */
@RunWith(RobolectricTestRunner.class)
@Config(manifest=Config.NONE,sdk=33,application=Application.class,qualifiers="w360dp-h800dp-mdpi")
@LooperMode(LooperMode.Mode.PAUSED)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Topics580Test {
    BibleStudyActivity a;ActivityController<BibleStudyActivity> controller;

    @Before public void setup()throws Exception{
        WorkspaceEpoch.value=0;WorkspaceEpoch.restoring=false;
        Application app=RuntimeEnvironment.getApplication();
        app.getSharedPreferences("seeky",0).edit().clear().apply();app.getSharedPreferences(BibleStudyStore.PREFS,0).edit().clear().apply();
        try(PlusStore db=new PlusStore(app)){
            long id=db.save("bible_sources",StudyStore.values("title","Almeida Teste","created",1));
            db.save("bible_verses",StudyStore.values("source",id,"book","Salmos","chapter",92,"verse",1,"value","Bom é render graças ao Senhor e cantar louvores ao teu nome, ó Altíssimo,"));
            db.save("bible_verses",StudyStore.values("source",id,"book","Salmos","chapter",92,"verse",2,"value","anunciar de manhã a tua misericórdia e, durante as noites, a tua fidelidade,"));
            db.save("bible_verses",StudyStore.values("source",id,"book","Colossenses","chapter",3,"verse",15,"value","Seja a paz de Cristo o árbitro em vosso coração; e sede agradecidos."));
            db.save("bible_verses",StudyStore.values("source",id,"book","Salmos","chapter",50,"verse",23,"value","O que me oferece sacrifício de ações de graças, esse me glorificará."));
        }
        controller=Robolectric.buildActivity(BibleStudyActivity.class);a=controller.get();a.setTheme(android.R.style.Theme_Material_NoActionBar);
        controller.create().start().resume().visible();drain();
    }
    @After public void close(){UiPanel.dismissAll(a);controller.pause().stop().destroy();}
    void drain()throws Exception{for(int i=0;i<6;i++){PlusUi.WORK.submit(()->{}).get(20,TimeUnit.SECONDS);shadowOf(Looper.getMainLooper()).idle();}}
    String labels(){return BooksToolsTest.labels(a.getWindow().getDecorView());}
    void capture(String name,int height)throws Exception{
        View v=a.getWindow().getDecorView();
        v.measure(View.MeasureSpec.makeMeasureSpec(360,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(height,View.MeasureSpec.EXACTLY));v.layout(0,0,360,height);
        Bitmap b=Bitmap.createBitmap(360,height,Bitmap.Config.ARGB_8888);v.draw(new Canvas(b));
        try(FileOutputStream out=new FileOutputStream(System.getProperty("seeky.screenshot")+"-5800-"+name+".png")){b.compress(Bitmap.CompressFormat.PNG,100,out);}
    }

    @Test public void studyShowsSubjectsAndASubjectOpensItsPassagesInTheBible()throws Exception{
        String home=labels();
        assertTrue(home,home.contains("Temas bíblicos")&&home.contains("Agradecimento")&&home.contains("Ver todos os temas")&&!home.contains("🔥"));
        capture("estudo-inicio",1400);
        a.topics();drain();
        String all=labels();
        assertTrue(all,all.contains("Agradecimento"));
        assertTrue(all,all.contains("Ajuda ao próximo")&&all.contains("Alegria")&&all.contains("passagens"));
        capture("temas",800);
        EditText q=Bible529Test.input(a.getWindow().getDecorView());assertNotNull(q);
        q.setText("perdao");drain();
        String found=labels();assertTrue(found,found.contains("Perdão")&&!found.contains("Alegria"));
        q.setText("");drain();
        a.topic(BibleTopics.named("Agradecimento"));drain();
        String topic=labels();
        assertTrue(topic,topic.contains("Salmos 92:1-2")&&topic.contains("Bom é render graças ao Senhor")&&topic.contains("anunciar de manhã")&&topic.contains("Colossenses 3:15")&&topic.contains("sede agradecidos"));
        assertTrue(topic,topic.contains("Almeida Teste")&&topic.contains("Copiar tudo")&&topic.contains("Partilhar"));
        assertTrue("a passagem mais directa vem primeiro",topic.indexOf("Salmos 92:1-2")<topic.indexOf("Colossenses 3:15"));
        capture("tema-agradecimento",800);
        a.topicBibleOrder=true;a.topic(BibleTopics.named("Agradecimento"));drain();
        String ordered=labels();assertTrue(ordered,ordered.indexOf("Salmos 92:1-2")>ordered.indexOf("Primeiro Crónicas 16:34")||ordered.indexOf("Salmos 92:1-2")<ordered.indexOf("Colossenses 3:15"));
        assertTrue(ordered,ordered.contains("Ordem bíblica"));
        a.onBackPressed();drain();assertTrue(labels().contains("Ver todos os temas")==false&&labels().contains("Ajuda ao próximo"));
        a.onBackPressed();drain();assertTrue(labels().contains("Ver todos os temas"));
    }
    @Test public void withoutABibleTheReferencesStillShowAndOfferADownload()throws Exception{
        try(PlusStore db=new PlusStore(a)){db.getWritableDatabase().delete("bible_verses",null,null);db.getWritableDatabase().delete("bible_sources",null,null);}
        a.topic(BibleTopics.named("Paz"));drain();
        String t=labels();assertTrue(t,t.contains("João 14:27")&&t.contains("Descarregar uma Bíblia")&&t.contains("Toque para abrir a passagem."));
    }
}
