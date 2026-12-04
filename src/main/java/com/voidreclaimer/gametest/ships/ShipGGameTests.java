package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.ship.ShipSample;
import com.voidreclaimer.debug.DebugAttractor;
import com.voidreclaimer.debug.ShipSpeed;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.ship.motion.ShipG;
import com.voidreclaimer.ship.motion.ShipHistory;
import com.voidreclaimer.space.ModDimensions;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** What a vessel's blocks feel (block wear PR 9a, {@code ship/motion/ShipG}). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ShipGGameTests {
    private static final BlockPos AREA = new BlockPos(535_000, 80, 0);
    private static final BlockPos SET_AREA = new BlockPos(550_000, 80, 0);

    private ShipGGameTests() {}

    /**
     * - A line of nine iron blocks with a tenth beside its west end, spun at 2 radians a second about up, reads at its furthest corner
     *   (the east one, about 5.12 blocks from its centre of mass, which the tenth block draws west; the box's far side is a block past its
     *   last blocks' corners) spin squared times that, 20.5 blocks a second squared or 0.64 g, and its load climbs toward that;
     * - a plate 20 blocks from the test black hole (a pull of 17.3 blocks a second squared, about half a g) falls toward it and reads
     *   nothing, as it falls with the field.
     * One after the other, as the test black hole pulls every ship in its reach; in a batch of its own, as it is the level's one.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "ship_g")
    public static void aSpinningVesselsRimFeelsItsSpinAndOneFallingWithAFieldNothing(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, AREA, 3, () -> {
            DebugAttractor.set(space, null);
            for (BlockPos at : BlockPos.betweenClosed(AREA.offset(-8, -4, -8), AREA.offset(8, 4, 30))) {
                if (!space.getBlockState(at).isAir()) {
                    space.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                }
            }
            for (int x = -4; x <= 4; x++) {
                space.setBlock(AREA.offset(x, 0, 0), Blocks.IRON_BLOCK.defaultBlockState(), 2);
            }
            space.setBlock(AREA.offset(-4, 0, 1), Blocks.IRON_BLOCK.defaultBlockState(), 2);
            ServerSubLevel line = assemble(space, AREA);
            helper.assertTrue(line != null, "the line was not made");
            // A few ticks for Sable to make its body before it is spun.
            helper.runAfterDelay(5, () -> {
                ShipSpeed.spin(line, new Vec3(0, Math.toDegrees(2.0), 0));
                helper.runAfterDelay(40, () -> {
                    ShipG.Reading spun = ShipG.of(space, line.getUniqueId());
                    ShipSample last = ShipHistory.latest(line);
                    double spin = last == null ? 0 : last.angular().length();
                    double reach = spun == null ? 0 : spun.reach();
                    double reading = spun == null ? 0 : spun.reading();
                    double load = spun == null ? 0 : spun.load();
                    SubLevelContainer.getContainer(space).removeSubLevel(line, SubLevelRemovalReason.REMOVED);
                    helper.assertTrue(spun != null, "the spinning line was not read");
                    helper.assertTrue(Math.abs(spin - 2.0) < 0.2, "the line spins at " + spin + " radians a second, not 2");
                    helper.assertTrue(reach > 5.0 && reach < 5.25, "its furthest corner is " + reach + " blocks out, not about 5.12");
                    double expected = spin * spin * reach / ShipG.G_PER_SECOND_SQUARED;
                    helper.assertTrue(Math.abs(reading - expected) < 0.1 * expected, "it reads " + reading + " g, not about " + expected);
                    helper.assertTrue(load > 0.2 * reading && load < 0.9 * reading, "after 2 s its load is " + load + " g of a reading of " + reading);
                    fall(helper, space);
                });
            });
        });
    }

    /** The second half: a plate falls toward the test black hole and reads nothing. */
    private static void fall(GameTestHelper helper, ServerLevel space) {
        BlockPos plate = AREA.offset(0, 0, 4);
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                space.setBlock(plate.offset(x, 0, z), Blocks.IRON_BLOCK.defaultBlockState(), 2);
            }
        }
        ServerSubLevel ship = assemble(space, plate);
        helper.assertTrue(ship != null, "the plate was not made");
        helper.runAfterDelay(5, () -> {
            DebugAttractor.set(space, new DebugAttractor.Attractor(Vec3.atCenterOf(plate.offset(0, 0, 20)), 8));
            helper.runAfterDelay(10, () -> {
                ShipG.Reading fell = ShipG.of(space, ship.getUniqueId());
                ShipSample last = ShipHistory.latest(ship);
                double speed = last == null ? 0 : last.linear().length();
                double reading = fell == null ? -1 : fell.reading();
                DebugAttractor.set(space, null);
                SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                helper.assertTrue(speed > 3.0, "the plate fell at only " + speed + " blocks a second");
                helper.assertTrue(reading >= 0 && reading < 0.05, "falling with the field it reads " + reading + " g");
                helper.succeed();
            });
        });
    }

    /**
     * A vessel given a speed or a spin on purpose ({@code ShipSpeed}, as {@code debug speed} and {@code debug spin} do, n1119l-shipg-reset)
     * does not read the jump as a push on its blocks: a plate of nine iron blocks at rest given 10 blocks a second reads under 1 g in
     * the ticks after (the jump would read 6 g: one g is 32 blocks a second squared here, and 10 blocks a second in a tick is 200), and its
     * load stays under 0.2 g; then given 2 radians a second it reads under 2 g (the jump, over its 2.2 blocks' reach, would read about 3 g)
     * and, once the ticks that were left out are past, reads its steady spin, which is neither nothing nor a spike: the corner of the
     * plate, 2.18 blocks from its centre, held on at 2 radians a second, 4 x 2.18 / 32 = 0.27 g.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aVesselGivenASpeedOrSpinOnPurposeReadsNoPushFromIt(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, SET_AREA, 3, () -> {
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    space.setBlock(SET_AREA.offset(x, 0, z), Blocks.IRON_BLOCK.defaultBlockState(), 2);
                }
            }
            ServerSubLevel plate = assemble(space, SET_AREA);
            helper.assertTrue(plate != null, "the plate was not made");
            helper.runAfterDelay(5, () -> {
                ShipSpeed.set(plate, new Vec3(0, 0, 10));
                watch(helper, space, plate, 8, speedReads -> {
                    ShipG.Reading read = ShipG.of(space, plate.getUniqueId());
                    double load = read == null ? -1 : read.load();
                    double most = Arrays.stream(speedReads).max().orElse(-1);
                    if (!(most >= 0 && most < 1.0) || !(load >= 0 && load < 0.2)) {
                        SubLevelContainer.getContainer(space).removeSubLevel(plate, SubLevelRemovalReason.REMOVED);
                        helper.fail("given 10 blocks a second on purpose, the plate read " + Arrays.toString(speedReads) + " g and its load was " + load);
                        return;
                    }
                    ShipSpeed.spin(plate, new Vec3(0, Math.toDegrees(2.0), 0));
                    watch(helper, space, plate, 8, spinReads -> {
                        double spun = Arrays.stream(spinReads).max().orElse(-1);
                        helper.runAfterDelay(10, () -> {
                            ShipG.Reading steady = ShipG.of(space, plate.getUniqueId());
                            double reading = steady == null ? -1 : steady.reading();
                            SubLevelContainer.getContainer(space).removeSubLevel(plate, SubLevelRemovalReason.REMOVED);
                            helper.assertTrue(spun >= 0 && spun < 2.0, "given 2 radians a second on purpose, the plate read " + Arrays.toString(spinReads) + " g");
                            helper.assertTrue(reading > 0.2 && reading < 0.4, "ten ticks on, its steady spin reads " + reading + " g, not about 0.27");
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }

    /** Reads {@code ship}'s reading each of the next {@code ticks} ticks, and hands them over after the last. */
    private static void watch(GameTestHelper helper, ServerLevel space, ServerSubLevel ship, int ticks, java.util.function.Consumer<double[]> done) {
        double[] reads = new double[ticks];
        for (int tick = 1; tick <= ticks; tick++) {
            int index = tick - 1;
            helper.runAfterDelay(tick, () -> {
                ShipG.Reading read = ShipG.of(space, ship.getUniqueId());
                reads[index] = read == null ? -1 : read.reading();
                if (index == ticks - 1) {
                    done.accept(reads);
                }
            });
        }
    }

    @AfterBatch(batch = "ship_g")
    public static void afterShipG(ServerLevel level) {
        ServerLevel space = level.getServer().getLevel(ModDimensions.DEEP_SPACE);
        if (space != null) {
            DebugAttractor.set(space, null);
        }
    }

    private static ServerSubLevel assemble(ServerLevel space, BlockPos from) {
        var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(from, space, 100, null);
        return SubLevelAssemblyHelper.assembleBlocks(space, from, gathered.blocks(), gathered.boundingBox());
    }
}
