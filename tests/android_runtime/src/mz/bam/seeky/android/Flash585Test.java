package mz.bam.seeky.android;

import android.app.Activity;
import android.app.Application;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.Intent;
import android.os.Looper;
import android.view.View;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowSettings;
import java.util.*;
import java.util.concurrent.TimeUnit;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

/** 5.85: the Flash bubble is watched so it comes back by itself; the Bible bar floats over the page; little-used tools move out of «Mais». */
@RunWith(RobolectricTestRunner.class)
@Config(manifest=Config.NONE,sdk=33,qualifiers="w360dp-h800dp-mdpi",application=Application.class)
@LooperMode(LooperMode.Mode.PAUSED)
public class Flash585Test {
    final Application app=RuntimeEnvironment.getApplication();
    final List<ActivityController<?>> open=new ArrayList<>();
    @Before public void clean(){WorkspaceEpoch.value=0;WorkspaceEpoch.restoring=false;for(String p:new String[]{"seeky","bible_reader"})app.getSharedPreferences(p,0).edit().clear().commit();FlashWatch.cancel(app);}
    @After public void close(){for(ActivityController<?> c:open)try{c.pause().stop().destroy();}catch(Exception ignored){}UiDialog.dismissAll(null);PlusUi.MAIN.removeCallbacksAndMessages(null);}
    void drain()throws Exception{for(int i=0;i<4;i++){PlusUi.WORK.submit(()->{}).get(20,TimeUnit.SECONDS);shadowOf(Looper.getMainLooper()).idleFor(800,TimeUnit.MILLISECONDS);}}
    <T extends Activity> T launch(Class<T> type,Intent i)throws Exception{ActivityController<T> c=Robolectric.buildActivity(type,i);T a=c.get();a.setTheme(android.R.style.Theme_Material_NoActionBar);c.create().start().resume().visible();open.add(c);drain();return a;}
    boolean pending(){for(JobInfo j:app.getSystemService(JobScheduler.class).getAllPendingJobs())if(j.getId()==FlashWatch.ID)return true;return false;}

    @Test public void theFlashBubbleIsWatchedWhileItIsWanted(){
        ShadowSettings.setCanDrawOverlays(true);
        assertFalse("desligado: nada a vigiar",FlashWatch.wanted(app));
        app.getSharedPreferences("seeky",0).edit().putBoolean("float_enabled",true).commit();
        assertTrue(FlashWatch.wanted(app));
        FlashWatch.schedule(app);FlashWatch.schedule(app);
        assertTrue("a vigia de 15 minutos fica marcada",pending());
        JobInfo j=app.getSystemService(JobScheduler.class).getPendingJob(FlashWatch.ID);
        assertTrue("sobrevive ao reinício do telefone",j.isPersisted());assertTrue(j.isPeriodic());
        ShadowSettings.setCanDrawOverlays(false);
        assertFalse("sem permissão de sobreposição não insiste",FlashWatch.wanted(app));
        FlashWatch.cancel(app);assertFalse(pending());
    }

    @Test public void theBibleBarFloatsSoThePageDoesNotChangeSizeWhileScrolling()throws Exception{
        BibleReaderActivity r=launch(BibleReaderActivity.class,new Intent(app,BibleReaderActivity.class));
        assertSame("a barra fica por cima da página, não empurra o texto",r.stage,r.topBar.getParent());
        StringBuilder b=new StringBuilder();for(int i=1;i<=300;i++)b.append(i).append(" Versículo com palavras para encher a linha.\n");
        r.firstText.setText(b);
        // without an installed Bible the page waits empty: show it as when a chapter is open
        r.pages.removeAllViews();if(r.firstScroll.getParent()!=null)((android.view.ViewGroup)r.firstScroll.getParent()).removeView(r.firstScroll);r.pages.addView(r.firstScroll,new android.widget.LinearLayout.LayoutParams(-1,0,1));
        View d=r.getWindow().getDecorView();d.measure(View.MeasureSpec.makeMeasureSpec(360,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(800,View.MeasureSpec.EXACTLY));d.layout(0,0,360,800);drain();
        int h=r.firstScroll.getHeight();
        for(int y=200;y<=2400;y+=200){r.firstScroll.scrollTo(0,y);shadowOf(Looper.getMainLooper()).idleFor(50,TimeUnit.MILLISECONDS);}
        drain();
        assertEquals("a página não muda de altura debaixo do dedo",h,r.firstScroll.getHeight());
        assertEquals(View.VISIBLE,r.topBar.getVisibility());
        assertTrue("a barra desliza para cima em vez de desaparecer: "+r.topBar.getTranslationY()+" y="+r.firstScroll.getScrollY()+" h="+h+" text="+r.firstText.getHeight()+" bar="+r.topBar.getHeight(),r.topBar.getTranslationY()<0);
        r.firstScroll.scrollTo(0,0);drain();
        assertEquals("no topo volta",0f,r.topBar.getTranslationY(),0.5f);
    }

    @Test public void littleUsedToolsLiveInReadingTools()throws Exception{
        Activity t=launch(ToolsActivity.class,new Intent(app,ToolsActivity.class).putExtra("page","home"));
        String l=BooksToolsTest.labels(t.getWindow().getDecorView());
        assertTrue(l,l.contains("Bibliotecas gratuitas")&&l.contains("Vocabulário"));
    }
}
