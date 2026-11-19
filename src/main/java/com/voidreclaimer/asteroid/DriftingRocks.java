package com.voidreclaimer.asteroid;

import com.voidreclaimer.Config;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.space.NaturalFields;
import com.voidreclaimer.space.NaturalGravity;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/**
 * Small asteroids that drift (build order step 8; the Drifting Asteroids Calls page, answered as recommended on 2026-11-19,
 * https://claude.ai/artifact/5uawkWR2hjKdQvwjxPVWfx). A small rock of the world (3 to 8 blocks in radius) is lifted whole into a ship of
 * its own, named {@link #NAME}, and pushed off at {@link #SLOWEST} to {@link #FASTEST} blocks a second in a random direction, tumbling at
 * up to {@link #MOST_TUMBLE}. From then on it is an ordinary ship: saved where it drifted, crashing and wearing by the ships' rules, put
 * away with its chunk when no one is near.
 *
 * <p>Plan PR 1, "measure first": the lift, {@code debug drift} to lift rocks by hand, and {@code DriftingRockBench}. Which rocks lift by
 * themselves, and when (one in four, on a player's first approach, at most 12 round a player, none near the spawn), comes next.
 */
public final class DriftingRocks {
    /** The name a drifting rock goes by, as a ship. */
    public static final String NAME = "void_reclaimer:drifting_rock";
    /** The slowest and fastest push, in blocks a second. */
    public static final double SLOWEST = 0.2;
    public static final double FASTEST = 1.0;
    /** The fastest tumble, in radians a second: one turn a minute. */
    public static final double MOST_TUMBLE = 2.0 * Math.PI / 60.0;

    private DriftingRocks() {}

    /** A push and a tumble: the velocity in blocks a second and the spin in radians a second, along the world's axes. */
    public record Motion(Vector3d velocity, Vector3d spin) {}

    /** The blocks of {@code body} as the generator placed them ({@link AsteroidChunkGenerator#fillAsteroids}): every block whose middle it holds. */
    public static List<BlockPos> blocksOf(AsteroidBody body) {
        List<BlockPos> out = new ArrayList<>();
        double extent = body.maxExtent();
        Vec3 c = body.center();
        for (int x = Mth.floor(c.x - extent); x <= Mth.ceil(c.x + extent); x++) {
            for (int y = Mth.floor(c.y - extent); y <= Mth.ceil(c.y + extent); y++) {
                for (int z = Mth.floor(c.z - extent); z <= Mth.ceil(c.z + extent); z++) {
                    if (body.contains(x + 0.5, y + 0.5, z + 0.5)) {
                        out.add(new BlockPos(x, y, z));
                    }
                }
            }
        }
        return out;
    }

    /**
     * Whether {@code body}'s rock is as the generator left it, so it may lift: its chunks loaded, every block of it still a block that may
     * drift ({@link ModBlocks#DRIFTING_ROCK}), and nothing within a block of it but air and what drifts along on it
     * ({@link ModBlocks#DRIFTS_ALONG}, such as the snow that settles on rocks high in deep space). A rock someone has started to mine or
     * build on stays where it is (the page's row {@code n1119g-drift-when}).
     */
    public static boolean untouched(Level level, AsteroidBody body, List<BlockPos> blocks) {
        if (blocks.isEmpty()) {
            return false;
        }
        Set<BlockPos> rock = new HashSet<>(blocks);
        double extent = body.maxExtent();
        Vec3 c = body.center();
        BlockPos from = BlockPos.containing(c.x - extent - 1, c.y - extent - 1, c.z - extent - 1);
        BlockPos to = BlockPos.containing(c.x + extent + 1, c.y + extent + 1, c.z + extent + 1);
        if (!level.hasChunksAt(from, to)) {
            return false;
        }
        for (BlockPos pos : BlockPos.betweenClosed(from, to)) {
            var state = level.getBlockState(pos);
            if (rock.contains(pos) ? !state.is(ModBlocks.DRIFTING_ROCK) : !state.isAir() && !restsOn(state, pos, rock)) {
                return false;
            }
        }
        return true;
    }

    /** Whether {@code state} at {@code pos}, beside a rock of the blocks {@code rock}, drifts along with it: one of {@link ModBlocks#DRIFTS_ALONG} touching a face of it. */
    static boolean restsOn(BlockState state, BlockPos pos, Set<BlockPos> rock) {
        if (!state.is(ModBlocks.DRIFTS_ALONG)) {
            return false;
        }
        for (Direction side : Direction.values()) {
            if (rock.contains(pos.relative(side))) {
                return true;
            }
        }
        return false;
    }

