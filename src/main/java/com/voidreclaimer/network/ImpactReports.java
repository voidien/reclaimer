package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * The one per-tick gate for impacts a client reports (push-rate-gate): at most one push ({@link BodyPushPayload}) and one crash
 * ({@link BodyCrashPayload}) per player in one server tick; a later report of the same kind that tick is dropped before the server reads
 * it. Ours sends at most one of each a client tick, so this only stops a modified client counting many impacts in one tick, each a whole
 * impulse to a ship or a whole crash to the body (and, for a big body, blocks broken again). Each kind is an {@link AskLimit.Budget} of 1;
 * a player is held from its first report until it logs out or the server stops. Server thread only.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class ImpactReports {
    /** How many reports of one kind a player may make in one server tick. */
    public static final int PER_TICK = 1;

    private static final AskLimit.Budget PUSHES = new AskLimit.Budget(PER_TICK);
    private static final AskLimit.Budget CRASHES = new AskLimit.Budget(PER_TICK);

    private ImpactReports() {}

    /** Whether {@code player}'s push report is read this tick: false for one past {@link #PER_TICK} this tick. */
    public static boolean push(ServerPlayer player) {
        return PUSHES.take(player.getUUID(), player.server.getTickCount());
    }

    /** Whether {@code player}'s crash report is read this tick: false for one past {@link #PER_TICK} this tick. */
    public static boolean crash(ServerPlayer player) {
        return CRASHES.take(player.getUUID(), player.server.getTickCount());
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        PUSHES.forget(event.getEntity().getUUID());
        CRASHES.forget(event.getEntity().getUUID());
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        PUSHES.clear();
        CRASHES.clear();
    }
}
