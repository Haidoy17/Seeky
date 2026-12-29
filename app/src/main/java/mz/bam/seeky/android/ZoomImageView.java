package mz.bam.seeky.android;
import android.content.Context;
import android.graphics.Matrix;
import android.graphics.drawable.Drawable;
import android.view.*;
import android.widget.ImageView;

class ZoomImageView extends ImageView {
 Runnable tapped;final Matrix matrix=new Matrix();int turns;float scale=1,base=1,tx=0,ty=0,lastX,lastY,tapX=-1,tapY=-1;final ScaleGestureDetector pinch;final GestureDetector taps;
 ZoomImageView(Context c){super(c);setScaleType(ScaleType.MATRIX);pinch=new ScaleGestureDetector(c,new ScaleGestureDetector.SimpleOnScaleGestureListener(){public boolean onScale(ScaleGestureDetector d){float next=Math.max(base,Math.min(base*8,scale*d.getScaleFactor()));float factor=next/scale;tx=d.getFocusX()-(d.getFocusX()-tx)*factor;ty=d.getFocusY()-(d.getFocusY()-ty)*factor;scale=next;apply();return true;}});taps=new GestureDetector(c,new GestureDetector.SimpleOnGestureListener(){public boolean onDown(MotionEvent e){return true;}public boolean onSingleTapConfirmed(MotionEvent e){tapX=e.getX();tapY=e.getY();if(tapped!=null)tapped.run();return true;}public boolean onDoubleTap(MotionEvent e){if(scale>base*1.1f)fit();else zoom(2.5f);return true;}});setContentDescription("Imagem: use dois dedos para ampliar; arraste para mover; toque duplo para ajustar.");}
 void zoom(float factor){float next=Math.max(base,Math.min(base*8,scale*factor));float f=next/scale;tx=getWidth()/2f-(getWidth()/2f-tx)*f;ty=getHeight()/2f-(getHeight()/2f-ty)*f;scale=next;apply();}
 int imageWidth(Drawable d){return turns%2==0?d.getIntrinsicWidth():d.getIntrinsicHeight();}
 int imageHeight(Drawable d){return turns%2==0?d.getIntrinsicHeight():d.getIntrinsicWidth();}
 void rotate(){turns=(turns+1)%4;fit();}
 /** 5.99: espaço reservado a toda a volta (barras de vidro por cima da fotografia); as páginas usam a vista inteira. */
 final android.graphics.Rect room=new android.graphics.Rect();
 float roomWidth(){return Math.max(1,getWidth()-room.left-room.right);}
 float roomHeight(){return Math.max(1,getHeight()-room.top-room.bottom);}
 void fit(){Drawable d=getDrawable();if(d==null||getWidth()==0)return;base=Math.min(roomWidth()/Math.max(1,imageWidth(d)),roomHeight()/Math.max(1,imageHeight(d)));scale=base;apply();}
 /** Mais pequena do que o espaço fica ao centro; maior, desliza até às margens. */
 static float place(float at,float size,float from,float space){return size<=space?from+(space-size)/2:Math.max(from+space-size,Math.min(from,at));}
 void apply(){Drawable d=getDrawable();if(d==null)return;float w=imageWidth(d)*scale,h=imageHeight(d)*scale;tx=place(tx,w,room.left,roomWidth());ty=place(ty,h,room.top,roomHeight());matrix.reset();matrix.postTranslate(-d.getIntrinsicWidth()/2f,-d.getIntrinsicHeight()/2f);matrix.postRotate(turns*90);matrix.postTranslate(imageWidth(d)/2f,imageHeight(d)/2f);matrix.postScale(scale,scale);matrix.postTranslate(tx,ty);setImageMatrix(matrix);}
 protected void onSizeChanged(int w,int h,int oldw,int oldh){super.onSizeChanged(w,h,oldw,oldh);fit();}
 public boolean onTouchEvent(MotionEvent e){pinch.onTouchEvent(e);taps.onTouchEvent(e);switch(e.getActionMasked()){case MotionEvent.ACTION_DOWN:lastX=e.getX();lastY=e.getY();break;case MotionEvent.ACTION_MOVE:if(e.getPointerCount()==1&&!pinch.isInProgress()){tx+=e.getX()-lastX;ty+=e.getY()-lastY;apply();}lastX=e.getX();lastY=e.getY();break;case MotionEvent.ACTION_UP:performClick();break;}return true;}
 public boolean performClick(){super.performClick();return true;}
}
