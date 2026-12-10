package com.voidreclaimer.marks;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.network.PinPlacesPayload;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Pins far away (pin-positions-sync, the Control Panel plan's PR 49; the owner's answers {@code cp-pin-far} and {@code cp-pin-storm}):
 * about once a second, as {@link HudPins#resolve} runs, the server tells the player where each pin is in the world now
 * ({@link PinPlacesPayload}), a pin aboard a ship through the ship's pose, so the HUD can still show a pin whose ship the client does not
 * see. Read from loaded chunks only (a pin whose ship or chunk is not loaded keeps its last point); never gated by reach or storms.
 *
 * <p>Sent only when a point moved by {@link #MOVED} or more, or the pins changed, since the last send to that player: an unmoved pin sends
 * nothing. What was sent is kept here per player for the session only (forgotten as the player logs out, so a login sends it all again);
 * the saved pin keeps its point within {@link HudPins#SETTLE} of it ({@link HudMarks.Pin#settled}). Server thread only.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class PinPlaces {
    /** How far, in blocks, a pin's point moves before it is sent again. */
    public static final double MOVED = 0.25;

    private static final Map<UUID, List<PinPlacesPayload.Place>> SENT = new ConcurrentHashMap<>();

    private PinPlaces() {}

    /**
     * Sends {@code places} to the player unless what was last sent to them matches it: the same places in the same order, each point moved
     * by less than {@link #MOVED}. An empty list is sent only to a player who was sent points, to clear them. Whether it sent.
     */
    public static boolean offer(ServerPlayer player, List<PinPlacesPayload.Place> places) {
        List<PinPlacesPayload.Place> last = SENT.get(player.getUUID());
        if (last == null ? places.isEmpty() : same(last, places)) {
            return false;
        }
        if (places.isEmpty()) {
            SENT.remove(player.getUUID());
        } else {
            SENT.put(player.getUUID(), List.copyOf(places));
        }
        PacketDistributor.sendToPlayer(player, new PinPlacesPayload(places));
        return true;
    }

    /** The point last sent to the player for the pin at {@code place}, if any. */
    public static Optional<Vec3> sentAt(ServerPlayer player, GlobalPos place) {
        List<PinPlacesPayload.Place> last = SENT.get(player.getUUID());
        if (last == null) {
            return Optional.empty();
        }
        return last.stream().filter(sent -> sent.place().equals(place)).map(PinPlacesPayload.Place::world).findFirst();
    }

    /** Whether {@code now} would tell the client nothing new after {@code last}: the same places in order, no point moved {@link #MOVED}. */
    public static boolean same(List<PinPlacesPayload.Place> last, List<PinPlacesPayload.Place> now) {
        if (last.size() != now.size()) {
            return false;
        }
        for (int i = 0; i < last.size(); i++) {
            if (!last.get(i).place().equals(now.get(i).place()) || last.get(i).world().distanceToSqr(now.get(i).world()) >= MOVED * MOVED) {
                return false;
            }
        }
        return true;
    }

    @SubscribeEvent
    static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        SENT.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        SENT.clear();
    }
}
