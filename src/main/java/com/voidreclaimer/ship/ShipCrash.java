package com.voidreclaimer.ship;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.blockwear.BlockWearStage;
import com.voidreclaimer.api.event.ShipCrashEvent;
import com.voidreclaimer.blockwear.BlockWear;
import com.voidreclaimer.body.CrashRules;
import com.voidreclaimer.body.CrashTouch;
import com.voidreclaimer.body.MayBuild;
import com.voidreclaimer.debug.CrashTrace;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/**
 * Ships breaking things. Each tick the server compares each ship's speed and spin with the last tick's: a ship whose blocks' speeds may
 * have changed a lot all at once may have hit something, or been hit. Only then does it look at what: each hull block whose own speed,
 * spin counted, changed past {@code crash.safeSpeed} looks along that change for a block, the world's or another ship's. That block counts
 * only by the owner's rule of 2026-11-06, "real stop only" ({@link CrashRules#stopSpeed}): the hull block was closing on it and its speed
 * toward it dropped to about zero or reversed, relative to the block's own speed when that is on a ship, so a light ship rammed by a heavy
 * one counts as well as the heavy one that stopped, and a ship that hits off its centre or with a spinning end counts too. Thrust away from
 * a block, dust drag and braking short of a wall break nothing. What it hit breaks by the speed its own block lost, the weakest first, by
 * the same rule as a body's crash, and past {@code crash.morePast} more of them in step with the speed. A ship the sweep of fast ships
 * stopped goes by how fast it closed, so a bounce breaks no more than a dead stop. The last ticks it looked at are kept per ship for
 * {@code debug crash} ({@link CrashTrace}); keeping them changes nothing it does. Nothing here
 * touches Sable's collision callbacks: one on every block turns off its collider culling, and changing a block inside the physics step can
 * hang the server.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class ShipCrash {
    /** How far past its own blocks a ship reaches into what it hit, in blocks. */
    private static final double REACH = 1.5;
    /**
     * How far past its cell a block's shape is looked for when the touch test looks through the cells near a hull block (i150): half a
     * block, a fence's or a wall's top. The block the march met is taken at its whole shape, however far it reaches.
     */
    private static final double SHAPE_REACH = 0.5;
    /** A ship with no mass on record counts as this. */
    public static final double NO_MASS = 10.0;
    /** Each ship's motion at the last tick. */
    private static final Map<UUID, Motion> LAST = new HashMap<>();
    /**
     * Blocks a ship's crash has hit in this server tick ({@link #hitTick}), by level. Two ships that meet each find the same pair of
     * blocks, one look after the other; before block wear the first look broke them, but a block that wears is still there, softer, and
     * a second hit in the same tick would wear it again (the wear-crash review). So a block is hit once a tick, by the first look.
     */
    private static final Map<net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level>, Set<BlockPos>> HIT_THIS_TICK = new HashMap<>();
    private static long hitTick = Long.MIN_VALUE;
    /** The last ticks the check looked at, for the sixteen ships that had any most lately, for {@code debug crash}. */
    private static final Map<UUID, CrashTrace> TRACES = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<UUID, CrashTrace> eldest) {
            return size() > 16;
        }
    };

    /** One block a hit could break. */
    private record Target(BlockPos pos, double hardness) {}

    /** A block met: where it is, in the world's own place or in a ship's plot, its centre in the world, and its ship, if on one. */
    private record Met(BlockPos pos, Vec3 centre, @Nullable UUID ship) {}

    /** A hull block that really stopped against a block it met, and how fast. */
    private record Contact(BlockPos met, BlockPos own, double speed) {}

    /** How fast a hull block was closing on a block it met before the tick and now, and what the stop rule counts of that. */
    private record Stop(double before, double now, double lost) {}

    /** A ship's speed and spin, about the world's axes in radians a second, as Sable reports them, and its centre of mass in the world. */
    private record Motion(Vector3d speed, Vector3d spin, Vec3 centre) {
        /** How fast the point {@code at} goes, at this motion's speed and spin, turning about {@code centre}. */
        Vec3 at(Vec3 at, Vec3 centre) {
            Vector3d turn = new Vector3d(spin).cross(at.x - centre.x, at.y - centre.y, at.z - centre.z);
            return new Vec3(speed.x + turn.x, speed.y + turn.y, speed.z + turn.z);
        }
    }

    private ShipCrash() {}

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        CrashTripwire.guard(event.getServer(), "ShipCrash tick", () -> tick(event));
    }

    private static void tick(ServerTickEvent.Post event) {
        if (!Config.CRASH_BREAKS_BLOCKS.get()) {
            // Turned on again later, a speed kept from before would read as a sudden stop.
            LAST.clear();
            return;
        }
        // Every ship's motion first: a hit on another ship goes by the two ships' speeds relative to each other, the other's from this
        // tick too, whichever is looked at first.
        Map<UUID, Motion> motions = new HashMap<>();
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
                    motions.put(ship.getUniqueId(), new Motion(body.getLinearVelocity(new Vector3d()), body.getAngularVelocity(new Vector3d()),
                            centre(ship)));
                    ships.add(Map.entry(level, ship));
                }
            }
        }
        for (Map.Entry<ServerLevel, ServerSubLevel> entry : ships) {
            if (!entry.getValue().isRemoved()) {
                // One ship's error skips that ship only.
                CrashTripwire.guard(event.getServer(), "ShipCrash look", () -> look(entry.getKey(), entry.getValue(), motions));
            }
        }
        LAST.clear();
        LAST.putAll(motions);
    }

    /** A world opened next in the same game must not take this one's speeds for its ships' last. */
    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        LAST.clear();
        TRACES.clear();
        HIT_THIS_TICK.clear();
        hitTick = Long.MIN_VALUE;
    }

    /**
     * {@code ship}'s speed or place was set on purpose this tick (black holes Phase 5, the orbit catch-up, or a jump): the check forgets its
     * last motion, so the change is not read as a hit, and reads it again from the next tick. Called in the tick the change shows in the
     * body (a speed set through {@code ShipSpeed.set} does at once, measured by {@code aSpeedSetOnPurposeIsNotReadAsAHit}), before this
     * check looks at {@code ServerTickEvent.Post} at the usual priority: so during the level's tick or at a higher priority. Server thread.
     */
    public static void forget(UUID ship) {
        LAST.remove(ship);
    }

    /** The last ticks the check looked at for {@code ship}, or null if it has looked at none since the game began. */
    @Nullable
    public static CrashTrace trace(ServerSubLevel ship) {
        return TRACES.get(ship.getUniqueId());
    }

    private static void look(ServerLevel level, ServerSubLevel ship, Map<UUID, Motion> motions) {
        Motion now = motions.get(ship.getUniqueId());
        Motion before = LAST.get(ship.getUniqueId());
        if (before == null) {
            return;
        }
        // The most any of its blocks' speed can have changed: the centre's change, and the spin's at the far side of its box.
        double across = across(ship);
        double moved = new Vector3d(before.speed()).sub(now.speed()).length();
        double turned = new Vector3d(before.spin()).sub(now.spin()).length() * across;
        double speed = moved + turned;
        double reach = REACH;
        // Stopped by the sweep of fast ships this tick: how fast it closed, so a bounce, a bigger change of speed, breaks no more than a dead
        // stop would.
        double closed = com.voidreclaimer.ship.motion.ShipSweeper.closedThisTick(ship);
        if (!Double.isNaN(closed)) {
            speed = Math.min(speed, closed);
            // A ship that bounced has gone on since, as far as a tick at its speed now: look that much further for what it hit.
            reach += (now.speed().length() + now.spin().length() * across) / 20.0;
        }
        double safe = Config.CRASH_SAFE_SPEED.get();
        // Kept for debug crash: a change of a quarter of the gate or more, or a stop by the sweep, whatever comes of it.
        CrashTrace.Tick traced = null;
        if (moved + turned >= safe * CrashTrace.SHARE || !Double.isNaN(closed)) {
            traced = new CrashTrace.Tick(level.getGameTime(), moved, turned, safe, closed, reach);
            TRACES.computeIfAbsent(ship.getUniqueId(), id -> new CrashTrace()).record(traced);
        }
        if (speed > safe) {
            hit(level, ship, before, now, closed, reach, motions, traced);
        }
    }

    /**
     * Each hull block goes by its own speed, spin counted, so a ship that hits off its centre, or a spinning one's far end, counts: what it
     * meets along its own change of speed, where it was going for a ship that stopped and back the way it came for one that was hit.
     */
    private static void hit(ServerLevel level, ServerSubLevel ship, Motion before, Motion now, double closed, double reach,
            Map<UUID, Motion> motions, @Nullable CrashTrace.Tick traced) {
        double safe = Config.CRASH_SAFE_SPEED.get();
        List<Contact> contacts = new ArrayList<>();
        double speed = 0.0;
        List<ServerSubLevel> others = others(level, ship, reach);
        // The sweep met it, by its own reckoning: unless that was a turn stop, which changes the far end's speed toward what it never reached.
        boolean swept = !Double.isNaN(closed) && !com.voidreclaimer.ship.motion.ShipSweeper.turnStoppedThisTick(ship);
        for (BlockPos block : com.voidreclaimer.station.StationAssembly.blocksOf(level, ship)) {
            Vec3 at = ship.logicalPose().transformPosition(Vec3.atCenterOf(block));
            Vec3 was = before.at(at, now.centre());
            Vec3 is = now.at(at, now.centre());
            Vec3 change = was.subtract(is);
            double lost = change.length();
            if (lost <= safe) {
                continue;
            }
            if (traced != null) {
                traced.over++;
            }
            Vec3 way = change.scale(1.0 / lost);
            boolean found = false;
            for (double ahead = 0.5; ahead <= reach; ahead += 0.5) {
                Met met = solidAt(level, others, at.add(way.scale(ahead)));
                if (met != null) {
                    found = true;
                    // A real stop against it, and then no more than this block's own speed lost: two ships closing at 400 each break
                    // what their own 200 would.
                    Stop stopped = stopAgainst(met, way, was, is, motions);
                    double ruled = Math.min(lost, stopped.lost());
                    // And only if it touches a block of what it met (i150): a ship braked to a stop short of a wall never hit it. Any block
                    // of the same owner its box reaches will do, as a corner that hits first goes off along the wall. A stop by the sweep
                    // of fast ships met it already, by the sweep's own reckoning (but a turn stop: `swept`); a stop under the gate counts nothing either way.
                    Met touched = swept || ruled <= safe ? met : touched(level, ship, block, at, is, met, others, motions);
                    double stop = touched == null ? 0.0 : ruled;
                    // Stopped by the sweep: how fast it closed, as above.
                    double counted = Double.isNaN(closed) ? stop : Math.min(stop, closed);
                    if (touched != null && counted > safe) {
                        contacts.add(new Contact(touched.pos(), block.immutable(), counted));
                        speed = Math.max(speed, counted);
                    }
                    if (traced != null) {
                        traced.block(new CrashTrace.Block(where(at), lost, describe(others, touched == null ? met : touched), stopped.before(),
                                stopped.now(), ruled, counted, counted > safe, touched != null));
                    }
                    break;
                }
            }
            if (!found && traced != null) {
                traced.block(new CrashTrace.Block(where(at), lost, null, 0.0, 0.0, 0.0, 0.0, false, true));
            }
        }
        if (traced != null) {
            traced.contacts = contacts.size();
            traced.crash = speed;
        }
        if (contacts.isEmpty()) {
            return;
        }
        CrashShake.hit(level, ship, speed);
        double mass = ship.getMassTracker() == null ? NO_MASS : ship.getMassTracker().getMass();
        double hardest = CrashRules.hardness(speed, mass, safe);
        Set<BlockPos> seen = new HashSet<>();
        List<Target> targets = new ArrayList<>();
        List<Player> pilots = pilots(level, ship);
        for (Contact contact : contacts) {
            add(targets, seen, level, contact.met(), hardest, pilots);
            add(targets, seen, level, contact.own(), hardest, pilots);
        }
        double hitSpeed = speed;
        int most = CrashRules.mostForShip(speed, Config.CRASH_MOST_BLOCKS.get(), Config.CRASH_MORE_PAST.get());
        int limit = CrashRules.blocks(speed, mass, safe, most);
        if (traced != null) {
            traced.mass = mass;
            traced.hardest = hardest;
            traced.most = most;
            traced.limit = limit;
            traced.targets = targets.size();
        }
        targets.stream().sorted(Comparator.comparingDouble(Target::hardness)).limit(limit).forEach(target -> {
            if (traced == null) {
                hitOnce(level, target.pos(), hitSpeed, hardest);
                return;
            }
            // A block still there afterwards, as it was, was kept by an addon; one there but changed was worn (block wear).
            BlockState was = level.getBlockState(target.pos());
            hitOnce(level, target.pos(), hitSpeed, hardest);
            BlockState left = level.getBlockState(target.pos());
            String what = target.pos().toShortString() + " " + BuiltInRegistries.BLOCK.getKey(was.getBlock()).getPath()
                    + (left != was && left.is(was.getBlock()) ? " worn to " + BlockWearStage.of(left) : "")
                    + (Ships.inPlots(level, target.pos()) ? " on a ship" : "");
            (left == was ? traced.kept : traced.broke).add(what);
        });
    }

    /** Where {@code at} is, for the trace. */
    private static String where(Vec3 at) {
        return String.format(Locale.ROOT, "%.1f, %.1f, %.1f", at.x, at.y, at.z);
    }

    /** What a block met is, for the trace: the world's own, or a ship's, and where its centre is. */
    private static String describe(List<ServerSubLevel> ships, Met met) {
        String owner = "the world's block";
        if (met.ship() != null) {
            owner = "a block of a ship";
            for (ServerSubLevel other : ships) {
                if (other.getUniqueId().equals(met.ship())) {
                    owner = "a block of ship " + com.voidreclaimer.ship.motion.ShipSweeper.name(other);
                    break;
                }
            }
        }
        return owner + " at " + where(met.centre());
    }

    /**
     * What a hull block going {@code was} last tick and {@code is} now lost against {@code met}, by {@link CrashRules#stopSpeed}: its speed
     * along {@code way}, its own change of speed, relative to the met block's own speed when that is on a ship. A ship that came this tick
     * has no motion on record, so its motion now stands for its last.
     */
    private static Stop stopAgainst(Met met, Vec3 way, Vec3 was, Vec3 is, Map<UUID, Motion> motions) {
        Vec3 otherWas = Vec3.ZERO;
        Vec3 otherIs = Vec3.ZERO;
        Motion otherNow = met.ship() == null ? null : motions.get(met.ship());
        if (otherNow != null) {
            otherIs = otherNow.at(met.centre(), otherNow.centre());
            otherWas = LAST.getOrDefault(met.ship(), otherNow).at(met.centre(), otherNow.centre());
        }
        double closingBefore = was.subtract(otherWas).dot(way);
        double closingNow = is.subtract(otherIs).dot(way);
        return new Stop(closingBefore, closingNow, CrashRules.stopSpeed(closingBefore, closingNow));
    }

    /**
     * The block of what the hull block {@code block} (at {@code at}, going {@code is}) met that it touches (i150): {@code met} itself if
     * it does, else the nearest block of the same owner, the world or that ship, that its box reaches, as a corner that hits first goes
     * off along the wall; null if it touches none. Its box is turned as its ship is and grown by {@link CrashTouch#GROW}, by a tick at the
     * speed the two part or close at now (a ship that bounced has gone that far since) and by how far its own shape reaches past its
     * cell; each met block's box by how far its shape does, as a fence's top.
     */
    @Nullable
    private static Met touched(ServerLevel level, ServerSubLevel ship, BlockPos block, Vec3 at, Vec3 is, Met met, List<ServerSubLevel> others,
            Map<UUID, Motion> motions) {
        ServerSubLevel owner = null;
        Vector3dc[] metAxes = CrashTouch.worldAxes();
        Vec3 otherIs = Vec3.ZERO;
        if (met.ship() != null) {
            for (ServerSubLevel other : others) {
                if (other.getUniqueId().equals(met.ship())) {
                    owner = other;
                    metAxes = axes(Ships.orientation(other));
                    break;
                }
            }
            if (owner == null) {
                // Not among the ships near, so it can't be looked at: it counts, as before the touch test.
                return met;
            }
            Motion otherNow = motions.get(met.ship());
            if (otherNow != null) {
                otherIs = otherNow.at(met.centre(), otherNow.centre());
            }
        }
        Vector3dc[] hullAxes = axes(Ships.orientation(ship));
        double grow = CrashTouch.GROW + is.subtract(otherIs).length() / 20.0 + overhang(level, block);
        Vector3d hull = new Vector3d(at.x, at.y, at.z);
        if (CrashTouch.touches(hull, hullAxes, grow, new Vector3d(met.centre().x, met.centre().y, met.centre().z), metAxes,
                overhang(level, met.pos()))) {
            return met;
        }
        // Every cell its box could reach, in the owner's own frame (the world's, or that ship's plot): its centre and edges taken there.
        Vec3 from = owner == null ? at : owner.logicalPose().transformPositionInverse(at);
        Vector3dc[] ownAxes = owner == null ? hullAxes : inFrame(hullAxes, Ships.orientation(owner));
        ServerSubLevel ownerShip = owner;
        int[] cell = CrashTouch.nearestTouched(new Vector3d(from.x, from.y, from.z), ownAxes, grow, SHAPE_REACH, (x, y, z) -> {
            BlockPos pos = new BlockPos(x, y, z);
            if (level.getBlockState(pos).isAir() || (ownerShip == null ? Ships.inPlots(level, pos) : !sameShip(Ships.shipAt(level, pos), ownerShip))) {
                return Double.NaN;
            }
            return overhang(level, pos);
        });
        if (cell == null) {
            return null;
        }
        BlockPos pos = new BlockPos(cell[0], cell[1], cell[2]);
        return new Met(pos, owner == null ? Vec3.atCenterOf(pos) : owner.logicalPose().transformPosition(Vec3.atCenterOf(pos)), met.ship());
    }

    /** Edges in the world, {@code world}, as a ship turned {@code turn} sees them in its own plot. */
    private static Vector3dc[] inFrame(Vector3dc[] world, org.joml.Quaterniondc turn) {
        org.joml.Quaterniond back = turn.conjugate(new org.joml.Quaterniond());
        Vector3dc[] own = new Vector3dc[world.length];
        for (int i = 0; i < world.length; i++) {
            own[i] = back.transform(new Vector3d(world[i]));
        }
        return own;
    }

    private static boolean sameShip(@Nullable ServerSubLevel found, ServerSubLevel ship) {
        return found != null && found.getUniqueId().equals(ship.getUniqueId());
    }

    /** How far the collision shape of the block at {@code pos} reaches past its cell: half a block for a fence, see {@link CrashTouch#overhang}. */
    private static double overhang(ServerLevel level, BlockPos pos) {
        VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
        if (shape.isEmpty()) {
            return 0.0;
        }
        AABB bounds = shape.bounds();
        return CrashTouch.overhang(bounds.minX, bounds.minY, bounds.minZ, bounds.maxX, bounds.maxY, bounds.maxZ);
    }

    /** A block's edges in the world, for a ship turned {@code turn}. */
    private static Vector3dc[] axes(org.joml.Quaterniondc turn) {
        return new Vector3dc[] {turn.transform(new Vector3d(1.0, 0.0, 0.0)), turn.transform(new Vector3d(0.0, 1.0, 0.0)),
                turn.transform(new Vector3d(0.0, 0.0, 1.0))};
    }

    /** A ship's centre of mass in the world, or its pose's place if it has none on record. */
    private static Vec3 centre(ServerSubLevel ship) {
        var mass = ship.getMassTracker();
        if (mass != null && mass.getCenterOfMass() != null) {
            var local = mass.getCenterOfMass();
            return ship.logicalPose().transformPosition(new Vec3(local.x(), local.y(), local.z()));
        }
        var place = ship.logicalPose().position();
        return new Vec3(place.x(), place.y(), place.z());
    }

    /** The diagonal of a ship's box in the world: no block is further than this from its centre of mass. */
    private static double across(ServerSubLevel ship) {
        var box = ship.boundingBox();
        double x = box.maxX() - box.minX();
        double y = box.maxY() - box.minY();
        double z = box.maxZ() - box.minZ();
        return Math.sqrt(x * x + y * y + z * z);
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

    /** Adds {@code pos} to what the hit may break, if it can: as hard as {@code hardest}, and where every one of {@code pilots} may build. */
    private static void add(List<Target> targets, Set<BlockPos> seen, ServerLevel level, BlockPos pos, double hardest, List<Player> pilots) {
        BlockState state = level.getBlockState(pos);
        float own = state.getDestroySpeed(level, pos);
        // A worn block is softer to a hit (block wear), so it is reached sooner and goes first.
        double hardness = BlockWear.crashHardness(state, own);
        if (!state.isAir() && own >= 0f && hardness <= hardest && !state.is(ModBlocks.CRASH_PROOF) && !hitThisTick(level, pos)
                && pilots.stream().allMatch(pilot -> MayBuild.at(pilot, level, pos)) && seen.add(pos)) {
            targets.add(new Target(pos, hardness));
        }
    }

    /**
     * Whose rights a crash of {@code ship} goes by (the owner's answer n1201a-g-crash-protect): the pilot at each of its Helms, so a crash
     * breaks a block only where every one of them may build ({@link MayBuild}: not in adventure mode, not in spawn protection). A ship
     * with nobody at a Helm is nobody's to check, as no ship records an owner, and its crash breaks what it did before. Public for the tests.
     */
    public static List<Player> pilots(ServerLevel level, ServerSubLevel ship) {
        List<Player> pilots = new ArrayList<>();
        for (BlockPos pos : Ships.blocksOf(level, ship)) {
            if (level.getBlockEntity(pos) instanceof HelmBlockEntity helm && helm.pilot() instanceof Player pilot) {
                pilots.add(pilot);
            }
        }
        return pilots;
    }

    /** Whether a crash has hit {@code pos} already in this server tick. */
    private static boolean hitThisTick(ServerLevel level, BlockPos pos) {
        return hitTick == level.getServer().getTickCount() && HIT_THIS_TICK.getOrDefault(level.dimension(), Set.of()).contains(pos);
    }

    /**
     * {@link #hit}, unless a crash has hit {@code pos} already in this server tick: whether it hit. A ship's crash hits through here, so
     * two ships that meet wear (or break) each block of theirs that touched once, not twice. Public for the tests.
     */
    public static boolean hitOnce(ServerLevel level, BlockPos pos, double speed, double hardest) {
        long now = level.getServer().getTickCount();
        if (now != hitTick) {
            HIT_THIS_TICK.clear();
            hitTick = now;
        }
        if (!HIT_THIS_TICK.computeIfAbsent(level.dimension(), key -> new HashSet<>()).add(pos.immutable())) {
            return false;
        }
        hit(level, pos, speed, hardest);
        return true;
    }

    /**
     * Breaks {@code pos}, hit at {@code speed} by a hit hard enough to break anything, unless an addon keeps it: {@link #hit} with no
     * limit, so a block that wears wears past failing and breaks. Public for the tests.
     */
    public static void breakBlock(ServerLevel level, BlockPos pos, double speed) {
        hit(level, pos, speed, Double.POSITIVE_INFINITY);
    }

    /**
     * Hits {@code pos}, which a hit as hard as {@code hardest} breaks, at {@code speed}, unless an addon keeps it: a block that wears
     * wears instead (block wear, {@link BlockWear#crash}), and any other breaks. Asked through {@link
     * com.voidreclaimer.ship.motion.ShipEvents}: an addon's handler that throws is logged and the block is hit as if none had answered,
     * so one bad handler can't end the tick that works out the crash. Public for the tests.
     */
    public static void hit(ServerLevel level, BlockPos pos, double speed, double hardest) {
        // What the hit does to the block, told to the addon before it answers: a wear by so many stages, or a break.
        int stages = BlockWear.crashWear(level, pos, hardest);
        boolean breaks = stages == 0 || BlockWear.after(com.voidreclaimer.api.blockwear.BlockWearStage.of(level.getBlockState(pos)), stages)
                == com.voidreclaimer.api.blockwear.BlockWearStage.BROKEN;
        ShipCrashEvent asked = com.voidreclaimer.ship.motion.ShipEvents.ask(new ShipCrashEvent(level, pos, speed, stages, breaks),
                "the block is hit as if no addon had answered");
        if ((asked == null || !asked.isCanceled()) && !BlockWear.crash(level, pos, hardest)) {
            com.voidreclaimer.blockwear.Ghosts.breakLeaving(level, pos, true, null);
        }
    }
}
