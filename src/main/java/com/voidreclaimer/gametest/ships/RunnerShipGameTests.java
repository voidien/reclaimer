package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.body.runner.RunnerFilters;
import com.voidreclaimer.body.runner.RunnerStatus;
import com.voidreclaimer.body.runner.RunnerTrip;
import com.voidreclaimer.body.runner.Runners;
import com.voidreclaimer.earth.FormerShips;
import com.voidreclaimer.earth.Relaid;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.gametest.RestartTests;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.helper.HelperLinks;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.station.StationAssembly;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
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
            Vec3[] turned = {null};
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
                if (trip != null && trip.leg() == RunnerTrip.Leg.BACK) {
                    turned[0] = trip.from();
                }
                helper.assertTrue(trip == null && player.getInventory().countItem(Items.TORCH) == 64, "it has " + player.getInventory().countItem(Items.TORCH)
                        + " torches; status " + Runners.status(player) + ", trip " + trip);
            }).thenExecute(() -> {
                // Where the ship is, not where its blocks are kept.
                helper.assertTrue(turned[0] != null && turned[0].distanceTo(Vec3.atCenterOf(anchor)) < 16, "it turned back at " + turned[0]);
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

    /** The ship its home is aboard has been through the Atmospheric Portal since, and is a new ship: the Runner finds its home there, and the pack keeps the new place. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aRunnerFindsItsHomeOnAShipThatCrossedThePortal(GameTestHelper helper) {
        BlockPos anchor = new BlockPos(1_739_000, 200, 0);
        String name = "Runner " + anchor.getX();
        TestAreas.inLoadedArea(helper, anchor, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var server = level.getServer();
            var result = StationRigs.anchorStation(server, level, anchor, name, StationRigs.DECK, (space, deck) ->
                    space.setBlock(deck.above(), ModBlocks.FABRICATOR.get().defaultBlockState(), 3));
            helper.assertTrue(result == StationAssembly.Result.ASSEMBLED, "assembly said " + result);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, anchor.getX() + 0.5, anchor.getY() + 1, anchor.getZ() + 9.0);
            player.getInventory().clearContent();
            int[] ticks = {0};
            // Where the ship it was had the Fabricator: nothing is there now.
            UUID was = new UUID(0x7E57L, 0xF0A8L);
            helper.startSequence().thenWaitUntil(() -> helper.assertTrue(StationRigs.anchorOf(level, name) != null, "no station")).thenExecuteAfter(5, () -> {
                BlockPos fabricator = StationRigs.anchorOf(level, name).getBlockPos().south().above();
                BlockPos before = fabricator.offset(80_000, 0, 0);
                var ship = Ships.shipAt(level, fabricator);
                CompoundTag data = ship.getUserDataTag() == null ? new CompoundTag() : ship.getUserDataTag();
                FormerShips.crossed(data, was, ship.getUniqueId(), new Relaid(before.offset(2, 0, 0), fabricator.offset(0, 0, -2), 1));
                ship.setUserDataTag(data);
                ItemStack pack = new ItemStack(ModItems.RUNNER_PACK.get());
                // Linked on the other side, so the links name that dimension.
                pack.set(ModDataComponents.HELPER_LINKS.get(), HelperLinks.EMPTY.withDestination(before).madeIn(RuinedEarth.DIMENSION).withShips(Map.of(before, was)));
                pack.set(ModDataComponents.RUNNER_FILTERS.get(), new RunnerFilters(new ItemStack(Items.TORCH), ItemStack.EMPTY));
                Bodies.store(player, Bodies.preset(BuiltinBodies.DIVER).withSection("pack", pack));
            }).thenWaitUntil(() -> {
                player.doTick();
                helper.assertTrue(++ticks[0] > 45, "waiting");
            }).thenExecute(() -> {
                BlockPos fabricator = StationRigs.anchorOf(level, name).getBlockPos().south().above();
                HelperLinks links = Runners.links(Bodies.data(player).section("pack"));
                RunnerStatus status = Runners.status(player);
                UUID now = Ships.idAt(level, fabricator);
                StationRigs.remove(server, level, anchor, name);
                TestPlayers.remove(player);
                helper.assertTrue(links.equals(HelperLinks.EMPTY.withDestination(fabricator).madeIn(level.dimension()).withShips(Map.of(fabricator, now))),
                        "its home is " + links + ", the Fabricator is at " + fabricator + " on " + now + "; status " + status);
                helper.assertTrue(status == RunnerStatus.IDLE, "with nothing to carry at a home it can reach, it says " + status);
                helper.succeed();
            });
        });
    }

    private static final BlockPos CRASHED = new BlockPos(1_719_000, 200, 3_000);
    private static final String CRASHED_NAME = "Runner " + CRASHED.getX();
    private static final UUID PLAYER = UUID.fromString("7a1c6c0e-52f1-4b0e-9d0b-3f8a7be11223");

    /**
     * A stack put away aboard a station that has not been saved since: Sable saves the barrel with the ship, so the player is not saved ahead
     * of it, and a crash puts the stack back in the inventory. Saved alone, the player's file would have it nowhere.
     */
    @GameTest(template = "empty", timeoutTicks = 700)
    public static void aRunnersPutAboardOutlivesACrashBeforeRestart(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, CRASHED, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var server = level.getServer();
            var result = StationRigs.anchorStation(server, level, CRASHED, CRASHED_NAME, StationRigs.DECK, (space, deck) -> {
                space.setBlock(deck.above(), ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
                space.setBlock(deck.above().south(), Blocks.BARREL.defaultBlockState(), 3);
            });
            helper.assertTrue(result == StationAssembly.Result.ASSEMBLED, "assembly said " + result);
            ServerPlayer player = TestPlayers.joinAs(helper, PLAYER);
            player.teleportTo(level, CRASHED.getX() + 0.5, CRASHED.getY() + 1, CRASHED.getZ() + 9.0, 0f, 0f);
            player.hasChangedDimension();
            player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            player.getInventory().clearContent();
            helper.startSequence().thenWaitUntil(() -> helper.assertTrue(StationRigs.anchorOf(level, CRASHED_NAME) != null, "no station")).thenExecuteAfter(5, () -> {
                BlockPos fabricator = StationRigs.anchorOf(level, CRASHED_NAME).getBlockPos().south().above();
                UUID ship = ((dev.ryanhcode.sable.sublevel.ServerSubLevel) Ships.shipAt(level, fabricator)).getUniqueId();
                ItemStack pack = new ItemStack(ModItems.RUNNER_PACK.get());
                pack.set(ModDataComponents.HELPER_LINKS.get(), HelperLinks.EMPTY.withDestination(fabricator).madeIn(level.dimension()).withShips(Map.of(fabricator, ship)));
                pack.set(ModDataComponents.RUNNER_FILTERS.get(), new RunnerFilters(ItemStack.EMPTY, new ItemStack(Items.COBBLESTONE)));
                Bodies.store(player, Bodies.preset(BuiltinBodies.DIVER).withSection("pack", pack));
                player.getInventory().items.set(10, new ItemStack(Items.COBBLESTONE, 64));
                EnergyData energy = player.getData(ModAttachments.ENERGY);
                player.setData(ModAttachments.ENERGY, new EnergyData(energy.capacity(), energy.capacity(), false));
                server.saveEverything(true, true, true);
            }).thenWaitUntil(() -> {
                player.doTick();
                helper.assertTrue(barrel(level) == 64 && player.getInventory().countItem(Items.COBBLESTONE) == 0, "aboard there are " + barrel(level) + "; status "
                        + Runners.status(player) + ", trip " + trip(player));
            }).thenExecute(RestartTests::crash);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aRunnersPutAboardOutlivesACrashAfterRestart(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, CRASHED, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            helper.startSequence().thenWaitUntil(() -> helper.assertTrue(StationRigs.anchorOf(level, CRASHED_NAME) != null, "the station did not come back")).thenExecute(() -> {
                ServerPlayer player = TestPlayers.joinAs(helper, PLAYER);
                int has = player.getInventory().countItem(Items.COBBLESTONE);
                int stored = barrel(level);
                RunnerTrip trip = trip(player);
                TestPlayers.remove(player);
                StationRigs.remove(level.getServer(), level, CRASHED, CRASHED_NAME);
                helper.assertTrue(has == 64 && stored == 0 && trip == null, "of 64, the player has " + has + " and the ship " + stored + "; the trip: " + trip);
                helper.succeed();
            });
        });
    }

    private static int barrel(ServerLevel level) {
        return ((Container) level.getBlockEntity(StationRigs.anchorOf(level, CRASHED_NAME).getBlockPos().south(2).above())).countItem(Items.COBBLESTONE);
    }

    private static RunnerTrip trip(ServerPlayer player) {
        return Runners.trip(Bodies.data(player).section("pack"));
    }
}
