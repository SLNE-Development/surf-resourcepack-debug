package dev.slne.surf.packdebug;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipFile;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.*;

final class RecorderCheck {
    @TempDir Path directory;
    private long millis;

    private Recorder newRecorder() {
        return new Recorder(directory, () -> TimeUnit.MILLISECONDS.toNanos(millis));
    }

    @Test
    void fingerprintDoesNotExposePath() throws Exception {
        Path input = Files.writeString(directory.resolve("secret-path"), "abc");
        assertEquals("bytes=3 sha1=a9993e364706816aba3e25717850c26c9cd0d89d", Recorder.fingerprint(input));
    }

    @Test
    void lateCompletionDoesNotReplaceCurrentWatch() throws IOException {
        var recorder = newRecorder();
        recorder.frame();
        recorder.begin(1, "old");
        recorder.begin(2, "server");
        recorder.progress(2, () -> .625f);
        recorder.end(1, new IllegalArgumentException("private message"));

        millis = 4000;
        recorder.sample();
        recorder.flush(new ReportArchive(directory));

        String report = readZip();
        assertTrue(report.contains("#2 progress=62.5%"));
        assertTrue(report.contains("#2 THREAD SNAPSHOT 1"));
        assertTrue(report.contains("RENDER "));
        assertTrue(report.contains("IllegalArgumentException"));
        assertFalse(report.contains("private message"));
    }

    @Test
    void slowReloadTriggersSnapshotEvenWhenFramesContinue() throws IOException {
        var recorder = newRecorder();
        var archive = new ReportArchive(directory);
        recorder.begin(1, "server");
        millis = 6000;
        recorder.frame();
        recorder.sample();
        recorder.flush(archive);
        assertFalse(readZip().contains("THREAD SNAPSHOT"));

        millis = 8000;
        recorder.frame();
        recorder.sample();
        recorder.flush(archive);
        assertTrue(readZip().contains("THREAD SNAPSHOT 1"));
    }

    @Test
    void observationStopsAfterTenMinutesEvenWithoutFrames() {
        var recorder = newRecorder();
        recorder.begin(1, "server");
        millis = 599999;
        assertTrue(recorder.active());
        millis++;
        assertFalse(recorder.active());
    }

    @Test
    void finishedReloadKeepsShortObservationWindow() {
        var recorder = newRecorder();
        recorder.begin(1, "server");
        recorder.end(1, null);
        millis = 9999;
        recorder.frame();
        assertTrue(recorder.active());
        millis++;
        assertFalse(recorder.active());
    }

    private String readZip() throws IOException {
        try (var files = Files.list(directory)) {
            var path = files.filter(p -> p.toString().endsWith(".zip")).findFirst().orElseThrow();
            try (var zip = new ZipFile(path.toFile())) {
                return new String(zip.getInputStream(zip.getEntry("diagnostics.log")).readAllBytes(), UTF_8);
            }
        }
    }
}
