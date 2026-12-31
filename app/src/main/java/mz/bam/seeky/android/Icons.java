package mz.bam.seeky.android;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Crisp native vector icons; original Seeky wordmark is left untouched. */
final class Icons extends View {
    String name; int color; final Paint p=new Paint(3);
    /** 5.86: um só traço fino (1,45 na grelha de 24) em todos os temas. */
    final float stroke;
    /** 5.86: versão preenchida do símbolo (separador escolhido, como nos ícones do iOS). */
    boolean filled;
    Icons filled(boolean on){if(filled!=on){filled=on;invalidate();}return this;}
    Icons(Context c,String name,int color){super(c);this.name=name;this.color=color;stroke=1.45f;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
    void setSymbol(String name,int color){if(!this.name.equals(name)||this.color!=color){this.name=name;this.color=color;invalidate();}}
    void number(Canvas canvas,String n){Paint.Style was=p.getStyle();float w=p.getStrokeWidth();p.setStyle(Paint.Style.FILL);p.setStrokeWidth(0);p.setTextAlign(Paint.Align.CENTER);p.setTextSize(7.2f);p.setFakeBoldText(true);canvas.drawText(n,12,15.4f,p);p.setFakeBoldText(false);p.setStyle(was);p.setStrokeWidth(w);}
    /** 5.86: folha com canto dobrado, base comum de todos os ficheiros. */
    void sheet(Canvas c){android.graphics.Path d=new android.graphics.Path();d.moveTo(14,2.5f);d.lineTo(6.5f,2.5f);d.quadTo(4.5f,2.5f,4.5f,4.5f);d.lineTo(4.5f,19.5f);d.quadTo(4.5f,21.5f,6.5f,21.5f);d.lineTo(17.5f,21.5f);d.quadTo(19.5f,21.5f,19.5f,19.5f);d.lineTo(19.5f,8);d.close();c.drawPath(d,p);android.graphics.Path f=new android.graphics.Path();f.moveTo(14,2.5f);f.lineTo(14,6.5f);f.quadTo(14,8,15.5f,8);f.lineTo(19.5f,8);c.drawPath(f,p);}
    /** Etiqueta fina com 1–3 letras dentro da folha (PDF, W, X, P). */
    void tag(Canvas c,String t){c.drawRoundRect(6.4f,12.2f,17.6f,18.8f,1.8f,1.8f,p);Paint.Style was=p.getStyle();float w=p.getStrokeWidth();p.setStyle(Paint.Style.FILL);p.setStrokeWidth(0);p.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));p.setTextAlign(Paint.Align.CENTER);p.setTextSize(t.length()>1?5f:5.4f);p.setLetterSpacing(0);p.setFakeBoldText(true);c.drawText(t,12,17.4f,p);p.setFakeBoldText(false);p.setLetterSpacing(0);p.setStyle(was);p.setStrokeWidth(w);}
    android.graphics.Path poly(float... pts){android.graphics.Path q=new android.graphics.Path();q.moveTo(pts[0],pts[1]);for(int i=2;i+1<pts.length;i+=2)q.lineTo(pts[i],pts[i+1]);q.close();return q;}
    /** Desenho preenchido dos símbolos da barra de navegação; false para os que ficam em linha. */
    boolean solid(Canvas c){Paint.Style was=p.getStyle();p.setStyle(Paint.Style.FILL_AND_STROKE);boolean done=true;
        switch(name){
            case "home":c.drawPath(poly(3,10,12,3,21,10,21,21,15,21,15,14,9,14,9,21,3,21),p);break;
            case "folder":c.drawPath(poly(3,5,9,5,11,8,21,8,21,20,3,20),p);break;
            case "book":c.drawPath(poly(11.2f,6.4f,8,3.6f,2.6f,3.6f,2.6f,17.4f,8,17.4f,11.2f,19.6f),p);c.drawPath(poly(12.8f,6.4f,16,3.6f,21.4f,3.6f,21.4f,17.4f,16,17.4f,12.8f,19.6f),p);break;
            case "course":c.drawPath(poly(2,9,12,4,22,9,12,14),p);c.drawPath(poly(6,11.6f,12,14.8f,18,11.6f,18,17,12,20,6,17),p);p.setStyle(Paint.Style.STROKE);line(c,22,9,22,17);break;
            case "search":p.setStyle(Paint.Style.STROKE);float w=p.getStrokeWidth();p.setStrokeWidth(w*1.45f);c.drawCircle(10.5f,10.5f,6.3f,p);line(c,15.5f,15.5f,20.5f,20.5f);p.setStrokeWidth(w);break;
            case "more":p.setStyle(Paint.Style.FILL);c.drawCircle(12,5,2.1f,p);c.drawCircle(12,12,2.1f,p);c.drawCircle(12,19,2.1f,p);break;
            default:done=false;}
        p.setStyle(was);return done;}
    void line(Canvas c,float... points){for(int i=0;i+3<points.length;i+=2)c.drawLine(points[i],points[i+1],points[i+2],points[i+3],p);}
    @Override protected void onDraw(Canvas canvas){
        super.onDraw(canvas);canvas.save();float s=Math.min(getWidth(),getHeight())/24f;canvas.translate((getWidth()-24*s)/2,(getHeight()-24*s)/2);canvas.scale(s,s);p.setColor(color);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(stroke);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
        if(filled&&solid(canvas)){canvas.restore();return;}
        switch(name){
            case "chevron":line(canvas,9,5,16,12,9,19);break;
            case "minus":line(canvas,5,12,19,12);break;
            case "phone":canvas.drawRoundRect(6,2,18,22,3,3,p);line(canvas,10,18,14,18);break;
            case "usb":canvas.drawRoundRect(5,9,19,22,3,3,p);line(canvas,8,9,8,2,16,2,16,9);line(canvas,11,4,11,6);line(canvas,14,4,14,6);break;

            case "eye":{android.graphics.Path e=new android.graphics.Path();e.moveTo(2.5f,12);e.quadTo(12,3.5f,21.5f,12);e.quadTo(12,20.5f,2.5f,12);e.close();canvas.drawPath(e,p);}canvas.drawCircle(12,12,3,p);break;
            case "motion":canvas.drawCircle(15,12,5.5f,p);line(canvas,3,8,7,8);line(canvas,2,12,7,12);line(canvas,3,16,7,16);break;
            case "dot":canvas.drawCircle(7.5f,7.5f,3.5f,p);canvas.drawRoundRect(13,4,20,11,1.6f,1.6f,p);{android.graphics.Path t=new android.graphics.Path();t.moveTo(7.5f,13.4f);t.lineTo(11.3f,20);t.lineTo(3.7f,20);t.close();canvas.drawPath(t,p);}line(canvas,16.5f,13.5f,16.5f,20.5f);line(canvas,13,17,20,17);break;
            case "pin":line(canvas,9,3.5f,15,3.5f);line(canvas,10,3.5f,10,9,7,13,17,13,14,9,14,3.5f);line(canvas,12,13,12,20.5f);break;
            case "tasks":line(canvas,3.5f,6.5f,5.2f,8.2f,8.2f,5.2f);line(canvas,11,7,20.5f,7);line(canvas,3.5f,12.5f,5.2f,14.2f,8.2f,11.2f);line(canvas,11,13,20.5f,13);line(canvas,11,19,20.5f,19);canvas.drawCircle(5.8f,19,1.6f,p);break;
            case "import":line(canvas,12,3,12,14);line(canvas,7.5f,9.5f,12,14,16.5f,9.5f);line(canvas,4,14.5f,4,20,20,20,20,14.5f);break;
            case "collection":sheet(canvas);for(int k=0;k<5;k++)line(canvas,k%2==0?10.4f:12,4.4f+k*1.8f,k%2==0?12:13.6f,4.4f+k*1.8f);canvas.drawRoundRect(10.3f,13.6f,13.7f,18.6f,1.5f,1.5f,p);break;
            case "widget":canvas.drawRoundRect(3,3,11,11,2.2f,2.2f,p);canvas.drawRoundRect(13,3,21,11,2.2f,2.2f,p);canvas.drawRoundRect(3,13,11,21,2.2f,2.2f,p);canvas.drawCircle(17,17,4,p);break;
            case "shield":{android.graphics.Path sh=new android.graphics.Path();sh.moveTo(12,2.8f);sh.lineTo(19.5f,5.6f);sh.lineTo(19.5f,11);sh.cubicTo(19.5f,15.8f,16.3f,19.4f,12,21.2f);sh.cubicTo(7.7f,19.4f,4.5f,15.8f,4.5f,11);sh.lineTo(4.5f,5.6f);sh.close();canvas.drawPath(sh,p);}line(canvas,8.7f,11.8f,11,14.1f,15.4f,9.6f);break;
            case "tune":line(canvas,4,7,20,7);line(canvas,4,17,20,17);p.setStyle(Paint.Style.FILL);canvas.drawCircle(9,7,2.4f,p);canvas.drawCircle(15,17,2.4f,p);break;
            case "dictionary":canvas.drawRoundRect(5,3,19,21,2,2,p);line(canvas,9,3,9,21);line(canvas,11.5f,14,14,8,16.5f,14);line(canvas,12.5f,12,15.5f,12);break;
            case "pdfbook":canvas.drawRoundRect(5,3,19,21,2,2,p);line(canvas,8.5f,8,15.5f,8);line(canvas,8.5f,12,15.5f,12);line(canvas,8.5f,16,12.5f,16);break;
            case "info":canvas.drawCircle(12,12,9,p);line(canvas,12,11,12,17);p.setStyle(Paint.Style.FILL);canvas.drawCircle(12,7.6f,1.2f,p);break;
            case "playfill":p.setStyle(Paint.Style.FILL);{android.graphics.Path t=new android.graphics.Path();t.moveTo(8.5f,4.5f);t.lineTo(19.5f,12);t.lineTo(8.5f,19.5f);t.close();canvas.drawPath(t,p);}break;
            case "pausefill":p.setStyle(Paint.Style.FILL);canvas.drawRoundRect(6.5f,4.5f,10.5f,19.5f,1.5f,1.5f,p);canvas.drawRoundRect(13.5f,4.5f,17.5f,19.5f,1.5f,1.5f,p);break;
            case "replay15":case "replay30":canvas.drawArc(3,3,21,21,200,250,false,p);line(canvas,3.6f,4.5f,3.6f,9.2f,8.3f,9.2f);number(canvas,name.substring(6));break;
            case "forward15":case "forward30":canvas.drawArc(3,3,21,21,-90,250,false,p);line(canvas,20.4f,4.5f,20.4f,9.2f,15.7f,9.2f);number(canvas,name.substring(7));break;
            case "replay10":canvas.drawArc(3,3,21,21,200,250,false,p);line(canvas,3.6f,4.5f,3.6f,9.2f,8.3f,9.2f);p.setStrokeWidth(1.4f);line(canvas,9.5f,10,9.5f,15.5f);canvas.drawOval(11.6f,10,15,15.5f,p);break;
            case "forward10":canvas.drawArc(3,3,21,21,-90,250,false,p);line(canvas,20.4f,4.5f,20.4f,9.2f,15.7f,9.2f);p.setStrokeWidth(1.4f);line(canvas,9.5f,10,9.5f,15.5f);canvas.drawOval(11.6f,10,15,15.5f,p);break;
            case "repeat":line(canvas,4,11,4,9,6,7,19,7);line(canvas,16,4,19,7,16,10);line(canvas,20,13,20,15,18,17,5,17);line(canvas,8,14,5,17,8,20);break;
            case "speed":canvas.drawArc(3,5,21,23,180,180,false,p);line(canvas,12,14,16.5f,9.5f);p.setStyle(Paint.Style.FILL);canvas.drawCircle(12,14,1.4f,p);break;
            case "fit":line(canvas,4,9,4,4,9,4);line(canvas,15,4,20,4,20,9);line(canvas,20,15,20,20,15,20);line(canvas,9,20,4,20,4,15);canvas.drawRoundRect(8,8,16,16,1.5f,1.5f,p);break;
            case "lock":canvas.drawRoundRect(5,10.5f,19,21,3,3,p);canvas.drawArc(8,3,16,15,180,180,false,p);line(canvas,8,9,8,10.5f);line(canvas,16,9,16,10.5f);line(canvas,12,14.5f,12,17);break;
            case "power":canvas.drawArc(4,4,20,21,-50,280,false,p);line(canvas,12,2,12,11);break;
            case "more":p.setStyle(Paint.Style.FILL);canvas.drawCircle(12,5,1.7f,p);canvas.drawCircle(12,12,1.7f,p);canvas.drawCircle(12,19,1.7f,p);break;
            case "speaker":line(canvas,3,9,7,9,12,5,12,19,7,15,3,15,3,9);canvas.drawArc(9,5,22,19,-65,130,false,p);canvas.drawArc(12,8,19,16,-65,130,false,p);break;
            case "bookmark":line(canvas,6,3,18,3,18,21,12,17,6,21,6,3);break;
            case "viewlist":line(canvas,4,6,20,6);line(canvas,4,12,20,12);line(canvas,4,18,20,18);break;
            case "viewdetails":for(int y=0;y<2;y++){canvas.drawRoundRect(3.5f,4+y*9.5f,9.5f,10+y*9.5f,1.6f,1.6f,p);line(canvas,13,5.5f+y*9.5f,20.5f,5.5f+y*9.5f);line(canvas,13,8.8f+y*9.5f,18,8.8f+y*9.5f);}break;
            case "viewcontents":canvas.drawRoundRect(3.5f,4,11,14,1.8f,1.8f,p);line(canvas,14,5.5f,20.5f,5.5f);line(canvas,14,9,20.5f,9);line(canvas,14,12.5f,18.5f,12.5f);line(canvas,3.5f,18.5f,20.5f,18.5f);break;
            case "viewblocks":for(int y=0;y<2;y++)canvas.drawRoundRect(3.5f,4+y*9,20.5f,11+y*9,2.2f,2.2f,p);line(canvas,9,4,9,11);line(canvas,9,13,9,20);break;
            case "viewicons":p.setStyle(Paint.Style.FILL);for(int x=0;x<3;x++)for(int y=0;y<3;y++)canvas.drawRoundRect(4+x*6.2f,4+y*6.2f,7.6f+x*6.2f,7.6f+y*6.2f,1.1f,1.1f,p);break;
            case "contents":line(canvas,8,5,21,5);line(canvas,8,12,21,12);line(canvas,8,19,21,19);canvas.drawCircle(3,5,.8f,p);canvas.drawCircle(3,12,.8f,p);canvas.drawCircle(3,19,.8f,p);break;
            case "rotate":canvas.drawRoundRect(5,5,19,19,2,2,p);canvas.drawArc(1,1,23,23,190,100,false,p);line(canvas,16,1,21,3,18,7);break;
            case "note":canvas.drawRoundRect(3,3,21,18,3,3,p);line(canvas,4,18,4,22,9,18);line(canvas,12,6,12,14);line(canvas,8,10,16,10);break;
            case "type":line(canvas,3,20,9,4,15,20);line(canvas,5,14,13,14);canvas.drawArc(16,11,23,21,0,360,false,p);line(canvas,23,11,23,21);break;
            case "stop":canvas.drawRoundRect(5,5,19,19,2,2,p);break;
            case "pdf":case "word":case "excel":case "slides":sheet(canvas);tag(canvas,name.equals("pdf")?"PDF":name.equals("word")?"W":name.equals("excel")?"X":"P");break;
            case "android":{android.graphics.Path b=new android.graphics.Path();b.moveTo(12,2.6f);b.lineTo(20,7);b.lineTo(20,17);b.lineTo(12,21.4f);b.lineTo(4,17);b.lineTo(4,7);b.close();canvas.drawPath(b,p);}line(canvas,4,7,12,11.4f,20,7);line(canvas,12,11.4f,12,21.4f);line(canvas,8,4.8f,16,9.2f);break;
            case "course":line(canvas,2,9,12,4,22,9,12,14,2,9);line(canvas,6,11,6,17,12,20,18,17,18,11);line(canvas,22,9,22,17);break;
            case "flash":line(canvas,14,2,5,14,11,14,10,22,20,9,14,9,14,2);break;
            case "play":line(canvas,8,4,20,12,8,20,8,4);break;
            case "pause":canvas.drawRoundRect(6.5f,4.5f,10.5f,19.5f,1.6f,1.6f,p);canvas.drawRoundRect(13.5f,4.5f,17.5f,19.5f,1.6f,1.6f,p);break; // polish: two rounded bars (two thin lines read as "| |")
            case "globe":canvas.drawCircle(12,12,9,p);canvas.drawOval(8,3,16,21,p);line(canvas,3,12,21,12);break;
            case "palette":canvas.drawCircle(12,12,9,p);canvas.drawCircle(8,8,1,p);canvas.drawCircle(15,7,1,p);canvas.drawCircle(17,13,1,p);canvas.drawCircle(8,15,1,p);break;
            case "account":canvas.drawCircle(12,8,4,p);canvas.drawArc(3,13,21,27,180,180,false,p);break;
            case "book":line(canvas,12,5,12,21);line(canvas,12,6,8,3,2,3,2,18,8,18,12,21,16,18,22,18,22,3,16,3,12,6);break;
            case "add":line(canvas,12,4,12,20);line(canvas,4,12,20,12);break;
            case "cards":canvas.drawRoundRect(6,5,21,21,3,3,p);line(canvas,16,2,3,2,3,16);line(canvas,10,11,17,11);line(canvas,10,15,15,15);break;
            case "quiz":canvas.drawCircle(12,12,9,p);canvas.drawArc(8,6,16,13,190,280,false,p);line(canvas,12,13,12,15);canvas.drawCircle(12,18,.5f,p);break;
            case "calendar":canvas.drawRoundRect(3,5,21,21,3,3,p);line(canvas,3,10,21,10);line(canvas,8,2,8,7);line(canvas,16,2,16,7);line(canvas,7,14,10,14);line(canvas,14,14,17,14);break;
            case "check":line(canvas,4,12,10,18,21,5);break;
            case "search":canvas.drawCircle(10.5f,10.5f,6.5f,p);line(canvas,15.5f,15.5f,21,21);break;
            case "home":line(canvas,3,10,12,3,21,10,21,21,15,21,15,14,9,14,9,21,3,21,3,10);break;
            case "folder":line(canvas,3,7,3,5,9,5,11,8,21,8,21,20,3,20,3,7);break;
            case "star":Path star=new Path();for(int i=0;i<10;i++){double a=-Math.PI/2+i*Math.PI/5;float r=i%2==0?9:4;float x=12+(float)Math.cos(a)*r,y=12+(float)Math.sin(a)*r;if(i==0)star.moveTo(x,y);else star.lineTo(x,y);}star.close();canvas.drawPath(star,p);break;
            case "tools":case "grid":for(int x=0;x<2;x++)for(int y=0;y<2;y++)canvas.drawRoundRect(3.5f+x*9.5f,3.5f+y*9.5f,11+x*9.5f,11+y*9.5f,2.2f,2.2f,p);break;
            case "settings":canvas.drawCircle(12,12,3,p);Path gear=new Path();for(int j=0;j<32;j++){double a=j*Math.PI/16;float r=(j%4==0||j%4==3)?10:8;float x=12+(float)Math.cos(a)*r,y=12+(float)Math.sin(a)*r;if(j==0)gear.moveTo(x,y);else gear.lineTo(x,y);}gear.close();canvas.drawPath(gear,p);break;
            case "image":canvas.drawRoundRect(3,4,21,20,3,3,p);canvas.drawCircle(8,9,1.6f,p);line(canvas,4,18,10,12,14,16,17,13,21,17);break;
            case "video":canvas.drawRoundRect(2.5f,5,21.5f,19,3.5f,3.5f,p);{android.graphics.Path t=new android.graphics.Path();t.moveTo(10,9);t.lineTo(15.2f,12);t.lineTo(10,15);t.close();canvas.drawPath(t,p);}break;
            case "audio":line(canvas,9,17,9,5,19,3,19,15);canvas.drawOval(3,16,9,21,p);canvas.drawOval(13,14,19,19,p);break;
            case "shuffle":line(canvas,3,17,8,17,15,7,20,7);line(canvas,17,4,20,7,17,10);line(canvas,3,7,8,7,15,17,20,17);line(canvas,17,14,20,17,17,20);break;
            case "skipnext":p.setStyle(Paint.Style.FILL);{android.graphics.Path t=new android.graphics.Path();t.moveTo(5,5);t.lineTo(15.5f,12);t.lineTo(5,19);t.close();canvas.drawPath(t,p);}canvas.drawRoundRect(16.5f,5,19.5f,19,1.2f,1.2f,p);break;
            case "skipprev":p.setStyle(Paint.Style.FILL);{android.graphics.Path t=new android.graphics.Path();t.moveTo(19,5);t.lineTo(8.5f,12);t.lineTo(19,19);t.close();canvas.drawPath(t,p);}canvas.drawRoundRect(4.5f,5,7.5f,19,1.2f,1.2f,p);break;
            case "heart":{android.graphics.Path h=new android.graphics.Path();h.moveTo(12,20);h.cubicTo(4,14.5f,2.5f,10.5f,3.5f,7.5f);h.cubicTo(4.8f,3.8f,9.8f,3.2f,12,7);h.cubicTo(14.2f,3.2f,19.2f,3.8f,20.5f,7.5f);h.cubicTo(21.5f,10.5f,20,14.5f,12,20);h.close();canvas.drawPath(h,p);}break;
            case "heartfill":p.setStyle(Paint.Style.FILL);{android.graphics.Path h=new android.graphics.Path();h.moveTo(12,20);h.cubicTo(4,14.5f,2.5f,10.5f,3.5f,7.5f);h.cubicTo(4.8f,3.8f,9.8f,3.2f,12,7);h.cubicTo(14.2f,3.2f,19.2f,3.8f,20.5f,7.5f);h.cubicTo(21.5f,10.5f,20,14.5f,12,20);h.close();canvas.drawPath(h,p);}break;
            case "lyrics":line(canvas,4,6,15,6);line(canvas,4,10,15,10);line(canvas,4,14,11,14);line(canvas,4,18,9,18);canvas.drawCircle(16,18,2.2f,p);line(canvas,18.2f,18,18.2f,9,21,10);break;
            case "queue":line(canvas,4,6,16,6);line(canvas,4,11,16,11);line(canvas,4,16,10,16);p.setStyle(Paint.Style.FILL);{android.graphics.Path t=new android.graphics.Path();t.moveTo(14,14);t.lineTo(20.5f,17.5f);t.lineTo(14,21);t.close();canvas.drawPath(t,p);}break;
            case "timer":canvas.drawCircle(12,13.5f,7.5f,p);line(canvas,12,13.5f,12,9.5f);line(canvas,9.5f,3,14.5f,3);line(canvas,18.5f,6.5f,19.8f,5.2f);break;
            case "screenrotate":canvas.drawRoundRect(7,3,17,21,2.5f,2.5f,p);line(canvas,10.5f,18,13.5f,18);canvas.drawArc(1.5f,6,8.5f,14,110,140,false,p);line(canvas,2.2f,8.8f,2.6f,11.2f,5,10.6f);break;
            case "locate":canvas.drawCircle(12,12,6.5f,p);line(canvas,12,2.5f,12,5.5f);line(canvas,12,18.5f,12,21.5f);line(canvas,2.5f,12,5.5f,12);line(canvas,18.5f,12,21.5f,12);p.setStyle(Paint.Style.FILL);canvas.drawCircle(12,12,2.2f,p);break;
            case "aspect":canvas.drawRoundRect(3,5,21,19,2.5f,2.5f,p);line(canvas,6.5f,10,6.5f,8.5f,9,8.5f);line(canvas,17.5f,14,17.5f,15.5f,15,15.5f);break;
            case "paste":canvas.drawRoundRect(5,5,19,21,2.5f,2.5f,p);canvas.drawRoundRect(9,3,15,7,1.5f,1.5f,p);line(canvas,8.5f,11,15.5f,11);line(canvas,8.5f,15,13.5f,15);break;
            case "wifi":canvas.drawArc(2,5,22,25,225,90,false,p);canvas.drawArc(6,9,18,21,225,90,false,p);canvas.drawArc(10,13,14,17,225,90,false,p);canvas.drawCircle(12,19,0.6f,p);break;
            case "chart":line(canvas,4,4,4,20,20,20);line(canvas,8,16,8,12);line(canvas,12,16,12,8);line(canvas,16,16,16,10);break;
            case "camera":canvas.drawRoundRect(3,7,21,19,3,3,p);line(canvas,8,7,9.5f,4.5f,14.5f,4.5f,16,7);canvas.drawCircle(12,13,3.5f,p);break;
            case "translate":line(canvas,3,6,13,6);line(canvas,8,4,8,6);line(canvas,5,6,7.5f,12,11,14);line(canvas,11,6,9,11,5,14);line(canvas,13,20,16.5f,11,20,20);line(canvas,14.2f,17,18.8f,17);break;
            case "clock":canvas.drawCircle(12,12,9,p);line(canvas,12,6,12,12,16,14);break;
            case "float":canvas.drawRoundRect(3,3,21,21,4,4,p);canvas.drawRoundRect(11,11,22,21,3,3,p);line(canvas,7,8,15,8);break;
            case "swap":line(canvas,3,8,20,8);line(canvas,16,4,20,8,16,12);line(canvas,21,16,4,16);line(canvas,8,12,4,16,8,20);break;
            case "move":line(canvas,12,2,12,22);line(canvas,2,12,22,12);line(canvas,9,5,12,2,15,5);line(canvas,9,19,12,22,15,19);line(canvas,5,9,2,12,5,15);line(canvas,19,9,22,12,19,15);break;
            case "pages":canvas.drawRoundRect(3,3,10.5f,11,1.5f,1.5f,p);canvas.drawRoundRect(13.5f,3,21,11,1.5f,1.5f,p);canvas.drawRoundRect(3,14,10.5f,22,1.5f,1.5f,p);canvas.drawRoundRect(13.5f,14,21,22,1.5f,1.5f,p);break;
            case "copy":canvas.drawRoundRect(8,8,21,21,3,3,p);line(canvas,16,4,16,3,3,3,3,16,4,16);break;
            case "filters":line(canvas,4,6,20,6);line(canvas,4,12,20,12);line(canvas,4,18,20,18);canvas.drawCircle(9,6,2,p);canvas.drawCircle(16,12,2,p);canvas.drawCircle(8,18,2,p);break;
            case "arrow":line(canvas,4,12,20,12,14,6);line(canvas,20,12,14,18);break;
            case "back":line(canvas,20,12,4,12,10,6);line(canvas,4,12,10,18);break;
            case "trash":line(canvas,4,6,20,6);line(canvas,9,3,15,3,16,6);line(canvas,6,6,7,21,17,21,18,6);line(canvas,10,10,10,17);line(canvas,14,10,14,17);break;
            case "edit":line(canvas,4,16,16,4,20,8,8,20,4,20,4,16);line(canvas,13,7,17,11);break;
            case "collapse":line(canvas,3,9,9,9,9,3);line(canvas,15,3,15,9,21,9);line(canvas,21,15,15,15,15,21);line(canvas,9,21,9,15,3,15);break;
            case "expand":line(canvas,9,3,3,3,3,9);line(canvas,15,3,21,3,21,9);line(canvas,21,15,21,21,15,21);line(canvas,9,21,3,21,3,15);break;
            case "close":line(canvas,6,6,18,18);line(canvas,18,6,6,18);break;
            case "sparkle":{android.graphics.Path k=new android.graphics.Path();k.moveTo(10,3);k.quadTo(11,11,18,12.5f);k.quadTo(11,14,10,22);k.quadTo(9,14,2,12.5f);k.quadTo(9,11,10,3);k.close();canvas.drawPath(k,p);}line(canvas,19,2,19,7);line(canvas,16.5f,4.5f,21.5f,4.5f);break;case "undo":{android.graphics.Path u=new android.graphics.Path();u.moveTo(4,8);u.lineTo(15,8);u.quadTo(20,8,20,13);u.quadTo(20,18,15,18);u.lineTo(9,18);canvas.drawPath(u,p);}line(canvas,8,4,4,8,8,12);break;case "redo":{android.graphics.Path u=new android.graphics.Path();u.moveTo(20,8);u.lineTo(9,8);u.quadTo(4,8,4,13);u.quadTo(4,18,9,18);u.lineTo(15,18);canvas.drawPath(u,p);}line(canvas,16,4,20,8,16,12);break;case "refresh":canvas.drawArc(4,4,20,20,35,290,false,p);line(canvas,20,4,20,10,14,10);break;
            case "scan":line(canvas,3,8,3,3,8,3);line(canvas,16,3,21,3,21,8);line(canvas,21,16,21,21,16,21);line(canvas,8,21,3,21,3,16);line(canvas,7,8,17,8);line(canvas,12,8,12,17);break;
            case "restore":canvas.drawArc(4,4,20,20,150,300,false,p);line(canvas,3,4,3,10,9,10);line(canvas,12,7,12,12,16,14);break;
            case "mic":canvas.drawRoundRect(9,3,15,15,3,3,p);canvas.drawArc(6,7,18,19,0,180,false,p);line(canvas,12,19,12,22);line(canvas,8,22,16,22);break;
            case "share":line(canvas,7,11,16,6);line(canvas,7,13,16,18);canvas.drawCircle(5,12,2.5f,p);canvas.drawCircle(18,5,2.5f,p);canvas.drawCircle(18,19,2.5f,p);break;
            case "storage":canvas.drawRoundRect(3,5,21,19,3,3,p);line(canvas,3,13,21,13);line(canvas,6.5f,16,11,16);p.setStyle(Paint.Style.FILL);canvas.drawCircle(17.2f,16,1,p);p.setStyle(Paint.Style.STROKE);break;
            default:sheet(canvas);line(canvas,8.5f,12.5f,15.5f,12.5f);line(canvas,8.5f,16,13.5f,16);break;
        }
        canvas.restore();
    }
    static String category(String c){return c.equals("PDF")?"pdf":c.equals("Aplicações")?"android":c.equals("Imagens")?"image":c.equals("Vídeos")?"video":c.equals("Áudio")?"audio":c.equals("Pastas")?"folder":"document";}
}
