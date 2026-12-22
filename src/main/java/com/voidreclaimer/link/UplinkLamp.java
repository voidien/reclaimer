package com.voidreclaimer.link;

import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.helper.HelperDrone;
import com.voidreclaimer.registry.ModAttachments;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/**
 * The lamp of a short-range Uplink a body wears ({@link com.voidreclaimer.api.body.UplinkStats}): lit while the body could link to one of
 * its player's shells or drones from where it is, by the rule the list itself uses. The client has the list only while the picker is open and
 * does not know whose a shell is, so the server looks once a second and sends the answer only when it changes ({@code UPLINK_LAMP}).
 */
public final class UplinkLamp {
    /** No body in reach, or nothing to call one with. */
    public static final int DARK = 0;
    /** A body in reach. */
    public static final int LIT = 1;
    /** This is the body left behind, and its player is in the other one. */
    public static final int LINKED = 2;

    private UplinkLamp() {}

    /** Once a second for each player. */
    static void look(ServerPlayer player) {
        int now = of(player);
        if (player.getData(ModAttachments.UPLINK_LAMP) != now) {
            player.setData(ModAttachments.UPLINK_LAMP, now);
        }
    }

    private static int of(ServerPlayer player) {
        LinkState state = Links.state(player);
        Optional<Double> range = state.linked() ? Optional.empty() : BodyUplink.pack(Bodies.data(player));
        if (range.isEmpty()) {
            return DARK;
        }
        LinkState.Place here = Links.place(player);
        for (LinkState.KnownShell known : state.shells()) {
            if (known.gone() || known.wrecked() || known.recoverable()) {
                continue;
            }
            Entity body = loaded(player.server, known);
            LinkState.Place at = body == null ? known.at() : Links.place(body);
            if (Signal.read(player.server, here, range, at, Signal.Shielding.NONE).reachable()) {
                return LIT;
            }
        }
        return DARK;
    }

    /** The body {@code known} is the row of, where the server has it loaded in the level it was last seen in; null otherwise, and for an old copy. */
    @Nullable
    static Entity loaded(MinecraftServer server, LinkState.KnownShell known) {
        ServerLevel level = server.getLevel(known.at().dimension());
        Entity body = level == null ? null : level.getEntity(known.shell());
        return body instanceof BodyHost shell && !Links.stale(shell) || body instanceof HelperDrone drone && !DroneRows.stale(drone) ? body : null;
    }
}
