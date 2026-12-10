package mz.bam.seeky.android;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;

/**
 * 5.78 · Keeps the screen on while a video plays: Windows turned the screen off (or slept) in the middle of a film,
 * because a JavaFX window does not tell it that something is being watched. seeky-captura.exe --awake asks Windows
 * (SetThreadExecutionState) until the Seeky says "stop": on pause, at the end, when the video closes, or when the
 * Seeky closes (its standard input ends). Never waits on the screen's thread.
 */
final class DeskAwake {
    private DeskAwake() {}
    static final ExecutorService lane = Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "seeky-awake"); t.setDaemon(true); return t; });
    static Process helper; static Writer in;
    /** What was asked last (the self-test reads it; on other systems nothing more happens). */
    static volatile boolean wanted;
    static void hold(boolean on) {
        if (on == wanted) return; wanted = on;
        try { lane.execute(() -> apply(on)); } catch (RejectedExecutionException ignored) {}
    }
    static synchronized void apply(boolean on) {
        if (!DeskSecret.windows()) return;
        try {
            if (on) {
                if (helper != null && helper.isAlive()) return;
                helper = new ProcessBuilder(DeskEdgeRecord.helper().getAbsolutePath(), "--awake").redirectErrorStream(true).start();
                in = new OutputStreamWriter(helper.getOutputStream(), StandardCharsets.UTF_8);
            } else if (helper != null) {
                try { in.write("stop\n"); in.flush(); in.close(); } catch (IOException ignored) {}
                if (!helper.waitFor(2, TimeUnit.SECONDS)) helper.destroy(); helper = null; in = null;
            }
        } catch (Exception e) { helper = null; in = null; }
    }
}
