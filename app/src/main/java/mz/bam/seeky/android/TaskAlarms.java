package mz.bam.seeky.android;

import android.app.*;
import android.content.*;
import android.os.Build;
import java.util.*;
import org.json.*;

/**
 * 5.63 · Alarmes das tarefas: a task can have a date, an hour and a repetition; at that time a notification rings
 * (with "Concluída"), even when the Seeky is closed. Alarms are kept beside the tasks (note + task text), so the
 * note keeps the same marks on the phone, on Windows and in Word.
 */
final class TaskAlarms {
    private TaskAlarms() {}
    static final String PREFS = "task_alarms", CHANNEL = "seeky_tasks";
    static final class Alarm { long id, note, at; String text = "", repeat = TaskTime.ONCE; }

    static synchronized List<Alarm> all(Context c) {
        List<Alarm> out = new ArrayList<>();
        try { JSONArray a = new JSONArray(c.getSharedPreferences(PREFS, 0).getString("list", "[]"));
            for (int i = 0; i < a.length(); i++) { JSONObject o = a.getJSONObject(i); Alarm x = new Alarm(); x.id = o.getLong("id"); x.note = o.getLong("note"); x.text = o.getString("text"); x.at = o.getLong("at"); x.repeat = o.optString("repeat", TaskTime.ONCE); out.add(x); } }
        catch (Exception ignored) {}
        return out;
    }
    static synchronized void save(Context c, List<Alarm> list) {
        JSONArray a = new JSONArray();
        try { for (Alarm x : list) a.put(new JSONObject().put("id", x.id).put("note", x.note).put("text", x.text).put("at", x.at).put("repeat", x.repeat)); } catch (JSONException ignored) {}
        c.getSharedPreferences(PREFS, 0).edit().putString("list", a.toString()).apply();
    }
    static String key(String text) { return text == null ? "" : text.trim().replaceAll("\\s+", " "); }
    static Alarm find(Context c, long note, String text) { for (Alarm a : all(c)) if (a.note == note && a.text.equals(key(text))) return a; return null; }

    /** Sets (or with {@code at} ≤ 0 removes) the alarm of a task. */
    static void set(Context c, long note, String text, long at, String repeat) {
        List<Alarm> list = all(c); Alarm mine = null;
        for (Alarm a : list) if (a.note == note && a.text.equals(key(text))) mine = a;
        if (mine != null) cancel(c, mine);
        if (at <= 0) { if (mine != null) list.remove(mine); save(c, list); return; }
        if (mine == null) { mine = new Alarm(); mine.id = c.getSharedPreferences(PREFS, 0).getLong("next", 1); c.getSharedPreferences(PREFS, 0).edit().putLong("next", mine.id + 1).apply(); list.add(mine); }
        mine.note = note; mine.text = key(text); mine.at = at; mine.repeat = repeat == null ? TaskTime.ONCE : repeat;
        save(c, list); schedule(c, mine);
    }
    static void rename(Context c, long note, String from, String to) {
        List<Alarm> list = all(c); for (Alarm a : list) if (a.note == note && a.text.equals(key(from))) a.text = key(to); save(c, list);
    }
    static void remove(Context c, long note, String text) { set(c, note, text, 0, null); }

