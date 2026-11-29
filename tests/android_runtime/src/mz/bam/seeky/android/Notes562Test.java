package mz.bam.seeky.android;

import android.app.*;import android.content.*;import android.content.pm.ProviderInfo;import android.graphics.*;import android.net.Uri;import android.os.*;import android.text.*;import android.text.style.*;import android.view.*;import android.widget.*;import java.io.*;import java.nio.file.Files;import java.util.*;import java.util.concurrent.TimeUnit;import java.util.zip.*;
import org.junit.*;import org.junit.runner.RunWith;import org.robolectric.*;import org.robolectric.android.controller.*;import org.robolectric.annotation.*;import org.robolectric.shadows.*;import static org.junit.Assert.*;import static org.robolectric.Shadows.shadowOf;

/** 5.62: the note is written in its final look (no marks shown, no second view) and "Ligar a um livro" pages and picks. */
@RunWith(RobolectricTestRunner.class)
@Config(manifest=Config.NONE,sdk=33,qualifiers="w360dp-h800dp-mdpi",application=Application.class)
@LooperMode(LooperMode.Mode.PAUSED)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Notes562Test {
    final Application app=RuntimeEnvironment.getApplication();
    final List<ActivityController<?>> open=new ArrayList<>();
    @After public void close(){for(ActivityController<?> c:open)try{c.pause().stop().destroy();}catch(Exception ignored){}UiDialog.dismissAll(null);PlusUi.MAIN.removeCallbacksAndMessages(null);}
    void drain(Activity a)throws Exception{for(int i=0;i<5;i++){PlusUi.WORK.submit(()->{}).get(20,TimeUnit.SECONDS);if(a instanceof NotepadActivity)((NotepadActivity)a).worker.submit(()->{}).get(20,TimeUnit.SECONDS);shadowOf(Looper.getMainLooper()).idleFor(800,TimeUnit.MILLISECONDS);}}
    NotepadActivity launch(Intent i)throws Exception{ActivityController<NotepadActivity> c=Robolectric.buildActivity(NotepadActivity.class,i);NotepadActivity a=c.get();a.setTheme(android.R.style.Theme_Material_NoActionBar);c.create().start().resume().visible();open.add(c);drain(a);return a;}
    View root(Activity a){return a.getWindow().getDecorView();}
    static int count(Spanned s,Class<?> type,int from,int to){int n=0;for(Object o:s.getSpans(from,to,type))if(s.getSpanStart(o)>=from&&s.getSpanEnd(o)<=to)n++;return n;}
    static void capture(View v,String name,int height)throws Exception{
        v.measure(View.MeasureSpec.makeMeasureSpec(360,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(height,View.MeasureSpec.EXACTLY));v.layout(0,0,360,height);
        Bitmap b=Bitmap.createBitmap(360,height,Bitmap.Config.ARGB_8888);new Canvas(b).drawColor(0xff2a2d33);v.draw(new Canvas(b));
        try(FileOutputStream out=new FileOutputStream(System.getProperty("seeky.screenshot")+"-5620-"+name+".png")){b.compress(Bitmap.CompressFormat.PNG,100,out);}
    }

    @Test public void theNoteIsWrittenInItsFinalLookWithoutMarks()throws Exception{
        NotepadActivity n=launch(new Intent(app,NotepadActivity.class).putExtra("new",true));
        n.title.setText("Sunday Service");
        String body="{cor:azul}**Reverendo Dawood**{/cor}\n> Hebreus 10:25 (ACF'07)\n> «Não deixando a nossa congregação»\n\n---\n## Temor\nTemos que ter temor para com Deus.\n- Ler 1 João 4:19\n[ ] Orar pela família\n";
        n.body.setText(body);n.styleNow();drain(n);
        assertNull("sem o olho de Ver / editar",PageTurnTest.findDescription(root(n),"Ver / editar"));
        Editable e=n.body.getText();String t=e.toString();
        int name=t.indexOf("Reverendo");
        assertTrue("{cor:azul}** escondidos",count(e,NotepadRender.Hide.class,0,name)>=2);
        assertTrue("> escondido",count(e,NotepadRender.Hide.class,t.indexOf("> Hebreus"),t.indexOf("Hebreus"))>=1);
        assertTrue("## escondido",count(e,NotepadRender.Hide.class,t.indexOf("## "),t.indexOf("Temor\n"))>=1);
        assertEquals("linha desenhada",1,count(e,NotepadRender.Rule.class,0,t.length()));
        NotepadRender.Glyph[] signs=e.getSpans(0,e.length(),NotepadRender.Glyph.class);assertEquals("marca e caixa",2,signs.length);
        assertTrue("passagens realçadas",count(e,NotepadRender.Passage.class,0,t.length())>=2);
        // The hidden marks take no room: the name starts at the left edge.
        n.body.measure(View.MeasureSpec.makeMeasureSpec(320,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));n.body.layout(0,0,320,n.body.getMeasuredHeight());
        Layout l=n.body.getLayout();assertNotNull(l);assertEquals("o nome começa no início da linha",0f,l.getPrimaryHorizontal(name),1f);
        capture(root(n),"nota-uma-aparencia",900);
        // A touch on the task box ticks it.
        int box=t.indexOf("[ ] Orar");int line=l.getLineForOffset(box);float x=l.getPrimaryHorizontal(box)+4+n.body.getTotalPaddingLeft(),y=(l.getLineTop(line)+l.getLineBottom(line))/2f+n.body.getTotalPaddingTop();
        long now=SystemClock.uptimeMillis();
        n.body.dispatchTouchEvent(MotionEvent.obtain(now,now,MotionEvent.ACTION_DOWN,x,y,0));n.body.dispatchTouchEvent(MotionEvent.obtain(now,now+60,MotionEvent.ACTION_UP,x,y,0));drain(n);
        assertTrue(n.body.getText().toString(),n.body.getText().toString().contains("[x] Orar pela família"));
        // Backspace on a hidden mark removes the whole mark.
        n.styleNow();e=n.body.getText();t=e.toString();int close=t.indexOf("**{/cor}");
        e.delete(close+1,close+2);
        assertFalse("o ** de fecho saiu inteiro: "+n.body.getText(),n.body.getText().toString().contains("Dawood*{"));
    }

    @Test public void choosingABookPagesAndPicks()throws Exception{
        ActivityController<Activity> c=Robolectric.buildActivity(Activity.class).setup();open.add(c);Activity a=c.get();a.setTheme(android.R.style.Theme_Material_NoActionBar);
        List<PagedPicker.Entry> all=new ArrayList<>();for(int i=1;i<=45;i++)all.add(new PagedPicker.Entry(""+i,"Livro "+i,"PDF"));
        String[] picked={null};
        PagedPicker.show(a,"Ligar a um livro",(q,offset,limit)->new PagedPicker.Page(new ArrayList<>(all.subList(offset,Math.min(all.size(),offset+limit))),all.size()),e->picked[0]=e.label);drain(a);
        android.app.Dialog d=ShadowDialog.getLatestDialog();String labels=BooksToolsTest.labels(d.getWindow().getDecorView());
        assertTrue(labels,labels.contains("Livro 1")&&labels.contains("Seguinte")&&!labels.contains("Livro 41"));
        TextView next=Notes562Test.text(d.getWindow().getDecorView(),"Seguinte ›");assertNotNull(next);assertTrue(next.isEnabled());next.performClick();drain(a);
        labels=BooksToolsTest.labels(d.getWindow().getDecorView());assertTrue("a página seguinte: "+labels,labels.contains("Livro 41")&&labels.contains("Livro 45")&&!labels.contains("Livro 1\n"));
        assertFalse("na última página, Seguinte desactivado",next.isEnabled());
        Notes562Test.text(d.getWindow().getDecorView(),"Livro 43\nPDF").performClick();drain(a);
        assertEquals("Livro 43",picked[0]);
    }
    static TextView text(View v,String s){if(v instanceof TextView&&((TextView)v).getText().toString().equals(s))return (TextView)v;if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){TextView t=text(g.getChildAt(i),s);if(t!=null)return t;}}return null;}
}
