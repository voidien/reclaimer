package com.voidreclaimer.gametest.blackholes;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blackhole.BlackHoleTides;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.hull.HullGrade;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.station.StationAssembly;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A black hole's inner band breaks hull blocks (black holes Phase 2, {@code blackhole/BlackHoleTides}), by the black hole nearest spawn,
 * in the pull's batch. The pull draws these vessels in fast (108 / k^2 blocks a second squared at k edge radii), so each is looked at in
 * the band's first look, a quarter of a second at most, and taken away before the edge can take it. Their spots keep apart from the edge
 * tests' (the falling vessel on -x, the crewed beam at x = 0 on -z, the spared one on +x, the skipping and jumping ones above), whose
 * vessels the test listener keeps whole in the band, and from the loose things' below the middle. Each block a tear breaks costs one
 * tear up to stone's hardness and more for a harder one ({@code blackHoles.tearHardness}), so the beams are light alloy plate, one tear
 * a block, where a test counts what breaks.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BlackHoleTidesGameTests {
    private static final String BEAM = "vr_test_tear_beam";
    private static final String PROOF = "vr_test_tear_proof";
    private static final String OUTSIDE = "vr_test_tear_outside";
    private static final String SOFT = "vr_test_tear_soft";
    private static final String HARD = "vr_test_tear_hard";
    private static final String POSED = "vr_test_tear_posed";
    /** How many blocks long each of the hardness test's two beams is. */
    private static final int LONG = 6;

    private BlackHoleTidesGameTests() {}

    /**
     * A light alloy beam along x, an edge radius out on -z, from nine tenths of an edge radius to past the band's outer side: the band's first
     * look breaks only its blocks nearest the black hole, a few of them, and drops them as a crash would; the rest, and the end beyond
     * the band, stay.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "black_hole_pull")
    public static void theInnerBandBreaksAVesselsNearestBlocksFirst(GameTestHelper helper) {
        BlackHoles.Hole hole = hole(helper);
        ServerLevel space = TestPlayers.deepSpace(helper);
        double r = hole.edge();
        double band = hole.innerBand();
        int near = (int) Math.ceil(0.9 * r);
        int far = (int) Math.ceil(Math.sqrt((band + 2) * (band + 2) - r * r));
        BlockPos base = BlockPos.containing(hole.centre().add(0, 0, -r));
        TestAreas.inEntityTickingArea(helper, space, base.offset((near + far) / 2, 0, 0), 3, () -> {
            for (int x = near; x <= far; x++) {
                space.setBlock(base.offset(x, 0, 0), plate(HullGrade.LIGHT_ALLOY), 2);
            }
            ServerSubLevel ship = assemble(helper, space, base.offset(near, 0, 0), BEAM);
            List<BlockPos> order = new ArrayList<>(StationAssembly.blocksOf(space, ship));
            order.sort(Comparator.comparingDouble(pos -> ship.logicalPose().transformPosition(Vec3.atCenterOf(pos)).distanceTo(hole.centre())));
            helper.assertTrue(order.size() == far - near + 1, "the beam was made of " + order.size() + " blocks, not " + (far - near + 1));
            helper.assertTrue(world(ship, order.get(order.size() - 1)).distanceTo(hole.centre()) > band, "the beam's far end is in the band");
            Vec3 nearWorld = world(ship, order.get(0));
            Vec3 nearPlot = Vec3.atCenterOf(order.get(0));
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(TestEventListeners.SHIPS_TORN.contains(BEAM), "the band never came to the beam"))
                    .thenExecute(() -> {
                        try {
                            helper.assertTrue(!ship.isRemoved(), "the beam was gone before its blocks were looked at");
                            int gone = 0;
                            while (gone < order.size() && space.getBlockState(order.get(gone)).isAir()) {
                                gone++;
                            }
                            helper.assertTrue(gone >= 1, "the band broke none of the beam's blocks nearest the black hole");
                            BlockState light = plate(HullGrade.LIGHT_ALLOY);
                            helper.assertTrue(gone < order.size() / 2, "the band's first look broke " + gone + " of the beam's " + order.size() + " blocks");
                            for (int i = gone; i < order.size(); i++) {
                                helper.assertTrue(space.getBlockState(order.get(i)).is(light.getBlock()),
                                        "the band broke the beam's block " + i + " from the near end before block " + gone);
                            }
                            helper.assertTrue(!drops(space, nearWorld, nearPlot, light.getBlock().asItem()).isEmpty(), "the beam's broken blocks dropped nothing");
                        } finally {
                            SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                            drops(space, nearWorld, nearPlot, plate(HullGrade.LIGHT_ALLOY).getBlock().asItem()).forEach(Entity::discard);
                            TestEventListeners.SHIPS_TORN.remove(BEAM);
                        }
                        helper.succeed();
                    });
        });
    }

    /**
     * Three vessels: a deck deep in the band that an addon keeps whole ({@code ShipTornByBlackHoleEvent} cancelled), a lone launch
     * pad in the band, which no crash breaks ({@code #void_reclaimer:crash_proof}), and a deck just beyond the band. The band's look
     * asks about the kept deck and breaks nothing of it, never asks about the pad or breaks it, and leaves the deck outside alone.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "black_hole_pull")
    public static void theInnerBandLeavesAloneWhatAnAddonKeepsWhatNoCrashBreaksAndWhatLiesOutside(GameTestHelper helper) {
        BlackHoles.Hole hole = hole(helper);
        ServerLevel space = TestPlayers.deepSpace(helper);
        double r = hole.edge();
        BlockPos keptAt = diagonal(hole, 1.8 * r, 1, 1);
        BlockPos proofAt = diagonal(hole, 1.5 * r, -1, -1);
        BlockPos outsideAt = diagonal(hole, hole.innerBand() + 10, -1, 1);
        TestAreas.inEntityTickingArea(helper, space, keptAt, 3, () -> TestAreas.inEntityTickingArea(helper, space, proofAt, 3,
                () -> TestAreas.inEntityTickingArea(helper, space, outsideAt, 3, () -> {
                    platform(space, keptAt);
                    ServerSubLevel kept = assemble(helper, space, keptAt, TestEventListeners.KEPT_WHOLE);
                    space.setBlock(proofAt, ModBlocks.LAUNCH_PAD.get().defaultBlockState(), 2);
                    ServerSubLevel proof = assemble(helper, space, proofAt, PROOF);
                    List<BlockPos> pad = StationAssembly.blocksOf(space, proof);
                    platform(space, outsideAt);
                    ServerSubLevel outside = assemble(helper, space, outsideAt, OUTSIDE);
                    helper.assertTrue(pad.size() == 1, "the pad's vessel was made of " + pad.size() + " blocks, not 1");
                    helper.startSequence()
                            .thenWaitUntil(() -> helper.assertTrue(TestEventListeners.SHIPS_TORN.contains(TestEventListeners.KEPT_WHOLE),
                                    "the band never came to the deck an addon keeps"))
                            .thenExecute(() -> {
                                try {
                                    int left = StationAssembly.blocksOf(space, kept).size();
                                    helper.assertTrue(!kept.isRemoved() && left == 9, "the band broke a deck an addon keeps: " + left + " of 9 blocks left");
                                    helper.assertTrue(!proof.isRemoved() && space.getBlockState(pad.get(0)).is(ModBlocks.LAUNCH_PAD.get()),
                                            "the band broke a launch pad, which no crash breaks");
                                    helper.assertTrue(!TestEventListeners.SHIPS_TORN.contains(PROOF), "an addon was asked about a launch pad, which no crash breaks");
                                    int outer = StationAssembly.blocksOf(space, outside).size();
                                    helper.assertTrue(!outside.isRemoved() && outer == 9, "the band broke a deck beyond it: " + outer + " of 9 blocks left");
                                    helper.assertTrue(!TestEventListeners.SHIPS_TORN.contains(OUTSIDE), "an addon was asked about a deck beyond the band");
                                } finally {
                                    SubLevelContainer ships = SubLevelContainer.getContainer(space);
                                    for (ServerSubLevel ship : List.of(kept, proof, outside)) {
                                        if (!ship.isRemoved()) {
                                            ships.removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                                        }
                                    }
                                    TestEventListeners.SHIPS_TORN.removeAll(List.of(TestEventListeners.KEPT_WHOLE, PROOF, OUTSIDE));
                                }
                                helper.succeed();
                            });
                })));
    }

    /**
     * Two beams of light alloy plate, mirror images of each other below the black hole's middle, an edge radius down and an edge radius
     * out on +z, one along +x and one along -x, so the band's look owes both the same: the second's block nearest the black hole is
     * armored plate, five tears and more to break. The look that breaks the soft beam's nearest blocks breaks nothing of the hard one:
     * its armored plate holds, the plates behind it wait, and no addon is asked about them.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "black_hole_pull")
    public static void aHardBlockHoldsAndTheBlocksBehindItWait(GameTestHelper helper) {
        BlackHoles.Hole hole = hole(helper);
        ServerLevel space = TestPlayers.deepSpace(helper);
        double r = hole.edge();
        BlockPos base = BlockPos.containing(hole.centre().add(0, -r, r));
        BlockState light = plate(HullGrade.LIGHT_ALLOY);
        BlockState armored = plate(HullGrade.ARMORED);
        TestAreas.inEntityTickingArea(helper, space, base, 3, () -> {
            for (int i = 1; i <= LONG; i++) {
                space.setBlock(base.offset(i, 0, 0), light, 2);
                space.setBlock(base.offset(-i, 0, 0), i == 1 ? armored : light, 2);
            }
            ServerSubLevel soft = assemble(helper, space, base.offset(1, 0, 0), SOFT);
            ServerSubLevel hard = assemble(helper, space, base.offset(-1, 0, 0), HARD);
            List<BlockPos> softLine = line(space, soft, hole);
            List<BlockPos> hardLine = line(space, hard, hole);
            helper.assertTrue(softLine.size() == LONG && hardLine.size() == LONG, "the beams were made of " + softLine.size() + " and "
                    + hardLine.size() + " blocks, not " + LONG);
            double softNear = world(soft, softLine.get(0)).distanceTo(hole.centre());
            double hardNear = world(hard, hardLine.get(0)).distanceTo(hole.centre());
            helper.assertTrue(Math.abs(softNear - hardNear) < 1.0e-6 && softNear < hole.innerBand(), "the beams do not lie alike in the band: "
                    + softNear + " and " + hardNear + " blocks from the middle");
            helper.assertTrue(space.getBlockState(hardLine.get(0)).is(armored.getBlock()), "the hard beam's block nearest the black hole is not armored plate");
            Vec3 softWorld = world(soft, softLine.get(0));
            Vec3 softPlot = Vec3.atCenterOf(softLine.get(0));
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(TestEventListeners.SHIPS_TORN.contains(SOFT), "the band never came to the soft beam"))
                    .thenExecute(() -> {
                        try {
                            helper.assertTrue(!soft.isRemoved() && !hard.isRemoved(), "a beam was gone before its blocks were looked at");
                            helper.assertTrue(space.getBlockState(softLine.get(0)).isAir(), "the band broke none of the soft beam's blocks");
                            helper.assertTrue(space.getBlockState(hardLine.get(0)).is(armored.getBlock()),
                                    "the armored plate broke in the look that broke the soft beam's plate, one tear");
                            for (int i = 1; i < hardLine.size(); i++) {
                                helper.assertTrue(space.getBlockState(hardLine.get(i)).is(light.getBlock()),
                                        "the band broke the hard beam's block " + i + " from the near end behind its armored plate");
                            }
                            helper.assertTrue(!TestEventListeners.SHIPS_TORN.contains(HARD), "an addon was asked about the hard beam's blocks before"
                                    + " the tears could pay for its armored plate");
                        } finally {
                            SubLevelContainer ships = SubLevelContainer.getContainer(space);
                            for (ServerSubLevel ship : List.of(soft, hard)) {
                                if (!ship.isRemoved()) {
                                    ships.removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                                }
                            }
                            drops(space, softWorld, softPlot, light.getBlock().asItem()).forEach(Entity::discard);
                            TestEventListeners.SHIPS_TORN.removeAll(List.of(SOFT, HARD));
                        }
                        helper.succeed();
                    });
        });
    }

    /**
     * The orbit catch-up's split of a look (black holes Phase 5): {@code BlackHoleTides.line} at a pose the vessel is not in, its middle
     * between the edge and the band's outer side on +x, lines up the beam's -x blocks first, the nearest the black hole there, though at
     * its own place the beam has none in the band; and {@code spend} with no drops breaks the two nearest that 2.5 tears pay for and leaves
     * no item anywhere (the owner's answer n1129k-wake-loot: what the catch-up tears off is lost to the black hole). The beam itself lies
     * far out on the -x -z diagonal, where no live look comes.
     */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "black_hole_pull")
    public static void aLookAtAnotherPoseTearsWhereThatPoseWouldAndCanDropNothing(GameTestHelper helper) {
        BlackHoles.Hole hole = hole(helper);
        ServerLevel space = TestPlayers.deepSpace(helper);
        double r = hole.edge();
        double band = hole.innerBand();
        BlockPos base = diagonal(hole, 3 * band + 20, -1, -1);
        TestAreas.inEntityTickingArea(helper, space, base, 3, () -> {
            for (int x = -3; x <= 3; x++) {
                space.setBlock(base.offset(x, 0, 0), plate(HullGrade.LIGHT_ALLOY), 2);
            }
            ServerSubLevel ship = assemble(helper, space, base, POSED);
            try {
                helper.assertTrue(BlackHoleTides.line(space, ship, hole, ship.logicalPose()).isEmpty(), "the beam far out has blocks in the band");
                Pose3d pose = new Pose3d(ship.logicalPose());
                pose.position().set(hole.centre().x + (r + band) / 2.0, hole.centre().y, hole.centre().z);
                List<BlackHoleTides.InBand> line = BlackHoleTides.line(space, ship, hole, pose);
                helper.assertTrue(line.size() >= 3, "only " + line.size() + " of the beam's blocks are in the band at the pose");
                List<BlockPos> order = new ArrayList<>(StationAssembly.blocksOf(space, ship));
                order.sort(Comparator.comparingDouble(pos -> pose.transformPosition(Vec3.atCenterOf(pos)).x));
                for (int i = 0; i < line.size(); i++) {
                    helper.assertTrue(line.get(i).pos().equals(order.get(i)), "the line's block " + i + " is " + line.get(i).pos()
                            + ", not the beam's " + i + "th from its -x end, " + order.get(i));
                }
                Vec3 nearWorld = world(ship, line.get(0).pos());
                Vec3 nearPlot = Vec3.atCenterOf(line.get(0).pos());
                double left = BlackHoleTides.spend(space, ship, hole, line, 0.0, Config.BLACK_HOLE_TEAR_HARDNESS.get(), 0.25, 2.5, false);
                Item plate = plate(HullGrade.LIGHT_ALLOY).getBlock().asItem();
                helper.assertTrue(space.getBlockState(line.get(0).pos()).isAir() && space.getBlockState(line.get(1).pos()).isAir(),
                        "the two nearest blocks at the pose were not torn off");
                for (int i = 2; i < line.size(); i++) {
                    helper.assertTrue(!space.getBlockState(line.get(i).pos()).isAir(), "block " + i + " in line was torn off before the nearer ones paid");
                }
                helper.assertTrue(Math.abs(left - 0.5) < 1e-9, "spend left " + left + " owed, not 0.5");
                helper.assertTrue(drops(space, nearWorld, nearPlot, plate).isEmpty(), "a tear with no drops dropped the torn blocks");
            } finally {
                SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                TestEventListeners.SHIPS_TORN.remove(POSED);
            }
            helper.succeed();
        });
    }

    /** The black hole nearest spawn: the one these tests fly at. */
    private static BlackHoles.Hole hole(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = BlackHoles.nearest(space, new Vec3(Config.SPAWN_X.get() + 0.5, Config.SPAWN_Y.get(), Config.SPAWN_Z.get() + 0.5), 3);
        helper.assertTrue(hole != null, "no black hole within three regions of spawn");
        return hole;
    }

    /** The block {@code distance} out from {@code hole}'s middle, along the diagonal with the signs {@code x} and {@code z}. */
    private static BlockPos diagonal(BlackHoles.Hole hole, double distance, int x, int z) {
        double along = distance / Math.sqrt(2);
        return BlockPos.containing(hole.centre().add(x * along, 0, z * along));
    }

    /** A 3 x 3 deck of light alloy plate, one tear a block, centred on {@code pos}. */
    private static void platform(ServerLevel space, BlockPos pos) {
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-1, 0, -1), pos.offset(1, 0, 1))) {
            space.setBlock(at, plate(HullGrade.LIGHT_ALLOY), 2);
        }
    }

    /** The blocks joined to {@code pos}, made a still ship named {@code name}. */
    private static ServerSubLevel assemble(GameTestHelper helper, ServerLevel space, BlockPos pos, String name) {
        var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(pos, space, 100, null);
        ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(space, pos, gathered.blocks(), gathered.boundingBox());
        helper.assertTrue(ship != null, "the vessel at " + pos + " was not made");
        ship.setName(name);
        return ship;
    }

    /** {@code ship}'s blocks in its plot, the nearest {@code hole}'s middle first. */
    private static List<BlockPos> line(ServerLevel space, ServerSubLevel ship, BlackHoles.Hole hole) {
        List<BlockPos> order = new ArrayList<>(StationAssembly.blocksOf(space, ship));
        order.sort(Comparator.comparingDouble(pos -> world(ship, pos).distanceTo(hole.centre())));
        return order;
    }

    private static Vec3 world(ServerSubLevel ship, BlockPos plot) {
        return ship.logicalPose().transformPosition(Vec3.atCenterOf(plot));
    }

    /** A hull plate block of {@code grade}. */
    private static BlockState plate(HullGrade grade) {
        return ModBlocks.HULL.get(grade.name()).block().get().defaultBlockState();
    }

    /** The {@code dropped} items near {@code world}, a beam's near end where it was, or near {@code plot}, the same in its plot. */
    private static List<ItemEntity> drops(ServerLevel space, Vec3 world, Vec3 plot, Item dropped) {
        List<ItemEntity> out = new ArrayList<>();
        for (AABB box : List.of(new AABB(world, world).inflate(16.0), new AABB(plot, plot).inflate(4.0))) {
            for (ItemEntity item : space.getEntitiesOfClass(ItemEntity.class, box, item -> item.getItem().is(dropped))) {
                if (!out.contains(item)) {
                    out.add(item);
                }
            }
        }
        return out;
    }
}
