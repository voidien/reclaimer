package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.debug.ShipSpeed;
import com.voidreclaimer.gametest.PlotTicks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.station.StationAssembly;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A Galley Counter opens the game's own crafting grid, in the world and aboard a vessel, and keeps nothing of what is on it. */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class GalleyGameTests {
    private GalleyGameTests() {}

    /** Planks come out of it, and what is left on the grid comes back: closed, walked away from, its counter broken, and its player gone. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aGalleyCounterCraftsAndGivesTheRestBack(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_921_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(at, ModBlocks.GALLEY_COUNTER.get().defaultBlockState(), 3);
            Vec3 before = new Vec3(at.getX() + 0.5, at.getY() + 0.5, at.getZ() - 1.5);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, before.x, before.y, before.z);

            craftPlanks(helper, player, level, at);
            player.closeContainer();
            assertBack(helper, player, "closed");

            craftPlanks(helper, player, level, at);
            player.setPos(before.add(0, 0, -30));
            player.tick();
            assertBack(helper, player, "walked away from");

            player.setPos(before);
            craftPlanks(helper, player, level, at);
            level.destroyBlock(at, false);
            player.tick();
            assertBack(helper, player, "broken");

            level.setBlock(at, ModBlocks.GALLEY_COUNTER.get().defaultBlockState(), 3);
            craftPlanks(helper, player, level, at);
            TestPlayers.disconnect(player, Component.literal("gone"));
            var saved = level.getServer().getPlayerList().load(player);
            helper.assertTrue(saved.isPresent(), "the player who left was not saved");
            var inventory = new net.minecraft.world.entity.player.Inventory(player);
            inventory.load(saved.get().getList("Inventory", net.minecraft.nbt.Tag.TAG_COMPOUND));
            helper.assertTrue(inventory.countItem(Items.OAK_LOG) == 3 && inventory.countItem(Items.OAK_PLANKS) == 4, "saved with the player who left: " + inventory.items);
            var fell = level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(40));
            helper.assertTrue(fell.isEmpty(), "on the floor: " + fell);
            level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }

    /** The same aboard a vessel under way: the grid stays open while its player is beside it, and closes and gives back once the vessel is out of reach. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aGalleyCounterCraftsAboardAMovingVessel(GameTestHelper helper) {
        BlockPos deck = new BlockPos(1_921_600, 80, 0);
        ServerLevel level = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, level, deck, 3, () -> {
            for (BlockPos plate : BlockPos.betweenClosed(deck.offset(-1, 0, -1), deck.offset(1, 0, 1))) {
                level.setBlock(plate, Blocks.IRON_BLOCK.defaultBlockState(), 2);
            }
            level.setBlock(deck.above(), ModBlocks.GALLEY_COUNTER.get().defaultBlockState(), 2);
            var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(deck, level, 100, null);
            ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(level, deck, gathered.blocks(), gathered.boundingBox());
            ship.setName("Test Galley");
            PlotTicks.whenAboardTicks(helper, () -> ship, 5, () -> {
                BlockPos counter = null;
                for (BlockPos aboard : StationAssembly.blocksOf(level, ship)) {
                    if (level.getBlockState(aboard).is(ModBlocks.GALLEY_COUNTER.get())) {
                        counter = aboard;
                    }
                }
                helper.assertTrue(counter != null, "no counter aboard");
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, deck.getX() + 0.5, deck.getY() + 1.5, deck.getZ() - 1.5);
                craftPlanks(helper, player, level, counter);
                ShipSpeed.set(ship, new Vec3(0, 0, 1));
                double from = ship.logicalPose().position().z();
                helper.startSequence().thenIdle(10).thenExecute(() -> {
                    double gone = ship.logicalPose().position().z() - from;
                    helper.assertTrue(gone > 0.1, "the vessel is not under way: " + gone);
                    player.tick();
                    helper.assertTrue(player.containerMenu instanceof CraftingMenu, "the grid closed beside its player, " + gone + " blocks on");
                    player.setPos(player.position().add(0, 0, -30));
                    player.tick();
                    assertBack(helper, player, "left behind");
                    TestPlayers.remove(player);
                    SubLevelContainer.getContainer(level).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                }).thenSucceed();
            });
        });
    }

    /** Opens it with four logs on the grid, makes four planks, and leaves three logs there and the planks on the cursor. */
    private static void craftPlanks(GameTestHelper helper, ServerPlayer player, ServerLevel level, BlockPos at) {
        player.getInventory().clearContent();
        player.gameMode.useItemOn(player, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at), Direction.NORTH, at, false));
        helper.assertTrue(player.containerMenu instanceof CraftingMenu, "a click opened " + player.containerMenu);
        helper.assertTrue(player.containerMenu.stillValid(player), "the grid closes at once");
        player.containerMenu.getSlot(5).set(new ItemStack(Items.OAK_LOG, 4));
        player.containerMenu.clicked(0, 0, ClickType.PICKUP, player);
        ItemStack made = player.containerMenu.getCarried();
        helper.assertTrue(made.is(Items.OAK_PLANKS) && made.getCount() == 4, "a log made " + made);
    }

    private static void assertBack(GameTestHelper helper, ServerPlayer player, String how) {
        helper.assertTrue(player.containerMenu == player.inventoryMenu, how + ", the grid is still open");
        var inventory = player.getInventory();
        helper.assertTrue(inventory.countItem(Items.OAK_LOG) == 3 && inventory.countItem(Items.OAK_PLANKS) == 4, how + ", the player has " + inventory.items);
    }
}
