package com.voidreclaimer.debug;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.annotation.Nullable;

/**
 * What {@link SlowTicks}' samples of the server thread say (pure): the frames they were in most often, as shares of the samples, either
 * the topmost frame of each (where the thread was) or the topmost frame of the code a stall is most likely ours to fix in: ours, Sable's,
 * Create's and its addons', then Minecraft's ({@link #OWNERS}).
 */
public final class SlowTickStacks {
    private SlowTickStacks() {}

    /** The packages a sample's owning frame is looked for in, in this order: the topmost frame of the first package found wins. */
    public static final List<String> OWNERS = List.of("com.voidreclaimer.", "dev.ryanhcode.", "dev.simulated", "com.simibubi.", "net.minecraft.");

    /** {@code Class.method} of a frame, the class without its package. */
    public static String name(StackTraceElement frame) {
        String cls = frame.getClassName();
        return cls.substring(cls.lastIndexOf('.') + 1) + "." + frame.getMethodName();
    }

    /**
     * The frame of {@code stack} whose code a stall is most likely its owner's to fix: the topmost of ours, else of Sable's, Create's and
     * its addons', then Minecraft's ({@link #OWNERS}, in order), or null. Minecraft's frames lie on top of nearly every stack, so the
     * topmost of any would be Minecraft's even under our own call (a scene's block clearing, 2026-12-11).
     */
    @Nullable
    public static StackTraceElement owner(StackTraceElement[] stack) {
        for (String owner : OWNERS) {
            for (StackTraceElement frame : stack) {
                if (frame.getClassName().startsWith(owner)) {
                    return frame;
                }
            }
        }
        return null;
    }

    /**
     * The {@code most} frames the samples were in most often, the most first, each "NN% Class.method": by each sample's topmost frame, or
     * with {@code owning} its {@link #owner} (a sample with none counts as "(none)").
     */
    public static List<String> top(List<StackTraceElement[]> samples, boolean owning, int most) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (StackTraceElement[] stack : samples) {
            StackTraceElement frame = owning ? owner(stack) : stack.length == 0 ? null : stack[0];
            counts.merge(frame == null ? "(none)" : name(frame), 1, Integer::sum);
        }
        List<Map.Entry<String, Integer>> sorted = new ArrayList<>(counts.entrySet());
        sorted.sort((a, b) -> b.getValue() - a.getValue());
        List<String> lines = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : sorted.subList(0, Math.min(most, sorted.size()))) {
            lines.add(String.format(Locale.ROOT, "%d%% %s", Math.round(100.0 * entry.getValue() / samples.size()), entry.getKey()));
        }
        return lines;
    }
}
