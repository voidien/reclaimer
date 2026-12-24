package com.voidreclaimer.station;

import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * A block entity that holds another vessel as blocks of its own ship: the Docking Clamp and the Hangar Cradle. All that a docked vessel keeps
 * (its name and number, its pilot, its links, what it holds in turn) is {@link DockedShip}'s, and whoever asks what a ship has docked
 * asks for this, never for one of the two blocks.
 */
public interface DockHolder {
    /** What it holds; never null, empty when it holds nothing. */
    DockedShip dockedShip();

    /** The vessel it holds came ({@code holds}), or is gone with nothing let go: its last block was mined away. */
    void dockedChanged(boolean holds);

    /** The holder whose docked vessel has the block at {@code pos}, or null when none does: any aboard the ship that block is on. */
    @Nullable
    static DockHolder holding(ServerLevel level, BlockPos pos) {
        ServerSubLevel ship = Ships.shipAt(level, pos);
        if (ship != null) {
            for (BlockEntity entity : Ships.entitiesOf(level, ship)) {
                if (entity instanceof DockHolder holder && holder.dockedShip().holds(pos)) {
                    return holder;
                }
            }
        }
        return null;
    }

    /** The holders loaded in {@code level} that hold a vessel. */
    static List<DockedShip> loaded(ServerLevel level) {
        return DockedShip.loaded(level);
    }
}
