package mz.bam.seeky.android;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

/**
 * 5.85 · The Flash bubble disappeared after some minutes: phones that save battery stop the Seeky in the background
 * and the bubble only came back when the Seeky was opened. Every 15 minutes (and after a restart of the phone) this
 * job starts the Flash service again when the bubble is wanted and the service is not running.
 */
public final class FlashWatch extends JobService {
    static final int ID = 7341;
    static void schedule(Context c) {
        try {
            JobScheduler js = c.getSystemService(JobScheduler.class); if (js == null) return;
            for (JobInfo j : js.getAllPendingJobs()) if (j.getId() == ID) return;
            js.schedule(new JobInfo.Builder(ID, new ComponentName(c, FlashWatch.class)).setPeriodic(15 * 60_000L).setPersisted(true).build());
        } catch (Exception e) { AppDiagnostics.record(c, "flash-watch", e); }
    }
    static void cancel(Context c) { try { JobScheduler js = c.getSystemService(JobScheduler.class); if (js != null) js.cancel(ID); } catch (Exception ignored) {} }
    /** Whether the service should be running (the bubble or the file detection is on, with its permission). */
    static boolean wanted(Context c) {
        SharedPreferences p = c.getSharedPreferences("seeky", 0);
        return p.getBoolean("float_enabled", false) && android.provider.Settings.canDrawOverlays(c) || p.getBoolean("monitor_enabled", false) && StorageAccess.all(c);
    }
    static void revive(Context c) {
        if (QuickSearchService.running || !wanted(c)) return;
        try { c.startForegroundService(new Intent(c, QuickSearchService.class).setAction(QuickSearchService.MONITOR)); }
        catch (Exception e) { c.getSharedPreferences("seeky", 0).edit().putString("service_warning", "Abra o Seeky para retomar: " + e.getClass().getSimpleName()).apply(); }
    }
    @Override public boolean onStartJob(JobParameters params) { if (!wanted(this)) { cancel(this); return false; } revive(this); return false; }
    @Override public boolean onStopJob(JobParameters params) { return true; }
}
