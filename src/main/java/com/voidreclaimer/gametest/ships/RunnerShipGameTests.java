package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.body.runner.RunnerFilters;
import com.voidreclaimer.body.runner.RunnerStatus;
import com.voidreclaimer.body.runner.RunnerTrip;
import com.voidreclaimer.body.runner.Runners;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.station.StationAssembly;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A Runner whose home is aboard a station: it flies to where the ship is, and stays home once that ship has gone. */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class RunnerShipGameTests {
    private RunnerShipGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 700)
    public static void aRunnerServesAFabricatorAboardAStation(GameTestHelper helper) {
        BlockPos anchor = new BlockPos(1_718_000, 200, 3_000);
        String name = "Runner " + anchor.getX();
        TestAreas.inLoadedArea(helper, anchor, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var server = level.getServer();
            var result = StationRigs.anchorStation(server, level, anchor, name, StationRigs.DECK, (space, deck) -> {
                space.setBlock(deck.above(), ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
                space.setBlock(deck.above().south(), Blocks.BARREL.defaultBlockState(), 3);
                ((Container) space.getBlockEntity(deck.above().south())).setItem(0, new ItemStack(Items.TORCH, 64));
            });
            helper.assertTrue(result == StationAssembly.Result.ASSEMBLED, "assembly said " + result);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, anchor.getX() + 0.5, anchor.getY() + 1, anchor.getZ() + 9.0);
            player.getInventory().clearContent();
            int[] ticks = {0};
            helper.startSequence().thenWaitUntil(() -> helper.assertTrue(StationRigs.anchorOf(level, name) != null, "no station")).thenExecuteAfter(5, () -> {
                BlockPos fabricator = StationRigs.anchorOf(level, name).getBlockPos().south().above();
                ItemStack pack = new ItemStack(ModItems.RUNNER_PACK.get());
                player.getInventory().items.set(0, pack);
                player.getInventory().selected = 0;
                player.setShiftKeyDown(true);
                pack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(fabricator), Direction.UP, fabricator, false)));
                player.setShiftKeyDown(false);
                helper.assertTrue(Runners.links(pack).ships().containsKey(fabricator), "linked aboard: " + Runners.links(pack));
                pack.set(ModDataComponents.RUNNER_FILTERS.get(), new RunnerFilters(new ItemStack(Items.TORCH), new ItemStack(Items.COBBLESTONE)));
                Bodies.store(player, Bodies.preset(BuiltinBodies.DIVER).withSection("pack", pack.copy()));
                player.getInventory().items.set(0, ItemStack.EMPTY);
                player.getInventory().items.set(10, new ItemStack(Items.COBBLESTONE, 64));
                EnergyData energy = player.getData(ModAttachments.ENERGY);
                player.setData(ModAttachments.ENERGY, new EnergyData(energy.capacity(), energy.capacity(), false));
            }).thenWaitUntil(() -> {
                player.doTick();
                RunnerTrip trip = trip(player);
                helper.assertTrue(trip == null && player.getInventory().countItem(Items.TORCH) == 64, "it has " + player.getInventory().countItem(Items.TORCH)
                        + " torches; status " + Runners.status(player) + ", trip " + trip);
            }).thenExecute(() -> {
                Container barrel = (Container) level.getBlockEntity(StationRigs.anchorOf(level, name).getBlockPos().south(2).above());
                int stored = barrel.countItem(Items.COBBLESTONE);
                int kept = player.getInventory().countItem(Items.COBBLESTONE);
                StationRigs.remove(server, level, anchor, name);
                helper.assertTrue(stored == 64 && kept == 0 && barrel.countItem(Items.TORCH) == 0, "aboard there are " + stored + " cobblestone, and " + kept + " stayed");
                player.getInventory().items.set(10, new ItemStack(Items.COBBLESTONE, 64));
            }).thenWaitUntil(() -> {
                player.doTick();
                helper.assertTrue(++ticks[0] > 90, "waiting");
            }).thenExecute(() -> {
                RunnerStatus status = Runners.status(player);
                boolean stays = trip(player) == null && player.getInventory().countItem(Items.COBBLESTONE) == 64;
                TestPlayers.remove(player);
                helper.assertTrue(stays && status == RunnerStatus.HOME_NOT_LOADED, "with its ship gone it says " + status + ", stays " + stays);
                helper.succeed();
            });
        });
    }

    private static RunnerTrip trip(ServerPlayer player) {
        return Runners.trip(Bodies.data(player).section("pack"));
    }
}
