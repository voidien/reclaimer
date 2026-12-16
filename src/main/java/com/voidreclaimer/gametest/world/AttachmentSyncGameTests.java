package com.voidreclaimer.gametest.world;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.dust.DustCloud;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.replicator.Replicator;
import io.netty.buffer.Unpooled;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.payload.SyncAttachmentsPayload;

/** What a player's client is sent of its own attachments: its energy, its Replicator and its body. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AttachmentSyncGameTests {
    private AttachmentSyncGameTests() {}

    /** Ticks of each part: at a full charge, drained a little each tick, emptied, and charging again in the sun. */
    private static final int FULL = 40;
    private static final int DRAIN = 40;
    private static final int EMPTY = 10;
    private static final int CHARGE = 70;

    /**
     * The client holds the body's energy as the server does at the end of every tick, while the charge stands full, drains, empties into
     * low power and charges again: each change is set and sent as it comes (the drain shows), and an energy that has not changed is sent
     * again only once a second (2026-12-01, {@code setdata-autosync-defeats-throttles}: it was sent every tick, and a change twice).
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void theClientHoldsTheBodysEnergyEveryTickAndAnUnchangedChargeGoesOnceASecond(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 647_000.5, 230, 3_000.5);
        TestPlayers.Recorder got = TestPlayers.record(player, SyncAttachmentsPayload.TYPE);
        float capacity = player.getData(ModAttachments.ENERGY).capacity();
        Energy.update(player, new EnergyData(capacity, capacity, false), true);
        step(helper, player, got, capacity, 0, new int[3], new EnergyData[] {player.getData(ModAttachments.ENERGY)});
    }

    /**
     * One tick of the test: {@code counts} holds the energy's sends while it stood full, the ticks its value changed then, and its sends
     * in all; {@code last} the server's value the tick before.
     */
    private static void step(GameTestHelper helper, ServerPlayer player, TestPlayers.Recorder got, float capacity, int tick, int[] counts, EnergyData[] last) {
        if (tick >= FULL + DRAIN + EMPTY + CHARGE) {
            TestPlayers.stopRecording(player);
            TestPlayers.remove(player);
            VoidReclaimer.LOGGER.info("SYNC energy: {} sends in {} ticks; {} at a full charge over {} ticks, in which it changed {} times",
                    counts[2], tick, counts[0], FULL, counts[1]);
            // A charge that moved while it should stand full (the spot shaded, the body drawing power) would let a send every tick pass.
            helper.assertTrue(counts[1] == 0, "the charge changed " + counts[1] + " times in " + FULL + " ticks where it should stand full:"
                    + " spot not sunlit, so the once-a-second check proves nothing");
            helper.assertTrue(counts[0] <= FULL / 20 + 1, "an unchanged energy was sent " + counts[0] + " times in " + FULL
                    + " ticks at a full charge: more than once a second");
            helper.succeed();
            return;
        }
        int before = got.count(SyncAttachmentsPayload.class);
        if (tick >= FULL && tick < FULL + DRAIN) {
            Energy.consume(player, capacity * 0.02f);
        } else if (tick == FULL + DRAIN) {
            Energy.consume(player, capacity);
        }
        player.doTick();
        int sent = 0;
        List<SyncAttachmentsPayload> syncs = got.all(SyncAttachmentsPayload.class);
        for (int i = before; i < syncs.size(); i++) {
            if (syncs.get(i).types().contains(ModAttachments.ENERGY.get())) {
                sent++;
            }
        }
        EnergyData server = player.getData(ModAttachments.ENERGY);
        EnergyData client = lastSent(player, got, ModAttachments.ENERGY.get());
        if (!server.equals(client)) {
            TestPlayers.stopRecording(player);
            TestPlayers.remove(player);
            helper.fail("at tick " + tick + " the server holds " + server + " and the client was last sent " + client);
            return;
        }
        if (tick == FULL + DRAIN - 1 && server.energy() > capacity * 0.8f) {
            TestPlayers.stopRecording(player);
            TestPlayers.remove(player);
            helper.fail("after " + DRAIN + " ticks drained of 2% each the body holds " + server.energy() + " of " + capacity + ": a change was dropped");
            return;
        }
        counts[2] += sent;
        if (tick < FULL) {
            counts[0] += sent;
            if (!server.equals(last[0])) {
                counts[1]++;
            }
        }
        last[0] = server;
        helper.runAfterDelay(1, () -> step(helper, player, got, capacity, tick + 1, counts, last));
    }

    /** The energy in the last of {@code got} that carries {@code type}, as the client reads it; null when none does. */
    private static EnergyData lastSent(ServerPlayer player, TestPlayers.Recorder got, AttachmentType<EnergyData> type) {
        List<SyncAttachmentsPayload> syncs = got.all(SyncAttachmentsPayload.class);
        for (int i = syncs.size() - 1; i >= 0; i--) {
            SyncAttachmentsPayload sync = syncs.get(i);
            if (sync.types().equals(List.of(type))) {
                RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(sync.syncPayload()), player.registryAccess());
                return buf.readBoolean() ? EnergyData.STREAM_CODEC.decode(buf) : null;
            }
        }
        return null;
    }

    /** Storing a player's Replicator or body sends it to the client once, not once for the store and again after it. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aStoredReplicatorOrBodyIsSentOnce(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 647_100.5, 230, 3_000.5);
        TestPlayers.Recorder got = TestPlayers.record(player, SyncAttachmentsPayload.TYPE);
        Replicator.store(player, Replicator.data(player));
        long replicator = sends(got, ModAttachments.REPLICATOR.get());
        Bodies.store(player, Bodies.data(player));
        long body = sends(got, ModAttachments.BODY.get());
        TestPlayers.stopRecording(player);
        TestPlayers.remove(player);
        helper.assertTrue(replicator == 1, "a stored Replicator was sent " + replicator + " times");
        helper.assertTrue(body == 1, "a stored body was sent " + body + " times");
        helper.succeed();
    }

    /**
     * A tick in a dust cloud sends the dust it gathered once: the gain is set, which sends it, and was then sent again on a whole unit or
     * once a second (2026-12-01, {@code setdata-sync-throttle}).
     */
    @GameTest(template = "empty")
    public static void aTickInADustCloudSendsTheDustOnce(GameTestHelper helper) {
        DustCloud cloud = DustGameTests.findCloud(DustGameTests.field(helper));
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, cloud.center().x, cloud.center().y, cloud.center().z);
        try {
            DustGameTests.moveAndTick(player, 5);
            TestPlayers.Recorder got = TestPlayers.record(player, SyncAttachmentsPayload.TYPE);
            DustData before = player.getData(ModAttachments.DUST);
            DustGameTests.moveAndTick(player, 1);
            DustData after = player.getData(ModAttachments.DUST);
            long dust = sends(got, ModAttachments.DUST.get());
            TestPlayers.stopRecording(player);
            helper.assertTrue(!after.equals(before), "a tick in a " + cloud.kind() + " cloud gathered nothing, so this test proves nothing");
            helper.assertTrue(dust == 1, "a tick in a dust cloud sent the dust " + dust + " times");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    private static long sends(TestPlayers.Recorder got, AttachmentType<?> type) {
        return got.all(SyncAttachmentsPayload.class).stream().filter(sync -> sync.types().contains(type)).count();
    }
}
