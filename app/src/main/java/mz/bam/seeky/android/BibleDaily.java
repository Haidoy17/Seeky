package mz.bam.seeky.android;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import java.util.*;

/**
 * 5.65 · Notificações da Bíblia: o versículo do dia (à hora escolhida), o lembrete do plano de leitura (com os
 * capítulos de hoje) e a passagem do domingo de manhã. The text is the one of the chosen Bible; touching the
 * notification opens Ler a Bíblia at that verse.
 */
final class BibleDaily {
    private BibleDaily() {}
    static final String VERSE = "mz.bam.seeky.alarm.VERSE_DAY", PLAN = "mz.bam.seeky.alarm.PLAN", SUNDAY = "mz.bam.seeky.alarm.SUNDAY";
    /** Well-known verses, one a day (the year is walked in this order). */
    static final String[] VERSES = {"João 3:16", "Salmos 23:1", "Filipenses 4:13", "Provérbios 3:5", "Isaías 41:10", "Romanos 8:28", "Jeremias 29:11", "Mateus 11:28", "Josué 1:9", "Salmos 46:1",
        "2 Coríntios 5:17", "Gálatas 2:20", "Efésios 2:8", "Hebreus 11:1", "1 Coríntios 13:4", "Salmos 119:105", "Mateus 6:33", "Romanos 12:2", "Isaías 40:31", "Salmos 37:4",
        "Provérbios 18:10", "João 14:6", "Romanos 5:8", "1 Pedro 5:7", "Tiago 1:5", "Salmos 121:1", "Lamentações 3:22", "Mateus 5:16", "João 16:33", "Salmos 91:1",
        "Colossenses 3:23", "1 João 4:19", "Miqueias 6:8", "Sofonias 3:17", "Salmos 27:1", "Romanos 15:13", "2 Timóteo 1:7", "Hebreus 13:8", "Salmos 34:8", "Provérbios 16:3",
        "Isaías 26:3", "João 15:5", "Mateus 28:20", "Salmos 139:14", "Efésios 3:20", "1 Tessalonicenses 5:16", "Salmos 103:2", "Deuteronómio 31:6", "Romanos 10:9", "Salmos 16:8",
        "Marcos 11:22", "1 Coríntios 10:13", "Gálatas 5:22", "Filipenses 4:6", "Salmos 55:22", "João 8:32", "Hebreus 12:2", "Salmos 118:24", "Provérbios 4:23", "Isaías 43:2"};
    /** Short passages for Sunday morning. */
    static final String[] SUNDAYS = {"Salmos 23", "Mateus 5:1-12", "1 Coríntios 13", "Salmos 1", "João 15:1-11", "Romanos 8:31-39", "Isaías 53", "Salmos 91", "Efésios 6:10-18", "Lucas 15:11-32",
        "Filipenses 4:4-9", "Salmos 103", "Hebreus 11:1-16", "João 10:1-18", "Salmos 139", "Mateus 6:5-15", "Colossenses 3:1-17", "Salmos 121", "Romanos 12", "1 João 4:7-21"};

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences(BibleReaderActivity.PREFS, 0); }
    static boolean on(Context c, String key) { return prefs(c).getBoolean(key, key.equals("notify_verse")); }
    static int hour(Context c) { return prefs(c).getInt("verse_hour", 8); }

    /** The reference of a day (the same all day, another tomorrow). */
    static String verseOf(Calendar day) { return VERSES[(day.get(Calendar.YEAR) * 366 + day.get(Calendar.DAY_OF_YEAR)) % VERSES.length]; }
    static String sundayOf(Calendar day) { return SUNDAYS[(day.get(Calendar.YEAR) * 53 + day.get(Calendar.WEEK_OF_YEAR)) % SUNDAYS.length]; }
    /** The next time at {@code hour}:00 (on {@code weekday}, or any day when 0) after now. */
    static long next(long now, int hour, int weekday) {
        Calendar c = Calendar.getInstance(); c.setTimeInMillis(now); c.set(Calendar.HOUR_OF_DAY, hour); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
        for (int i = 0; i < 9 && (c.getTimeInMillis() <= now + 30000 || weekday > 0 && c.get(Calendar.DAY_OF_WEEK) != weekday); i++) c.add(Calendar.DAY_OF_YEAR, 1);
        return c.getTimeInMillis();
    }
    static void schedule(Context c) {
        long now = System.currentTimeMillis();
        android.app.PendingIntent v = Notify.alarm(c, VERSE, 610, 0), p = Notify.alarm(c, PLAN, 611, 0), s = Notify.alarm(c, SUNDAY, 612, 0);
        if (on(c, "notify_verse")) Notify.at(c, next(now, hour(c), 0), v); else Notify.cancel(c, v);
        if (on(c, "notify_plan")) Notify.at(c, next(now, prefs(c).getInt("plan_hour", 20), 0), p); else Notify.cancel(c, p);
        if (on(c, "notify_sunday")) Notify.at(c, next(now, 8, Calendar.SUNDAY), s); else Notify.cancel(c, s);
    }

    /** Text of a reference in the chosen Bible ("" when the Bible does not have it). */
    static String text(Context c, BibleReferences.Reference r) {
        long source = BibleFind.source(c); if (source <= 0 || r == null) return "";
        StringBuilder b = new StringBuilder();
        try (PlusStore db = new PlusStore(c)) {
            for (StudyStore.Row row : BibleLinks.Passage.verses(db, source, r.book, r.ranges)) { if (b.length() > 0) b.append(' '); b.append(row.s("value").replaceAll("<[^>]+>", "").trim()); if (b.length() > 900) break; }
        } catch (Exception e) { return ""; }
        return b.toString();
    }
    static Intent open(Context c, BibleReferences.Reference r) {
        Intent i = new Intent(c, BibleReaderActivity.class);
        if (r != null) { int chapter = r.ranges.isEmpty() ? r.chapter : r.ranges.get(0)[0]; i.putExtra("book", r.book).putExtra("chapter", chapter).putExtra("verse", r.explicit && !r.ranges.isEmpty() ? r.ranges.get(0)[1] : 0); }
        return i;
    }
    static void fire(Context c, String action) {
        try {
            Calendar today = Calendar.getInstance();
            if (VERSE.equals(action) && on(c, "notify_verse")) {
                BibleReferences.Reference r = BibleReferences.lookup(verseOf(today)); String t = text(c, r);
                Notify.show(c, 610, AppLanguage.text(c, "Versículo do dia") + " · " + (r == null ? "" : r.title), t.isEmpty() ? (r == null ? "" : r.title) : t, open(c, r));
            } else if (PLAN.equals(action) && on(c, "notify_plan")) {
                BibleStudyActivity.Day d = BibleStudyActivity.day(c, System.currentTimeMillis());
                if (d.today.size() < d.daily) {
                    StringBuilder names = new StringBuilder(); for (String[] n : d.next) { if (names.length() > 0) names.append(", "); names.append(n[0]).append(' ').append(n[1]); }
                    BibleReferences.Reference r = d.next.isEmpty() ? null : BibleReferences.lookup(d.next.get(0)[0] + " " + d.next.get(0)[1]);
                    Notify.show(c, 611, "Plano de leitura", AppLanguage.text(c, "Leitura de hoje") + ": " + names, open(c, r));
                }
            } else if (SUNDAY.equals(action) && on(c, "notify_sunday")) {
                BibleReferences.Reference r = BibleReferences.lookup(sundayOf(today)); String t = text(c, r);
                Notify.show(c, 612, AppLanguage.text(c, "Passagem do domingo") + " · " + (r == null ? "" : r.title), t.isEmpty() ? (r == null ? "" : r.title) : t, open(c, r));
            }
        } catch (Exception e) { AppDiagnostics.record(c, "bible-daily", e); }
        schedule(c);
    }
}
