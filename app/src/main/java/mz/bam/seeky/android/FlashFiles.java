package mz.bam.seeky.android;

import android.content.*;
import android.net.Uri;
import android.widget.Toast;

/** 5.89 · O que se pode fazer a um resultado do Flash sem sair do que está a fazer. */
final class FlashFiles {
    static final String OPEN = "open", SEND = "send", FOLDER = "folder", WITH = "with", COPY = "copy", MORE = "more";
    static final String[] CODES = {OPEN, SEND, FOLDER, WITH, COPY, MORE}, ICONS = {"document", "share", "folder", "expand", "copy", "more"},
            NAMES = {"Abrir", "Enviar", "Mostrar na pasta", "Abrir com…", "Copiar caminho", "Mais opções"};
    /** A MainActivity mostra o ficheiro na pasta dele em vez de abrir o menu (vai com «quick_uri»). */
    static final String IN_FOLDER = "quick_in_folder";

    /** O pedido ao Android para cada opção; null quando não abre outro ecrã (copiar). */
    static Intent intent(Context c, String what, Catalog.Entry e) {
        if (what.equals(SEND) || what.equals(WITH)) {
            boolean send = what.equals(SEND);
            Uri uri = StorageAccess.shareUri(c, e);
            String mime = MediaFormats.mime(e.name, e.mime);
            Intent i = new Intent(send ? Intent.ACTION_SEND : Intent.ACTION_VIEW);
            if (send) i.setType(mime).putExtra(Intent.EXTRA_STREAM, uri); else i.setDataAndType(uri, mime);
            i.setClipData(ClipData.newRawUri(e.name, uri));
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            return Intent.createChooser(i, AppLanguage.text(c, send ? "Enviar ficheiro" : "Abrir ficheiro")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_GRANT_READ_URI_PERMISSION);
        }
        if (what.equals(FOLDER) || what.equals(MORE))
            return new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("quick_uri", e.uri).putExtra(IN_FOLDER, what.equals(FOLDER));
        return null;
    }

    static void copy(Context c, Catalog.Entry e) {
        String path = e.uri.startsWith("file:") ? String.valueOf(Uri.parse(e.uri).getPath()) : e.path;
        ((ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Localização", path));
        Toast.makeText(c, AppLanguage.text(c, "Localização copiada."), Toast.LENGTH_SHORT).show();
    }

    static void start(Context c, String what, Catalog.Entry e) {
        try { c.startActivity(intent(c, what, e)); }
        catch (Exception ex) { AppDiagnostics.record(c, "flash-file", ex); Toast.makeText(c, AppLanguage.text(c, "Não foi possível abrir este ficheiro."), Toast.LENGTH_SHORT).show(); }
    }

    /** Pasta onde está o ficheiro, curta: «Download», «WhatsApp Images»… */
    static String place(Catalog.Entry e) {
        String p = e.uri.startsWith("file:") ? String.valueOf(Uri.parse(e.uri).getPath()) : e.path == null ? "" : e.path;
        if (p.endsWith("/" + e.name)) p = p.substring(0, p.length() - e.name.length() - 1);
        String[] parts = p.split("/");
        String last = parts.length == 0 ? "" : parts[parts.length - 1].trim();
        return last.isEmpty() || last.equals("0") ? "Armazenamento interno" : last;
    }
    private FlashFiles() {}
}
