package com.voidreclaimer.ship;

import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.plot.LevelPlot;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniondc;
import org.joml.Vector3d;

/**
 * Finding a block's ship and its thrusters. A Sable ship (a sub-level) lives in its own plot of chunks far away in the
 * same dimension; a block inside the plot belongs to that ship, in the ship's own coordinates.
 */
public final class Ships {
    private Ships() {}

    /** The ship the block at {@code pos} is part of, or null when the block sits in the normal world. */
    @Nullable
    public static ServerSubLevel shipAt(ServerLevel level, BlockPos pos) {
        SubLevelContainer container = SubLevelContainer.getContainer((Level) level);
        if (container == null || !container.inBounds(pos)) {
            return null;
        }
        LevelPlot plot = container.getPlot(new ChunkPos(pos));
        SubLevel ship = plot == null ? null : plot.getSubLevel();
        return ship instanceof ServerSubLevel server && !server.isRemoved() ? server : null;
    }

    /** Sable's id for the ship the block at {@code pos} is part of, as our ship events name it, or null when the block sits in the normal world. */
    @Nullable
    public static java.util.UUID idAt(ServerLevel level, BlockPos pos) {
        ServerSubLevel ship = shipAt(level, pos);
        return ship == null ? null : ship.getUniqueId();
    }

    /** Whether {@code pos} lies in Sable's plot region at all (a ship's own coordinates), whether or not a ship is there. */
    public static boolean inPlots(Level level, BlockPos pos) {
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        return container != null && container.inBounds(pos);
    }

    /**
     * Whether the block at {@code pos} is in a removed ship's plot, which lingers for a while: its blocks are nowhere in the world, and Sable
     * refuses a block update there ("Cannot change blocks in nonexistent plot holder"), so nothing should send one.
     */
    public static boolean lingering(ServerLevel level, BlockPos pos) {
        return inPlots(level, pos) && shipAt(level, pos) == null;
    }

