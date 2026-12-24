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

/**
 * Puts a ship that was made, taken apart or carried to another level on the disk in the same tick. Sable writes ships only with the level, up
 * to five minutes later, while a chunk whose blocks went into the ship (or came out of it) is written at once or within ten seconds: a crash
 * between them lost the whole ship, or left it there twice. Whichever side has the blocks now goes first, so a crash between the writes
 * leaves them twice rather than nowhere. The players' files go last, for what they moved between their packs and the ships.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class ShipWrites {
    /** Ticks from one write to the next in a level: a ship breaking up makes many pieces, and each write writes every ship. */
    static final int GAP = 100;
    /** How far round a ship that went its blocks may lie, at least, in blocks: its bounds may be empty by then. */
    private static final int ROUND = 16;

    /** What a level has to write: ships Sable may never have written, and the chunks where one was set down. */
    private static final class Due {
        final Set<ServerSubLevel> made = new HashSet<>();
        final Set<ChunkPos> chunks = new HashSet<>();
        boolean gone;
        long notBefore;

        boolean waits() {
            // One that was loaded from the disk is there already; a rock's piece is not worth a write.
            made.removeIf(ship -> ship.getLastSerializationPointer() != null || !ship.isRemoved() && RockJoints.isRock(ship));
            return gone || !made.isEmpty();
        }
    }

    private static final Map<ServerLevel, Due> DUE = new WeakHashMap<>();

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
        var at = ship.logicalPose().position();
        var box = ship.boundingBox();
        ChunkPos from = new ChunkPos(BlockPos.containing(Math.min(box.minX(), at.x() - ROUND), 0, Math.min(box.minZ(), at.z() - ROUND)));
        ChunkPos to = new ChunkPos(BlockPos.containing(Math.max(box.maxX(), at.x() + ROUND), 0, Math.max(box.maxZ(), at.z() + ROUND)));
        ChunkPos.rangeClosed(from, to).forEach(due.chunks::add);
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        List<ServerLevel> levels = new ArrayList<>();
        for (ServerLevel level : server.getAllLevels()) {
            Due due = DUE.get(level);
            // With saving off (a backup is being copied, /save-off) it waits.
            if (due != null && !level.noSave() && due.waits() && level.getGameTime() >= due.notBefore) {
                levels.add(level);
            }
        }
        if (levels.isEmpty()) {
            return;
        }
        // Through a portal: where the ship came to, before where it went from.
        levels.sort(Comparator.comparing(level -> DUE.get(level).made.isEmpty()));
        for (ServerLevel level : levels) {
            Due due = DUE.get(level);
            boolean there = WorldWrites.unsaved(level, due.chunks);
            if (there && WorldWrites.vessels(level)) {
                due.made.clear();
                due.chunks.clear();
                due.gone = false;
            }
            due.notBefore = level.getGameTime() + GAP;
        }
        Links.saveNow(server);
    }
}