    /** The blocks of {@link ModBlocks#DRIFTS_ALONG} touching a face of the rock {@code blocks} in {@code level}, which lift with it. */
    public static List<BlockPos> along(Level level, List<BlockPos> blocks) {
        Set<BlockPos> rock = new HashSet<>(blocks);
        Set<BlockPos> out = new java.util.LinkedHashSet<>();
        for (BlockPos pos : blocks) {
            for (Direction side : Direction.values()) {
                BlockPos next = pos.relative(side);
                if (!rock.contains(next) && level.getBlockState(next).is(ModBlocks.DRIFTS_ALONG)) {
                    out.add(next);
                }
            }
        }
        return new ArrayList<>(out);
    }

    /**
     * Whether {@code body} may ever drift by {@code rules}: not a rock big enough to pull, whose field (and Dense Core) stays where it was
     * generated ({@link NaturalGravity#field}).
     */
    public static boolean mayDrift(AsteroidBody body, NaturalGravity.Rules rules) {
        return NaturalGravity.field(body, rules) == null;
    }

    /** A push of {@link #SLOWEST} to {@link #FASTEST} blocks a second and a tumble of up to {@link #MOST_TUMBLE}, each about a random way. */
    public static Motion motion(RandomSource random) {
        double speed = Mth.lerp(random.nextDouble(), SLOWEST, FASTEST);
        double tumble = random.nextDouble() * MOST_TUMBLE;
        return new Motion(direction(random).mul(speed), direction(random).mul(tumble));
    }

    private static Vector3d direction(RandomSource random) {
        double y = random.nextDouble() * 2.0 - 1.0;
        double angle = random.nextDouble() * Math.PI * 2.0;
        double ring = Math.sqrt(1.0 - y * y);
        return new Vector3d(ring * Math.cos(angle), y, ring * Math.sin(angle));
    }

    /**
     * Lifts {@code rock}, a rock of the world, into a ship of its own named {@link #NAME}, with what drifts along on it ({@link #along}),
     * and sets it moving by {@code motion}; null if Sable made no ship of them.
     */
    @Nullable
    public static ServerSubLevel lift(ServerLevel level, List<BlockPos> rock, Motion motion) {
        if (rock.isEmpty()) {
            return null;
        }
        List<BlockPos> blocks = new ArrayList<>(rock);
        blocks.addAll(along(level, rock));
        BlockPos min = blocks.get(0);
        BlockPos max = blocks.get(0);
        for (BlockPos pos : blocks) {
            min = BlockPos.min(min, pos);
            max = BlockPos.max(max, pos);
        }
        ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(level, blocks.get(0), blocks, new BoundingBox3i(min, max));
        if (ship == null) {
            return null;
        }
        ship.setName(NAME);
        RigidBodyHandle handle = RigidBodyHandle.of(ship);
        if (handle != null && handle.isValid()) {
            handle.addLinearAndAngularVelocity(motion.velocity(), motion.spin());
        }
        return ship;
    }

