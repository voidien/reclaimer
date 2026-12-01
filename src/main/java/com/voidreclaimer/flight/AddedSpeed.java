package com.voidreclaimer.flight;

import com.voidreclaimer.api.body.FlightStats;
import com.voidreclaimer.network.PlayerCache;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * The last speed the server sent a player to add to their own ({@code AddSpeedPayload}: an orbit catch-up's kick), kept per player until
 * they log out, for one line of {@code debug flight} (the owner's "Build it" on n1130w-debug-flight-added-speed, 2026-11-30). Read-only:
 * nothing reads it but the report. The client says when it took one in the photo facts ({@code Client: added speed}).
 */
public final class AddedSpeed {
    /** A kick sent: the server's tick, and the speed in blocks a tick. */
    record Sent(long tick, Vec3 perTick) {}

    private static final PlayerCache<Sent> SENT = PlayerCache.create("added speed sent");

    private AddedSpeed() {}

    /** Called where the payload is sent. */
    public static void sent(ServerPlayer player, Vec3 perTick) {
        SENT.put(player.getUUID(), new Sent(player.getServer().getTickCount(), perTick));
    }

    /** The report's line for {@code player}. */
    public static String line(ServerPlayer player) {
        return line(SENT.get(player.getUUID()), player.getServer().getTickCount());
    }

    /** The line for the last kick {@code sent} (null: none since login), at the server's tick {@code now}. */
    static String line(@Nullable Sent sent, long now) {
        if (sent == null) {
            return "Added speed (a catch-up's kick): none sent since login";
        }
        Vec3 v = sent.perTick().scale(FlightStats.TICKS_PER_SECOND);
        return String.format(Locale.ROOT, "Added speed (a catch-up's kick): %.1f b/s (%.1f, %.1f, %.1f) sent at server tick %d, %d ticks ago"
                + " (taken on the client: photo facts, `Client: added speed`)", v.length(), v.x, v.y, v.z, sent.tick(), now - sent.tick());
    }
}
