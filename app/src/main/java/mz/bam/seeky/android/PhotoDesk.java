package mz.bam.seeky.android;

import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.Build;
import android.widget.*;
import java.io.*;
import java.util.*;

/** 5.99 · Visualizador de fotografias: abre a fotografia, conhece as vizinhas da mesma pasta e mostra os pormenores. */
final class PhotoDesk implements PhotoView.Turner {
    static final int DARK = 0xff0b0d12;
    static final class Shot { final Uri uri; final String name, mime; Shot(Uri uri, String name, String mime) { this.uri = uri; this.name = name; this.mime = mime; } }
    final ReaderActivity a;
    List<Shot> album = Collections.emptyList();
    int at = -1, request;
    PhotoView view;
    String details = "", more = "";

    PhotoDesk(ReaderActivity a) { this.a = a; }

    void open() {
        final int wanted = ++request; final Uri uri = a.uri; final String name = a.name;
        a.worker.execute(() -> {
            if (a.dead || wanted != request) return;
            try {
                int[] size = {0, 0}; Drawable photo = decode(uri, a.imageCap(), size, false); Bitmap small = null;
                try { Drawable tiny = decode(uri, 64, new int[2], true); if (tiny instanceof BitmapDrawable) small = ((BitmapDrawable) tiny).getBitmap(); } catch (Exception | OutOfMemoryError ignored) { /* fica o fundo escuro */ }
                final Bitmap glow = small; final String shape = a.imageDetails(size[0], size[1], a.imageBytes()), extra = camera(uri);
                a.ui(() -> { if (wanted != request) return; show(photo, glow); details = shape; more = extra; status(); });
                if (at < 0) { List<Shot> found = around(uri); a.ui(() -> { if (wanted != request || found.size() < 2) return; album = found; for (int i = 0; i < found.size(); i++) if (found.get(i).uri.equals(uri)) at = i; status(); }); }
            } catch (Exception | OutOfMemoryError e) {
                a.ui(() -> { if (wanted == request) { view = null; a.failed(new IOException("Não foi possível descodificar esta imagem. Formatos profissionais e RAW podem exigir outra aplicação.", e)); } });
            }
        });
    }

    private void show(Drawable photo, Bitmap glow) {
        if (a.imageDrawable instanceof Animatable) ((Animatable) a.imageDrawable).stop();
        a.imageDrawable = photo;
        if (view == null) {
            a.body.removeAllViews();
            view = new PhotoView(a, this); view.tapped = a.chrome::toggleChrome;
            a.body.addView(view, new LinearLayout.LayoutParams(-1, -1));
            a.controls.removeAllViews();
            tool("fit", "Ajustar ao ecrã", () -> view.fit()); tool("rotate", "Rodar", () -> view.rotate()); tool("info", "Informação da imagem", this::info);
            tool("edit", "Editar foto", () -> PhotoEditorActivity.open(a, a.uri, a.name, a.mime)); tool("share", "Partilhar", () -> ShareTools.file(a, a.uri, a.name, a.mime)); tool("more", "Abrir noutra aplicação", a::external);
        }
        view.show(photo, glow);
        frame();
        if (photo instanceof Animatable && a.resumed) ((Animatable) photo).start();
    }
    private void tool(String symbol, String label, Runnable run) { a.controls.addView(a.readerIcon(symbol, AppLanguage.text(a, label), run), new LinearLayout.LayoutParams(0, -1, 1)); }

    void frame() { if (view != null) view.frame(!a.chrome.hidden, a.dp(a.chrome.compact ? 58 : 76), a.dp(a.chrome.compact ? 58 : 80)); }
    private void status() { a.chrome.title.setText(a.name); a.status.setText((at >= 0 ? (at + 1) + " / " + album.size() + " · " : "") + details); }

    @Override public boolean has(int step) { return at >= 0 && at + step >= 0 && at + step < album.size(); }
    @Override public void turn(int step) {
        if (!has(step)) return;
        at += step; Shot s = album.get(at);
        a.uri = s.uri; a.name = s.name; a.mime = s.mime;
        // rodar o telemóvel ou voltar à aplicação abre esta, e não a primeira
        a.getIntent().setDataAndType(s.uri, s.mime).putExtra("name", s.name).removeExtra("study_title");
        details = ""; status(); open();
    }

