package com.voidreclaimer.body;

import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.api.body.ModuleStats;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.item.ItemStack;

/**
 * What works in a body with a smaller one docked in it as its core (the Modular Body page, rows {@code n1119k-body-core} and
 * {@code n1119k-body-adds}): the docked body's core runs the frame, and the frame's own core stays fitted but idle, so the frame left
 * parked is still a shell; the docked body adds its core, sensors and utility modules (its energy store is its core's), and the
 * frame keeps its thrusters, tools and storage. A Drone in a Mech in a Colossus: the Drone's core runs all three. Pure: the body's
 * stats ({@link Bodies#compute}) and every "is one fitted" question ({@link BodyData#hasInstalled}) go through {@link #working}.
 */
public final class Docking {
    /** The kinds a docked body adds to its frame. */
    static final Set<ModuleKind> ADDS = EnumSet.of(ModuleKind.CORE, ModuleKind.SENSOR, ModuleKind.UTILITY);

    private Docking() {}

    /**
     * A module that works, with the body it is fitted on: its wear is read from that body ({@link Wear#effect}), whose sections it sits on.
     */
    public record Fitted(BodyData owner, BodyData.Mount mount, ItemStack stack) {
        /** How well it works, from its own condition and its section's in {@link #owner}. */
        public float effect() {
            return Wear.effect(owner, mount);
        }
    }

    /**
     * The modules that work in {@code body}: all of its own with nothing docked; with a body docked, its own but the cores, and the docked
     * body's working cores, sensors and utility modules.
     */
    public static List<Fitted> working(BodyData body) {
        List<Fitted> out = new ArrayList<>();
        BodyData docked = body.docked();
        for (Map.Entry<BodyData.Mount, ItemStack> entry : body.modules().entrySet()) {
            if (docked == null || entry.getKey().kind() != ModuleKind.CORE) {
                out.add(new Fitted(body, entry.getKey(), entry.getValue()));
            }
        }
        if (docked != null) {
            for (Fitted inner : working(docked)) {
                if (ADDS.contains(inner.mount().kind())) {
                    out.add(inner);
                }
            }
        }
        return out;
    }

    /** The body at the heart of {@code body}: the innermost one docked, or {@code body} itself with nothing docked. Its core runs them all. */
    public static BodyData innermost(BodyData body) {
        BodyData at = body;
        while (at.docked() != null) {
            at = at.docked();
        }
        return at;
    }

    /**
     * The tier of the core fitted in {@code body} itself, its weakest with several and 0 with none. Not {@code BodyStats.coreTier}, which
     * is the docked body's while one is docked: what a frame looks like goes by its own core ({@code client/render/body/BodyRigs}), so
     * docking does not change it.
     */
    public static int ownCoreTier(BodyData body) {
        int tier = 0;
        for (Map.Entry<BodyData.Mount, ItemStack> entry : body.modules().entrySet()) {
            ModuleStats module = entry.getKey().kind() == ModuleKind.CORE ? Parts.module(entry.getValue()) : null;
            if (module != null) {
                tier = tier == 0 ? module.tier() : Math.min(tier, module.tier());
            }
        }
        return tier;
    }
}
