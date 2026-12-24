package com.voidreclaimer.link;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.asteroid.RockJoints;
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
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Vector3d;

/**
 * Puts a ship that was made, taken apart or carried to another level on the disk in the same tick. Sable writes ships only with the level, up
 * to five minutes later, while a chunk whose blocks went into the ship (or came out of it) is written at once or within ten seconds: a crash
 * between them lost the whole ship, or left it there twice. Whichever side has the blocks now goes first, so a crash between the writes
 * leaves them twice rather than nowhere: chunks a ship was set down in, then the ships, then the chunks one was made from. The players' files go
 * last, for what they moved between their packs and the ships.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class ShipWrites {
    /**
     * Ticks from one write to the next: a ship breaking up makes many pieces, and each write writes every ship. One gap for all levels, which
     * are then written together: with a gap each, a ship through a portal could be out of the one's file well before it is in the other's.
     */
    public static final int GAP = 100;
    /** How far round a ship the blocks it was made from or set down as may lie, in blocks: at least, and at most. */
    private static final int NEAR = 16, MOST = 256;

    /** What a level has to write: ships Sable may never have written, the chunks where one was set down and those one was made from. */
    private static final class Due {
        final Set<ServerSubLevel> made = new HashSet<>();
        /** Those of {@link #made} whose chunks are in {@link #left}: taken in the tick it was made, before it moves off. */
        final Set<ServerSubLevel> placed = new HashSet<>();
        final Set<ChunkPos> chunks = new HashSet<>();
        final Set<ChunkPos> left = new HashSet<>();
        boolean gone;

        boolean waits() {
            // One that was loaded from the disk is there already; a rock's piece is not worth a write.
            made.removeIf(ship -> ship.getLastSerializationPointer() != null || !ship.isRemoved() && RockJoints.isRock(ship));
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

        void written() {
            made.clear();
            placed.clear();
            chunks.clear();
            left.clear();
            gone = false;
        }
    }

    private static final Map<ServerLevel, Due> DUE = new WeakHashMap<>();
    /** The server tick of the last write. */
    private static final Map<MinecraftServer, Integer> WRITTEN = new WeakHashMap<>();

    private ShipWrites() {}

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
                        if (reason == SubLevelRemovalReason.REMOVED && ship instanceof ServerSubLevel gone) {
                            went(server, gone);
                        }
                    }
                });
            }
        });
    }

    private static Due due(ServerLevel level) {
        return DUE.computeIfAbsent(level, ignored -> new Due());
    }

    private static void went(ServerLevel level, ServerSubLevel ship) {
        Due due = due(level);
        due.made.remove(ship);
        if (RockJoints.isRock(ship)) {
            return;
        }
        due.gone = true;
    }

    /** A ship is about to be set down as blocks, its {@code anchor} onto {@code target}: read now, since with its blocks gone its bounds are nothing. */
    public static void setDown(ServerLevel level, SubLevel ship, BlockPos target) {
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
        for (ServerLevel level : server.getAllLevels()) {
            Due due = DUE.get(level);
            if (due != null && due.waits()) {
                levels.add(level);
                held |= level.noSave();
            }
        }
        Integer last = WRITTEN.get(server);
        // With saving off (a backup is being copied, /save-off) it waits.
        if (levels.isEmpty() || held || last != null && server.getTickCount() - last < GAP) {
            return;
        }
        WRITTEN.put(server, server.getTickCount());
        if (write(levels)) {
            levels.forEach(level -> DUE.get(level).written());
        }
        Links.saveNow(server);
    }

    /** Writes each side only once the one that has the blocks now is on the disk; false when one was not, and all of it is due again. */
    private static boolean write(List<ServerLevel> levels) {
        // Through a portal: where the ship came to, before where it went from.
        levels.sort(Comparator.comparing(level -> DUE.get(level).made.isEmpty()));
        for (ServerLevel level : levels) {
            if (!WorldWrites.unsaved(level, DUE.get(level).chunks)) {
                return false;
            }
        }
        for (ServerLevel level : levels) {
            if (!WorldWrites.vessels(level)) {
                return false;
            }
        }
        for (ServerLevel level : levels) {
            if (!WorldWrites.unsaved(level, DUE.get(level).left)) {
                return false;
            }
        }
        return true;
    }
}
