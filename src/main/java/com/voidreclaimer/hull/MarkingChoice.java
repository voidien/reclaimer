package com.voidreclaimer.hull;

import com.voidreclaimer.network.PlayerCache;
import net.minecraft.world.entity.player.Player;

/**
 * The marking each player's next one goes on as, picked on the marking wheel: a plain line until then. Kept for the session only, on both sides, and never
 * saved, as {@link PlateShapeChoice} is; so all markings are one stack.
 */
public final class MarkingChoice {
    private static final PlayerCache<Marking> SERVER = PlayerCache.create("marking picked");
    /** The player at this client's own choice. */
    private static volatile Marking client = Marking.LINE;

    private MarkingChoice() {}

    public static Marking of(Player player) {
        Marking picked = player.level().isClientSide ? client : SERVER.get(player.getUUID());
        return picked == null || picked.equals(Marking.LINE) ? Marking.plainLine(player.registryAccess()) : picked;
    }

    /** The server's record of a player's choice. */
    public static void set(Player player, Marking marking) {
        if (marking.equals(Marking.LINE)) {
            SERVER.remove(player.getUUID());
        } else {
            SERVER.put(player.getUUID(), marking);
        }
    }

    /** This client's own choice. */
    public static Marking client() {
        return client;
    }

    /** This client's choice, set with the message that tells the server; a plain line when it leaves a world. */
    public static void setClient(Marking marking) {
        client = marking;
    }
}
