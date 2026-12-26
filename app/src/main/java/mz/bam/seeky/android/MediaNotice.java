package mz.bam.seeky.android;

import android.content.Context;
import android.graphics.*;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.view.View;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.regex.*;

/**
 * 5.91 · O que a notificação e o ecrã bloqueado mostram de uma música, vídeo ou leitura: um nome que se lê
 * (sem extensão nem códigos da câmara e do WhatsApp) e uma imagem: a capa, um fotograma ou uma arte do tema.
 */
final class MediaNotice {
    static final int SIZE = 384;
    static final Pattern STAMPED = Pattern.compile("(?i)^(VID|PTT|AUD|REC)[-_ ]?(20\\d{2}[01]\\d[0-3]\\d)(?:[-_ ]([0-2]\\d)([0-5]\\d)\\d{0,5})?(?:[-_ ]WA\\d+)?(?:[-_ (].*)?$");

    private MediaNotice() {}

    static String title(Context c, String name) {
        String plain = name == null ? "" : name.replaceFirst("\\.[A-Za-z][A-Za-z0-9]{1,4}$", "").trim();
        Matcher m = STAMPED.matcher(plain);
        if (m.matches()) try {
            SimpleDateFormat in = new SimpleDateFormat("yyyyMMdd", Locale.ROOT);
            in.setLenient(false);
            Date day = in.parse(m.group(2));
            boolean en = AppLanguage.english(c);
            String kind = m.group(1).toUpperCase(Locale.ROOT), what = kind.equals("VID") ? "Vídeo" : kind.equals("PTT") ? "Nota de voz" : kind.equals("REC") ? "Gravação" : "Áudio";
            String date = new SimpleDateFormat(en ? "d MMMM" : "d 'de' MMMM", en ? Locale.ENGLISH : new Locale("pt", "PT")).format(day).toLowerCase(en ? Locale.ENGLISH : new Locale("pt", "PT"));
            if (en) date = new SimpleDateFormat("d MMMM", Locale.ENGLISH).format(day);
            return AppLanguage.text(c, what) + (en ? ", " : " de ") + date + (m.group(3) == null ? "" : ", " + m.group(3) + ":" + m.group(4));
        } catch (java.text.ParseException ignored) {}
        plain = plain.replace('_', ' ').replaceAll("\\s+", " ").trim();
        return plain.isEmpty() ? "Seeky" : plain;
    }

    static boolean video(String name, String mime) { return "video".equals(MediaFormats.kind(name == null ? "" : name, mime)); }

    /** Capa incorporada ou um fotograma do vídeo, recortados em quadrado. Fora da thread principal; null se não houver. */
    static Bitmap picture(Context c, Uri uri) {
        MediaMetadataRetriever r = new MediaMetadataRetriever();
        try {
            r.setDataSource(c, uri);
            byte[] bytes = r.getEmbeddedPicture();
            if (bytes != null && bytes.length < 8 * 1024 * 1024) {
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inJustDecodeBounds = true;
                BitmapFactory.decodeByteArray(bytes, 0, bytes.length, o);
                o.inSampleSize = 1;
                while (Math.min(o.outWidth, o.outHeight) / (o.inSampleSize * 2) >= SIZE) o.inSampleSize *= 2;
                o.inJustDecodeBounds = false;
                Bitmap b = BitmapFactory.decodeByteArray(bytes, 0, bytes.length, o);
                if (b != null) return square(b);
            }
            if (r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO) == null) return null;
            Bitmap frame = android.os.Build.VERSION.SDK_INT >= 27 ? r.getScaledFrameAtTime(1_000_000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, SIZE * 2, SIZE * 2) : r.getFrameAtTime(1_000_000);
            return frame == null ? null : square(frame);
        } catch (Exception | OutOfMemoryError ignored) {
            return null;
        } finally {
            try { r.release(); } catch (Exception ignored) {}
        }
    }

    static Bitmap square(Bitmap b) {
        int side = Math.min(b.getWidth(), b.getHeight()), x = (b.getWidth() - side) / 2, y = (b.getHeight() - side) / 2;
        Bitmap out = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        new Canvas(out).drawBitmap(b, new Rect(x, y, x + side, y + side), new Rect(0, 0, SIZE, SIZE), new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG));
        return out;
    }

    /** Sem capa: a cor do tema em degradê, com o ícone de linha fina ao centro. */
    static Bitmap art(Context c, String symbol) {
        int accent = AppPalette.of(c).accent;
        Bitmap out = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, SIZE, SIZE, ThemeColors.blend(accent, 0xff10141d, .30f), ThemeColors.blend(accent, 0xff10141d, .72f), Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, SIZE, SIZE, p);
        p.setShader(new RadialGradient(SIZE * .25f, SIZE * .15f, SIZE * .8f, 0x40ffffff, 0x00ffffff, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, SIZE, SIZE, p);
        int glyph = SIZE * 44 / 100;
        canvas.translate((SIZE - glyph) / 2f, (SIZE - glyph) / 2f);
        draw(new Icons(c, symbol, 0xffffffff), canvas, glyph, glyph);
        return out;
    }

    /** Capa desenhada de um livro sem imagem (leitura em voz alta). */
    static Bitmap book(Context c, String title) {
        Bitmap out = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        canvas.drawColor(BookCoverArt.tone(c, title));
        draw(new BookCoverArt(c, title, ""), canvas, SIZE, SIZE);
        return out;
    }
    static void draw(View v, Canvas canvas, int w, int h) {
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        v.layout(0, 0, w, h);
        v.draw(canvas);
    }
}
