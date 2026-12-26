package com.voidreclaimer.ship;

import dev.propulsionteam.propulsionsimulated.content.thruster.AbstractThrusterBlockEntity;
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

    /** Whether any ship's box touches {@code box} in the normal world; its hull need not. */
    public static boolean over(Level level, net.minecraft.world.phys.AABB box) {
        return touching(level, box) != null;
    }

    /** A ship whose box touches {@code box} in the normal world, or null. */
    @Nullable
    public static SubLevel touching(Level level, net.minecraft.world.phys.AABB box) {
        for (dev.ryanhcode.sable.companion.SubLevelAccess access : dev.ryanhcode.sable.companion.SableCompanion.INSTANCE.getAllIntersecting(level,
                new dev.ryanhcode.sable.companion.math.BoundingBox3d(box))) {
            if (access instanceof SubLevel ship && !ship.isRemoved()) {
                return ship;
            }
        }
        return null;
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

    /**
     * Whether the block at {@code pos} is in the plot of a ship that was removed, not only unloaded: the plot's slot still holds a removed
     * ship (the lingering window), or it is empty and Sable's occupancy bit for it is clear (freed). {@link #lingering} is true for an
     * unloaded ship's plot too, as Sable empties the slot on an unload and keeps only the occupancy bit; a reference that is deleted on
     * this (a HUD pin) must not be deleted when its ship merely went out of the loaded chunks. False outside the plots.
     */
    public static boolean removedPlot(ServerLevel level, BlockPos pos) {
        SubLevelContainer container = SubLevelContainer.getContainer((Level) level);
        if (container == null || !container.inBounds(pos)) {
            return false;
        }
        ChunkPos chunk = new ChunkPos(pos);
        int x = (chunk.x >> container.getLogPlotSize()) - container.getOrigin().x();
        int z = (chunk.z >> container.getLogPlotSize()) - container.getOrigin().y();
        SubLevel slot = container.getSubLevel(x, z);
        if (slot != null) {
            return slot instanceof ServerSubLevel server && server.isRemoved();
        }
        return !container.getOccupancy().get(container.getIndex(x, z));
    }

    /**
     * Whether ship {@code ship} is still the one at {@code pos}, on either side (the owner's answer {@code n1209n-idea-same-ship-at}). A
     * removed ship's plot is reused by the next ship made, so a place kept with a ship's id names another ship's block once that one is
     * gone: the Helm seat, the far-list row and the drone's link each read the bare lookup and met that. False for a null {@code ship}, a
     * place in the normal world and a removed ship's lingering plot. {@code SameShipAtLintTest} refuses the bare comparison elsewhere.
     */
    public static boolean sameShipAt(Level level, BlockPos pos, @Nullable java.util.UUID ship) {
        if (ship == null) {
            return false;
        }
        SubLevel now = shipAt(level, pos);
        return now != null && ship.equals(now.getUniqueId());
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
        return hullOverhead(level, from, ClipContext.Block.COLLIDER, net.minecraft.world.phys.shapes.CollisionContext.of(looker), null);
    }

    /** The same for a block's sunlight, with no entity looking: whether a ship's solid hull is straight above {@code from}. */
    public static boolean hullOverhead(Level level, Vec3 from) {
        return hullOverhead(level, from, (java.util.function.Consumer<String>) null);
    }

    /**
     * The same, saying each step of the look to {@code trace} as a line, for {@code debug sunlight} (a read-only debug aid, 2026-11-30,
     * idea n1130v-debug-sunlight-look); {@code null} says nothing. The look and its answer are the game's own.
     */
    public static boolean hullOverhead(Level level, Vec3 from, @Nullable java.util.function.Consumer<String> trace) {
        return hullOverhead(level, from, ClipContext.Block.COLLIDER, net.minecraft.world.phys.shapes.CollisionContext.empty(), trace);
    }

    /** How many of the world's own blocks the look for a hull goes past: a glass roof, a few panes, a grate. */
    private static final int HULL_LOOK_PASSES = 8;

    /**
     * The ray goes up to the first block. A block of the world's own (a glass roof over a panel) is not a hull and may let the sun
     * through, so the look goes on from its top, up to {@link #HULL_LOOK_PASSES} times: a hull above a world block shades as one above
     * open space does. A ship's block that occludes is a hull and shades; one that doesn't (the ship's own glass) lets the sun through
     * too, so the look walks on through the ship's blocks from where the ray leaves it ({@link #pastShipGlass}), to a deck over it, and
     * on to the world above and another ship (2026-11-28: it ended the look at the first block of a ship). After the last block it goes
     * past it looks once more, so a hull over eight of them still shades (2026-11-30: it stopped after the eighth, so it went past seven).
     */
    private static boolean hullOverhead(Level level, Vec3 from, ClipContext.Block shape, net.minecraft.world.phys.shapes.CollisionContext context,
                                        @Nullable java.util.function.Consumer<String> trace) {
        Vec3 top = new Vec3(from.x, level.getMaxBuildHeight(), from.z);
        // debug sunlight's trace keeps the whole look, step by step; the answer is the same either way. Its first line says whether the
        // quick check alone answers, as it does for the game (idea n1201d-debug-sunlight-says-quick).
        if (trace == null) {
            if (!mayMeetShip(level, from, top)) {
                return false;
            }
        } else {
            trace.accept(mayMeetShip(level, from, top) ? "A ship's bounds cross the column: the game walks the look"
                    : "No ship's bounds cross the column: open sky (the game's quick check answers; the look below is walked for this readout)");
        }
        Vec3 start = from;
        for (int passed = 0; passed <= HULL_LOOK_PASSES && start.y < top.y; passed++) {
            int look = passed + 1;
            // A clip tests its ray's start nudged a thousandth of the ray's length on (VoxelShape.clip), nearly two blocks for a look from low
            // in deep space to its top, so the long look misses the block it starts in: one stacked straight on the last it went past, or one
            // resting on the block under the look. A one-block look first meets that block (2026-11-30, L108: stacked blocks counted as half).
            Vec3 near = new Vec3(from.x, Math.min(top.y, start.y + 1.0), from.z);
            BlockHitResult hit = level.clip(new ClipContext(start, near, shape, ClipContext.Fluid.NONE, context));
            if (hit.getType() != HitResult.Type.BLOCK) {
                hit = level.clip(new ClipContext(start, top, shape, ClipContext.Fluid.NONE, context));
            }
            if (hit.getType() != HitResult.Type.BLOCK) {
                if (trace != null) {
                    trace.accept("Look " + look + " met nothing up to the top, y " + (int) top.y + ": open sky");
                }
                return false;
            }
            String block = trace == null ? "" : net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(hit.getBlockPos()).getBlock()).toString();
            SubLevel ship = shipAt(level, hit.getBlockPos());
            if (ship != null) {
                String name = trace == null || ship.getName() == null ? "a ship" : ship.getName();
                double past = pastShipGlass(level, ship, hit.getBlockPos(), start, top);
                if (past == HULL) {
                    if (trace != null) {
                        trace.accept("Look " + look + " met " + name + "'s " + block + ": its hull (a block that shuts out light, or more than "
                                + SHIP_GLASS_STEPS + " of its glass in a row), so the sun is shut out");
                    }
                    return true;
                }
                if (!(past > start.y)) {
                    if (trace != null) {
                        trace.accept("Look " + look + " met " + name + "'s " + block + ", but the ray misses it: open sky");
                    }
                    return false;
                }
                if (trace != null) {
                    trace.accept(String.format(java.util.Locale.ROOT, "Look %d met %s's %s: its glass, out at y %.2f (%s)",
                            look, name, block, past, gonePast(look)));
                }
                start = new Vec3(from.x, past + 1.0E-3, from.z);
                continue;
            }
            if (trace != null) {
                trace.accept("Look " + look + " met the world's " + block + " at y " + hit.getBlockPos().getY() + ": not a hull (" + gonePast(look) + ")");
            }
            start = new Vec3(from.x, Math.max(start.y, hit.getBlockPos().getY() + 1.0) + 1.0E-3, from.z);
        }
        if (trace != null) {
            trace.accept(start.y < top.y ? "The look stops: a hull over more than " + HULL_LOOK_PASSES + " blocks is not seen, so open sky"
                    : "The look reached the top, y " + (int) top.y + ": open sky");
        }
        return false;
    }

    /**
     * Whether a look up the column from {@code from} to {@code top} could meet a ship's block at all; when it could not, {@link #hullOverhead}
     * says no without looking. Only a ship's block makes it say yes (the world's own blocks are in the sky light already), and Sable clips
     * a ray against a ship only when the ship's bounds meet the ray's box ({@code BlockGetterMixin.clip}, asking this same query). Every
     * look lies inside this column, so with no ship's bounds in it none of them can meet one: the walk of some 2,000 cells to the build
     * top that each open-sky look cost is not made (2026-12-01, {@code sunlight-ray-to-build-top}). A column in Sable's plots is always
     * looked at, since there a clip meets the ship's blocks in the plot itself.
     */
    private static boolean mayMeetShip(Level level, Vec3 from, Vec3 top) {
        if (!(from.y < top.y) || inPlots(level, BlockPos.containing(from))) {
            return true;
        }
        return dev.ryanhcode.sable.companion.SableCompanion.INSTANCE
                .getAllIntersecting(level, new dev.ryanhcode.sable.companion.math.BoundingBox3d(from, top)).iterator().hasNext();
    }

    /** How the {@code look}th block met stands against {@link #HULL_LOOK_PASSES}, for {@code debug sunlight}. */
    private static String gonePast(int look) {
        return look <= HULL_LOOK_PASSES ? "the look goes on past it, " + look + " of " + HULL_LOOK_PASSES
                : "one more than the " + HULL_LOOK_PASSES + " the look goes past";
    }

    /** What {@link #pastShipGlass} gives for a ray that met the ship's hull. */
    private static final double HULL = Double.POSITIVE_INFINITY;

    /** How many of a ship's blocks one look walks through, glass after glass: more counts as a hull as far as the sun is concerned. */
    private static final int SHIP_GLASS_STEPS = 16;

    /**
     * The look for a hull met {@code first}, a block of {@code ship}: it walks on along the ray from {@code start} to {@code top} through the
     * ship's own blocks, one after another, in the ship's coordinates. One that occludes is the ship's hull ({@link #HULL}); otherwise the
     * world height at which the ray comes out into open air, from where the look goes on; NaN when the ray misses the block it met. A look
     * that starts inside a block does not meet that block, so the block straight after another is read here, not by the next look.
     */
    private static double pastShipGlass(Level level, SubLevel ship, BlockPos first, Vec3 start, Vec3 top) {
        dev.ryanhcode.sable.companion.math.Pose3dc pose = ship.logicalPose();
        Vec3 a = pose.transformPositionInverse(start);
        Vec3 b = pose.transformPositionInverse(top);
        BlockPos at = first;
        for (int step = 0; step < SHIP_GLASS_STEPS; step++) {
            if (level.getBlockState(at).canOcclude()) {
                return HULL;
            }
            double far = leavesCube(a.x, b.x, at.getX(), a.y, b.y, at.getY(), a.z, b.z, at.getZ());
            if (Double.isNaN(far)) {
                return Double.NaN;
            }
            double beyond = Math.min(1.0, far + 1.0E-6);
            BlockPos next = BlockPos.containing(a.x + (b.x - a.x) * beyond, a.y + (b.y - a.y) * beyond, a.z + (b.z - a.z) * beyond);
            if (next.equals(at) || level.getBlockState(next).isAir()) {
                return start.y + (top.y - start.y) * far;
            }
            at = next;
        }
        return HULL;
    }

    /**
     * Where along the segment from {@code (ax, ay, az)} to {@code (bx, by, bz)}, from 0 to 1, it leaves the unit cube whose least corner is
     * {@code (cx, cy, cz)}; NaN when it never is in the cube. Pure, for a unit test.
     */
    static double leavesCube(double ax, double bx, double cx, double ay, double by, double cy, double az, double bz, double cz) {
        double near = 0.0;
        double far = 1.0;
        double[][] axes = {{ax, bx, cx}, {ay, by, cy}, {az, bz, cz}};
        for (double[] axis : axes) {
            double d = axis[1] - axis[0];
            if (Math.abs(d) < 1.0E-12) {
                if (axis[0] < axis[2] || axis[0] > axis[2] + 1.0) {
                    return Double.NaN;
                }
                continue;
            }
            double t0 = (axis[2] - axis[0]) / d;
            double t1 = (axis[2] + 1.0 - axis[0]) / d;
            near = Math.max(near, Math.min(t0, t1));
            far = Math.min(far, Math.max(t0, t1));
        }
        return near <= far ? far : Double.NaN;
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

    /** The chair of the kind {@code chair} on {@code ship} nearest to {@code world}: a Crew Station, a Bunk, or a Helm as {@link #helmNearest} finds it. Null with none. */
    @Nullable
    public static BlockPos chairNearest(ServerLevel level, ServerSubLevel ship, Vec3 world, Class<? extends ShipChair> chair) {
        if (chair == HelmBlockEntity.class) {
            HelmBlockEntity helm = helmNearest(level, ship, world);
            return helm == null ? null : helm.getBlockPos();
        }
        return entitiesOf(level, ship).stream().filter(chair::isInstance).map(net.minecraft.world.level.block.entity.BlockEntity::getBlockPos)
                .min(java.util.Comparator.comparingDouble(pos -> ship.logicalPose().transformPosition(Vec3.atCenterOf(pos)).distanceToSqr(world))).orElse(null);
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

    /**
     * The ship's block entities, in the order {@link #blocksOf} gives their places: at each place, what {@code level.getBlockEntity} finds
     * there. Read from the chunks' own maps instead of looked up place by place, unless a chunk still lists one that was removed: that
     * lookup then takes it off the map and makes the block's new one, so the walk is made by place, as it always was. Server thread only,
     * as that lookup is.
     */
    public static List<BlockEntity> entitiesOf(ServerLevel level, ServerSubLevel ship) {
        int count = 0;
        for (PlotChunkHolder holder : ship.getPlot().getLoadedChunks()) {
            LevelChunk chunk = holder.getChunk();
            if (chunk != null) {
                count += chunk.getBlockEntities().size();
            }
        }
        List<BlockEntity> out = new ArrayList<>(count);
        for (PlotChunkHolder holder : ship.getPlot().getLoadedChunks()) {
            LevelChunk chunk = holder.getChunk();
            if (chunk != null) {
                for (BlockEntity entity : chunk.getBlockEntities().values()) {
                    if (entity.isRemoved()) {
                        return byPlace(level, ship);
                    }
                    out.add(entity);
                }
            }
        }
        return out;
    }

    /** {@link #entitiesOf} by place: each place's block entity looked up. */
    private static List<BlockEntity> byPlace(ServerLevel level, ServerSubLevel ship) {
        List<BlockEntity> out = new ArrayList<>();
        for (BlockPos pos : blocksOf(level, ship)) {
            BlockEntity entity = level.getBlockEntity(pos);
            if (entity != null) {
                out.add(entity);
            }
        }
        return out;
    }

    /**
     * What a Helm flies with on a ship: what {@link #thrustersOf} and {@link #gyroscopesOf} find, and the Create Propulsion thrusters that
     * push ({@link PropulsionThrusters#pushes}), each in the order {@link #blocksOf} gives their places.
     */
    public record Parts(List<ThrusterLike> thrusters, List<AbstractThrusterBlockEntity> propulsion, List<GyroscopeBlockEntity> gyroscopes) {}

    /**
     * The ship's {@link Parts}, from one walk through its block entities ({@link #entitiesOf}). A Helm in flight walked the ship by place
     * three times a tick for them (the 2026-12-01 perf sweep): on a hull of thousands of plates, lights and batteries that was most of its
     * tick. Server thread only.
     */
    public static Parts partsOf(ServerLevel level, ServerSubLevel ship) {
        Parts parts = new Parts(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        for (BlockEntity entity : entitiesOf(level, ship)) {
            if (entity instanceof ThrusterLike thruster) {
                parts.thrusters().add(thruster);
            }
            if (entity instanceof AbstractThrusterBlockEntity other && PropulsionThrusters.pushes(other)) {
                parts.propulsion().add(other);
            }
            if (entity instanceof GyroscopeBlockEntity gyroscope) {
                parts.gyroscopes().add(gyroscope);
            }
        }
        return parts;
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
