package mz.bam.seeky.android;

import android.app.*;import android.content.*;import android.graphics.*;import android.os.*;import android.text.*;import android.text.style.*;import android.view.*;import android.widget.*;import java.io.*;import java.util.*;import java.util.concurrent.TimeUnit;
import org.junit.*;import org.junit.runner.RunWith;import org.robolectric.*;import org.robolectric.android.controller.*;import org.robolectric.annotation.*;import org.robolectric.shadows.*;import static org.junit.Assert.*;import static org.robolectric.Shadows.shadowOf;

/** 5.63: tasks with an hour and an alarm that notifies; Ler a Bíblia as in a Bible app; the note's quote in italics, without «», with room under it. */
@RunWith(RobolectricTestRunner.class)
@Config(manifest=Config.NONE,sdk=33,qualifiers="w360dp-h800dp-mdpi",application=Application.class,shadows={SpeechServiceTest.ManualTts.class})
@LooperMode(LooperMode.Mode.PAUSED)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Tasks563Test {
    final Application app=RuntimeEnvironment.getApplication();
    final List<ActivityController<?>> open=new ArrayList<>();
    @Before public void clean(){WorkspaceEpoch.value=0;WorkspaceEpoch.restoring=false;for(String p:new String[]{"seeky","notepad","task_alarms","bible_reader"})app.getSharedPreferences(p,0).edit().clear().commit();}
    @After public void close(){for(ActivityController<?> c:open)try{c.pause().stop().destroy();}catch(Exception ignored){}UiDialog.dismissAll(null);PlusUi.MAIN.removeCallbacksAndMessages(null);}
    void drain(Activity a)throws Exception{for(int i=0;i<5;i++){PlusUi.WORK.submit(()->{}).get(20,TimeUnit.SECONDS);if(a instanceof NotepadActivity)((NotepadActivity)a).worker.submit(()->{}).get(20,TimeUnit.SECONDS);shadowOf(Looper.getMainLooper()).idleFor(800,TimeUnit.MILLISECONDS);}}
    <T extends Activity> T launch(Class<T> type,Intent i)throws Exception{ActivityController<T> c=Robolectric.buildActivity(type,i);T a=c.get();a.setTheme(android.R.style.Theme_Material_NoActionBar);c.create().start().resume().visible();open.add(c);drain(a);return a;}
    static String labels(View v){return BooksToolsTest.labels(v);}

    @Test public void aTaskWithAnHourRingsANotificationAndCanBeTickedFromIt()throws Exception{
        NotepadStore.Note n=new NotepadStore.Note();n.title="Tarefas";n.body="[ ] Ligar ao pastor\n[ ] Preparar o sermão";long id=NotepadStore.save(app,n);
        long at=System.currentTimeMillis()+3_600_000L;
        TaskAlarms.set(app,id,"Ligar ao pastor",at,TaskTime.WEEKDAYS);
        ShadowAlarmManager alarms=shadowOf(app.getSystemService(AlarmManager.class));
        assertEquals("o alarme ficou marcado: "+TaskAlarms.all(app).size(),1,alarms.getScheduledAlarms().size());
        assertEquals(TaskTime.next(at,TaskTime.WEEKDAYS,System.currentTimeMillis(),TimeZone.getDefault()),alarms.getScheduledAlarms().get(0).triggerAtTime);

        NotepadActivity a=launch(NotepadActivity.class,new Intent(app,NotepadActivity.class).putExtra("tasks",true));
        assertEquals("a notificação abre as Tarefas","tasks",a.tab);
        String l=labels(a.getWindow().getDecorView());
        assertTrue(l,l.contains("Ligar ao pastor")&&l.contains("Segunda a sexta")&&l.contains("Ordenar por mais recente"));
        assertTrue("a hora aparece por baixo da tarefa: "+l,l.contains(new java.text.SimpleDateFormat("HH:mm",Locale.ROOT).format(new Date(TaskTime.next(at,TaskTime.WEEKDAYS,System.currentTimeMillis(),TimeZone.getDefault())))));

        // the time comes: a notification with "Concluída"
        TaskAlarms.Alarm alarm=TaskAlarms.find(app,id,"Ligar ao pastor");assertNotNull(alarm);
        new SeekyAlarms().onReceive(app,new Intent(SeekyAlarms.TASK).putExtra("id",alarm.id));
        ShadowNotificationManager nm=shadowOf(app.getSystemService(NotificationManager.class));
        assertEquals(1,nm.getAllNotifications().size());Notification note=nm.getAllNotifications().get(0);
        assertEquals("Ligar ao pastor",note.extras.getCharSequence(Notification.EXTRA_TEXT).toString());
        assertEquals("Concluída",note.actions[0].title.toString());
        assertEquals("repete: marcado outra vez",1,alarms.getScheduledAlarms().size());
        // "Concluída" ticks the task in its note
        new SeekyAlarms().onReceive(app,new Intent(SeekyAlarms.TASK_DONE).putExtra("id",alarm.id));
        assertTrue(NotepadStore.load(app,id).body,NotepadStore.load(app,id).body.startsWith("[x] Ligar ao pastor"));
        assertEquals("a notificação sai",0,nm.getAllNotifications().size());

        // a one-off alarm: ticking the task removes it
        TaskAlarms.set(app,id,"Preparar o sermão",System.currentTimeMillis()+7_200_000L,TaskTime.ONCE);
        a.notes=NotepadStore.all(a);a.drawList();drain(a);
        NotepadActivity.Task t=null;for(NotepadActivity.Task x:a.tasks())if(x.text.equals("Preparar o sermão"))t=x;assertNotNull(t);assertNotNull(t.alarm);
        a.toggleTask(t);drain(a);
        assertNull("feita: o alarme de uma vez sai",TaskAlarms.find(app,id,"Preparar o sermão"));

        // sorting and folding the done ones
        a.getSharedPreferences("notepad",0).edit().putString("task_sort","alarm").putBoolean("tasks_done_folded",true).apply();a.notes=NotepadStore.all(a);a.drawList();drain(a);
        l=labels(a.getWindow().getDecorView());
        assertTrue(l,l.contains("Ordenar por hora do lembrete")&&l.contains("Concluídas · 2")&&!l.contains("Preparar o sermão"));
        Notepad538Test.class.getName();
    }

    @Test public void theRepeatOfAReminderIsComputed(){
        TimeZone z=TimeZone.getTimeZone("Africa/Maputo");Calendar c=Calendar.getInstance(z);c.clear();c.set(2026,Calendar.NOVEMBER,27,12,56);long friday=c.getTimeInMillis();
        long sat=friday+86_400_000L;
        assertEquals("segunda a sexta salta o fim de semana",friday+3*86_400_000L,TaskTime.next(friday,TaskTime.WEEKDAYS,sat,z));
        assertEquals(-1,TaskTime.next(friday,TaskTime.ONCE,sat,z));
        assertEquals(friday+7*86_400_000L,TaskTime.next(friday,TaskTime.WEEKLY,sat,z));
        assertTrue(TaskTime.label(friday,TaskTime.WEEKDAYS,z,new Locale("pt","PT")),TaskTime.label(friday,TaskTime.WEEKDAYS,z,new Locale("pt","PT")).startsWith("sexta, 27/11/2026 12:56"));
    }

    long bible(String title,String[][] verses){
        try(PlusStore db=new PlusStore(app)){long s=db.save("bible_sources",StudyStore.values("title",title,"created",1));for(String[] x:verses)db.save("bible_verses",StudyStore.values("source",s,"book",x[0],"chapter",Integer.parseInt(x[1]),"verse",Integer.parseInt(x[2]),"value",x[3]));return s;}
    }
    @Test public void theBibleReadsChapterByChapterWithOptionsTwoVersionsAndHighlights()throws Exception{
        try(PlusStore db=new PlusStore(app)){db.getWritableDatabase().delete("bible_verses",null,null);db.getWritableDatabase().delete("bible_sources",null,null);}
        long ara=bible("Almeida Revista e Atualizada (ARA)",new String[][]{{"Génesis","1","1","No princípio, criou Deus os céus e a terra."},{"Génesis","1","2","A terra, porém, estava sem forma e vazia."},{"Génesis","2","1","Assim, pois, foram acabados os céus e a terra."},{"João","3","16","Porque Deus amou ao mundo de tal maneira."},{"João","3","17","Porque Deus enviou o seu Filho ao mundo."}});
        long kjv=bible("King James (KJV)",new String[][]{{"Génesis","1","1","In the beginning God created the heaven and the earth."},{"Génesis","1","2","And the earth was without form, and void."}});
        app.getSharedPreferences("seeky",0).edit().putLong("bible_quick_source",ara).commit();
        BibleReaderActivity r=launch(BibleReaderActivity.class,new Intent(app,BibleReaderActivity.class));
        View root=r.getWindow().getDecorView();String l=labels(root);
        assertTrue(l,l.contains("Génesis  ▾")&&l.contains("1  ▾")&&l.contains("ARA  ▾")&&l.contains("No princípio, criou Deus"));
        assertNotNull("Ouvir",PageTurnTest.findDescription(root,"Ouvir o capítulo"));
        // next chapter
        PageTurnTest.findDescription(root,"Capítulo seguinte").performClick();drain(r);
        assertTrue(labels(root),labels(root).contains("foram acabados os céus")&&r.chapter==2);
        // options: justified, night mode, bigger letter
        r.prefs.edit().putInt("align",3).putBoolean("night",true).putFloat("size",24).putBoolean("verse_by_verse",false).apply();r.restyle();drain(r);
        assertEquals(android.text.Layout.JUSTIFICATION_MODE_INTER_WORD,r.firstText.getJustificationMode());
        assertTrue("modo noturno",AppPalette.luminance(((android.graphics.drawable.ColorDrawable)r.root().getBackground()).getColor())<.05);
        r.options();drain(r);String o=labels(ShadowDialog.getLatestDialog().getWindow().getDecorView());
        assertTrue(o,o.contains("Tamanho da letra")&&o.contains("Justificado")&&o.contains("Monoespaçada")&&o.contains("Versículo por versículo")&&o.contains("Modo noturno")&&o.contains("Cor da página"));
        ShadowDialog.getLatestDialog().dismiss();r.prefs.edit().putBoolean("night",false).putFloat("size",19).putBoolean("verse_by_verse",true).putInt("align",0).apply();r.paint(r.root());
        // two versions
        r.second=kjv;r.book="Génesis";r.chapter=1;r.load();drain(r);
        l=labels(root);assertTrue(l,l.contains("No princípio")&&l.contains("In the beginning")&&l.contains("KJV  ▾"));
        // a verse highlighted in yellow
        r.mark(1,BibleReaderActivity.MARKS[0]);drain(r);
        Spanned sp=(Spanned)r.firstText.getText();boolean yellow=false;for(BackgroundColorSpan b:sp.getSpans(0,sp.length(),BackgroundColorSpan.class))if(b.getBackgroundColor()==BibleReaderActivity.MARKS[0]&&sp.subSequence(sp.getSpanStart(b),sp.getSpanEnd(b)).toString().contains("No princípio"))yellow=true;
        assertTrue("destaque amarelo",yellow);
        capture(root,"biblia-duas-versoes",800);r.second=-1;r.load();drain(r);capture(root,"biblia-moderna",800);r.chooseBook();drain(r);String books=BooksToolsTest.labels(ShadowDialog.getLatestDialog().getWindow().getDecorView());assertTrue(books,books.contains("Antigo Testamento")&&books.contains("Novo Testamento")&&books.indexOf("João")>books.indexOf("Novo Testamento"));capture(ShadowDialog.getLatestDialog().getWindow().getDecorView(),"biblia-livros",800);ShadowDialog.getLatestDialog().dismiss();
        // opened at a verse: John 3:17 is marked
        BibleReaderActivity j=launch(BibleReaderActivity.class,new Intent(app,BibleReaderActivity.class).putExtra("book","João").putExtra("chapter",3).putExtra("verse",17));
        j.firstText.measure(View.MeasureSpec.makeMeasureSpec(340,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));j.firstText.layout(0,0,340,j.firstText.getMeasuredHeight());j.reveal(17);
        sp=(Spanned)j.firstText.getText();boolean marked=false;for(BackgroundColorSpan b:sp.getSpans(0,sp.length(),BackgroundColorSpan.class))if(sp.subSequence(sp.getSpanStart(b),sp.getSpanEnd(b)).toString().contains("enviou o seu Filho"))marked=true;
        assertTrue("o versículo procurado fica marcado",marked);
    }

    @Test public void theQuoteHasNoGuillemetsAndHasRoomBelow()throws Exception{
        assertEquals("> João 3:16 (Almeida)\n> Porque Deus amou o mundo",NotepadText.passage("João 3:16","Porque Deus amou o mundo","Almeida"));
        NotepadActivity n=launch(NotepadActivity.class,new Intent(app,NotepadActivity.class).putExtra("new",true));
        n.body.setText("> João 3:16 (Almeida)\n> «Porque Deus amou o mundo»\nDepois da citação.");n.styleNow();drain(n);
        Editable e=n.body.getText();String t=e.toString();
        int open=t.indexOf('«'),close=t.indexOf('»');
        boolean hiddenOpen=false,hiddenClose=false;for(NotepadRender.Hide h:e.getSpans(0,e.length(),NotepadRender.Hide.class)){if(e.getSpanStart(h)<=open&&e.getSpanEnd(h)>open)hiddenOpen=true;if(e.getSpanStart(h)<=close&&e.getSpanEnd(h)>close)hiddenClose=true;}
        assertTrue("« e » de notas antigas escondidos",hiddenOpen&&hiddenClose);
        assertEquals("5.102: a passagem e a versão em negrito e itálico",Typeface.BOLD_ITALIC,look(e,t.indexOf("João")));assertEquals(Typeface.BOLD_ITALIC,look(e,t.indexOf("Almeida")));
        assertEquals("o versículo direito",Typeface.NORMAL,look(e,t.indexOf("Porque")));
        assertTrue("espaço antes e depois da citação",e.getSpans(0,e.length(),NotepadRender.Gap.class).length>=1);
        n.body.measure(View.MeasureSpec.makeMeasureSpec(320,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));n.body.layout(0,0,320,n.body.getMeasuredHeight());
        Layout l=n.body.getLayout();int quoteLine=l.getLineForOffset(t.indexOf("Porque")),after=l.getLineForOffset(t.indexOf("Depois"));
        int plain=l.getLineBottom(after)-l.getLineTop(after),last=l.getLineBottom(quoteLine)-l.getLineTop(quoteLine);
        assertTrue("a última linha da citação tem espaço por baixo ("+last+" vs "+plain+")",last>=plain+16);
        capture(n.getWindow().getDecorView(),"citacao",700);
    }
    static int look(Spanned e,int at){int style=0;for(StyleSpan s:e.getSpans(at,at+1,StyleSpan.class))if(e.getSpanStart(s)<=at&&e.getSpanEnd(s)>at)style|=s.getStyle();return style;}
    static void capture(View v,String name,int height)throws Exception{
        v.measure(View.MeasureSpec.makeMeasureSpec(360,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(height,View.MeasureSpec.EXACTLY));v.layout(0,0,360,height);
        Bitmap b=Bitmap.createBitmap(360,height,Bitmap.Config.ARGB_8888);new Canvas(b).drawColor(0xffffffff);v.draw(new Canvas(b));
        String dir=System.getProperty("seeky.screenshot");if(dir==null)return;
        try(FileOutputStream out=new FileOutputStream(dir+"-5630-"+name+".png")){b.compress(Bitmap.CompressFormat.PNG,100,out);}
    }
}
