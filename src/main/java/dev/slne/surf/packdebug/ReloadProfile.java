package dev.slne.surf.packdebug;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

import static java.util.concurrent.TimeUnit.NANOSECONDS;

final class ReloadProfile {
    final int id;
    private final Consumer<String> output;
    private final LongSupplier clock;
    private final long origin;
    final FontTasks fonts;
    private final ConcurrentHashMap<String, Metric> metrics = new ConcurrentHashMap<>();
    // Completion can run inline inside the last apply task, before its timer closes.
    private final AtomicInteger running = new AtomicInteger(1);

    ReloadProfile(int id, Consumer<String> output, LongSupplier clock) {
        this.id = id;
        this.output = output;
        this.clock = clock;
        origin = clock.getAsLong();
        fonts = new FontTasks(id, () -> clock.getAsLong() - origin, output);
    }

    private static final class Metric {
        long count, total, longest, maxQueue, last;
        long first = Long.MAX_VALUE;

        synchronized void add(long queued, long start, long end) {
            count++;
            total += end - start;
            longest = Math.max(longest, end - start);
            maxQueue = Math.max(maxQueue, start - queued);
            first = Math.min(first, start);
            last = Math.max(last, end);
        }

        synchronized String summary() {
            return " calls=" + count + " totalUs=" + NANOSECONDS.toMicros(total)
                    + " maxUs=" + NANOSECONDS.toMicros(longest)
                    + " spanUs=" + NANOSECONDS.toMicros(last - first)
                    + " firstUs=" + NANOSECONDS.toMicros(first)
                    + " maxQueueUs=" + NANOSECONDS.toMicros(maxQueue);
        }
    }

    Executor executor(String name, Executor delegate) {
        boolean fontPreparation = name.equals("FontManager.prepare");
        return task -> {
            long queued = clock.getAsLong() - origin;
            delegate.execute(() -> {
                running.incrementAndGet();
                long start = clock.getAsLong() - origin;
                var fontTask = fontPreparation ? fonts.begin(queued, start) : null;
                try {
                    task.run();
                } finally {
                    long end = clock.getAsLong() - origin;
                    if (fontTask != null) fontTask.accept(end);
                    record(name, queued, start, end);
                    finish();
                }
            });
        };
    }

    PackDebug.Timer time(String name) {
        long start = clock.getAsLong() - origin;
        return () -> record(name, start, start, clock.getAsLong() - origin);
    }

    private void record(String name, long queued, long start, long end) {
        metrics.computeIfAbsent(name, ignored -> new Metric()).add(queued, start, end);
    }

    void finish() {
        if (running.decrementAndGet() == 0) {
            fonts.report();
            metrics.forEach((name, metric) -> output.accept("#" + id + " timing " + name + metric.summary()));
        }
    }
}
