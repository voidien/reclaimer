package com.voidreclaimer.gametest.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.BlackHoleFoundEvent;
import com.voidreclaimer.blackhole.BlackHoleShips;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.compat.cc.CCEventBridge;
import com.voidreclaimer.compat.cc.HelmPeripheral;
import com.voidreclaimer.compat.cc.ListeningComputers;
import com.voidreclaimer.gametest.blackholes.BlackHoleKnownGameTests;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.OrbitMath;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import dan200.computercraft.api.lua.LuaException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * The Helm's computer and the black holes (black holes Phase 3 PR 6): {@code getBlackHoles()} lists the level's found black holes, and a
 * listening Helm of the vessel whose crew found one hears {@code vr_black_hole_found} once for it (the owner's answer of 2026-11-14).
 * Other tests find black holes of their own at the same time, so every check here looks for this test's black hole by its middle and
 * ignores the rest.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CCBlackHoleGameTests {
    private CCBlackHoleGameTests() {}

    /**
     * Before it is found the black hole is not listed; found with no finder (as a decoded log finds one), no computer hears of it, though
     * one listens to this Helm, which stands alone; the list then has it, with its kind, edge, reach and distance from the Helm, nearest
     * first.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aHelmsComputerHearsOfAndListsAFoundBlackHole(GameTestHelper helper) {
        BlockPos pos = new BlockPos(316_600, 80, 0);
        BlockPos plain = pos.east();
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            BlackHoles.Hole hole = BlackHoleKnownGameTests.eastOfSpawn(space, 31);
            helper.assertTrue(hole != null, "no black hole 31 regions east of spawn");
            BlackHoles.forget(space, hole.spot());
            space.setBlock(pos, ModBlocks.HELM.get().defaultBlockState(), 3);
            HelmBlockEntity helm = (HelmBlockEntity) space.getBlockEntity(pos);
            HelmPeripheral lua = new HelmPeripheral();
            var listening = new CCPeripheralGameTests.TestComputer("top");
            var stopped = new CCPeripheralGameTests.TestComputer("left");
            var notAHelm = new CCPeripheralGameTests.TestComputer("right");
            try {
                helper.assertTrue(row(lua.getBlackHoles(helm), hole) == null, "a black hole not yet found is listed");
                var lookup = CCPeripheralGameTests.Lookup.whole(space, pos);
                helper.assertTrue(Boolean.TRUE.equals(lookup.call(listening, "listen")[0]) && Boolean.TRUE.equals(lookup.call(stopped, "listen")[0]),
                        "listen() answered wrongly");
                helper.assertTrue(Boolean.TRUE.equals(lookup.call(stopped, "stopListening")[0]), "stopListening() answered wrongly");
                // A listened-to place with no Helm in it: the event is the Helms' alone.
                ListeningComputers.listen(space, plain, notAHelm);

                helper.assertTrue(BlackHoles.find(space, hole, BlackHoleFoundEvent.DECODED, null), "the black hole was found already");
                helper.assertTrue(told(listening, hole).isEmpty() && told(stopped, hole).isEmpty() && told(notAHelm, hole).isEmpty(),
                        "a find with no finder was told: " + CCPeripheralGameTests.describe(listening) + CCPeripheralGameTests.describe(stopped)
                                + CCPeripheralGameTests.describe(notAHelm));

                List<Map<String, Object>> list = lua.getBlackHoles(helm);
                Map<String, Object> row = row(list, hole);
                helper.assertTrue(row != null, "the found black hole is not listed: " + list);
                Vec3 here = helm.worldSpot();
                helper.assertTrue(here != null && hole.kindId().toString().equals(row.get("kind")) && Double.valueOf(hole.edge()).equals(row.get("edge"))
                        && Double.valueOf(hole.reach()).equals(row.get("reach")) && row.get("distance") instanceof Double distance
                        && Math.abs(distance - hole.centre().distanceTo(here)) < 1e-6, "the row reads " + row);
                for (int i = 1; i < list.size(); i++) {
                    helper.assertTrue((double) list.get(i - 1).get("distance") <= (double) list.get(i).get("distance"), "the list is not nearest first: " + list);
                }

                helper.succeed();
            } catch (LuaException e) {
                helper.fail("Lua error: " + e.getMessage());
            } finally {
                ListeningComputers.stop(space, pos, listening);
                ListeningComputers.stop(space, pos, stopped);
                ListeningComputers.stop(space, plain, notAHelm);
                BlackHoles.forget(space, hole.spot());
                space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            }
        });
    }

    /**
     * A vessel's computer hears its orbit begin and end (CC {@code vr_orbit_entered} and {@code vr_orbit_left}, black holes Phase 5): the
     * server's own orbit events, told to the computer listening to that vessel's Helm with the black hole's kind and middle and the orbit's
     * closest and farthest pass and lap, the end with its reason first, a farthest pass and lap that are infinite told as nothing; a
     * computer listening to a Helm aboard no vessel hears neither.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aVesselsComputerHearsItsOrbitBeginAndEnd(GameTestHelper helper) {
        BlockPos at = new BlockPos(341_600, 80, 0);
        BlockPos alone = at.offset(0, 0, 4);
        TestAreas.inEntityTickingArea(helper, at, 5, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            for (BlockPos pos : BlockPos.betweenClosed(at.west(), at.east())) {
                space.setBlock(pos, Blocks.IRON_BLOCK.defaultBlockState(), 2);
            }
            space.setBlock(at.above(), ModBlocks.HELM.get().defaultBlockState(), 3);
            space.setBlock(alone, ModBlocks.HELM.get().defaultBlockState(), 3);
            var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(at, space, 100, null);
            ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(space, at, gathered.blocks(), gathered.boundingBox());
            helper.assertTrue(ship != null, "the vessel was not made");
            ship.setName("vr_test_cc_orbit_events");
            BlockPos helmPos = null;
            for (BlockPos pos : Ships.blocksOf(space, ship)) {
                if (space.getBlockEntity(pos) instanceof HelmBlockEntity) {
                    helmPos = pos.immutable();
                }
            }
            helper.assertTrue(helmPos != null, "no Helm aboard");
            var aboard = new CCPeripheralGameTests.TestComputer("top");
            var elsewhere = new CCPeripheralGameTests.TestComputer("top");
            BlockPos listenedAboard = helmPos;
            try {
                ListeningComputers.listen(space, helmPos, aboard);
                ListeningComputers.listen(space, alone, elsewhere);
                net.minecraft.resources.ResourceLocation kind = net.minecraft.resources.ResourceLocation.parse("void_reclaimer:small");
                Vec3 centre = new Vec3(1.5, 2.5, 3.5);
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new com.voidreclaimer.api.event.ShipEnteredOrbitEvent(space, ship.getUniqueId(),
                        ship.getName(), kind, centre, 8, 30, 60, 72, 1 / 3.0));
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new com.voidreclaimer.api.event.ShipLeftOrbitEvent(space, ship.getUniqueId(),
                        ship.getName(), kind, centre, 8, 30, Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY, 1.2,
                        com.voidreclaimer.api.event.ShipLeftOrbitEvent.Reason.UNBOUND));
                List<Object[]> heard = new ArrayList<>();
                for (Object[] event : aboard.events) {
                    if (CCEventBridge.ORBIT_ENTERED.equals(event[0]) || CCEventBridge.ORBIT_LEFT.equals(event[0])) {
                        heard.add(event);
                    }
                }
                String seen = CCPeripheralGameTests.describe(aboard);
                helper.assertTrue(heard.size() == 2, "the vessel's Helm heard " + heard.size() + " orbit events: " + seen);
                helper.assertTrue(java.util.Arrays.equals(heard.get(0), new Object[] {"vr_orbit_entered", "top", "void_reclaimer:small", 1.5, 2.5, 3.5, 30.0, 60.0, 72.0}),
                        "the orbit's start reads " + java.util.Arrays.toString(heard.get(0)));
                helper.assertTrue(java.util.Arrays.equals(heard.get(1), new Object[] {"vr_orbit_left", "top", "unbound", "void_reclaimer:small", 1.5, 2.5, 3.5, 30.0, null, null}),
                        "the orbit's end reads " + java.util.Arrays.toString(heard.get(1)));
                helper.assertTrue(elsewhere.events.stream().noneMatch(event -> CCEventBridge.ORBIT_ENTERED.equals(event[0]) || CCEventBridge.ORBIT_LEFT.equals(event[0])),
                        "a Helm aboard no vessel heard " + CCPeripheralGameTests.describe(elsewhere));
                helper.succeed();
            } finally {
                ListeningComputers.stop(space, listenedAboard, aboard);
                ListeningComputers.stop(space, alone, elsewhere);
                if (!ship.isRemoved()) {
                    SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                }
                space.setBlock(alone, Blocks.AIR.defaultBlockState(), 3);
            }
        });
    }

    /**
     * Found by a pilot seated at a vessel's Helm, the black hole is told once to the computer listening to that Helm, with its middle,
     * kind and how it was found, and not to one listening to a Helm that stands alone, aboard no vessel (the owner's answer of
     * 2026-11-14). Found again, nobody is told again.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void onlyTheFindersOwnVesselHearsOfAFoundBlackHole(GameTestHelper helper) {
        BlockPos at = new BlockPos(340_600, 80, 0);
        BlockPos alone = at.offset(0, 0, 4);
        TestAreas.inEntityTickingArea(helper, at, 5, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            BlackHoles.Hole hole = BlackHoleKnownGameTests.eastOfSpawn(space, 33);
            helper.assertTrue(hole != null, "no black hole 33 regions east of spawn");
            BlackHoles.forget(space, hole.spot());
            for (BlockPos pos : BlockPos.betweenClosed(at.west(), at.east())) {
                space.setBlock(pos, Blocks.IRON_BLOCK.defaultBlockState(), 2);
            }
            space.setBlock(at.above(), ModBlocks.HELM.get().defaultBlockState(), 3);
            space.setBlock(alone, ModBlocks.HELM.get().defaultBlockState(), 3);
            var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(at, space, 100, null);
            ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(space, at, gathered.blocks(), gathered.boundingBox());
            helper.assertTrue(ship != null, "the vessel was not made");
            ship.setName("vr_test_found_own_vessel");
            BlockPos helmPos = null;
            for (BlockPos pos : Ships.blocksOf(space, ship)) {
                if (space.getBlockEntity(pos) instanceof HelmBlockEntity) {
                    helmPos = pos.immutable();
                }
            }
            helper.assertTrue(helmPos != null, "no Helm aboard");
            Vec3 seat = ship.logicalPose().transformPosition(Vec3.atBottomCenterOf(helmPos));
            ServerPlayer pilot = TestPlayers.survivalInDeepSpace(helper, seat.x, seat.y + 1, seat.z);
            var aboard = new CCPeripheralGameTests.TestComputer("top");
            var elsewhere = new CCPeripheralGameTests.TestComputer("top");
            BlockPos listenedAboard = helmPos;
            try {
                helper.assertTrue(((HelmBlockEntity) space.getBlockEntity(helmPos)).seat(pilot), "the pilot could not sit at the Helm");
                helper.assertTrue(BlackHoleShips.vesselOf(pilot) == ship, "the seated pilot is not aboard the vessel: " + BlackHoleShips.vesselOf(pilot));
                ListeningComputers.listen(space, helmPos, aboard);
                ListeningComputers.listen(space, alone, elsewhere);

                helper.assertTrue(BlackHoles.find(space, hole, BlackHoleFoundEvent.REACHED, pilot), "the black hole was found already");
                List<Object[]> heard = told(aboard, hole);
                helper.assertTrue(heard.size() == 1, "the vessel's Helm heard of the found black hole " + heard.size() + " times: "
                        + CCPeripheralGameTests.describe(aboard));
                Object[] event = heard.get(0);
                helper.assertTrue(event.length == 7 && "vr_black_hole_found".equals(event[0]) && CCEventBridge.BLACK_HOLE_FOUND.equals(event[0])
                        && "top".equals(event[1]) && hole.kindId().toString().equals(event[5]) && BlackHoleFoundEvent.REACHED.toString().equals(event[6]),
                        "the event reads " + CCPeripheralGameTests.describe(aboard));
                helper.assertTrue(told(elsewhere, hole).isEmpty(), "a Helm aboard no vessel heard " + CCPeripheralGameTests.describe(elsewhere));

                helper.assertTrue(!BlackHoles.find(space, hole, BlackHoleFoundEvent.REACHED, pilot) && told(aboard, hole).size() == 1,
                        "a black hole found again was told again: " + CCPeripheralGameTests.describe(aboard));
                helper.succeed();
            } finally {
                ListeningComputers.stop(space, listenedAboard, aboard);
                ListeningComputers.stop(space, alone, elsewhere);
                TestPlayers.remove(pilot);
                BlackHoles.forget(space, hole.spot());
                if (!ship.isRemoved()) {
                    SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                }
                space.setBlock(alone, Blocks.AIR.defaultBlockState(), 3);
            }
        });
    }

    /**
     * A Helm standing in the world, half of a found black hole's reach out (item 14 of the CC track): it reads the black hole's middle,
     * kind, edge and reach, and the orbit of something that stands still, which falls straight in: bound, a closest pass of 0, a farthest
     * where it stands, an axis half that, a lap by the pull's own strength, and the circle's and the escape speed there. Before the black
     * hole is found it reads none: the black holes the level knows are all a computer is told of.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aHelmReadsTheOrbitRoundTheFoundBlackHoleThatPullsIt(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = BlackHoleKnownGameTests.eastOfSpawn(space, 35);
        helper.assertTrue(hole != null, "no black hole 35 regions east of spawn");
        BlockPos pos = BlockPos.containing(hole.centre().add(hole.reach() / 2, 0, 0));
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            BlackHoles.forget(space, hole.spot());
            space.setBlock(pos, ModBlocks.HELM.get().defaultBlockState(), 3);
            HelmBlockEntity helm = (HelmBlockEntity) space.getBlockEntity(pos);
            HelmPeripheral lua = new HelmPeripheral();
            try {
                helper.assertTrue(lua.getOrbit(helm) == null, "a black hole not yet found gave an orbit: " + lua.getOrbit(helm));
                helper.assertTrue(BlackHoles.find(space, hole, BlackHoleFoundEvent.DECODED, null), "the black hole was found already");
                Vec3 here = helm.worldSpot();
                Map<String, Object> orbit = lua.getOrbit(helm);
                helper.assertTrue(here != null && orbit != null, "a found black hole's pull reaches the Helm, but it reads no orbit: " + orbit);
                helper.assertTrue(Double.valueOf(hole.centre().x).equals(orbit.get("x")) && Double.valueOf(hole.centre().y).equals(orbit.get("y"))
                        && Double.valueOf(hole.centre().z).equals(orbit.get("z")) && hole.kindId().toString().equals(orbit.get("kind"))
                        && Double.valueOf(hole.edge()).equals(orbit.get("edge")) && Double.valueOf(hole.reach()).equals(orbit.get("reach")),
                        "the black hole reads " + orbit);
                double distance = hole.centre().distanceTo(here);
                double gm = hole.strength();
                helper.assertTrue(near(orbit, "distance", distance, 1e-6) && near(orbit, "speed", 0, 1e-9) && near(orbit, "radialSpeed", 0, 1e-9),
                        "where it stands reads " + orbit);
                helper.assertTrue(Boolean.TRUE.equals(orbit.get("bound")) && near(orbit, "eccentricity", 1, 1e-6) && near(orbit, "periapsis", 0, 1e-6)
                        && near(orbit, "apoapsis", distance, 1e-6) && near(orbit, "semiMajorAxis", distance / 2, 1e-6),
                        "something standing still does not fall straight in: " + orbit);
                helper.assertTrue(near(orbit, "period", OrbitMath.lapSeconds(gm, distance / 2), 1e-6)
                        && near(orbit, "circularSpeed", OrbitMath.circularSpeed(gm, distance), 1e-9)
                        && near(orbit, "escapeSpeed", OrbitMath.escapeSpeed(gm, distance, hole.reach()), 1e-9),
                        "the pull's own numbers read " + orbit);
                helper.succeed();
            } finally {
                BlackHoles.forget(space, hole.spot());
                space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            }
        });
    }

    /**
     * A little farther than a found black hole's pull reaches, a Helm reads no orbit round it, though the black hole is on its list: the
     * level knows it, but nothing pulls the vessel.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aHelmBeyondABlackHolesPullReadsNoOrbit(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = BlackHoleKnownGameTests.eastOfSpawn(space, 37);
        helper.assertTrue(hole != null, "no black hole 37 regions east of spawn");
        BlockPos pos = BlockPos.containing(hole.centre().add(hole.reach() + 12, 0, 0));
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            BlackHoles.forget(space, hole.spot());
            space.setBlock(pos, ModBlocks.HELM.get().defaultBlockState(), 3);
            HelmBlockEntity helm = (HelmBlockEntity) space.getBlockEntity(pos);
            HelmPeripheral lua = new HelmPeripheral();
            try {
                helper.assertTrue(BlackHoles.find(space, hole, BlackHoleFoundEvent.DECODED, null), "the black hole was found already");
                helper.assertTrue(row(lua.getBlackHoles(helm), hole) != null, "the found black hole is not listed");
                helper.assertTrue(lua.getOrbit(helm) == null, "a Helm beyond the pull read an orbit: " + lua.getOrbit(helm));
                helper.succeed();
            } finally {
                BlackHoles.forget(space, hole.spot());
                space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            }
        });
    }

    /**
     * The Helm tells where the server says its vessel stands (CC {@code getOrbit().standing}, black holes Phase 5): a vessel still half a
     * found black hole's reach out reads no standing before the server has judged it (its first look only notes a new vessel), then
     * {@code "none"}, falling straight in being no orbit, in the words the server's own standing uses ({@code VesselStanding}).
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "cc_orbit_standing")
    public static void aHelmReadsItsVesselsStandingOnceTheServerHasJudgedIt(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = BlackHoleKnownGameTests.eastOfSpawn(space, 39);
        helper.assertTrue(hole != null, "no black hole 39 regions east of spawn");
        BlockPos pos = BlockPos.containing(hole.centre().add(-hole.reach() / 2, 0, 0));
        TestAreas.inEntityTickingArea(helper, space, pos, 4, () -> {
            BlackHoles.forget(space, hole.spot());
            helper.assertTrue(BlackHoles.find(space, hole, BlackHoleFoundEvent.DECODED, null), "the black hole was found already");
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond(),
                    (level, above) -> level.setBlock(above, ModBlocks.HELM.get().defaultBlockState(), 3));
            BlockPos helmPos = null;
            for (BlockPos block : Ships.blocksOf(space, deck.ship())) {
                if (space.getBlockEntity(block) instanceof HelmBlockEntity) {
                    helmPos = block.immutable();
                }
            }
            helper.assertTrue(helmPos != null, "no Helm aboard");
            HelmBlockEntity helm = (HelmBlockEntity) space.getBlockEntity(helmPos);
            helper.runAfterDelay(2, () -> {
                Map<String, Object> first = new HelmPeripheral().getOrbit(helm);
                helper.runAfterDelay(60, () -> {
                    try {
                        Map<String, Object> judged = new HelmPeripheral().getOrbit(helm);
                        var standing = com.voidreclaimer.api.blackhole.VesselStanding.of(space, deck.ship().getUniqueId());
                        String seen = "first " + (first == null ? "nil" : first.get("standing")) + ", then " + (judged == null ? "nil" : judged.get("standing"))
                                + "; the server's standing " + standing;
                        helper.assertTrue(first != null && !first.containsKey("standing"), "a vessel the server has not judged yet reads a standing: " + seen);
                        helper.assertTrue(judged != null && "none".equals(judged.get("standing")) && standing.isPresent()
                                && standing.get().standing() == com.voidreclaimer.api.blackhole.VesselStanding.Standing.NONE,
                                "a vessel falling straight in should read the server's standing, none: " + seen);
                        helper.succeed();
                    } finally {
                        deck.remove(space);
                        BlackHoles.forget(space, hole.spot());
                    }
                });
            });
        });
    }

    /**
     * A vessel with a Helm, sent sideways at the speed of a circle half of a found black hole's reach out: a moment later its Helm reads
     * the speed the body really has and how far out the vessel's middle is (not the Helm block, which stands off the middle), and an
     * orbit that is nearly round: bound, hardly eccentric, its closest and farthest passes close to where it is, and a lap by the pull's
     * own strength.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aVesselsHelmReadsTheOrbitItIsOnFromItsOwnSpeed(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = BlackHoleKnownGameTests.eastOfSpawn(space, 39);
        helper.assertTrue(hole != null, "no black hole 39 regions east of spawn");
        BlockPos pos = BlockPos.containing(hole.centre().add(hole.reach() / 2, 0, 0));
        TestAreas.inEntityTickingArea(helper, space, pos, 4, () -> {
            BlackHoles.forget(space, hole.spot());
            helper.assertTrue(BlackHoles.find(space, hole, BlackHoleFoundEvent.DECODED, null), "the black hole was found already");
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond(),
                    (level, above) -> level.setBlock(above, ModBlocks.HELM.get().defaultBlockState(), 3));
            var middle = deck.ship().logicalPose().position();
            Vec3 at = new Vec3(middle.x(), middle.y(), middle.z());
            double distance = hole.centre().distanceTo(at);
            double circle = OrbitMath.circularSpeed(hole.strength(), distance);
            // Sideways: across the way out, level with the ground.
            Vec3 sideways = at.subtract(hole.centre()).cross(new Vec3(0, 1, 0)).normalize();
            HeldDecks.setMoving(deck, 0.0, sideways.scale(circle));
            BlockPos helmPos = null;
            for (BlockPos block : Ships.blocksOf(space, deck.ship())) {
                if (space.getBlockEntity(block) instanceof HelmBlockEntity) {
                    helmPos = block.immutable();
                }
            }
            helper.assertTrue(helmPos != null, "no Helm aboard");
            HelmBlockEntity helm = (HelmBlockEntity) space.getBlockEntity(helmPos);
            helper.runAfterDelay(4, () -> {
                try {
                    Map<String, Object> orbit = new HelmPeripheral().getOrbit(helm);
                    helper.assertTrue(orbit != null, "the vessel's Helm reads no orbit at " + distance + " blocks from a found black hole");
                    // The vessel's middle and the body's own velocity, as the pull takes them: not the Helm block's spot, which stands off the middle.
                    Vector3d middleNow = deck.ship().logicalPose().position();
                    double distanceNow = hole.centre().distanceTo(new Vec3(middleNow.x(), middleNow.y(), middleNow.z()));
                    double speedNow = RigidBodyHandle.of(deck.ship()).getLinearVelocity(new Vector3d()).length();
                    helper.assertTrue(near(orbit, "distance", distanceNow, 1e-6) && near(orbit, "speed", speedNow, 0.05),
                            "the vessel's own place and speed read " + orbit + ", it is " + distanceNow + " blocks out going " + speedNow + " blocks a second");
                    helper.assertTrue(near(orbit, "speed", circle, 1.0) && near(orbit, "circularSpeed", circle, 0.5) && near(orbit, "distance", distance, 2.0),
                            "the vessel was sent off at " + circle + " blocks a second from " + distance + " and reads " + orbit);
                    helper.assertTrue(Boolean.TRUE.equals(orbit.get("bound")) && orbit.get("eccentricity") instanceof Double e && e < 0.15
                            && orbit.get("periapsis") instanceof Double near && near > 0.8 * distance && orbit.get("apoapsis") instanceof Double far && far < 1.25 * distance,
                            "a circle's speed gave an orbit that is not nearly round: " + orbit);
                    double lap = OrbitMath.lapSeconds(hole.strength(), distance);
                    helper.assertTrue(orbit.get("period") instanceof Double period && Math.abs(period - lap) < 0.3 * lap, "the lap reads " + orbit.get("period") + ", not near " + lap);
                    // Phase 5's reading, from the black hole's own bands: half the reach out is the working band's outer side (10 r of 20 r),
                    // so the band is read from where the vessel's middle is now, not taken for granted.
                    String band = com.voidreclaimer.space.OrbitRules.band(distanceNow, hole.edge(), hole.innerBand(), hole.workingBand(), hole.reach()).name()
                            .toLowerCase(java.util.Locale.ROOT);
                    helper.assertTrue(band.equals(orbit.get("band")) && (band.equals("working") || band.equals("outer")),
                            "a vessel " + distanceNow + " blocks out reads the band " + orbit.get("band") + ", not " + band);
                    helper.assertTrue(near(orbit, "innerBand", hole.innerBand(), 1e-9) && near(orbit, "workingBand", hole.workingBand(), 1e-9)
                            && near(orbit, "innerBandR", hole.innerBand() / hole.edge(), 1e-9) && near(orbit, "workingBandR", hole.workingBand() / hole.edge(), 1e-9),
                            "the black hole's bands read " + orbit + ", not " + hole.innerBand() + " and " + hole.workingBand());
                    helper.assertTrue(orbit.get("periapsis") instanceof Double closest && near(orbit, "periapsisMargin", closest - hole.innerBand(), 1e-9)
                            && near(orbit, "periapsisMarginR", (closest - hole.innerBand()) / hole.edge(), 1e-9) && (Double) orbit.get("periapsisMargin") > 0,
                            "a nearly round orbit half the reach out should pass well outside the inner band: " + orbit);
                    helper.assertTrue(Boolean.TRUE.equals(orbit.get("staysInReach")), "a nearly round orbit half the reach out stays in reach: " + orbit);
                    // The reach cuts the pull off (n1129d-bh5-reach): the escape speed is the one that reaches it going straight out, and the
                    // circle, faster than that sideways, is still bound.
                    helper.assertTrue(near(orbit, "escapeSpeed", OrbitMath.escapeSpeed(hole.strength(), distanceNow, hole.reach()), 1e-6)
                            && Boolean.TRUE.equals(orbit.get("bound")), "the escape speed or bound does not count the reach of " + hole.reach() + ": " + orbit);
                    helper.succeed();
                } finally {
                    deck.remove(space);
                    BlackHoles.forget(space, hole.spot());
                }
            });
        });
    }

    /** Whether {@code row} has a number under {@code key} within {@code tolerance} of {@code expected}. */
    private static boolean near(Map<String, Object> row, String key, double expected, double tolerance) {
        return row.get(key) instanceof Double value && Math.abs(value - expected) <= tolerance;
    }

    /** The {@code vr_black_hole_found} events {@code computer} heard of {@code hole}, found by its middle. */
    private static List<Object[]> told(CCPeripheralGameTests.TestComputer computer, BlackHoles.Hole hole) {
        Vec3 centre = hole.centre();
        List<Object[]> out = new ArrayList<>();
        for (Object[] event : computer.events) {
            if (CCEventBridge.BLACK_HOLE_FOUND.equals(event[0]) && event.length >= 5 && Double.valueOf(centre.x).equals(event[2])
                    && Double.valueOf(centre.y).equals(event[3]) && Double.valueOf(centre.z).equals(event[4])) {
                out.add(event);
            }
        }
        return out;
    }

    /** The row of {@code list} for {@code hole}, by its middle, or null. */
    @Nullable
    private static Map<String, Object> row(List<Map<String, Object>> list, BlackHoles.Hole hole) {
        Vec3 centre = hole.centre();
        for (Map<String, Object> row : list) {
            if (Double.valueOf(centre.x).equals(row.get("x")) && Double.valueOf(centre.y).equals(row.get("y")) && Double.valueOf(centre.z).equals(row.get("z"))) {
                return row;
            }
        }
        return null;
    }
}
