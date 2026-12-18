package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.HudLinks;
import com.voidreclaimer.debug.WallPinsReadout;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.shipcam.CameraLink;
import com.voidreclaimer.shipcam.WallPins;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.payload.SyncAttachmentsPayload;
import io.netty.buffer.Unpooled;
import net.minecraft.network.RegistryFriendlyByteBuf;

/**
 * The Feed Card's wall panels ({@code cam-card-wall}, ship cameras PR 10), used by a player as a click does: with a HUD Link Mk II it pins
 * its camera's feed on a block's face, on a wall upright and on a floor with its top the far edge; the same card again changes nothing,
 * another camera changes the panel; sneaking takes it down and keeps the card linked; at the cap a new one is refused; a player without
 * a Mk II pins nothing; the pins are sent to their owner alone and come back through a death and the player's real save. A vessel's pins going with it are {@code WallPinShipGameTests}'.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WallPinGameTests {
    private WallPinGameTests() {}

    /** Pin on a wall and on a floor, the same again, another camera, the readout, then sneaking takes it down and the card keeps its camera. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aFeedCardPinsAPanelOnAWallAndTakesItDown(GameTestHelper helper) {
        BlockPos pos = new BlockPos(932_000, 120, 0);
        TestAreas.inLoadedArea(helper, pos, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos floor = pos.east(3);
            wall(level, pos);
            wall(level, floor);
            ServerPlayer player = withMk2(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() - 2.5);
            player.setItemInHand(InteractionHand.MAIN_HAND, card(7));
            try {
                GlobalPos place = GlobalPos.of(level.dimension(), pos);
                useOn(player, pos, Direction.NORTH);
                WallPins.Pin pin = pins(player).at(place, Direction.NORTH);
                helper.assertTrue(pin != null && pin.camera() == 7 && pin.up() == Direction.UP && pin.vessel().isEmpty(),
                        "used on a wall's north face, the pins are " + pins(player).pins());
                useOn(player, pos, Direction.NORTH);
                helper.assertTrue(pins(player).pins().size() == 1, "the same card on the same face again made " + pins(player).pins());

                player.setItemInHand(InteractionHand.MAIN_HAND, card(9));
                useOn(player, pos, Direction.NORTH);
                pin = pins(player).at(place, Direction.NORTH);
                helper.assertTrue(pins(player).pins().size() == 1 && pin != null && pin.camera() == 9,
                        "a card of another camera on the pinned face made " + pins(player).pins());

                // Looking down and south at the floor block's top: a map on a table, its top edge the far one.
                player.setYRot(0);
                player.setXRot(70);
                useOn(player, floor, Direction.UP);
                WallPins.Pin flat = pins(player).at(GlobalPos.of(level.dimension(), floor), Direction.UP);
                helper.assertTrue(flat != null && flat.up() == Direction.SOUTH, "a pin on a floor looking south: " + pins(player).pins());

                List<String> lines = WallPinsReadout.lines(player);
                helper.assertTrue(lines.size() == 3 && lines.get(1).contains("camera 9 on the north face") && lines.get(1).contains("the world's frame")
                        && lines.get(1).endsWith("stays") && lines.get(2).contains("top south"), "debug wallpins says " + lines);

                player.setShiftKeyDown(true);
                useOn(player, pos, Direction.NORTH);
                helper.assertTrue(pins(player).at(place, Direction.NORTH) == null && pins(player).pins().size() == 1,
                        "sneaking on the pinned face left " + pins(player).pins());
                CameraLink link = player.getMainHandItem().get(ModDataComponents.CAMERA_LINK.get());
                helper.assertTrue(link != null && link.camera() == 9, "taking a panel down cleared the card: " + link);
            } finally {
                TestPlayers.remove(player);
                clear(level, pos);
                clear(level, floor);
            }
            helper.succeed();
        });
    }

    /** A player with no Link, then with a Mk I, pins nothing, and is told it needs a Mk II. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPlayerWithoutAMk2PinsNothing(GameTestHelper helper) {
        BlockPos pos = new BlockPos(933_000, 120, 0);
        TestAreas.inLoadedArea(helper, pos, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            wall(level, pos);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() - 2.5);
            try {
                Bodies.store(player, Bodies.starter());
                player.setItemInHand(InteractionHand.MAIN_HAND, card(7));
                List<Packet<?>> said = TestPlayers.recordPackets(player, ClientboundSystemChatPacket.class);
                useOn(player, pos, Direction.NORTH);
                helper.assertTrue(pins(player).pins().isEmpty(), "with no Link the card pinned " + pins(player).pins());
                helper.assertTrue(HudLinks.fit(player, new ItemStack(ModItems.HUD_LINK.get())) == HudLinks.Fit.OK, "the Mk I fit was refused");
                useOn(player, pos, Direction.NORTH);
                helper.assertTrue(pins(player).pins().isEmpty(), "with a Mk I the card pinned " + pins(player).pins());
                helper.assertTrue(keys(said).equals(List.of("message.void_reclaimer.feed_card.pin_needs_mk2", "message.void_reclaimer.feed_card.pin_needs_mk2")),
                        "the player was told " + keys(said));
            } finally {
                TestPlayers.stopRecording(player);
                TestPlayers.remove(player);
                clear(level, pos);
            }
            helper.succeed();
        });
    }

    /** At the cap a new pin is refused and says so; changing a pinned face's camera still works; one taken down makes room. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPinPastTheCapIsRefused(GameTestHelper helper) {
        BlockPos pos = new BlockPos(934_000, 120, 0);
        TestAreas.inLoadedArea(helper, pos, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            int most = Config.CAMERA_WALL_PINS.get();
            List<BlockPos> blocks = new ArrayList<>();
            for (int i = 0; i <= most / 6; i++) {
                blocks.add(pos.east(2 * i));
                wall(level, pos.east(2 * i));
            }
            ServerPlayer player = withMk2(helper, pos.getX() + 0.5, pos.getY() + 3, pos.getZ() - 2.5);
            player.setItemInHand(InteractionHand.MAIN_HAND, card(7));
            Direction[] faces = Direction.values();
            try {
                for (int i = 0; i < most; i++) {
                    useOn(player, blocks.get(i / 6), faces[i % 6]);
                }
                helper.assertTrue(pins(player).pins().size() == most, most + " uses pinned " + pins(player).pins().size());
                List<Packet<?>> said = TestPlayers.recordPackets(player, ClientboundSystemChatPacket.class);
                useOn(player, blocks.get(most / 6), faces[most % 6]);
                helper.assertTrue(pins(player).pins().size() == most, "a pin past the cap was kept: " + pins(player).pins().size());
                helper.assertTrue(keys(said).equals(List.of("message.void_reclaimer.feed_card.pins_full")), "past the cap the player was told " + keys(said));
                player.setItemInHand(InteractionHand.MAIN_HAND, card(9));
                useOn(player, blocks.get(0), faces[0]);
                helper.assertTrue(pins(player).pins().get(0).camera() == 9, "at the cap a pinned face's camera did not change");
                player.setShiftKeyDown(true);
                useOn(player, blocks.get(0), faces[0]);
                player.setShiftKeyDown(false);
                useOn(player, blocks.get(most / 6), faces[most % 6]);
                helper.assertTrue(pins(player).pins().size() == most, "one taken down made no room: " + pins(player).pins().size());
            } finally {
                TestPlayers.stopRecording(player);
                TestPlayers.remove(player);
                blocks.forEach(at -> clear(level, at));
            }
            helper.succeed();
        });
    }

    /**
     * The pins are sent to their owner alone (a player beside them is sent nothing of them: the panels are private), never with the one that
     * can't be read, and come back the same, that one too, after a death and through the player's real save (a logout and a login).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void wallPinsAreTheirOwnersAloneAndComeBackThroughADeathAndTheSave(GameTestHelper helper) {
        BlockPos pos = new BlockPos(935_000, 120, 0);
        TestAreas.inLoadedArea(helper, pos, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            wall(level, pos);
            ServerPlayer player = withMk2(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() - 2.5);
            ServerPlayer beside = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 1.5, pos.getY(), pos.getZ() - 2.5);
            // The player beside tracks the owner, as an entity's attachments go to those tracking it (as the predicate lets): the owner's
            // chunk is taken off its waiting list (a test player acknowledges no chunk batch, and an entity in a chunk still waiting is not
            // tracked), and the server looks again at what it tracks, as it does when a player moves (a test player does not tick).
            net.minecraft.world.level.ChunkPos chunk = player.chunkPosition();
            if (beside.connection.chunkSender.isPending(chunk.toLong())) {
                beside.connection.chunkSender.dropChunk(beside, chunk);
            }
            helper.runAfterDelay(5, () -> {
                beside.serverLevel().getChunkSource().move(beside);
                ServerPlayer back = null;
                try {
                    player.setItemInHand(InteractionHand.MAIN_HAND, card(7));
                    useOn(player, pos, Direction.NORTH);
                    useOn(player, pos, Direction.WEST);
                    net.minecraft.nbt.CompoundTag odd = new net.minecraft.nbt.CompoundTag();
                    odd.putString("face", "sideways");
                    WallPins before = new WallPins(pins(player).pins(), List.of(odd));
                    TestPlayers.Recorder owner = TestPlayers.record(player, SyncAttachmentsPayload.TYPE);
                    TestPlayers.Recorder other = TestPlayers.record(beside, SyncAttachmentsPayload.TYPE);
                    player.setData(ModAttachments.WALL_PINS, before);
                    // A synced attachment every watcher is sent (the body), so the player beside is shown to be tracking the owner.
                    player.setData(ModAttachments.BODY, Bodies.data(player));
                    WallPins sent = lastSent(player, owner);
                    WallPins seenBeside = lastSent(beside, other);
                    helper.assertTrue(other.all(SyncAttachmentsPayload.class).stream().anyMatch(sync -> sync.types().contains(ModAttachments.BODY.get())),
                            "the player beside does not track the owner: it was sent no body, so the test shows nothing");
                    TestPlayers.stopRecording(player);
                    TestPlayers.stopRecording(beside);
                    helper.assertTrue(sent != null && sent.pins().equals(before.pins()) && sent.unread().isEmpty(), "the owner was sent " + sent);
                    helper.assertTrue(seenBeside == null, "the player beside was sent " + seenBeside);
                    ServerPlayer reborn = player.server.getPlayerList().respawn(player, false, net.minecraft.world.entity.Entity.RemovalReason.KILLED);
                    helper.assertTrue(pins(reborn).equals(before), "a death left " + pins(reborn) + " of " + before);
                    back = TestPlayers.rejoin(helper, reborn);
                    WallPins after = pins(back);
                    helper.assertTrue(after.pins().size() == 2 && after.equals(before), "after a rejoin the pins are " + after + ", not " + before);
                } finally {
                    TestPlayers.remove(back != null ? back : player);
                    TestPlayers.remove(beside);
                    clear(level, pos);
                }
                helper.succeed();
            });
        });
    }

    /** The wall pins {@code player} was told of last, from the attachment syncs recorded, or null when none was sent. */
    private static WallPins lastSent(ServerPlayer player, TestPlayers.Recorder got) {
        List<SyncAttachmentsPayload> syncs = got.all(SyncAttachmentsPayload.class);
        for (int i = syncs.size() - 1; i >= 0; i--) {
            SyncAttachmentsPayload sync = syncs.get(i);
            if (sync.types().equals(List.of(ModAttachments.WALL_PINS.get()))) {
                RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(sync.syncPayload()), player.registryAccess());
                return buf.readBoolean() ? WallPins.STREAM_CODEC.decode(buf) : null;
            }
        }
        return null;
    }

    /** A test player at {@code x y z} with the starter body and a HUD Link Mk II in its core. */
    static ServerPlayer withMk2(GameTestHelper helper, double x, double y, double z) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, x, y, z);
        Bodies.store(player, Bodies.starter());
        helper.assertTrue(HudLinks.fit(player, new ItemStack(ModItems.HUD_LINK_MK2.get())) == HudLinks.Fit.OK, "the Mk II fit was refused");
        helper.assertTrue(HudLinks.drawsAr(player), "the Mk II draws no AR");
        return player;
    }

    /** A Feed Card linked to camera {@code camera}. */
    static ItemStack card(int camera) {
        ItemStack card = new ItemStack(ModItems.FEED_CARD.get());
        card.set(ModDataComponents.CAMERA_LINK.get(), new CameraLink(camera, Optional.empty()));
        return card;
    }

    /** Uses what the player holds on {@code face} of the block at {@code pos}, through the server's own path for a click on a block. */
    static void useOn(ServerPlayer player, BlockPos pos, Direction face) {
        Vec3 hit = Vec3.atCenterOf(pos).add(face.getStepX() * 0.5, face.getStepY() * 0.5, face.getStepZ() * 0.5);
        player.gameMode.useItemOn(player, player.serverLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(hit, face, pos, false));
    }

    static WallPins pins(ServerPlayer player) {
        return player.getData(ModAttachments.WALL_PINS);
    }

    /** The lang keys of the Feed Card's messages recorded, leaving out any other. */
    static List<String> keys(List<Packet<?>> said) {
        List<String> keys = new ArrayList<>();
        for (Packet<?> packet : said) {
            var content = ((ClientboundSystemChatPacket) packet).content();
            if (content.getContents() instanceof TranslatableContents t && t.getKey().startsWith("message.void_reclaimer.feed_card.")) {
                keys.add(t.getKey());
            }
        }
        return keys;
    }

    private static void wall(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, Blocks.STONE.defaultBlockState(), 3);
    }

    private static void clear(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
    }
}
