package dev.slne.surf.packdebug;

import java.util.Comparator;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.LongConsumer;
import java.util.function.LongSupplier;

import static java.util.concurrent.TimeUnit.NANOSECONDS;

final class FontTasks {
    private static final int MAX_SAMPLES = 32;
    private static final int MIN_AGE_MS = 100;
    private final ConcurrentHashMap<Long, Task> active = new ConcurrentHashMap<>();
    private final AtomicInteger sequence = new AtomicInteger();
    private final AtomicReference<Completed> longest = new AtomicReference<>();
    private final LongSupplier clock;
    private final Consumer<String> output;
    private final String prefix;
    private int samples;

    private record Phase(String name, String detail) {
        @Override public String toString() {
            return name + (detail.isEmpty() ? "" : " " + detail);
        }
    }

    private static final class Task {
        final int number;
        final long thread = Thread.currentThread().threadId();
        final long queued;
        final long start;
        volatile Phase phase = new Phase("executor", "");
        Phase longestPhase = phase;
        long longestNanos;

        Task(int number, long queued, long start) {
            this.number = number;
            this.queued = queued;
            this.start = start;
        }
    }

    private record Completed(Task task, long duration) {}

    FontTasks(int id, LongSupplier clock, Consumer<String> output) {
        this.clock = clock;
        this.output = output;
        prefix = "#" + id + " fontTask ";
    }

    LongConsumer begin(long queued, long start) {
        var task = new Task(sequence.incrementAndGet(), queued, start);
        var previous = active.put(task.thread, task);
        return end -> {
            long duration = end - start;
            if (previous == null) active.remove(task.thread);
            else active.put(task.thread, previous);
            var best = longest.get();
            while (best == null || best.duration < duration) {
                if (longest.compareAndSet(best, new Completed(task, duration))) break;
                best = longest.get();
            }
        };
    }

    PackDebug.Timer phase(String name, String detail) {
        var task = active.get(Thread.currentThread().threadId());
        if (task == null) return () -> {};
        var previous = task.phase;
        var phase = new Phase(name, detail);
        task.phase = phase;
        long start = clock.getAsLong();
        return () -> {
            long duration = clock.getAsLong() - start;
            if (duration > task.longestNanos) {
                task.longestNanos = duration;
                task.longestPhase = phase;
            }
            task.phase = previous;
        };
    }

    // Only the watchdog reads stacks. A pooled worker can switch tasks during getThreadInfo.
    void sample() {
        if (samples >= MAX_SAMPLES || active.isEmpty()) return;
        long now = clock.getAsLong();
        active.values().stream()
                .filter(t -> NANOSECONDS.toMillis(now - t.start) >= MIN_AGE_MS)
                .sorted(Comparator.comparingLong(t -> t.start))
                .limit(Math.min(2, MAX_SAMPLES - samples))
                .forEach(task -> {
                    var phase = task.phase;
                    ThreadSnapshot.worker(task.thread, trace -> {
                        if (active.get(task.thread) != task || task.phase != phase) return;
                        samples++;
                        output.accept(prefix + "sample task=" + task.number
                                + " ageMs=" + NANOSECONDS.toMillis(now - task.start)
                                + " phase=" + phase + " " + trace);
                    });
                });
    }

    void report() {
        var best = longest.get();
        if (best == null) return;
        var task = best.task;
        output.accept(prefix + "longest task=" + task.number + " thread=" + task.thread
                + " startUs=" + NANOSECONDS.toMicros(task.start)
                + " queueUs=" + NANOSECONDS.toMicros(task.start - task.queued)
                + " durationUs=" + NANOSECONDS.toMicros(best.duration)
                + " longestPhase=" + task.longestPhase
                + " phaseUs=" + NANOSECONDS.toMicros(task.longestNanos));
    }
}
