package com.voidreclaimer.api.dust;

import java.util.Map;
import net.minecraft.resources.ResourceLocation;

/**
 * An amount of dust per kind, to read: the player's reserve and what they have gathered, as
 * {@link com.voidreclaimer.api.milestone.MilestoneContext} hands them to a {@link com.voidreclaimer.api.milestone.MilestoneCriterion},
 * so an addon's criterion compiles against the api jar alone. The game's own dust class implements it and is not part of the api.
 */
public interface DustView {
    /** The amount of {@code kind}, 0 for a kind with none. */
    float get(ResourceLocation kind);

    /** The largest amount of any one kind, 0 when there is none. */
    float most();

    /** The amount of every kind together. */
    float total();

    /** How many kinds there is any of. */
    int kindsHeld();

    /** Whether any one kind has reached {@code capacity}. */
    boolean anyKindFull(float capacity);

    /** Every kind there is any of, with its amount. Unmodifiable. */
    Map<ResourceLocation, Float> amounts();
}
