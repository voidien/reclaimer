package com.voidreclaimer.gametest.body;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.blockwear.BlockWearStage;
import com.voidreclaimer.blockwear.Ghosts;
import com.voidreclaimer.blockwear.WearCensus;
import com.voidreclaimer.compat.cc.HelmPeripheral;
import com.voidreclaimer.display.ReadoutKinds;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.station.StationAssembly;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A vessel's wear read out (block wear PR 8, {@code blockwear/WearCensus}): the Helm's computer and the holo-display. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WearReadoutGameTests {
    private WearReadoutGameTests() {}

    /**
     * A Helm standing alone reads no wear. Built into a vessel with five hull plating blocks, one whole, one worn, one damaged and two
     * failing, and an iron block that doesn't wear, its computer's {@code getWear()} counts them by stage; a failing one broken off leaves
     * a ghost, counted with its block. The counts are read at most once a second: a block worn further reads as before until a second
     * has passed.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theHelmsComputerCountsItsVesselsBlocksByWearAndItsGhosts(GameTestHelper helper) {
        BlockPos at = new BlockPos(531_000, 80, 0);
        TestAreas.inLoadedArea(helper, at, 3, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            Block hullBlock = hullPlating();
            BlockState hull = hullBlock.defaultBlockState();
            space.setBlock(at, Blocks.IRON_BLOCK.defaultBlockState(), 2);
            space.setBlock(at.above(), ModBlocks.HELM.get().defaultBlockState(), 3);
            int[] stages = {BlockWearStage.WHOLE, BlockWearStage.WORN, BlockWearStage.DAMAGED};
            for (int i = 0; i < stages.length; i++) {
                space.setBlock(at.east(i + 1), hull.setValue(BlockWearStage.STAGE, stages[i]), 2);
            }
            // The failing two hang off the iron alone, so breaking either splits nothing off.
            space.setBlock(at.north(), hull.setValue(BlockWearStage.STAGE, BlockWearStage.FAILING), 2);
            space.setBlock(at.south(), hull.setValue(BlockWearStage.STAGE, BlockWearStage.FAILING), 2);
            HelmPeripheral lua = new HelmPeripheral();
            Map<String, Object> alone = lua.getWear((HelmBlockEntity) space.getBlockEntity(at.above()));
            var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(at, space, 100, null);
            ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(space, at, gathered.blocks(), gathered.boundingBox());
            helper.assertTrue(ship != null, "the vessel was not made");
            ship.setName("vr_test_wear_readout");
            HelmBlockEntity helm = null;
            BlockPos worn = null;
            List<BlockPos> failing = new ArrayList<>();
            for (BlockPos pos : StationAssembly.blocksOf(space, ship)) {
                BlockState state = space.getBlockState(pos);
                if (space.getBlockEntity(pos) instanceof HelmBlockEntity found) {
                    helm = found;
                } else if (state.is(hullBlock) && BlockWearStage.of(state) == BlockWearStage.WORN) {
                    worn = pos.immutable();
                } else if (state.is(hullBlock) && BlockWearStage.of(state) == BlockWearStage.FAILING) {
                    failing.add(pos.immutable());
                }
            }
            HelmBlockEntity aboard = helm;
            BlockPos wornPos = worn;
            if (aboard == null || wornPos == null || failing.size() != 2) {
                clean(space, ship);
                helper.fail("the vessel lacks its Helm or hulls: " + aboard + ", " + wornPos + ", " + failing);
                return;
            }
            Ghosts.breakLeaving(space, failing.get(0), false, null);
            helper.runAfterDelay(2, () -> {
                Map<String, Object> first = lua.getWear(aboard);
                // Worn further: the same counts until a second has passed.
                space.setBlock(wornPos, space.getBlockState(wornPos).setValue(BlockWearStage.STAGE, BlockWearStage.DAMAGED), 2);
                Map<String, Object> soon = lua.getWear(aboard);
                helper.runAfterDelay(WearCensus.READOUT_TICKS, () -> {
                    Map<String, Object> later = lua.getWear(aboard);
                    clean(space, ship);
                    String id = BuiltInRegistries.BLOCK.getKey(hullBlock).toString();
                    helper.assertTrue(alone == null, "a Helm on no vessel read " + alone);
                    helper.assertTrue(first != null && counts(first, 1, 1, 1, 1, 1) && Map.of(id, 1).equals(first.get("missing")),
                            "the vessel read " + first);
                    helper.assertTrue(first.equals(soon), "read again within a second, the counts changed: " + first + " then " + soon);
                    helper.assertTrue(later != null && counts(later, 1, 0, 2, 1, 1), "a second later the vessel read " + later);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A holo projector built into a vessel, showing the {@code wear} readout (block wear PR 8b), gives its condition: two hull plating
     * blocks, one whole and one damaged, read 67% (four stages left of six), and a broken one is missing, named as the game names it
     * ("Hull Plate", not its id's "Hull plating", 2026-11-28). Off any vessel it says so.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aHoloProjectorAboardShowsItsVesselsCondition(GameTestHelper helper) {
        BlockPos at = new BlockPos(531_000, 80, 40);
        BlockPos alone = at.offset(0, 0, 4);
        TestAreas.inLoadedArea(helper, at, 3, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            Block hullBlock = hullPlating();
            BlockState hull = hullBlock.defaultBlockState();
            space.setBlock(at, Blocks.IRON_BLOCK.defaultBlockState(), 2);
            space.setBlock(at.above(), ModBlocks.HOLO_PROJECTOR.get().defaultBlockState(), 3);
            space.setBlock(at.east(), hull, 2);
            space.setBlock(at.west(), hull.setValue(BlockWearStage.STAGE, BlockWearStage.DAMAGED), 2);
            space.setBlock(at.north(), hull, 2);
            space.setBlock(alone, ModBlocks.HOLO_PROJECTOR.get().defaultBlockState(), 3);
            List<String> off = ReadoutKinds.WEAR.get().lines(space, alone);
            var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(at, space, 100, null);
            ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(space, at, gathered.blocks(), gathered.boundingBox());
            helper.assertTrue(ship != null, "the vessel was not made");
            ship.setName("vr_test_wear_holo");
            BlockPos projector = null;
            BlockPos iron = null;
            for (BlockPos pos : StationAssembly.blocksOf(space, ship)) {
                BlockState state = space.getBlockState(pos);
                if (state.is(ModBlocks.HOLO_PROJECTOR.get())) {
                    projector = pos.immutable();
                } else if (state.is(Blocks.IRON_BLOCK)) {
                    iron = pos.immutable();
                }
            }
            BlockPos shown = projector;
            BlockPos ironPos = iron;
            if (shown == null || ironPos == null || !space.getBlockState(ironPos.north()).is(hullBlock)) {
                clean(space, ship);
                space.setBlock(alone, Blocks.AIR.defaultBlockState(), 3);
                helper.fail("the vessel lacks its projector or hulls: " + shown + ", " + ironPos);
                return;
            }
            Ghosts.breakLeaving(space, ironPos.north(), false, null);
            helper.runAfterDelay(2, () -> {
                List<String> aboard = ReadoutKinds.WEAR.get().lines(space, shown);
                clean(space, ship);
                space.setBlock(alone, Blocks.AIR.defaultBlockState(), 3);
                helper.assertTrue(List.of("CONDITION", "Not aboard a vessel").equals(off), "off any vessel it showed " + off);
                helper.assertTrue(List.of("CONDITION", "Condition 67%", "Whole 1  Worn 0", "Damaged 1  Failing 0", "Missing 1 block",
                        "  Hull Plate x1").equals(aboard), "aboard it showed " + aboard);
                helper.succeed();
            });
        });
    }

    /** The plain hull plating block. */
    static Block hullPlating() {
        return ModBlocks.HULL.values().stream().filter(each -> each.grade().name().equals("hull_plating")).findFirst().orElseThrow().block().get();
    }

    private static boolean counts(Map<String, Object> read, int whole, int worn, int damaged, int failing, int ghosts) {
        return Integer.valueOf(whole).equals(read.get("whole")) && Integer.valueOf(worn).equals(read.get("worn"))
                && Integer.valueOf(damaged).equals(read.get("damaged")) && Integer.valueOf(failing).equals(read.get("failing"))
                && Integer.valueOf(ghosts).equals(read.get("ghosts"));
    }

    static void clean(ServerLevel space, ServerSubLevel ship) {
        if (ship != null && !ship.isRemoved()) {
            Ghosts.forget(space, ship.getUniqueId());
            SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
        }
    }
}
