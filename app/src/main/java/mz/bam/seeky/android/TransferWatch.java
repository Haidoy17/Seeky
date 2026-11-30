package mz.bam.seeky.android;

import android.app.*;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.view.Gravity;
import android.widget.*;
import java.io.IOException;

/**
 * 5.72 · Envio de ficheiros entre o telemóvel e o computador à vista: a notification with a progress bar, the
 * file, "2 de 5", how much went and Cancelar; when the send was started on the screen, also a window with the
 * same bar (Esconder leaves it in the notification).
 */
final class TransferWatch implements SyncClient.Watch {
    static final String CHANNEL = "seeky_transfers", CANCEL = "mz.bam.seeky.alarm.CANCEL_TRANSFER";
    static final int NOTE = 7300;
    /** Cancelar (notification or window): the file being sent stops and the rest are not sent. */
    static volatile boolean cancel;

    final Context c; final Activity a;
    String name = ""; boolean upload; int index, count, done, failed; long size, startedAt, lastShown;
    UiDialog dialog; TextView fileView, detailView; ProgressBar bar;

    /** {@code a}: the screen that started it (a window with the bar is shown there), or null for the notification only. */
    TransferWatch(Context c, Activity a) {
        this.c = c.getApplicationContext(); this.a = a; cancel = false;
        if (a != null) PlusUi.post(a, this::window);
    }
    void window() {
        if (a.isFinishing() || a.isDestroyed()) return;
        LinearLayout box = new LinearLayout(a); box.setOrientation(LinearLayout.VERTICAL); box.setPadding(PlusUi.dp(a, 4), PlusUi.dp(a, 4), PlusUi.dp(a, 4), 0);
        fileView = new TextView(a); fileView.setTextSize(15); fileView.setTypeface(null, Typeface.BOLD); fileView.setText(AppLanguage.text(a, "A preparar…")); fileView.setTextColor(AppPalette.of(a).ink); box.addView(fileView);
        bar = new ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal); bar.setMax(1000); bar.setIndeterminate(true);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, PlusUi.dp(a, 18)); bp.topMargin = PlusUi.dp(a, 10); box.addView(bar, bp);
        detailView = new TextView(a); detailView.setTextSize(13); detailView.setTextColor(AppPalette.of(a).muted); detailView.setGravity(Gravity.START); box.addView(detailView);
        dialog = new UiDialog.Builder(a).setTitle("Envio de ficheiros").setView(box)
            .setPositiveButton("Esconder", null).setNegativeButton("Cancelar", (d, w) -> { cancel = true; PlusUi.toast(a, "A cancelar…"); }).create();
        dialog.setCancelable(false); dialog.show();
    }

    @Override public void file(String name, boolean upload, int index, int count, long size) {
        this.name = name; this.upload = upload; this.index = index; this.count = count; this.size = size; startedAt = System.currentTimeMillis(); lastShown = 0;
        show(0, size, true);
    }
    @Override public void at(long done, long total) throws IOException {
        if (cancel) throw new IOException(AppLanguage.text(c, "Cancelado."));
        long now = System.currentTimeMillis(); if (now - lastShown < 250 && done < total) return; lastShown = now;
        show(done, total, false);
    }
    @Override public void end(String name, boolean ok) { if (ok) done++; else failed++; }

    String line(long done, long total) {
        int pct = total <= 0 ? 100 : (int) Math.min(100, done * 100 / total);
        long secs = Math.max(1, (System.currentTimeMillis() - startedAt) / 1000); long speed = done / secs;
        String of = count > 1 ? index + " " + AppLanguage.text(c, "de") + " " + count + " · " : index > 1 ? "#" + index + " · " : "";
        return of + Rules.bytes(done) + " " + AppLanguage.text(c, "de") + " " + Rules.bytes(total) + " · " + pct + "%" + (done > 0 && done < total ? " · " + Rules.bytes(speed) + "/s" : "");
    }
    void show(long done, long total, boolean fresh) {
        String title = AppLanguage.text(c, upload ? "A enviar para o computador" : "A receber do computador"), text = name + "\n" + line(done, total);
        int permille = total <= 0 ? 1000 : (int) Math.min(1000, done * 1000 / total);
        try {
            NotificationManager m = c.getSystemService(NotificationManager.class); if (m == null) return;
            m.createNotificationChannel(new NotificationChannel(CHANNEL, AppLanguage.text(c, "Envio de ficheiros"), NotificationManager.IMPORTANCE_LOW));
            PendingIntent stop = PendingIntent.getBroadcast(c, NOTE, new Intent(c, SeekyAlarms.class).setAction(CANCEL), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            Notification n = new Notification.Builder(c, CHANNEL).setSmallIcon(R.drawable.ic_seeky_notification).setContentTitle(title).setContentText(name)
                .setStyle(new Notification.BigTextStyle().bigText(text)).setProgress(1000, permille, false).setOngoing(true).setOnlyAlertOnce(true)
                .addAction(new Notification.Action.Builder(null, AppLanguage.text(c, "Cancelar"), stop).build()).build();
            m.notify(NOTE, n);
        } catch (Exception ignored) {}
        if (dialog != null && a != null) PlusUi.post(a, () -> {
            if (!dialog.isShowing()) return;
            fileView.setText((upload ? "↑ " : "↓ ") + name); bar.setIndeterminate(false); bar.setProgress(permille); detailView.setText(line(done, total));
        });
    }
    /** All done: the notification says how it went and the window closes. */
    void finish(String summary) {
        try {
            NotificationManager m = c.getSystemService(NotificationManager.class);
            if (m != null) {
                if (done + failed == 0) m.cancel(NOTE);
                else m.notify(NOTE, new Notification.Builder(c, CHANNEL).setSmallIcon(R.drawable.ic_seeky_notification).setContentTitle(AppLanguage.text(c, cancel ? "Envio cancelado" : failed > 0 ? "Envio terminado com erros" : "Envio concluído")).setContentText(summary).setStyle(new Notification.BigTextStyle().bigText(summary)).setAutoCancel(true).build());
            }
        } catch (Exception ignored) {}
        if (dialog != null && a != null) PlusUi.post(a, () -> { try { dialog.dismiss(); } catch (Exception ignored) {} });
    }
}
