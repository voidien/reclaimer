package com.voidreclaimer.gametest;

import static com.voidreclaimer.gametest.AeronauticsGameTests.clearArea;
import static com.voidreclaimer.gametest.AeronauticsGameTests.command;
import static com.voidreclaimer.gametest.AeronauticsGameTests.nameShip;
import static com.voidreclaimer.gametest.AeronauticsGameTests.removeShip;
import static com.voidreclaimer.gametest.AeronauticsGameTests.shipNamed;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.PilotAxes;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.ship.ThrustAllocator;
import dev.propulsionteam.propulsionsimulated.PropulsionConfig;
import dev.propulsionteam.propulsionsimulated.content.thruster.AbstractThrusterBlockEntity;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * i100's first step ({@code docs/design/ships-and-stations.md}, "The Helm over Propulsion's thrusters"): before a Helm commands Create
 * Propulsion's thrusters, a test that its speed hold settles on them alone. Propulsion's thrusters answer late (a ten-tick start-up, their
 * thrust worked out again every 1 to 10 ticks), while the Helm's holds expect an answer the same tick. So this runs the Helm's own hold each
 * tick, {@link ThrustAllocator#holdRequest} with the Helm's dead band and ramp and then {@link ThrustAllocator#throttles}, toward a speed
 * along the ship's thrusters, as a script's velocity command does, and hands each throttle to a Propulsion thruster the way its CC
 * peripheral does: {@code PERIPHERAL} mode and a digital input of 0 to 1. Propulsion is MIT, so its classes are read and called. The
 * Helm itself does not change here. In the Aeronautics suite ({@code tools/gametest.sh aero PropulsionHold}).
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class PropulsionHoldGameTests {
    /** The speed held, blocks a second along +x: what a script's velocity command might ask. */
    private static final double HELD = 2.0;
    /** How far from it the ship may be over the last {@link #LAST} ticks to count as settled, blocks a second. */
    private static final double SETTLED = 0.2;
    /** How long the hold runs, ticks. */
    private static final int HOLD_TICKS = 300;
    /** The ticks at the end that must all be settled. */
    private static final int LAST = 60;

    private PropulsionHoldGameTests() {}

    /** What the loop keeps between ticks. */
    private static final class Hold {
        ServerSubLevel ship;
        final List<AbstractThrusterBlockEntity> thrusters = new ArrayList<>();
        final double[] speeds = new double[HOLD_TICKS];
        final StringBuilder trace = new StringBuilder();
        int ticks;
        boolean done;
    }

    /**
     * A ship of stone with a creative thruster at each end, one pushing each way along x, held by the Helm's hold at {@link #HELD} along
     * +x from rest: over its last {@link #LAST} ticks it is within {@link #SETTLED} of that speed.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void theHelmsHoldSettlesOnPropulsionThrusters(GameTestHelper helper) {
        BlockPos pos = new BlockPos(125_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        for (int chunks = -8; chunks <= 8; chunks++) {
            space.setChunkForced((pos.getX() >> 4) + chunks, pos.getZ() >> 4, true);
        }
        Hold hold = new Hold();
        List<String> log = new ArrayList<>();
        // Registered here, not from a scheduled task: from one, its new entries rehash the map GameTestInfo is walking (HullGameTests).
        helper.onEachTick(() -> {
            if (hold.ship != null && !hold.done) {
                step(helper, server, space, pos, hold, log);
            }
        });
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            log.addAll(command(server, space, pos, "fill " + (x - 1) + " " + (y - 1) + " " + (z - 1) + " " + (x + 1) + " " + (y + 1) + " " + (z + 1) + " minecraft:stone"));
            log.addAll(command(server, space, pos, "setblock " + (x + 2) + " " + y + " " + z + " createpropulsion:creative_thruster[facing=east]"));
            log.addAll(command(server, space, pos, "setblock " + (x - 2) + " " + y + " " + z + " createpropulsion:creative_thruster[facing=west]"));
            helper.runAfterDelay(10, () -> {
                log.addAll(command(server, space, pos, "sable assemble connected " + x + " " + y + " " + z));
                nameShip(server, space, pos);
                AeronauticsGameTests.whenAboardTicks(helper, space, pos, 5, () -> {
                    ServerSubLevel ship = shipNamed(space, pos);
                    if (ship == null) {
                        helper.fail("no ship assembled at " + pos + "; setup: " + log);
                        return;
                    }
                    for (BlockPos at : Ships.blocksOf(space, ship)) {
                        if (space.getBlockEntity(at) instanceof AbstractThrusterBlockEntity thruster && thruster.isController()) {
                            thruster.setControlMode(AbstractThrusterBlockEntity.ControlMode.PERIPHERAL);
                            thruster.setDigitalInput(0f);
                            hold.thrusters.add(thruster);
                            log.add("thruster at " + at + " facing " + thruster.getFacing() + " pushes " + thruster.getThrustDirectionLocal());
                        }
                    }
                    if (hold.thrusters.size() != 2) {
                        removeShip(server, space, pos);
                        helper.fail("the ship has " + hold.thrusters.size() + " Propulsion thrusters, not 2; setup: " + log);
                        return;
                    }
                    hold.ship = ship;
                });
            });
        });
    }

    /** One tick of the Helm's hold, as {@code HelmBlockEntity} runs it with the dampener on and no keys, toward {@link #HELD} along +x. */
    private static void step(GameTestHelper helper, MinecraftServer server, ServerLevel space, BlockPos pos, Hold hold, List<String> log) {
        RigidBodyHandle body = RigidBodyHandle.of(hold.ship);
        if (hold.ship.isRemoved() || body == null || !body.isValid() || hold.ship.getMassTracker() == null) {
            hold.done = true;
            helper.fail("lost the ship after " + hold.ticks + " ticks of the hold; " + hold.trace);
            return;
        }
        Quaterniond toShip = new Quaterniond(Ships.orientation(hold.ship)).conjugate();
        Vector3d world = body.getLinearVelocity(new Vector3d());
        Vector3d velocity = toShip.transform(new Vector3d(world));
        Vector3d spin = toShip.transform(body.getAngularVelocity(new Vector3d()));
        Vector3d drift = new Vector3d(velocity).sub(toShip.transform(new Vector3d(HELD, 0, 0)));
        List<ThrustAllocator.Thruster> model = new ArrayList<>();
        for (AbstractThrusterBlockEntity thruster : hold.thrusters) {
            BlockPos at = thruster.getBlockPos();
            // The allocator opens a thruster by how its push serves the force asked for; its full force only weighs a turn, and none is asked.
            model.add(new ThrustAllocator.Thruster(new Vector3d(at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5),
                    new Vector3d(thruster.getThrustDirectionLocal()).normalize(), 1.0));
        }
        Vector3d[] axes = HelmBlockEntity.axes(Direction.EAST);
        ThrustAllocator.Frame frame = new ThrustAllocator.Frame(axes[0], axes[1], axes[2], new Vector3d(hold.ship.getMassTracker().getCenterOfMass()));
        Vector3d[] request = ThrustAllocator.holdRequest(frame, PilotAxes.NONE, drift, spin, true, false, HelmBlockEntity.HOLD_DEADBAND, HelmBlockEntity.HOLD_RAMP);
        double[] throttles = ThrustAllocator.throttles(model, frame, request[0], new Vector3d());
        for (int i = 0; i < throttles.length; i++) {
            hold.thrusters.get(i).setDigitalInput((float) throttles[i]);
        }
        hold.speeds[hold.ticks] = world.x();
        if (hold.ticks % 5 == 0) {
            hold.trace.append(String.format(Locale.ROOT, " t%d v%.3f", hold.ticks, world.x()));
            for (int i = 0; i < throttles.length; i++) {
                AbstractThrusterBlockEntity thruster = hold.thrusters.get(i);
                hold.trace.append(String.format(Locale.ROOT, " [%.2f>%.2f %.1fkN]", throttles[i], thruster.getEffectiveThrottle(),
                        thruster.getCurrentThrust() / PropulsionConfig.getThrustUnitsPerKnOrDefault()));
            }
        }
        hold.ticks++;
        if (hold.ticks < HOLD_TICKS) {
            return;
        }
        hold.done = true;
        for (AbstractThrusterBlockEntity thruster : hold.thrusters) {
            thruster.setDigitalInput(0f);
            thruster.setControlMode(AbstractThrusterBlockEntity.ControlMode.NORMAL);
        }
        double mass = hold.ship.getMassTracker().getMass();
        removeShip(server, space, pos);
        double most = 0.0;
        double worst = 0.0;
        for (int tick = 0; tick < HOLD_TICKS; tick++) {
            most = Math.max(most, hold.speeds[tick]);
            if (tick >= HOLD_TICKS - LAST) {
                worst = Math.max(worst, Math.abs(hold.speeds[tick] - HELD));
            }
        }
        String summary = String.format(Locale.ROOT, "held %.1f b/s on a ship of mass %.1f: fastest %.3f, worst over the last %d ticks %.3f off",
                HELD, mass, most, LAST, worst);
        // The measurement the next i100 step builds on, kept in the log whether it passes or not.
        VoidReclaimer.LOGGER.info("PROPULSION_HOLD {};{}", summary, hold.trace);
        if (worst > SETTLED) {
            helper.fail("the Helm's hold did not settle on Propulsion's thrusters: " + summary + ";" + hold.trace + "; setup: " + log);
        } else {
            helper.succeed();
        }
    }
}
