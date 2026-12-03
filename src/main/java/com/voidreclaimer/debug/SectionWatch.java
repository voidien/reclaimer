package com.voidreclaimer.debug;

import com.voidreclaimer.VoidReclaimer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import javax.annotation.Nullable;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * {@code /void_reclaimer debug section watch [ticks]}, {@code debug section watch <pos> [ticks]}, {@code debug section watch stop} (row
 * n1201g-section-watch): read only, for a while (200 ticks unless told, at most 1,200) every block set that changes a block's state in one
 * loaded chunk section (the one {@code debug section} reads) goes to the log as {@code VR_SECTION_WATCH tick T x,y,z old -> new} (the first
 * {@value #MAX_LOGGED} of a watch) and the last {@value #RING} stay in a ring; when the time is up, or on {@code stop}, the one who armed it
 * gets a summary: the sets seen, the distinct positions, the {@value #TOP} most changed positions with their blocks and the block entity
 * there now. What a parked big body's rest wakes on ({@code space/hold/RestSweep}), named block by block.
 *
 * <p>The section is watched by its object: the hook in {@code LevelChunkSectionChangesMixin} reads {@link #watched} only for a set that
 * changed a block (one static field and one compare), so the client's own copy of the section, every other section and a watch not armed
 * cost that one compare and nothing else. A section unloaded or made anew during the watch is another object and is not followed: the
 * summary says so.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class SectionWatch {
    public static final int DEFAULT_TICKS = 200;
    public static final int MAX_TICKS = 1_200;
    public static final int RING = 64;
    public static final int MAX_LOGGED = 500;
    static final int TOP = 3;
    static final String LOG_TAG = "VR_SECTION_WATCH";

    /** The watched section object, the one field the section hook reads; null when no watch is armed. Set after {@link #current}, cleared before it. */
    @Nullable
    public static volatile LevelChunkSection watched;
    @Nullable
    private static volatile Watch current;

    private SectionWatch() {}

    /** One set seen: the server's tick, the block's world position, the state it had and the state set. */
    public record Seen(int tick, BlockPos pos, BlockState old, BlockState now) {}

    /** One position's sets for the summary: how many, the first state it had, the last state set, the block entity there now (null: none). */
    public record Spot(BlockPos pos, int sets, String first, String last, @Nullable String blockEntity) {}

    private static final class Tally {
        int sets;
        final BlockState first;
        BlockState last;

        Tally(BlockState first) {
            this.first = first;
        }
    }

    private static final class Watch {
        final LevelChunkSection section;
        final ServerLevel level;
        final SectionPos at;
        final String where;
        final int start;
        final int end;
        @Nullable
        final CommandSourceStack source;
        final ArrayDeque<Seen> ring = new ArrayDeque<>(RING);
        final Map<BlockPos, Tally> tallies = new LinkedHashMap<>();
        int sets;
        int logged;

        Watch(LevelChunkSection section, ServerLevel level, SectionPos at, String where, int start, int end, @Nullable CommandSourceStack source) {
            this.section = section;
            this.level = level;
            this.at = at;
            this.where = where;
            this.start = start;
            this.end = end;
            this.source = source;
        }
    }

    /**
     * Called by the section hook for a set that changed a block in {@link #watched}; {@code x y z} are the section's own (0 to 15). Under the
     * class's lock, since a set may come from another thread than the server's.
     */
    public static synchronized void saw(LevelChunkSection section, int x, int y, int z, BlockState old, BlockState now) {
        Watch watch = current;
        if (watch == null || watch.section != section) {
            return;
        }
        int tick = watch.level.getServer().getTickCount();
        BlockPos pos = new BlockPos(watch.at.minBlockX() + x, watch.at.minBlockY() + y, watch.at.minBlockZ() + z);
        watch.sets++;
        if (watch.ring.size() == RING) {
            watch.ring.removeFirst();
        }
        watch.ring.addLast(new Seen(tick, pos, old, now));
        watch.tallies.computeIfAbsent(pos, p -> new Tally(old)).sets++;
        watch.tallies.get(pos).last = now;
        if (watch.logged < MAX_LOGGED) {
            watch.logged++;
            VoidReclaimer.LOGGER.info("{}", logLine(tick, pos.getX(), pos.getY(), pos.getZ(), state(old), state(now)));
            if (watch.logged == MAX_LOGGED) {
                VoidReclaimer.LOGGER.info("{} {} lines logged, the most a watch logs: the rest are counted for its summary only", LOG_TAG, MAX_LOGGED);
            }
        }
    }

    /** "VR_SECTION_WATCH tick 1200 192,48,-80 minecraft:stone -> minecraft:air". */
    static String logLine(int tick, int x, int y, int z, String old, String now) {
        return LOG_TAG + " tick " + tick + " " + x + "," + y + "," + z + " " + old + " -> " + now;
    }

    /** A state as a command writes it: "minecraft:stone", "minecraft:oak_log[axis=y]". */
    static String state(BlockState state) {
        return BlockStateParser.serialize(state);
    }

    /**
     * The summary of a watch: {@code head} the section's head line ({@link SectionReadout#head}) with where it lies, {@code ticks} how long it
     * ran, {@code sets} the sets seen, {@code logged} how many went to the log, {@code spots} every position changed (in the order first seen,
     * which breaks ties), {@code gone} whether the section was unloaded or made anew before the end.
     */
    public static List<String> summary(String head, int ticks, int sets, int logged, List<Spot> spots, boolean gone) {
        List<String> lines = new ArrayList<>();
        lines.add("Section watch ended after " + ticks + (ticks == 1 ? " tick: " : " ticks: ") + head);
        if (sets == 0) {
            lines.add("  no block in it changed");
        } else {
            lines.add("  " + sets + (sets == 1 ? " set" : " sets") + " that changed a block, at " + spots.size()
                    + (spots.size() == 1 ? " position" : " distinct positions") + " (" + (logged == sets ? "each" : "the first " + logged)
                    + " in the log as " + LOG_TAG + ")");
            List<Spot> top = spots.stream().sorted(Comparator.comparingInt(Spot::sets).reversed()).limit(TOP).toList();
            lines.add("  most changed:");
            for (Spot spot : top) {
                lines.add("    " + spot.pos().getX() + " " + spot.pos().getY() + " " + spot.pos().getZ() + ": " + spot.sets()
                        + (spot.sets() == 1 ? " set, " : " sets, ") + spot.first() + " -> " + spot.last()
                        + (spot.blockEntity() == null ? ", no block entity" : ", block entity " + spot.blockEntity()));
            }
        }
        if (gone) {
            lines.add("  the section was unloaded or made anew during the watch: sets in the new one were not seen");
        }
        return lines;
    }

    /** {@code debug section watch [ticks]}: the section of the block under the crosshair. */
    public static int looked(CommandSourceStack source, int ticks) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        BlockPos pos = SectionReadout.lookedPos(source);
        return pos == null ? 0 : command(source, pos, ticks);
    }

    /** {@code debug section watch <pos> [ticks]}. */
    public static int command(CommandSourceStack source, BlockPos pos, int ticks) {
        String failure = arm(source.getLevel(), pos, ticks, source);
        if (failure != null) {
            source.sendFailure(Component.literal(failure));
            return 0;
        }
        SectionPos at = SectionPos.of(pos);
        String line = "Watching " + SectionReadout.head(at.x(), at.y(), at.z()) + ", " + SectionReadout.where(source.getLevel(), pos) + ", for " + ticks + (ticks == 1 ? " tick" : " ticks")
                + ": each set that changes a block in it goes to the log as " + LOG_TAG + ", and the summary comes here at the end"
                + " (or on debug section watch stop)";
        source.sendSuccess(() -> Component.literal(line), false);
        return 1;
    }

    /** {@code debug section watch stop}. */
    public static int stopCommand(CommandSourceStack source) {
        if (current == null) {
            source.sendFailure(Component.literal("No section watch is armed"));
            return 0;
        }
        stop(source);
        return 1;
    }

    /**
     * Whether two command stacks reach the same reader: the same entity when either has one, else the same name (the console). Every
     * command a player types gets a new stack, so the one that armed a watch and the one that stops it are never the same object.
     */
    public static boolean sameReceiver(@Nullable CommandSourceStack one, @Nullable CommandSourceStack other) {
        if (one == null || other == null) {
            return one == other;
        }
        if (one.getEntity() != null || other.getEntity() != null) {
            return Objects.equals(one.getEntity(), other.getEntity());
        }
        return one.getTextName().equals(other.getTextName());
    }

    /**
     * Arms a watch on the loaded section holding {@code pos} for {@code ticks} (clamped to 1 to {@value #MAX_TICKS}), ending one already
     * armed (its summary goes to its own source); {@code source}, if any, gets the summary at the end. Null when armed, else why not.
     */
    @Nullable
    public static String arm(ServerLevel level, BlockPos pos, int ticks, @Nullable CommandSourceStack source) {
        LevelChunkSection section = SectionReadout.section(level, pos);
        if (section == null) {
            SectionPos at = SectionPos.of(pos);
            return SectionReadout.head(at.x(), at.y(), at.z()) + (level.isOutsideBuildHeight(pos) ? ": outside the level's height"
                    : ": its chunk is not loaded, nothing to watch");
        }
        if (current != null) {
            stop();
        }
        int start = level.getServer().getTickCount();
        int length = Math.max(1, Math.min(MAX_TICKS, ticks));
        synchronized (SectionWatch.class) {
            current = new Watch(section, level, SectionPos.of(pos), SectionReadout.where(level, pos), start, start + length, source);
            watched = section;
        }
        return null;
    }

    /** The sets in the ring now, oldest first; empty when no watch is armed. */
    public static synchronized List<Seen> ring() {
        Watch watch = current;
        return watch == null ? List.of() : List.copyOf(watch.ring);
    }

    /** Ends the armed watch, sending its summary to its source and the log; the summary's lines (empty when none was armed). */
    public static List<String> stop() {
        return stop(null);
    }

    /**
     * Ends the armed watch as {@link #stop()} does, and also sends its summary to {@code stopper}, once: not again to the one who armed
     * it when that is the same reader ({@link #sameReceiver}).
     */
    public static List<String> stop(@Nullable CommandSourceStack stopper) {
        Watch watch;
        List<Spot> spots = new ArrayList<>();
        int sets;
        int logged;
        synchronized (SectionWatch.class) {
            watch = current;
            if (watch == null) {
                return List.of();
            }
            watched = null;
            current = null;
            sets = watch.sets;
            logged = watch.logged;
            for (Map.Entry<BlockPos, Tally> entry : watch.tallies.entrySet()) {
                spots.add(new Spot(entry.getKey(), entry.getValue().sets, state(entry.getValue().first), state(entry.getValue().last),
                        blockEntity(watch.level, entry.getKey())));
            }
        }
        int ran = watch.level.getServer().getTickCount() - watch.start;
        boolean gone = SectionReadout.section(watch.level, watch.at.origin()) != watch.section;
        List<String> lines = summary(SectionReadout.head(watch.at.x(), watch.at.y(), watch.at.z()) + ", " + watch.where, ran, sets, logged, spots, gone);
        lines.forEach(line -> VoidReclaimer.LOGGER.info("{} {}", LOG_TAG, line));
        if (watch.source != null && !sameReceiver(watch.source, stopper)) {
            lines.forEach(line -> watch.source.sendSuccess(() -> Component.literal(line), false));
        }
        if (stopper != null) {
            lines.forEach(line -> stopper.sendSuccess(() -> Component.literal(line), false));
        }
        return lines;
    }

    /** The block entity's type at {@code pos} as loaded, read from its chunk's map (never made, never loaded); null when none. */
    @Nullable
    private static String blockEntity(ServerLevel level, BlockPos pos) {
        LevelChunk chunk = level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()));
        BlockEntity entity = chunk == null ? null : chunk.getBlockEntities().get(pos);
        return entity == null ? null : String.valueOf(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(entity.getType()));
    }

    @SubscribeEvent
    static void onTick(ServerTickEvent.Post event) {
        Watch watch = current;
        if (watch != null && event.getServer().getTickCount() >= watch.end) {
            stop();
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        synchronized (SectionWatch.class) {
            watched = null;
            current = null;
        }
    }
}