    /** The drifting rocks in {@code level} now. */
    public static List<ServerSubLevel> drifting(ServerLevel level) {
        List<ServerSubLevel> out = new ArrayList<>();
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container != null) {
            for (var sub : container.getAllSubLevels()) {
                if (sub instanceof ServerSubLevel ship && !ship.isRemoved() && NAME.equals(ship.getName())) {
                    out.add(ship);
                }
            }
        }
        return out;
    }

    /** The asteroids of {@code level}'s seed, as its generator places them ({@code AsteroidChunkGenerator}). */
    public static AsteroidField field(ServerLevel level) {
        Vec3 spawn = new Vec3(Config.SPAWN_X.get() + 0.5, Config.SPAWN_Y.get(), Config.SPAWN_Z.get() + 0.5);
        return new AsteroidField(level.getSeed(), spawn, AsteroidChunkGenerator.SPAWN_CLEARANCE);
    }

    /**
     * The small rocks of {@code field} that may drift by the natural gravity rules now ({@link #mayDrift}), whose middle is within
     * {@code range} blocks of {@code at} and inside {@code level}'s height, nearest first.
     */
    public static List<AsteroidBody> smallNear(AsteroidField field, Level level, Vec3 at, double range) {
        return smallNear(field, level.getMinBuildHeight(), level.getMaxBuildHeight(), at, range, NaturalFields.rules());
    }

    /**
     * The same by {@code rules}, between {@code minY} and below {@code maxY}: every small rock there for rules that are off. Pure, for
     * tests.
     */
    public static List<AsteroidBody> smallNear(AsteroidField field, int minY, int maxY, Vec3 at, double range, NaturalGravity.Rules rules) {
        List<AsteroidBody> out = new ArrayList<>();
        int cells = Mth.ceil(range / AsteroidField.CELL);
        int cx = Mth.floor(at.x / AsteroidField.CELL);
        int cy = Mth.floor(at.y / AsteroidField.CELL);
        int cz = Mth.floor(at.z / AsteroidField.CELL);
        for (int dx = -cells; dx <= cells; dx++) {
            for (int dy = -cells; dy <= cells; dy++) {
                for (int dz = -cells; dz <= cells; dz++) {
                    for (AsteroidBody body : field.bodiesIn(cx + dx, cy + dy, cz + dz)) {
                        if (body.size() == AsteroidBody.Size.SMALL && body.center().distanceTo(at) <= range
                                && Mth.floor(body.center().y - body.maxExtent()) >= minY && Mth.ceil(body.center().y + body.maxExtent()) < maxY
                                && mayDrift(body, rules)) {
                            out.add(body);
                        }
                    }
                }
            }
        }
        out.sort(Comparator.comparingDouble(body -> body.center().distanceToSqr(at)));
        return out;
    }

    /**
     * Why {@code body}'s rock may lift or may not, in one line for {@code debug drift why}: where it is and how many blocks, whether it
     * pulls (and so never drifts), whether its chunks are loaded, how many of its blocks are not rock that drifts and how many blocks round
     * it are neither air nor drifting along on it, each with the first found, and how many drift along. It reads as {@link #untouched}
     * does, with nothing changed.
     */
    public static String why(Level level, AsteroidBody body, NaturalGravity.Rules rules) {
        List<BlockPos> blocks = blocksOf(body);
        Vec3 c = body.center();
        String rock = String.format(java.util.Locale.ROOT, "rock at %.0f %.0f %.0f, %d blocks", c.x, c.y, c.z, blocks.size());
        if (blocks.isEmpty()) {
            return rock + ": no blocks";
        }
        if (!mayDrift(body, rules)) {
            return rock + ": it pulls, so it never drifts";
        }
        BlockPos low = BlockPos.containing(c.x - body.maxExtent() - 1, c.y - body.maxExtent() - 1, c.z - body.maxExtent() - 1);
        BlockPos high = BlockPos.containing(c.x + body.maxExtent() + 1, c.y + body.maxExtent() + 1, c.z + body.maxExtent() + 1);
        if (!level.hasChunksAt(low, high)) {
            return rock + ": not loaded";
        }
        Set<BlockPos> inRock = new HashSet<>(blocks);
        int notRock = 0;
        int notAir = 0;
        int along = 0;
        String firstNotRock = "";
        String firstNotAir = "";
        String firstAlong = "";
        for (BlockPos pos : BlockPos.betweenClosed(low, high)) {
            var state = level.getBlockState(pos);
            if (inRock.contains(pos)) {
                if (!state.is(ModBlocks.DRIFTING_ROCK) && notRock++ == 0) {
                    firstNotRock = first(state, pos);
                }
            } else if (restsOn(state, pos, inRock)) {
                if (along++ == 0) {
                    firstAlong = first(state, pos);
                }
            } else if (!state.isAir() && notAir++ == 0) {
                firstNotAir = first(state, pos);
            }
        }
        String carried = along == 0 ? "" : ", " + along + " blocks drift along on it" + firstAlong;
        if (notRock == 0 && notAir == 0) {
            return rock + ": untouched, it may lift" + carried;
        }
        return rock + ": " + notRock + " of its blocks not rock that drifts" + firstNotRock + ", " + notAir + " blocks round it not air" + firstNotAir + carried;
    }

    private static String first(BlockState state, BlockPos pos) {
        return " (first " + BuiltInRegistries.BLOCK.getKey(state.getBlock()) + " at " + pos.toShortString() + ")";
    }
}
