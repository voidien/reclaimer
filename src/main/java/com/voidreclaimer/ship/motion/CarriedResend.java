package com.voidreclaimer.ship.motion;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.mixin.ServerGamePacketListenerImplAccessor;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.joml.Quaterniond;

/**
 * Keeps the place the server waits for a carried guest's client to confirm on the hull that carried them (rejoin-resend-place).
 *
 * <p>A catch-up's carry teleports an armed guest ({@code Jumps.carry}), and vanilla then waits for their client to confirm it: it ignores the
 * client's moves meanwhile and, every 20 ticks until the answer, sends the teleport again as an absolute one, to the place it waits for
 * ({@code ServerGamePacketListenerImpl.updateAwaitingTeleport}). That place was set at the carry, and the hull coasts on, so a resend 20 or more
 * ticks later put the guest about 15 blocks behind their place on it (rejoin-drift-cause, run 4). So, while the server waits, the place is
 * moved with the hull each tick, kept at the guest's place in its own coordinates: a resend lands on the hull, and the confirmation, which
 * puts the server's copy of the guest at that place, puts it there too.
 *
 * <p>Runs at the level tick's end, after the hull's physics and before the connections' tick, which sends a resend. Only the guests a carry
 * teleported are kept; one is dropped once their client confirms, they leave the level or the server, the vessel is gone, or after
 * {@link #MOST_TICKS}.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class CarriedResend {
    /** How long a carried guest's awaited place follows the hull at most, in ticks: a minute, past any client still loading the world. */
    static final int MOST_TICKS = 1200;

    /** One carried guest: {@code placed} is the awaited place last set (by the carry, then here), so another teleport shows as a change. */
    private record Kept(ServerPlayer guest, ServerLevel level, UUID vessel, Vec3 local, long until, Vec3 placed) {}

    private static final Map<UUID, Kept> KEPT = new ConcurrentHashMap<>();

    private CarriedResend() {}

    /**
     * Remembers that {@code guest}, just teleported by a carry with the vessel {@code vessel} in {@code level}, is at {@code local} in its hull's
     * own coordinates ({@link ShipKinematics#inHull}), so the place the server waits for follows the hull until their client confirms.
     */
    public static void carried(ServerPlayer guest, ServerLevel level, UUID vessel, Vec3 local) {
        Vec3 placed = ((ServerGamePacketListenerImplAccessor) guest.connection).void_reclaimer$awaitingPosition();
        KEPT.put(guest.getUUID(), new Kept(guest, level, vessel, local, level.getGameTime() + MOST_TICKS, placed));
    }

    /** Forgets every guest as the server stops: a record holds its player and level, and no later tick of that level comes to drop it. */
    @SubscribeEvent
    static void serverStopped(ServerStoppedEvent event) {
        KEPT.clear();
    }

    @SubscribeEvent
    static void afterLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || KEPT.isEmpty()) {
            return;
        }
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        for (Iterator<Kept> it = KEPT.values().iterator(); it.hasNext(); ) {
            Kept kept = it.next();
            if (level.getGameTime() > kept.until) {
                it.remove();
                continue;
            }
            if (kept.level != level) {
                continue;
            }
            ServerPlayer guest = kept.guest;
            ServerGamePacketListenerImplAccessor connection = (ServerGamePacketListenerImplAccessor) guest.connection;
            Vec3 awaited = connection.void_reclaimer$awaitingPosition();
            // Another teleport since (a /tp, a scene, relief) set a place of its own: it is not the carry's, so it is left as it is.
            if (guest.isRemoved() || guest.level() != level || awaited == null || (kept.placed != null && !awaited.equals(kept.placed))
                    || container == null || !(container.getSubLevel(kept.vessel) instanceof ServerSubLevel ship) || ship.isRemoved()) {
                it.remove();
                continue;
            }
            var pose = ship.logicalPose();
            Vec3 middle = new Vec3(pose.position().x(), pose.position().y(), pose.position().z());
            Vec3 placed = ShipKinematics.atHull(kept.local, middle, new Quaterniond(pose.orientation()));
            connection.void_reclaimer$setAwaitingPosition(placed);
            KEPT.replace(guest.getUUID(), kept, new Kept(guest, kept.level, kept.vessel, kept.local, kept.until, placed));
        }
    }
}
