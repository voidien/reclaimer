package com.voidreclaimer.replicator;

import com.voidreclaimer.body.HudLinks;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.world.item.ItemStack;

/**
 * The Replicator paying with the HUD Link fitted in the body's core (the owner's answer of 2026-12-15, {@code n1215l-idea-mk2-recipe-core}:
 * "the recipe takes the fitted Mk I from the core"). A player's only Mk I is usually fitted, so the Replicator pays from a row of the
 * inventory's slots ({@link RecipeInputs#slots}) and, last, the Link a working core carries ({@link HudLinks#working}). The inventory is spent
 * first, whatever order an input lists its items in ({@link RecipeInputs#plan(List, List, int)}), so the core's Link pays only what the
 * inventory can't. Any input its item passes may take it: it is a {@code #void_reclaimer:hud_links} item, and no item is named here. Pure:
 * the screen and the server both ask it, so the screen shows what the server will take.
 */
public final class CoreLinkPay {
    private CoreLinkPay() {}

    /**
     * The row a body pays from: {@code inventory}'s slots, then a copy of the core's Link when a working core carries one.
     *
     * @param inventory how many slots of {@link #stacks} are the inventory's; a slot past them is the core's Link
     */
    public record Row(List<ItemStack> stacks, int inventory) {
        /** Whether {@code plan}, made over this row, spends the core's Link. */
        public boolean takesCore(@Nullable RecipeInputs.Plan plan) {
            return plan != null && stacks.size() > inventory && plan.slots().containsKey(inventory);
        }
    }

    /** {@code inventory}'s slots (the same stacks, so a plan's take shrinks them), then a copy of {@code core}'s Link when there is one. */
    public static Row row(List<ItemStack> inventory, Optional<HudLinks.Working> core) {
        List<ItemStack> stacks = new ArrayList<>(inventory);
        core.ifPresent(fitted -> stacks.add(fitted.link().copyWithCount(1)));
        return new Row(stacks, inventory.size());
    }

    /**
     * Where the Link a job made goes, or the one it took goes back, on its finish or cancel: the core it came from ({@link ReplicatorJob#fromCore}),
     * only for the body that paid; another body (a shell's job cancelled from home, say) has its own cores, so the items go where items go.
     */
    public static Optional<HudLinks.Place> home(ReplicatorJob job, Optional<UUID> body) {
        return job.paidBy().equals(body) ? job.fromCore() : Optional.empty();
    }

    /** The line the Replicator's screen shows for a recipe paid with the core's Link, or null when it is not. */
    @Nullable
    public static String lineKey(boolean takesCore, boolean makesLink) {
        if (!takesCore) {
            return null;
        }
        return makesLink ? "replicator.void_reclaimer.from_core_refit" : "replicator.void_reclaimer.from_core";
    }
}
