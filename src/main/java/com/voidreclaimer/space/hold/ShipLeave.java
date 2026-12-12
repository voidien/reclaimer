package com.voidreclaimer.space.hold;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.ShipMotion;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.companion.SubLevelAccess;
import java.util.Map;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The release grace ({@link ReleaseGrace}) for a player Sable stops carrying on a ship. While Sable tracks a player on a ship it places
 * the server's copy by the server's pose and turns vanilla's "moved too quickly" check off; its client is placed by its own copy of the
 * pose, which lags the server's by the network's delay. When the player leaves the ship's reach (drifting off a fast deck, a let-go
 * among them, by the play test's runs of 2026-12-12: 17 ticks after it, 18 blocks off at 55 b/s with 150 ms each way), the check comes
 * back on with the server's copy ahead of the client's packets by the ship's travel over the round trip, and vanilla pulled the player
 * back. So each server tick a player is tracked marks the ship's carry at its feet, and for {@link ReleaseGrace#TICKS} ticks after the
 * last such tick one tick's packets back along that carry, within its reach and the slack, are spared, as after a let-go. The grace is
 * used up as that one is; a new one needs Sable to track the player again. Sable tracks a player by its own client's claim (a move
 * packet in a ship's plot, {@code sable$handle}), so a modified client can open this grace at will, once every second tick at most and
 * only back along a ship's carry; Sable itself turns the whole check off for any player it tracks, which that client can already claim.
 * Server only.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class ShipLeave {
    /** The last tick each player was tracked on a ship, and the ship's carry at its feet then. Server thread only. */
    private static final Map<ServerPlayer, ReleaseGrace.Mark> LAST = new WeakHashMap<>();

    private ShipLeave() {
    }

    /**
     * The mark after a tick at {@code now}: a fresh one with {@code carry} while tracked, else the one before (null for none), which runs
     * out on its own after {@link ReleaseGrace#TICKS}. Pure.
     */
    static ReleaseGrace.Mark next(@Nullable ReleaseGrace.Mark before, boolean tracked, long now, Vec3 carry) {
        return tracked ? new ReleaseGrace.Mark(now, carry) : before;
    }

    /** {@code player}'s mark: the last tick Sable tracked it on a ship, or null. */
    @Nullable
    public static ReleaseGrace.Mark mark(ServerPlayer player) {
        return LAST.get(player);
    }

    /** Marks {@code player} tracked on a ship this tick at {@code carry} blocks a tick: what each tick does, and a test's seam. */
    public static void noteTracked(ServerPlayer player, Vec3 carry) {
        LAST.put(player, next(LAST.get(player), true, player.server.getTickCount(), carry));
    }

    /** A packet was spared at {@code now}: that tick is the grace's last. */
    static void spend(ServerPlayer player, long now) {
        ReleaseGrace.Mark mark = LAST.get(player);
        if (mark != null) {
            LAST.put(player, ReleaseGrace.spent(mark, now));
        }
    }

    /** Forgets {@code player}'s mark: a test's clean slate. */
    public static void forget(ServerPlayer player) {
        LAST.remove(player);
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || Holds.isHeld(player)) {
            return;
        }
        SubLevelAccess ship = Sable.HELPER.getTrackingSubLevel(player);
        ReleaseGrace.Mark mark = next(LAST.get(player), ship != null, player.server.getTickCount(),
                ship == null ? Vec3.ZERO : ShipMotion.speedAt(player.level(), ship, player.position()));
        if (mark != null) {
            LAST.put(player, mark);
        }
    }
}
