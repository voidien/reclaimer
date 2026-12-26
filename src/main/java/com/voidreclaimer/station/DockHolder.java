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

    /** Every block that answers for this one: itself, or the whole pad it is part of. */
    default java.util.Collection<BlockPos> cells() {
        return List.of(dockedShip().holderPos());
    }

    /** The {@link #cells()} of the holder at {@code pos}; {@code pos} alone when it is gone, as a broken one is once its vessel is free. */
    static java.util.Collection<BlockPos> cells(ServerLevel level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof DockHolder holder ? holder.cells() : List.of(pos);
    }

    /** What a pipe at it fills: the tanks of the vessel it holds ({@link DockFill}). Turned round ({@link #unloads}) it empties them. */
    net.neoforged.neoforge.fluids.capability.IFluidHandler fluids();

    /** What a cable at its face {@code side}, or at none, charges: the batteries of the vessel it holds ({@link DockCharge}). Turned round it empties them. */
    net.neoforged.neoforge.energy.IEnergyStorage energy(@Nullable net.minecraft.core.Direction side);

    /** What goes across into the vessel it holds, or out of it, and how full that is; null when it holds none. Server only. */
    @Nullable
    DockFill.Reading filling();

    /** Whether a pipe may fill and a cable charge the vessel it holds, or empty it when turned round; a computer can stop it. */
    boolean fills();

    /** Allows or stops {@link #fills}: for this vessel and the next, until it is set again. */
    void setFills(boolean fills);

    /** Whether it is turned round: a pipe and a cable take out of the vessel it holds, and put nothing in. Known to a client too. */
    boolean unloads();

    /** Turns it so, or back: for this vessel and the next, until it is turned again. */
    void setUnloads(boolean unloads);

    /** Whether it is a hangar pad, which computers hear by events of its own. */
    default boolean isHangar() {
        return false;
    }

    /** Whether the Helms of the vessel it holds leave the thrusters alone: from a clamp's they fly the station with the vessel's own. */
    default boolean idlesHelms() {
        return false;
    }

    /**
     * The holder whose docked vessel has the block at {@code pos}, or null when none does: any aboard the ship that block is on. Of two, as when
     * the vessel it docked to has docked in its turn, the one that holds the fewer blocks: the vessel's own, not its host's.
     */
    @Nullable
    static DockHolder holding(ServerLevel level, BlockPos pos) {
        ServerSubLevel ship = Ships.shipAt(level, pos);
        DockHolder closest = null;
        if (ship != null) {
            for (BlockEntity entity : Ships.entitiesOf(level, ship)) {
                if (entity instanceof DockHolder holder && holder.dockedShip().holdsCloser(pos, closest)) {
                    closest = holder;
                }
            }
        }
        return closest;
    }

    /** The holders loaded in {@code level} that hold a vessel. */
    static List<DockedShip> loaded(ServerLevel level) {
        return DockedShip.loaded(level);
    }
}
