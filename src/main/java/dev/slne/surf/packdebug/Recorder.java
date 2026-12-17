package dev.slne.surf.packdebug;

import java.io.*;
import java.lang.management.*;
import java.nio.file.*;
import java.util.function.LongSupplier;
import static java.util.concurrent.TimeUnit.NANOSECONDS;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

final class Recorder implements Runnable {
    private static final int SAMPLE_INTERVAL_MS = 1000;
    private static final int STALLED_FRAME_MS = 4000;
    private static final int SLOW_RELOAD_MS = 8000;
    private static final int MAX_SNAPSHOTS = 14;
    private static final int POST_RELOAD_MS = 10_000;
    private static final int MAX_WATCH_MS = 600_000;
    private final Path directory;
    private final LongSupplier clock;
    private final long origin;
    private final ArrayBlockingQueue<String> events = new ArrayBlockingQueue<>(16384);
    private final AtomicLong dropped = new AtomicLong();
    private volatile long lastFrame;
    private volatile long renderId;
    private volatile Watch watch;
    private volatile boolean stopped;

    static String fingerprint(Path file) throws Exception {
        long size = Files.size(file);
        if (size > 64L * 1024 * 1024) return "bytes=" + size + " hash skipped";
        var digest = java.security.MessageDigest.getInstance("SHA-1");
        try (var in = new java.security.DigestInputStream(Files.newInputStream(file), digest)) {
            in.transferTo(OutputStream.nullOutputStream());
        }
        return "bytes=" + size + " sha1=" + java.util.HexFormat.of().formatHex(digest.digest());
    }

    private static final class Watch {
        final int id;
        final long since;
        volatile Supplier<Float> progress;
        volatile long finished = -1;
        long lastDump;
        long lastRenderSample;
        int renderSamples;
        int dumps;

        Watch(int id, long since) {
            this.id = id;
            this.since = since;
        }

        boolean active(long now, long frame) {
            if (now - since >= MAX_WATCH_MS) return false;
            return finished < 0 || now - finished < POST_RELOAD_MS ||
                    frame <= finished || now - frame >= STALLED_FRAME_MS;
        }

        boolean snapshotDue(long now, long gap) {
            if (dumps >= MAX_SNAPSHOTS) return false;
            if (gap < STALLED_FRAME_MS && (finished >= 0 || now - since < SLOW_RELOAD_MS)) return false;
            int interval = dumps < 4 ? 4000 : 30_000;
            return dumps == 0 || now - lastDump >= interval;
        }

        String progressLabel() {
            var supplier = progress;
            if (finished >= 0) return "ended";
            if (supplier == null) return "pending";
            try {
                return Math.round(supplier.get() * 1000) / 10.0 + "%";
            } catch (RuntimeException ignored) {
                return "unavailable";
            }
        }
    }

    Recorder(Path directory) {
        this(directory, System::nanoTime);
    }

    Recorder(Path directory, LongSupplier clock) {
        this.directory = directory;
        this.clock = clock;
        origin = clock.getAsLong();
    }

    private long elapsedMs() {
        return NANOSECONDS.toMillis(clock.getAsLong() - origin);
    }

    void frame() {
        renderId = Thread.currentThread().threadId();
        long now = elapsedMs();
        long previous = lastFrame;
        lastFrame = now;
        Watch w = watch;
        if (w != null && previous >= w.since && now - previous >= 100 && w.active(now, previous))
            event("#" + w.id + " frameGapMs=" + (now - previous));
    }

    void event(String message) {
        if (stopped) return;
        if (!events.offer("+" + elapsedMs() + "ms " + message + "\n"))
            dropped.incrementAndGet();
    }

    void begin(int id, String description) {
        watch = new Watch(id, elapsedMs());
        event("#" + id + " " + description);
    }

    void progress(int id, Supplier<Float> progress) {
        Watch w = watch;
        if (w != null && w.id == id) w.progress = progress;
    }

    static String result(Throwable error) {
        if (error == null) return "complete";
        var cause = error.getCause();
        return "failed " + (cause == null ? error : cause).getClass().getName();
    }

    void end(int id, Throwable error) {
        Watch w = watch;
        event("#" + id + " reload " + result(error));
        if (w != null && w.id == id) {
            w.finished = elapsedMs();
            w.progress = null;
        }
    }

    boolean active() {
        Watch w = watch;
        return !stopped && w != null && w.active(elapsedMs(), lastFrame);
    }

    private void sampleRender(long now) {
        Watch w = watch;
        long gap = now - lastFrame;
        if (w == null || renderId <= 0 || gap < 250 || w.renderSamples >= 20 ||
                now - w.lastRenderSample < 250 || !w.active(now, lastFrame)) return;
        w.lastRenderSample = now;
        w.renderSamples++;
        ThreadSnapshot.render(renderId, trace -> event("#" + w.id + " frameAgeMs=" + gap + " " + trace));
    }

    void sample() {
        Watch current = watch;
        long frame = lastFrame;
        long now = elapsedMs();
        if (current == null || !current.active(now, frame)) return;
        long gap = now - frame;
        event("#" + current.id + " progress=" + current.progressLabel() + " frameAgeMs=" + gap + memoryUsage());
        if (!current.snapshotDue(now, gap)) return;
        current.lastDump = now;
        current.dumps++;
        event("#" + current.id + " THREAD SNAPSHOT " + current.dumps);
        ThreadSnapshot.capture(renderId, this::event);
    }

    private static String memoryUsage() {
        var runtime = Runtime.getRuntime();
        long direct = ManagementFactory.getPlatformMXBeans(BufferPoolMXBean.class).stream()
                .filter(p -> p.getName().equals("direct")).mapToLong(BufferPoolMXBean::getMemoryUsed).sum();
        return " heapMiB=" + ((runtime.totalMemory() - runtime.freeMemory()) >> 20)
                + "/" + (runtime.maxMemory() >> 20) + " directMiB=" + (direct >> 20);
    }

    void flush(ReportArchive archive) throws IOException {
        long lost = dropped.getAndSet(0);
        if (lost > 0) event("dropped=" + lost);
        archive.flush(events, elapsedMs());
    }

    @Override public void run() {
        event("system " + System.getProperty("os.name") + " " + System.getProperty("os.version")
                + " " + System.getProperty("os.arch") + " java=" + Runtime.version()
                + " cores=" + Runtime.getRuntime().availableProcessors());
        try {
            var archive = new ReportArchive(directory);
            long nextSample = 0;
            while (!archive.full()) {
                long now = elapsedMs();
                sampleRender(now);
                PackDebug.sampleFontTasks();
                if (now >= nextSample) {
                    nextSample = now + SAMPLE_INTERVAL_MS;
                    sample();
                }
                flush(archive);
                Thread.sleep(100);
            }
        } catch (InterruptedException stopped) {
            Thread.currentThread().interrupt();
        } catch (IOException | RuntimeException failure) {
            System.err.println("[Surf Pack Debug] Recorder stopped: " + failure.getClass().getSimpleName());
        } finally {
            stopped = true;
            watch = null;
            events.clear();
        }
    }
}
