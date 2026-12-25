package com.voidreclaimer.control;

import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Where the blocks with an id ({@link BlockIdentity}) of each ship that was set down came to lie (pin-set-down). A reference to one (a
 * HUD pin, a far-list row) that was not read while its ship flew, as its player was off the server, has a world point too far from where the
 * ship was set down for {@link BlockFinder} to search; by this it is taken to the block's exact new place first ({@link #landed}).
 *
 * <p>Noted as Simulated lays a ship's blocks down ({@code mixin/ShipSetDownMixin}): a station set down, a ship docked, a Physics Assembler's
 * or a Swivel Bearing's. A ship that unloads or is removed is not set down and is never noted. Kept by the block's id and its place in the
 * old plot together, as a plot is used again by the next ship, and a copy may hold the same id. Saved with the
 * level ({@link SetDownMoves}). Loads nothing. Server thread only.
 */
public final class SetDowns {
    private SetDowns() {}

    /** {@code ship} is about to be set down, the block at {@code from} of it to lie at {@code to}, the rest round it turned by {@code rotation}. */
    public static void note(ServerLevel level, ServerSubLevel ship, BlockPos from, BlockPos to, Rotation rotation) {
        var transform = new SubLevelAssemblyHelper.AssemblyTransform(from, to, rotation.ordinal(), rotation, level);
        for (BlockEntity entity : Ships.entitiesOf(level, ship)) {
            BlockIdentity.existing(entity).ifPresent(id -> note(level, id, entity.getBlockPos(), transform.apply(entity.getBlockPos())));
        }
    }

    /** The block {@code id} that was at {@code was}, in a ship's plot, lies at {@code now}. */
    public static void note(ServerLevel level, UUID id, BlockPos was, BlockPos now) {
        SetDownMoves.of(level).put(id, was, now);
    }

    /**
     * Where the block {@code id}, last known at {@code place} in a ship's plot, lies since that ship was set down; null when nothing says so,
     * or when it is at {@code place} (assembled again, into the same plot). The plot of a ship that is not loaded now may be that one again,
     * so there it says a place only where the block is seen to stand. The place it gives may be in a chunk not loaded now.
     */
    @Nullable
    public static BlockPos landed(ServerLevel level, UUID id, BlockPos place) {
        SetDownMoves moves = SetDownMoves.existing(level);
        BlockPos now = moves == null ? null : moves.follow(id, place);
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
}
