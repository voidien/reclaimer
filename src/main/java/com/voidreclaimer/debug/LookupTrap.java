package com.voidreclaimer.debug;

import com.voidreclaimer.VoidReclaimer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import javax.annotation.Nullable;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ChunkResult;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.EmptyLevelChunk;

/**
 * {@code debug lookups}: says who asks the server's chunk lookup for a Sable plot chunk and is answered with Sable's shared empty chunk
 * (i019). The lookup keeps its last four answers; a plot that gains or loses a chunk makes {@code LevelPlotMixin} empty that memory, but
 * a caller that looks at a plot chunk that is not there yet, or no longer, gets the empty chunk and reads air from it, which is how a
 * block entity's data once went to a chunk that was nowhere. Every such answer is recorded with the caller that asked, found by walking
 * the stack past the lookup's own frames ({@link #caller}); the trap is off until {@code debug lookups on}, so the check in
 * {@code ChunkLookupTrapMixin} costs one flag read.
 *
 * <p>A hit is {@link Kind#MISSING} when no plot holds that chunk (a look at a ship that is gone, or not made yet: often harmless, always
 * worth a name), or {@link Kind#STALE} when a plot does hold it now and the lookup answered from memory anyway, which means the memory
 * was not emptied when it should have been.
 */
public final class LookupTrap {
    /** What the answer was worth. */
    public enum Kind {
        /** No plot holds the chunk. */
        MISSING,
        /** A plot holds the chunk, and the lookup answered with the empty chunk from its memory. */
        STALE
    }

    /** One stack frame, as far as {@link #caller} needs it. */
    public record Frame(String type, String method, int line) {
        String text() {
            return type + "." + method + ":" + line;
        }
    }

    /** A caller that was answered with the empty chunk, how often, and the first chunk it asked for. */
    public record Hit(String caller, Kind kind, int chunkX, int chunkZ, int count) {}

    /** Callers kept at most: a loop that asks for a thousand chunks is one line, and the rest are counted, not listed. */
    static final int MOST_CALLERS = 64;
    /** How far down the stack to look for the caller. */
    private static final int DEPTH = 64;
    /** Lines of the list said in chat; the whole list goes to the log. */
    private static final int CHAT_LINES = 12;

    /** The lookup's own chain: frames that are never the caller, whoever asked. */
    private static final String[] CHAIN = {
            "com.voidreclaimer.debug.LookupTrap",
            "net.minecraft.server.level.ServerChunkCache",
            "net.minecraft.world.level.Level",
            "net.minecraft.world.level.BlockGetter",
            "net.minecraft.world.level.CollisionGetter",
            "net.minecraft.world.level.chunk.",
            "java.lang.",
            "jdk.internal."
    };

    private static volatile boolean armed;
    private static final Table TABLE = new Table(MOST_CALLERS);

    private LookupTrap() {}

    /** The callers and their counts, in the order they were first caught, with a cap. */
    static final class Table {
        private final int most;
        private final Map<String, Hit> hits = new LinkedHashMap<>();
        private int dropped;

        Table(int most) {
            this.most = most;
        }

        synchronized void add(String caller, Kind kind, int chunkX, int chunkZ) {
            String key = caller + "|" + kind;
            Hit seen = hits.get(key);
            if (seen != null) {
                hits.put(key, new Hit(caller, kind, seen.chunkX(), seen.chunkZ(), seen.count() + 1));
            } else if (hits.size() < most) {
                hits.put(key, new Hit(caller, kind, chunkX, chunkZ, 1));
            } else {
                dropped++;
            }
        }

        synchronized List<Hit> list() {
            return new ArrayList<>(hits.values());
        }

        synchronized int dropped() {
            return dropped;
        }

        synchronized void clear() {
            hits.clear();
            dropped = 0;
        }
    }

    /** Whether the trap is on. Read by the mixin on every lookup. */
    public static boolean armed() {
        return armed;
    }

    /** Switches the trap on or off; what it caught stays until {@link #clear}. */
    public static void arm(boolean on) {
        armed = on;
    }

    /** Forgets what was caught. */
    public static void clear() {
        TABLE.clear();
    }

    /** What was caught so far, each caller once with its count, first caught first. */
    public static List<Hit> hits() {
        return TABLE.list();
    }

    /** Callers that were not kept because the table was full. */
    public static int dropped() {
        return TABLE.dropped();
    }

    /** Called by the mixin when a lookup of chunk {@code (chunkX, chunkZ)} was answered with the empty chunk. */
    public static void caught(ServerLevel level, int chunkX, int chunkZ) {
        String caller = caller(frames());
        if (caller != null) {
            record(level, asked(caller, level.getServer().isSameThread()), chunkX, chunkZ);
        }
    }

