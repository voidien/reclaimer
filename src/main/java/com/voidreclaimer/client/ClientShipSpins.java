package com.voidreclaimer.client;

import com.voidreclaimer.network.ShipSpinsPayload;
import com.voidreclaimer.space.SpinFields;
import com.voidreclaimer.space.SpinSync;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * The spins of the vessels near the player that the server sent this client (i084, gravity sync PR 3, {@link SpinSync}), by vessel, kept
 * with the dimension they were sent for. The player's own level's spin gravity goes by them ({@link #forLevel}, installed as
 * {@link SpinFields#clientSpins}).
 */
public final class ClientShipSpins {
    private static Map<UUID, SpinSync.Spin> sent = Map.of();
    @Nullable
    private static ResourceKey<Level> sentFor;

    static {
        ClientResets.registerSent("ship spins from the server", () -> sent.size(), () -> ClientGravityFields.waiting(sentFor == null ? null : sentFor.location(), ClientGravityFields.here()), () -> {
            sent = Map.of();
            sentFor = null;
        });
    }

    private ClientShipSpins() {}

    /** Installed as {@link ShipSpinsPayload#clientHandler}: kept for the dimension the player is in now. */
    public static void onSpins(ShipSpinsPayload payload) {
        Minecraft mc = Minecraft.getInstance();
        Map<UUID, SpinSync.Spin> spins = new LinkedHashMap<>();
        payload.spins().forEach(spin -> spins.put(spin.ship(), spin));
        sent = Map.copyOf(spins);
        sentFor = mc.level == null ? null : mc.level.dimension();
    }

    /**
     * Installed as {@link SpinFields#clientSpins}: the spins the server last sent, for the player's own level when they were sent for its
     * dimension. Null for any other level and until the server's first list for this dimension comes, when the spins are read from the
     * poses this game has seen, as before.
     */
    @Nullable
    public static Map<UUID, SpinSync.Spin> forLevel(Level level) {
        return ClientGravityFields.goesBy(level == Minecraft.getInstance().level, sentFor, level.dimension()) ? sent : null;
    }
}
