package com.voidreclaimer.ship;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.ShipCrashEvent;
import com.voidreclaimer.body.CrashRules;
import com.voidreclaimer.registry.ModBlocks;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.SubLevelAccess;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Vector3d;

/**
 * Ships breaking things. Each tick the server compares a ship's speed with the last tick's: a ship whose speed changed a lot all at once has
 * hit something, or been hit, so a light ship rammed by a heavy one counts as well as the heavy one that stopped. Only then does it look at
 * what: the hull's blocks that ran into the world's or another ship's, the weakest first, by the same rule as a body's crash, and past
 * {@code crash.morePast} more of them in step with the speed. A ship the sweep of fast ships stopped goes by how fast it closed, so a bounce
 * breaks no more than a dead stop. Nothing here
 * touches Sable's collision callbacks: one on every block turns off its collider culling, and changing a block inside the physics step can
 * hang the server.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class ShipCrash {
    /** How far past its own blocks a ship reaches into what it hit, in blocks. */
    private static final double REACH = 1.5;
    /** A ship with no mass on record counts as this. */
    public static final double NO_MASS = 10.0;
    private static final Map<UUID, Vector3d> LAST_SPEED = new HashMap<>();

    /** One block a hit could break. */
    private record Target(BlockPos pos, float hardness) {}

    private ShipCrash() {}

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (!Config.CRASH_BREAKS_BLOCKS.get()) {
            // Turned on again later, a speed kept from before would read as a sudden stop.
            LAST_SPEED.clear();
            return;
        }
        Set<UUID> here = new HashSet<>();
        for (ServerLevel level : event.getServer().getAllLevels()) {
            SubLevelContainer container = SubLevelContainer.getContainer(level);
            if (container == null) {
                continue;
            }
            // A copy: breaking a hull's blocks can change the ships there.
            for (ServerSubLevel ship : new ArrayList<>(container.getAllSubLevels())) {
                if (ship.isRemoved()) {
                    continue;
                }
                here.add(ship.getUniqueId());
                look(level, ship);
            }
        }
        LAST_SPEED.keySet().retainAll(here);
    }

    private static void look(ServerLevel level, ServerSubLevel ship) {
        RigidBodyHandle body = RigidBodyHandle.of(ship);
        if (body == null || !body.isValid()) {
            return;
        }
        Vector3d now = body.getLinearVelocity(new Vector3d());
        Vector3d before = LAST_SPEED.put(ship.getUniqueId(), now);
        if (before != null) {
            // Towards what it hit: where it was going for a ship that stopped, and back the way it came from for one that was hit.
            Vec3 change = new Vec3(before.x - now.x, before.y - now.y, before.z - now.z);
            // Stopped by the sweep of fast ships this tick: how fast it closed, so a bounce, a bigger change of speed, breaks no more than a
            // dead stop would.
            double speed = change.length();
            double reach = REACH;
            double closed = com.voidreclaimer.ship.motion.ShipSweeper.closedThisTick(ship);
            if (!Double.isNaN(closed)) {
                speed = Math.min(speed, closed);
                // A ship that bounced has gone on since, as far as a tick at its speed now: look that much further for what it hit.
                reach += now.length() / 20.0;
            }
            if (speed > Config.CRASH_SAFE_SPEED.get()) {
                hit(level, ship, change.normalize(), speed, reach);
            }
        }
    }

    private static void hit(ServerLevel level, ServerSubLevel ship, Vec3 way, double speed, double reach) {
        double mass = ship.getMassTracker() == null ? NO_MASS : ship.getMassTracker().getMass();
        double hardest = CrashRules.hardness(speed, mass, Config.CRASH_SAFE_SPEED.get());
        Set<BlockPos> seen = new HashSet<>();
        List<Target> targets = new ArrayList<>();
        List<ServerSubLevel> others = others(level, ship, reach);
        for (BlockPos block : com.voidreclaimer.station.StationAssembly.blocksOf(level, ship)) {
            Vec3 at = ship.logicalPose().transformPosition(Vec3.atCenterOf(block));
            for (double ahead = 0.5; ahead <= reach; ahead += 0.5) {
                BlockPos met = solidAt(level, others, at.add(way.scale(ahead)));
                if (met != null) {
                    add(targets, seen, level, met, hardest);
                    add(targets, seen, level, block.immutable(), hardest);
                    break;
                }
            }
        }
        int most = CrashRules.mostForShip(speed, Config.CRASH_MOST_BLOCKS.get(), Config.CRASH_MORE_PAST.get());
        targets.stream().sorted(Comparator.comparingDouble(Target::hardness)).limit(CrashRules.blocks(speed, mass, Config.CRASH_SAFE_SPEED.get(), most))
                .forEach(target -> breakBlock(level, target.pos(), speed));
    }

    /** The ships close enough to {@code ship} to have been what it hit. */
    private static List<ServerSubLevel> others(ServerLevel level, ServerSubLevel ship, double reach) {
        BoundingBox3d near = new BoundingBox3d(ship.boundingBox());
        near.expand(reach, near);
        List<ServerSubLevel> others = new ArrayList<>();
        for (SubLevelAccess other : SableCompanion.INSTANCE.getAllIntersecting(level, near)) {
            if (other != ship && other instanceof ServerSubLevel found) {
                others.add(found);
            }
        }
        return others;
    }

    /** The block at {@code at} in the world, in the world's own place or on one of {@code ships}, in its plot; null if there's only air. */
    @Nullable
    private static BlockPos solidAt(ServerLevel level, List<ServerSubLevel> ships, Vec3 at) {
        BlockPos world = BlockPos.containing(at);
        if (!level.getBlockState(world).isAir() && !Ships.inPlots(level, world)) {
            return world;
        }
        for (ServerSubLevel ship : ships) {
            BlockPos plot = BlockPos.containing(ship.logicalPose().transformPositionInverse(at));
            // Only that ship's own block: past the edge of its plot the point can land in another ship's plot, far from here.
            ServerSubLevel owner = Ships.shipAt(level, plot);
            if (owner != null && owner.getUniqueId().equals(ship.getUniqueId()) && !level.getBlockState(plot).isAir()) {
                return plot;
            }
        }
        return null;
    }

    private static void add(List<Target> targets, Set<BlockPos> seen, ServerLevel level, BlockPos pos, double hardest) {
        BlockState state = level.getBlockState(pos);
        float hardness = state.getDestroySpeed(level, pos);
        if (!state.isAir() && hardness >= 0f && hardness <= hardest && !state.is(ModBlocks.CRASH_PROOF) && seen.add(pos)) {
            targets.add(new Target(pos, hardness));
        }
    }

    private static void breakBlock(ServerLevel level, BlockPos pos, double speed) {
        if (!NeoForge.EVENT_BUS.post(new ShipCrashEvent(level, pos, speed)).isCanceled()) {
            level.destroyBlock(pos, true);
        }
    }
}
