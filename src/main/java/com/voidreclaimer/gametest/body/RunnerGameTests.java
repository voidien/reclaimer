package com.voidreclaimer.gametest.body;

import com.simibubi.create.AllDataComponents;
import com.simibubi.create.AllItems;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.RunnerTripEvent;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyRules;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.body.runner.RunnerFilters;
import com.voidreclaimer.body.runner.RunnerMenu;
import com.voidreclaimer.body.runner.RunnerStatus;
import com.voidreclaimer.body.runner.RunnerTrip;
import com.voidreclaimer.body.runner.Runners;
import com.voidreclaimer.fabricator.StorageLabelBlock;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.ui.MenuRoundTripGameTests;
import com.voidreclaimer.gametest.WaitSpots;
import com.voidreclaimer.helper.HelperLinks;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.Climbs;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import io.netty.buffer.Unpooled;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Runner on a Diver's back: what its bot takes and brings, why it stands still, and that the stack it carries is in one place whatever
 * ends the trip. Every trip here is watched tick by tick ({@link RunnerRig#watch}). The crashes: {@link RunnerRestartGameTests}.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RunnerGameTests {
    private static final ItemStack NOTHING = ItemStack.EMPTY;

    private RunnerGameTests() {}

    private static ItemStack of(net.minecraft.world.item.Item item) {
        return new ItemStack(item);
    }

    /** One trip both ways: salvage goes to the barrel that holds it, and the bot brings torches back. The hotbar and the offhand keep theirs. */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aTripTakesSalvageHomeSortedAndBringsAStackBack(GameTestHelper helper) {
        RunnerRig.at(helper, new BlockPos(1_717_008, 80, 8), rig -> {
            var inventory = rig.player.getInventory();
            // The Fabricator looks west first: only the sorting sends cobblestone past an empty barrel to the east one, which holds some.
            rig.east().setItem(3, new ItemStack(Items.COBBLESTONE, 1));
            for (int slot = 5; slot < 8; slot++) {
                rig.east().setItem(slot, new ItemStack(Items.TORCH, 40));
            }
            inventory.items.set(0, new ItemStack(Items.COBBLESTONE, 64));
            inventory.offhand.set(0, new ItemStack(Items.COBBLESTONE, 32));
            inventory.items.set(12, new ItemStack(Items.COBBLESTONE, 50));
            inventory.items.set(13, new ItemStack(Items.DIRT, 64));
            rig.filters(of(Items.TORCH), of(Items.COBBLESTONE));
            rig.watch(Items.COBBLESTONE);
            float energy = rig.player.getData(ModAttachments.ENERGY).energy();
            GameTestSequence steps = helper.startSequence();
            rig.until(steps, () -> rig.on(RunnerTrip.Leg.OUT), () -> "the bot never left");
            steps.thenExecute(() -> {
                helper.assertTrue(rig.carried(Items.COBBLESTONE) == 50 && inventory.items.get(12).isEmpty(), "it left with " + rig.trip().carried());
                float paid = energy - rig.player.getData(ModAttachments.ENERGY).energy();
                // Two, less what the body took in over the same ticks.
                helper.assertTrue(paid > 1.5f, "the trip cost " + paid);
            });
            rig.until(steps, () -> rig.on(RunnerTrip.Leg.BACK), () -> "it never got home");
            steps.thenExecute(() -> {
                helper.assertTrue(RunnerRig.held(rig.east(), Items.COBBLESTONE) == 51, "the east barrel holds " + RunnerRig.held(rig.east(), Items.COBBLESTONE));
                helper.assertTrue(rig.carried(Items.TORCH) == 64 && RunnerRig.held(rig.east(), Items.TORCH) == 56 && rig.inventory(Items.TORCH) == 0,
                        "on the way back it carries " + rig.trip().carried());
            });
            rig.until(steps, () -> rig.trip() == null, () -> "it never came back");
            rig.during(steps, 120, () -> rig.trip() == null, () -> "it left again with nothing to do");
            steps.thenExecute(() -> {
                helper.assertTrue(rig.inventory(Items.TORCH) == 64, "there are " + rig.inventory(Items.TORCH) + " torches");
                helper.assertTrue(inventory.items.get(0).getCount() == 64 && inventory.offhand.get(0).getCount() == 32, "it took from the hotbar or the offhand");
                helper.assertTrue(rig.inventory(Items.DIRT) == 64, "it took what the filter does not let through");
                helper.assertTrue(Runners.status(rig.player) == RunnerStatus.IDLE, "it says " + Runners.status(rig.player));
            });
            rig.done(steps);
        });
    }

    /** "Bring" keeps the body at one stack of each item its List Filter lets through, counting what the hotbar has, and at no more. */
    @GameTest(template = "empty", timeoutTicks = 700)
    public static void aListFilterIsKeptAtOneStackOfEachItem(GameTestHelper helper) {
        RunnerRig.at(helper, new BlockPos(1_717_056, 80, 8), rig -> {
            for (int slot = 0; slot < 3; slot++) {
                rig.west().setItem(slot, new ItemStack(Items.ARROW, 64));
                rig.west().setItem(slot + 3, new ItemStack(Items.ENDER_PEARL, 16));
                rig.west().setItem(slot + 6, new ItemStack(Items.DIRT, 64));
            }
            ItemStack list = new ItemStack(AllItems.FILTER.get());
            list.set(AllDataComponents.FILTER_ITEMS, ItemContainerContents.fromItems(List.of(of(Items.ARROW), of(Items.ENDER_PEARL))));
            rig.player.getInventory().items.set(1, new ItemStack(Items.ARROW, 40));
            rig.filters(list, NOTHING);
            rig.watch(Items.ARROW);
            GameTestSequence steps = helper.startSequence();
            rig.until(steps, () -> rig.trip() == null && rig.inventory(Items.ARROW) == 64 && rig.inventory(Items.ENDER_PEARL) == 16, () -> "it has "
                    + rig.inventory(Items.ARROW) + " arrows and " + rig.inventory(Items.ENDER_PEARL) + " pearls");
            rig.during(steps, 130, () -> rig.trip() == null && rig.inventory(Items.DIRT) == 0, () -> "it left again with a stack of each");
            rig.done(steps);
        });
    }

    /** An item both filters let through stays at one stack: what is over goes home and nothing goes to and fro. */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void anItemInBothFiltersKeepsOneStackAndSendsTheRest(GameTestHelper helper) {
        RunnerRig.at(helper, new BlockPos(1_717_104, 80, 8), rig -> {
            rig.player.getInventory().items.set(10, new ItemStack(Items.COBBLESTONE, 64));
            rig.player.getInventory().items.set(11, new ItemStack(Items.COBBLESTONE, 64));
            rig.filters(of(Items.COBBLESTONE), of(Items.COBBLESTONE));
            rig.watch(Items.COBBLESTONE);
            GameTestSequence steps = helper.startSequence();
            rig.until(steps, () -> rig.trip() == null && RunnerRig.held(rig.west(), Items.COBBLESTONE) + RunnerRig.held(rig.east(), Items.COBBLESTONE) == 64,
                    () -> "the second stack never went home");
            rig.during(steps, 130, () -> rig.trip() == null && rig.inventory(Items.COBBLESTONE) == 64, () -> "the last stack left too");
            rig.done(steps);
        });
    }

    /** A pack fresh from the Replicator does nothing, and says what it waits for: no filters, then no home. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void nothingMovesBeforeItIsToldTo(GameTestHelper helper) {
        RunnerRig.at(helper, new BlockPos(1_717_152, 80, 8), rig -> {
            rig.player.getInventory().items.set(10, new ItemStack(Items.COBBLESTONE, 64));
            GameTestSequence steps = helper.startSequence();
            rig.during(steps, 90, () -> rig.trip() == null, () -> "it left with no filter set");
            steps.thenExecute(() -> {
                helper.assertTrue(Runners.status(rig.player) == RunnerStatus.NO_FILTERS, "with no filters it says " + Runners.status(rig.player));
                Bodies.store(rig.player, Bodies.data(rig.player).withSection(RunnerRig.BACK, new ItemStack(ModItems.RUNNER_PACK.get())));
                rig.filters(NOTHING, of(Items.COBBLESTONE));
            });
            rig.during(steps, 90, () -> rig.trip() == null, () -> "it left with no home");
            steps.thenExecute(() -> helper.assertTrue(Runners.status(rig.player) == RunnerStatus.NO_HOME && rig.inventory(Items.COBBLESTONE) == 64,
                    "with no home it says " + Runners.status(rig.player)));
            rig.done(steps);
        });
    }

    /**
     * One half of its work can't be done (no place at home for the cobblestone) while the other goes on (torches to fetch): it says why
     * once, not again after the trip, and its screen's reason still stands.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aReasonThatLastsIsSaidOnceAndNotAfterEachTrip(GameTestHelper helper) {
        RunnerRig.at(helper, new BlockPos(1_717_776, 80, 8), rig -> {
            RunnerRig.fill(rig.west(), 0);
            RunnerRig.fill(rig.east(), 0);
            // A label keeps the other containers to what they hold, so there is no place for cobblestone.
            BlockPos label = rig.home.west().above();
            rig.level.setBlock(label, Blocks.AIR.defaultBlockState(), 3);
            rig.level.setBlock(label, ModBlocks.STORAGE_LABEL.get().defaultBlockState().setValue(StorageLabelBlock.FACING, Direction.UP), 3);
            BlockEntityBehaviour.get(rig.level.getBlockEntity(label), FilteringBehaviour.TYPE).setFilter(new ItemStack(Items.IRON_INGOT));
            rig.player.getInventory().items.set(10, new ItemStack(Items.COBBLESTONE, 64));
            rig.filters(of(Items.TORCH), of(Items.COBBLESTONE));
            rig.watch(Items.TORCH);
            var chat = TestPlayers.recordPackets(rig.player, net.minecraft.network.protocol.game.ClientboundSystemChatPacket.class);
            GameTestSequence steps = helper.startSequence();
            rig.until(steps, () -> Runners.status(rig.player) == RunnerStatus.NO_PLACE_HOME, () -> "it never said there is no place at home");
            steps.thenExecute(() -> {
                rig.east().setItem(4, new ItemStack(Items.TORCH, 64));
                rig.watch(Items.TORCH);
            });
            rig.until(steps, () -> rig.trip() != null, () -> "it never left for the torches");
            rig.until(steps, () -> rig.trip() == null, () -> "it never came back");
            rig.until(steps, () -> Runners.status(rig.player) == RunnerStatus.NO_PLACE_HOME, () -> "after the trip it no longer knows there is no place at home");
            steps.thenExecute(() -> {
                TestPlayers.stopRecording(rig.player);
                long said = chat.stream().filter(packet -> packet instanceof net.minecraft.network.protocol.game.ClientboundSystemChatPacket line
                        && line.overlay() && line.content().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents words
                        && words.getKey().equals("message.void_reclaimer.runner.says")).count();
                helper.assertTrue(said == 1, "it said why " + said + " times over one trip, not once");
            });
            rig.done(steps);
        });
    }

    /** A storage with no place for the item keeps the bot home, saying so; one with room for part of a stack is sent that part. */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aStorageWithNoPlaceKeepsTheStackOnTheBody(GameTestHelper helper) {
        RunnerRig.at(helper, new BlockPos(1_717_200, 80, 8), rig -> {
            RunnerRig.fill(rig.west(), 0);
            RunnerRig.fill(rig.east(), 0);
            // A label anywhere, here one for iron, keeps the other containers to what they hold: without one, any barrel is for any item.
            BlockPos label = rig.home.west().above();
            rig.level.setBlock(label, Blocks.AIR.defaultBlockState(), 3);
            rig.level.setBlock(label, ModBlocks.STORAGE_LABEL.get().defaultBlockState().setValue(StorageLabelBlock.FACING, Direction.UP), 3);
            BlockEntityBehaviour.get(rig.level.getBlockEntity(label), FilteringBehaviour.TYPE).setFilter(new ItemStack(Items.IRON_INGOT));
            rig.player.getInventory().items.set(10, new ItemStack(Items.COBBLESTONE, 64));
            rig.filters(NOTHING, of(Items.COBBLESTONE));
            rig.watch(Items.COBBLESTONE);
            GameTestSequence steps = helper.startSequence();
            rig.during(steps, 90, () -> rig.trip() == null, () -> "it left for a full storage");
            steps.thenExecute(() -> {
                helper.assertTrue(Runners.status(rig.player) == RunnerStatus.NO_PLACE_HOME, "among stone it says " + Runners.status(rig.player));
                rig.east().setItem(4, new ItemStack(Items.COBBLESTONE, 64));
                rig.watch(Items.COBBLESTONE);
            });
            rig.during(steps, 60, () -> rig.trip() == null, () -> "it left for a full barrel of cobblestone");
            steps.thenExecute(() -> {
                helper.assertTrue(Runners.status(rig.player) == RunnerStatus.NO_ROOM_HOME, "with its place full it says " + Runners.status(rig.player));
                rig.east().setItem(4, new ItemStack(Items.COBBLESTONE, 54));
                rig.watch(Items.COBBLESTONE);
            });
            rig.until(steps, () -> rig.trip() != null, () -> "it never left for the ten that fit");
            steps.thenExecute(() -> helper.assertTrue(rig.carried(Items.COBBLESTONE) == 10, "it took " + rig.trip().carried()));
            rig.until(steps, () -> rig.trip() == null, () -> "it never came back");
            steps.thenExecute(() -> helper.assertTrue(rig.inventory(Items.COBBLESTONE) == 54 && RunnerRig.held(rig.east(), Items.COBBLESTONE) == 64,
                    rig.inventory(Items.COBBLESTONE) + " stayed"));
            rig.done(steps);
        });
    }

    /** The storage fills up, or its Fabricator goes, while the bot is on its way: it comes back with what it took. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aHomeThatFillsOrGoesOnTheWaySendsTheStackBack(GameTestHelper helper) {
        RunnerRig.at(helper, new BlockPos(1_717_248, 80, 8), rig -> {
            rig.player.getInventory().items.set(10, new ItemStack(Items.COBBLESTONE, 64));
            rig.filters(NOTHING, of(Items.COBBLESTONE));
            rig.watch(Items.COBBLESTONE);
            GameTestSequence steps = helper.startSequence();
            rig.until(steps, () -> rig.on(RunnerTrip.Leg.OUT), () -> "the bot never left");
            steps.thenExecute(() -> {
                RunnerRig.fill(rig.west(), 0);
                RunnerRig.fill(rig.east(), 0);
            });
            rig.until(steps, () -> rig.on(RunnerTrip.Leg.BACK), () -> "it never turned back from a full storage");
            steps.thenExecute(() -> helper.assertTrue(rig.carried(Items.COBBLESTONE) == 64, "it turned back with " + rig.trip().carried()));
            rig.until(steps, () -> rig.trip() == null, () -> "it never came back from a full storage");
            steps.thenExecute(() -> {
                helper.assertTrue(rig.inventory(Items.COBBLESTONE) == 64, "back from a full storage: " + rig.inventory(Items.COBBLESTONE));
                rig.west().clearContent();
            });
            rig.until(steps, () -> rig.on(RunnerTrip.Leg.OUT), () -> "the bot never left again");
            steps.thenExecute(() -> rig.level.setBlock(rig.home, Blocks.AIR.defaultBlockState(), 3));
            rig.until(steps, () -> rig.trip() == null, () -> "it never came back from a home that is gone");
            steps.thenExecute(() -> helper.assertTrue(rig.inventory(Items.COBBLESTONE) == 64, "back from no home: " + rig.inventory(Items.COBBLESTONE)));
            rig.during(steps, 60, () -> rig.trip() == null, () -> "it left for a home that is gone");
            steps.thenExecute(() -> helper.assertTrue(Runners.status(rig.player) == RunnerStatus.HOME_GONE, "it says " + Runners.status(rig.player)));
            rig.done(steps);
        });
    }

    /** What it brings and has no room for stays on its hooks, in the pack, and is handed over once there is room. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aStackWithNoRoomStaysOnTheBotUntilThereIs(GameTestHelper helper) {
        RunnerRig.at(helper, new BlockPos(1_717_296, 80, 8), rig -> {
            rig.west().setItem(0, new ItemStack(Items.TORCH, 64));
            rig.player.getInventory().items.set(9, new ItemStack(Items.TORCH, 10));
            rig.filters(of(Items.TORCH), NOTHING);
            rig.watch(Items.TORCH);
            GameTestSequence steps = helper.startSequence();
            rig.until(steps, () -> rig.on(RunnerTrip.Leg.BACK), () -> "it never fetched");
            steps.thenExecute(() -> {
                helper.assertTrue(rig.carried(Items.TORCH) == 54, "it fetched " + rig.trip().carried());
                rig.player.getInventory().items.get(9).setCount(40);
                rig.watch(Items.TORCH);
                rig.fillInventory();
            });
            rig.until(steps, () -> rig.on(RunnerTrip.Leg.HELD), () -> "it never came back");
            rig.during(steps, 90, () -> rig.carried(Items.TORCH) == 30 && rig.inventory(Items.TORCH) == 64, () -> "with no room it did not keep the rest");
            steps.thenExecute(() -> {
                helper.assertTrue(Runners.status(rig.player) == RunnerStatus.NO_ROOM_BODY, "it says " + Runners.status(rig.player));
                rig.player.getInventory().items.set(20, ItemStack.EMPTY);
            });
            rig.until(steps, () -> rig.trip() == null, () -> "it never handed the rest over");
            steps.thenExecute(() -> helper.assertTrue(rig.inventory(Items.TORCH) == 94, "it handed over " + rig.inventory(Items.TORCH)));
            rig.done(steps);
        });
    }

    /** Taken off, swapped for another, or left behind by a dimension: the bot is back at once, and its stack in the inventory. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aTripThatIsCutShortGivesTheStackBack(GameTestHelper helper) {
        RunnerRig.at(helper, new BlockPos(1_717_344, 80, 8), rig -> {
            ServerPlayer player = rig.player;
            player.getInventory().items.set(10, new ItemStack(Items.COBBLESTONE, 64));
            rig.filters(NOTHING, of(Items.COBBLESTONE));
            rig.watch(Items.COBBLESTONE);
            List<RunnerTripEvent.End> ends = new ArrayList<>();
            List<RunnerTrip> stale = new ArrayList<>();
            Consumer<RunnerTripEvent.End> hears = event -> {
                if (event.getEntity() == player) {
                    ends.add(event);
                    // An addon may put the pack it is given back on the body: that must not bring the stack with it.
                    RunnerTrip told = Runners.trip(event.getPack());
                    if (told != null) {
                        stale.add(told);
                    }
                }
            };
            NeoForge.EVENT_BUS.addListener(RunnerTripEvent.End.class, hears);
            GameTestSequence steps = helper.startSequence();
            rig.until(steps, () -> rig.on(RunnerTrip.Leg.OUT), () -> "the bot never left");
            steps.thenExecute(() -> {
                BodyRules.Check arm = Bodies.removeSection(player, "left_arm");
                helper.assertTrue(arm == BodyRules.Check.OK && rig.on(RunnerTrip.Leg.OUT), "an arm taken off (" + arm + ") called the bot back: " + rig.trip());
                BodyRules.Check off = Bodies.removeSection(player, RunnerRig.BACK);
                int slot = TestPlayers.slotOf(player.getInventory(), ModItems.RUNNER_PACK.get());
                helper.assertTrue(off == BodyRules.Check.OK && slot >= 0 && rig.inventory(Items.COBBLESTONE) == 64, "taken off: " + off + ", " + rig.inventory(Items.COBBLESTONE));
                helper.assertTrue(Runners.trip(player.getInventory().items.get(slot)) == null, "the pack in the inventory still has a trip");
                helper.assertTrue(ends.size() == 1 && ends.getFirst().isCutShort() && ends.getFirst().getBrought().getCount() == 64, "the end was told " + ends.size() + " times");
                helper.assertTrue(stale.isEmpty(), "the pack told of still carries " + stale);
                helper.assertTrue(Bodies.installSection(player, RunnerRig.BACK, slot) == BodyRules.Check.OK, "it did not go on again");
            });
            rig.until(steps, () -> rig.on(RunnerTrip.Leg.OUT), () -> "the bot never left again");
            steps.thenExecute(() -> {
                player.getInventory().items.set(5, new ItemStack(ModItems.RUNNER_PACK.get()));
                BodyRules.Check swap = Bodies.installSection(player, RunnerRig.BACK, 5);
                int slot = TestPlayers.slotOf(player.getInventory(), ModItems.RUNNER_PACK.get());
                helper.assertTrue(swap == BodyRules.Check.OK && slot >= 0 && rig.inventory(Items.COBBLESTONE) == 64
                        && Runners.trip(player.getInventory().items.get(slot)) == null, "swapped: " + swap + ", " + rig.inventory(Items.COBBLESTONE));
                helper.assertTrue(Bodies.installSection(player, RunnerRig.BACK, slot) == BodyRules.Check.OK, "the first did not go on again");
            });
            rig.until(steps, () -> rig.on(RunnerTrip.Leg.OUT), () -> "the bot never left a third time");
            steps.thenExecute(() -> {
                rig.watch(Items.AIR);
                Vec3 at = player.position();
                // The lock keeps a survival player out of the Overworld.
                player.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
                player.teleportTo(player.server.getLevel(Level.OVERWORLD), at.x, 200, at.z, 0f, 0f);
                player.hasChangedDimension();
                player.doTick();
                helper.assertTrue(player.level().dimension() == Level.OVERWORLD, "it never left " + player.level().dimension());
                helper.assertTrue(rig.trip() == null && rig.inventory(Items.COBBLESTONE) == 64, "in another dimension: " + rig.trip() + ", " + rig.inventory(Items.COBBLESTONE));
                NeoForge.EVENT_BUS.unregister(hears);
            });
            rig.done(steps);
        });
    }

    /** A logout ends the trip: the player that comes back has the stack, once. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aLogoutOnTheWayGivesTheStackBack(GameTestHelper helper) {
        RunnerRig.at(helper, new BlockPos(1_717_392, 80, 8), rig -> {
            rig.player.getInventory().items.set(10, new ItemStack(Items.COBBLESTONE, 64));
            rig.filters(NOTHING, of(Items.COBBLESTONE));
            rig.watch(Items.COBBLESTONE);
            GameTestSequence steps = helper.startSequence();
            rig.until(steps, () -> rig.on(RunnerTrip.Leg.OUT), () -> "the bot never left");
            steps.thenExecute(() -> {
                ServerPlayer back = TestPlayers.rejoin(helper, rig.player);
                RunnerTrip trip = Runners.trip(Bodies.data(back).section(RunnerRig.BACK));
                int has = back.getInventory().countItem(Items.COBBLESTONE);
                TestPlayers.remove(back);
                helper.assertTrue(trip == null && has == 64, "back with " + has + ", trip " + trip);
                helper.succeed();
            });
        });
    }

    /** A body lost on the way leaves its stack in its wreck, in its rows and not in the pack. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aWreckHoldsWhatTheBotCarried(GameTestHelper helper) {
        BlockPos home = new BlockPos(1_717_440, 80, 8);
        TestAreas.inEntityTickingArea(helper, home, 5, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, home.getX() + 0.5, home.getY(), home.getZ() + 9.0);
            RunnerRig rig = RunnerRig.of(helper, player, home).build();
            player.getInventory().items.set(10, new ItemStack(Items.COBBLESTONE, 64));
            rig.filters(NOTHING, of(Items.COBBLESTONE));
            rig.watch(Items.COBBLESTONE);
            GameTestSequence steps = helper.startSequence();
            rig.until(steps, () -> rig.on(RunnerTrip.Leg.OUT), () -> "the bot never left");
            steps.thenExecute(() -> {
                TestPlayers.endSpawnProtection(player);
                helper.assertTrue(rig.trip() != null, "the bot is back before the body is lost");
                player.hurt(rig.level.damageSources().generic(), Float.MAX_VALUE);
                UUID id = TestEventListeners.WRECKS.remove(player.getUUID());
                helper.assertTrue(id != null && rig.level.getEntity(id) instanceof BodyHost, "no wreck");
                BodyHost wreck = (BodyHost) rig.level.getEntity(id);
                int rows = held(wreck, Items.COBBLESTONE);
                RunnerTrip left = Runners.trip(Bodies.data(wreck).section(RunnerRig.BACK));
                boolean pack = Bodies.data(wreck).section(RunnerRig.BACK).is(ModItems.RUNNER_PACK.get());
                int kept = player.getInventory().countItem(Items.COBBLESTONE);
                wreck.discard();
                helper.assertTrue(rows == 64 && kept == 0 && pack && left == null, "the wreck holds " + rows + ", the player " + kept + ", the wreck's pack " + pack + " with trip " + left);
            });
            rig.done(steps);
        });
    }

    /** A body climbed out of on the way keeps its stack, in its rows: neither the pack nor the player takes it along. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aBodyClimbedOutOfKeepsWhatTheBotCarried(GameTestHelper helper) {
        BlockPos home = new BlockPos(1_717_680, 80, 8);
        TestAreas.inEntityTickingArea(helper, home, 5, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, home.getX() + 0.5, home.getY(), home.getZ() + 9.0);
            RunnerRig rig = RunnerRig.of(helper, player, home).build();
            player.getInventory().items.set(10, new ItemStack(Items.COBBLESTONE, 64));
            rig.filters(NOTHING, of(Items.COBBLESTONE));
            rig.watch(Items.COBBLESTONE);
            GameTestSequence steps = helper.startSequence();
            rig.until(steps, () -> rig.on(RunnerTrip.Leg.OUT), () -> "the bot never left");
            steps.thenExecute(() -> {
                BodyHost drone = BodyHost.spawn(rig.level, player.position().add(1.5, 0, 0), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), player.getUUID());
                drone.setOldPosAndRot();
                Links.Result climbed = Climbs.climb(player, drone);
                BodyHost left = rig.level.getEntitiesOfClass(BodyHost.class, player.getBoundingBox().inflate(8), host -> !host.isRemoved()
                        && Bodies.data(host).section(RunnerRig.BACK).is(ModItems.RUNNER_PACK.get())).stream().findFirst().orElse(null);
                int rows = left == null ? -1 : held(left, Items.COBBLESTONE);
                RunnerTrip trip = left == null ? null : Runners.trip(Bodies.data(left).section(RunnerRig.BACK));
                int kept = player.getInventory().countItem(Items.COBBLESTONE);
                rig.level.getEntitiesOfClass(BodyHost.class, player.getBoundingBox().inflate(16)).forEach(BodyHost::discard);
                helper.assertTrue(rows == 64 && kept == 0 && trip == null, "climbed: " + climbed + ", the body left holds " + rows
                        + " (-1: no such body), the player " + kept + ", its trip " + trip);
            });
            rig.done(steps);
        });
    }

    /** How many of {@code item} are in the rows of a body nobody is in. */
    private static int held(BodyHost host, net.minecraft.world.item.Item item) {
        int count = 0;
        for (int i = 0; i < host.items().size(); i++) {
            ItemStack stack = ItemStack.parseOptional(host.registryAccess(), host.items().getCompound(i));
            count += stack.is(item) ? stack.getCount() : 0;
        }
        return count;
    }

    /** A home whose chunk is not loaded is not flown to, and looking for it loads nothing. */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "runner_far")
    public static void aHomeThatIsNotLoadedStaysThatWay(GameTestHelper helper) {
        RunnerRig.at(helper, new BlockPos(1_718_008, 80, 8), rig -> {
            // In range (96), and past what a player there loads round it.
            BlockPos far = rig.home.offset(88, 0, 0);
            WaitSpots.waitsOn(helper, rig.level, far, "a Runner's home that is not loaded");
            helper.assertTrue(!rig.level.hasChunk(far.getX() >> 4, far.getZ() >> 4), "the far chunk is loaded already");
            var body = Bodies.data(rig.player);
            ItemStack pack = body.section(RunnerRig.BACK);
            pack.set(ModDataComponents.HELPER_LINKS.get(), HelperLinks.EMPTY.withDestination(far).madeIn(rig.level.dimension()));
            Bodies.store(rig.player, body.withSection(RunnerRig.BACK, pack));
            rig.player.getInventory().items.set(10, new ItemStack(Items.COBBLESTONE, 64));
            rig.filters(of(Items.TORCH), of(Items.COBBLESTONE));
            GameTestSequence steps = helper.startSequence();
            rig.during(steps, 90, () -> rig.trip() == null && !rig.level.hasChunk(far.getX() >> 4, far.getZ() >> 4), () -> "it left, or loaded its home");
            steps.thenExecute(() -> helper.assertTrue(Runners.status(rig.player) == RunnerStatus.HOME_NOT_LOADED, "it says " + Runners.status(rig.player)));
            rig.done(steps);
        });
    }

    /** Out of a Helper Drone's range, or low on energy, the bot stays; an addon that cancels the start keeps it home too. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void rangePowerAndAnAddonKeepItHome(GameTestHelper helper) {
        RunnerRig.at(helper, new BlockPos(1_717_488, 80, 8), rig -> {
            ServerPlayer player = rig.player;
            player.getInventory().items.set(10, new ItemStack(Items.COBBLESTONE, 64));
            rig.filters(NOTHING, of(Items.COBBLESTONE));
            rig.watch(Items.COBBLESTONE);
            Vec3 near = player.position();
            List<Integer> asked = new ArrayList<>();
            Consumer<RunnerTripEvent.Start> refuses = event -> {
                if (event.getEntity() == player) {
                    asked.add(event.getCarried().getCount());
                    event.setCanceled(true);
                }
            };
            GameTestSequence steps = helper.startSequence();
            steps.thenExecute(() -> player.teleportTo(near.x, near.y + Runners.range() + 4, near.z));
            rig.during(steps, 60, () -> rig.trip() == null, () -> "it left for a home out of range");
            steps.thenExecute(() -> {
                helper.assertTrue(Runners.status(player) == RunnerStatus.HOME_FAR, "far off it says " + Runners.status(player));
                player.teleportTo(near.x, near.y, near.z);
                rig.charge(0.001f);
            });
            rig.during(steps, 60, () -> {
                rig.charge(0.001f);
                return rig.trip() == null;
            }, () -> "it left without the energy for it");
            steps.thenExecute(() -> {
                helper.assertTrue(Runners.status(player) == RunnerStatus.NO_POWER, "low on energy it says " + Runners.status(player));
                rig.charge(1f);
                NeoForge.EVENT_BUS.addListener(RunnerTripEvent.Start.class, refuses);
            });
            rig.during(steps, 60, () -> rig.trip() == null, () -> "it left though the start was cancelled");
            steps.thenExecute(() -> {
                NeoForge.EVENT_BUS.unregister(refuses);
                helper.assertTrue(!asked.isEmpty() && asked.stream().allMatch(count -> count == 64) && rig.inventory(Items.COBBLESTONE) == 64, "the start was told " + asked);
            });
            rig.until(steps, () -> rig.on(RunnerTrip.Leg.OUT), () -> "it never left once it could");
            rig.done(steps);
        });
    }

    /** A pack in the hand is linked with a sneak-use on a Fabricator and on nothing else. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aSneakUseOnAFabricatorMakesItTheHome(GameTestHelper helper) {
        RunnerRig.at(helper, new BlockPos(1_717_536, 80, 8), rig -> {
            ServerPlayer player = rig.player;
            ItemStack pack = new ItemStack(ModItems.RUNNER_PACK.get());
            player.getInventory().selected = 0;
            player.getInventory().items.set(0, pack);
            rig.level.setBlock(rig.home.above(3), Blocks.STONE.defaultBlockState(), 3);
            use(player, rig.home);
            helper.assertTrue(Runners.links(pack).destination().isEmpty(), "a use without sneaking linked it");
            player.setShiftKeyDown(true);
            use(player, rig.home.above(3));
            use(player, rig.home.west());
            helper.assertTrue(Runners.links(pack).destination().isEmpty(), "a stone or a barrel became its home");
            InteractionResult linked = use(player, rig.home);
            HelperLinks links = Runners.links(pack);
            helper.assertTrue(linked.consumesAction() && links.destination().filter(rig.home::equals).isPresent() && links.source().isEmpty()
                    && links.fitDimension(rig.level.dimension()) && !links.fitDimension(Level.OVERWORLD), "linked: " + linked + ", " + links);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    private static InteractionResult use(ServerPlayer player, BlockPos on) {
        return player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(on), Direction.UP, on, false)));
    }

    /**
     * Its screen: a plain item is only a picture, a filter item is the real one, in the slot or in the hand and never in both; and a screen left
     * open on a pack that comes off takes nothing more.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void itsScreenTakesAPictureOrTheRealFilter(GameTestHelper helper) {
        RunnerRig.at(helper, new BlockPos(1_717_584, 80, 8), rig -> {
            ServerPlayer player = rig.player;
            RunnerMenu.open(player, RunnerRig.BACK);
            helper.assertTrue(player.containerMenu instanceof RunnerMenu, "its screen did not open");
            RunnerMenu menu = (RunnerMenu) player.containerMenu;
            menu.setCarried(new ItemStack(Items.COBBLESTONE, 5));
            menu.clicked(RunnerFilters.SEND_HOME, 0, ClickType.PICKUP, player);
            helper.assertTrue(menu.getCarried().getCount() == 5 && filter(rig, RunnerFilters.SEND_HOME).is(Items.COBBLESTONE) && filter(rig, RunnerFilters.SEND_HOME).getCount() == 1,
                    "a picture of cobblestone: " + menu.getCarried() + ", " + filter(rig, RunnerFilters.SEND_HOME));
            menu.setCarried(ItemStack.EMPTY);
            for (ClickType type : List.of(ClickType.QUICK_MOVE, ClickType.PICKUP)) {
                menu.clicked(RunnerFilters.SEND_HOME, 0, type, player);
                helper.assertTrue(menu.getCarried().isEmpty() && rig.inventory(Items.COBBLESTONE) == 0 && filter(rig, RunnerFilters.SEND_HOME).isEmpty(), "a picture became an item by " + type);
            }

            menu.setCarried(new ItemStack(AllItems.FILTER.get(), 2));
            menu.clicked(RunnerFilters.BRING, 0, ClickType.PICKUP, player);
            helper.assertTrue(menu.getCarried().getCount() == 1 && filters(rig, menu, player) == 2, "the filter went in: " + menu.getCarried() + ", " + filters(rig, menu, player) + " in all");
            // A plain item does not push a real filter out, and no other click takes it.
            ItemStack spare = menu.getCarried();
            menu.setCarried(new ItemStack(Items.STICK));
            menu.clicked(RunnerFilters.BRING, 0, ClickType.PICKUP, player);
            helper.assertTrue(menu.getCarried().is(Items.STICK) && RunnerFilters.isFilterItem(filter(rig, RunnerFilters.BRING)), "a stick replaced the filter");
            menu.setCarried(ItemStack.EMPTY);
            for (ClickType type : List.of(ClickType.SWAP, ClickType.THROW, ClickType.CLONE, ClickType.PICKUP_ALL)) {
                menu.clicked(RunnerFilters.BRING, 0, type, player);
            }
            helper.assertTrue(filters(rig, menu, player) == 1 && RunnerFilters.isFilterItem(filter(rig, RunnerFilters.BRING)), "another click moved the filter");
            menu.setCarried(spare);
            menu.clicked(RunnerFilters.BRING, 0, ClickType.PICKUP, player);
            helper.assertTrue(filters(rig, menu, player) == 2, "changing places: " + filters(rig, menu, player));
            menu.setCarried(ItemStack.EMPTY);
            menu.clicked(RunnerFilters.BRING, 0, ClickType.QUICK_MOVE, player);
            helper.assertTrue(filter(rig, RunnerFilters.BRING).isEmpty() && rig.inventory(AllItems.FILTER.get()) == 1, "a shift-click: " + rig.inventory(AllItems.FILTER.get()));

            int row = RunnerFilters.SLOTS + TestPlayers.slotOf(player.getInventory(), AllItems.FILTER.get()) - 9;
            menu.clicked(row, 0, ClickType.QUICK_MOVE, player);
            helper.assertTrue(RunnerFilters.isFilterItem(filter(rig, RunnerFilters.BRING)) && rig.inventory(AllItems.FILTER.get()) == 0, "a shift-click on it in the rows");

            // Taken off with its screen open: the filter goes with the pack, and the old screen is dead.
            helper.assertTrue(menu.stillValid(player), "the screen closed by itself");
            Bodies.removeSection(player, RunnerRig.BACK);
            helper.assertTrue(!menu.stillValid(player), "the screen outlives its pack");
            menu.clicked(RunnerFilters.BRING, 0, ClickType.PICKUP, player);
            ItemStack pack = player.getInventory().items.get(TestPlayers.slotOf(player.getInventory(), ModItems.RUNNER_PACK.get()));
            helper.assertTrue(menu.getCarried().isEmpty() && RunnerFilters.isFilterItem(Runners.filters(pack).bring()), "the old screen gave " + menu.getCarried());
            // Another pack in its place: the old screen still shows the first one's filter, and must not hand it out again.
            int free = player.getInventory().getFreeSlot();
            player.getInventory().items.set(free, new ItemStack(ModItems.RUNNER_PACK.get()));
            helper.assertTrue(Bodies.installSection(player, RunnerRig.BACK, free) == BodyRules.Check.OK, "another pack did not go on");
            menu.clicked(RunnerFilters.BRING, 0, ClickType.PICKUP, player);
            helper.assertTrue(menu.getCarried().isEmpty(), "over another pack the old screen gave " + menu.getCarried());
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /** What the server writes for its screen, read as the client reads it: the same menu, for the same socket, every byte read. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void itsScreenIsReadBackAsItWasSent(GameTestHelper helper) {
        RunnerRig.at(helper, new BlockPos(1_717_728, 80, 8), rig -> {
            var provider = RunnerMenu.provider(RunnerRig.BACK, new ItemStack(ModItems.RUNNER_PACK.get()).getHoverName());
            RunnerMenu server = (RunnerMenu) provider.createMenu(41, rig.player.getInventory(), rig.player);
            MenuRoundTripGameTests.roundTrip(helper, rig.level, rig.player, "the Runner", provider, server, false);
            var sent = new RegistryFriendlyByteBuf(Unpooled.buffer(), rig.level.registryAccess());
            provider.writeClientSideData(server, sent);
            String socket = new RunnerMenu(41, rig.player.getInventory(), sent).socket();
            helper.assertTrue(socket.equals(RunnerRig.BACK), "the client's menu is for the socket " + socket);
            TestPlayers.remove(rig.player);
            helper.succeed();
        });
    }

    private static ItemStack filter(RunnerRig rig, int slot) {
        return Runners.filters(Bodies.data(rig.player).section(RunnerRig.BACK)).in(slot);
    }

    private static int filters(RunnerRig rig, RunnerMenu menu, ServerPlayer player) {
        int count = rig.inventory(AllItems.FILTER.get()) + (menu.getCarried().is(AllItems.FILTER.get()) ? menu.getCarried().getCount() : 0);
        for (int slot = 0; slot < RunnerFilters.SLOTS; slot++) {
            count += RunnerFilters.isFilterItem(filter(rig, slot)) ? 1 : 0;
        }
        return count;
    }

    /** A pack that still holds a stack hands it to whoever carries the pack, and spills it, and its filters, when it burns. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPackOffTheBodyGivesUpWhatItHolds(GameTestHelper helper) {
        BlockPos home = new BlockPos(1_717_632, 80, 8);
        TestAreas.inEntityTickingArea(helper, home, 5, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, home.getX() + 0.5, home.getY(), home.getZ() + 3.0);
            ServerLevel level = player.serverLevel();
            player.getInventory().clearContent();
            Bodies.store(player, Bodies.preset(BuiltinBodies.DIVER));
            ItemStack pack = new ItemStack(ModItems.RUNNER_PACK.get());
            RunnerTrip held = new RunnerTrip(RunnerTrip.Leg.HELD, new ItemStack(Items.TORCH, 20), level.dimension(), home, Vec3.atCenterOf(home), 0, 0);
            pack.set(ModDataComponents.RUNNER_TRIP.get(), held);
            pack.set(ModDataComponents.RUNNER_FILTERS.get(), new RunnerFilters(new ItemStack(AllItems.FILTER.get()), of(Items.DIRT)));
            ItemStack burnt = pack.copy();
            player.getInventory().items.set(9, pack);
            for (int tick = 0; tick < 12; tick++) {
                player.doTick();
            }
            helper.assertTrue(player.getInventory().countItem(Items.TORCH) == 20 && Runners.trip(pack) == null && RunnerFilters.isFilterItem(Runners.filters(pack).bring()),
                    "in the inventory: " + player.getInventory().countItem(Items.TORCH) + " torches, trip " + Runners.trip(pack));

            ItemEntity dropped = new ItemEntity(level, home.getX() + 0.5, home.getY(), home.getZ() + 0.5, burnt);
            level.addFreshEntity(dropped);
            dropped.hurt(level.damageSources().lava(), 100f);
            List<ItemEntity> around = level.getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(home).inflate(4));
            int torches = around.stream().filter(item -> !item.isRemoved() && item.getItem().is(Items.TORCH)).mapToInt(item -> item.getItem().getCount()).sum();
            int filters = around.stream().filter(item -> !item.isRemoved() && item.getItem().is(AllItems.FILTER.get())).mapToInt(item -> item.getItem().getCount()).sum();
            int dirt = (int) around.stream().filter(item -> item.getItem().is(Items.DIRT)).count();
            around.forEach(ItemEntity::discard);
            helper.assertTrue(dropped.isRemoved() && torches == 20 && filters == 1 && dirt == 0, "burnt, it left " + torches + " torches, " + filters + " filters, " + dirt + " dirt");
            TestPlayers.remove(player);
            helper.succeed();
        });
    }
}
