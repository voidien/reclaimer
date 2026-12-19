package com.voidreclaimer.debug;

import com.voidreclaimer.Config;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.motion.ShipCatchUp;
import com.voidreclaimer.ship.motion.ShipSweeper;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/**
 * {@code /void_reclaimer debug bay hold [margin]} (the owner's Build it on n1218k-idea-bay-test-box): builds a Repair Bay's box round a
 * vessel where it is now, its frame on the box's twelve edges {@code margin} blocks clear of the hull and the bay on the edge at the box's
 * least x and z, one block up, so checking the hold takes one command instead of minutes of building. It builds all or nothing: a side
 * past {@code repairBay.maxSide}, an edge place not loaded, or one holding a block that is no frame (or the bay) refuses, and says where.
 */
public final class BayTestBox {
    /** Blocks of air kept between the hull's box and the frame when no margin is given. */
    public static final int MARGIN = 2;

    private BayTestBox() {}

    /** What was built, or why nothing was: {@code bay} is null when it refused. */
    public record Built(BlockPos min, BlockPos max, BlockPos bay, String said) {}

    /** The box {@code margin} blocks clear of {@code hull} on every side, the frame outside it: its least and greatest corner. */
    public static BlockPos[] corners(AABB hull, int margin) {
        BlockPos min = new BlockPos(Mth.floor(hull.minX) - margin - 1, Mth.floor(hull.minY) - margin - 1, Mth.floor(hull.minZ) - margin - 1);
        BlockPos max = new BlockPos(Mth.ceil(hull.maxX) + margin, Mth.ceil(hull.maxY) + margin, Mth.ceil(hull.maxZ) + margin);
        return new BlockPos[] {min, max};
    }

    /** Every place on the twelve edges of the box {@code min..max}, each once. */
    static Set<BlockPos> edges(BlockPos min, BlockPos max) {
        Set<BlockPos> edges = new LinkedHashSet<>();
        for (int a : new int[] {min.getY(), max.getY()}) {
            for (int b : new int[] {min.getZ(), max.getZ()}) {
                for (int x = min.getX(); x <= max.getX(); x++) {
                    edges.add(new BlockPos(x, a, b));
                }
            }
        }
        for (int a : new int[] {min.getX(), max.getX()}) {
            for (int b : new int[] {min.getZ(), max.getZ()}) {
                for (int y = min.getY(); y <= max.getY(); y++) {
                    edges.add(new BlockPos(a, y, b));
                }
            }
        }
        for (int a : new int[] {min.getX(), max.getX()}) {
            for (int b : new int[] {min.getY(), max.getY()}) {
                for (int z = min.getZ(); z <= max.getZ(); z++) {
                    edges.add(new BlockPos(a, b, z));
                }
            }
        }
        return edges;
    }

    /** Builds the box round {@code ship}, or refuses with nothing built. */
    public static Built build(ServerLevel level, ServerSubLevel ship, int margin) {
        String name = ShipSweeper.name(ship);
        BlockPos[] corners = corners(ShipCatchUp.box(ship), margin);
        BlockPos min = corners[0], max = corners[1];
        int most = Config.REPAIR_BAY_MAX_SIDE.get();
        int widest = Math.max(max.getX() - min.getX(), Math.max(max.getY() - min.getY(), max.getZ() - min.getZ())) + 1;
        if (widest > most) {
            return new Built(min, max, null, "No box built round " + name + ": a side would be " + widest + " blocks, past the bay's most, " + most
                    + " (config repairBay.maxSide); a smaller margin may fit.");
        }
        BlockPos bay = min.above();
        Set<BlockPos> edges = edges(min, max);
        for (BlockPos pos : edges) {
            if (!level.isLoaded(pos)) {
                return new Built(min, max, null, "No box built round " + name + ": " + pos.toShortString() + " on its edge is not loaded.");
            }
            var state = level.getBlockState(pos);
            if (!state.isAir() && !state.is(ModBlocks.REPAIR_BAY_FRAME.get()) && !(pos.equals(bay) && state.is(ModBlocks.REPAIR_BAY.get()))) {
                return new Built(min, max, null, "No box built round " + name + ": " + pos.toShortString() + " on its edge holds "
                        + state.getBlock().getName().getString() + "; clear it, or give another margin.");
            }
        }
        List<BlockPos> placed = new ArrayList<>();
        for (BlockPos pos : edges) {
            if (!pos.equals(bay) && !level.getBlockState(pos).is(ModBlocks.REPAIR_BAY_FRAME.get())) {
                level.setBlock(pos, ModBlocks.REPAIR_BAY_FRAME.get().defaultBlockState(), 3);
                placed.add(pos);
            }
        }
        if (!level.getBlockState(bay).is(ModBlocks.REPAIR_BAY.get())) {
            level.setBlock(bay, ModBlocks.REPAIR_BAY.get().defaultBlockState(), 3);
        }
        return new Built(min, max, bay, "Built a Repair Bay box round " + name + ": " + min.toShortString() + " to " + max.toShortString() + " ("
                + (max.getX() - min.getX() + 1) + " x " + (max.getY() - min.getY() + 1) + " x " + (max.getZ() - min.getZ() + 1) + ", "
                + placed.size() + " frame blocks placed), the bay at " + bay.toShortString()
                + ". It forms on its next tick and holds the vessel; give it energy and stock to repair (debug bay reads it).");
    }
}
