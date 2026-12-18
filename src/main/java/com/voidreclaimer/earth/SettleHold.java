package com.voidreclaimer.earth;

import com.voidreclaimer.VoidReclaimer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * {@code debug portal settlehold <ticks>}: holds an arrived ship's settle task (its exact turn and its crew's, {@link ShipPortalTravel})
 * that many ticks past its {@link ShipPortalTravel#SETTLE_TICKS}, so the case of known issue {@code tilted-crew-view} (a crew member the
 * hold takes back before the turn) can be made on demand rather than only when a busy server is late (backlog
 * {@code n1202d-settle-hold-debug}). Off (0) by default and on every server start; kept nowhere.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class SettleHold {
    /** The most ticks the switch holds a settle. */
    public static final int MOST = 200;

    private static int extra;
    private static final HeldTasks HELD = new HeldTasks();

    private SettleHold() {}

    /** The ticks a settle is held now; 0 is off. */
    public static int extra() {
        return extra;
    }

    /** Sets the ticks a settle is held, 0 (off) to {@link #MOST}. */
    public static void setExtra(int ticks) {
        extra = Math.max(0, Math.min(MOST, ticks));
    }

    /** How many held settles wait. */
    public static int waiting() {
        return HELD.waiting();
    }

    /** Runs {@code task} {@code ticks} after now as the settle always has, or, with the switch on, {@link #extra} ticks later, counted. */
    static void later(MinecraftServer server, int ticks, Runnable task) {
        if (extra <= 0) {
            server.tell(new TickTask(server.getTickCount() + ticks, task));
            return;
        }
        HELD.add(server.getTickCount() + ticks + extra, task);
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (HELD.waiting() > 0) {
            HELD.runDue(event.getServer().getTickCount());
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        HELD.clear();
        extra = 0;
    }
}
