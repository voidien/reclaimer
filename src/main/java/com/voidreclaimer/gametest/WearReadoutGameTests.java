package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.blockwear.BlockWearStage;
import com.voidreclaimer.blockwear.Ghosts;
import com.voidreclaimer.blockwear.WearCensus;
import com.voidreclaimer.compat.cc.HelmPeripheral;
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
        NaniteGameTests.inLoadedArea(helper, at, 3, () -> {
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
