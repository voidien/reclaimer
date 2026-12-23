package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.body.lifter.LiftCheck;
import com.voidreclaimer.body.lifter.LifterLoad;
import com.voidreclaimer.body.lifter.Lifters;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.gametest.RestartTests;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.station.StationAssembly;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A Lifter aboard a station: a chest taken off its deck, set down on it, by hand and by a death, and in one place after a crash. */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class LifterShipGameTests {
    private static final UUID PLAYER = UUID.fromString("7a1c6c0e-52f1-4b0e-9d0b-3f8a7be11477");

    private LifterShipGameTests() {}

    private static String name(BlockPos anchor) {
        return "Lifter " + anchor.getX();
    }

    /** The chest's cell on the deck of the station at {@code anchor}, in the station's own plot. */
    private static BlockPos chest(ServerLevel level, BlockPos anchor) {
        return StationRigs.anchorOf(level, name(anchor)).getBlockPos().south().above();
    }

    private static int stored(ServerLevel level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof Container chest ? chest.countItem(Items.DIAMOND) : 0;
    }

    private static int carried(LifterLoad load) {
        int count = 0;
        if (load != null) {
            for (Tag item : load.saved().getCompound("block").getList("Items", Tag.TAG_COMPOUND)) {
                count += ((CompoundTag) item).getInt("count");
            }
        }
        return count;
    }

    private static LifterLoad load(ServerPlayer player) {
        return Lifters.load(Bodies.data(player).section("pack"));
    }

    /** A click on the top of the deck beside the chest's place, as the client aims it. */
    private static void setDown(ServerPlayer player, BlockPos deck) {
        Lifters.use(player, false, new BlockHitResult(Ships.worldCentre(player.level(), deck).add(0, 0.5, 0), Direction.UP, deck, false));
    }

    /** Builds a station with a chest of 40 diamonds on its deck and a Diver with a Lifter beside it, and hands them on once it is there. */
    private static void aboard(GameTestHelper helper, BlockPos anchor, java.util.function.Supplier<ServerPlayer> joins, BiConsumer<ServerPlayer, BlockPos> then) {
        TestAreas.inLoadedArea(helper, anchor, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var result = StationRigs.anchorStation(level.getServer(), level, anchor, name(anchor), StationRigs.DECK, (space, deck) -> {
                space.setBlock(deck.above(), Blocks.CHEST.defaultBlockState(), 3);
                ((Container) space.getBlockEntity(deck.above())).setItem(5, new ItemStack(Items.DIAMOND, 40));
                // A post beside the deck's end, two blocks over it: the vessel's box is as high, so the air over the deck is in it.
                BlockPos post = deck.south(2).east();
                BlockPos.betweenClosed(post, post.above(2)).forEach(pos -> space.setBlock(pos, Blocks.STONE.defaultBlockState(), 3));
            });
            helper.assertTrue(result == StationAssembly.Result.ASSEMBLED, "assembly said " + result);
            ServerPlayer player = joins.get();
            helper.startSequence().thenWaitUntil(() -> helper.assertTrue(StationRigs.anchorOf(level, name(anchor)) != null, "no station")).thenExecuteAfter(5, () -> {
                player.getInventory().clearContent();
                Bodies.store(player, Bodies.preset(BuiltinBodies.DIVER).withSection("pack", new ItemStack(ModItems.LIFTER_PACK.get())));
                EnergyData energy = player.getData(ModAttachments.ENERGY);
                player.setData(ModAttachments.ENERGY, new EnergyData(energy.capacity(), energy.capacity(), false));
                BlockPos chest = chest(level, anchor);
                Vec3 beside = Ships.worldCentre(level, chest).add(0, 1.5, 0);
                player.teleportTo(beside.x, beside.y, beside.z);
                then.accept(player, chest);
            });
        });
    }

    /** Off the deck and on it again beside its old place, all of it; with nothing aimed at, a vessel this near keeps it on the back. */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aChestIsLiftedFromADeckAndSetDownOnIt(GameTestHelper helper) {
        BlockPos anchor = new BlockPos(1_745_000, 200, 3_000);
        aboard(helper, anchor, () -> TestPlayers.survivalInDeepSpace(helper, anchor.getX() + 0.5, anchor.getY() + 3, anchor.getZ() + 0.5), (player, chest) -> {
            ServerLevel level = player.serverLevel();
            LiftCheck lifted = Lifters.lift(player, chest);
            helper.assertTrue(lifted == LiftCheck.OK && level.getBlockState(chest).isAir() && carried(load(player)) == 40, "lifting said " + lifted + ", the pack has " + carried(load(player)));
            // Looking along the deck from its north end, over it: the three cells ahead are free and in the vessel's box.
            Vec3 eyes = Ships.worldCentre(level, chest.above().north(2));
            player.teleportTo(eyes.x, eyes.y - player.getEyeHeight(), eyes.z);
            player.setYRot(0f);
            player.setXRot(0f);
            Lifters.use(player, false, null);
            helper.assertTrue(carried(load(player)) == 40, "it was set down in the open beside a vessel");
            setDown(player, chest.below());
            int stands = stored(level, chest);
            boolean free = load(player) == null;
            StationRigs.remove(level.getServer(), level, anchor, name(anchor));
            TestPlayers.remove(player);
            helper.assertTrue(stands == 40 && free, "the deck has " + stands + " of 40, the pack is " + (free ? "free" : "not free"));
            helper.succeed();
        });
    }

    /** A chest that is a vessel by itself stays: Sable takes a vessel with no block off the disk later than the lift is written. */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void theOnlyBlockOfAVesselStays(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_745_960, 200, 3_000);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(at, Blocks.CHEST.defaultBlockState(), 3);
            ((Container) level.getBlockEntity(at)).setItem(5, new ItemStack(Items.DIAMOND, 40));
            var ship = dev.ryanhcode.sable.api.SubLevelAssemblyHelper.assembleBlocks(level, at, java.util.List.of(at), new dev.ryanhcode.sable.companion.math.BoundingBox3i(at, at));
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY() + 2, at.getZ() + 0.5);
            helper.startSequence().thenExecuteAfter(5, () -> {
                Bodies.store(player, Bodies.preset(BuiltinBodies.DIVER).withSection("pack", new ItemStack(ModItems.LIFTER_PACK.get())));
                EnergyData energy = player.getData(ModAttachments.ENERGY);
                player.setData(ModAttachments.ENERGY, new EnergyData(energy.capacity(), energy.capacity(), false));
                BlockPos chest = Ships.blocksOf(level, ship).iterator().next();
                LiftCheck said = Lifters.lift(player, chest);
                int stands = stored(level, chest);
                boolean free = load(player) == null;
                AeronauticsGameTests.removeAll(level, java.util.List.of(ship));
                TestPlayers.remove(player);
                helper.assertTrue(said == LiftCheck.LAST_OF_VESSEL && stands == 40 && free, "it says " + said + ", the vessel has " + stands + " of 40, the pack is " + (free ? "free" : "not free"));
                helper.succeed();
            });
        });
    }

    /** A death aboard sets it down on the deck, as part of the vessel. */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aDeathAboardSetsTheChestDownOnTheDeck(GameTestHelper helper) {
        BlockPos anchor = new BlockPos(1_745_240, 200, 3_000);
        aboard(helper, anchor, () -> TestPlayers.survivalInDeepSpace(helper, anchor.getX() + 0.5, anchor.getY() + 3, anchor.getZ() + 0.5), (player, chest) -> {
            ServerLevel level = player.serverLevel();
            Lifters.lift(player, chest);
            Vec3 over = Ships.worldCentre(level, chest.above());
            player.teleportTo(over.x, over.y - 0.5, over.z);
            TestPlayers.endSpawnProtection(player);
            player.hurt(level.damageSources().generic(), Float.MAX_VALUE);
            UUID id = TestEventListeners.WRECKS.remove(player.getUUID());
            BodyHost wreck = id != null && level.getEntity(id) instanceof BodyHost host ? host : null;
            int inWreck = wreck == null ? -1 : carried(Lifters.load(Bodies.data(wreck).section("pack")));
            int stands = 0;
            for (BlockPos pos : BlockPos.betweenClosed(chest.offset(-7, -7, -7), chest.offset(7, 7, 7))) {
                stands += Ships.shipAt(level, pos) == null ? 0 : stored(level, pos);
            }
            if (wreck != null) {
                wreck.discard();
            }
            StationRigs.remove(level.getServer(), level, anchor, name(anchor));
            TestPlayers.remove(player);
            helper.assertTrue(stands == 40 && inWreck == 0, "the vessel has " + stands + " of 40, the wreck " + inWreck);
            helper.succeed();
        });
    }

    private static final BlockPos LIFTED = new BlockPos(1_745_480, 200, 3_000);
    private static final BlockPos SET_DOWN = new BlockPos(1_745_720, 200, 3_000);

    private static ServerPlayer known(GameTestHelper helper, BlockPos anchor) {
        ServerPlayer player = TestPlayers.joinAs(helper, PLAYER);
        player.teleportTo(TestPlayers.deepSpace(helper), anchor.getX() + 0.5, anchor.getY() + 3, anchor.getZ() + 0.5, 0f, 0f);
        player.hasChangedDimension();
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        return player;
    }

    private static void after(GameTestHelper helper, BlockPos anchor, boolean inThePack) {
        TestAreas.inLoadedArea(helper, anchor, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            helper.startSequence().thenWaitUntil(() -> helper.assertTrue(StationRigs.anchorOf(level, name(anchor)) != null, "the station did not come back")).thenExecute(() -> {
                ServerPlayer player = TestPlayers.joinAs(helper, PLAYER);
                int carried = carried(load(player));
                int stands = stored(level, chest(level, anchor));
                TestPlayers.remove(player);
                StationRigs.remove(level.getServer(), level, anchor, name(anchor));
                helper.assertTrue(carried == (inThePack ? 40 : 0) && stands == (inThePack ? 0 : 40), "of 40, the pack has " + carried + " and the vessel " + stands);
                helper.succeed();
            });
        });
    }

    /** Lifted off a vessel nothing has saved since: the vessel is written with it, or the chest would be aboard and on the back. */
    @GameTest(template = "empty", timeoutTicks = 700)
    public static void aLiftFromAVesselOutlivesACrashBeforeRestart(GameTestHelper helper) {
        aboard(helper, LIFTED, () -> known(helper, LIFTED), (player, chest) -> {
            player.server.saveEverything(true, true, true);
            LiftCheck lifted = Lifters.lift(player, chest);
            helper.assertTrue(lifted == LiftCheck.OK, "lifting said " + lifted);
            RestartTests.crash();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aLiftFromAVesselOutlivesACrashAfterRestart(GameTestHelper helper) {
        after(helper, LIFTED, true);
    }

    @GameTest(template = "empty", timeoutTicks = 700)
    public static void aSetDownAboardOutlivesACrashBeforeRestart(GameTestHelper helper) {
        aboard(helper, SET_DOWN, () -> known(helper, SET_DOWN), (player, chest) -> {
            Lifters.lift(player, chest);
            player.server.saveEverything(true, true, true);
            setDown(player, chest.below());
            helper.assertTrue(load(player) == null, "not set down");
            RestartTests.crash();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aSetDownAboardOutlivesACrashAfterRestart(GameTestHelper helper) {
        after(helper, SET_DOWN, false);
    }
}
