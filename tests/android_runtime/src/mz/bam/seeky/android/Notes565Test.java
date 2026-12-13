package mz.bam.seeky.android;

import android.app.*;import android.content.*;import android.os.*;import android.text.*;import android.text.style.*;import android.view.*;import android.widget.*;import java.util.*;import java.util.concurrent.TimeUnit;
import org.junit.*;import org.junit.runner.RunWith;import org.robolectric.*;import org.robolectric.android.controller.*;import org.robolectric.annotation.*;import org.robolectric.shadows.*;import static org.junit.Assert.*;import static org.robolectric.Shadows.shadowOf;

/** 5.65: colour / bold / italic apply to the selection (never empty marks); a note opens to read, double touch writes; more in the selection bar; Bible settings and notifications. */
@RunWith(RobolectricTestRunner.class)
@Config(manifest=Config.NONE,sdk=33,qualifiers="w360dp-h800dp-mdpi",application=Application.class,shadows={SpeechServiceTest.ManualTts.class})
@LooperMode(LooperMode.Mode.PAUSED)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Notes565Test {
    final Application app=RuntimeEnvironment.getApplication();
    final List<ActivityController<?>> open=new ArrayList<>();
    @Before public void clean(){WorkspaceEpoch.value=0;WorkspaceEpoch.restoring=false;for(String p:new String[]{"seeky","notepad","bible_reader"})app.getSharedPreferences(p,0).edit().clear().commit();}
    @After public void close(){for(ActivityController<?> c:open)try{c.pause().stop().destroy();}catch(Exception ignored){}UiDialog.dismissAll(null);PlusUi.MAIN.removeCallbacksAndMessages(null);}
    void drain(Activity a)throws Exception{for(int i=0;i<5;i++){PlusUi.WORK.submit(()->{}).get(20,TimeUnit.SECONDS);if(a instanceof NotepadActivity)((NotepadActivity)a).worker.submit(()->{}).get(20,TimeUnit.SECONDS);shadowOf(Looper.getMainLooper()).idleFor(800,TimeUnit.MILLISECONDS);}}
    <T extends Activity> T launch(Class<T> type,Intent i)throws Exception{ActivityController<T> c=Robolectric.buildActivity(type,i);T a=c.get();a.setTheme(android.R.style.Theme_Material_NoActionBar);c.create().start().resume().visible();open.add(c);drain(a);return a;}

    @Test public void formatsApplyToTheSelectionAndTheNoteOpensToRead()throws Exception{
        NotepadStore.Note n=new NotepadStore.Note();n.title="Temor";n.body="Temos{cor:azul}{/cor} que ter temor para com Deus.";long id=NotepadStore.save(app,n);
        NotepadActivity a=launch(NotepadActivity.class,new Intent(app,NotepadActivity.class).putExtra("note",id));
        assertEquals("a cor vazia antiga sai","Temos que ter temor para com Deus.",a.body.getText().toString());
        assertFalse("abre para ler, sem teclado",a.typing);assertFalse(a.body.getShowSoftInputOnFocus());
        // select "temor", then the selection is lost on the way to the colour (as on the phone)
        String t=a.body.getText().toString();int s=t.indexOf("temor");a.body.setSelection(s,s+5);a.body.setSelection(s+2);
        a.tool("bold");drain(a);
        assertEquals("negrito na selecção, não ****","Temos que ter **temor** para com Deus.",a.body.getText().toString());
        t=a.body.getText().toString();s=t.indexOf("Deus");a.body.setSelection(s,s+4);
        a.selectionAction("italic");drain(a);
        assertTrue(a.body.getText().toString(),a.body.getText().toString().contains("*Deus*"));
        // the colour on the word under the cursor, without a selection
        t=a.body.getText().toString();s=t.indexOf("Temos")+2;a.selA=-1;a.body.setSelection(s);
        a.applyEdit(NotepadText.color(t,a.range()[0],a.range()[1],"azul"));drain(a);
        assertTrue(a.body.getText().toString(),a.body.getText().toString().startsWith("{cor:azul}Temos{/cor}"));
        // the bar over a selection has more
        android.view.Menu menu=new org.robolectric.fakes.RoboMenu(app);a.selectionBar().onCreateActionMode(null,menu);
        List<String> items=new ArrayList<>();for(int i=0;i<menu.size();i++)items.add(menu.getItem(i).getTitle().toString());
        assertTrue(items.toString(),items.containsAll(Arrays.asList("Negrito","Itálico","Sublinhar","Realçar","Cor…","Citação","Tarefa","Encontrar passagem","Ler em voz alta","Criar tarefa")));
        // a double touch writes
        assertEquals("a ler: sem o botão ✓",View.GONE,a.doneButton.getVisibility());
        a.startTyping(3);assertTrue(a.typing);assertTrue(a.body.getShowSoftInputOnFocus());assertEquals(3,a.body.getSelectionStart());
        assertEquals("a escrever: o ✓ aparece",View.VISIBLE,a.doneButton.getVisibility());
        // 5.84: the format panel sends the keyboard away (nothing hidden under it) and brings it back when it closes
        a.tool("format");drain(a);assertEquals(View.VISIBLE,a.formatSheet.getVisibility());assertFalse("painel aberto: sem teclado",a.body.getShowSoftInputOnFocus());assertTrue(a.typing);
        a.tool("format");drain(a);assertEquals(View.GONE,a.formatSheet.getVisibility());assertTrue("painel fechado: o teclado volta",a.body.getShowSoftInputOnFocus());
        // 5.83: ✓ keeps everything written and goes back to reading; a double touch writes again
        a.body.getText().append(" Amém.");a.doneButton.performClick();drain(a);
        assertFalse(a.typing);assertFalse(a.body.getShowSoftInputOnFocus());assertEquals(View.GONE,a.doneButton.getVisibility());
        assertTrue(NotepadStore.load(app,id).body,NotepadStore.load(app,id).body.endsWith("Amém."));
        { android.graphics.Bitmap b=android.graphics.Bitmap.createBitmap(360,200,android.graphics.Bitmap.Config.ARGB_8888);a.startTyping(0);View top=(View)a.doneButton.getParent();View root=a.getWindow().getDecorView();root.measure(View.MeasureSpec.makeMeasureSpec(360,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(800,View.MeasureSpec.EXACTLY));root.layout(0,0,360,800);top.draw(new android.graphics.Canvas(b));
          try(java.io.FileOutputStream out=new java.io.FileOutputStream(System.getProperty("seeky.screenshot")+"-5830-concluir.png")){b.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out);} }
        a.stopTyping();assertFalse(a.typing);
    }

    long bible(){
        try(PlusStore db=new PlusStore(app)){db.getWritableDatabase().delete("bible_verses",null,null);db.getWritableDatabase().delete("bible_sources",null,null);long s=db.save("bible_sources",StudyStore.values("title","Almeida (ARA)","created",1));
            String[][] v={{"João","14","5","Disse-lhe Tomé: Senhor, não sabemos para onde vais."},{"João","14","6","Respondeu-lhe Jesus: Eu sou o caminho, e a verdade, e a vida."},{"João","3","16","Porque Deus amou o mundo de tal maneira."},{"Salmos","23","1","O Senhor é o meu pastor; nada me faltará."}};
            for(String[] x:v)db.save("bible_verses",StudyStore.values("source",s,"book",x[0],"chapter",Integer.parseInt(x[1]),"verse",Integer.parseInt(x[2]),"value",x[3]));
            app.getSharedPreferences("seeky",0).edit().putLong("bible_quick_source",s).commit();return s;}
    }
    @Test public void wordsOfJesusAndTheBibleSettings()throws Exception{
        String raw="Respondeu-lhe Jesus: <J>Eu sou o caminho, e a verdade, e a vida.</J>";
        String red=BibleMyBible.red(raw);String clean=BibleMyBible.clean(raw);
        assertEquals("Eu sou o caminho, e a verdade, e a vida.",clean.substring(Integer.parseInt(red.split("-")[0]),Integer.parseInt(red.split("-")[1])));
        assertEquals("",BibleMyBible.red("Sem palavras de Jesus."));
        assertEquals("5.68: Jesus no início do versículo","0-"+"Eu sou o caminho, e a verdade.".length(),BibleMyBible.red("<J>Eu sou o caminho, e a verdade.</J>"));
        long s=bible();
        try(BibleTitles t=new BibleTitles(app)){t.getWritableDatabase().delete("titles",null,null);t.getWritableDatabase().insert("titles",null,BibleTitles.row(s,"João",14,6,-1,"J:"+red));t.getWritableDatabase().insert("titles",null,BibleTitles.row(s,"João",14,5,0,"Jesus, o caminho para o Pai"));}
        assertTrue(BibleTitles.hasRed(app,s));assertEquals("as palavras de Jesus não contam como títulos",1,BibleTitles.count(app,s));
        BibleReaderActivity r=launch(BibleReaderActivity.class,new Intent(app,BibleReaderActivity.class).putExtra("book","João").putExtra("chapter",14).putExtra("verse",6));
        Spanned sp=(Spanned)r.firstText.getText();String text=sp.toString();int at=text.indexOf("Eu sou o caminho");boolean colored=false;
        for(ForegroundColorSpan f:sp.getSpans(at,at+5,ForegroundColorSpan.class))if(f.getForegroundColor()==BibleReaderActivity.JESUS[0]&&sp.getSpanStart(f)==at)colored=true;
        assertTrue("palavras de Jesus em vermelho",colored);
        Tasks563Test.capture(r.getWindow().getDecorView(),"palavras-de-jesus",800);
        assertTrue(text.contains("Jesus, o caminho para o Pai"));assertTrue(sp.getSpans(0,sp.length(),SuperscriptSpan.class).length>0);
        // settings: other colour, no titles, numbers as big as the text, no space
        r.prefs.edit().putInt("jesus_color",2).putBoolean("no_titles",true).putBoolean("superscript",false).putBoolean("no_space",true).apply();r.load();drain(r);
        sp=(Spanned)r.firstText.getText();text=sp.toString();
        assertFalse("sem títulos",text.contains("Jesus, o caminho para o Pai"));assertEquals("número do tamanho do texto",0,sp.getSpans(0,sp.length(),SuperscriptSpan.class).length);
        assertTrue("sem espaço inicial: "+text,text.contains("6Respondeu"));
        at=text.indexOf("Eu sou");colored=false;for(ForegroundColorSpan f:sp.getSpans(at,at+5,ForegroundColorSpan.class))if(f.getForegroundColor()==BibleReaderActivity.JESUS[2])colored=true;assertTrue("azul",colored);
        r.settings();drain(r);String labels=BooksToolsTest.labels(ShadowDialog.getLatestDialog().getWindow().getDecorView());
        for(String x:new String[]{"Remover espaço inicial","Número do versículo sobrescrito","Remover títulos","Palavras de Jesus","Cor das palavras de Jesus","Vermelho clássico","Vinho","Ícone de notas nos versículos","Ocultar menus ao rolar","Tela ligada","Tela cheia","Versículo do dia","Hora do versículo do dia","Planos de leitura","Passagem do domingo"})assertTrue(x+" em "+labels,labels.contains(x));
        // keep the screen on
        r.prefs.edit().putBoolean("screen_on",true).apply();r.window();assertTrue((r.getWindow().getAttributes().flags&WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)!=0);
    }

    @Test public void macCopiesInAUsxFolderAreSkipped()throws Exception{
        assertTrue(BibleModuleWork.junk("USX_1/._GEN.usx"));assertTrue(BibleModuleWork.junk("__MACOSX/USX_1/GEN.usx"));assertFalse(BibleModuleWork.junk("USX_1/GEN.usx"));
        byte[] apple={0,5,22,7,0,2,0,0,'M','a','c',' ','O','S',' ','X'};
        assertFalse("um ficheiro binário com nome .usx não é USX",BibleUsx.isUsx(new java.io.ByteArrayInputStream(apple)));
        assertTrue(BibleUsx.isUsx(new java.io.ByteArrayInputStream("\uFEFF<?xml version=\"1.0\" encoding=\"utf-8\"?><usx version=\"3.0\"><book code=\"GEN\"/></usx>".getBytes("UTF-8"))));
    }
    @Test public void theVerseOfTheDayArrives()throws Exception{
        bible();
        Calendar day=Calendar.getInstance();String ref=BibleDaily.verseOf(day);assertEquals(ref,BibleDaily.verseOf(day));
        app.getSharedPreferences("bible_reader",0).edit().putBoolean("notify_verse",true).commit();
        // a day whose verse is in this small Bible
        BibleReferences.Reference r=BibleReferences.lookup("João 3:16");assertEquals("Porque Deus amou o mundo de tal maneira.",BibleDaily.text(app,r));
        BibleDaily.fire(app,BibleDaily.VERSE);
        ShadowNotificationManager nm=shadowOf(app.getSystemService(NotificationManager.class));
        assertEquals(1,nm.getAllNotifications().size());assertTrue(nm.getAllNotifications().get(0).extras.getCharSequence(Notification.EXTRA_TITLE).toString().startsWith("Versículo do dia"));
        assertTrue("marcado para amanhã",shadowOf(app.getSystemService(AlarmManager.class)).getScheduledAlarms().size()>=1);
        Calendar c=Calendar.getInstance();c.setTimeInMillis(BibleDaily.next(System.currentTimeMillis(),8,Calendar.SUNDAY));assertEquals(Calendar.SUNDAY,c.get(Calendar.DAY_OF_WEEK));assertEquals(8,c.get(Calendar.HOUR_OF_DAY));
    }
}
