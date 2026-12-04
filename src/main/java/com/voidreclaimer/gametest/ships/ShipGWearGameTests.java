package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.blockwear.BlockWearStage;
import com.voidreclaimer.debug.ShipSpeed;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.station.StationAssembly;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** G-force wear (block wear PR 9b, {@code blockwear/ShipGWear}). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ShipGWearGameTests {
    private static final BlockPos AREA = new BlockPos(536_000, 80, 0);
    /** A limit low enough for a test's spin, and the most wear a second, so it wears often enough to show its order. */
    private static final double LIMIT = 0.3;
    private static final double WEARS = 20.0;

    private ShipGWearGameTests() {}

    /**
     * A line of nine hull plating blocks spun at 3 radians a second about up reads 1.28 g at its ends; with a limit of 0.3 g its load
     * passes the limit in about half a second, and then it wears: an end block first, never its middle first, and for a second after
     * the first wear no block wears twice, since a block G-force wore waits a second (so the wear spreads before anything breaks).
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "ship_g_wear")
    public static void aVesselSpunPastItsLimitWearsItsEndsFirstAndSpreadsTheWear(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, AREA, 3, () -> {
            Config.BLOCK_WEAR_G_LIMIT.set(LIMIT);
            Config.BLOCK_WEAR_G_WEARS.set(WEARS);
            for (BlockPos at : BlockPos.betweenClosed(AREA.offset(-8, -4, -8), AREA.offset(8, 4, 8))) {
                if (!space.getBlockState(at).isAir()) {
                    space.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                }
            }
            BlockState hull = ModBlocks.HULL.values().stream().filter(each -> each.grade().name().equals("hull_plating")).findFirst()
                    .orElseThrow().block().get().defaultBlockState();
            for (int x = -4; x <= 4; x++) {
                space.setBlock(AREA.offset(x, 0, 0), hull, 2);
            }
            var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(AREA, space, 100, null);
            ServerSubLevel line = SubLevelAssemblyHelper.assembleBlocks(space, AREA, gathered.blocks(), gathered.boundingBox());
            helper.assertTrue(line != null, "the line was not made");
            // West to east in its plot, as it was built.
            List<BlockPos> blocks = new ArrayList<>(StationAssembly.blocksOf(space, line));
            blocks.sort(Comparator.comparingInt(BlockPos::getX));
            helper.assertTrue(blocks.size() == 9, "the line has " + blocks.size() + " blocks, not 9");
            // Each wear's cause, as an addon's BlockWearEvent listener hears it (a placeholder until it wears).
            blocks.forEach(pos -> TestEventListeners.WEAR_CAUSES.put(pos.immutable(), BlockWearStage.COMMAND));
            helper.runAfterDelay(5, () -> {
                ShipSpeed.spin(line, new Vec3(0, Math.toDegrees(3.0), 0));
                watch(helper, space, line, blocks, 0, -1);
            });
        });
    }

    /**
     * Looks at the line's stages each tick: until the first wear, then for 19 ticks after it, when it passes. {@code firstTick} is the
     * tick of the first wear, -1 before it.
     */
    private static void watch(GameTestHelper helper, ServerLevel space, ServerSubLevel line, List<BlockPos> blocks, int ticks, int firstTick) {
        int[] stages = new int[blocks.size()];
        int worn = 0;
        for (int i = 0; i < stages.length; i++) {
            stages[i] = BlockWearStage.of(space.getBlockState(blocks.get(i)));
            worn += stages[i] > 0 ? 1 : 0;
        }
        String seen = java.util.Arrays.toString(stages);
        if (firstTick < 0 && worn > 0) {
            boolean ends = stages[0] > 0 || stages[8] > 0;
            boolean middle = stages[4] > 0;
            if (!ends || middle) {
                end(line, space, blocks);
                helper.fail("the first wear, " + seen + " west to east, was not at an end");
                return;
            }
            firstTick = ticks;
        }
        for (int stage : stages) {
            if (stage > BlockWearStage.WORN || stage < 0) {
                end(line, space, blocks);
                helper.fail("a block wore twice within a second of the first wear (" + (ticks - firstTick) + " ticks): " + seen);
                return;
            }
        }
        if (firstTick >= 0 && ticks - firstTick >= 19) {
            List<String> causes = new ArrayList<>();
            for (int i = 0; i < stages.length; i++) {
                if (stages[i] > 0 && !BlockWearStage.G_FORCE.equals(TestEventListeners.WEAR_CAUSES.get(blocks.get(i)))) {
                    causes.add(i + ": " + TestEventListeners.WEAR_CAUSES.get(blocks.get(i)));
                }
            }
            end(line, space, blocks);
            helper.assertTrue(worn >= 2, "only " + worn + " block wore in the second after the first: " + seen);
            helper.assertTrue(causes.isEmpty(), "blocks wore by another cause than G-force: " + causes);
            helper.succeed();
            return;
        }
        if (ticks > 200) {
            end(line, space, blocks);
            helper.fail("nothing wore in 10 s of a spin past the limit: " + seen);
            return;
        }
        int next = firstTick;
        helper.runAfterDelay(1, () -> watch(helper, space, line, blocks, ticks + 1, next));
    }

    private static void end(ServerSubLevel line, ServerLevel space, List<BlockPos> blocks) {
        SubLevelContainer.getContainer(space).removeSubLevel(line, SubLevelRemovalReason.REMOVED);
        blocks.forEach(TestEventListeners.WEAR_CAUSES::remove);
        restore();
    }

    private static void restore() {
        Config.BLOCK_WEAR_G_LIMIT.set(Config.BLOCK_WEAR_G_LIMIT.getDefault());
        Config.BLOCK_WEAR_G_WEARS.set(Config.BLOCK_WEAR_G_WEARS.getDefault());
    }

    @AfterBatch(batch = "ship_g_wear")
    public static void afterShipGWear(ServerLevel level) {
        restore();
    }
}
