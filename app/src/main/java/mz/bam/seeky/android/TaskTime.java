package mz.bam.seeky.android;

import java.text.SimpleDateFormat;
import java.util.*;

/**
 * 5.63 · Alarmes das tarefas: when a task's reminder rings again (once, every day, Monday to Friday, every week) and
 * how it is written under the task ("quinta, 26/11/2026 12:56 · Segunda a sexta"). No Android here, so it is tested
 * on its own.
 */
final class TaskTime {
    private TaskTime() {}
    static final String ONCE = "once", DAILY = "daily", WEEKDAYS = "weekdays", WEEKLY = "weekly";
    static final String[] REPEATS = {ONCE, DAILY, WEEKDAYS, WEEKLY};
    static final String[] REPEAT_NAMES = {"Uma vez", "Todos os dias", "Segunda a sexta", "Todas as semanas"};

    static String name(String repeat) { for (int i = 0; i < REPEATS.length; i++) if (REPEATS[i].equals(repeat)) return REPEAT_NAMES[i]; return REPEAT_NAMES[0]; }
    static boolean repeats(String repeat) { return repeat != null && !repeat.equals(ONCE) && Arrays.asList(REPEATS).contains(repeat); }

    /**
     * The first time the alarm rings after {@code now}: {@code at} itself when it is still ahead; otherwise, for a
     * repeating alarm, the next day (or weekday, or week) at the same hour; -1 for a one-off alarm already past.
     */
    static long next(long at, String repeat, long now, TimeZone zone) {
        if (at <= 0) return -1;
        Calendar c = Calendar.getInstance(zone); c.setTimeInMillis(at);
        if (WEEKDAYS.equals(repeat)) while (weekend(c)) c.add(Calendar.DAY_OF_YEAR, 1);
        if (c.getTimeInMillis() > now) return c.getTimeInMillis();
        if (!repeats(repeat)) return -1;
        int step = WEEKLY.equals(repeat) ? 7 : 1;
        // jump close to now first (an alarm set months ago), then step day by day
        long days = (now - c.getTimeInMillis()) / 86_400_000L; if (days > step) c.add(Calendar.DAY_OF_YEAR, (int) (days / step * step) - step);
        for (int guard = 0; guard < 800 && (c.getTimeInMillis() <= now || WEEKDAYS.equals(repeat) && weekend(c)); guard++) c.add(Calendar.DAY_OF_YEAR, step);
        return c.getTimeInMillis();
    }
    static boolean weekend(Calendar c) { int d = c.get(Calendar.DAY_OF_WEEK); return d == Calendar.SATURDAY || d == Calendar.SUNDAY; }

    /** "quinta, 26/11/2026 12:56 · Segunda a sexta" (Portuguese weekday, day/month/year, 24 h). */
    static String label(long at, String repeat, TimeZone zone, Locale locale) {
        if (at <= 0) return "";
        SimpleDateFormat f = new SimpleDateFormat("EEEE, dd/MM/yyyy HH:mm", locale); f.setTimeZone(zone);
        String s = f.format(new Date(at)).replace("-feira", "");
        return s + " · " + name(repeat);
    }
}