    /**
     * Called by the mixin when a lookup of chunk {@code (chunkX, chunkZ)} through its future ({@code getChunkFuture}) returns, with that
     * future (L213). When the main thread asked, the answer is in already and is looked at now, as {@code getChunk}'s is. When another
     * thread asked, the main thread answers later: the caller is read now, from the asking thread's stack, and recorded if the answer that
     * comes is the empty chunk.
     */
    public static void caughtFuture(ServerLevel level, int chunkX, int chunkZ, CompletableFuture<ChunkResult<ChunkAccess>> answer) {
        if (answer.isDone()) {
            if (!answer.isCompletedExceptionally() && empty(answer.join())) {
                caught(level, chunkX, chunkZ);
            }
            return;
        }
        String asker = caller(frames());
        if (asker != null) {
            String named = asked(asker, level.getServer().isSameThread());
            answer.thenAccept(result -> {
                if (empty(result)) {
                    record(level, named, chunkX, chunkZ);
                }
            });
        }
    }

    /**
     * {@code caller} marked with the thread that asked, read on that thread (the owner's idea n1201d-lookups-thread): the server's main
     * thread, or another one (a CC computer's, a mod's worker, the client's), which then stands out from the tick's own lookups. The same
     * caller asking from both is two lines.
     */
    static String asked(String caller, boolean main) {
        return caller + (main ? " (main)" : " (other thread)");
    }

    private static boolean empty(@Nullable ChunkResult<ChunkAccess> answer) {
        return answer != null && answer.orElse(null) instanceof EmptyLevelChunk;
    }

    /** The stack of the thread that asked, newest frame first. */
    private static List<Frame> frames() {
        return StackWalker.getInstance().walk(stack -> stack.limit(DEPTH)
                .map(frame -> new Frame(frame.getClassName(), frame.getMethodName(), frame.getLineNumber())).toList());
    }

    private static void record(ServerLevel level, String caller, int chunkX, int chunkZ) {
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        TABLE.add(caller, kind(container != null && container.getChunk(new ChunkPos(chunkX, chunkZ)) != null), chunkX, chunkZ);
    }

    /** What an empty answer means: stale when a plot holds the chunk now, missing when none does. */
    static Kind kind(boolean aPlotHoldsTheChunk) {
        return aPlotHoldsTheChunk ? Kind.STALE : Kind.MISSING;
    }

    /**
     * Who asked, from the stack with the newest frame first: the first frame that is not the lookup's own chain ({@link #CHAIN}) and not
     * the game's (a mod, Sable or NeoForge calling in). A stack with only the game's frames under the chain names the first of those,
     * marked, since vanilla then asked on its own. Null for a lookup made again on the main thread for another thread's caller
     * (the lookup runs it as a task), which is recorded when it returns to that caller.
     */
    @Nullable
    static String caller(List<Frame> frames) {
        Frame vanilla = null;
        for (Frame frame : frames) {
            if (startsWithAny(frame.type(), CHAIN)) {
                continue;
            }
            if (frame.type().startsWith("java.util.concurrent.")) {
                return null;
            }
            if (frame.type().startsWith("net.minecraft.")) {
                if (vanilla == null) {
                    vanilla = frame;
                }
                continue;
            }
            return frame.text();
        }
        return vanilla == null ? null : vanilla.text() + " (the game alone)";
    }

    private static boolean startsWithAny(String type, String[] prefixes) {
        for (String prefix : prefixes) {
            if (type.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    /** The command: {@code action} is {@code on}, {@code off}, {@code clear}, or null to list. */
    public static int command(CommandSourceStack source, @Nullable String action) {
        if ("on".equals(action) || "off".equals(action)) {
            arm("on".equals(action));
        } else if ("clear".equals(action)) {
            clear();
        }
        List<Hit> hits = hits();
        List<String> lines = new ArrayList<>();
        lines.add("Lookup trap " + (armed ? "on" : "off") + ": " + hits.size() + " caller" + (hits.size() == 1 ? "" : "s")
                + " answered with the empty chunk" + (dropped() > 0 ? ", " + dropped() + " more not kept" : ""));
        for (Hit hit : hits) {
            lines.add(String.format(java.util.Locale.ROOT, "%s x%d %s (first at chunk %d %d)", hit.kind(), hit.count(), hit.caller(), hit.chunkX(), hit.chunkZ()));
        }
        lines.stream().limit(CHAT_LINES + 1L).forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        if (lines.size() > CHAT_LINES + 1) {
            source.sendSuccess(() -> Component.literal("... " + (lines.size() - CHAT_LINES - 1) + " more in the log"), false);
        }
        if (lines.size() > 1) {
            lines.forEach(VoidReclaimer.LOGGER::info);
        }
        return hits.size();
    }
}
