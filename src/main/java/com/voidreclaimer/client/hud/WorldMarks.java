package com.voidreclaimer.client.hud;

import java.util.Locale;
import net.minecraft.resources.ResourceLocation;

/**
 * How the marks of things in the world show (the UI redo's HUD modes, the owner's answer {@code n1202k-ui-hud-modes}: "with Alt it cycles
 * the world marks (names, pins, off)"): Alt and the HUD mode key (Alt+F6 by default) step through them in this order, and the client
 * config {@code hud.worldMarks} keeps the one chosen. A fixed set by design (three steps of one key), listed under "Fixed sets" in
 * docs/design/extension-points.md. Like {@link HudMode}, each only adds to what {@code hud.hiddenLayers} hides.
 */
public enum WorldMarks {
    /** The marks and their labels. */
    NAMES,
    /** The marks without their labels: every label is written by {@link MarkLabels}, so its layer alone goes. */
    PINS,
    /** No marks and no labels: every marker layer ({@link HiddenLayers#MARKS}) goes too. */
    OFF;

    /** The step the key gives next, back to {@link #NAMES} after {@link #OFF}. */
    public WorldMarks next() {
        WorldMarks[] all = values();
        return all[(ordinal() + 1) % all.length];
    }

    /** Whether this step hides the GUI layer {@code layer}. */
    public boolean hides(ResourceLocation layer) {
        return switch (this) {
            case NAMES -> false;
            case PINS -> MarkLabels.ID.equals(layer);
            case OFF -> MarkLabels.ID.equals(layer) || HiddenLayers.MARKS.contains(layer);
        };
    }

    /** The lang key of the line the key shows on the action bar, as {@code message.void_reclaimer.world_marks.pins}. */
    public String messageKey() {
        return "message.void_reclaimer.world_marks." + name().toLowerCase(Locale.ROOT);
    }
}
