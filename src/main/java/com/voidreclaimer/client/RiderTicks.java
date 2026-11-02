package com.voidreclaimer.client;

import com.voidreclaimer.VoidReclaimer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Keeps a rider with what it rides on a fast ship. A client doesn't tick an entity in a chunk it hasn't got yet, and on a client a vehicle's
 * tick is the only thing that moves its rider, so a ship that outruns its chunks leaves its seat behind and the rider with it: from 150 blocks
 * a second on the old laptop, a pilot stopped for most ticks and fell 26 blocks behind the Helm. The camera hides that for a pilot
 * ({@code ShipCamera.seatGap}), but not what the body hits, or how far it can reach. Whatever the world skipped is ticked here instead.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class RiderTicks {
    private static final int NONE = -1;

    private static int lastVehicle = NONE;
    private static int lastTick;

    private RiderTicks() {}

    /** Whether a vehicle seen last tick has not ticked since. */
    static boolean skipped(int vehicle, int tick, int vehicleBefore, int tickBefore) {
        return vehicle == vehicleBefore && tick == tickBefore;
    }

    @SubscribeEvent
    static void afterEntities(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        LocalPlayer player = mc.player;
        if (level == null || player == null || mc.isPaused()) {
            return;
        }
        Entity vehicle = player.getRootVehicle();
        if (vehicle == player) {
            lastVehicle = NONE;
            return;
        }
        if (skipped(vehicle.getId(), vehicle.tickCount, lastVehicle, lastTick) && !level.tickRateManager().isEntityFrozen(vehicle)) {
            level.tickNonPassenger(vehicle);
        }
        lastVehicle = vehicle.getId();
        lastTick = vehicle.tickCount;
    }
}
