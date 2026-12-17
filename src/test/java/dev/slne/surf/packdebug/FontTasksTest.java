package dev.slne.surf.packdebug;

import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

final class FontTasksTest {
    private long millis;
    private final ArrayList<String> reports = new ArrayList<>();
    private final ReloadProfile profile = new ReloadProfile(33, reports::add,
            () -> TimeUnit.MILLISECONDS.toNanos(millis));

    @Test
    void matchesSampleToLongestTaskAndExcludesQueueDelay() {
        var queue = new ArrayDeque<Runnable>();
        var executor = profile.executor("FontManager.prepare", queue::add);
        executor.execute(() -> {
            try (var phase = profile.fonts.phase("font.parse", "font=test:digits")) {
                millis = 499;
                profile.fonts.sample();
                assertTrue(reports.isEmpty());
                millis = 500;
                profile.fonts.sample();
                millis = 750;
            }
            millis = 800;
        });
        millis = 400;
        queue.remove().run();
        executor.execute(() -> millis += 5);
        queue.remove().run();
        profile.finish();
        assertTrue(reports.getFirst().startsWith("#33 fontTask sample task=1 ageMs=100 phase=font.parse font=test:digits thread "));
        assertTrue(reports.stream().anyMatch(s -> s.startsWith("#33 fontTask longest task=1 ")
                && s.endsWith("startUs=400000 queueUs=400000 durationUs=400000 longestPhase=font.parse font=test:digits phaseUs=350000")));
        assertTrue(reports.stream().anyMatch(s -> s.contains("FontManager.prepare calls=2 totalUs=405000 maxUs=400000")));
    }

    @Test
    void restoresParentAfterNestedFailureAndStopsSamplingCompletedTasks() {
        var executor = profile.executor("FontManager.prepare", Runnable::run);
        executor.execute(() -> {
            try (var phase = profile.fonts.phase("font.finalize", "providers=12")) {
                assertThrows(IllegalStateException.class, () -> executor.execute(() -> {
                    millis = 120;
                    throw new IllegalStateException();
                }));
                profile.fonts.sample();
                millis = 300;
            }
        });
        millis = 500;
        profile.fonts.sample();
        assertEquals(1, reports.size());
        assertTrue(reports.getFirst().contains("task=1 ageMs=120 phase=font.finalize providers=12"));
    }

    @Test
    void limitsStacksPerReloadAndIgnoresUnrelatedExecutors() {
        profile.executor("ModelManager.prepare", Runnable::run).execute(() -> {
            millis = 500;
            profile.fonts.sample();
        });
        assertTrue(reports.isEmpty());
        profile.executor("FontManager.prepare", Runnable::run).execute(() -> {
            for (int i = 0; i < 50; i++) {
                millis += 100;
                profile.fonts.sample();
            }
        });
        assertEquals(32, reports.size());
    }
}
