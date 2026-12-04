package com.voidreclaimer.gametest.perf;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.replicator.Replicator;
import com.voidreclaimer.replicator.ReplicatorData;
import java.util.List;
import java.util.Locale;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.payload.SyncAttachmentsPayload;

/**
 * What a player's own attachments cost to send (2026-12-01, {@code setdata-autosync-defeats-throttles}): NeoForge sends a synced
 * attachment each time it is set, so an energy set every tick at a full charge went every tick, and a store followed by a sync sent the
 * whole of it twice. A survival player stands at a full charge, its own tick run each tick, through {@link TickCostBench}'s window:
 * {@code debug tickcost} times the energy's tick ({@code energy/EnergyTicker}) and the sends of each attachment are counted; then a
 * store of its Replicator is timed directly. Logged as {@code BENCH <case>:} lines in {@code build/gametest-main.log}. Runs only when
 * named: {@code tools/gametest.sh main anIdlePlayersSyncsBench}.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AttachmentSyncBench {
    private AttachmentSyncBench() {}

    @GameTest(template = "empty", timeoutTicks = 900, batch = "bench_11_syncs")
    public static void anIdlePlayersSyncsBench(GameTestHelper helper) {
        String name = "an idle player's syncs";
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 648_000.5, 230, 3_000.5);
        float capacity = player.getData(ModAttachments.ENERGY).capacity();
        Energy.update(player, new EnergyData(capacity, capacity, false), true);
        List<CustomPacketPayload> got = TestPlayers.record(player, SyncAttachmentsPayload.TYPE);
        boolean[] done = {false};
        tick(helper, player, done);
        TickCostBench.window(helper, player.serverLevel(), name, () -> {
            done[0] = true;
            int ticks = com.voidreclaimer.debug.ShipCost.Window.SIZE + 2;
            TickCostBench.log(name, String.format(Locale.ROOT, "over %d ticks at a full charge: %d sends of its energy, %d of its dust, %d of its Replicator, %d in all",
                    ticks, sends(got, ModAttachments.ENERGY.get()), sends(got, ModAttachments.DUST.get()), sends(got, ModAttachments.REPLICATOR.get()), got.size()));
            ReplicatorData data = Replicator.data(player);
            int before = got.size();
            double[] store = TickCostBench.time(200, () -> Replicator.store(player, data));
            TickCostBench.log(name, String.format(Locale.ROOT, "a store of its Replicator: %.4f ms mean, %.4f ms worst, %.2f sends a store",
                    store[0], store[1], (got.size() - before) / 205.0));
            TestPlayers.stopRecording(player);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /** Runs the player's own tick each game tick until {@code done}. */
    private static void tick(GameTestHelper helper, ServerPlayer player, boolean[] done) {
        if (done[0]) {
            return;
        }
        player.doTick();
        helper.runAfterDelay(1, () -> tick(helper, player, done));
    }

    private static long sends(List<CustomPacketPayload> got, AttachmentType<?> type) {
        return got.stream().filter(payload -> payload instanceof SyncAttachmentsPayload sync && sync.types().contains(type)).count();
    }
}
