package com.voidreclaimer.debug;

import com.voidreclaimer.VoidReclaimer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Counts the data-attachment syncs the server sends over a window of seconds, for {@code /void_reclaimer debug syncs} (2026-12-01, the
 * owner's ideas n1201d-debug-syncs and n1201d-debug-syncs-bytes): for each attachment, how many times it was encoded to be sent (a sync:
 * one {@code setData} or {@code removeData} that reached a player), how many packets carried it to players (a shell's body goes to every
 * player tracking it, so one sync can be several sends), and the bytes those sends carried, the most bytes first. Read only: it changes no
 * save, sends nothing and changes no rule.
 *
 * <p>The counting is a mixin in NeoForge's {@code AttachmentSync.syncUpdate} ({@code mixin/AttachmentSyncCountMixin}), which hands over
 * the bytes NeoForge has already encoded: nothing is encoded again. With no window open, each hook reads one field and returns. Only what
 * {@code syncUpdate} sends is counted by attachment, every holder alike (entities, block entities, chunks, levels) and every mod's
 * attachments. A player's first sync of a holder (joining, a respawn, starting to track an entity, a chunk coming into view) goes by
 * another path with all its attachments in one packet, so it is counted apart as one line of first syncs (idea n1201g-syncs-initial), from
 * the same mixin's hook on {@code syncInitialAttachments}. A byte is one of the attachment's own encoding (with the one byte that says it is there), not
 * the packet's few bytes of header. Only the server's own thread is counted.
 *
 * <p>Each send is also put down to the holder it came from (idea n1201g-syncs-holder), so the report names the holders that sent the
 * busiest attachment the most: one busy shell tells apart from many quiet ones.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class SyncCount {
    /** Seconds a window runs when none are given. */
    public static final int DEFAULT_SECONDS = 5;
    /** The longest window: a minute. */
    public static final int MAX_SECONDS = 60;
    /** Server ticks in a second, to turn a window's ticks into seconds. */
    static final int TICKS_A_SECOND = 20;
    /** Nanoseconds in a second. */
    private static final double NANOS_A_SECOND = 1_000_000_000.0;

    /** One attachment's line: its id, its syncs, the packets that carried it to players and the bytes they carried. */
    public record Row(String name, long syncs, long sends, long bytes) {}

    /** One holder's part of an attachment's sends: what it is (an entity, a block entity, a chunk, a level) and its sends and bytes. */
    public record Holder(String name, long sends, long bytes) {}

    /** One attachment's holders: how many sent it, and the {@link #MOST_HOLDERS} that sent the most bytes, the most first. */
    public record Holders(String attachment, int count, List<Holder> top) {}

    /** The holders a report names for its busiest attachment. */
    public static final int MOST_HOLDERS = 5;

    /** The sums of one window, by any key, as pure numbers so the report can be unit tested. */
    public static final class Tally<K> {
        /** For each key: {syncs, sends, bytes}. Identity, as attachment types are single objects. */
        private final Map<K, long[]> sums = new IdentityHashMap<>();
        /** For each key, for each holder that sent it: {sends, bytes}. Identity, as holders are the game's own objects. */
        private final Map<K, Map<Object, long[]>> byHolder = new IdentityHashMap<>();

        /** One sync of {@code key}, encoded to be sent. */
        public void synced(K key) {
            sums.computeIfAbsent(key, k -> new long[3])[0]++;
        }

        /** One packet of {@code key}'s sync, {@code bytes} long, sent to a player. */
        public void sent(K key, int bytes) {
            long[] row = sums.computeIfAbsent(key, k -> new long[3]);
            row[1]++;
            row[2] += bytes;
        }

        /** As {@link #sent(Object, int)}, put down to {@code holder} too. */
        public void sent(K key, Object holder, int bytes) {
            sent(key, bytes);
            long[] row = byHolder.computeIfAbsent(key, k -> new IdentityHashMap<>()).computeIfAbsent(holder, h -> new long[2]);
            row[0]++;
            row[1] += bytes;
        }

        /** Each key's holders, in the order of {@link #rows}: how many, and the most bytes first (then sends, then name), at most {@code most}. */
        public List<Holders> holders(Function<K, String> names, Function<Object, String> holderNames, int most) {
            List<Holders> out = new ArrayList<>();
            byHolder.forEach((key, holders) -> {
                List<Holder> all = new ArrayList<>();
                holders.forEach((holder, row) -> all.add(new Holder(holderNames.apply(holder), row[0], row[1])));
                all.sort(Comparator.comparingLong(Holder::bytes).reversed().thenComparing(Comparator.comparingLong(Holder::sends).reversed())
                        .thenComparing(Holder::name));
                out.add(new Holders(names.apply(key), all.size(), List.copyOf(all.subList(0, Math.min(most, all.size())))));
            });
            List<String> order = rows(names).stream().map(Row::name).toList();
            out.sort(Comparator.comparingInt(h -> order.indexOf(h.attachment())));
            return out;
        }

        /** Every key counted, the most bytes first, then the most sends, then by name. */
        public List<Row> rows(Function<K, String> names) {
            List<Row> rows = new ArrayList<>();
            sums.forEach((key, row) -> rows.add(new Row(names.apply(key), row[0], row[1], row[2])));
            rows.sort(Comparator.comparingLong(Row::bytes).reversed().thenComparing(Comparator.comparingLong(Row::sends).reversed())
                    .thenComparing(Row::name));
            return rows;
        }
    }

    /** The report of a window: its ticks, the real time they took, its rows (the most bytes first) and the lines that say them. */
    public record Result(int ticks, long nanos, List<Row> rows, List<Holders> holders, long firstSends, long firstBytes, List<String> lines) {
        /** The row of the attachment named {@code name}, or null when it was not sent. */
        public Row row(String name) {
            for (Row row : rows) {
                if (row.name().equals(name)) {
                    return row;
                }
            }
            return null;
        }

        /** The holders of the attachment named {@code name}, or null when it was not sent. */
        public Holders holders(String name) {
            for (Holders holders : holders) {
                if (holders.attachment().equals(name)) {
                    return holders;
                }
            }
            return null;
        }
    }

    /**
     * The lines of a report over {@code ticks} ticks that took {@code nanos} of real time: the sums, then each attachment's rates and
     * sums. The rates are a real second's, so a lagging server, whose ticks take more than 50 ms, does not show them high; a window with
     * no time measured falls back to 20 ticks a second.
     */
    public static List<String> lines(int ticks, long nanos, List<Row> rows, long firstSends, long firstBytes) {
        return lines(ticks, nanos, rows, null, firstSends, firstBytes);
    }

    /**
     * As {@link #lines(int, long, List, long, long)}, with {@code busiest}, the holders of the first row's attachment (or null), named
     * after the rows: who sent it the most.
     */
    public static List<String> lines(int ticks, long nanos, List<Row> rows, Holders busiest, long firstSends, long firstBytes) {
        double seconds = nanos > 0 ? nanos / NANOS_A_SECOND : Math.max(1, ticks) / (double) TICKS_A_SECOND;
        long syncs = 0;
        long sends = 0;
        long bytes = 0;
        for (Row row : rows) {
            syncs += row.syncs();
            sends += row.sends();
            bytes += row.bytes();
        }
        List<String> out = new ArrayList<>();
        String over = String.format(Locale.ROOT, "%d ticks, %s", ticks, time(seconds));
        if (rows.isEmpty() && firstSends == 0) {
            out.add("Attachment syncs over " + over + ": none sent");
            return out;
        }
        if (rows.isEmpty()) {
            out.add("Attachment syncs over " + over + ": none sent by a change");
        } else {
            out.add(String.format(Locale.ROOT, "Attachment syncs over %s: %d sends to players carrying %s, from %d syncs of %d attachments; the most bytes first:",
                    over, sends, bytes(bytes), syncs, rows.size()));
        }
        for (Row row : rows) {
            out.add(String.format(Locale.ROOT, "  %s: %s sends a second, %s a second; %d sends from %d syncs, %s, %s a send", row.name(),
                    number(row.sends() / seconds), bytes(Math.round(row.bytes() / seconds)), row.sends(), row.syncs(), bytes(row.bytes()),
                    row.sends() == 0 ? "0 B" : bytes(Math.round(row.bytes() / (double) row.sends()))));
        }
        if (busiest != null && busiest.count() > 0) {
            out.add(busiest.count() == 1 ? "Who sent " + busiest.attachment() + ": one holder"
                    : String.format(Locale.ROOT, "Who sent %s the most: %d of its %d holders, the most bytes first", busiest.attachment(),
                            busiest.top().size(), busiest.count()));
            for (Holder holder : busiest.top()) {
                out.add(String.format(Locale.ROOT, "  %s: %d %s, %s", holder.name(), holder.sends(), holder.sends() == 1 ? "send" : "sends",
                        bytes(holder.bytes())));
            }
        }
        out.add(firstSends == 0 ? "No first syncs (joining, respawning, starting to track a holder)"
                : String.format(Locale.ROOT, "First syncs (joining, respawning, starting to track a holder): %s sends a second, %s a second; %d sends, %s, %s a send, all of a holder's attachments in each",
                        number(firstSends / seconds), bytes(Math.round(firstBytes / seconds)), firstSends, bytes(firstBytes), bytes(Math.round(firstBytes / (double) firstSends))));
        out.add("Bytes are the attachments' own, without the packet's header");
        return out;
    }

    /** A count to one decimal place, without the place when it is whole. */
    static String number(double value) {
        return value == Math.rint(value) ? String.valueOf((long) value) : String.format(Locale.ROOT, "%.1f", value);
    }

    /** A span of real time: milliseconds below a second (an unthrottled GameTest server runs 20 ticks in a few), seconds from one. */
    static String time(double seconds) {
        return seconds < 1 ? Math.round(seconds * 1_000) + " ms" : number(seconds) + " s";
    }

    /** A number of bytes: B below a thousand, then kB and MB (of a thousand). */
    static String bytes(long bytes) {
        if (bytes < 1_000) {
            return bytes + " B";
        }
        if (bytes < 1_000_000) {
            return String.format(Locale.ROOT, "%.1f kB", bytes / 1_000.0);
        }
        return String.format(Locale.ROOT, "%.2f MB", bytes / 1_000_000.0);
    }

    /** A window: on whose server and thread, for how many ticks, where its report goes. */
    private static final class Window {
        final MinecraftServer server;
        final Thread thread;
        final int ticks;
        final Consumer<Result> report;
        final Tally<AttachmentType<?>> tally = new Tally<>();
        int ticked;
        /** First syncs sent in the window, and the bytes they carried. */
        long firstSends;
        long firstBytes;
        /** {@link System#nanoTime()} when it opened. */
        long opened;

        Window(MinecraftServer server, int ticks, Consumer<Result> report) {
            this.server = server;
            this.thread = server.getRunningThread();
            this.ticks = ticks;
            this.report = report;
        }
    }

    /** The window open, or null: the only thing the hooks read when none is. */
    private static volatile Window current;
    /** One asked for, which opens with the next tick. */
    private static Window pending;
    /** Syncs and sends counted since the server started, for the test that none are counted between windows. Server thread only. */
    private static long counted;

    private SyncCount() {}

    /** From the mixin: {@code type} was encoded to be sent. */
    public static void synced(AttachmentType<?> type) {
        Window window = current;
        if (window == null || Thread.currentThread() != window.thread) {
            return;
        }
        window.tally.synced(type);
        counted++;
    }

    /** From the mixin: a packet of {@code type}'s sync of {@code holder}, {@code data} long, went to a player. */
    public static void sent(AttachmentType<?> type, Object holder, byte[] data) {
        Window window = current;
        if (window == null || Thread.currentThread() != window.thread) {
            return;
        }
        window.tally.sent(type, holder, data.length);
        counted++;
    }

    /** From the mixin: a player's first sync of a holder, all its attachments in {@code data}, is to be sent. */
    public static void firstSync(byte[] data) {
        Window window = current;
        if (window == null || Thread.currentThread() != window.thread) {
            return;
        }
        window.firstSends++;
        window.firstBytes += data.length;
        counted++;
    }

    /**
     * Opens a window of {@code seconds} seconds (clamped to 1 to {@link #MAX_SECONDS}) from the next tick; {@code report} gets its result
     * when it closes. Returns null, or why it can't open: only one is open at a time.
     */
    public static String begin(MinecraftServer server, int seconds, Consumer<Result> report) {
        Window window = current != null ? current : pending;
        if (window != null) {
            return String.format(Locale.ROOT, "An attachment sync count is already running: %d of %d ticks left", window.ticks - window.ticked, window.ticks);
        }
        pending = new Window(server, Math.max(1, Math.min(MAX_SECONDS, seconds)) * TICKS_A_SECOND, report);
        return null;
    }

    /** Whether a window is asked for or open. */
    public static boolean running() {
        return current != null || pending != null;
    }

    /** Whether a window is open now, counting what is sent. */
    public static boolean counting() {
        return current != null;
    }

    /** Syncs and sends counted since the server started. */
    public static long counted() {
        return counted;
    }

    /** First of every tick: closes the window once it has its ticks, reports it, and opens one asked for. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onTickStart(ServerTickEvent.Pre event) {
        Window window = current;
        if (window != null && ++window.ticked > window.ticks) {
            current = null;
            long nanos = System.nanoTime() - window.opened;
            List<Row> rows = window.tally.rows(SyncCount::name);
            List<Holders> holders = window.tally.holders(SyncCount::name, SyncCount::holderName, MOST_HOLDERS);
            Result result = new Result(window.ticks, nanos, rows, holders, window.firstSends, window.firstBytes,
                    lines(window.ticks, nanos, rows, holders.isEmpty() ? null : holders.get(0), window.firstSends, window.firstBytes));
            result.lines().forEach(VoidReclaimer.LOGGER::info);
            window.report.accept(result);
        }
        if (current == null && pending != null && pending.server == event.getServer()) {
            current = pending;
            pending = null;
            current.ticked = 1;
            current.opened = System.nanoTime();
        }
    }

    /** An attachment type's id, or what it is when it has none. */
    private static String name(AttachmentType<?> type) {
        ResourceLocation id = NeoForgeRegistries.ATTACHMENT_TYPES.getKey(type);
        return id != null ? id.toString() : String.valueOf(type);
    }

    /** A holder as a player reads it: an entity by name, type and id, a block entity by type and place, a chunk or a level by place. */
    static String holderName(Object holder) {
        if (holder instanceof Entity entity) {
            return String.format(Locale.ROOT, "%s (%s %d)", entity.getName().getString(), BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()),
                    entity.getId());
        }
        if (holder instanceof BlockEntity block) {
            BlockPos pos = block.getBlockPos();
            return String.format(Locale.ROOT, "%s at %d %d %d", BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(block.getType()), pos.getX(), pos.getY(),
                    pos.getZ());
        }
        if (holder instanceof ChunkAccess chunk) {
            return "chunk " + chunk.getPos().x + " " + chunk.getPos().z;
        }
        if (holder instanceof Level level) {
            return "the level " + level.dimension().location();
        }
        return String.valueOf(holder);
    }

    /** A stopping server takes its window with it, unreported. */
    @SubscribeEvent
    static void onServerStopping(ServerStoppingEvent event) {
        current = null;
        pending = null;
        counted = 0;
    }
}
