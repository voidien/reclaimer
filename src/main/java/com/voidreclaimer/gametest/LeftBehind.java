package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.earth.PortalPanes;
import com.voidreclaimer.mixin.DistanceManagerAccessor;
import com.voidreclaimer.registry.ModAttachments;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelObserver;
import dev.ryanhcode.sable.platform.SableEventPlatform;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.Ticket;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.SortedArraySet;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Test infrastructure only: after every GameTest batch, a line for each kind of thing the batch left behind that slows or disturbs every
 * later batch, beside {@link LeftPlayers}' line. Each counts only what was not there when the batch started:
 * <ul>
 *   <li>{@code VR_LEFT_CHUNKS}: chunks held by a ticket that never runs out and that nothing frees between batches. A forced chunk is
 *   not one: vanilla lets the runner's level's go after each batch, and {@code GameTestBatchChunkMixin} every level's as the next starts.
 *   Nor is a player's ({@link LeftPlayers}) or a ticket with a timeout, which ends by itself.</li>
 *   <li>{@code VR_LEFT_SHIPS}: Sable ships still loaded in their levels.</li>
 *   <li>{@code VR_LEFT_PORTAL_PANES}: panes on a level's lit portal list ({@code ModAttachments.PORTAL_PANES}). A ship's look reads that
 *   list every 2 ticks while any ship exists: the 144 panes a scene test left on it on 2026-11-29 slowed every later batch (portal-scan).</li>
 *   <li>{@code VR_LEFT_MARKED_SHIPS}: Sable ships found still on their level's list while marked removed at the start of a server tick,
 *   each by name and game tick: what an autosave falling then would meet ({@code ship/ShipSaveGuard} takes them off before a save; without
 *   it the server ended, 2026-12-01). The throwaway check that found that cause in one run, kept (idea n1201h-marked-ships-check): a debug
 *   aid, never a failure. It looks at every tick's start ({@link #onServerTick}), not at the batch's ends, as such a ship lasts one tick.</li>
 *   <li>{@code VR_LEFT_SAVED_VESSELS}: test vessels (named {@code vr_test_*}) Sable unloaded and keeps, to load again with their chunk
 *   (idea n1201c-left-vessels-check): one comes back in whatever later batch loads its chunk. A loaded one is on the ships line. Sable lists
 *   no unloaded ship, so {@link #watchVessels} notes each as it unloads, and forgets it as it loads again or is removed.</li>
 * </ul>
 * Each line names a few of them, and the total; {@code tools/gametest.sh} prints the first lines at the end of a run. It only logs, and
 * never fails a batch. It reads each level's ticket map, ship list and pane list twice a batch, which costs next to nothing.
 */
public final class LeftBehind {
    /** How many of each kind a line names; the rest are counted. */
    static final int NAMED = 5;

    /** A chunk held by a ticket of {@code ticket}'s type; {@code x} and {@code z} are its north-west block. */
    record Chunk(String dimension, int x, int z, String ticket) {}

    /** A ship: its name (null: none), the first eight characters of its id, its level and where it is. */
    record Ship(String name, String id, String dimension, double x, double y, double z) {}

    /** A pane on a level's lit portal list. */
    record Pane(String dimension, int x, int y, int z) {}

    /** A ship listed while marked removed at a server tick's start: its name (null: none), id's first eight characters, level and game tick. */
    public record Marked(String name, String id, String dimension, long tick) {}

    /** A test vessel Sable unloaded and keeps: its name, the first eight characters of its id, its level, where it was and when it unloaded. */
    public record Vessel(String name, String id, String dimension, double x, double y, double z, long tick) {}

    /** What every level held at one moment: its chunks held past a batch, its loaded ships, its listed panes and the test vessels kept unloaded. */
    public record Held(List<Chunk> chunks, List<Ship> ships, List<Pane> panes, List<Vessel> vessels) {}

    private static final Held NOTHING = new Held(List.of(), List.of(), List.of(), List.of());

    /** The test vessels unloaded and not loaded again or removed since, by id, in the order they unloaded. On the server thread only. */
    private static final Map<UUID, Vessel> UNLOADED = new LinkedHashMap<>();

    /** What every level held at the start of the batch now running. */
    private static Held atStart = NOTHING;

    /** The ships seen listed while marked removed since the batch now running started, each once, as first seen. */
    private static final List<Marked> MARKED = new ArrayList<>();

    static {
        WarmRuns.onBegin(() -> {
            atStart = NOTHING;
            MARKED.clear();
        });
    }

    private LeftBehind() {}

    /** Runs before each batch's own before-batch step (the batch check mixin wraps every batch): notes what is there already. */
    public static void beforeBatch(ServerLevel level) {
        MARKED.clear();
        try {
            atStart = held(level.getServer());
        } catch (RuntimeException e) {
            atStart = NOTHING;
            VoidReclaimer.LOGGER.error("What the levels held before a batch could not be read", e);
        }
    }

    /** Runs after each batch's own after-batch step: logs a line for each kind the batch left behind, if any. */
    public static void afterBatch(String batch, ServerLevel level) {
        try {
            for (String line : lines(batch, atStart, held(level.getServer()))) {
                VoidReclaimer.LOGGER.warn(line);
            }
        } catch (RuntimeException e) {
            VoidReclaimer.LOGGER.error("What batch {} left behind could not be read", batch, e);
        }
        String marked = markedLine(batch, MARKED);
        if (marked != null) {
            VoidReclaimer.LOGGER.warn(marked);
        }
        MARKED.clear();
    }

    /**
     * At the start of every server tick of the GameTest server ({@code GameTestPack} puts this class on the game bus there), notes each ship
     * listed while marked removed: after every level's tick, where an autosave falls, and before the next level tick's head takes it off.
     */
    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Pre event) {
        try {
            note(MARKED, markedNow(event.getServer()));
        } catch (RuntimeException e) {
            VoidReclaimer.LOGGER.error("The ships marked removed could not be read", e);
        }
    }

    /** Adds to {@code seen} each of {@code found} whose ship it does not hold yet, so a ship is named once, at the tick it was first seen. */
    static void note(List<Marked> seen, List<Marked> found) {
        for (Marked each : added(seen, found, Marked::id)) {
            seen.add(each);
        }
    }

    /** The ships seen listed while marked removed since the batch now running started (a copy). */
    public static List<Marked> seen() {
        return List.copyOf(MARKED);
    }

    /** Every ship of {@code server} on its level's list now while marked removed, with the level's game tick. */
    public static List<Marked> markedNow(MinecraftServer server) {
        List<Marked> marked = new ArrayList<>();
        for (ServerLevel level : server.getAllLevels()) {
            var container = SubLevelContainer.getContainer(level);
            if (container == null) {
                continue;
            }
            for (var ship : container.getAllSubLevels()) {
                if (ship.isRemoved()) {
                    marked.add(new Marked(ship.getName(), ship.getUniqueId().toString().substring(0, 8), level.dimension().location().toString(),
                            level.getGameTime()));
                }
            }
        }
        return marked;
    }

    /**
     * The marked ships line, or null with none. The words tools grep for: "VR_LEFT_MARKED_SHIPS after batch". A ship read here is one an
     * autosave in that tick would have met.
     */
    public static String markedLine(String batch, List<Marked> marked) {
        if (marked.isEmpty()) {
            return null;
        }
        List<String> each = new ArrayList<>();
        for (Marked one : marked) {
            each.add(String.format(Locale.ROOT, "%s (%s) in %s at game tick %d", one.name() == null ? "unnamed" : one.name(), one.id(),
                    one.dimension(), one.tick()));
        }
        return "VR_LEFT_MARKED_SHIPS after batch " + batch + ": " + marked.size()
                + " listed while marked removed at a tick's start, as an autosave then would meet them: " + named(each);
    }

    /** A line for each kind {@code now} has more of than {@code before}: chunks, ships, then panes. */
    public static List<String> lines(String batch, Held before, Held now) {
        List<String> lines = new ArrayList<>();
        for (String line : new String[] {
                chunksLine(batch, added(before.chunks(), now.chunks(), Function.identity())),
                shipsLine(batch, added(before.ships(), now.ships(), Ship::id), now.ships().size()),
                panesLine(batch, added(before.panes(), now.panes(), Function.identity()), now.panes().size()),
                vesselsLine(batch, added(before.vessels(), now.vessels(), Vessel::id), now.vessels().size())}) {
            if (line != null) {
                lines.add(line);
            }
        }
        return lines;
    }

    /** What {@code now} has that {@code before} had not, matched by {@code key}, in {@code now}'s order. */
    static <T, K> List<T> added(Collection<T> before, List<T> now, Function<T, K> key) {
        Set<K> had = new HashSet<>();
        for (T each : before) {
            had.add(key.apply(each));
        }
        List<T> added = new ArrayList<>();
        for (T each : now) {
            if (!had.contains(key.apply(each))) {
                added.add(each);
            }
        }
        return added;
    }

    /**
     * Whether a ticket of this type, with this timeout in ticks (0: none), holds its chunk past the batch: not a forced one (freed between
     * batches), not a player's (its own line), not one that runs out.
     */
    static boolean outlastsTheBatch(String type, long timeout) {
        return timeout == 0 && !type.equals("forced") && !type.equals("player");
    }

    /** The chunks line, or null with none. The words tools grep for: "VR_LEFT_CHUNKS after batch". */
    static String chunksLine(String batch, List<Chunk> chunks) {
        if (chunks.isEmpty()) {
            return null;
        }
        List<String> each = new ArrayList<>();
        for (Chunk one : chunks) {
            each.add(String.format(Locale.ROOT, "%s chunk at %d %d (%s)", one.dimension(), one.x(), one.z(), one.ticket()));
        }
        return "VR_LEFT_CHUNKS after batch " + batch + ": " + chunks.size()
                + " newly held by a ticket that never runs out (not forced, not a player's): " + named(each);
    }

    /** The ships line, or null with none new; {@code all} counts every ship loaded. The words tools grep for: "VR_LEFT_SHIPS after batch". */
    static String shipsLine(String batch, List<Ship> ships, int all) {
        if (ships.isEmpty()) {
            return null;
        }
        List<String> each = new ArrayList<>();
        for (Ship one : ships) {
            each.add(String.format(Locale.ROOT, "%s (%s) in %s at %.0f %.0f %.0f", one.name() == null ? "unnamed" : one.name(), one.id(),
                    one.dimension(), one.x(), one.y(), one.z()));
        }
        return "VR_LEFT_SHIPS after batch " + batch + ": " + ships.size() + " new still loaded (" + all + " in all): " + named(each);
    }

    /** The panes line, or null with none new; {@code all} counts every listed pane. The words tools grep for: "VR_LEFT_PORTAL_PANES after batch". */
    static String panesLine(String batch, List<Pane> panes, int all) {
        if (panes.isEmpty()) {
            return null;
        }
        List<String> each = new ArrayList<>();
        for (Pane one : panes) {
            each.add(String.format(Locale.ROOT, "%s at %d %d %d", one.dimension(), one.x(), one.y(), one.z()));
        }
        return "VR_LEFT_PORTAL_PANES after batch " + batch + ": " + panes.size() + " new on the lit portal list (" + all + " in all): "
                + named(each);
    }

    /**
     * The saved vessels line, or null with none new; {@code all} counts every test vessel kept unloaded. The words tools grep for:
     * "VR_LEFT_SAVED_VESSELS after batch".
     */
    static String vesselsLine(String batch, List<Vessel> vessels, int all) {
        if (vessels.isEmpty()) {
            return null;
        }
        List<String> each = new ArrayList<>();
        for (Vessel one : vessels) {
            each.add(String.format(Locale.ROOT, "%s (%s) in %s at %.0f %.0f %.0f, unloaded in game tick %d", one.name(), one.id(), one.dimension(),
                    one.x(), one.y(), one.z(), one.tick()));
        }
        return "VR_LEFT_SAVED_VESSELS after batch " + batch + ": " + vessels.size() + " new test vessels unloaded and kept, to load again with"
                + " their chunk (" + all + " in all): " + named(each);
    }

    /** Whether a ship of this name (null: none) is a test vessel ({@code AeronauticsGameTests.nameShip} names them {@code vr_test_<X>}). */
    static boolean isTestVessel(String name) {
        return name != null && name.startsWith("vr_test_");
    }

    /**
     * On the GameTest server only ({@code GameTestPack} calls it at common setup, before any level has a ship): watches every server level's
     * ships, noting a test vessel as Sable unloads it and forgetting it as it loads again or is removed for good.
     */
    public static void watchVessels() {
        SableEventPlatform.INSTANCE.onSubLevelContainerReady((level, container) -> {
            if (level instanceof ServerLevel server) {
                String dimension = server.dimension().location().toString();
                container.addObserver(new SubLevelObserver() {
                    @Override
                    public void onSubLevelAdded(SubLevel ship) {
                        UNLOADED.remove(ship.getUniqueId());
                        LeftAtGate.added(ship);
                    }

                    @Override
                    public void onSubLevelRemoved(SubLevel ship, SubLevelRemovalReason reason) {
                        UNLOADED.remove(ship.getUniqueId());
                        if (reason == SubLevelRemovalReason.UNLOADED && isTestVessel(ship.getName())) {
                            var at = ship.logicalPose().position();
                            UNLOADED.put(ship.getUniqueId(), new Vessel(ship.getName(), ship.getUniqueId().toString().substring(0, 8), dimension,
                                    at.x(), at.y(), at.z(), server.getGameTime()));
                        }
                    }
                });
            }
        });
    }

    /** The first {@link #NAMED}, and how many more. */
    private static String named(List<String> each) {
        String named = String.join("; ", each.subList(0, Math.min(NAMED, each.size())));
        return each.size() > NAMED ? named + "; and " + (each.size() - NAMED) + " more" : named;
    }

    /** What every level of {@code server} holds now. */
    public static Held held(MinecraftServer server) {
        List<Chunk> chunks = new ArrayList<>();
        List<Ship> ships = new ArrayList<>();
        List<Pane> panes = new ArrayList<>();
        for (ServerLevel level : server.getAllLevels()) {
            String dimension = level.dimension().location().toString();
            Long2ObjectOpenHashMap<SortedArraySet<Ticket<?>>> tickets = ((DistanceManagerAccessor) level.getChunkSource().chunkMap.getDistanceManager()).void_reclaimer$tickets();
            for (Long2ObjectMap.Entry<SortedArraySet<Ticket<?>>> entry : tickets.long2ObjectEntrySet()) {
                Set<String> types = new HashSet<>();
                for (Ticket<?> each : entry.getValue()) {
                    TicketType<?> type = each.getType();
                    if (outlastsTheBatch(type.toString(), type.timeout()) && types.add(type.toString())) {
                        chunks.add(new Chunk(dimension, ChunkPos.getX(entry.getLongKey()) * 16, ChunkPos.getZ(entry.getLongKey()) * 16,
                                type.toString()));
                    }
                }
            }
            var container = SubLevelContainer.getContainer(level);
            if (container != null) {
                for (var ship : container.getAllSubLevels()) {
                    if (!ship.isRemoved()) {
                        var at = ship.logicalPose().position();
                        ships.add(new Ship(ship.getName(), ship.getUniqueId().toString().substring(0, 8), dimension, at.x(), at.y(), at.z()));
                    }
                }
            }
            PortalPanes listed = level.getExistingDataOrNull(ModAttachments.PORTAL_PANES);
            if (listed != null) {
                for (BlockPos pane : listed.panes()) {
                    panes.add(new Pane(dimension, pane.getX(), pane.getY(), pane.getZ()));
                }
            }
        }
        chunks.sort(Comparator.comparing(Chunk::dimension).thenComparingInt(Chunk::x).thenComparingInt(Chunk::z));
        return new Held(chunks, ships, panes, List.copyOf(UNLOADED.values()));
    }
}
