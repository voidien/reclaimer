package com.voidreclaimer.api.body;

import net.minecraft.resources.ResourceKey;

/**
 * Everything the body's sections and modules add up to. The game adds them up ({@code body.BodyStatsMath}), then fires
 * {@link com.voidreclaimer.api.event.BodyStatsEvent}, where an addon may hand back its own.
 *
 * <p>Mass is a soft limit: over the budget, acceleration, braking and top speed drop and energy use rises, the more
 * the further over the budget the body is.
 *
 * @param size           size class id
 * @param scale          body scale ({@code generic.scale})
 * @param sizeRank       size class rank, for modules with a minimum size
 * @param mass           total mass of sections and modules
 * @param massBudget     summed section budgets
 * @param coreTier       highest tier the core modules allow: the weakest core's (0 without a core)
 * @param flight         handling after the overload penalty
 * @param energyUse      multiplier on thruster and dampener energy costs
 * @param energyCapacity energy capacity from the cores, added up
 * @param solarRate      sunlight charge multiplier from the cores, added up
 * @param maxHealth      max health (half-hearts)
 * @param reach          extra interaction range
 * @param dustIntake     dust collection multiplier
 * @param rows           main-inventory rows available (0..3, beyond the hotbar)
 * @param dustCapacity   extra dust storage per kind from storage modules
 * @param stability      footing on solid ground
 * @param turnRate       rotation help
 * @param rollBoost      degrees a second its gyros add to the roll of a body that turns freely
 * @param dysonSolar     what each Dyson tier adds to {@code solarRate}, as a share of it
 * @param turnsWithWeight whether the body swings round slowly by its weight ({@link SizeClass#heavy()}) or faces where its pilot looks at once
 */
public record BodyStats(ResourceKey<SizeClass> size, double scale, int sizeRank, float mass, float massBudget, int coreTier,
                        FlightStats flight, float energyUse, float energyCapacity, float solarRate, float maxHealth,
                        float reach, float dustIntake, int rows, float dustCapacity, float stability, float turnRate, float rollBoost, float dysonSolar,
                        boolean turnsWithWeight) {
    /** As before {@code turnsWithWeight} was part of it: by the rank. Copying another body's stats, pass its own on instead. */
    public BodyStats(ResourceKey<SizeClass> size, double scale, int sizeRank, float mass, float massBudget, int coreTier,
            FlightStats flight, float energyUse, float energyCapacity, float solarRate, float maxHealth, float reach, float dustIntake, int rows,
            float dustCapacity, float stability, float turnRate, float rollBoost, float dysonSolar) {
        this(size, scale, sizeRank, mass, massBudget, coreTier, flight, energyUse, energyCapacity, solarRate, maxHealth, reach, dustIntake, rows,
                dustCapacity, stability, turnRate, rollBoost, dysonSolar, sizeRank >= SizeClass.WEIGHTY_RANK);
    }

    /** The most main-inventory rows beyond the hotbar a body can have. */
    public static final int MAX_ROWS = 3;

    public boolean overloaded() {
        return mass > massBudget;
    }

    /** Main-inventory slots usable, hotbar included (9..36). */
    public int inventorySlots() {
        return 9 + 9 * rows;
    }
}
