package mz.bam.seeky.android;

import android.app.Activity;
import android.app.Application;
import android.graphics.Rect;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

/** 5.84: a book or Bible page moves only with the finger — touching the selectable text no longer jumps to the top. */
@RunWith(RobolectricTestRunner.class)
@Config(manifest=Config.NONE,sdk=33,application=Application.class,qualifiers="w360dp-h800dp-mdpi")
@LooperMode(LooperMode.Mode.PAUSED)
public class Scroll584Test {
    CalmScrollView scroll;TextView text;
    @Before public void setup(){
        Activity a=Robolectric.buildActivity(Activity.class).setup().get();
        scroll=new CalmScrollView(a);text=new TextView(a);text.setTextIsSelectable(true);
        StringBuilder b=new StringBuilder();for(int i=1;i<=400;i++)b.append("Versículo ").append(i).append(" com algumas palavras para encher a linha.\n");text.setText(b);
        scroll.addView(text,new FrameLayout.LayoutParams(-1,-2));a.setContentView(scroll);
        scroll.measure(View.MeasureSpec.makeMeasureSpec(360,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(800,View.MeasureSpec.EXACTLY));scroll.layout(0,0,360,800);
        shadowOf(Looper.getMainLooper()).idle();
    }
    @Test public void focusAndTheCursorDoNotPullThePageBackToTheTop(){
        scroll.scrollTo(0,3000);assertEquals(3000,scroll.getScrollY());
        text.requestFocus();text.bringPointIntoView(0);scroll.requestChildFocus(text,text);shadowOf(Looper.getMainLooper()).idle();
        assertEquals("o foco e o cursor não puxam a página para o topo",3000,scroll.getScrollY());
        scroll.requestChildRectangleOnScreen(text,new Rect(0,0,100,40),true);assertEquals(3000,scroll.getScrollY());
        // while words are selected, the handles still carry the page
        android.text.Selection.setSelection((android.text.Spannable)text.getText(),10,40);
        scroll.requestChildRectangleOnScreen(text,new Rect(0,0,100,40),true);assertTrue(scroll.getScrollY()<3000);
    }
    @Test public void aLateRestoreDoesNotPullAPageTheReaderIsAlreadyMoving(){
        scroll.touched=false;CalmScrollView.restoreTo(scroll,1200);assertEquals(1200,scroll.getScrollY());
        MotionEvent down=MotionEvent.obtain(0,0,MotionEvent.ACTION_DOWN,100,400,0);scroll.dispatchTouchEvent(down);down.recycle();
        scroll.scrollTo(0,300);CalmScrollView.restoreTo(scroll,1200);assertEquals("o leitor já está a deslizar: o lugar guardado não o puxa",300,scroll.getScrollY());
    }
}
