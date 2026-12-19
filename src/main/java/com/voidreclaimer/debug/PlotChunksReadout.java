package com.voidreclaimer.debug;

import com.voidreclaimer.ship.motion.ShipSweeper;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.LongPredicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

/**
 * {@code /void_reclaimer debug plot chunks [ship]} (the owner's Build it on n1218k-idea-plot-chunks): read only, each chunk of a vessel's
 * plot box and whether Sable keeps a holder for it, and whether the level has it loaded. Sable keeps a plot chunk only within two blocks of a
 * placed block, so an empty corner of an L-shaped vessel's box has no holder at all and is never loaded: a "whole vessel loaded" check that
 * walks the box counts it as unloaded for ever (the bay-work review found one). Any such check should ask the holders, as
 * {@code station.BayWork.plotLoaded} does; this shows which those are. Nothing is loaded for it.
 */
public final class PlotChunksReadout {
    /** A box wider or deeper than this many chunks is counted only, with no map. */
    static final int MAX_MAP = 32;

    private PlotChunksReadout() {}

    /** The readout's lines for {@code ship}. */
    public static List<String> lines(ServerLevel level, ServerSubLevel ship) {
        Set<Long> holders = new HashSet<>();
        for (PlotChunkHolder holder : ship.getPlot().getLoadedChunks()) {
            holders.add(holder.getPos().toLong());
        }
        BoundingBox3ic box = ship.getPlot().getBoundingBox();
        if (box == null) {
            return List.of("Plot of " + ShipSweeper.name(ship) + ": no block box (an empty vessel), " + holders.size() + " chunk holders");
        }
        return lines(ShipSweeper.name(ship), box.minX() >> 4, box.maxX() >> 4, box.minZ() >> 4, box.maxZ() >> 4, holders,
                at -> level.hasChunk(ChunkPos.getX(at), ChunkPos.getZ(at)));
    }

    /**
     * The lines for a vessel called {@code name} whose block box spans chunks {@code minX..maxX} by {@code minZ..maxZ}, Sable keeping a
     * holder for the chunks in {@code holders} (packed {@link ChunkPos#toLong}) and the level having loaded those {@code loaded} says.
     */
    public static List<String> lines(String name, int minX, int maxX, int minZ, int maxZ, Set<Long> holders, LongPredicate loaded) {
        int inBox = 0, held = 0, heldLoaded = 0;
        for (int z = minZ; z <= maxZ; z++) {
            for (int x = minX; x <= maxX; x++) {
                inBox++;
                long at = ChunkPos.asLong(x, z);
                if (holders.contains(at)) {
                    held++;
                    if (loaded.test(at)) {
                        heldLoaded++;
                    }
                }
            }
        }
        int outside = holders.size() - held;
        List<String> lines = new ArrayList<>();
        lines.add("Plot of " + name + ": its block box spans " + (maxX - minX + 1) + " x " + (maxZ - minZ + 1) + " chunks (" + minX + ".." + maxX
                + ", " + minZ + ".." + maxZ + "): " + held + " with a Sable holder (" + heldLoaded + " of them loaded), " + (inBox - held)
                + " with none (no block near, never loaded: a check of the whole vessel must skip them)"
                + (outside > 0 ? ", and " + outside + " holder" + (outside == 1 ? "" : "s") + " outside the box" : ""));
        if (maxX - minX + 1 > MAX_MAP || maxZ - minZ + 1 > MAX_MAP) {
            lines.add("  (no map: wider than " + MAX_MAP + " chunks)");
            return lines;
        }
        lines.add("  # held and loaded, h held but not loaded, . no holder; west to east, north row first");
        for (int z = minZ; z <= maxZ; z++) {
            StringBuilder row = new StringBuilder("  ");
            for (int x = minX; x <= maxX; x++) {
                long at = ChunkPos.asLong(x, z);
                row.append(!holders.contains(at) ? '.' : loaded.test(at) ? '#' : 'h');
            }
            lines.add(row.append("  z ").append(z).toString());
        }
        return lines;
    }
}
