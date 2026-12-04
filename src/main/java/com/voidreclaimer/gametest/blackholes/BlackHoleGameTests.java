package com.voidreclaimer.gametest.blackholes;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.blackhole.BlackHoleKind;
import com.voidreclaimer.api.blackhole.ExtractorYield;
import com.voidreclaimer.blackhole.BlackHoleField;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.blackhole.BuiltinBlackHoles;
import com.voidreclaimer.blackhole.BlackHolePull;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import org.joml.Vector3d;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Black holes (`docs/design/plans.md`, "Black holes and the Matter Extractor"), Phase 1: their kinds, from data, where they lie and what a level keeps of each. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BlackHoleGameTests {
    private BlackHoleGameTests() {}

    /** The shipped kinds load from the mod's data, and a pack's kind loads beside them with every field it set. */
    @GameTest(template = "empty")
    public static void blackHoleKindsLoadFromData(GameTestHelper helper) {
        var kinds = helper.getLevel().registryAccess().registryOrThrow(VoidReclaimerRegistries.BLACK_HOLE_KIND);
        BuiltinBlackHoles.ALL.forEach((key, kind) -> {
            BlackHoleKind loaded = kinds.get(key);
            helper.assertTrue(kind.equals(loaded), "the shipped kind " + key.location() + " loaded as " + loaded + ", not " + kind);
        });
        BlackHoleKind test = kinds.get(ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "test_hole"));
        BlackHoleKind meant = new BlackHoleKind(4.0, 0, 0.5, 1.5, 6.0, 12.0).withExtractor(ExtractorYield.of(2.0, java.util.Map.of(
                ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "plasma"), 30f, VoidReclaimer.id("metallic"), 15f)));
        helper.assertTrue(meant.equals(test), "the test pack's kind loaded as " + test);
        helper.succeed();
    }

    /**
     * A kind's {@code extractor} block (black holes Phase 6): a pack's kind that names no loot table rolls its own,
     * {@code <namespace>:black_hole/<kind>}, and the shipped kinds' own tables are there and give something on every roll.
     */
    @GameTest(template = "empty")
    public static void aKindsExtractorRollsItsOwnLootTable(GameTestHelper helper) {
        var kinds = helper.getLevel().registryAccess().registryOrThrow(VoidReclaimerRegistries.BLACK_HOLE_KIND);
        var server = helper.getLevel().getServer();
        java.util.Collection<ResourceLocation> tables = server.reloadableRegistries().getKeys(net.minecraft.core.registries.Registries.LOOT_TABLE);
        ResourceLocation testId = ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "test_hole");
        ExtractorYield test = kinds.get(testId).extractor().orElseThrow(() -> new IllegalStateException("the test pack's kind has no extractor"));
        var testTable = test.lootTable(testId);
        helper.assertTrue(testTable.location().equals(ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "black_hole/test_hole")),
                "the test pack's kind rolls " + testTable.location() + ", not its own table");
        var rolled = roll(helper, testTable);
        helper.assertTrue(rolled.size() == 1 && rolled.get(0).is(net.minecraft.world.item.Items.AMETHYST_SHARD) && rolled.get(0).getCount() == 3,
                "the test pack's kind's table gave " + rolled);
        BuiltinBlackHoles.ALL.forEach((key, kind) -> {
            ExtractorYield shipped = kind.extractor().orElseThrow(() -> new IllegalStateException(key.location() + " yields nothing"));
            var table = shipped.lootTable(key.location());
            helper.assertTrue(tables.contains(table.location()), "the shipped kind " + key.location() + " rolls " + table.location()
                    + ", which is not there");
            for (int i = 0; i < 20; i++) {
                var found = roll(helper, table);
                helper.assertTrue(found.size() == 1 && !found.get(0).isEmpty(), "a roll of " + table.location() + " gave " + found);
            }
        });
        helper.succeed();
    }

    private static java.util.List<net.minecraft.world.item.ItemStack> roll(GameTestHelper helper,
                                                                        net.minecraft.resources.ResourceKey<net.minecraft.world.level.storage.loot.LootTable> key) {
        var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(helper.getLevel())
                .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, helper.absoluteVec(Vec3.ZERO))
                .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST);
        return helper.getLevel().getServer().reloadableRegistries().getLootTable(key).getRandomItems(params);
    }

    /** Deep space has black holes where its seed says, none near spawn and none of a kind that is never placed; other levels have none. */
    @GameTest(template = "empty")
    public static void blackHolesLieWhereTheSeedSays(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoleField field = BlackHoles.fieldOf(space);
        helper.assertTrue(field != null, "deep space has no black holes");
        helper.assertTrue(BlackHoles.fieldOf(helper.getLevel().getServer().overworld()) == null, "the overworld has black holes");
        Vec3 spawn = new Vec3(Config.SPAWN_X.get() + 0.5, Config.SPAWN_Y.get(), Config.SPAWN_Z.get() + 0.5);
        BlackHoles.Hole hole = BlackHoles.nearest(space, spawn, 3);
        helper.assertTrue(hole != null, "no black hole within three regions of spawn");
        double across = Math.hypot(hole.centre().x - spawn.x, hole.centre().z - spawn.z);
        helper.assertTrue(across >= Config.BLACK_HOLE_CLEARANCE.get(), "a black hole lies " + across + " blocks from spawn");
        helper.assertTrue(hole.spot().equals(field.in(hole.spot().regionX(), hole.spot().regionZ())), "the nearest isn't its region's: " + hole);
        int found = 0;
        for (int rx = -6; rx <= 6; rx++) {
            for (int rz = -6; rz <= 6; rz++) {
                BlackHoleField.Spot spot = field.in(rx, rz);
                if (spot != null) {
                    found++;
                    helper.assertTrue(spot.kind().getNamespace().equals(VoidReclaimer.MOD_ID), "a kind of weight 0 was placed: " + spot);
                }
            }
        }
        helper.assertTrue(found >= 160, "only " + found + " of 169 regions hold a black hole");
        BlackHoles.Hole again = BlackHoles.nearest(space, spawn, 3);
        helper.assertTrue(hole.equals(again), "asked twice, the nearest moved: " + hole + " then " + again);
        helper.succeed();
    }

    /**
     * A level keeps a black hole's mass, which sizes its edge, pull and reach, and the kind it was when the row was written, whatever the
     * seed would place there now; a row of a kind that is gone keeps its place and shows no black hole.
     */
    @GameTest(template = "empty")
    public static void aBlackHoleKeepsItsMassAndItsKind(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = BlackHoles.nearest(space, new Vec3(Config.SPAWN_X.get(), Config.SPAWN_Y.get(), Config.SPAWN_Z.get()), 3);
        helper.assertTrue(hole != null && hole.mass() == 1.0, "the nearest black hole starts at its kind's mass: " + hole);
        try {
            BlackHoles.setMass(space, hole, 1.5);
            BlackHoles.Hole grown = BlackHoles.of(space, hole.spot());
            helper.assertTrue(grown != null && grown.mass() == 1.5, "the mass wasn't kept: " + grown);
            helper.assertTrue(Math.abs(grown.edge() - 1.5 * hole.kind().radius()) < 1.0e-9, "its edge didn't grow with it: " + grown.edge());
            helper.assertTrue(grown.strength() > hole.strength() && grown.reach() > hole.reach(), "its pull and reach didn't grow with it");
            var kinds = space.registryAccess().registryOrThrow(VoidReclaimerRegistries.BLACK_HOLE_KIND);
            ResourceLocation testKind = ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "test_hole");
            BlackHoles.setMass(space, new BlackHoles.Hole(hole.spot(), testKind, kinds.get(testKind), 1.0), 1.0);
            BlackHoles.Hole kept = BlackHoles.of(space, hole.spot());
            helper.assertTrue(kept != null && kept.kindId().equals(testKind) && kept.kind().radius() == 4.0, "the saved kind didn't win: " + kept);
            ResourceLocation gone = ResourceLocation.fromNamespaceAndPath("gone_mod", "hole");
            BlackHoles.setMass(space, new BlackHoles.Hole(hole.spot(), gone, hole.kind(), 1.0), 1.0);
            helper.assertTrue(BlackHoles.of(space, hole.spot()) == null, "a black hole of a kind that is gone still shows");
        } finally {
            BlackHoles.setMass(space, hole, 1.0);
        }
        helper.succeed();
    }

    /**
     * A black hole pulls a vessel in its reach toward its middle, by GM over the distance squared (black holes Phase 2); one beyond its
     * reach it leaves be, and one inside its edge is the edge's: gone ({@code BlackHoleShips}). Three still decks by the black hole nearest spawn.
     * A batch of its own, so the mass test above never changes the black hole under it.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "black_hole_pull")
    public static void aBlackHolePullsAVesselInItsReach(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = BlackHoles.nearest(space, new Vec3(Config.SPAWN_X.get() + 0.5, Config.SPAWN_Y.get(), Config.SPAWN_Z.get() + 0.5), 3);
        helper.assertTrue(hole != null, "no black hole within three regions of spawn");
        double drag = Config.SHIP_CLOUD_DRAG.get();
        // A dust cloud's drag would slow the deck: off for the test, put back after.
        Config.SHIP_CLOUD_DRAG.set(0.0);
        double out = 10 * hole.edge();
        BlockPos near = BlockPos.containing(hole.centre().add(out, 0, 0));
        BlockPos far = BlockPos.containing(hole.centre().add(-(hole.reach() + 24), 0, 0));
        BlockPos inside = BlockPos.containing(hole.centre().add(0, 0, hole.edge() / 2));
        TestAreas.inEntityTickingArea(helper, space, near, 2, () -> TestAreas.inEntityTickingArea(helper, space, far, 2,
                () -> TestAreas.inEntityTickingArea(helper, space, inside, 2, () -> {
            ServerSubLevel pulled = deck(helper, space, near);
            ServerSubLevel beyond = deck(helper, space, far);
            ServerSubLevel within = deck(helper, space, inside);
            within.setName("vr_test_edge_within");
            Vec3 from = centre(pulled);
            helper.runAfterDelay(20, () -> {
                try {
                    Vec3 toward = hole.centre().subtract(from).normalize();
                    Vec3 speed = speed(pulled);
                    // Over a second (20 ticks), at about the distance it started at: GM / d squared, toward the middle.
                    double d = from.distanceTo(hole.centre());
                    double expected = hole.strength() / (d * d);
                    String seen = String.format(Locale.ROOT, "%.1f blocks out from a %s of edge %.1f: %.3f b/s toward it, %.3f across, expected about %.3f",
                            d, hole.kindId(), hole.edge(), speed.dot(toward), speed.subtract(toward.scale(speed.dot(toward))).length(), expected);
                    VoidReclaimer.LOGGER.info("BLACK HOLE pull: {}", seen);
                    helper.assertTrue(Math.abs(speed.dot(toward) - expected) < 0.15 * expected && speed.subtract(toward.scale(speed.dot(toward))).length() < 0.05 * expected,
                            "a vessel in reach wasn't pulled as it should be: " + seen);
                    helper.assertTrue(speed(beyond).length() < 0.01, "a vessel beyond the reach was pulled: " + speed(beyond));
                    // Removed on an unload too: the edge's own event says it was the edge.
                    helper.assertTrue(within.isRemoved() && TestEventListeners.SHIPS_AT_EDGE.remove("vr_test_edge_within"), "a vessel inside the edge was left there");
                    helper.assertTrue(BlackHolePull.change(hole, hole.centre().add(out, 0, 0), 1.0).length() > 0, "the pull reads nothing in reach");
                    helper.succeed();
                } finally {
                    Config.SHIP_CLOUD_DRAG.set(drag);
                    SubLevelContainer ships = SubLevelContainer.getContainer(space);
                    for (ServerSubLevel ship : new ServerSubLevel[] {pulled, beyond, within}) {
                        if (!ship.isRemoved()) {
                            ships.removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                        }
                    }
                }
            });
        })));
    }

    /**
     * {@code debug orbit} reads the real black hole nearest where it is run (black holes Phase 5): two decks 5 edge radii out from the
     * black hole nearest spawn, one at rest and one sent across at a circle's speed there, read after a quarter second. The one at rest
     * falls straight in, bound but with its closest pass at the middle, so it dips into the inner band; the other is in orbit, in the
     * working band. A batch of its own, as the pull's.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "black_hole_orbit_readout")
    public static void debugOrbitReadsTheRealBlackHoleNearest(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = BlackHoles.nearest(space, new Vec3(Config.SPAWN_X.get() + 0.5, Config.SPAWN_Y.get(), Config.SPAWN_Z.get() + 0.5), 3);
        helper.assertTrue(hole != null, "no black hole within three regions of spawn");
        double out = 5 * hole.edge();
        BlockPos still = BlockPos.containing(hole.centre().add(0, 0, out));
        BlockPos circling = BlockPos.containing(hole.centre().add(0, 0, -out));
        TestAreas.inEntityTickingArea(helper, space, still, 2, () -> TestAreas.inEntityTickingArea(helper, space, circling, 2, () -> {
            ServerSubLevel falling = deck(helper, space, still);
            falling.setName("vr_test_orbit_still");
            ServerSubLevel orbiting = deck(helper, space, circling);
            orbiting.setName("vr_test_orbit_circle");
            double circle = com.voidreclaimer.space.OrbitMath.circularSpeed(hole.strength(), centre(orbiting).distanceTo(hole.centre()));
            RigidBodyHandle.of(orbiting).addLinearAndAngularVelocity(new Vector3d(circle, 0.0, 0.0), new Vector3d());
            Runnable tidy = () -> {
                SubLevelContainer ships = SubLevelContainer.getContainer(space);
                for (ServerSubLevel ship : new ServerSubLevel[] {falling, orbiting}) {
                    if (!ship.isRemoved()) {
                        ships.removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                    }
                }
            };
            helper.runAfterDelay(5, () -> {
                try {
                    java.util.List<String> lines = com.voidreclaimer.debug.OrbitReadout.lines(space, hole.centre().add(out, 0, 0));
                    String all = String.join("\n", lines);
                    String at = lines.stream().filter(line -> line.startsWith("vr_test_orbit_still:")).findFirst().orElse(null);
                    String round = lines.stream().filter(line -> line.startsWith("vr_test_orbit_circle:")).findFirst().orElse(null);
                    String key = " (region " + hole.spot().regionX() + " " + hole.spot().regionZ() + "), ";
                    helper.assertTrue(lines.stream().anyMatch(line -> line.startsWith("Black hole " + hole.kindId() + " at ") && line.contains(key)),
                            "no black hole line naming its region, the hole's key:\n" + all);
                    helper.assertTrue(lines.get(lines.size() - 1).startsWith("Wakes away from their rows since this level loaded: "), "no line for wakes away from their rows:\n" + all);
                    helper.assertTrue(at != null && at.contains("not in orbit: dips into the inner band") && at.contains("(5.0") && at.contains("working band"),
                            "the deck at rest:\n" + all);
                    helper.assertTrue(round != null && round.contains("; in orbit, margin ") && round.contains("working band") && !round.contains("leaves the reach"),
                            "the deck at a circle's speed:\n" + all);
                    helper.assertTrue(round.endsWith(", its row evictable") && lines.stream().anyMatch(line -> line.startsWith("Remembered speeds in this level: ")),
                            "the deck's remembered row, or the line counting the rows:\n" + all);
                    // Read once, the circling deck comes down now, while its chunks are still loaded. Left to fly on, it was out of them by the
                    // tidy-up, which skips a deck no longer loaded, so it stayed in orbit in the saved chunks: a later batch round this black hole
                    // loaded it, the orbit catch-up put it on the same ring, and it knocked another test's deck into the hole (the full CI of
                    // b387d3586, batch order seed 213040896, anAnchorThatCannotPayLetsItsStationDriftInSlowlyAndHoldsItAgainWhenCharged).
                    SubLevelContainer.getContainer(space).removeSubLevel(orbiting, SubLevelRemovalReason.REMOVED);
                } catch (RuntimeException | AssertionError e) {
                    tidy.run();
                    throw e;
                }
            });
            // Two looks of the server's watch on (once a second, the first skipped as an arrival; n1129h-debug-orbit-watch): the falling deck,
            // which stays in its loaded chunks (the circling one is gone since the first look), is watched round this black hole, its
            // last look judged, with no look toward coming into orbit of the five that needs (the run's counting: OrbitWatchTest).
            helper.runAfterDelay(45, () -> {
                try {
                    java.util.List<String> lines = com.voidreclaimer.debug.OrbitReadout.lines(space, hole.centre().add(out, 0, 0));
                    String all = String.join("\n", lines);
                    String at = lines.stream().filter(line -> line.startsWith("vr_test_orbit_still:")).findFirst().orElse(null);
                    String run = "counted in neither, 0 of " + Config.BLACK_HOLE_ORBIT_ENTER_SECONDS.get() + " looks in a row toward coming into orbit, watched round "
                            + hole.kindId() + " at ";
                    helper.assertTrue(at != null && at.contains(run) && !at.contains("judged nothing"), "the falling deck's watch, two looks on:\n" + all);
                    helper.succeed();
                } finally {
                    tidy.run();
                }
            });
        }));
    }

    /** A still 3 x 3 iron deck at {@code pos}, made a ship. */
    private static ServerSubLevel deck(GameTestHelper helper, ServerLevel space, BlockPos pos) {
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-1, 0, -1), pos.offset(1, 0, 1))) {
            space.setBlock(at, Blocks.IRON_BLOCK.defaultBlockState(), 2);
        }
        var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(pos, space, 100, null);
        ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(space, pos, gathered.blocks(), gathered.boundingBox());
        helper.assertTrue(ship != null, "the deck at " + pos + " was not made");
        ship.setName("vr_test_black_hole_pull");
        return ship;
    }

    private static Vec3 centre(ServerSubLevel ship) {
        var at = ship.logicalPose().position();
        return new Vec3(at.x(), at.y(), at.z());
    }

    private static Vec3 speed(ServerSubLevel ship) {
        Vector3d v = RigidBodyHandle.of(ship).getLinearVelocity(new Vector3d());
        return new Vec3(v.x, v.y, v.z);
    }
}
