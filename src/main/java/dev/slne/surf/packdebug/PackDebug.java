package dev.slne.surf.packdebug;

import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.server.packs.resources.ReloadInstance;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

public final class PackDebug implements ClientModInitializer {
    private static volatile Recorder recorder;
    private static final AtomicInteger sequence = new AtomicInteger();
    private static final ThreadLocal<Compilation> start = new ThreadLocal<>();
    private record Compilation(long started, Timer timer) {}
    private static final java.util.concurrent.atomic.AtomicReference<ReloadProfile> current =
            new java.util.concurrent.atomic.AtomicReference<>();

    public interface Timer extends AutoCloseable {
        @Override void close();
    }

    public static Timer time(String name) {
        var profile = current.get();
        return profile == null ? () -> {} : profile.time(name);
    }

    static void sampleFontTasks() {
        var profile = current.get();
        if (profile != null) profile.fonts.sample();
    }

    public static Timer fontPhase(String name, String detail) {
        var profile = current.get();
        if (profile == null) return () -> {};
        var phase = profile.fonts.phase(name, detail);
        var timer = profile.time(name);
        return () -> {
            phase.close();
            timer.close();
        };
    }

    public static java.util.concurrent.Executor timedExecutor(String name, java.util.concurrent.Executor delegate) {
        var profile = current.get();
        return profile == null ? delegate : profile.executor(name, delegate);
    }

    @Override public void onInitializeClient() {
        var loader = FabricLoader.getInstance();
        var report = new Recorder(loader.getGameDir().resolve("logs/surf-pack-debug"));
        loader.getAllMods().stream().map(ModContainer::getMetadata)
                .map(m -> m.getId() + " " + m.getVersion().getFriendlyString())
                .sorted().forEach(m -> report.event("mod " + m));
        recorder = report;
        Thread.ofPlatform().daemon().name("Surf pack watchdog").start(report);
    }

    public static void frame() {
        var r = recorder;
        if (r != null) r.frame();
    }

    private static final java.util.concurrent.Semaphore hashes = new java.util.concurrent.Semaphore(2);

    public static void fingerprint(java.nio.file.Path file) {
        var r = recorder;
        if (r == null || !hashes.tryAcquire()) return;
        int id = sequence.get();
        Thread.ofVirtual().start(() -> {
            try {
                r.event("#" + id + " selected " + Recorder.fingerprint(file));
            } catch (Exception ignored) {
                r.event("#" + id + " pack fingerprint unavailable");
            } finally {
                hashes.release();
            }
        });
    }

    public static void mark(String message) {
        var r = recorder;
        if (r != null) r.event("#" + sequence.get() + " " + message);
    }

    public static void request(String hash) {
        var r = recorder;
        if (r != null) r.begin(sequence.incrementAndGet(), "pack requested sha1="
                + (hash != null && hash.matches("[a-fA-F0-9]{40}") ? hash : "unknown"));
    }

    public static void begin(int count, long serverCount) {
        var r = recorder;
        if (r == null) return;
        int id = sequence.incrementAndGet();
        current.set(new ReloadProfile(id, r::event, System::nanoTime));
        r.begin(id, "reload packs=" + count + " server=" + serverCount);
        try {
            var device = RenderSystem.tryGetDevice();
            if (device != null) {
                var info = device.getDeviceInfo();
                r.event("gpu " + info.backendName() + " " + info.vendorName() + " " + info.name() + " " + info.driverInfo());
            }
        } catch (RuntimeException | LinkageError ignored) {
            r.event("gpu unavailable");
        }
    }

    public static void track(ReloadInstance instance) {
        var r = recorder;
        if (r == null) return;
        var profile = current.get();
        if (profile == null) return;
        int id = profile.id;
        r.progress(id, instance::getActualProgress);
        instance.done().whenComplete((result, error) -> {
            current.compareAndSet(profile, null);
            r.end(id, error);
            profile.finish();
        });
    }

    public static void stage(String name, CompletableFuture<?> future) {
        var r = recorder;
        if (r == null) return;
        int id = sequence.get();
        long t = System.nanoTime();
        r.event("#" + id + " scheduled " + name);
        future.whenComplete((v, error) -> r.event("#" + id + " " + name + " " + Recorder.result(error)
                + " " + (System.nanoTime() - t) / 1_000_000 + "ms"));
    }

    public static void compiling(String action, String label) {
        var r = recorder;
        if (r == null || !r.active()) return;
        String metric = action.startsWith("GL compile") ? "GL.compile" : action.replace(' ', '.');
        start.set(new Compilation(System.nanoTime(), time(metric)));
        r.event("thread=" + Thread.currentThread().threadId() + " " + action + " "
                + (label != null && label.matches("[a-zA-Z0-9_./:-]{1,140}") ? label : "(custom)"));
    }

    public static void compiled() {
        var compilation = start.get();
        if (compilation == null) return;
        compilation.timer.close();
        start.remove();
        recorder.event("thread=" + Thread.currentThread().threadId() + " returned " + (System.nanoTime() - compilation.started) / 1000 + "us");
    }
}
