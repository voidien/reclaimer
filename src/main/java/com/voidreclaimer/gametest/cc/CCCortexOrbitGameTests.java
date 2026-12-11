package com.voidreclaimer.gametest.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.FlightStats;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.api.event.BlackHoleFoundEvent;
import com.voidreclaimer.blackhole.BlackHolePull;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.blackhole.OrbitalComputer;
import com.voidreclaimer.compat.cc.CortexPocketUpgrade;
import com.voidreclaimer.compat.cc.HelmPeripheral;
import com.voidreclaimer.flight.Handling;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.blackholes.BlackHoleKnownGameTests;
import com.voidreclaimer.gametest.blackholes.BlackHoleOrbitGameTests;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.OrbitMath;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.MethodResult;
import dan200.computercraft.api.pocket.IPocketUpgrade;
import java.util.Arrays;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Cortex's {@code getOrbit()} (Orbital Computer PR 6; the owner's answer n1211b-orb-cc): the body's orbit round the black hole that pulls
 * it, only with the Orbital Computer fitted; aboard a vessel, the vessel's first (n1211b-orbq-whom).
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

    /**
     * A pilot seated at the Helm of a free deck on a circle round a black hole reads the deck's orbit, not the body's, once the black hole
     * is found (n1211b-orbq-whom, "the ship you ride, the Helm's seat included, else your body"): {@code ship} true, the black hole's kind
     * and middle, the deck's distance and the circle's speed, and a burn with no {@code seconds} (n1211b-orbq-ship-burn). With the black
     * hole not found (forgotten in the tick of the call, as the pilot's Gravimeter finds it on its own), its vessel's orbit is not read: the
     * body's path, which no found black hole pulls, says {@code "no_black_hole"}.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "cc_cortex_orbit_ship")
    public static void aPilotAtTheHelmOfADeckOnACircleReadsTheDecksOrbit(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole found = null;
        for (int regions = 73; regions <= 79 && found == null; regions += 2) {
            found = BlackHoleKnownGameTests.eastOfSpawn(space, regions);
        }
        helper.assertTrue(found != null, "no black hole 73 to 79 regions east of spawn");
        BlackHoles.Hole hole = found;
        BlackHoles.forget(space, hole.spot());
        // Well outside the edge and inside the reach: 5 edge radii, or half way out to the reach for a black hole whose reach is short.
        double out = Math.min(5.0, (1.0 + hole.reach() / hole.edge()) / 2.0);
        BlackHoleOrbitGameTests.withFreeDeck(helper, hole, new Vec3(1, 0, 0), out, new Vec3(0, 0, 1), 1.0,
                (level, top) -> level.setBlock(top, ModBlocks.HELM.get().defaultBlockState(), 3), flight -> {
                    HelmBlockEntity helm = null;
                    for (BlockPos block : Ships.blocksOf(space, flight.deck().ship())) {
                        if (space.getBlockEntity(block) instanceof HelmBlockEntity at) {
                            helm = at;
                        }
                    }
                    if (helm == null) {
                        flight.end(space);
                        helper.fail("no Helm aboard the deck");
                        return;
                    }
                    var middle = flight.deck().ship().logicalPose().position();
                    ServerPlayer made = TestPlayers.survivalInDeepSpace(helper, middle.x(), middle.y() + 2, middle.z());
                    // A cross-dimension teleport can hand the server a fresh ServerPlayer for the same player (AeronauticsGameTests.pilot).
                    ServerPlayer current = space.getServer().getPlayerList().getPlayer(made.getUUID());
                    ServerPlayer pilot = current != null ? current : made;
                    if (!helm.seat(pilot)) {
                        TestPlayers.remove(pilot);
                        flight.end(space);
                        helper.fail("the pilot could not sit at the Helm at " + helm.getBlockPos());
                        return;
                    }
                    ItemStack computer = new ItemStack(ModItems.GRAVIMETER.get());
                    computer.set(ModDataComponents.ORBITAL_COMPUTER.get(), Unit.INSTANCE);
                    TestPlayers.installModule(pilot, ModuleKind.SENSOR, 0, computer);
                    boolean[] once = new boolean[1];
                    // Past two looks: the deck has been judged at least once (its first look only notes it).
                    helper.runAfterDelay(60, () -> {
                        // Scheduled from inside a scheduled step, a step can be run twice (the gametest skill): once is enough.
                        if (once[0]) {
                            return;
                        }
                        once[0] = true;
                        try {
                            helper.assertTrue(OrbitalComputer.vessel(pilot).isPresent(), "the pilot's vessel has no judged look to read");
                            IPocketUpgrade upgrade = space.registryAccess().registryOrThrow(IPocketUpgrade.REGISTRY).getHolder(VoidReclaimer.id("cortex"))
                                    .orElseThrow().value();
                            CortexPocketUpgrade.Peripheral cortex = (CortexPocketUpgrade.Peripheral) upgrade.createPeripheral(CCRealPocketGameTests.heldBy(space, pilot));
                            // The pilot's Gravimeter, near enough for a full mark, finds the black hole by now: forgotten again, in this tick.
                            BlackHoles.forget(space, hole.spot());
                            Object[] unfound = call(cortex);
                            helper.assertTrue(unfound.length == 2 && unfound[0] == null && "no_black_hole".equals(unfound[1]),
                                    "round a black hole not found, the pilot was told " + Arrays.toString(unfound));

                            helper.assertTrue(BlackHoles.find(space, hole, BlackHoleFoundEvent.SENSED, null), "the black hole was found already");
                            Object[] told = call(cortex);
                            helper.assertTrue(told.length == 1 && told[0] instanceof Map<?, ?>, "the pilot was told " + Arrays.toString(told));
                            Map<?, ?> orbit = (Map<?, ?>) told[0];
                            var now = flight.deck().ship().logicalPose().position();
                            double distance = hole.centre().distanceTo(new Vec3(now.x(), now.y(), now.z()));
                            double circle = OrbitMath.circularSpeed(hole.strength(), distance);
                            helper.assertTrue(Boolean.TRUE.equals(orbit.get("ship")), "the pilot was not told a ship's orbit: " + orbit);
                            helper.assertTrue(hole.kindId().toString().equals(orbit.get("kind")) && orbit.get("x").equals(hole.centre().x)
                                            && orbit.get("edge").equals(hole.edge()), "it read another black hole: " + orbit);
                            helper.assertTrue(Math.abs((double) orbit.get("distance") - distance) < 0.02 * distance + 1.0,
                                    "the deck is " + distance + " blocks out, but its orbit was read " + orbit.get("distance") + " out: " + orbit);
                            helper.assertTrue(Math.abs((double) orbit.get("speed") - circle) < 0.05 * circle,
                                    "a deck on a circle at " + circle + " blocks a second was read at " + orbit.get("speed") + ": " + orbit);
                            helper.assertTrue(orbit.get("burn") instanceof Map<?, ?> burn && !burn.containsKey("seconds") && burn.containsKey("size"),
                                    "a ship's burn has a time, or no size: " + orbit);
                            helper.succeed();
                        } catch (LuaException e) {
                            helper.fail("getOrbit() gave the error " + e.getMessage());
                        } finally {
                            BlackHoles.forget(space, hole.spot());
                            TestPlayers.remove(pilot);
                            flight.end(space);
                        }
                    });
                });
    }

    /**
     * One black hole counts for every reader (n1211w-idea-one-pulling): between two found black holes, nearer one across the plane but
     * beyond its reach and within the other's (grown to reach that far), nothing pulls the body or a Helm there, as the HUD's readout
     * and the pull have it ({@code BlackHolePull.pulling}); the Helm's and the Cortex's {@code getOrbit()}, which used to name the
     * farther one, read none too, and the Orbital Computer draws nothing for it.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void betweenTwoBlackHolesEveryReaderNamesTheOneThatPulls(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole near = BlackHoleKnownGameTests.eastOfSpawn(space, 51);
        BlackHoles.Hole far = BlackHoleKnownGameTests.eastOfSpawn(space, 52);
        helper.assertTrue(near != null && far != null, "no black holes 51 and 52 regions east of spawn");
        // Short of halfway across the plane, at the near one's height: the near one is nearest across the plane, and beyond its reach.
        Vec3 flat = new Vec3(far.centre().x - near.centre().x, 0.0, far.centre().z - near.centre().z);
        Vec3 at = near.centre().add(flat.scale(0.45));
        BlockPos pos = BlockPos.containing(at).east(2);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.x, at.y, at.z);
            try {
                space.setBlock(pos, ModBlocks.HELM.get().defaultBlockState(), 3);
                HelmBlockEntity helm = (HelmBlockEntity) space.getBlockEntity(pos);
                Vec3 body = player.getBoundingBox().getCenter();
                double farthest = Math.max(body.distanceTo(far.centre()), helm.worldSpot().distanceTo(far.centre()));
                BlackHoles.setMass(space, far, far.mass() * (farthest + 200.0) / far.reach());
                BlackHoles.Hole grown = BlackHoles.of(space, far.spot());
                BlackHoles.find(space, near, BlackHoleFoundEvent.SENSED, null);
                BlackHoles.find(space, grown, BlackHoleFoundEvent.SENSED, null);
                for (Vec3 spot : new Vec3[] {body, helm.worldSpot()}) {
                    helper.assertTrue(BlackHolePull.nearest(space, spot.x, spot.z).spot().equals(near.spot())
                            && spot.distanceTo(near.centre()) > near.reach() && spot.distanceTo(grown.centre()) < grown.reach()
                            && spot.distanceTo(grown.centre()) > grown.edge(),
                            "the spot " + spot + " is not nearer the near black hole and in only the far one's reach");
                    helper.assertTrue(BlackHolePull.pulling(space, spot) == null && !OrbitalComputer.inReach(space, spot),
                            "a black hole beyond its reach pulls " + spot);
                }
                IPocketUpgrade upgrade = space.registryAccess().registryOrThrow(IPocketUpgrade.REGISTRY).getHolder(VoidReclaimer.id("cortex")).orElseThrow().value();
                CortexPocketUpgrade.Peripheral cortex = (CortexPocketUpgrade.Peripheral) upgrade.createPeripheral(CCRealPocketGameTests.heldBy(space, player));
                ItemStack computer = new ItemStack(ModItems.GRAVIMETER.get());
                computer.set(ModDataComponents.ORBITAL_COMPUTER.get(), Unit.INSTANCE);
                TestPlayers.installModule(player, ModuleKind.SENSOR, 0, computer);
                Object[] told = call(cortex);
                helper.assertTrue(told.length == 2 && told[0] == null && "no_black_hole".equals(told[1]),
                        "the Cortex named a black hole that does not pull the body: " + Arrays.toString(told));
                Map<String, Object> helmOrbit = new HelmPeripheral().getOrbit(helm);
                helper.assertTrue(helmOrbit == null, "the Helm named a black hole that does not pull it: " + helmOrbit);
                helper.succeed();
            } catch (LuaException e) {
                helper.fail("getOrbit() gave the error " + e.getMessage());
            } finally {
                BlackHoles.forget(space, near.spot());
                BlackHoles.forget(space, far.spot());
                space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                TestPlayers.remove(player);
            }
        });
    }
}
