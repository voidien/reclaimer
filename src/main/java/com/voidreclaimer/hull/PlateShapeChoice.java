package com.voidreclaimer.hull;

import com.voidreclaimer.network.PlayerCache;
import javax.annotation.Nullable;
import net.minecraft.world.entity.player.Player;

/**
 * The shape each player's next hull plates go in as, picked on the shape wheel: null for the whole block. Kept for the session only, on
 * both sides, and never saved: a player who comes back starts with whole blocks. By the player's id, for a respawn makes a new player.
 */
public final class PlateShapeChoice {
    private static final PlayerCache<PlateShape> SERVER = PlayerCache.create("plate shape picked");
    /** The player at this client's own choice; its other players' plates are the server's to place. */
    @Nullable
    private static volatile PlateShape client;

    private PlateShapeChoice() {}

    @Nullable
    public static PlateShape of(Player player) {
        return player.level().isClientSide ? client : SERVER.get(player.getUUID());
    }

    /** The server's record of a player's choice; null for the whole block. */
    public static void set(Player player, @Nullable PlateShape shape) {
        if (shape == null) {
            SERVER.remove(player.getUUID());
        } else {
            SERVER.put(player.getUUID(), shape);
        }
    }

    /** This client's own choice; null for the whole block. */
    @Nullable
    public static PlateShape client() {
        return client;
    }

    /** This client's choice, set with the message that tells the server; null for the whole block, and when it leaves a world. */
    public static void setClient(@Nullable PlateShape shape) {
        client = shape;
    }
}
