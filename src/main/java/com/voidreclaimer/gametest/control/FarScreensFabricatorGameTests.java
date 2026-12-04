package com.voidreclaimer.gametest.control;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.fabricator.FabricatorBlockEntity;
import com.voidreclaimer.fabricator.FabricatorMenu;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.fabricator.FabricatorRules.Result;
import com.voidreclaimer.fabricator.PayFrom;
import com.voidreclaimer.fabricator.StorageCrafting;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.link.FarMenus;
import com.voidreclaimer.link.FarScreenPlaces;
import com.voidreclaimer.link.FarScreens;
import com.voidreclaimer.link.RelayList;
import com.voidreclaimer.link.Relays;
import com.voidreclaimer.link.Signal;
import com.voidreclaimer.network.FabricatorActionPayload;
import com.voidreclaimer.network.FabricatorStorageActionPayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.replicator.Milestones;
import com.voidreclaimer.space.ModDimensions;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Fabricator's screen from afar (far machine screens, after PR 2c): controls only, so a job is queued as a computer queues one, paid
 * from the storage touching the block, never from the body, and a cancel gives back into the storage and the output, never to the body.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FarScreensFabricatorGameTests {
    private static final String BATCH = "far_screens_fabricator";
    private static final UUID NEAR_ROW = new UUID(178_500L, 1L);
    private static final UUID FAR_ROW = new UUID(178_500L, 2L);
    private static final UUID SYNC_NEAR_ROW = new UUID(178_540L, 1L);
    private static final UUID SYNC_FAR_ROW = new UUID(178_540L, 2L);
    private static final UUID MINE_NEAR_ROW = new UUID(178_580L, 1L);
    private static final UUID MINE_FAR_ROW = new UUID(178_580L, 2L);
    private static final UUID PAY_NEAR_ROW = new UUID(178_620L, 1L);
    private static final UUID PAY_FAR_ROW = new UUID(178_620L, 2L);
    /** One iron ingot makes iron bars, behind the Restoration milestone ({@code gametest_pack}). */
    private static final ResourceLocation LOCKED = ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "fabricator/locked");
    /** Two iron ingots and five Metallic dust make two chains, with no milestone ({@code gametest_pack}). */
    private static final ResourceLocation DUSTY = ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "fabricator/dusty");
    private static final ResourceLocation STICK = ResourceLocation.withDefaultNamespace("stick");
    private static final ResourceLocation CHEST = ResourceLocation.withDefaultNamespace("chest");

    private FarScreensFabricatorGameTests() {
    }

    @AfterBatch(batch = BATCH)
    public static void afterFabricator(ServerLevel level) {
        ServerLevel space = level.getServer().getLevel(ModDimensions.DEEP_SPACE);
        if (space != null) {
            space.setData(ModAttachments.RELAYS, Relays.of(space).without(NEAR_ROW).without(FAR_ROW).without(SYNC_NEAR_ROW).without(SYNC_FAR_ROW)
                    .without(MINE_NEAR_ROW).without(MINE_FAR_ROW));
        }
    }

    /**
     * A listed Fabricator opens from afar over the relays with its output slots and no body slots, the client's menu read from the same
     * bytes. Its output takes no click; a stick job is paid from the chest touching it though the body holds planks too and the Fabricator
     * pays from both; the storage gives nothing to the body; a cancel, with the chest full meanwhile, puts the planks in the output and not
     * in the body; and the screen closes when the block goes.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = BATCH)
    public static void aFabricatorFromAfarCraftsFromItsStorageAndNeverTheBody(GameTestHelper helper) {
        BlockPos at = new BlockPos(178_500, 80, 0);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            double r = Signal.relayRange(level.getServer());
            Vec3 body = Vec3.atCenterOf(at).add(0, 0, -1.5 * r);
            BlockPos unloaded = new BlockPos(178_500, 80, 900_000);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, body.x, body.y, body.z);
            player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
            Relays.note(level, new RelayList.Entry(NEAR_ROW, unloaded, body.add(0, 0, 0.4 * r), true, Optional.empty()));
            Relays.note(level, new RelayList.Entry(FAR_ROW, unloaded.east(), body.add(0, 0, 1.1 * r), true, Optional.empty()));
            try {
                level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(at, ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
                var fabricator = (FabricatorBlockEntity) level.getBlockEntity(at);
                // One plank in the chest and four in the body: a stick takes two, which only the body could make up.
                ChestBlockEntity chest = chestWith(level, at.east(), new ItemStack(Items.OAK_PLANKS, 1));
                fabricator.setPay(PayFrom.BOTH);
                fabricator.output().insertItem(0, new ItemStack(Items.STICK, 2), false);
                player.getInventory().clearContent();
                player.getInventory().add(new ItemStack(Items.OAK_PLANKS, 4));
                float energyBefore = player.getData(ModAttachments.ENERGY).energy();

                GlobalPos place = GlobalPos.of(level.dimension(), at);
                FarScreenPlaces.note(player, place);
                Component refusal = FarMenus.open(player, place);
                helper.assertTrue(refusal == null && player.containerMenu instanceof FabricatorMenu, "the Fabricator did not open from afar: " + key(refusal));
                var menu = (FabricatorMenu) player.containerMenu;
                helper.assertTrue(menu.far() != null && menu.slots.size() == FabricatorBlockEntity.OUTPUT_SLOTS,
                        "the Fabricator from afar has " + menu.slots.size() + " slots, not its " + FabricatorBlockEntity.OUTPUT_SLOTS + " output slots alone");
                var written = new RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), level.registryAccess());
                fabricator.writeClientSideData(menu, written);
                var client = new FabricatorMenu(0, player.getInventory(), written);
                helper.assertTrue(client.slots.size() == menu.slots.size() && written.readableBytes() == 0 && client.far() != null,
                        "the client's menu has " + client.slots.size() + " slots against " + menu.slots.size() + ", " + written.readableBytes() + " bytes unread, far "
                                + (client.far() != null));

                // The output shows what waits there and takes no click: not a pick-up, not a shift-click.
                menu.clicked(0, 0, ClickType.PICKUP, player);
                menu.clicked(0, 0, ClickType.QUICK_MOVE, player);
                helper.assertTrue(menu.quickMoveStack(player, 0).isEmpty() && menu.getCarried().isEmpty() && held(player.getInventory(), Items.STICK) == 0
                        && fabricator.output().getStackInSlot(0).getCount() == 2, "a click on the far output moved its sticks: carried " + menu.getCarried()
                        + ", body " + held(player.getInventory(), Items.STICK) + ", output " + fabricator.output().getStackInSlot(0));

                // A job at the block would take the second plank from the body, as the Fabricator pays from both; from afar it is short.
                helper.assertTrue(!FabricatorActionPayload.queue(at, STICK, 1).apply(player) && fabricator.jobs().isEmpty()
                                && held(chest, Items.OAK_PLANKS) == 1 && held(player.getInventory(), Items.OAK_PLANKS) == 4,
                        "a far stick job was made up from the body: " + fabricator.jobs().size() + " jobs, chest " + held(chest, Items.OAK_PLANKS) + " planks, body "
                                + held(player.getInventory(), Items.OAK_PLANKS));
                chest.setItem(0, new ItemStack(Items.OAK_PLANKS, 3));
                helper.assertTrue(FabricatorActionPayload.queue(at, STICK, 1).apply(player) && fabricator.jobs().size() == 1,
                        "a stick job was not queued from afar: " + fabricator.jobs().size() + " jobs");
                helper.assertTrue(held(chest, Items.OAK_PLANKS) == 1 && held(player.getInventory(), Items.OAK_PLANKS) == 4
                        && player.getData(ModAttachments.ENERGY).energy() == energyBefore,
                        "the far job was not paid from the chest alone: chest " + held(chest, Items.OAK_PLANKS) + " planks, body " + held(player.getInventory(), Items.OAK_PLANKS)
                                + ", energy " + energyBefore + " to " + player.getData(ModAttachments.ENERGY).energy());

                helper.assertTrue(FabricatorStorageActionPayload.open(at).apply(player) && menu.viewing(), "the storage tab did not open from afar");
                helper.assertTrue(!FabricatorStorageActionPayload.take(at, new ItemStack(Items.OAK_PLANKS), 1, true).apply(player)
                        && !FabricatorStorageActionPayload.take(at, new ItemStack(Items.OAK_PLANKS), 1, false).apply(player)
                        && held(chest, Items.OAK_PLANKS) == 1 && held(player.getInventory(), Items.OAK_PLANKS) == 4 && menu.getCarried().isEmpty(),
                        "the storage gave planks to the body from afar: chest " + held(chest, Items.OAK_PLANKS) + ", body " + held(player.getInventory(), Items.OAK_PLANKS));

                // The chest fills meanwhile, so the planks can't go back into it: they wait in the output, not in the body.
                for (int slot = 0; slot < chest.getContainerSize(); slot++) {
                    chest.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
                }
                helper.assertTrue(FabricatorActionPayload.cancel(at, 0, STICK).apply(player) && fabricator.jobs().isEmpty(), "the far cancel did not cancel");
                int inOutput = 0;
                for (int slot = 0; slot < FabricatorBlockEntity.OUTPUT_SLOTS; slot++) {
                    ItemStack stack = fabricator.output().getStackInSlot(slot);
                    inOutput += stack.is(Items.OAK_PLANKS) ? stack.getCount() : 0;
                }
                helper.assertTrue(inOutput == 2 && held(player.getInventory(), Items.OAK_PLANKS) == 4,
                        "the far cancel's planks went to the output " + inOutput + " and the body " + held(player.getInventory(), Items.OAK_PLANKS) + ", not 2 and 4");

                // A tree from afar is the computer's too: one log in the chest makes four planks, not the chest's eight, and the body's
                // four logs are not asked; with two in the chest it is queued, the body's logs untouched.
                chest.clearContent();
                chest.setItem(0, new ItemStack(Items.OAK_LOG, 1));
                player.getInventory().add(new ItemStack(Items.OAK_LOG, 4));
                fabricator.savePattern(ResourceLocation.withDefaultNamespace("oak_planks"), 16);
                fabricator.savePattern(CHEST, 16);
                helper.assertTrue(!FabricatorActionPayload.queueTree(at, CHEST, 1).apply(player) && fabricator.jobs().isEmpty()
                                && held(chest, Items.OAK_LOG) == 1 && held(player.getInventory(), Items.OAK_LOG) == 4,
                        "a far tree was made up from the body: " + fabricator.jobs().size() + " jobs, chest " + held(chest, Items.OAK_LOG) + " logs, body "
                                + held(player.getInventory(), Items.OAK_LOG));
                chest.setItem(0, new ItemStack(Items.OAK_LOG, 2));
                helper.assertTrue(FabricatorActionPayload.queueTree(at, CHEST, 1).apply(player) && fabricator.jobs().size() == 1
                                && held(chest, Items.OAK_LOG) == 0 && held(player.getInventory(), Items.OAK_LOG) == 4,
                        "a far tree was not paid from the chest alone: " + fabricator.jobs().size() + " jobs, chest " + held(chest, Items.OAK_LOG) + " logs, body "
                                + held(player.getInventory(), Items.OAK_LOG));
                helper.assertTrue(FabricatorActionPayload.cancel(at, 0, fabricator.jobs().get(0).recipe()).apply(player) && fabricator.jobs().isEmpty(),
                        "the far tree did not cancel");

                helper.assertTrue(menu.stillValid(player), "the Fabricator's far screen closed at once");
                // Nothing is left to spill when the blocks go.
                emptied(chest, fabricator);
                level.removeBlock(at.east(), false);
                level.removeBlock(at, false);
                helper.assertTrue(!menu.stillValid(player), "the Fabricator's far screen stayed open with the block gone");
                player.closeContainer();
                helper.succeed();
            } finally {
                level.setData(ModAttachments.RELAYS, Relays.of(level).without(NEAR_ROW).without(FAR_ROW));
                if (level.getBlockEntity(at.east()) instanceof ChestBlockEntity chest && level.getBlockEntity(at) instanceof FabricatorBlockEntity fabricator) {
                    emptied(chest, fabricator);
                }
                level.removeBlock(at.east(), false);
                level.removeBlock(at, false);
                player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
                TestPlayers.remove(player);
            }
        });
    }

    /**
     * A job queued from afar is paid from the storage alone, so a Fabricator set to pay from the body has nothing to pay it with: the action bar says
     * so (for a recipe and for a tree), where "You haven't what that takes" would send the player looking for items. Set to anything else it still
     * says what it always said, and at the block, where the body does pay, so does the body-only setting ({@code n1117i-far-body-pay-line}).
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = BATCH)
    public static void aFarJobAtAFabricatorThatPaysFromTheBodyIsToldWhy(GameTestHelper helper) {
        BlockPos at = new BlockPos(178_620, 80, 0);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            double r = Signal.relayRange(level.getServer());
            Vec3 body = Vec3.atCenterOf(at).add(0, 0, -1.5 * r);
            BlockPos unloaded = new BlockPos(178_620, 80, 900_000);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, body.x, body.y, body.z);
            player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
            Relays.note(level, new RelayList.Entry(PAY_NEAR_ROW, unloaded, body.add(0, 0, 0.4 * r), true, Optional.empty()));
            Relays.note(level, new RelayList.Entry(PAY_FAR_ROW, unloaded.east(), body.add(0, 0, 1.1 * r), true, Optional.empty()));
            var said = TestPlayers.recordPackets(player, net.minecraft.network.protocol.game.ClientboundSystemChatPacket.class);
            try {
                level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(at, ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
                var fabricator = (FabricatorBlockEntity) level.getBlockEntity(at);
                // Two planks in the chest and four in the body: a stick takes two, so with the chest to pay from it is made.
                ChestBlockEntity chest = chestWith(level, at.east(), new ItemStack(Items.OAK_PLANKS, 2));
                player.getInventory().clearContent();
                player.getInventory().add(new ItemStack(Items.OAK_PLANKS, 4));
                fabricator.savePattern(ResourceLocation.withDefaultNamespace("oak_planks"), 16);
                fabricator.savePattern(CHEST, 16);

                GlobalPos place = GlobalPos.of(level.dimension(), at);
                FarScreenPlaces.note(player, place);
                Component refusal = FarMenus.open(player, place);
                helper.assertTrue(refusal == null && player.containerMenu instanceof FabricatorMenu, "the Fabricator did not open from afar: " + key(refusal));

                fabricator.setPay(PayFrom.BODY);
                said.clear();
                helper.assertTrue(!FabricatorActionPayload.queue(at, STICK, 1).apply(player) && fabricator.jobs().isEmpty(),
                        "a far stick job was queued with the Fabricator set to pay from the body: " + fabricator.jobs().size() + " jobs");
                helper.assertTrue(toldLast(said).equals("message.void_reclaimer.fabricator.far_pay_body"),
                        "a far job refused for a body-only Fabricator was told as " + toldLast(said));
                said.clear();
                helper.assertTrue(!FabricatorActionPayload.queueTree(at, CHEST, 1).apply(player) && fabricator.jobs().isEmpty(),
                        "a far tree was queued with the Fabricator set to pay from the body: " + fabricator.jobs().size() + " jobs");
                helper.assertTrue(toldLast(said).equals("message.void_reclaimer.fabricator.far_pay_body"),
                        "a far tree refused for a body-only Fabricator was told as " + toldLast(said));

                // Set to pay from the storage, with too little in it, the refusal is the plain one: the body is not what is wrong.
                fabricator.setPay(PayFrom.STORAGE);
                chest.setItem(0, new ItemStack(Items.OAK_PLANKS, 1));
                said.clear();
                helper.assertTrue(!FabricatorActionPayload.queue(at, STICK, 1).apply(player), "a stick job was queued with one plank in the chest");
                helper.assertTrue(toldLast(said).equals("message.void_reclaimer.fabricator.missing_items"),
                        "a far job short of planks was told as " + toldLast(said));

                // The storage in reach again: queued, and told so.
                chest.setItem(0, new ItemStack(Items.OAK_PLANKS, 2));
                fabricator.setPay(PayFrom.BOTH);
                said.clear();
                helper.assertTrue(FabricatorActionPayload.queue(at, STICK, 1).apply(player) && fabricator.jobs().size() == 1,
                        "a far stick job with two planks in the chest was not queued");
                helper.assertTrue(toldLast(said).equals("message.void_reclaimer.fabricator.queued"), "a queued far job was told as " + toldLast(said));
                helper.succeed();
            } finally {
                TestPlayers.stopRecording(player);
                level.setData(ModAttachments.RELAYS, Relays.of(level).without(PAY_NEAR_ROW).without(PAY_FAR_ROW));
                player.closeContainer();
                if (level.getBlockEntity(at.east()) instanceof ChestBlockEntity chest && level.getBlockEntity(at) instanceof FabricatorBlockEntity fabricator) {
                    emptied(chest, fabricator);
                }
                level.removeBlock(at.east(), false);
                level.removeBlock(at, false);
                player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
                TestPlayers.remove(player);
            }
        });
    }

    /** The key of the last action-bar line the server sent, or what it was if it was not a translated one. */
    private static String toldLast(java.util.List<net.minecraft.network.protocol.Packet<?>> said) {
        for (int i = said.size() - 1; i >= 0; i--) {
            if (said.get(i) instanceof net.minecraft.network.protocol.game.ClientboundSystemChatPacket chat && chat.overlay()) {
                return key(chat.content());
            }
        }
        return "nothing";
    }

    /**
     * A far screen has no block of its own on the client, so its menu is sent the block's update tag and the dust a job there is paid
     * from: at once as it opens, then not again until a second has passed or a click changed something, and only when either differs. The
     * payload goes over the wire whole and fills the menu's stand-in block. A Fabricator opened by hand is sent none, and a payload for
     * another place changes nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = BATCH)
    public static void aFarFabricatorScreenIsSentItsBlockAndItsDust(GameTestHelper helper) {
        BlockPos at = new BlockPos(178_540, 80, 0);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            double r = Signal.relayRange(level.getServer());
            Vec3 body = Vec3.atCenterOf(at).add(0, 0, -1.5 * r);
            BlockPos unloaded = new BlockPos(178_540, 80, 900_000);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, body.x, body.y, body.z);
            player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
            Relays.note(level, new RelayList.Entry(SYNC_NEAR_ROW, unloaded, body.add(0, 0, 0.4 * r), true, Optional.empty()));
            Relays.note(level, new RelayList.Entry(SYNC_FAR_ROW, unloaded.east(), body.add(0, 0, 1.1 * r), true, Optional.empty()));
            try {
                level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(at, ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
                var fabricator = (FabricatorBlockEntity) level.getBlockEntity(at);
                ChestBlockEntity chest = chestWith(level, at.east(), new ItemStack(Items.OAK_PLANKS, 3));
                level.setBlock(at.west(), Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(at.west(), ModBlocks.DUST_TANK.get().defaultBlockState(), 3);
                var tank = (com.voidreclaimer.dust.DustTankBlockEntity) level.getBlockEntity(at.west());
                tank.dustSource().give(java.util.Map.of(com.voidreclaimer.dust.DustKinds.METALLIC, 30f, com.voidreclaimer.dust.DustKinds.ICE, 12f), false);
                fabricator.setPay(PayFrom.BOTH);

                // By hand at the block: the client has the block itself, so nothing is sent.
                var byHand = new FabricatorMenu(1, player.getInventory(), fabricator);
                helper.assertTrue(byHand.far() == null && byHand.farUpdate() == null, "a Fabricator opened by hand was sent its block as if from afar");

                GlobalPos place = GlobalPos.of(level.dimension(), at);
                FarScreenPlaces.note(player, place);
                // The first look goes out as the menu opens: vanilla's openMenu broadcasts once as it adds the player's listener.
                java.util.List<net.minecraft.network.protocol.common.custom.CustomPacketPayload> opened =
                        TestPlayers.record(player, com.voidreclaimer.network.FabricatorFarBlockPayload.TYPE);
                Component refusal = FarMenus.open(player, place);
                TestPlayers.stopRecording(player);
                helper.assertTrue(refusal == null && player.containerMenu instanceof FabricatorMenu, "the Fabricator did not open from afar: " + key(refusal));
                var menu = (FabricatorMenu) player.containerMenu;
                helper.assertTrue(opened.size() == 1 && opened.get(0) instanceof com.voidreclaimer.network.FabricatorFarBlockPayload look && look.pos().equals(at),
                        "the far screen was not sent its block once as it opened: " + opened);
                var first = (com.voidreclaimer.network.FabricatorFarBlockPayload) opened.get(0);
                helper.assertTrue(!new com.voidreclaimer.network.FabricatorFarBlockPayload(at.above(), first.tag(), first.dust()).apply(player) && menu.farBlock() == null,
                        "a far block payload for another place filled the menu");
                helper.assertTrue(first.apply(player) && menu.farBlock() != null && menu.farBlock().jobs().isEmpty(),
                        "the far screen's first look did not fill its stand-in block with no job: " + (menu.farBlock() == null ? "none" : menu.farBlock().jobs()));
                var shown = menu.farBlock();
                // The next look waits its second, unless a click; and then it is sent only when something differs.
                helper.assertTrue(menu.farUpdate() == null, "the far screen was sent its block again before a second passed, with nothing changed");
                menu.refreshFar();
                helper.assertTrue(menu.farUpdate() == null, "the far screen was sent its block again with nothing changed");

                helper.assertTrue(FabricatorActionPayload.queue(at, STICK, 1).apply(player) && fabricator.jobs().size() == 1,
                        "a stick job was not queued from afar: " + fabricator.jobs().size() + " jobs");
                menu.refreshFar();
                var sent = menu.farUpdate();
                helper.assertTrue(sent != null && sent.pos().equals(at), "the far screen was not sent its block after a job was queued: " + sent);
                helper.assertTrue(menu.farUpdate() == null, "the far screen was sent its block twice in a tick");

                var wire = new RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), level.registryAccess());
                com.voidreclaimer.network.FabricatorFarBlockPayload.STREAM_CODEC.encode(wire, sent);
                var read = com.voidreclaimer.network.FabricatorFarBlockPayload.STREAM_CODEC.decode(wire);
                helper.assertTrue(read.equals(sent) && wire.readableBytes() == 0, "the far block payload did not come back whole: " + read + ", " + wire.readableBytes() + " bytes left");
                helper.assertTrue(read.apply(player) && menu.farBlock() == shown, "the far block payload found no far menu, or made a new stand-in");
                helper.assertTrue(shown.jobs().size() == 1 && shown.jobs().get(0).recipe().equals(STICK) && shown.pay() == PayFrom.BOTH && shown.getBlockPos().equals(at),
                        "the stand-in block shows " + shown.jobs().size() + " jobs, pays from " + shown.pay() + ", stands at " + shown.getBlockPos());
                var dust = menu.farDust();
                helper.assertTrue(Math.abs(dust.get(com.voidreclaimer.dust.DustKinds.METALLIC) - 30f) < 1e-3f && Math.abs(dust.get(com.voidreclaimer.dust.DustKinds.ICE) - 12f) < 1e-3f,
                        "the far screen was told of " + dust + " dust, not the tank's 30 metallic and 12 ice");

                // A switch thrown at the block reaches the far screen at its next look.
                fabricator.setPay(PayFrom.STORAGE);
                menu.refreshFar();
                var after = menu.farUpdate();
                helper.assertTrue(after != null && after.apply(player) && menu.farBlock() == shown && shown.pay() == PayFrom.STORAGE,
                        "the far screen still shows paying from " + shown.pay() + " after the block was set to the storage");
                player.closeContainer();
                // Nothing is left to spill when the blocks go: the job's planks back, then the chest and output emptied.
                fabricator.cancelIntoOutput(0);
                emptied(chest, fabricator);
                helper.succeed();
            } finally {
                level.setData(ModAttachments.RELAYS, Relays.of(level).without(SYNC_NEAR_ROW).without(SYNC_FAR_ROW));
                level.removeBlock(at.east(), false);
                level.removeBlock(at.west(), false);
                level.removeBlock(at, false);
                player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
                TestPlayers.remove(player);
            }
        });
    }

    /**
     * From afar a job uses the opener's milestones, not the placer's, and pays its dust from the blocks alone, never a body (the owner's
     * answer of 2026-11-18, {@code n1117h-far-fab-computer}). A Fabricator nobody placed refuses a milestone recipe from afar until the
     * opener has reached it, then queues it and its tree, while a computer there is still refused it. With the opener as its placer,
     * standing beside it with dust and no tank, a far job that takes dust is refused and the body keeps its dust, where a computer's job is
     * paid from that body; and the far screen is told of no dust.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = BATCH)
    public static void aFarFabricatorUsesTheOpenersMilestonesAndNoBodysDust(GameTestHelper helper) {
        BlockPos at = new BlockPos(178_580, 80, 0);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            double r = Signal.relayRange(level.getServer());
            Vec3 body = Vec3.atCenterOf(at).add(0, 0, -1.5 * r);
            BlockPos unloaded = new BlockPos(178_580, 80, 900_000);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, body.x, body.y, body.z);
            player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
            Relays.note(level, new RelayList.Entry(MINE_NEAR_ROW, unloaded, body.add(0, 0, 0.4 * r), true, Optional.empty()));
            Relays.note(level, new RelayList.Entry(MINE_FAR_ROW, unloaded.east(), body.add(0, 0, 1.1 * r), true, Optional.empty()));
            int range = com.voidreclaimer.Config.FABRICATOR_BODY_DUST_RANGE.get();
            try {
                level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(at, ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
                var fabricator = (FabricatorBlockEntity) level.getBlockEntity(at);
                ChestBlockEntity chest = chestWith(level, at.east(), new ItemStack(Items.IRON_INGOT, 8));
                fabricator.setPay(PayFrom.STORAGE);
                helper.assertTrue(fabricator.owner().isEmpty() && !player.getData(ModAttachments.REPLICATOR).isUnlocked(Milestones.RESTORATION),
                        "the test needs a Fabricator nobody placed and an opener short of Restoration");

                GlobalPos place = GlobalPos.of(level.dimension(), at);
                FarScreenPlaces.note(player, place);
                Component refusal = FarMenus.open(player, place);
                helper.assertTrue(refusal == null && player.containerMenu instanceof FabricatorMenu, "the Fabricator did not open from afar: " + key(refusal));
                var menu = (FabricatorMenu) player.containerMenu;

                // Short of the milestone, the far job is refused as it would be at the block.
                helper.assertTrue(!FabricatorActionPayload.queue(at, LOCKED, 1).apply(player) && fabricator.jobs().isEmpty() && held(chest, Items.IRON_INGOT) == 8,
                        "a far job behind a milestone the opener has not reached was queued: " + fabricator.jobs().size() + " jobs");
                // The opener reaches it: queued from afar and paid from the chest, and its tree too; a computer, with no placer, is not.
                player.setData(ModAttachments.REPLICATOR, player.getData(ModAttachments.REPLICATOR).withUnlocked(Milestones.RESTORATION));
                helper.assertTrue(StorageCrafting.craft(level, fabricator, LOCKED, false) == Result.LOCKED, "a computer used the far opener's milestone");
                helper.assertTrue(FabricatorActionPayload.queue(at, LOCKED, 1).apply(player) && fabricator.jobs().size() == 1 && held(chest, Items.IRON_INGOT) == 7,
                        "a far job did not use the opener's milestone: " + fabricator.jobs().size() + " jobs, chest " + held(chest, Items.IRON_INGOT) + " iron");
                fabricator.savePattern(LOCKED, 16);
                helper.assertTrue(FabricatorActionPayload.queueTree(at, BuiltInRegistries.ITEM.getKey(Items.IRON_BARS), 1).apply(player)
                                && fabricator.jobs().size() == 2 && held(chest, Items.IRON_INGOT) == 6,
                        "a far tree did not use the opener's milestone: " + fabricator.jobs().size() + " jobs, chest " + held(chest, Items.IRON_INGOT) + " iron");
                fabricator.cancelIntoOutput(1);
                fabricator.cancelIntoOutput(0);

                // The opener placed it and stands beside it with 20 Metallic, and no tank touches it.
                fabricator.setOwner(player.getUUID());
                player.setPos(at.getX() + 0.5, at.getY() + 2, at.getZ() + 0.5);
                player.setData(ModAttachments.DUST, DustData.of(20f, 0f, 0f, 0f));
                com.voidreclaimer.Config.FABRICATOR_BODY_DUST_RANGE.set(8);
                helper.assertTrue(!FabricatorActionPayload.queue(at, DUSTY, 1).apply(player) && fabricator.jobs().isEmpty() && metallic(player) == 20f,
                        "a far job took its dust from the body: " + fabricator.jobs().size() + " jobs, body " + metallic(player) + " Metallic, not 20");
                // A computer's job there is paid from that body: the body was in reach, and it is the far rule that left it alone.
                helper.assertTrue(StorageCrafting.craft(level, fabricator, DUSTY, true) == Result.QUEUED && metallic(player) == 15f,
                        "a computer's job was not paid from the placer beside it: body " + metallic(player) + " Metallic, not 15");
                menu.refreshFar();
                var look = menu.farUpdate();
                helper.assertTrue(look != null && look.dust().get(DustKinds.METALLIC) == 0f,
                        "the far screen was told of the body's dust: " + (look == null ? "no look" : look.dust()));
                fabricator.cancelIntoOutput(0);
                player.closeContainer();
                emptied(chest, fabricator);
                helper.succeed();
            } finally {
                com.voidreclaimer.Config.FABRICATOR_BODY_DUST_RANGE.set(range);
                level.setData(ModAttachments.RELAYS, Relays.of(level).without(MINE_NEAR_ROW).without(MINE_FAR_ROW));
                if (level.getBlockEntity(at.east()) instanceof ChestBlockEntity chest && level.getBlockEntity(at) instanceof FabricatorBlockEntity fabricator) {
                    emptied(chest, fabricator);
                }
                level.removeBlock(at.east(), false);
                level.removeBlock(at, false);
                player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
                TestPlayers.remove(player);
            }
        });
    }

    private static float metallic(ServerPlayer player) {
        return player.getData(ModAttachments.DUST).get(DustKinds.METALLIC);
    }

    private static ChestBlockEntity chestWith(ServerLevel level, BlockPos at, ItemStack stack) {
        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(at, Blocks.CHEST.defaultBlockState(), 3);
        ChestBlockEntity chest = (ChestBlockEntity) level.getBlockEntity(at);
        chest.clearContent();
        chest.setItem(0, stack);
        return chest;
    }

    /** Empties the chest and the Fabricator's output, so neither spills items into the shared test level when it is removed. */
    private static void emptied(ChestBlockEntity chest, FabricatorBlockEntity fabricator) {
        chest.clearContent();
        for (int slot = 0; slot < FabricatorBlockEntity.OUTPUT_SLOTS; slot++) {
            fabricator.output().extractItem(slot, 64, false);
        }
    }

    private static int held(Container container, Item item) {
        int count = 0;
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            count += container.getItem(slot).is(item) ? container.getItem(slot).getCount() : 0;
        }
        return count;
    }

    private static String key(Component component) {
        return component == null ? "nothing (it opened)" : component.getContents() instanceof TranslatableContents translatable ? translatable.getKey() : component.getString();
    }
}
