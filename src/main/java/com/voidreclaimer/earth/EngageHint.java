package com.voidreclaimer.earth;

import com.voidreclaimer.flight.Landers;
import com.voidreclaimer.flight.ThrusterFlight;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * The short line a walking body (the Mech) is shown the moment it is through the portal over Ruined Earth: "Hold Space to engage your
 * thrusters" (the owner's answer of 2026-11-23, row {@code n1123m-arrival-names-space}). It falls from the arrival height and has
 * seconds, and the long arrival line is three rows of chat. It is a vanilla subtitle under an empty title, in the middle of the screen:
 * the chat's rows lie over the left half of the action bar and of the HUD's own red line ({@code FlightHudLayer}, "FALLING: SPACE FOR
 * THRUSTERS"), which says the same for the rest of the fall, so nothing is repeated from here. A subtitle is drawn twice the font's
 * size, about 254 px for these words with Space bound, so it fits the narrowest GUI, 320 wide. A body with a Landing Module is not
 * told: the module brings it down.
 */
public final class EngageHint {
    private EngageHint() {}

    /** Whether a body just through the portal is told: one that walks until its thrusters are engaged, with nothing to take the fall. */
    static boolean onArrival(boolean canEngage, boolean lander) {
        return canEngage && !lander;
    }

    /**
     * Whether this body, just arrived over Earth, is told. Its last input is from the far side of the portal, so whether it had engaged
     * there is not asked. Only the arrival calls this, so the level is not asked either.
     */
    public static boolean onArrival(Player player) {
        return onArrival(ThrusterFlight.canEngage(player), Landers.of(player) != null);
    }

    /** The line, naming the key the player has bound to jump. */
    public static Component line() {
        return Component.translatable("title.void_reclaimer.engage.subtitle", Component.keybind("key.jump"));
    }

    /** Shows {@code player} the line if it is one to be told ({@link #onArrival(Player)}), in the vanilla title's default times. */
    public static void tell(ServerPlayer player) {
        if (onArrival(player)) {
            player.connection.send(new ClientboundSetSubtitleTextPacket(line()));
            player.connection.send(new ClientboundSetTitleTextPacket(Component.empty()));
        }
    }
}
