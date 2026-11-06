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
 * Ships breaking things. Each tick the server compares a ship's speed with the last tick's: a ship whose speed changed a lot all at once may
 * have hit something, or been hit. Only then does it look at what: the blocks its hull's blocks meet, the world's or another ship's, along
 * the change. Each counts only by the owner's rule of 2026-11-06, "real stop only" ({@link CrashRules#stopSpeed}): the ship was closing on
 * that block and its speed toward it dropped to about zero or reversed, relative to the block's ship when it is on one, so a light ship
 * rammed by a heavy one counts as well as the heavy one that stopped. Thrust away from a block, dust drag and braking short of a wall break
 * nothing. What it hit breaks the weakest first, by the same rule as a body's crash, and past {@code crash.morePast} more of them in step
 * with the speed. A ship the sweep of fast ships stopped goes by how fast it closed, so a bounce breaks no more than a dead stop. Nothing here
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

    /** A block met: where it is, in the world's own place or in a ship's plot, its centre in the world, and its ship, if on one. */
    private record Met(BlockPos pos, Vec3 centre, @Nullable UUID ship) {}

    /** A hull block that really stopped against a block it met, and how fast. */
    private record Contact(BlockPos met, BlockPos own, double speed) {}

    private ShipCrash() {}

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (!Config.CRASH_BREAKS_BLOCKS.get()) {
            // Turned on again later, a speed kept from before would read as a sudden stop.
            LAST_SPEED.clear();
            return;
        }
        // Every ship's speed first: a hit on another ship goes by the two ships' speeds relative to each other, the other's from this tick
        // too, whichever is looked at first.
        Map<UUID, Vector3d> speeds = new HashMap<>();
        List<Map.Entry<ServerLevel, ServerSubLevel>> ships = new ArrayList<>();
        for (ServerLevel level : event.getServer().getAllLevels()) {
            var container = SubLevelContainer.getContainer(level);
            if (container == null) {
                continue;
            }
            // A copy: breaking a hull's blocks can change the ships there.
            for (ServerSubLevel ship : new ArrayList<>(container.getAllSubLevels())) {
                RigidBodyHandle body = RigidBodyHandle.of(ship);
                if (!ship.isRemoved() && body != null && body.isValid()) {
                    speeds.put(ship.getUniqueId(), body.getLinearVelocity(new Vector3d()));
                    ships.add(Map.entry(level, ship));
                }
            }
        }
        for (Map.Entry<ServerLevel, ServerSubLevel> entry : ships) {
            if (!entry.getValue().isRemoved()) {
                look(entry.getKey(), entry.getValue(), speeds);
            }
        }
        LAST_SPEED.clear();
        LAST_SPEED.putAll(speeds);
    }

    private static void look(ServerLevel level, ServerSubLevel ship, Map<UUID, Vector3d> speeds) {
        Vector3d now = speeds.get(ship.getUniqueId());
        Vector3d before = LAST_SPEED.get(ship.getUniqueId());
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
                hit(level, ship, change.normalize(), before, now, closed, reach, speeds);
            }
        }
    }

    private static void hit(ServerLevel level, ServerSubLevel ship, Vec3 way, Vector3d before, Vector3d now, double closed, double reach,
            Map<UUID, Vector3d> speeds) {
        double safe = Config.CRASH_SAFE_SPEED.get();
        List<Contact> contacts = new ArrayList<>();
        double speed = 0.0;
        List<ServerSubLevel> others = others(level, ship, reach);
        for (BlockPos block : com.voidreclaimer.station.StationAssembly.blocksOf(level, ship)) {
            Vec3 at = ship.logicalPose().transformPosition(Vec3.atCenterOf(block));
            for (double ahead = 0.5; ahead <= reach; ahead += 0.5) {
                Met met = solidAt(level, others, at.add(way.scale(ahead)));
                if (met != null) {
                    double stop = stopAgainst(met, at, way, before, now, speeds);
                    // Stopped by the sweep: how fast it closed, as above.
                    stop = Double.isNaN(closed) ? stop : Math.min(stop, closed);
                    if (stop > safe) {
                        contacts.add(new Contact(met.pos(), block.immutable(), stop));
                        speed = Math.max(speed, stop);
                    }
                    break;
                }
            }
        }
        if (contacts.isEmpty()) {
            return;
        }
        double mass = ship.getMassTracker() == null ? NO_MASS : ship.getMassTracker().getMass();
        double hardest = CrashRules.hardness(speed, mass, safe);
        Set<BlockPos> seen = new HashSet<>();
        List<Target> targets = new ArrayList<>();
        for (Contact contact : contacts) {
            add(targets, seen, level, contact.met(), hardest);
            add(targets, seen, level, contact.own(), hardest);
        }
        double hitSpeed = speed;
        int most = CrashRules.mostForShip(speed, Config.CRASH_MOST_BLOCKS.get(), Config.CRASH_MORE_PAST.get());
        targets.stream().sorted(Comparator.comparingDouble(Target::hardness)).limit(CrashRules.blocks(speed, mass, safe, most))
                .forEach(target -> breakBlock(level, target.pos(), hitSpeed));
    }

    /**
     * The speed a hull block at {@code at} lost against {@code met}, by {@link CrashRules#stopSpeed}: along the way from it to the block met,
     * relative to that block's ship. A ship that came this tick has no speed on record, so its speed now stands for its last.
     */
    private static double stopAgainst(Met met, Vec3 at, Vec3 way, Vector3d before, Vector3d now, Map<UUID, Vector3d> speeds) {
        Vec3 toward = met.centre().subtract(at);
        toward = toward.lengthSqr() < 1.0E-6 ? way : toward.normalize();
        Vector3d otherNow = met.ship() == null ? new Vector3d() : speeds.getOrDefault(met.ship(), new Vector3d());
        Vector3d otherBefore = met.ship() == null ? new Vector3d() : LAST_SPEED.getOrDefault(met.ship(), otherNow);
        double closingBefore = (before.x - otherBefore.x) * toward.x + (before.y - otherBefore.y) * toward.y + (before.z - otherBefore.z) * toward.z;
        double closingNow = (now.x - otherNow.x) * toward.x + (now.y - otherNow.y) * toward.y + (now.z - otherNow.z) * toward.z;
        return CrashRules.stopSpeed(closingBefore, closingNow);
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
    private static Met solidAt(ServerLevel level, List<ServerSubLevel> ships, Vec3 at) {
        BlockPos world = BlockPos.containing(at);
        if (!level.getBlockState(world).isAir() && !Ships.inPlots(level, world)) {
            return new Met(world, Vec3.atCenterOf(world), null);
        }
        for (ServerSubLevel ship : ships) {
            BlockPos plot = BlockPos.containing(ship.logicalPose().transformPositionInverse(at));
            // Only that ship's own block: past the edge of its plot the point can land in another ship's plot, far from here.
            ServerSubLevel owner = Ships.shipAt(level, plot);
            if (owner != null && owner.getUniqueId().equals(ship.getUniqueId()) && !level.getBlockState(plot).isAir()) {
                return new Met(plot, ship.logicalPose().transformPosition(Vec3.atCenterOf(plot)), ship.getUniqueId());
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
