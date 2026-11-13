package com.voidreclaimer.client.input;

import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.settings.IKeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyConflictContext;

/**
 * Where a key means something: {@link #HELM} for the keys that only fly a ship (roll, pitch, yaw, Free Look, Leave Seat), {@link #BODY}
 * for those that only act away from a Helm (the body's Free Look and roll keys, the Module Wheel). Both need the game in front of the
 * player, as vanilla's in-game keys do. A key in one isn't pressed, clicked or released while the other is active, so the two can share a
 * key (Left Alt is Free Look at the Helm and in flight, Q and E roll the ship or the body) without both firing. NeoForge's Controls screen still marks two keys on one key red whatever
 * their contexts (its {@code KeyMapping.same} falls back to comparing the keys). docs/design/ui.md, "Keys".
 */
public final class SeatKeyContext implements IKeyConflictContext {
    /** Active while sitting at a Helm with no screen open. */
    public static final SeatKeyContext HELM = new SeatKeyContext(true);
    /** Active in a world, away from a Helm, with no screen open. */
    public static final SeatKeyContext BODY = new SeatKeyContext(false);

    private final boolean atHelm;

    private SeatKeyContext(boolean atHelm) {
        this.atHelm = atHelm;
    }

    @Override
    public boolean isActive() {
        Minecraft mc = Minecraft.getInstance();
        return active(atHelm, mc.screen != null, mc.player != null, mc.player != null && ClientPilotController.isPiloting(mc.player));
    }

    /** Whether a context for the Helm ({@code atHelm}) or away from it is active. */
    static boolean active(boolean atHelm, boolean screenOpen, boolean inWorld, boolean piloting) {
        return !screenOpen && inWorld && piloting == atHelm;
    }

    /** It can be active with itself and with vanilla's in-game and universal keys, never with the other seat context or a screen's. */
    @Override
    public boolean conflicts(IKeyConflictContext other) {
        return other == this || other == KeyConflictContext.IN_GAME || other == KeyConflictContext.UNIVERSAL;
    }
}
