package com.voidreclaimer.gametest.ships;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.Create;
import com.simibubi.create.content.redstone.link.IRedstoneLinkable;
import com.simibubi.create.content.redstone.link.LinkBehaviour;
import com.simibubi.create.content.redstone.link.RedstoneLinkBlock;
import com.simibubi.create.content.redstone.link.RedstoneLinkBlockEntity;
import com.simibubi.create.content.redstone.link.RedstoneLinkNetworkHandler.Frequency;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.utility.BlockHelper;
import com.simibubi.create.infrastructure.config.AllConfigs;
import com.voidreclaimer.gametest.PlotTicks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.api.KeptItemsGameTests;
import com.voidreclaimer.hull.FacePieceBlock;
import com.voidreclaimer.hull.HullLinkBlock;
import com.voidreclaimer.hull.HullLinkBlockEntity;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.station.StationAssembly;
import java.util.Iterator;
import java.util.List;
import net.createmod.catnip.data.Couple;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Hull Redstone Link: on Create's network, out of reach and back, from a vessel, and with an item it can't read. */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class HullLinkGameTests {
    /** Ticks in which a signal goes from a sender's redstone to a receiver's. */
    private static final int PASS = 6;
    /** Ticks in which a receiver has looked again at who is in reach. */
    private static final int LOOK = HullLinkBlockEntity.EVERY + PASS;
    private static final ItemStack IRON = new ItemStack(Items.IRON_INGOT);
    private static final ItemStack GOLD = new ItemStack(Items.GOLD_INGOT);

    private HullLinkGameTests() {}

    private record Do(int after, Runnable what) {}

    private static void run(GameTestHelper helper, Iterator<Do> steps) {
        if (steps.hasNext()) {
            Do step = steps.next();
            helper.runAfterDelay(step.after(), () -> {
                step.what().run();
                run(helper, steps);
            });
        } else {
            helper.succeed();
        }
    }

    private static HullLinkBlockEntity link(ServerLevel level, BlockPos at) {
        return (HullLinkBlockEntity) level.getBlockEntity(at);
    }

    private static HullLinkBlockEntity place(ServerLevel level, BlockPos at, boolean receiver, ItemStack first, ItemStack second) {
        level.setBlock(at, ModBlocks.HULL_LINK.get().defaultBlockState().setValue(HullLinkBlock.RECEIVER, receiver), 3);
        link(level, at).setFrequency(first, second);
        return link(level, at);
    }

    private static void check(GameTestHelper helper, String when, String what, int is, int wanted) {
        helper.assertTrue(is == wanted, when + ": " + what + " reads " + is + ", not " + wanted);
    }

    /** It sends to Create's own link and hears it, at the strength sent, on both items in their order; what isn't on its frequency stays quiet. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aHullLinkIsOnCreatesNetwork(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_911_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos creates = at.east(4);
            BlockPos ears = at.east(8);
            BlockPos other = at.east(12);
            BlockPos under = ears.below();
            level.setBlock(creates.below(), Blocks.STONE.defaultBlockState(), 3);
            level.setBlock(under, Blocks.STONE.defaultBlockState(), 3);
            level.setBlock(creates, AllBlocks.REDSTONE_LINK.getDefaultState().setValue(RedstoneLinkBlock.FACING, Direction.UP).setValue(RedstoneLinkBlock.RECEIVER, true), 3);
            var theirs = (RedstoneLinkBlockEntity) level.getBlockEntity(creates);
            // Create gives its link its slots when it first reads its saved data, or when it is switched over: set down receiving, it has none yet.
            theirs.loadWithComponents(new CompoundTag(), level.registryAccess());
            HullLinkBlockEntity sender = place(level, at, false, IRON, GOLD);
            HullLinkBlockEntity receiver = place(level, ears, true, IRON, GOLD);
            HullLinkBlockEntity swapped = place(level, other, true, GOLD, IRON);
            run(helper, List.of(
                    new Do(PASS, () -> {
                        LinkBehaviour slots = ((SmartBlockEntity) theirs).getBehaviour(LinkBehaviour.TYPE);
                        slots.setFrequency(true, IRON);
                        slots.setFrequency(false, GOLD);
                        level.setBlock(at.west(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
                    }),
                    new Do(PASS, () -> {
                        check(helper, "with redstone beside the sender", "it", sender.strength(), 15);
                        check(helper, "with redstone beside the sender", "Create's link", theirs.getReceivedSignal(), 15);
                        check(helper, "with redstone beside the sender", "the receiver's block", level.getSignal(ears, Direction.NORTH), 15);
                        check(helper, "with redstone beside the sender", "the block it is on", level.getDirectSignalTo(under), 15);
                        check(helper, "with redstone beside the sender", "a link with the items the other way round", swapped.strength(), 0);
                        helper.assertTrue(level.getBlockState(ears).getValue(HullLinkBlock.POWERED), "the receiver's light is off");
                        check(helper, "sending", "the sender's own block", level.getSignal(at, Direction.NORTH), 0);
                        level.removeBlock(at.west(), false);
                    }),
                    new Do(PASS, () -> {
                        check(helper, "with the redstone gone", "the receiver", receiver.strength(), 0);
                        sender.send(7);
                    }),
                    new Do(PASS, () -> {
                        check(helper, "sent 7 by a script", "Create's link", theirs.getReceivedSignal(), 7);
                        check(helper, "sent 7 by a script", "the receiver", level.getSignal(ears, Direction.NORTH), 7);
                        sender.setReceiver(true);
                    }),
                    new Do(PASS, () -> {
                        check(helper, "with the sender switched over", "the receiver", receiver.strength(), 0);
                        helper.assertTrue(sender.isReceiver() && sender.frequency(true).is(Items.IRON_INGOT) && sender.frequency(false).is(Items.GOLD_INGOT),
                                "switched over it lost its items");
                        level.setBlock(creates, level.getBlockState(creates).setValue(RedstoneLinkBlock.RECEIVER, false), 3);
                    }),
                    new Do(PASS, () -> level.setBlock(creates.east(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3)),
                    new Do(PASS, () -> {
                        check(helper, "with Create's link sending", "the one switched over", sender.strength(), 15);
                        check(helper, "with Create's link sending", "the receiver", receiver.strength(), 15);
                        level.setBlock(ears, Blocks.AIR.defaultBlockState(), 3);
                        check(helper, "with the receiver broken", "the block it was on", level.getDirectSignalTo(under), 0);
                        for (BlockPos used : List.of(creates.east(), creates, creates.below(), under, at, other)) {
                            level.removeBlock(used, false);
                        }
                    })).iterator());
        });
    }

    /** A sender that can fly, as one aboard a vessel does. */
    private static final class Flyer implements IRedstoneLinkable {
        private BlockPos at;

        private Flyer(BlockPos at) {
            this.at = at;
        }

        @Override
        public int getTransmittedStrength() {
            return 9;
        }

        @Override
        public void setReceivedStrength(int power) {}

        @Override
        public boolean isListening() {
            return false;
        }

        @Override
        public boolean isAlive() {
            return true;
        }

        @Override
        public Couple<Frequency> getNetworkKey() {
            return Couple.create(Frequency.of(new ItemStack(Items.COPPER_INGOT)), Frequency.of(GOLD));
        }

        @Override
        public BlockPos getLocation() {
            return at;
        }
    }

    /** A sender that flies out of reach is lost, and heard again when it is back, though no signal changed. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aSenderThatFliesOutOfReachIsLost(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_912_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HullLinkBlockEntity receiver = place(level, at, true, new ItemStack(Items.COPPER_INGOT), GOLD);
            Flyer flyer = new Flyer(at.above(3));
            Create.REDSTONE_LINK_NETWORK_HANDLER.addToNetwork(level, flyer);
            run(helper, List.of(
                    new Do(PASS, () -> {
                        check(helper, "in reach", "the receiver", receiver.strength(), 9);
                        flyer.at = at.east(100_000);
                    }),
                    new Do(LOOK, () -> {
                        check(helper, "out of reach", "the receiver", receiver.strength(), 0);
                        flyer.at = at.above(3);
                    }),
                    new Do(LOOK, () -> {
                        int heard = receiver.strength();
                        Create.REDSTONE_LINK_NETWORK_HANDLER.removeFromNetwork(level, flyer);
                        level.removeBlock(at, false);
                        check(helper, "back in reach", "the receiver", heard, 9);
                    })).iterator());
        });
    }

    /** A receiver that looks round hears nothing from a sender out of its reach, and leaves Create's own link beside it, which is in reach, as it was. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aReceiverOutOfReachLeavesTheOthersAlone(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_917_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos creates = at.east(8);
            ItemStack copper = new ItemStack(Items.COPPER_INGOT);
            level.setBlock(creates.below(), Blocks.STONE.defaultBlockState(), 3);
            level.setBlock(creates, AllBlocks.REDSTONE_LINK.getDefaultState().setValue(RedstoneLinkBlock.FACING, Direction.UP).setValue(RedstoneLinkBlock.RECEIVER, true), 3);
            var theirs = (RedstoneLinkBlockEntity) level.getBlockEntity(creates);
            theirs.loadWithComponents(new CompoundTag(), level.registryAccess());
            HullLinkBlockEntity ours = place(level, at, true, copper, GOLD);
            // In reach of Create's link by four blocks, and out of ours by as many.
            Flyer flyer = new Flyer(at.east(AllConfigs.server().logistics.linkRange.get() + 4));
            run(helper, List.of(
                    new Do(PASS, () -> {
                        LinkBehaviour slots = ((SmartBlockEntity) theirs).getBehaviour(LinkBehaviour.TYPE);
                        slots.setFrequency(true, copper);
                        slots.setFrequency(false, GOLD);
                        Create.REDSTONE_LINK_NETWORK_HANDLER.addToNetwork(level, flyer);
                    }),
                    new Do(2 * LOOK, () -> {
                        int near = theirs.getReceivedSignal();
                        int far = ours.strength();
                        Create.REDSTONE_LINK_NETWORK_HANDLER.removeFromNetwork(level, flyer);
                        for (BlockPos used : List.of(at, creates, creates.below())) {
                            level.removeBlock(used, false);
                        }
                        check(helper, "with the sender in reach of Create's link alone", "Create's link", near, 9);
                        check(helper, "with the sender in reach of Create's link alone", "ours", far, 0);
                    })).iterator());
        });
    }

    /** An item of a gone mod in a slot, or on it, is saved again as it was and the link is silent; the slot set again, it is let go of. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aLinkKeepsAnItemItCannotRead(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_913_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos ears = at.east(4);
            HullLinkBlockEntity sender = place(level, at, false, ItemStack.EMPTY, GOLD);
            HullLinkBlockEntity receiver = place(level, ears, true, ItemStack.EMPTY, GOLD);
            for (CompoundTag gone : List.of(KeptItemsGameTests.gone("gone_mod:part"), KeptItemsGameTests.goneComponent("minecraft:diamond"))) {
                CompoundTag saved = sender.saveWithoutMetadata(level.registryAccess());
                saved.put("FrequencyFirst", gone.copy());
                sender.loadWithComponents(saved, level.registryAccess());
                helper.assertTrue(sender.frequencyUnread() && sender.saveWithoutMetadata(level.registryAccess()).getCompound("FrequencyFirst").equals(gone),
                        "it saves " + sender.saveWithoutMetadata(level.registryAccess()).getCompound("FrequencyFirst") + " for " + gone);
            }
            sender.send(15);
            run(helper, List.of(
                    new Do(LOOK, () -> {
                        check(helper, "with an item it can't read in the sender", "a link on what is left of its frequency", receiver.strength(), 0);
                        sender.setFrequency(ItemStack.EMPTY, GOLD);
                        helper.assertTrue(!sender.frequencyUnread() && sender.saveWithoutMetadata(level.registryAccess()).getCompound("FrequencyFirst").isEmpty(),
                                "the slot set again, it keeps the old item");
                    }),
                    new Do(LOOK, () -> {
                        int heard = receiver.strength();
                        level.removeBlock(at, false);
                        level.removeBlock(ears, false);
                        check(helper, "with the slot set again", "the receiver", heard, 15);
                    })).iterator());
        });
    }

    /** Two kept to their own vessel hear each other and nothing else, on no vessel too, with empty slots too; neither their items nor the setting is lost in a save. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aLinkKeptToItsVesselHearsOnlyThoseKeptThereToo(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_918_400, 80, 0);
        TestAreas.inEntityTickingArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ItemStack boots = new ItemStack(Items.LEATHER_BOOTS);
            HullLinkBlockEntity open = place(level, at, false, boots, ItemStack.EMPTY);
            HullLinkBlockEntity kept = place(level, at.east(2), false, boots, ItemStack.EMPTY);
            HullLinkBlockEntity openEars = place(level, at.east(4), true, boots, ItemStack.EMPTY);
            HullLinkBlockEntity keptEars = place(level, at.east(6), true, boots, ItemStack.EMPTY);
            kept.setOwnVessel(true);
            open.send(4);
            kept.send(9);
            run(helper, List.of(
                    new Do(LOOK, () -> {
                        check(helper, "with one sender kept to its vessel", "a link that is not", openEars.strength(), 4);
                        keptEars.setOwnVessel(true);
                    }),
                    new Do(PASS, () -> {
                        check(helper, "both kept", "the receiver", keptEars.strength(), 9);
                        helper.assertTrue(ItemStack.matches(kept.frequency(true), boots) && kept.frequency(false).isEmpty(), "it says its items are " + kept.frequency(true) + " and " + kept.frequency(false));
                        HullLinkBlockEntity again = new HullLinkBlockEntity(at, kept.getBlockState());
                        again.loadWithComponents(kept.saveWithoutMetadata(level.registryAccess()), level.registryAccess());
                        helper.assertTrue(again.ownVessel() && ItemStack.matches(again.frequency(true), boots) && again.frequency(false).isEmpty(), "saved and loaded it is " + again.ownVessel() + " on " + again.frequency(true));
                        CompoundTag printed = BlockHelper.prepareBlockEntityData(level, kept.getBlockState(), kept);
                        helper.assertTrue(printed != null, "a print keeps nothing of it");
                        again = new HullLinkBlockEntity(at, kept.getBlockState());
                        again.loadWithComponents(printed, level.registryAccess());
                        helper.assertTrue(again.ownVessel() && ItemStack.matches(again.frequency(true), boots), "printed it is " + again.ownVessel() + " on " + again.frequency(true));
                        keptEars.setOwnVessel(false);
                    }),
                    new Do(LOOK, () -> {
                        int heard = keptEars.strength();
                        for (int x = 0; x <= 6; x += 2) {
                            level.removeBlock(at.east(x), false);
                        }
                        check(helper, "let go again", "the receiver", heard, 4);
                    })).iterator());
        });
    }

    /** A link built into a vessel keeps its items and its way when it is assembled, and talks to one in the world beside the vessel until it is kept to its own. */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aLinkAboardTalksToOneOffTheVessel(GameTestHelper helper) {
        BlockPos anchor = new BlockPos(1_914_000, 200, 0);
        BlockPos ears = anchor.above(12);
        String name = "Link " + anchor.getX();
        TestAreas.inLoadedArea(helper, anchor, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var server = level.getServer();
            ItemStack emerald = new ItemStack(Items.EMERALD);
            BlockState up = ModBlocks.HULL_LINK.get().defaultBlockState().setValue(FacePieceBlock.FACING, Direction.UP);
            HullLinkBlockEntity receiver = place(level, ears, true, emerald, GOLD);
            var result = StationRigs.anchorStation(server, level, anchor, name, 3, (space, deck) -> {
                space.setBlock(deck.south().above(), up, 3);
                link(space, deck.south().above()).setFrequency(emerald, GOLD);
                space.setBlock(deck.north().above(), up.setValue(HullLinkBlock.RECEIVER, true), 3);
                link(space, deck.north().above()).setFrequency(emerald, GOLD);
                link(space, deck.north().above()).setOwnVessel(true);
            });
            helper.assertTrue(result == StationAssembly.Result.ASSEMBLED, "assembly said " + result);
            BlockPos[] at = new BlockPos[1];
            PlotTicks.whenAboardTicks(helper, () -> {
                var aboard = StationRigs.anchorOf(level, name);
                at[0] = aboard == null ? null : aboard.getBlockPos().south(2).above();
                return at[0] == null ? null : com.voidreclaimer.ship.Ships.shipAt(level, at[0]);
            }, 2, () -> {
                HullLinkBlockEntity sender = link(level, at[0]);
                helper.assertTrue(sender != null && sender.frequency(true).is(Items.EMERALD) && sender.frequency(false).is(Items.GOLD_INGOT), "aboard it lost its items");
                sender.send(11);
                HullLinkBlockEntity mate = link(level, at[0].north(2));
                helper.assertTrue(mate != null && mate.isReceiver() && mate.ownVessel(), "aboard the second link is " + level.getBlockState(at[0].north(2)));
                int[] heard = new int[4];
                run(helper, List.of(new Do(LOOK, () -> {
                    heard[0] = receiver.strength();
                    heard[1] = mate.strength();
                    sender.setOwnVessel(true);
                    receiver.setOwnVessel(true);
                }), new Do(LOOK, () -> {
                    heard[2] = receiver.strength();
                    heard[3] = mate.strength();
                    StationRigs.remove(server, level, anchor, name);
                    level.removeBlock(ears, false);
                    check(helper, "sent from a vessel", "a link beside it", heard[0], 11);
                    check(helper, "sent from a vessel", "a link aboard that is kept to it", heard[1], 0);
                    check(helper, "sent from a vessel to its own", "a link beside it", heard[2], 0);
                    check(helper, "sent from a vessel to its own", "a link aboard that is kept to it", heard[3], 11);
                })).iterator());
            });
        });
    }
}
