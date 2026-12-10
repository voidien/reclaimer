package com.voidreclaimer.gametest.world;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.SyncCount;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.payload.SyncAttachmentsPayload;

/**
 * {@code /void_reclaimer debug syncs}: a window counts every sync of an attachment the server sends, with the very bytes the player was
 * sent, and once it has closed nothing is counted. Its own batch, so no other test's player is sent an energy inside the window.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SyncCountGameTests {
    /**
     * Removes the players earlier tests left on the server, naming the test that joined each in the log. This test's batch is its own, so
     * any other player is a leftover, and one whose energy changes in the window adds a sync this test never sent (the full CI of
     * 2026-12-05 on 5c92250e5, seed 182000362: 7 players in the window, 8 energy syncs for 7 sent; known issue
     * {@code test-players-left-behind}).
     */
    private static void clearLeftovers(GameTestHelper helper) {
        for (ServerPlayer other : List.copyOf(helper.getLevel().getServer().getPlayerList().getPlayers())) {
            VoidReclaimer.LOGGER.warn("SyncCountGameTests: a test player was left behind by {} ({}); removed", TestPlayers.madeBy(other),
                    other.getGameProfile().getName());
            TestPlayers.remove(other);
        }
    }

    /** Energies set inside the window. */
    private static final int SETS = 7;
    /** Ticks watched after the report, in which the same sets may count nothing. */
    private static final int AFTER = 3;
    private static final String ENERGY = VoidReclaimer.id("energy").toString();

    private SyncCountGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 200, batch = "debug_syncs")
    public static void aWindowCountsEachSyncWithItsBytesAndNothingAfter(GameTestHelper helper) {
        clearLeftovers(helper);
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 649_000.5, 230, 3_000.5);
        List<CustomPacketPayload> got = TestPlayers.record(player, SyncAttachmentsPayload.TYPE);
        List<SyncCount.Result> reports = new ArrayList<>();
        String refused = SyncCount.begin(player.getServer(), 1, reports::add);
        if (refused != null) {
            TestPlayers.remove(player);
            helper.fail("the window didn't open: " + refused);
            return;
        }
        if (SyncCount.begin(player.getServer(), 1, result -> {}) == null) {
            TestPlayers.remove(player);
            helper.fail("a second window opened beside the first");
            return;
        }
        helper.runAfterDelay(1, () -> inWindow(helper, player, got, reports));
    }

    /** Inside the window: sets the energy {@link #SETS} times, each a change, and keeps what the player was sent. */
    private static void inWindow(GameTestHelper helper, ServerPlayer player, List<CustomPacketPayload> got, List<SyncCount.Result> reports) {
        if (!SyncCount.counting()) {
            TestPlayers.remove(player);
            helper.fail("the window wasn't open the tick after it was asked for");
            return;
        }
        got.clear();
        float capacity = player.getData(ModAttachments.ENERGY).capacity();
        for (int set = 0; set < SETS; set++) {
            player.setData(ModAttachments.ENERGY, new EnergyData(capacity * (set + 1) / (SETS + 2), capacity, false));
        }
        long sends = 0;
        long bytes = 0;
        for (CustomPacketPayload payload : got) {
            if (payload instanceof SyncAttachmentsPayload sync && sync.types().contains(ModAttachments.ENERGY.get())) {
                sends++;
                bytes += sync.syncPayload().length;
            }
        }
        long sent = sends;
        long carried = bytes;
        // A first sync of the player itself, as when a player starts to track it (n1201g-syncs-initial): kept here, not sent.
        List<net.minecraft.network.protocol.Packet<? super net.minecraft.network.protocol.game.ClientGamePacketListener>> firsts = new ArrayList<>();
        net.neoforged.neoforge.attachment.AttachmentSync.syncInitialEntityAttachments(player, player, firsts::add);
        long first = 0;
        for (var packet : firsts) {
            if (packet instanceof net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket custom
                    && custom.payload() instanceof SyncAttachmentsPayload sync) {
                first += sync.syncPayload().length;
            }
        }
        long firstBytes = first;
        untilReported(helper, player, reports, sent, carried, firstBytes, 0);
    }

    private static void untilReported(GameTestHelper helper, ServerPlayer player, List<SyncCount.Result> reports, long sends, long bytes, long first,
                                      int waited) {
        if (reports.isEmpty()) {
            if (waited > 40) {
                TestPlayers.remove(player);
                helper.fail("no report after " + waited + " ticks");
                return;
            }
            helper.runAfterDelay(1, () -> untilReported(helper, player, reports, sends, bytes, first, waited + 1));
            return;
        }
        SyncCount.Result result = reports.get(0);
        String all = String.join("\n", result.lines());
        SyncCount.Row energy = result.row(ENERGY);
        if (sends != SETS) {
            TestPlayers.remove(player);
            helper.fail("the player was sent its energy " + sends + " times for " + SETS + " sets");
            return;
        }
        if (energy == null || energy.syncs() != sends || energy.sends() != sends || energy.bytes() != bytes) {
            TestPlayers.remove(player);
            helper.fail("the player was sent " + sends + " energies of " + bytes + " bytes, the window counted " + energy + ":\n" + all);
            return;
        }
        // Every energy send is put down to the player that holds it (n1201g-syncs-holder): one holder, named by its id.
        SyncCount.Holders holders = result.holders(ENERGY);
        if (holders == null || holders.count() != 1 || holders.top().size() != 1 || holders.top().get(0).sends() != sends
                || holders.top().get(0).bytes() != bytes || !holders.top().get(0).name().endsWith(" " + player.getId() + ")")) {
            TestPlayers.remove(player);
            helper.fail("the player's " + sends + " energy sends weren't put down to it (entity " + player.getId() + "): " + holders + "\n" + all);
            return;
        }
        if (result.rows().get(0).name().equals(ENERGY) && all.indexOf("Who sent " + ENERGY) < 0) {
            TestPlayers.remove(player);
            helper.fail("the busiest attachment's holders weren't named:\n" + all);
            return;
        }
        // Other first syncs may fall in the window too (chunks still coming into the new player's view), so at least the player's own.
        if (first <= 0 || result.firstSends() < 1 || result.firstBytes() < first || all.indexOf("First syncs (") < 0) {
            TestPlayers.remove(player);
            helper.fail("the player's own first sync of " + first + " bytes was not counted (" + result.firstSends() + " first syncs, "
                    + result.firstBytes() + " bytes):\n" + all);
            return;
        }
        if (result.ticks() != 20 || result.nanos() <= 0 || !result.lines().get(0).startsWith("Attachment syncs over 20 ticks, ")) {
            TestPlayers.remove(player);
            helper.fail("the report isn't over the 20 ticks asked for, with their real time (" + result.nanos() + " ns):\n" + all);
            return;
        }
        long counted = SyncCount.counted();
        helper.runAfterDelay(1, () -> afterReport(helper, player, reports, counted, 1));
    }

    /** With no window open, setting the energy counts nothing and no second report comes. */
    private static void afterReport(GameTestHelper helper, ServerPlayer player, List<SyncCount.Result> reports, long counted, int tick) {
        float capacity = player.getData(ModAttachments.ENERGY).capacity();
        player.setData(ModAttachments.ENERGY, new EnergyData(capacity * tick / (AFTER + 2), capacity, false));
        if (SyncCount.counted() != counted || SyncCount.running() || reports.size() != 1) {
            TestPlayers.remove(player);
            helper.fail("counting went on after the report: " + (SyncCount.counted() - counted) + " more counted, " + reports.size() + " reports");
            return;
        }
        if (tick < AFTER) {
            helper.runAfterDelay(1, () -> afterReport(helper, player, reports, counted, tick + 1));
            return;
        }
        TestPlayers.remove(player);
        helper.succeed();
    }
}
