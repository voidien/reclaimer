package com.voidreclaimer.link;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.asteroid.AsteroidTugBlockEntity;
import com.voidreclaimer.asteroid.DriftingRocks;
import com.voidreclaimer.asteroid.Fracture;
import com.voidreclaimer.discovery.comet.CometDiscovery;
import com.voidreclaimer.discovery.shower.RockShowerDiscovery;
import com.voidreclaimer.railgun.RailgunFlights;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelObserver;
import dev.ryanhcode.sable.platform.SableEventPlatform;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Vector3d;

/**
 * Puts a ship that was made, taken apart or carried to another level on the disk at once, a tick or two later. Sable writes ships only with the level, up
 * to five minutes later, while a chunk whose blocks went into the ship (or came out of it) is written at once or within ten seconds: a crash
 * between them lost the whole ship, or left it there twice. Whichever side has the blocks now goes first, so a crash between the writes
 * leaves them twice rather than nowhere: chunks a ship was set down in, then the ships, then the chunks one was made from. The players' files go
 * last, for what they moved between their packs and the ships. Every entity of those levels and of the players' goes with the ships, as at an
 * autosave: dropped items, drones, glue, frames, chest carts and running contraptions, which are blocks of the ship that are an entity for now.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class ShipWrites {
    /**
     * Ticks from one write to the next: a ship breaking up makes many pieces, and each write writes every ship. One gap for all levels, which
     * are then written together: with a gap each, a ship through a portal could be out of the one's file well before it is in the other's.
     */
    public static final int GAP = 100;
    /**
     * Ticks after which every ship is written with nothing made or taken apart. A pipe, a funnel or a drone moves cargo between a ship and a
     * chest, whose chunk is on the disk within ten seconds: with the ships written only every five minutes, a crash lost all it had loaded since.
     */
    public static final int ROLL = 600;
    /** How far round a ship the blocks it was made from or set down as may lie, in blocks: at least, and at most. */
    private static final int NEAR = 16, MOST = 512;
    /** Ticks a write waits at most for the game to have read the saved entities of a chunk ({@link WorldWrites#entitiesReady}). */
    private static final int ENTITY_WAIT = 20;

    /** What a level has to write: ships Sable may never have written, the chunks where one was set down and those one was made from. */
    private static final class Due {
        final Set<ServerSubLevel> made = new HashSet<>();
        /** Those of {@link #made} whose chunks are in {@link #left}: taken in the tick it was made, before it moves off. */
        final Set<ServerSubLevel> placed = new HashSet<>();
        final Set<ChunkPos> chunks = new HashSet<>();
        final Set<ChunkPos> left = new HashSet<>();
        boolean gone;
        /** One was unloaded since: Sable keeps it in memory until the next write, with what was put aboard. */
        boolean stowed;

        boolean waits() {
            // One that was loaded from the disk is there already; a rock's piece is not worth a write.
            made.removeIf(ship -> ship.getLastSerializationPointer() != null || !ship.isRemoved() && isRock(ship));
            for (ServerSubLevel ship : made) {
                if (placed.add(ship)) {
                    var at = ship.logicalPose().position();
                    var box = ship.boundingBox();
                    around(at.x(), at.z(), Math.max(box.maxX() - box.minX(), box.maxZ() - box.minZ()), left);
                }
            }
            // Also with every ship written since (a Lifter's own write): the chunks one came from may still hold its blocks.
            return gone || !made.isEmpty() || !left.isEmpty();
        }

        /** What waits here, for {@code debug shipwrites}, or "" when nothing does. Changes nothing. */
        String why() {
            List<String> parts = new ArrayList<>();
            String names = made.stream().filter(ship -> ship.getLastSerializationPointer() == null && (ship.isRemoved() || !isRock(ship)))
                    .map(ship -> ship.getName() == null || ship.getName().isEmpty() ? ship.getUniqueId().toString().substring(0, 8) : ship.getName()).sorted().limit(5)
                    .collect(java.util.stream.Collectors.joining(", "));
            if (!names.isEmpty()) {
                parts.add("made " + names);
            }
            if (gone) {
                parts.add("a ship removed or set down");
            }
            if (!left.isEmpty()) {
                parts.add(left.size() + " chunks ships were made from");
            }
            if (stowed) {
                parts.add("a ship unloaded");
            }
            return String.join("; ", parts);
        }

        void written() {
            made.clear();
            placed.clear();
            chunks.clear();
            left.clear();
            gone = false;
            stowed = false;
        }
    }

    private static final Map<ServerLevel, Due> DUE = new WeakHashMap<>();
    /** The server tick of the last write. */
    private static final Map<MinecraftServer, Integer> WRITTEN = new WeakHashMap<>();

    /** The server tick a write first waited for entities to be read, while it does. */
    private static final Map<MinecraftServer, Integer> WAITING = new WeakHashMap<>();

    /** The latest writes, the newest first, kept for {@code debug shipwrites}. */
    private static final java.util.Deque<Write> LATEST = new java.util.ArrayDeque<>();
    private static final int KEPT = 10;

    /** One write: the server tick, what it was for, how long it held the server thread, and whether all of it reached the disk. */
    private record Write(int tick, String why, long nanos, boolean done) {}

    private ShipWrites() {}

    /** The latest writes and what waits for the next one ({@code debug shipwrites}). Reads only. */
    public static List<String> lines(MinecraftServer server) {
        List<String> lines = new ArrayList<>();
        int now = server.getTickCount();
        Integer last = WRITTEN.get(server);
        lines.add(last == null ? "No ship write yet since the server started."
                : "Last ship write " + seconds(now - last) + " s ago. With nothing new, the next is " + seconds(ROLL) + " s after the last; at the soonest " + seconds(GAP) + " s after it.");
        for (ServerLevel level : server.getAllLevels()) {
            Due due = DUE.get(level);
            String why = due == null ? "" : due.why();
            if (!why.isEmpty()) {
                lines.add("Waiting in " + level.dimension().location() + ": " + why + (level.noSave() ? " (saving is off)" : ""));
            }
        }
        for (Write write : LATEST) {
            lines.add(seconds(now - write.tick) + " s ago, " + String.format(java.util.Locale.ROOT, "%.1f", write.nanos / 1e6) + " ms" + (write.done ? "" : ", NOT all written, due again") + ": " + write.why);
        }
        return lines;
    }

    private static String seconds(int ticks) {
        return String.format(java.util.Locale.ROOT, "%.1f", ticks / 20.0);
    }

    private static boolean isRock(ServerSubLevel ship) {
        return isRock(ship.getName());
    }

    /** Whether a ship of this name is rock, which comes and goes all the time wherever a player flies. A wreck is no rock: it holds loot. */
    public static boolean isRock(@Nullable String name) {
        return AsteroidTugBlockEntity.ROCK_NAME.equals(name) || Fracture.PIECE_NAME.equals(name) || DriftingRocks.NAME.equals(name)
                || RockShowerDiscovery.NAME.equals(name) || CometDiscovery.NAME.equals(name);
    }

    /** Called when the mod is constructed. */
    public static void init() {
        SableEventPlatform.INSTANCE.onSubLevelContainerReady((level, container) -> {
            if (level instanceof ServerLevel server) {
                container.addObserver(new SubLevelObserver() {
                    @Override
                    public void onSubLevelAdded(SubLevel ship) {
                        if (ship instanceof ServerSubLevel made) {
                            due(server).made.add(made);
                        }
                    }

                    @Override
                    public void onSubLevelRemoved(SubLevel ship, SubLevelRemovalReason reason) {
                        if (ship instanceof ServerSubLevel left && !isRock(left)) {
                            Due due = due(server);
                            if (reason == SubLevelRemovalReason.REMOVED) {
                                due.made.remove(left);
                                due.gone = true;
                            } else {
                                due.stowed = true;
                            }
                        }
                    }
                });
            }
        });
    }

    private static Due due(ServerLevel level) {
        return DUE.computeIfAbsent(level, ignored -> new Due());
    }

    /** A ship is about to be set down as blocks, its {@code anchor} onto {@code target}: read now, since with its blocks gone its bounds are nothing. */
    public static void setDown(ServerLevel level, SubLevel ship, BlockPos target) {
        if (Ships.inPlots(level, target)) {
            // Onto another ship (a dock): the ships are written with it, and a plot's chunk is not one of the world's file.
            return;
        }
        var box = ship.boundingBox();
        double across = new Vector3d(box.maxX() - box.minX(), box.maxY() - box.minY(), box.maxZ() - box.minZ()).length();
        around(target.getX(), target.getZ(), across, due(level).chunks);
    }

    /** Adds the chunks within {@code reach} blocks of a place: no more than {@link #MOST}, and only the near ones for numbers that are none. */
    private static void around(double x, double z, double reach, Set<ChunkPos> chunks) {
        if (!Double.isFinite(x) || !Double.isFinite(z)) {
            return;
        }
        int blocks = Double.isFinite(reach) ? (int) Math.max(NEAR, Math.min(MOST, Math.ceil(reach))) : NEAR;
        BlockPos at = BlockPos.containing(x, 0, z);
        ChunkPos.rangeClosed(new ChunkPos(at.offset(-blocks, 0, -blocks)), new ChunkPos(at.offset(blocks, 0, blocks))).forEach(chunks::add);
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        List<ServerLevel> levels = new ArrayList<>();
        boolean held = false;
        Integer last = WRITTEN.get(server);
        // Nothing written yet: it counts from the start.
        boolean roll = server.getTickCount() - (last == null ? 0 : last) >= ROLL;
        for (ServerLevel level : server.getAllLevels()) {
            Due due = due(level);
            if (due.waits() || roll && (due.stowed || hasShip(level))) {
                levels.add(level);
                held |= level.noSave();
            }
        }
        // With saving off (a backup is being copied, /save-off) it waits.
        if (levels.isEmpty() || held || last != null && server.getTickCount() - last < GAP) {
            return;
        }
        // A player's file is written with all that was in their reach: their level's entities too, ships or not.
        server.getPlayerList().getPlayers().stream().map(ServerPlayer::serverLevel).filter(level -> !levels.contains(level)).distinct().toList()
                .forEach(levels::add);
        boolean ready = true;
        for (ServerLevel level : levels) {
            Due due = DUE.get(level);
            for (Set<ChunkPos> chunks : List.of(WorldWrites.plotChunks(level), due.chunks, due.left)) {
                ready &= WorldWrites.entitiesReady(level, chunks);
            }
        }
        if (!ready && server.getTickCount() - WAITING.computeIfAbsent(server, MinecraftServer::getTickCount) < ENTITY_WAIT) {
            return;
        }
        WAITING.remove(server);
        WRITTEN.put(server, server.getTickCount());
        String why = levels.stream().filter(level -> !DUE.get(level).why().isEmpty()).map(level -> level.dimension().location().getPath() + ": " + DUE.get(level).why())
                .collect(java.util.stream.Collectors.joining(" | "));
        long started = System.nanoTime();
        boolean done = false;
        // Without the ships on the disk no player's file: what was put aboard would be in neither.
        if (write(levels) && besidePlayers(server)) {
            done = true;
            levels.forEach(level -> DUE.get(level).written());
            Links.saveNow(server);
            // Who is aboard which ship, noted as the players were written (CrewAway.remember): in the overworld's data, which else goes to the
            // disk only every five minutes, so after a crash a passenger was in no ship's frame, or at a place on it minutes old.
            Links.saveLevelDataNow(server.overworld());
        }
        LATEST.addFirst(new Write(server.getTickCount(), why.isEmpty() ? "nothing new, the regular write" : why, System.nanoTime() - started, done));
        while (LATEST.size() > KEPT) {
            LATEST.removeLast();
        }
    }

    private static boolean hasShip(ServerLevel level) {
        var container = SubLevelContainer.getContainer(level);
        return container != null && container.getAllSubLevels().stream().anyMatch(ship -> ship instanceof ServerSubLevel server && !ship.isRemoved() && !isRock(server));
    }

    /** Writes the changed chunks with containers in the players' reach: their files would be ahead of what they put in a chest just now. */
    private static boolean besidePlayers(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            ServerLevel level = player.serverLevel();
            List<ChunkPos> chunks = ChunkPos.rangeClosed(player.chunkPosition(), 1).filter(pos -> {
                LevelChunk chunk = level.getChunkSource().getChunkNow(pos.x, pos.z);
                return chunk != null && chunk.isUnsaved() && !chunk.getBlockEntities().isEmpty();
            }).toList();
            if (!Ships.inPlots(level, player.blockPosition()) && !WorldWrites.unsaved(level, chunks)) {
                return false;
            }
        }
        return true;
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        // A ship waiting here holds its level, so a weak key alone would keep a closed world in memory.
        DUE.keySet().removeIf(level -> level.getServer() == event.getServer());
        WRITTEN.remove(event.getServer());
        WAITING.remove(event.getServer());
        LATEST.clear();
    }

    /** Writes each side only once the one that has the blocks now is on the disk; false when one was not, and all of it is due again. */
    private static boolean write(List<ServerLevel> levels) {
        // Through a portal: where the ship came to, before where it went from.
        levels.sort(Comparator.comparing(level -> DUE.get(level).gone));
        for (ServerLevel level : levels) {
            if (!WorldWrites.unsaved(level, DUE.get(level).chunks)) {
                return false;
            }
        }
        for (ServerLevel level : levels) {
            if (!WorldWrites.vessels(level)) {
                return false;
            }
            // Its crate is on the disk, or emptied: the flight that brought it would bring it again after a crash.
            RailgunFlights.dropSettled(level);
        }
        for (ServerLevel level : levels) {
            if (!WorldWrites.unsaved(level, DUE.get(level).left)) {
                return false;
            }
        }
        return true;
    }
}
