package com.voidreclaimer.gametest.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.api.event.BlackHoleFoundEvent;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.compat.cc.CortexPocketUpgrade;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.blackholes.BlackHoleKnownGameTests;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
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
}