    // ---- the alarm itself
    static int request(long id) { return 90000 + (int) (id % 9000); }
    static PendingIntent intent(Context c, String action, Alarm a) {
        Intent i = new Intent(c, SeekyAlarms.class).setAction(action).putExtra("id", a.id);
        return PendingIntent.getBroadcast(c, request(a.id) + (action.equals(SeekyAlarms.TASK_DONE) ? 9000 : 0), i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }
    /** Exact when Android allows it (Definições › Alarmes e lembretes), otherwise as close as Android lets. */
    static boolean exact(Context c) { AlarmManager am = c.getSystemService(AlarmManager.class); return am != null && (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()); }
    static void schedule(Context c, Alarm a) {
        long when = TaskTime.next(a.at, a.repeat, System.currentTimeMillis(), TimeZone.getDefault());
        PendingIntent pi = intent(c, SeekyAlarms.TASK, a); AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am == null) return; am.cancel(pi);
        if (when <= 0) return;
        try { if (exact(c)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pi); else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pi); }
        catch (SecurityException e) { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pi); }
    }
    static void cancel(Context c, Alarm a) { AlarmManager am = c.getSystemService(AlarmManager.class); if (am != null) am.cancel(intent(c, SeekyAlarms.TASK, a)); }
    static void scheduleAll(Context c) { for (Alarm a : all(c)) schedule(c, a); }

    static void channel(Context c) {
        NotificationManager m = c.getSystemService(NotificationManager.class);
        if (m != null) { NotificationChannel ch = new NotificationChannel(CHANNEL, AppLanguage.text(c, "Alarmes das tarefas"), NotificationManager.IMPORTANCE_HIGH); ch.enableVibration(true); m.createNotificationChannel(ch); }
    }
    /** The time came: a notification with the task and "Concluída"; a repeating alarm is set again. */
    static void fire(Context c, long id) {
        Alarm a = null; for (Alarm x : all(c)) if (x.id == id) a = x; if (a == null) return;
        if (!open(c, a)) { if (!TaskTime.repeats(a.repeat)) remove(c, a.note, a.text); else schedule(c, a); return; } // already done (or deleted) in the note
        String shown = NoteVault.locked(c, a.note) ? AppLanguage.text(c, NoteVault.TITLE) : a.text; // 5.108: a locked note does not tell its tasks
        try {
            channel(c);
            PendingIntent open = PendingIntent.getActivity(c, request(id), new Intent(c, NotepadActivity.class).putExtra("tasks", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            Notification n = new Notification.Builder(c, CHANNEL).setSmallIcon(R.drawable.ic_seeky_notification)
                .setContentTitle(AppLanguage.text(c, "Tarefa")).setContentText(shown).setStyle(new Notification.BigTextStyle().bigText(shown))
                .setCategory(Notification.CATEGORY_REMINDER).setAutoCancel(true).setContentIntent(open)
                .addAction(new Notification.Action.Builder(null, AppLanguage.text(c, "Concluída"), intent(c, SeekyAlarms.TASK_DONE, a)).build()).build();
            NotificationManager m = c.getSystemService(NotificationManager.class); if (m != null) m.notify(request(id), n);
        } catch (Exception e) { AppDiagnostics.record(c, "task-alarm", e); }
        if (TaskTime.repeats(a.repeat)) schedule(c, a);
    }
    /** Whether the task is still in its note and not ticked yet. */
    static boolean open(Context c, Alarm a) {
        NotepadStore.Note n = NotepadStore.load(c, a.note); if (n == null) return false;
        for (String line : n.body.split("\n", -1)) { String l = line.trim().replaceFirst("^\\[[cd]\\] ", ""); if (l.matches("^\\[ \\].*") && key(NotepadText.strip(l)).equals(a.text)) return true; }
        return false;
    }
    /** "Concluída" in the notification: the task is ticked in its note and a one-off alarm is removed. */
    static void done(Context c, long id) {
        Alarm a = null; for (Alarm x : all(c)) if (x.id == id) a = x; if (a == null) return;
        NotificationManager m = c.getSystemService(NotificationManager.class); if (m != null) m.cancel(request(id));
        NotepadStore.Note n = NotepadStore.load(c, a.note);
        if (n != null) {
            String[] lines = n.body.split("\n", -1);
            for (int i = 0; i < lines.length; i++) { String l = lines[i].trim().replaceFirst("^\\[[cd]\\] ", ""); if (l.matches("^\\[ \\].*") && key(NotepadText.strip(l)).equals(a.text)) { n.body = NotepadText.toggle(n.body, i); NotepadStore.save(c, n); break; } }
        }
        if (!TaskTime.repeats(a.repeat)) remove(c, a.note, a.text);
    }
}
