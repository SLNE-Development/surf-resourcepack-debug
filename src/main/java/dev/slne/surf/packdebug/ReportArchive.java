package dev.slne.surf.packdebug;

import java.io.IOException;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Queue;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

final class ReportArchive {
    private static final long LOG_LIMIT = 8 * 1024 * 1024;
    private static final int BATCH_SIZE = 2048;
    private static final int ZIP_INTERVAL_MS = 2000;

    private final Path log;
    private final Path temp;
    private final Path zip;
    private boolean full;
    private boolean dirty;
    private long nextZip;

    ReportArchive(Path directory) throws IOException {
        Files.createDirectories(directory);
        String name = "surf-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS"));
        log = directory.resolve(name + ".log");
        temp = directory.resolve(name + ".tmp");
        zip = directory.resolve(name + ".zip");
    }

    boolean full() {
        return full;
    }

    void flush(Queue<String> events, long elapsedMs) throws IOException {
        if (!events.isEmpty()) append(events);
        if (!dirty) return;
        full = Files.size(log) >= LOG_LIMIT;
        if (!full && elapsedMs < nextZip) return;
        nextZip = elapsedMs + ZIP_INTERVAL_MS;
        try {
            snapshot();
            dirty = false;
        } catch (IOException ignored) {
            // Windows readers can temporarily prevent replacement. Retry on the next interval.
        }
    }

    private void append(Queue<String> events) throws IOException {
        try (var writer = Files.newBufferedWriter(log, StandardOpenOption.CREATE, StandardOpenOption.APPEND)) {
            for (int i = 0; i < BATCH_SIZE; i++) {
                String line = events.poll();
                if (line == null) break;
                writer.write(line);
            }
        }
        dirty = true;
    }

    private void snapshot() throws IOException {
        try (var out = new ZipOutputStream(Files.newOutputStream(temp))) {
            out.putNextEntry(new ZipEntry("diagnostics.log"));
            Files.copy(log, out);
        }
        try {
            Files.move(temp, zip, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException unsupported) {
            Files.move(temp, zip, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