    private Drawable decode(Uri uri, int cap, int[] size, boolean plain) throws IOException {
        if (Build.VERSION.SDK_INT >= 28) return ImageDecoder.decodeDrawable(ImageDecoder.createSource(a.getContentResolver(), uri), (decoder, info, src) -> {
            int w = info.getSize().getWidth(), h = info.getSize().getHeight(); size[0] = w; size[1] = h;
            float f = Math.min(1, (float) cap / Math.max(w, h)); decoder.setTargetSize(Math.max(1, (int) (w * f)), Math.max(1, (int) (h * f)));
            if (plain) decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
        });
        BitmapFactory.Options o = new BitmapFactory.Options(); o.inJustDecodeBounds = true;
        try (InputStream in = a.getContentResolver().openInputStream(uri)) { BitmapFactory.decodeStream(in, null, o); }
        size[0] = o.outWidth; size[1] = o.outHeight; o.inSampleSize = 1;
        while (o.outWidth / o.inSampleSize > cap || o.outHeight / o.inSampleSize > cap) o.inSampleSize *= 2;
        o.inJustDecodeBounds = false; Bitmap b;
        try (InputStream in = a.getContentResolver().openInputStream(uri)) { b = BitmapFactory.decodeStream(in, null, o); }
        if (b == null) throw new IOException("Imagem não suportada pelo descodificador do aparelho.");
        return new BitmapDrawable(a.getResources(), b);
    }

    static boolean photo(String name, String mime) { return "image".equals(MediaFormats.kind(name, mime)) && !Arrays.asList("svg", "psd", "ico").contains(MediaFormats.ext(name)); }
    /** As fotografias da mesma pasta, da mais recente para a mais antiga; vazio quando não se sabe a pasta (por exemplo, vinda de outra aplicação). */
    private List<Shot> around(Uri uri) {
        List<Shot> out = new ArrayList<>();
        try (Catalog db = new Catalog(a)) { for (Catalog.Entry e : db.neighbours(uri.toString())) if (photo(e.name, e.mime)) out.add(new Shot(Uri.parse(e.uri), e.name, MediaFormats.mime(e.name, e.mime))); }
        catch (Exception e) { AppDiagnostics.record(a, "photo-album", e); }
        if (has(out, uri)) return out;
        out.clear();
        if (!"file".equals(uri.getScheme())) return out;
        File dir = new File(uri.getPath()).getParentFile(); File[] files = dir == null ? null : dir.listFiles(f -> f.isFile() && !f.getName().startsWith(".") && photo(f.getName(), null));
        if (files == null) return out;
        Map<File, Long> when = new HashMap<>(); for (File f : files) when.put(f, f.lastModified());
        Arrays.sort(files, (x, y) -> { int c = Long.compare(when.get(y), when.get(x)); return c != 0 ? c : x.getName().compareToIgnoreCase(y.getName()); });
        for (File f : files) if (StorageAccess.allowed(a, f)) out.add(new Shot(Uri.fromFile(f), f.getName(), MediaFormats.mime(f.getName(), null)));
        if (!has(out, uri)) out.clear();
        return out;
    }
    private static boolean has(List<Shot> all, Uri uri) { for (Shot s : all) if (s.uri.equals(uri)) return true; return false; }

    /** Data, máquina e exposição escritas na própria fotografia (nunca o lugar). */
    private String camera(Uri uri) {
        StringBuilder b = new StringBuilder();
        try (InputStream in = a.getContentResolver().openInputStream(uri)) {
            if (in == null) return "";
            android.media.ExifInterface x = new android.media.ExifInterface(in);
            line(b, "Tirada em", x.getAttribute("DateTimeOriginal"));
            String maker = clean(x.getAttribute("Make")), model = clean(x.getAttribute("Model"));
            line(b, "Câmara", model.toLowerCase(Locale.ROOT).startsWith(maker.toLowerCase(Locale.ROOT)) ? model : maker + " " + model);
            double open = x.getAttributeDouble("FNumber", 0), time = x.getAttributeDouble("ExposureTime", 0); String iso = clean(x.getAttribute("ISOSpeedRatings"));
            List<String> shot = new ArrayList<>();
            if (open > 0) shot.add(String.format(Locale.ROOT, "f/%.1f", open));
            if (time > 0) shot.add(time < 1 ? "1/" + Math.round(1 / time) + " s" : String.format(Locale.ROOT, "%.1f s", time));
            if (!iso.isEmpty()) shot.add("ISO " + iso);
            line(b, "Exposição", String.join(" · ", shot));
        } catch (Exception | OutOfMemoryError ignored) { /* há formatos sem estes dados */ }
        return b.toString();
    }
    private static String clean(String v) { return v == null ? "" : v.trim(); }
    private void line(StringBuilder b, String label, String value) { value = clean(value); if (!value.isEmpty()) b.append("\n").append(AppLanguage.text(a, label)).append(": ").append(value); }

    void info() {
        new UiDialog.Builder(a).setTitle(a.name).setMessage(details + more + "\n\n" + AppLanguage.text(a, "Toque duplo para ampliar; dois dedos para zoom; arraste para mover.")
                + (at >= 0 ? " " + AppLanguage.text(a, "Deslize para o lado para ver as outras fotografias da pasta.") : "")).setPositiveButton("Fechar", null).show();
    }
}
