package service;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/** Runs attendance closing/reconciliation while TymPay is open. */
public final class AttendanceAutomationScheduler {
    private static ScheduledExecutorService executor;
    private AttendanceAutomationScheduler() { }

    public static synchronized void start() {
        if (executor != null && !executor.isShutdown()) return;
        executor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "TymPay-Attendance-Maintenance");
            t.setDaemon(true);
            return t;
        });
        AttendanceService service = new AttendanceService();
        // Run recent-day catch-up off the Swing startup thread. The single-thread
        // executor prevents the catch-up and minute maintenance from overlapping.
        executor.schedule(() -> {
            service.reconcileAbsences();
            service.runScheduledMaintenance();
        }, 0, TimeUnit.SECONDS);
        executor.scheduleAtFixedRate(service::runScheduledMaintenance,
                1, 1, TimeUnit.MINUTES);
    }

    public static synchronized void stop() {
        if (executor != null) executor.shutdownNow();
        executor = null;
    }
}
