package dev.slne.surf.packdebug;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;
import java.util.Arrays;
import java.util.function.Consumer;

final class ThreadSnapshot {
    private static final int MAX_DEPTH = 40;

    private ThreadSnapshot() {}

    static void worker(long threadId, Consumer<String> output) {
        var bean = ManagementFactory.getThreadMXBean();
        var info = bean.getThreadInfo(threadId, MAX_DEPTH);
        if (info != null) output.accept(format(bean, info, false));
    }

    static void render(long renderId, Consumer<String> output) {
        var bean = ManagementFactory.getThreadMXBean();
        var info = bean.getThreadInfo(renderId, 16);
        if (info != null) output.accept(format(bean, info, true));
    }

    static void capture(long renderId, Consumer<String> output) {
        var bean = ManagementFactory.getThreadMXBean();
        for (var info : bean.getThreadInfo(bean.getAllThreadIds(), MAX_DEPTH)) {
            if (info == null) continue;
            boolean render = info.getThreadId() == renderId || info.getThreadName().equals("Render thread");
            if (render || relevant(info)) output.accept(format(bean, info, render));
        }
    }

    private static boolean relevant(ThreadInfo info) {
        return info.getThreadState() == Thread.State.BLOCKED ||
                Arrays.stream(info.getStackTrace()).map(StackTraceElement::getClassName)
                        .anyMatch(name -> name.startsWith("net.minecraft.") ||
                                name.startsWith("com.mojang.") || name.startsWith("org.lwjgl."));
    }

    private static String format(ThreadMXBean bean, ThreadInfo info, boolean render) {
        var trace = new StringBuilder(render ? "RENDER " : "thread ");
        trace.append(info.getThreadId()).append(" ").append(info.getThreadState())
                .append(" owner=").append(info.getLockOwnerId());
        if (bean.isThreadCpuTimeSupported()) {
            trace.append(" cpuNs=").append(bean.getThreadCpuTime(info.getThreadId()));
        }
        for (var frame : info.getStackTrace()) {
            trace.append("\n  ").append(frame.getClassName()).append(".").append(frame.getMethodName())
                    .append(frame.isNativeMethod() ? " [native]" : ":" + frame.getLineNumber());
        }
        return trace.toString();
    }
}
