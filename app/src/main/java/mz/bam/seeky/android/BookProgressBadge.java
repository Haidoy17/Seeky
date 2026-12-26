package mz.bam.seeky.android;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** 5.91: o progresso da leitura é um traço fino (por baixo do título ou no fundo da capa), em vez de um círculo sobre a capa. */
final class BookProgressBadge extends View {
    final int percent,accent,track;final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    /** {@code overCover}: por cima da capa, com fundo escuro; um livro por começar não mostra nada. */
    final boolean overCover;
    BookProgressBadge(Context context,int progress,boolean overCover){super(context);this.overCover=overCover;percent=Math.max(0,Math.min(100,progress));AppPalette look=AppPalette.of(context);accent=overCover?0xf2ffffff:look.accent;track=overCover?0x8c10141d:look.ink&0xffffff|0x1f000000;setContentDescription(percent+"% "+AppLanguage.text(context,"lido"));}
    @Override protected void onDraw(Canvas canvas){super.onDraw(canvas);if(overCover&&percent==0)return;float w=getWidth(),h=getHeight(),r=h/2;paint.setColor(track);canvas.drawRoundRect(0,0,w,h,r,r,paint);if(percent==0)return;paint.setColor(accent);canvas.drawRoundRect(0,0,Math.max(h,w*percent/100f),h,r,r,paint);}
}
