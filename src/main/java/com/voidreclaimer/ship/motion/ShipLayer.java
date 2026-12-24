package com.voidreclaimer.ship.motion;

import com.voidreclaimer.VoidReclaimer;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.neoforge.event.ForgeSablePostPhysicsTickEvent;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/**
 * The ship layer's one owner of what it does to ships ({@code ship.motion}): after each of Sable's physics steps, on the server thread, it
 * walks the ships of the level that stepped once, and gives each step its turn in a fixed order, so no two fight over a ship. Through
 * Sable's public API only, which keeps stock Sable and airships working: first the precision corrector, then keeping slow ships moving,
 * then dust clouds' drag, then Earth's thin air giving back the drag it would not have taken ({@code earth/EarthDrag}), then a test black hole's pull ({@code debug/DebugAttractor}) and real black holes' ({@code blackhole/BlackHolePull}), then a scripted burn into orbit ({@code debug/OrbitBurn}), then the perf scenes' drive ({@code debug/PerfDrive}), then fields' pull on mass blocks ({@code station/MassPull}), then Mag Clamps' pull ({@code ship/MagClampPull}, planned once before the ships are walked), then a Station Anchor's hold ({@code station/AnchorHold}), then a Repair Bay's ({@code station/BayHolds}), then a hangar pad drawing a ship in ({@code station/HangarDraws}), then the speed limit, then remembering each ship's speeds. Before each step, a returning ship's speeds
 * ({@link ShipResume}), then the sweep of fast ships' paths.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class ShipLayer {
    /** Each level's physics steps: how many came in the last whole tick, and the tick being counted. */
    private static final java.util.Map<net.minecraft.world.level.LevelAccessor, long[]> STEPS = new java.util.concurrent.ConcurrentHashMap<>();

    private ShipLayer() {}

    /** How many physics steps Sable made in {@code level}'s last whole tick, from its own events; 0 before one has been counted. */
    public static int stepsPerTick(net.minecraft.world.level.Level level) {
        long[] steps = STEPS.get(level);
        return steps == null ? 0 : (int) steps[0];
    }

    /**
     * The game tick of {@code level}'s last physics step, the one {@link ShipResume#remember} stamped its rows with; {@link Long#MIN_VALUE}
     * before one has been counted. For tests and readouts, whichever phase of the tick Sable steps in.
     */
    public static long lastStepTick(net.minecraft.world.level.Level level) {
        long[] steps = STEPS.get(level);
        return steps == null ? Long.MIN_VALUE : steps[1];
    }

    /** Which of this tick's physics steps in {@code level} comes next, from 0: they are counted after each step, so this is read before one. */
    static int stepInTick(ServerLevel level) {
        long[] steps = STEPS.get(level);
        return steps == null || steps[1] != level.getGameTime() ? 0 : (int) steps[2];
    }

    /** Counts one step of {@code level} at its game tick: {last whole tick's count, this tick, steps so far in it}. */
    private static void countStep(ServerLevel level) {
        long[] steps = STEPS.computeIfAbsent(level, key -> new long[] {0, Long.MIN_VALUE, 0});
        long tick = level.getGameTime();
        if (steps[1] != tick) {
            if (steps[1] == tick - 1) {
                steps[0] = steps[2];
            }
            steps[1] = tick;
            steps[2] = 0;
        }
        steps[2]++;
    }

    @SubscribeEvent
    static void onLevelUnload(net.neoforged.neoforge.event.level.LevelEvent.Unload event) {
        STEPS.remove(event.getLevel());
    }

    /** Time the layer has spent since it was last asked, in nanoseconds, for {@code debug/ShipCost}. */
    private static final java.util.concurrent.atomic.AtomicLong SPENT = new java.util.concurrent.atomic.AtomicLong();

    /** The layer's time since the last call, in nanoseconds, and starts again from nothing. */
    public static long takeSpentNanos() {
        return SPENT.getAndSet(0);
    }

    @SubscribeEvent
    static void beforePhysicsStep(dev.ryanhcode.sable.neoforge.event.ForgeSablePrePhysicsTickEvent event) {
        long start = System.nanoTime();
        ServerLevel level = levelOf(event.getPhysicsSystem());
        if (level != null) {
            // First, so the sweep, contacts and the step see a returning ship's true speeds.
            SubLevelContainer container = SubLevelContainer.getContainer(level);
            if (container != null) {
                for (SubLevel any : new ArrayList<>(container.getAllSubLevels())) {
                    if (any instanceof ServerSubLevel ship && !ship.isRemoved()) {
                        RigidBodyHandle handle = RigidBodyHandle.of(ship);
                        if (handle != null && handle.isValid()) {
                            ShipResume.arrive(level, ship, handle);
                        }
                    }
                }
            }
            ShipSweeper.beforeStep(level, event.getTimeStep());
        }
        SPENT.addAndGet(System.nanoTime() - start);
    }

    @SubscribeEvent
    static void afterPhysicsStep(ForgeSablePostPhysicsTickEvent event) {
        long start = System.nanoTime();
        try {
            afterPhysicsStep(event.getPhysicsSystem(), event.getTimeStep());
        } finally {
            SPENT.addAndGet(System.nanoTime() - start);
        }
    }

    private static void afterPhysicsStep(SubLevelPhysicsSystem system, double seconds) {
        ServerLevel level = levelOf(system);
        if (level == null) {
            return;
        }
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null) {
            return;
        }
        countStep(level);
        // Planned once for the step, from the speeds before any of it, so each of a clamp's two ships gets the same pull in its own place below.
        com.voidreclaimer.ship.MagClampPull.plan(level, seconds);
        Set<UUID> here = new HashSet<>();
        // A copy: an addon's handler for a ship event may assemble or remove ships while the list is walked.
        for (SubLevel any : new ArrayList<>(container.getAllSubLevels())) {
            if (!(any instanceof ServerSubLevel ship) || ship.isRemoved()) {
                continue;
            }
            RigidBodyHandle handle = RigidBodyHandle.of(ship);
            if (handle == null || !handle.isValid()) {
                continue;
            }
            here.add(ship.getUniqueId());
            // A ship whose body wasn't ready before the step comes back now; one already given its speeds isn't given them twice.
            ShipResume.arrive(level, ship, handle);
            ShipPrecision.correct(level, ship, handle, seconds);
            ShipSweeper.afterStep(level, ship, handle);
            ShipKeeper.keep(level, ship, handle, seconds);
            ShipDustDrag.drag(level, ship, handle, seconds);
            com.voidreclaimer.earth.EarthDrag.giveBack(level, ship, handle, seconds);
            // A field pulls every block alike, so the ship's blocks don't feel it (ShipG).
            ShipG.fieldPulled(level, ship, com.voidreclaimer.debug.DebugAttractor.pull(level, ship, handle, seconds)
                    .add(com.voidreclaimer.blackhole.BlackHolePull.pull(level, ship, handle, seconds)));
            // A scripted burn into orbit (scene orbit launch): thrust, so felt, after the pulls it answers.
            com.voidreclaimer.debug.OrbitBurn.burn(ship, handle, seconds);
            // The perf_collide and perf_flyby scenes' ships, pushed and flown by name (debug/PerfDrive): thrust too, after the burn.
            com.voidreclaimer.debug.PerfDrive.drive(level, ship, handle, seconds);
            com.voidreclaimer.station.MassPull.push(level, ship, handle, seconds);
            com.voidreclaimer.ship.MagClampPull.pull(level, ship, handle);
            com.voidreclaimer.station.AnchorHold.hold(level, ship, handle);
            com.voidreclaimer.station.BayHolds.hold(level, ship, handle);
            com.voidreclaimer.station.HangarDraws.step(level, ship, handle, seconds);
            ShipSpeedLimit.limit(level, ship, handle);
            ShipResume.remember(level, ship, handle);
        }
        ShipResume.endStep(level, here);
        com.voidreclaimer.ship.MagClampPull.endStep(level);
        ShipPrecision.keepOnly(level, here);
        ShipKeeper.keepOnly(level, here);
        ShipDustDrag.keepOnly(level, here);
        com.voidreclaimer.station.MassPull.keepOnly(level, here);
        ShipSpeedLimit.keepOnly(level, here);
        ShipSweeper.keepOnly(level, here);
    }

    /** The level whose physics stepped: Sable's event names its physics system, and each level has one. */
    @Nullable
    private static ServerLevel levelOf(SubLevelPhysicsSystem system) {
        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null || system == null) {
            return null;
        }
        for (ServerLevel level : server.getAllLevels()) {
            if (SubLevelPhysicsSystem.get(level) == system) {
                return level;
            }
        }
        return null;
    }
}
