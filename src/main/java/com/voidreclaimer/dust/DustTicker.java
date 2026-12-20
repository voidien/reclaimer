package com.voidreclaimer.dust;

import com.voidreclaimer.discovery.WreckSurfacings;
import com.voidreclaimer.discovery.bloom.CloudBlooms;
import com.voidreclaimer.discovery.comet.CometTails;
import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.DustGainEvent;
import com.voidreclaimer.registry.ModAttachments;
import net.neoforged.neoforge.common.NeoForge;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Server-side dust collection. Inside a cloud the AI scoops dust of the cloud's kind: a slow trickle while still,
 * much more while flying through it. Both scale with local density. A comet's tail gives Comet Dust the same way. Dust never gives energy.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class DustTicker {
    private DustTicker() {}

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator()) {
            return;
        }
        DustField field = DustField.of(player.level());
        if (field != null) {
            DustField.Sample sample = field.sample(player.getBoundingBox().getCenter());
            if (sample.inCloud()) {
                // A cloud bloom under way thickens the cloud and a wreck surfacing thins it (exploration plan item 9), as the client's drag sees it too.
                Vec3 centre = player.getBoundingBox().getCenter();
                gain(player, sample.cloud().kind(), CloudBlooms.boost(player.level(), centre, WreckSurfacings.thin(player.level(), centre, sample.density())));
            }
        }
        // A comet's tail, a moving cloud of Comet Dust (exploration plan item 7), gathered as a cloud is, on top of any cloud here.
        double tail = CometTails.density(player.level(), player.getBoundingBox().getCenter());
        if (tail > 0.0) {
            gain(player, DustKinds.COMET, tail);
        }
    }

    /** {@code player} gathers one tick of {@code kind} at {@code density}, 0 to 1, as inside a cloud: a trickle while still, more while flying. */
    static void gain(ServerPlayer player, ResourceLocation kind, double density) {
        double speed = player.getData(ModAttachments.FLIGHT_TRACKER).lastSpeed();
        float gain = gainPerTick(density, speed, Config.DUST_TRICKLE.get(), Config.DUST_SCOOP.get())
                * com.voidreclaimer.body.Bodies.stats(player).dustIntake();
        DustData old = player.getData(ModAttachments.DUST);
        DustGainEvent gainEvent = NeoForge.EVENT_BUS.post(new DustGainEvent(player, kind, density, gain));
        if (gainEvent.isCanceled()) {
            return;
        }
        Collectors.collect(player, kind, gainEvent.getAmount());
        DustData updated = old.add(kind, gainEvent.getAmount(), DustData.capacity(player));
        // What the cloud gave counts as gathered whether or not the reserve had room for it (n1123p-full-reserve-counts): the starter
        // gift and refunds fill a reserve without being gathered, so a reserve full at 200 could stand at 185 gathered, where the
        // 200 of Expansion never came however long the body flew.
        DustLedger.record(player, kind, gainEvent.getAmount());
        if (updated.equals(old)) {
            return;
        }
        // Setting it sends it to the client, each change as it comes: a sync after it sent it a second time (2026-12-01).
        player.setData(ModAttachments.DUST, updated);
    }

    /**
     * Dust gained in one tick.
     *
     * @param density       local cloud density 0..1
     * @param speed         blocks moved this tick
     * @param tricklePerSec dust per second at full density while still
     * @param scoopPerBlock dust per block travelled at full density
     */
    public static float gainPerTick(double density, double speed, double tricklePerSec, double scoopPerBlock) {
        return (float) (density * (tricklePerSec / 20.0 + scoopPerBlock * speed));
    }
}
