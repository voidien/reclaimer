package com.voidreclaimer.gametest.world;

import com.simibubi.create.foundation.utility.BlockHelper;
import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.api.event.RockKeptEvent;
import com.voidreclaimer.api.event.RockTowEvent;
import com.voidreclaimer.asteroid.AsteroidTugBlock;
import com.voidreclaimer.asteroid.AsteroidTugBlockEntity;
import com.voidreclaimer.asteroid.AsteroidTugBlockEntity.Status;
import com.voidreclaimer.asteroid.TowedRocks;
import com.voidreclaimer.debug.ShipSpeed;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.ships.ShipSpeedLimitGameTests;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.station.DockingClampBlock;
import com.voidreclaimer.station.DockingClampBlockEntity;
import com.voidreclaimer.station.StationAssembly;
import com.voidreclaimer.ship.motion.ShipHistory;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/** The Asteroid Tug (`docs/design/plans.md`, the owner's answers on the tug, 2026-11-02). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AsteroidTugGameTests {
    private static final BlockPos AREA = new BlockPos(2_900, 230, 3_500);

    private AsteroidTugGameTests() {}

    /**
     * A tug built into a small ship grabs the rock of the world its face touches: a rock bigger than {@code tug.mostBlocks} stays as it is; one
     * no bigger becomes a ship of its own, held fast where it was, so it comes with the tug's ship when that is pushed aside. Let go, it
     * stays a ship, and the tug's ship leaves it behind.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "asteroid_tug")
    public static void aTugHoldsARockFastAndLetsItGo(GameTestHelper helper) {
        ShipSpeedLimitGameTests.sweepSetup();
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = AREA;
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-12, -12, -12), pos.offset(12, 12, 12))) {
                if (!space.getBlockState(at).isAir()) {
                    space.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                }
            }
            // The ship: a hull block and the tug east of it, facing east.
            space.setBlock(pos, Blocks.IRON_BLOCK.defaultBlockState(), 2);
            space.setBlock(pos.east(), ModBlocks.ASTEROID_TUG.get().defaultBlockState().setValue(AsteroidTugBlock.FACING, Direction.EAST), 2);
            var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(pos, space, 100, null);
            ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(space, pos, gathered.blocks(), gathered.boundingBox());
            helper.assertTrue(ship != null, "the tug's ship was not made");
            // The rock, 3 blocks a side, against the tug's face: placed after the ship is made, so the ship doesn't take it in.
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(2, -1, -1), pos.offset(4, 1, 1))) {
                space.setBlock(at, ModBlocks.ASTEROID_METALLIC.get().defaultBlockState(), 2);
            }
            AsteroidTugBlockEntity tug = tugOf(space, ship);
            helper.assertTrue(tug != null, "no tug aboard the ship");
            int most = Config.TUG_MOST_BLOCKS.get();
            try {
                Config.TUG_MOST_BLOCKS.set(26);
                Status tooBig = tug.grab();
                helper.assertTrue(tooBig == Status.TOO_BIG && !tug.isHolding(), "a rock of 27 blocks, past a most of 26: " + tooBig);
                helper.assertTrue(space.getBlockState(pos.offset(3, 0, 0)).is(ModBlocks.ASTEROID_BLOCKS), "a rock too big to tow moved anyway");
            } finally {
                Config.TUG_MOST_BLOCKS.set(most);
            }
            int shipsBefore = SubLevelContainer.getContainer(space).getAllSubLevels().size();
            Status grabbed = tug.grab();
            helper.assertTrue(grabbed == Status.HOLDING && tug.isHolding() && tug.heldBlocks() == 27, "the grab: " + grabbed + ", " + tug.heldBlocks() + " blocks");
            helper.assertTrue(SubLevelContainer.getContainer(space).getAllSubLevels().size() == shipsBefore + 1, "the rock didn't become a ship");
            helper.assertTrue(space.getBlockState(pos.offset(3, 0, 0)).isAir(), "the rock is still in the world");
            ServerSubLevel rock = SubLevelContainer.getContainer(space).getSubLevel(tug.rock()) instanceof ServerSubLevel held ? held : null;
            helper.assertTrue(rock != null && AsteroidTugBlockEntity.ROCK_NAME.equals(rock.getName()), "the rock's ship: " + (rock == null ? "none" : rock.getName()));
            helper.assertTrue(tug.jointHolds(), "no joint holds the rock");
            // What `debug tug` says of it (idea n1130e-debug-tug), read where the tug stands, in its ship's plot.
            List<String> said = com.voidreclaimer.debug.TugReadout.lines(space, tug.getBlockPos());
            helper.assertTrue(said.equals(List.of(
                    "Asteroid Tug at " + tug.getBlockPos().toShortString() + ", on ship " + ship.getUniqueId().toString().substring(0, 8) + "; status holding",
                    "Holds rock " + tug.rock().toString().substring(0, 8) + " (27 blocks when grabbed) in " + space.dimension().location()
                            + ", loaded; the joint holds it now: yes",
                    "Grabbed by a computer or an addon; powered: no; carried to another level: no; the rock gone for good: no")),
                    "debug tug does not say what the tug holds: " + said);
            Vec3 heldAt = onShip(ship, rock);
            helper.runAfterDelay(5, () -> {
                Vec3 still = onShip(ship, rock);
                helper.assertTrue(still.distanceTo(heldAt) < 0.1, "the rock jumped when grabbed: from " + heldAt + " to " + still + " on the ship");
                // Fast, as the rock, many times the ship's mass, takes most of the push.
                ShipSpeed.set(ship, new Vec3(0.0, 0.0, 20.0));
                Vec3 rockFrom = ShipHistory.centreOfMass(rock);
                helper.runAfterDelay(20, () -> {
                    Vec3 towed = onShip(ship, rock);
                    double rockMoved = ShipHistory.centreOfMass(rock).subtract(rockFrom).z;
                    String seen = String.format(Locale.ROOT, "the rock moved %.2f blocks south; on the ship it is %.3f blocks from where it was held", rockMoved, towed.distanceTo(heldAt));
                    VoidReclaimer.LOGGER.info("TUG held: {}", seen);
                    helper.assertTrue(towed.distanceTo(heldAt) < 0.25 && rockMoved > 0.3, "the rock was not towed: " + seen);
                    Status letGo = tug.release();
                    helper.assertTrue(letGo == Status.RELEASED && !tug.isHolding() && !tug.jointHolds(), "letting go: " + letGo);
                    helper.assertTrue(!rock.isRemoved(), "the rock let go is no ship any more");
                    ShipSpeed.set(ship, new Vec3(0.0, 0.0, -8.0));
                    helper.runAfterDelay(20, () -> {
                        double apart = onShip(ship, rock).distanceTo(heldAt);
                        VoidReclaimer.LOGGER.info("TUG let go: the rock is {} blocks from where it was held", String.format(Locale.ROOT, "%.2f", apart));
                        helper.assertTrue(apart > 0.5, "the rock let go still follows the ship: " + apart + " blocks off");
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * A rock a tug holds is not mined: a body's drill and a Create drill leave its blocks be, until the tug lets it go (the owner's answers
     * on the tug: no mining while towed).
     */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "asteroid_tug")
    public static void aTowedRockCantBeMinedTillLetGo(GameTestHelper helper) {
        ShipSpeedLimitGameTests.sweepSetup();
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = AREA.offset(60, 0, 0);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            Rig rig = rig(helper, space, pos, "vr_test_tow_mined");
            helper.assertTrue(rig.tug().grab() == Status.HOLDING, "the grab: " + rig.tug().status());
            ServerSubLevel rock = (ServerSubLevel) SubLevelContainer.getContainer(space).getSubLevel(rig.tug().rock());
            List<BlockPos> blocks = StationAssembly.blocksOf(space, rock);
            BlockPos block = blocks.isEmpty() ? null : blocks.get(0);
            helper.assertTrue(block != null && TowedRocks.isTowed(space, block), "the held rock's block " + block + " doesn't read as towed");
            helper.assertTrue(!TowedRocks.isTowed(space, Ships.blocksOf(space, rig.ship()).iterator().next()), "the tug's own ship reads as towed");
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 3, pos.getZ() + 0.5);
            try {
                TestPlayers.installModule(player, ModuleKind.TOOL, 0, new ItemStack(ModItems.MECHANICAL_DRILL.get()));
                BlockPos at = block;
                BlockEvent.BreakEvent drilled = NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(space, at, space.getBlockState(at), player));
                helper.assertTrue(drilled.isCanceled() && space.getBlockState(at).is(ModBlocks.ASTEROID_BLOCKS), "a body's drill mined a towed rock");
                BlockHelper.destroyBlock(space, at, 1f);
                helper.assertTrue(space.getBlockState(at).is(ModBlocks.ASTEROID_BLOCKS), "a Create drill mined a towed rock");
                helper.assertTrue(rig.tug().release() == Status.RELEASED && !TowedRocks.isTowed(space, at), "let go, the rock still reads as towed");
                NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(space, at, space.getBlockState(at), player));
                helper.assertTrue(space.getBlockState(at).isAir(), "let go, the rock can't be mined: " + space.getBlockState(at));
            } finally {
                TestPlayers.remove(player);
            }
            helper.succeed();
        });
    }

    /**
     * A tug tells the game bus as it takes a rock and lets it go ({@code RockTowEvent}); a listener that cancels the grab keeps the rock as
     * it is (the test listener refuses every tug on a ship named {@code vr_test_refuse_tow}).
     */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "asteroid_tug")
    public static void aTugTellsOfItsGrabsAndAListenerCanRefuseOne(GameTestHelper helper) {
        ShipSpeedLimitGameTests.sweepSetup();
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = AREA.offset(120, 0, 0);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            Rig rig = rig(helper, space, pos, TestEventListeners.REFUSE_TOW);
            Status refused = rig.tug().grab();
            helper.assertTrue(refused == Status.REFUSED && !rig.tug().isHolding(), "a refused grab: " + refused);
            helper.assertTrue(space.getBlockState(pos.offset(3, 0, 0)).is(ModBlocks.ASTEROID_BLOCKS), "a refused rock moved anyway");
            List<RockTowEvent> told = tows(rig.ship());
            helper.assertTrue(told.size() == 1 && told.get(0) instanceof RockTowEvent.Grab grab && grab.getRock() == null && grab.getBlocks() == 27
                    && grab.getTouched().equals(pos.offset(2, 0, 0)), "told of the refused grab: " + told);
            rig.ship().setName("vr_test_tow_told");
            helper.assertTrue(rig.tug().grab() == Status.HOLDING, "the grab let through: " + rig.tug().status());
            UUID rock = rig.tug().rock();
            helper.assertTrue(rig.tug().release() == Status.RELEASED, "letting go: " + rig.tug().status());
            told = tows(rig.ship());
            helper.assertTrue(told.size() == 3 && told.get(1) instanceof RockTowEvent.Grab && told.get(2) instanceof RockTowEvent.LetGo letGo
                    && letGo.getRock().equals(rock) && !letGo.isLost() && letGo.getReason() == RockTowEvent.LetGo.Reason.RELEASED && letGo.getTugShip().equals(rig.ship().getUniqueId()), "told of the tow: " + told);
            // The rock let go is a ship now, still against the face: taken again as it is, all of its blocks counted.
            Status again = rig.tug().grab();
            helper.assertTrue(again == Status.HOLDING && rock.equals(rig.tug().rock()) && rig.tug().heldBlocks() == 27,
                    "the rock let go, grabbed again: " + again + ", " + rig.tug().heldBlocks() + " blocks");
            told = tows(rig.ship());
            helper.assertTrue(told.size() == 4 && told.get(3) instanceof RockTowEvent.Grab grab && rock.equals(grab.getRock()) && grab.getBlocks() == 27,
                    "told of the second grab: " + told);
            // Broken while it holds, the tug lets go and says why.
            space.setBlock(rig.tug().getBlockPos(), Blocks.AIR.defaultBlockState(), 3);
            told = tows(rig.ship());
            helper.assertTrue(told.size() == 5 && told.get(4) instanceof RockTowEvent.LetGo letGo && letGo.getReason() == RockTowEvent.LetGo.Reason.BROKEN
                    && rock.equals(letGo.getRock()) && !TowedRocks.isTowed(rock), "told of the let-go of a broken tug: " + told);
            helper.succeed();
        });
    }

    /**
     * A tug brings its rock against a Docking Clamp: the clamp takes it into its station as blocks, so the rock is anchored at a base, and
     * the tug lets it go by itself (it reads "anchored" and tells a listener). The rock's blocks are the station's now, and can be mined.
     */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "asteroid_tug")
    public static void aClampTakesATowedRockAndItsTugLetsGo(GameTestHelper helper) {
        ShipSpeedLimitGameTests.sweepSetup();
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = AREA.offset(180, 0, 0);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            DockingClampBlockEntity clamp = clampStation(helper, space, pos).clamp();
            Rig rig = rig(helper, space, pos, "vr_test_tow_anchor");
            helper.assertTrue(rig.tug().grab() == Status.HOLDING, "the grab: " + rig.tug().status());
            UUID rock = rig.tug().rock();
            DockingClampBlockEntity.Status docked = clamp.dock();
            helper.assertTrue(docked == DockingClampBlockEntity.Status.DOCKED && clamp.dockedBlocks().size() == 27,
                    "the clamp took the rock: " + docked + ", " + clamp.dockedBlocks().size() + " blocks");
            helper.assertTrue(!rig.tug().isHolding() && rig.tug().status() == Status.ANCHORED && !TowedRocks.isTowed(rock),
                    "the tug once the rock was anchored: " + rig.tug().status() + (rig.tug().isHolding() ? ", still holding" : ""));
            helper.assertTrue(clamp.dockedBlocks().stream().noneMatch(at -> TowedRocks.isTowed(space, at)), "a block of the anchored rock is still towed");
            List<RockTowEvent> told = tows(rig.ship());
            helper.assertTrue(told.size() == 2 && told.get(1) instanceof RockTowEvent.LetGo letGo && letGo.getRock().equals(rock) && !letGo.isLost() && letGo.getReason() == RockTowEvent.LetGo.Reason.ANCHORED,
                    "told of the let-go: " + told);
            helper.succeed();
        });
    }

    /**
     * A clamp set to keep rocks takes a towed rock as it lies and leaves it a ship: held to the station by a joint, so it moves with the
     * station, while the tug lets go by itself (anchored). Let go, the rock stays a ship.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "asteroid_tug")
    public static void aClampSetToKeepRocksHoldsOneAsAShip(GameTestHelper helper) {
        ShipSpeedLimitGameTests.sweepSetup();
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = AREA.offset(240, 0, 0);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            Station base = clampStation(helper, space, pos);
            DockingClampBlockEntity clamp = base.clamp();
            clamp.setKeepRocks(true);
            Rig rig = rig(helper, space, pos, "vr_test_tow_keep");
            helper.assertTrue(rig.tug().grab() == Status.HOLDING, "the grab: " + rig.tug().status());
            UUID id = rig.tug().rock();
            ServerSubLevel rock = SubLevelContainer.getContainer(space).getSubLevel(id) instanceof ServerSubLevel held ? held : null;
            helper.assertTrue(rock != null, "the rock is no ship");
            DockingClampBlockEntity.Status kept = clamp.dock();
            helper.assertTrue(kept == DockingClampBlockEntity.Status.KEPT && !clamp.isDocked() && id.equals(clamp.keptRock()) && clamp.keptBlocks() == 27
                    && clamp.rockJointHolds(), "the clamp kept the rock: " + kept + ", " + clamp.keptBlocks() + " blocks" + (clamp.isDocked() ? ", docked as blocks" : ""));
            helper.assertTrue(!rock.isRemoved(), "the kept rock is no ship any more");
            List<RockKeptEvent> told = keeps(clamp, base.station());
            helper.assertTrue(told.size() == 1 && told.get(0) instanceof RockKeptEvent.Kept keptEvent && id.equals(keptEvent.getRock()) && keptEvent.getBlocks() == 27
                    && base.station().getUniqueId().equals(keptEvent.getStation()), "told of the keeping: " + told);
            helper.assertTrue(!rig.tug().isHolding() && rig.tug().status() == Status.ANCHORED && !TowedRocks.isTowed(id),
                    "the tug once the rock was kept: " + rig.tug().status() + (rig.tug().isHolding() ? ", still holding" : ""));
            Vec3 heldAt = onShip(base.station(), rock);
            // A few ticks for the joint to settle in, as for the tug's own, then a push.
            helper.runAfterDelay(5, () -> {
            // Fast, as the rock, many times the station's mass, takes most of the push.
            ShipSpeed.set(base.station(), new Vec3(0.0, 0.0, 20.0));
            Vec3 rockFrom = ShipHistory.centreOfMass(rock);
            Vec3 stationFrom = ShipHistory.centreOfMass(base.station());
            helper.runAfterDelay(20, () -> {
                Vec3 now = onShip(base.station(), rock);
                double rockMoved = ShipHistory.centreOfMass(rock).subtract(rockFrom).z;
                double stationMoved = ShipHistory.centreOfMass(base.station()).subtract(stationFrom).z;
                String seen = String.format(Locale.ROOT, "the rock moved %.2f blocks south and the station %.2f; on the station the rock is %.3f blocks from where it was kept",
                        rockMoved, stationMoved, now.distanceTo(heldAt));
                VoidReclaimer.LOGGER.info("CLAMP kept: {}", seen);
                helper.assertTrue(now.distanceTo(heldAt) < 0.25 && rockMoved > 0.3, "the kept rock did not move with the station: " + seen);
                DockingClampBlockEntity.Status letGo = clamp.release();
                helper.assertTrue(letGo == DockingClampBlockEntity.Status.RELEASED && clamp.keptRock() == null && !clamp.rockJointHolds() && !clamp.isHolding(),
                        "letting go: " + letGo);
                helper.assertTrue(!rock.isRemoved(), "the rock let go is no ship any more");
                List<RockKeptEvent> after = keeps(clamp, base.station());
                helper.assertTrue(after.size() == 2 && after.get(1) instanceof RockKeptEvent.LetGo letGoEvent && id.equals(letGoEvent.getRock())
                        && letGoEvent.getReason() == RockKeptEvent.LetGo.Reason.RELEASED, "told of the letting go: " + after);
                ShipSpeed.set(base.station(), new Vec3(0.0, 0.0, -8.0));
                helper.runAfterDelay(20, () -> {
                    double apart = onShip(base.station(), rock).distanceTo(heldAt);
                    helper.assertTrue(apart > 0.5, "the rock let go still follows the station: " + String.format(Locale.ROOT, "%.3f", apart) + " blocks off");
                    removeAll(helper, space, "the kept rock's test", rig.ship(), rock, base.station());
                    helper.succeed();
                });
            });
            });
        });
    }

    /** A clamp broken while it keeps a rock lets the rock go, still a ship, and tells addons it was broken (no computer is left to tell). */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "asteroid_tug")
    public static void aBrokenClampLetsItsKeptRockGoAndSaysSo(GameTestHelper helper) {
        ShipSpeedLimitGameTests.sweepSetup();
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = AREA.offset(240, 0, 80);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            Station base = clampStation(helper, space, pos);
            DockingClampBlockEntity clamp = base.clamp();
            clamp.setKeepRocks(true);
            Rig rig = rig(helper, space, pos, "vr_test_tow_keep_broken");
            helper.assertTrue(rig.tug().grab() == Status.HOLDING, "the grab: " + rig.tug().status());
            helper.assertTrue(clamp.dock() == DockingClampBlockEntity.Status.KEPT, "the clamp didn't keep the rock: " + clamp.status());
            UUID id = clamp.keptRock();
            BlockPos at = clamp.getBlockPos();
            space.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
            List<RockKeptEvent> told = TestEventListeners.ROCK_KEEPS.stream().filter(event -> event.getLevel() == space && event.getClamp().equals(at)
                    && base.station().getUniqueId().equals(event.getStation())).toList();
            helper.assertTrue(told.size() == 2 && told.get(1) instanceof RockKeptEvent.LetGo broken && id.equals(broken.getRock())
                    && broken.getReason() == RockKeptEvent.LetGo.Reason.BROKEN, "told of a broken clamp's let-go: " + told);
            ServerSubLevel rock = SubLevelContainer.getContainer(space).getSubLevel(id) instanceof ServerSubLevel held ? held : null;
            helper.assertTrue(rock != null && !rock.isRemoved(), "the rock is no ship any more");
            removeAll(helper, space, "the broken clamp's test", rig.ship(), rock, base.station());
            helper.succeed();
        });
    }

    /**
     * A rock whose ship is removed for good (a command, an addon) is lost: its tug, and a clamp keeping it as a ship, let it go and read
     * "lost", rather than holding a ship that will never load again. The tug tells a listener the let-go was a loss.
     */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "asteroid_tug")
    public static void aRockRemovedForGoodIsLostByItsTugAndItsClamp(GameTestHelper helper) {
        ShipSpeedLimitGameTests.sweepSetup();
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos towedAt = AREA.offset(0, 0, 80);
        BlockPos keptAt = AREA.offset(60, 0, 80);
        TestAreas.inEntityTickingArea(helper, space, towedAt, 2, () -> TestAreas.inEntityTickingArea(helper, space, keptAt, 2, () -> {
            Rig towing = rig(helper, space, towedAt, "vr_test_tow_gone");
            helper.assertTrue(towing.tug().grab() == Status.HOLDING, "the grab: " + towing.tug().status());
            UUID towed = towing.tug().rock();
            Station base = clampStation(helper, space, keptAt);
            DockingClampBlockEntity clamp = base.clamp();
            clamp.setKeepRocks(true);
            Rig keeping = rig(helper, space, keptAt, "vr_test_tow_gone_kept");
            helper.assertTrue(keeping.tug().grab() == Status.HOLDING, "the second grab: " + keeping.tug().status());
            helper.assertTrue(clamp.dock() == DockingClampBlockEntity.Status.KEPT, "the clamp didn't keep the rock: " + clamp.status());
            UUID kept = clamp.keptRock();
            SubLevelContainer ships = SubLevelContainer.getContainer(space);
            int[] waited = {0};
            // The tug and the clamp must tick before the test can ask what they noticed: see plotTicks. Then each state is waited for.
            helper.startSequence()
                    .thenWaitUntil(() -> {
                        waited[0]++;
                        helper.assertTrue(plotTicks(space, towing.tug().getBlockPos()) && plotTicks(space, clamp.getBlockPos()),
                                "the new ships' plots don't tick yet: the tug's " + plotState(space, towing.tug().getBlockPos())
                                        + ", the clamp's " + plotState(space, clamp.getBlockPos()));
                    })
                    .thenExecute(() -> {
                        VoidReclaimer.LOGGER.info("TUG gone: the tug's and the clamp's plots ticked {} ticks in", waited[0]);
                        for (UUID rock : new UUID[] {towed, kept}) {
                            if (ships.getSubLevel(rock) instanceof ServerSubLevel ship) {
                                ships.removeSubLevel(ship, dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED);
                            }
                        }
                    })
                    .thenWaitUntil(() -> helper.assertTrue(!towing.tug().isHolding() && towing.tug().status() == Status.LOST && !TowedRocks.isTowed(towed),
                            "the tug of a rock removed for good: " + towing.tug().status() + (towing.tug().isHolding() ? ", still holding" : "")))
                    .thenWaitUntil(() -> helper.assertTrue(!clamp.isHolding() && clamp.status() == DockingClampBlockEntity.Status.LOST && clamp.keptRock() == null,
                            "the clamp keeping a rock removed for good: " + clamp.status() + (clamp.isHolding() ? ", still holding" : "")))
                    .thenExecute(() -> {
                        List<RockTowEvent> told = tows(towing.ship());
                        helper.assertTrue(!told.isEmpty() && told.get(told.size() - 1) instanceof RockTowEvent.LetGo letGo && letGo.isLost() && letGo.getReason() == RockTowEvent.LetGo.Reason.LOST && towed.equals(letGo.getRock()),
                                "told of the loss: " + told);
                        helper.assertTrue(!TowedRocks.gone(towed) && !TowedRocks.gone(kept), "a lost rock is still on the list of gone ones");
                        List<RockKeptEvent> keptTold = keeps(clamp, base.station());
                        helper.assertTrue(!keptTold.isEmpty() && keptTold.get(keptTold.size() - 1) instanceof RockKeptEvent.LetGo lost && kept.equals(lost.getRock())
                                && lost.getReason() == RockKeptEvent.LetGo.Reason.LOST, "the clamp told of the loss: " + keptTold);
                    })
                    .thenSucceed();
        }));
    }

    /**
     * A tug on redstone holds its rock against a clamp that docks it as blocks: the tug lets go and reads "anchored", and stays so while its
     * power holds, not grabbing at an empty face (the review of 2026-11-13). Mined away, the rock's cells leave the clamp, which is empty
     * again rather than docked for good.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "asteroid_tug")
    public static void aPoweredTugWaitsAfterItsRockIsDockedAndMinedCellsLeaveTheClamp(GameTestHelper helper) {
        ShipSpeedLimitGameTests.sweepSetup();
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = AREA.offset(120, 0, 80);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            DockingClampBlockEntity clamp = clampStation(helper, space, pos).clamp();
            Rig rig = rig(helper, space, pos, "vr_test_tow_powered");
            space.setBlock(rig.tug().getBlockPos().above(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
            // The tug and the clamp tick only once their new ships' plots do (plotTicks), and then each step is waited for.
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(plotTicks(space, rig.tug().getBlockPos()) && plotTicks(space, clamp.getBlockPos()),
                            "the new ships' plots don't tick yet: the tug's " + plotState(space, rig.tug().getBlockPos())
                                    + ", the clamp's " + plotState(space, clamp.getBlockPos())))
                    .thenWaitUntil(() -> helper.assertTrue(rig.tug().isHolding() && rig.tug().status() == Status.HOLDING, "the powered tug didn't grab: " + rig.tug().status()))
                    .thenExecute(() -> helper.assertTrue(clamp.dock() == DockingClampBlockEntity.Status.DOCKED, "the clamp didn't dock the rock: " + clamp.status()))
                    .thenWaitUntil(() -> helper.assertTrue(!rig.tug().isHolding() && rig.tug().status() == Status.ANCHORED,
                            "the powered tug after the dock: " + rig.tug().status() + (rig.tug().isHolding() ? ", holding" : "")))
                    // And it stays so while its power holds, not grabbing at the empty face.
                    .thenIdle(10)
                    .thenExecute(() -> {
                        helper.assertTrue(!rig.tug().isHolding() && rig.tug().status() == Status.ANCHORED,
                                "the powered tug 10 ticks after it let go: " + rig.tug().status() + (rig.tug().isHolding() ? ", holding" : ""));
                        for (BlockPos cell : clamp.dockedBlocks()) {
                            space.setBlock(cell, Blocks.AIR.defaultBlockState(), 3);
                        }
                    })
                    .thenWaitUntil(() -> helper.assertTrue(!clamp.isDocked() && clamp.status() == DockingClampBlockEntity.Status.EMPTY,
                            "a clamp whose docked rock was mined away: " + clamp.status() + ", " + clamp.dockedBlocks().size() + " cells"))
                    .thenSucceed();
        });
    }

    /**
     * A rock a clamp keeps as a ship is anchored: a tug at it doesn't take it back (the review of 2026-11-13). Mining the block it touched
     * the clamp with doesn't make it lost: it is still where the joint held it, so the clamp would join it again after a load.
     */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "asteroid_tug")
    public static void aKeptRockIsNotTakenBackAndStaysKeptWithItsFaceMined(GameTestHelper helper) {
        ShipSpeedLimitGameTests.sweepSetup();
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = AREA.offset(180, 0, 80);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            Station base = clampStation(helper, space, pos);
            DockingClampBlockEntity clamp = base.clamp();
            clamp.setKeepRocks(true);
            Rig rig = rig(helper, space, pos, "vr_test_tow_kept_again");
            helper.assertTrue(rig.tug().grab() == Status.HOLDING, "the grab: " + rig.tug().status());
            UUID id = rig.tug().rock();
            helper.assertTrue(clamp.dock() == DockingClampBlockEntity.Status.KEPT, "the clamp didn't keep the rock: " + clamp.status());
            Status again = rig.tug().grab();
            helper.assertTrue(again == Status.ANCHORED && !rig.tug().isHolding() && !TowedRocks.isTowed(id), "a tug took back a kept rock: " + again);
            ServerSubLevel rock = SubLevelContainer.getContainer(space).getSubLevel(id) instanceof ServerSubLevel held ? held : null;
            helper.assertTrue(rock != null, "the kept rock is no ship");
            Vec3 face = base.station().logicalPose().transformPosition(Vec3.atCenterOf(clamp.front()));
            BlockPos touched = BlockPos.containing(rock.logicalPose().transformPositionInverse(face));
            helper.assertTrue(space.getBlockState(touched).is(ModBlocks.ASTEROID_BLOCKS), "no rock block at the clamp's face: " + space.getBlockState(touched));
            space.setBlock(touched, Blocks.AIR.defaultBlockState(), 3);
            helper.assertTrue(clamp.rockStillHere(base.station(), rock), "with the block at its face mined, the kept rock reads as gone from the clamp");
            helper.succeed();
        });
    }

    /**
     * A tug or clamp carried to another level with its blocks' data (a ship through the Atmospheric Portal) lets its rock go as lost: that
     * level never has the rock's ship (the review of 2026-11-13). A tug in its rock's level but in the world, not on a ship (set down with its
     * ship's blocks, which copies its data), lets it go too and reads not_on_ship ("The tug must be built into a vessel.") (L115: it waited for a ship it was no longer on); one on
     * a ship waits ({@link #aTugOnAShipWaitsForARockNotLoaded}). Made-up data in the overworld, as the portal and a set-down copy it.
     */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void aRockHolderCarriedToAnotherLevelLetsItsRockGo(GameTestHelper helper) {
        BlockPos carried = new BlockPos(1, 2, 1);
        BlockPos home = new BlockPos(3, 2, 1);
        BlockPos clampAt = new BlockPos(1, 2, 3);
        helper.setBlock(carried, ModBlocks.ASTEROID_TUG.get().defaultBlockState().setValue(AsteroidTugBlock.FACING, Direction.EAST));
        helper.setBlock(home, ModBlocks.ASTEROID_TUG.get().defaultBlockState().setValue(AsteroidTugBlock.FACING, Direction.EAST));
        helper.setBlock(clampAt, ModBlocks.DOCKING_CLAMP.get().defaultBlockState().setValue(DockingClampBlock.FACING, Direction.WEST));
        ServerLevel level = helper.getLevel();
        UUID rock = UUID.randomUUID();
        AsteroidTugBlockEntity away = (AsteroidTugBlockEntity) helper.getBlockEntity(carried);
        AsteroidTugBlockEntity waiting = (AsteroidTugBlockEntity) helper.getBlockEntity(home);
        DockingClampBlockEntity clamp = (DockingClampBlockEntity) helper.getBlockEntity(clampAt);
        net.minecraft.nbt.CompoundTag towed = new net.minecraft.nbt.CompoundTag();
        towed.putUUID("rock_ship", rock);
        towed.putInt("held_blocks", 27);
        towed.putString("rock_level", com.voidreclaimer.space.ModDimensions.DEEP_SPACE.location().toString());
        away.loadWithComponents(towed, level.registryAccess());
        net.minecraft.nbt.CompoundTag here = towed.copy();
        here.putString("rock_level", level.dimension().location().toString());
        waiting.loadWithComponents(here, level.registryAccess());
        net.minecraft.nbt.CompoundTag kept = new net.minecraft.nbt.CompoundTag();
        kept.putUUID("kept_rock", rock);
        kept.putInt("kept_blocks", 27);
        kept.putString("kept_level", com.voidreclaimer.space.ModDimensions.DEEP_SPACE.location().toString());
        clamp.loadWithComponents(kept, level.registryAccess());
        helper.assertTrue(away.isHolding() && waiting.isHolding() && clamp.keptRock() != null, "the made-up data didn't load");
        helper.runAfterDelay(15, () -> {
            helper.assertTrue(!away.isHolding() && away.status() == Status.LOST, "a tug in another level than its rock: " + away.status());
            helper.assertTrue(!waiting.isHolding() && waiting.status() == Status.NOT_ON_SHIP && !TowedRocks.isTowed(rock),
                    "a tug set down in its rock's level still waits for a ship: " + waiting.status());
            helper.assertTrue(clamp.keptRock() == null && clamp.status() == DockingClampBlockEntity.Status.LOST, "a clamp in another level than its kept rock: " + clamp.status());
            helper.succeed();
        });
    }

    /**
     * A tug on a ship whose rock's ship is not loaded (made-up data naming a rock that is nowhere) waits for it, still holding, rather than
     * letting it go: the case {@link #aRockHolderCarriedToAnotherLevelLetsItsRockGo} once held with a tug in the world, which is set down now.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "asteroid_tug")
    public static void aTugOnAShipWaitsForARockNotLoaded(GameTestHelper helper) {
        ShipSpeedLimitGameTests.sweepSetup();
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos at = AREA.offset(0, 0, 160);
        TestAreas.inEntityTickingArea(helper, space, at, 2, () -> {
            Rig waiting = rig(helper, space, at, "vr_test_tow_waits");
            net.minecraft.nbt.CompoundTag towed = new net.minecraft.nbt.CompoundTag();
            towed.putUUID("rock_ship", UUID.randomUUID());
            towed.putInt("held_blocks", 27);
            towed.putString("rock_level", space.dimension().location().toString());
            waiting.tug().loadWithComponents(towed, space.registryAccess());
            helper.assertTrue(waiting.tug().isHolding(), "the made-up data didn't load");
            // Eight of its looks (one each 5 ticks) and more, for a ship whose plot's chunks start ticking late.
            helper.startSequence()
                    .thenIdle(60)
                    .thenExecute(() -> helper.assertTrue(waiting.tug().isHolding() && waiting.tug().status() != Status.NOT_ON_SHIP,
                            "a tug on a ship whose rock is not loaded stopped waiting for it: " + waiting.tug().status()))
                    .thenSucceed();
        });
    }

    /**
     * A powered tug that found its rock too big waits {@link AsteroidTugBlockEntity#RETRY_TICKS} before it measures the rock again (the
     * audit's row n1201a-g-tug-retry, the owner's answer of 2026-11-30), rather than flood-filling it at every look. Chipped down below the
     * most right after the failed try, the rock is not taken before the wait ends, and is taken once it does, with the power never touched.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "asteroid_tug_retry")
    public static void aPoweredTugWaitsAfterARockTooBigBeforeItTriesAgain(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = AREA.offset(60, 0, 160);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            Rig rig = rig(helper, space, pos, "vr_test_tug_retry");
            AsteroidTugBlockEntity tug = rig.tug();
            int most = Config.TUG_MOST_BLOCKS.get();
            Config.TUG_MOST_BLOCKS.set(20);
            space.setBlock(tug.getBlockPos().above(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
            long[] failedAt = {0};
            // Each step waited for where it can be: the tug ticks only once its ship's plot does.
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(tug.status() == Status.TOO_BIG, "the powered tug didn't try its rock of 27 blocks: " + tug.status()))
                    .thenExecute(() -> {
                        failedAt[0] = space.getGameTime();
                        // Chipped down to 18 blocks, no more than the most of 20: a tug that measured again now would take it.
                        for (BlockPos at : BlockPos.betweenClosed(pos.offset(4, -1, -1), pos.offset(4, 1, 1))) {
                            space.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                        }
                        List<String> said = com.voidreclaimer.debug.TugReadout.lines(space, tug.getBlockPos());
                        helper.assertTrue(said.size() == 2 && said.get(1).startsWith("Holds no rock; powered: yes; tries again in ")
                                && said.get(1).endsWith(" ticks (its last try failed)"), "debug tug does not say the tug waits: " + said);
                    })
                    .thenIdle(AsteroidTugBlockEntity.RETRY_TICKS / 2)
                    .thenExecute(() -> helper.assertTrue(!tug.isHolding() && tug.status() == Status.TOO_BIG,
                            "the tug tried again before its wait ended: " + tug.status() + " after " + (space.getGameTime() - failedAt[0]) + " ticks"))
                    .thenWaitUntil(() -> helper.assertTrue(tug.isHolding(), "the tug never took the chipped rock: " + tug.status()))
                    .thenExecute(() -> {
                        long waited = space.getGameTime() - failedAt[0];
                        helper.assertTrue(waited >= AsteroidTugBlockEntity.RETRY_TICKS - 5, "the tug took the chipped rock after only " + waited + " ticks");
                        helper.assertTrue(tug.heldBlocks() == 18, "the tug took a rock of " + tug.heldBlocks() + " blocks, not the 18 left");
                        ServerSubLevel rock = SubLevelContainer.getContainer(space).getSubLevel(tug.rock()) instanceof ServerSubLevel held ? held : null;
                        helper.assertTrue(rock != null, "the rock taken is no ship");
                        tug.release();
                        Config.TUG_MOST_BLOCKS.set(most);
                        removeAll(helper, space, "aPoweredTugWaitsAfterARockTooBigBeforeItTriesAgain", rig.ship(), rock);
                        helper.succeed();
                    });
        });
    }

    /** Puts the most back to its default and takes the ships {@link #aPoweredTugWaitsAfterARockTooBigBeforeItTriesAgain} left, should it fail. */
    @AfterBatch(batch = "asteroid_tug_retry")
    public static void afterTugRetry(ServerLevel level) {
        Config.TUG_MOST_BLOCKS.set(Config.TUG_MOST_BLOCKS.getDefault());
        var ships = SubLevelContainer.getContainer(level.getServer().getLevel(com.voidreclaimer.space.ModDimensions.DEEP_SPACE));
        BlockPos spot = AREA.offset(60, 0, 160);
        for (ServerSubLevel ship : List.copyOf(ships.getAllSubLevels())) {
            var at = ship.logicalPose().position();
            if (Math.abs(at.x() - spot.getX()) < 40 && Math.abs(at.z() - spot.getZ()) < 40) {
                ships.removeSubLevel(ship, dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED);
            }
        }
    }

    /** How long each tick holds the server thread while a test waits for a new ship's plot to tick: see {@link #plotTicks}. */
    private static final long PLOT_PACE_MILLIS = 10;

    /**
     * Whether the block entity at {@code pos} (in a ship's plot) ticks now, as {@code LevelChunk.isTicking} asks: its chunk at block-ticking
     * status and the chunk's entities loaded. The entities load on the IO worker, in real time, and the GameTest server ticks unthrottled
     * (101 ticks in 284 ms on CI), so a new ship's plot can take more of a test's ticks than its timeout: the clamp on a station made a tick
     * before never looked in 100 ticks (the full CI on c3dd68c5f, 2026-12-12). Not yet ticking, this holds the server thread
     * {@link #PLOT_PACE_MILLIS}, so the wait is paced in real time, as {@code CCRealComputerGameTests.pace} paces a computer.
     */
    private static boolean plotTicks(ServerLevel level, BlockPos pos) {
        long chunk = net.minecraft.world.level.ChunkPos.asLong(pos);
        boolean ticks = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) instanceof net.minecraft.world.level.chunk.LevelChunk loaded
                && loaded.getFullStatus().isOrAfter(net.minecraft.server.level.FullChunkStatus.BLOCK_TICKING) && level.areEntitiesLoaded(chunk);
        if (!ticks) {
            try {
                Thread.sleep(PLOT_PACE_MILLIS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        return ticks;
    }

    /** Why {@link #plotTicks} says no, for a failure's message. */
    private static String plotState(ServerLevel level, BlockPos pos) {
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        return chunk == null ? "chunk not loaded" : "status " + chunk.getFullStatus() + ", entities "
                + (level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(pos)) ? "loaded" : "not loaded");
    }

    private record Station(ServerSubLevel station, DockingClampBlockEntity clamp) {}

    /**
     * What {@code clamp} aboard {@code station} told of the rocks it kept and let go ({@code RockKeptEvent}), in order. By the station too, not
     * the clamp's block alone: Sable gives a new ship the plot of one removed before, so a station made after another test's was removed has
     * its clamp on the same block, and that clamp's events came with it ("told of the keeping": kept, let go, kept; 2026-12-11).
     */
    private static List<RockKeptEvent> keeps(DockingClampBlockEntity clamp, ServerSubLevel station) {
        return TestEventListeners.ROCK_KEEPS.stream().filter(event -> event.getLevel() == clamp.getLevel() && event.getClamp().equals(clamp.getBlockPos())
                && station.getUniqueId().equals(event.getStation())).toList();
    }

    /**
     * A station of a hull block at {@code pos} + 6 and a Docking Clamp west of it, its face on the far side of {@link #rig}'s rock. Built
     * before the rig, so the tug's rig doesn't take it in.
     */
    private static Station clampStation(GameTestHelper helper, ServerLevel space, BlockPos pos) {
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(5, -2, -2), pos.offset(8, 2, 2))) {
            if (!space.getBlockState(at).isAir()) {
                space.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
            }
        }
        space.setBlock(pos.offset(6, 0, 0), Blocks.IRON_BLOCK.defaultBlockState(), 2);
        space.setBlock(pos.offset(5, 0, 0), ModBlocks.DOCKING_CLAMP.get().defaultBlockState().setValue(DockingClampBlock.FACING, Direction.WEST), 2);
        var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(pos.offset(6, 0, 0), space, 100, null);
        ServerSubLevel station = SubLevelAssemblyHelper.assembleBlocks(space, pos.offset(6, 0, 0), gathered.blocks(), gathered.boundingBox());
        helper.assertTrue(station != null, "the station was not made");
        DockingClampBlockEntity clamp = null;
        for (BlockPos at : Ships.blocksOf(space, station)) {
            if (space.getBlockEntity(at) instanceof DockingClampBlockEntity found) {
                clamp = found;
            }
        }
        helper.assertTrue(clamp != null, "no clamp aboard the station");
        return new Station(station, clamp);
    }

    public record Rig(ServerSubLevel ship, AsteroidTugBlockEntity tug) {}

    /** A hull block and a tug east of it, facing east, made a ship named {@code name}, and a rock of 27 blocks against the tug's face. */
    public static Rig rig(GameTestHelper helper, ServerLevel space, BlockPos pos, String name) {
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-6, -6, -6), pos.offset(8, 6, 6))) {
            if (!space.getBlockState(at).isAir()) {
                space.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
            }
        }
        space.setBlock(pos, Blocks.IRON_BLOCK.defaultBlockState(), 2);
        space.setBlock(pos.east(), ModBlocks.ASTEROID_TUG.get().defaultBlockState().setValue(AsteroidTugBlock.FACING, Direction.EAST), 2);
        var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(pos, space, 100, null);
        ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(space, pos, gathered.blocks(), gathered.boundingBox());
        helper.assertTrue(ship != null, "the tug's ship was not made");
        ship.setName(name);
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(2, -1, -1), pos.offset(4, 1, 1))) {
            space.setBlock(at, ModBlocks.ASTEROID_METALLIC.get().defaultBlockState(), 2);
        }
        AsteroidTugBlockEntity tug = tugOf(space, ship);
        helper.assertTrue(tug != null, "no tug aboard the ship");
        return new Rig(ship, tug);
    }

    private static List<RockTowEvent> tows(ServerSubLevel ship) {
        return TestEventListeners.ROCK_TOWS.stream().filter(event -> event.getTugShip().equals(ship.getUniqueId())).toList();
    }

    /**
     * Removes each of {@code ships} still loaded, then fails {@code test} if any of them is still loaded: the batch's after-step takes only
     * what a failed test left, and a ship left for the rest of the run slows every later batch.
     */
    private static void removeAll(GameTestHelper helper, ServerLevel space, String test, ServerSubLevel... ships) {
        SubLevelContainer container = SubLevelContainer.getContainer(space);
        for (ServerSubLevel ship : ships) {
            if (!ship.isRemoved()) {
                container.removeSubLevel(ship, dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED);
            }
        }
        List<String> left = new java.util.ArrayList<>();
        for (ServerSubLevel ship : ships) {
            if (container.getAllSubLevels().stream().anyMatch(any -> any.getUniqueId().equals(ship.getUniqueId()))) {
                left.add((ship.getName() == null ? "unnamed" : ship.getName()) + " " + ship.getUniqueId().toString().substring(0, 8));
            }
        }
        helper.assertTrue(left.isEmpty(), test + " left its ships loaded: " + left);
    }

    /**
     * Takes every ship near the batch's spots, those a failed test left. The spots run from 60 blocks west of {@link #AREA} to 240 east
     * (the kept rocks' tests, their stations 8 blocks further and a pushed ship some 20 more), and from it to 160 south; a box of 200 each
     * way missed the kept rocks' tests, and their six ships stayed loaded for the rest of the run (2026-11-30).
     */
    @AfterBatch(batch = "asteroid_tug")
    public static void afterTug(ServerLevel level) {
        ShipSpeedLimitGameTests.sweepRestore();
        var ships = SubLevelContainer.getContainer(level.getServer().getLevel(com.voidreclaimer.space.ModDimensions.DEEP_SPACE));
        for (ServerSubLevel ship : List.copyOf(ships.getAllSubLevels())) {
            var at = ship.logicalPose().position();
            if (Math.abs(at.x() - AREA.getX()) < 300 && Math.abs(at.z() - AREA.getZ()) < 200) {
                ships.removeSubLevel(ship, dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED);
            }
        }
    }

    /** Where {@code rock}'s centre of mass is in {@code ship}'s own blocks. */
    private static Vec3 onShip(ServerSubLevel ship, ServerSubLevel rock) {
        return ship.logicalPose().transformPositionInverse(ShipHistory.centreOfMass(rock));
    }

    static AsteroidTugBlockEntity tugOf(ServerLevel space, ServerSubLevel ship) {
        for (BlockPos at : Ships.blocksOf(space, ship)) {
            if (space.getBlockEntity(at) instanceof AsteroidTugBlockEntity tug) {
                return tug;
            }
        }
        return null;
    }

    /**
     * A ship turned a quarter about the up axis grabs a rock of the world, which lies square to the world: the joint holds the rock as it
     * lay, so it neither jumps nor turns to the ship's square (the joint's turn is the rock's, seen from the tug's ship).
     */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "asteroid_tug")
    public static void aTurnedShipHoldsARockAsItLay(GameTestHelper helper) {
        ShipSpeedLimitGameTests.sweepSetup();
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = AREA.offset(-60, 0, 0);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-12, -12, -12), pos.offset(12, 12, 12))) {
                if (!space.getBlockState(at).isAir()) {
                    space.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                }
            }
            space.setBlock(pos, Blocks.IRON_BLOCK.defaultBlockState(), 2);
            space.setBlock(pos.east(), ModBlocks.ASTEROID_TUG.get().defaultBlockState().setValue(AsteroidTugBlock.FACING, Direction.EAST), 2);
            var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(pos, space, 100, null);
            ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(space, pos, gathered.blocks(), gathered.boundingBox());
            helper.assertTrue(ship != null, "the tug's ship was not made");
            RigidBodyHandle.of(ship).teleport(new Vector3d(ship.logicalPose().position()), new Quaterniond().rotateY(Math.PI / 2));
            helper.runAfterDelay(5, () -> {
                AsteroidTugBlockEntity tug = tugOf(space, ship);
                helper.assertTrue(tug != null, "no tug aboard the ship");
                // The rock, 3 blocks a side, square to the world, its middle one block out past the cell the face touches.
                Vec3 face = ship.logicalPose().transformPosition(Vec3.atCenterOf(tug.front()));
                Vec3 out = ship.logicalPose().transformNormal(new Vec3(1.0, 0.0, 0.0));
                BlockPos middle = BlockPos.containing(face.add(out));
                for (BlockPos at : BlockPos.betweenClosed(middle.offset(-1, -1, -1), middle.offset(1, 1, 1))) {
                    space.setBlock(at, ModBlocks.ASTEROID_METALLIC.get().defaultBlockState(), 2);
                }
                Status grabbed = tug.grab();
                helper.assertTrue(grabbed == Status.HOLDING && tug.heldBlocks() == 27, "the grab: " + grabbed + ", " + tug.heldBlocks() + " blocks");
                ServerSubLevel rock = SubLevelContainer.getContainer(space).getSubLevel(tug.rock()) instanceof ServerSubLevel held ? held : null;
                helper.assertTrue(rock != null, "the rock is no ship");
                Vec3 heldAt = onShip(ship, rock);
                Quaterniond lay = turnOn(ship, rock);
                helper.runAfterDelay(5, () -> {
                    Vec3 still = onShip(ship, rock);
                    double turned = Math.toDegrees(2.0 * Math.acos(Math.min(1.0, Math.abs(lay.dot(turnOn(ship, rock))))));
                    String seen = String.format(Locale.ROOT, "%.3f blocks and %.1f degrees from how it lay on the ship", still.distanceTo(heldAt), turned);
                    VoidReclaimer.LOGGER.info("TUG turned ship: the rock is {}", seen);
                    helper.assertTrue(still.distanceTo(heldAt) < 0.1 && turned < 2.0, "the rock moved when a turned ship grabbed it: " + seen);
                    helper.succeed();
                });
            });
        });
    }

    /** How {@code rock} is turned, seen from {@code ship}. */
    private static Quaterniond turnOn(ServerSubLevel ship, ServerSubLevel rock) {
        return new Quaterniond(ship.logicalPose().orientation()).conjugate().mul(new Quaterniond(rock.logicalPose().orientation()));
    }
}
