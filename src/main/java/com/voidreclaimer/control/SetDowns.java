package com.voidreclaimer.control;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Where the blocks with an id ({@link BlockIdentity}) of each ship set down this session came to lie (pin-set-down). A reference to one (a
 * HUD pin, a far-list row) that was not read while its ship flew, as its player was off the server, has a world point too far from where the
 * ship was set down for {@link BlockFinder} to search; by this it is taken to the block's exact new place first ({@link #landed}).
 *
 * <p>Noted as Simulated lays a ship's blocks down ({@code mixin/ShipSetDownMixin}): a station set down, a ship docked, a Physics Assembler's
 * or a Swivel Bearing's. A ship that unloads or is removed is not set down and is never noted. Kept by the block's id and its place in the
 * old plot together, as a plot is used again by the next ship, and a copy may hold the same id. Not saved: a server that stops forgets it.
 * Loads nothing. Server thread only.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class SetDowns {
    /** Moves kept, the newest: only blocks something refers to have an id, so a session makes few. */
    static final int MOST = 4096;
    /** Moves followed one after the other: docked to a station, and that one set down. */
    static final int STEPS = 8;

    private static final Moves MOVES = new Moves();

    private SetDowns() {}

    /** The moves of blocks with ids, each from one place to the next; {@code level} is any key of a level. No game in it, so it is unit tested. */
    static final class Moves {
        private record From(Object level, UUID id, BlockPos place) {}

        private final Map<From, BlockPos> to = new LinkedHashMap<>();

        void put(Object level, UUID id, BlockPos was, BlockPos now) {
            From from = new From(level, id, was.immutable());
            to.remove(from);
            to.put(from, now.immutable());
            if (to.size() > MOST) {
                to.remove(to.keySet().iterator().next());
            }
        }

        /** Where the block {@code id} went from {@code place}, its later moves followed too; null when it was never noted there. */
        @Nullable
        BlockPos follow(Object level, UUID id, BlockPos place) {
            BlockPos at = null;
            BlockPos next = to.get(new From(level, id, place));
            for (int step = 0; next != null && step < STEPS; step++) {
                at = next;
                next = to.get(new From(level, id, at));
            }
            return at;
        }

        void clear() {
            to.clear();
        }
    }

    /** {@code ship} is about to be set down, the block at {@code from} of it to lie at {@code to}, the rest round it turned by {@code rotation}. */
    public static void note(ServerLevel level, ServerSubLevel ship, BlockPos from, BlockPos to, Rotation rotation) {
        var transform = new SubLevelAssemblyHelper.AssemblyTransform(from, to, rotation.ordinal(), rotation, level);
        for (BlockEntity entity : Ships.entitiesOf(level, ship)) {
            BlockIdentity.existing(entity).ifPresent(id -> note(level, id, entity.getBlockPos(), transform.apply(entity.getBlockPos())));
        }
    }

    /** The block {@code id} that was at {@code was}, in a ship's plot, lies at {@code now}. */
    public static void note(ServerLevel level, UUID id, BlockPos was, BlockPos now) {
        MOVES.put(level.dimension(), id, was, now);
    }

    /**
     * Where the block {@code id}, last known at {@code place} in a ship's plot, lies since that ship was set down; null when nothing says so,
     * or when it is at {@code place} (assembled again, into the same plot). The plot of a ship that is not loaded now may be that one again,
     * so there it says a place only where the block is seen to stand. The place it gives may be in a chunk not loaded now.
     */
    @Nullable
    public static BlockPos landed(ServerLevel level, UUID id, BlockPos place) {
        BlockPos now = MOVES.follow(level.dimension(), id, place);
        if (now == null || holds(level, id, place)) {
            return null;
        }
        boolean known = LoadedNow.loaded(level, place) || Ships.removedPlot(level, place);
        return known || holds(level, id, now) ? now : null;
    }

    private static boolean holds(ServerLevel level, UUID id, BlockPos place) {
        BlockEntity at = BlockFinder.loadedAt(level, place);
        return at != null && BlockIdentity.holds(at, id);
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        MOVES.clear();
    }
}
