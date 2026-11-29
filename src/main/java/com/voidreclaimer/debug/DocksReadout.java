package com.voidreclaimer.debug;

import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.tether.TetherData;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

/**
 * {@code /void_reclaimer link docks <player>}: read-only, each frame the player's body is docked into, as its link state keeps it while
 * the two fly as one ({@link LinkState.Dock}): the frame's id and link number, the docked body's own health and the frame's own charge,
 * which wait there, and the frame's own tether and effects, which go back to it at the undock (L76). The owner's answer of 2026-11-28,
 * {@code n1128p-dock-readout}: before it, a dock's saved state could be read only in a restart test or the player file.
 */
public final class DocksReadout {
    private DocksReadout() {
    }

    /**
     * The lines for {@code docks}, at game time {@code now} (the recall's cooldown counts to a game time); {@code knownEffect} says which
     * effect ids are registered, so one of a mod that has gone shows as kept as saved.
     */
    public static List<String> lines(String player, List<LinkState.Dock> docks, long now, Predicate<ResourceLocation> knownEffect) {
        if (docks.isEmpty()) {
            return List.of(player + "'s body is docked into no frame");
        }
        List<String> lines = new ArrayList<>();
        lines.add(player + "'s body is docked into " + docks.size() + (docks.size() == 1 ? " frame" : " frames"));
        for (LinkState.Dock dock : docks) {
            lines.add("  frame " + dock.frame().toString().substring(0, 8) + " (link number " + dock.epoch() + "): the docked body's own health "
                    + String.format(Locale.ROOT, "%.1f", dock.health()) + ", the frame's own charge " + String.format(Locale.ROOT, "%.0f", dock.frameEnergy()));
            lines.add("    its tether: " + tether(dock.frameTether(), now));
            List<CompoundTag> effects = dock.frameEffects();
            if (effects.isEmpty()) {
                lines.add("    its effects: none");
            } else {
                lines.add("    its effects (" + effects.size() + "): " + String.join("; ", effects.stream().map(effect -> effect(effect, knownEffect)).toList()));
            }
        }
        return lines;
    }

    static String tether(TetherData tether, long now) {
        if (tether.anchor().isEmpty() && !tether.clipped() && !tether.recalling() && tether.teleportReadyAt() <= now) {
            return "none";
        }
        String anchor = tether.anchor().map(at -> "anchored at " + at.pos().getX() + " " + at.pos().getY() + " " + at.pos().getZ() + " in "
                + at.dimension().location()).orElse("no anchor");
        long wait = tether.teleportReadyAt() - now;
        return anchor + ", " + (tether.clipped() ? "clipped" : "not clipped") + (tether.recalling() ? ", recalling" : "")
                + (wait > 0 ? ", recall ready in " + (wait + 19) / 20 + " s" : ", recall ready");
    }

    /** One saved effect as a short phrase: its id, level and seconds left, or that it is kept as saved and can't be read. */
    static String effect(CompoundTag effect, Predicate<ResourceLocation> knownEffect) {
        ResourceLocation id = ResourceLocation.tryParse(effect.getString("id"));
        if (id == null || !knownEffect.test(id)) {
            return (effect.getString("id").isEmpty() ? "an effect with no id" : effect.getString("id")) + " (can't be read: kept as saved)";
        }
        int duration = effect.getInt("duration");
        return id + " level " + (effect.getByte("amplifier") + 1) + (duration < 0 ? ", for good" : ", " + (duration + 19) / 20 + " s");
    }
}
