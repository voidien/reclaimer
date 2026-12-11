package com.voidreclaimer.client.hud;

import com.voidreclaimer.VoidReclaimer;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/**
 * How much of the HUD shows (the UI redo's HUD modes, the owner's answer {@code n1202k-ui-hud-modes}): the HUD mode key (F6 by default)
 * steps through them in this order, and the client config {@code hud.mode} keeps the one chosen. A fixed set by design (four steps of one
 * key), listed under "Fixed sets" in docs/design/extension-points.md. Each mode only adds to what {@code hud.hiddenLayers} hides; the marks
 * of things in the world are left to their own cycle.
 */
public enum HudMode {
    /** Everything shows. */
    FULL,
    /** The hint cards go. */
    NO_HINTS,
    /** The readings to fly by stay: the body's cluster, the bars, the vessel's lines, the warnings and the marks; the rest goes. */
    MINIMAL,
    /** Every layer of ours goes but the screen-edge effects, which are the world's, not the HUD's. Vanilla's stay (F1 hides those). */
    HIDDEN;

    /** The hint cards: what "no hints" takes away. */
    static final Set<ResourceLocation> HINTS = Set.of(VoidReclaimer.id("hint"));

    /** What "minimal" takes away besides the hints: the objective, the toggle icons, the signal readouts, the swarm and the boot lines. */
    static final Set<ResourceLocation> EXTRAS = Set.of(VoidReclaimer.id("pinned_objective"), VoidReclaimer.id("toggle_icons"),
            VoidReclaimer.id("signal_bars"), VoidReclaimer.id("signal_mapper"), VoidReclaimer.id("swarm_status"), VoidReclaimer.id("boot"));

    /** Ours, but drawn as the world's effects rather than read: the G-force edge and the link's static. "Hidden" keeps them. */
    static final Set<ResourceLocation> EFFECTS = Set.of(VoidReclaimer.id("g_force_edge"), VoidReclaimer.id("link_static"));

    /** The mode the key gives next, back to {@link #FULL} after {@link #HIDDEN}. */
    public HudMode next() {
        HudMode[] all = values();
        return all[(ordinal() + 1) % all.length];
    }

    /** Whether this mode hides the GUI layer {@code layer}. */
    public boolean hides(ResourceLocation layer) {
        return switch (this) {
            case FULL -> false;
            case NO_HINTS -> HINTS.contains(layer);
            case MINIMAL -> HINTS.contains(layer) || EXTRAS.contains(layer);
            case HIDDEN -> VoidReclaimer.MOD_ID.equals(layer.getNamespace()) && !EFFECTS.contains(layer);
        };
    }

    /**
     * Whether a steady line that says nothing is happening shows (the Dust Sensor's "No dust detected"): only in {@link #FULL}, so the top
     * centre keeps to what is happening in the other modes (the UI audit's top centre: transient and urgent lines only).
     */
    public boolean showsIdleLines() {
        return this == FULL;
    }

    /** The lang key of the line the key shows on the action bar, as {@code message.void_reclaimer.hud_mode.minimal}. */
    public String messageKey() {
        return "message.void_reclaimer.hud_mode." + name().toLowerCase(java.util.Locale.ROOT);
    }
}
