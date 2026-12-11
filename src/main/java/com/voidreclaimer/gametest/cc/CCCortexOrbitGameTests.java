package com.voidreclaimer.gametest.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.FlightStats;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.api.event.BlackHoleFoundEvent;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.compat.cc.CortexPocketUpgrade;
import com.voidreclaimer.flight.Handling;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.blackholes.BlackHoleKnownGameTests;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.space.OrbitMath;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.MethodResult;
import dan200.computercraft.api.pocket.IPocketUpgrade;
import java.util.Arrays;
import java.util.Map;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Cortex's {@code getOrbit()} (Orbital Computer PR 6; the owner's answer n1211b-orb-cc): the body's orbit round the black hole that pulls
 * it, only with the Orbital Computer fitted.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CCCortexOrbitGameTests {
    private CCCortexOrbitGameTests() {}

    private static Object[] call(CortexPocketUpgrade.Peripheral cortex) throws LuaException {
        MethodResult result = cortex.getOrbit();
        return result.getResult();
    }

    /**
     * Within a found black hole's pull, a body with a plain Gravimeter is told nil and {@code "no_orbital_computer"}; with a Gravimeter
     * carrying the Orbital Computer it gets the readouts, for the black hole that pulls it; out of every pull, nil and {@code "no_black_hole"}.
     */
    @GameTest(template = "empty")
    public static void theCortexGivesTheBodysOrbitOnlyWithTheOrbitalComputer(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = BlackHoleKnownGameTests.eastOfSpawn(space, 43);
        helper.assertTrue(hole != null, "no black hole 43 regions east of spawn");
        BlackHoles.find(space, hole, BlackHoleFoundEvent.SENSED, null);
        double out = (hole.edge() + hole.reach()) / 2;
        Vec3 at = hole.centre().add(out, 0.0, 0.0);
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.x, at.y, at.z);
        try {
            IPocketUpgrade upgrade = space.registryAccess().registryOrThrow(IPocketUpgrade.REGISTRY).getHolder(VoidReclaimer.id("cortex")).orElseThrow().value();
            CortexPocketUpgrade.Peripheral cortex = (CortexPocketUpgrade.Peripheral) upgrade.createPeripheral(CCRealPocketGameTests.heldBy(space, player));

            TestPlayers.installModule(player, ModuleKind.SENSOR, 0, new ItemStack(ModItems.GRAVIMETER.get()));
            Object[] none = call(cortex);
            helper.assertTrue(none.length == 2 && none[0] == null && "no_orbital_computer".equals(none[1]),
                    "a body with a plain Gravimeter was told " + Arrays.toString(none));

            ItemStack computer = new ItemStack(ModItems.GRAVIMETER.get());
            computer.set(ModDataComponents.ORBITAL_COMPUTER.get(), Unit.INSTANCE);
            TestPlayers.installModule(player, ModuleKind.SENSOR, 0, computer);
            Object[] told = call(cortex);
            helper.assertTrue(told.length == 1 && told[0] instanceof Map<?, ?>, "a body with the Orbital Computer was told " + Arrays.toString(told));
            Map<?, ?> orbit = (Map<?, ?>) told[0];
            double distance = player.getBoundingBox().getCenter().distanceTo(hole.centre());
            helper.assertTrue(hole.kindId().toString().equals(orbit.get("kind")) && orbit.get("x").equals(hole.centre().x)
                    && Math.abs((double) orbit.get("distance") - distance) < 1e-6 && orbit.get("edge").equals(hole.edge()),
                    "it read another black hole or place: " + orbit);
            helper.assertTrue(orbit.get("speed") instanceof Double speed && speed < 1e-6
                            && (double) orbit.get("closest") < 0 && Boolean.FALSE.equals(orbit.get("returns"))
                            && orbit.get("burn") instanceof Map<?, ?> burn && Math.abs((double) burn.get("size") - (double) orbit.get("circularSpeed")) < 1e-6,
                    "a body at rest read " + orbit);

            player.teleportTo(space, at.x + hole.reach(), at.y, at.z, 0f, 0f);
            Object[] far = call(cortex);
            helper.assertTrue(far.length == 2 && far[0] == null && "no_black_hole".equals(far[1]), "a body out of the pull was told " + Arrays.toString(far));
            helper.succeed();
        } catch (LuaException e) {
            helper.fail("getOrbit() gave the error " + e.getMessage());
        } finally {
            BlackHoles.forget(space, hole.spot());
            TestPlayers.remove(player);
        }
    }

    /**
     * A body flown on a circle 2.5 edge radii out, the server watching its ticks, reads that circle: its speed the circle's, in blocks a
     * second, no push in or out (its speed is paired with where it was in the middle of the ticks it is averaged over, not where it is now),
     * coming round, and the point of no return for its own thrust in blocks a second squared.
     */
    @GameTest(template = "empty")
    public static void aBodyFlownOnACircleReadsTheCircle(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = BlackHoleKnownGameTests.eastOfSpawn(space, 45);
        helper.assertTrue(hole != null, "no black hole 45 regions east of spawn");
        BlackHoles.find(space, hole, BlackHoleFoundEvent.SENSED, null);
        double radius = 2.5 * hole.edge();
        double speed = Math.sqrt(hole.strength() / radius);
        double turn = speed / radius / FlightStats.TICKS_PER_SECOND;
        Vec3 centre = hole.centre();
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, centre.x + radius, centre.y, centre.z);
        try {
            helper.assertTrue(radius < hole.reach(), "the circle " + radius + " is past the reach " + hole.reach());
            ItemStack computer = new ItemStack(ModItems.GRAVIMETER.get());
            computer.set(ModDataComponents.ORBITAL_COMPUTER.get(), Unit.INSTANCE);
            TestPlayers.installModule(player, ModuleKind.SENSOR, 0, computer);
            IPocketUpgrade upgrade = space.registryAccess().registryOrThrow(IPocketUpgrade.REGISTRY).getHolder(VoidReclaimer.id("cortex")).orElseThrow().value();
            CortexPocketUpgrade.Peripheral cortex = (CortexPocketUpgrade.Peripheral) upgrade.createPeripheral(CCRealPocketGameTests.heldBy(space, player));
            Vec3 boxOffset = player.getBoundingBox().getCenter().subtract(player.position());
            for (int tick = 0; tick < 8; tick++) {
                Vec3 feet = centre.add(radius * Math.cos(tick * turn), 0, radius * Math.sin(tick * turn)).subtract(boxOffset);
                player.setPos(feet.x, feet.y, feet.z);
                player.doTick();
            }
            Object[] told = call(cortex);
            helper.assertTrue(told.length == 1 && told[0] instanceof Map<?, ?>, "a body on a circle was told " + Arrays.toString(told));
            Map<?, ?> orbit = (Map<?, ?>) told[0];
            Map<?, ?> burn = (Map<?, ?>) orbit.get("burn");
            double read = (double) orbit.get("speed");
            double thrust = Handling.of(player).acceleration() * FlightStats.TICKS_PER_SECOND * FlightStats.TICKS_PER_SECOND;
            double noReturn = OrbitMath.noReturn(hole.strength(), thrust, hole.edge(), hole.reach());
            helper.assertTrue(Math.abs(read - speed) < 0.01 * speed, "a circle at " + speed + " blocks a second read " + read + ": " + orbit);
            helper.assertTrue(Math.abs((double) burn.get("radial")) < 0.02 * speed && Boolean.TRUE.equals(orbit.get("returns")),
                    "a circle was told to push in or out, or not to come round: " + orbit);
            helper.assertTrue(Math.abs((double) orbit.get("noReturn") - noReturn) < 1e-6,
                    "its point of no return is " + orbit.get("noReturn") + ", not " + noReturn + " for a thrust of " + thrust + ": " + orbit);
            helper.succeed();
        } catch (LuaException e) {
            helper.fail("getOrbit() gave the error " + e.getMessage());
        } finally {
            BlackHoles.forget(space, hole.spot());
            TestPlayers.remove(player);
        }
    }
}
