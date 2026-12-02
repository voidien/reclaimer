package com.voidreclaimer.client;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.ship.HelmSeat;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.Sable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
 * ({@code ShipCamera.seatGap}), but not what the body hits, or how far it can reach. Whatever the world skipped is ticked here instead: the
 * local player's own vehicle wherever it is, and every other vehicle with a rider on a ship (i066), so a mob in a seat stays with the hull
 * too. A held body needs nothing here: {@code Holds.placeOnClient} places it by its ship every client tick, ticked or not.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class RiderTicks {
    private static final Seen SEEN = new Seen();

    private RiderTicks() {}

    /** Whether a vehicle seen last tick has not ticked since. */
    static boolean skipped(int vehicle, int tick, int vehicleBefore, int tickBefore) {
        return vehicle == vehicleBefore && tick == tickBefore;
    }

    /**
     * Each vehicle's tick count as last seen, a tick apart: one whose count hasn't moved was skipped by the world. A vehicle seen for the
     * first time has nothing to compare with, and one not seen in a tick is forgotten.
     */
    static final class Seen {
        private Map<Integer, Integer> before = new HashMap<>();
        private Map<Integer, Integer> now = new HashMap<>();

        /** Whether this vehicle was seen last tick at this tick count, and so has not ticked since. */
        boolean skipped(int vehicle, int tick) {
            Integer last = before.get(vehicle);
            return last != null && RiderTicks.skipped(vehicle, tick, vehicle, last);
        }

        /** Remembers a vehicle's count for the next tick, after any tick given here, so one ticked here and skipped again is still caught. */
        void saw(int vehicle, int tick) {
            now.put(vehicle, tick);
        }

        /** Ends a tick: what was seen in it is what the next one compares with. */
        void next() {
            Map<Integer, Integer> old = before;
            before = now;
            now = old;
            now.clear();
        }

        int remembered() {
            return before.size();
        }
    }

    @SubscribeEvent
    static void afterEntities(ClientTickEvent.Post event) {
        long started = FrameCost.start();
        afterEntitiesWork(event);
        FrameCost.end(FrameCost.RIDER_TICKS_TICK, started);
    }

    private static void afterEntitiesWork(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        LocalPlayer player = mc.player;
        if (level == null || player == null || mc.isPaused()) {
            return;
        }
        // Gathered first: a tick can add or remove entities, and the world's list can't change while it is walked.
        List<Entity> vehicles = new ArrayList<>();
        Entity own = player.getRootVehicle();
        if (own != player) {
            vehicles.add(own);
        }
        for (Entity entity : level.entitiesForRendering()) {
            if (entity != own && entity.isVehicle() && !entity.isPassenger() && !entity.isRemoved() && onShip(level, entity)) {
                vehicles.add(entity);
            }
        }
        for (Entity vehicle : vehicles) {
            if (vehicle.isRemoved()) {
                continue;
            }
            if (SEEN.skipped(vehicle.getId(), vehicle.tickCount) && !level.tickRateManager().isEntityFrozen(vehicle)) {
                level.tickNonPassenger(vehicle);
            }
            SEEN.saw(vehicle.getId(), vehicle.tickCount);
        }
        SEEN.next();
    }

    /** Whether a vehicle rides a ship: a Helm's seat on its ship, or anything Sable carries along. */
    private static boolean onShip(ClientLevel level, Entity vehicle) {
        if (vehicle instanceof HelmSeat seat) {
            return Ships.shipAt(level, seat.helmPos()) != null;
        }
        return Sable.HELPER.getTrackingOrVehicleSubLevel(vehicle) != null;
    }
}
