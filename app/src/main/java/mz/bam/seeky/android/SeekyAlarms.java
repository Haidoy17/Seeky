package mz.bam.seeky.android;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Recebe os alarmes dos lembretes; não exportado, só o próprio Seeky o agenda. */
public final class SeekyAlarms extends BroadcastReceiver {
    static final String READING = "mz.bam.seeky.alarm.READING", AGENDA = "mz.bam.seeky.alarm.AGENDA", NOTE = "mz.bam.seeky.alarm.NOTE", TASK = "mz.bam.seeky.alarm.TASK", TASK_DONE = "mz.bam.seeky.alarm.TASK_DONE";

    @Override public void onReceive(Context c, Intent i) {
        String action = i == null ? null : i.getAction();
        try {
            if (READING.equals(action)) ReadingStats.remind(c);
            else if (AGENDA.equals(action)) StudyAgenda.fire(c, i.getLongExtra("id", 0));
            else if (NOTE.equals(action)) NotepadStore.fire(c, i.getLongExtra("id", 0));
            else if (TASK.equals(action)) TaskAlarms.fire(c, i.getLongExtra("id", 0));
            else if (TASK_DONE.equals(action)) TaskAlarms.done(c, i.getLongExtra("id", 0));
            else if (TransferWatch.CANCEL.equals(action)) TransferWatch.cancel = true; // 5.72: Cancelar in the notification
            else if (BibleDaily.VERSE.equals(action) || BibleDaily.PLAN.equals(action) || BibleDaily.SUNDAY.equals(action)) BibleDaily.fire(c, action);
        } catch (Exception e) { AppDiagnostics.record(c, "alarm-receive", e); }
    }

    /** Volta a agendar tudo (arranque do telefone, actualização do Seeky, abertura da aplicação). */
    static void reschedule(Context c) {
        try { ReadingStats.schedule(c); } catch (Exception e) { AppDiagnostics.record(c, "reading-schedule", e); }
        try { StudyAgenda.scheduleAll(c); } catch (Exception e) { AppDiagnostics.record(c, "agenda-schedule", e); }
        try { NotepadStore.scheduleAll(c); } catch (Exception e) { AppDiagnostics.record(c, "notepad-schedule", e); }
        try { BibleDaily.schedule(c); } catch (Exception e) { AppDiagnostics.record(c, "bible-daily-schedule", e); }
        try { TaskAlarms.scheduleAll(c); } catch (Exception e) { AppDiagnostics.record(c, "task-schedule", e); }
        UpdateJob.schedule(c);
    }
}
