package com.voidreclaimer.gametest.world;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.flight.FlightInput;
import com.voidreclaimer.flight.FlightSettings;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import io.netty.buffer.Unpooled;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.payload.SyncAttachmentsPayload;

/** What others are shown of a player's thrusters ({@link ShownThrust}, {@link ModAttachments#SHOWN_THRUST}). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ShownThrustGameTests {
    private static final FlightInput FORWARD_UP = FlightInput.of(true, false, false, false, true, false);

    private ShownThrustGameTests() {}

    /**
     * A player firing its thrusters is shown its direction keys, without its flags, to a player tracking it and not to itself, sent once
     * while they stay the same, and nothing once it lets go.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void othersAreShownTheKeysAPlayerThrustsWith(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_567_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 4, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            ServerPlayer watcher = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 4.5, pos.getY(), pos.getZ() + 0.5);
            // The watcher tracks the player (as WallPinGameTests does): the player's chunk is taken off its waiting list, since a test player
            // acknowledges no chunk batch, and the server looks again at what it tracks.
            net.minecraft.world.level.ChunkPos chunk = player.chunkPosition();
            if (watcher.connection.chunkSender.isPending(chunk.toLong())) {
                watcher.connection.chunkSender.dropChunk(watcher, chunk);
            }
            helper.runAfterDelay(5, () -> {
                watcher.serverLevel().getChunkSource().move(watcher);
                try {
                    // A tick first, as every player has had in play: the attachment is made then, its default sent once.
                    player.doTick();
                    TestPlayers.Recorder own = TestPlayers.record(player, SyncAttachmentsPayload.TYPE);
                    TestPlayers.Recorder seen = TestPlayers.record(watcher, SyncAttachmentsPayload.TYPE);
                    // A synced attachment every watcher is sent (the body), so the watcher is shown to be tracking the player.
                    player.setData(ModAttachments.BODY, Bodies.data(player));
                    helper.assertTrue(seen.all(SyncAttachmentsPayload.class).stream().anyMatch(sync -> sync.types().contains(ModAttachments.BODY.get())),
                            "the watcher does not track the player: it was sent no body, so the test shows nothing");
                    player.setData(ModAttachments.FLIGHT_INPUT, FORWARD_UP.withBoost(true).withSpeedLimit(true));
                    player.doTick();
                    helper.assertTrue(player.getData(ModAttachments.SHOWN_THRUST).equals(FORWARD_UP),
                            "thrusting forward and up showed " + player.getData(ModAttachments.SHOWN_THRUST));
                    List<FlightInput> toWatcher = sent(watcher, seen);
                    helper.assertTrue(toWatcher.equals(List.of(FORWARD_UP)), "the watcher was sent " + toWatcher);
                    helper.assertTrue(sent(player, own).isEmpty(), "the player was sent its own keys back: " + sent(player, own));
                    player.doTick();
                    player.doTick();
                    helper.assertTrue(sent(watcher, seen).size() == 1, "keys held the same were sent again: " + sent(watcher, seen));
                    player.setData(ModAttachments.FLIGHT_INPUT, FlightInput.NONE.withBoost(true));
                    player.doTick();
                    helper.assertTrue(player.getData(ModAttachments.SHOWN_THRUST).equals(FlightInput.NONE),
                            "after letting go it still showed " + player.getData(ModAttachments.SHOWN_THRUST));
                    helper.assertTrue(sent(watcher, seen).equals(List.of(FORWARD_UP, FlightInput.NONE)), "the watcher was sent " + sent(watcher, seen));
                    TestPlayers.stopRecording(player);
                    TestPlayers.stopRecording(watcher);
                } finally {
                    TestPlayers.remove(player);
                    TestPlayers.remove(watcher);
                }
                helper.succeed();
            });
        });
    }

    /** Every shown thrust {@code to} was sent, in order, from the attachment syncs recorded. */
    private static List<FlightInput> sent(ServerPlayer to, TestPlayers.Recorder got) {
        List<FlightInput> shown = new java.util.ArrayList<>();
        for (SyncAttachmentsPayload sync : got.all(SyncAttachmentsPayload.class)) {
            if (sync.types().equals(List.of(ModAttachments.SHOWN_THRUST.get()))) {
                RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(sync.syncPayload()), to.registryAccess());
                shown.add(buf.readBoolean() ? FlightInput.STREAM_CODEC.decode(buf) : null);
            }
        }
        return shown;
    }

    /** Keys held with no power, or with the thrusters switched off, fire nothing, so nothing is shown. */
    @GameTest(template = "empty")
    public static void keysThatFireNoThrusterShowNothing(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 1_568_000.5, 80, 0.5);
        try {
            EnergyData full = player.getData(ModAttachments.ENERGY);
            player.setData(ModAttachments.ENERGY, new EnergyData(0f, full.capacity(), true));
            player.setData(ModAttachments.FLIGHT_INPUT, FORWARD_UP);
            player.doTick();
            helper.assertTrue(player.getData(ModAttachments.SHOWN_THRUST).equals(FlightInput.NONE),
                    "in low power it showed " + player.getData(ModAttachments.SHOWN_THRUST));
            player.setData(ModAttachments.ENERGY, full);
            FlightSettings settings = player.getData(ModAttachments.FLIGHT_SETTINGS);
            player.setData(ModAttachments.FLIGHT_SETTINGS, new FlightSettings(settings.dampener(), settings.creativeThrusters(),
                    settings.rcsLock(), settings.aimSteering(), true));
            player.doTick();
            helper.assertTrue(player.getData(ModAttachments.SHOWN_THRUST).equals(FlightInput.NONE),
                    "with the thrusters off it showed " + player.getData(ModAttachments.SHOWN_THRUST));
            player.setData(ModAttachments.FLIGHT_SETTINGS, settings);
            player.doTick();
            helper.assertTrue(player.getData(ModAttachments.SHOWN_THRUST).equals(FORWARD_UP),
                    "powered, with the thrusters on, it showed " + player.getData(ModAttachments.SHOWN_THRUST));
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }
}