    /** The ship the block at {@code pos} is part of on either side, or null in the normal world. */
    @Nullable
    public static SubLevel shipAt(Level level, BlockPos pos) {
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null || !container.inBounds(pos)) {
            return null;
        }
        LevelPlot plot = container.getPlot(new ChunkPos(pos));
        SubLevel ship = plot == null ? null : plot.getSubLevel();
        // A removed ship's plot lingers for a while: its blocks are nowhere in the world any more.
        return ship instanceof ServerSubLevel server && server.isRemoved() ? null : ship;
    }

    /**
     * Whether a ship's solid hull is straight above {@code from}. Sky light and heightmaps cannot tell, since a ship's blocks are in
     * its plot, so only a ray finds them. A pane of glass lets the sun through, as it does in the world.
     */
    public static boolean hullOverhead(Level level, Vec3 from, Entity looker) {
        return hullOverhead(level, from, ClipContext.Block.COLLIDER, net.minecraft.world.phys.shapes.CollisionContext.of(looker));
    }

    /** The same for a block's sunlight, with no entity looking: whether a ship's solid hull is straight above {@code from}. */
    public static boolean hullOverhead(Level level, Vec3 from) {
        return hullOverhead(level, from, ClipContext.Block.COLLIDER, net.minecraft.world.phys.shapes.CollisionContext.empty());
    }

    /** How many of the world's own blocks the look for a hull goes past: a glass roof, a few panes, a grate. */
    private static final int HULL_LOOK_PASSES = 8;

    /**
     * The ray goes up to the first block. A block of the world's own (a glass roof over a panel) is not a hull and may let the sun
     * through, so the look goes on from its top, up to {@link #HULL_LOOK_PASSES} times: a hull above a world block shades as one above
     * open space does. A ship's block ends the look: it shades when it occludes.
     */
    private static boolean hullOverhead(Level level, Vec3 from, ClipContext.Block shape, net.minecraft.world.phys.shapes.CollisionContext context) {
        Vec3 top = new Vec3(from.x, level.getMaxBuildHeight(), from.z);
        Vec3 start = from;
        for (int pass = 0; pass < HULL_LOOK_PASSES && start.y < top.y; pass++) {
            BlockHitResult hit = level.clip(new ClipContext(start, top, shape, ClipContext.Fluid.NONE, context));
            if (hit.getType() != HitResult.Type.BLOCK) {
                return false;
            }
            if (shipAt(level, hit.getBlockPos()) != null) {
                return level.getBlockState(hit.getBlockPos()).canOcclude();
            }
            start = new Vec3(from.x, Math.max(start.y, hit.getBlockPos().getY() + 1.0) + 1.0E-3, from.z);
        }
        return false;
    }

    /** The ship's Helm whose place in the world is nearest {@code world}, or null: a ship's new plot says nothing about where a block lay in its old one. */
    @Nullable
    public static HelmBlockEntity helmNearest(ServerLevel level, ServerSubLevel ship, Vec3 world) {
        HelmBlockEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (BlockPos pos : blocksOf(level, ship)) {
            if (level.getBlockEntity(pos) instanceof HelmBlockEntity helm) {
                double distance = ship.logicalPose().transformPosition(Vec3.atCenterOf(pos)).distanceToSqr(world);
                if (distance < bestDistance) {
                    bestDistance = distance;
                    best = helm;
                }
            }
        }
        return best;
    }

    /**
     * Where the middle of {@code pos} is in the world, whether or not it is on a ship, or null in a ship's plot with no ship there (unloaded,
     * or gone). On either side: the client has its ships' poses too.
     */
    @Nullable
    public static Vec3 worldCentre(Level level, BlockPos pos) {
        return inWorld(level, pos, Vec3.atCenterOf(pos));
    }

    /** Where {@code local}, a point near the block at {@code pos} in its own coordinates, is in the world: see {@link #worldCentre}. */
    @Nullable
    public static Vec3 inWorld(Level level, BlockPos pos, Vec3 local) {
        SubLevel ship = shipAt(level, pos);
        if (ship != null) {
            return ship.logicalPose().transformPosition(local);
        }
        return inPlots(level, pos) ? null : local;
    }

    /** Where the ship's block entities are, in its own coordinates: not its plain blocks, see {@code StationAssembly.blocksOf}. */
    public static Iterable<BlockPos> blocksOf(ServerLevel level, ServerSubLevel ship) {
        List<BlockPos> out = new ArrayList<>();
        for (PlotChunkHolder holder : ship.getPlot().getLoadedChunks()) {
            LevelChunk chunk = holder.getChunk();
            if (chunk != null) {
                chunk.getBlockEntities().keySet().forEach(out::add);
            }
        }
        return out;
    }

    /** Every thruster block entity of {@code ship}. */
    public static List<ThrusterLike> thrustersOf(ServerLevel level, ServerSubLevel ship) {
        List<ThrusterLike> out = new ArrayList<>();
        for (BlockPos pos : blocksOf(level, ship)) {
            if (level.getBlockEntity(pos) instanceof ThrusterLike thruster) {
                out.add(thruster);
            }
        }
        return out;
    }

    public static List<GyroscopeBlockEntity> gyroscopesOf(ServerLevel level, ServerSubLevel ship) {
        List<GyroscopeBlockEntity> out = new ArrayList<>();
        for (BlockPos pos : blocksOf(level, ship)) {
            if (level.getBlockEntity(pos) instanceof GyroscopeBlockEntity gyroscope) {
                out.add(gyroscope);
            }
        }
        return out;
    }

    /** A unit vector along a block direction, as a JOML vector. */
    public static Vector3d unit(Direction direction) {
        return new Vector3d(direction.getStepX(), direction.getStepY(), direction.getStepZ());
    }

    /** The ship's rotation, ship frame to world. */
    public static Quaterniondc orientation(ServerSubLevel ship) {
        return ship.logicalPose().orientation();
    }
}
