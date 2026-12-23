package com.voidreclaimer.body;

import com.voidreclaimer.api.body.BodyStats;
import com.voidreclaimer.api.body.FlightStats;
import com.voidreclaimer.api.body.ModuleStats;
import com.voidreclaimer.api.body.SectionStats;
import com.voidreclaimer.api.body.SizeClass;
import java.util.List;
import net.minecraft.resources.ResourceKey;

/**
 * Adds up a body's {@link BodyStats}. Pure: computed from its sections' and modules' stats and the size class only, so it
 * can be unit tested.
 *
 * <p>Sections add mass, mass budget, health, reach, dust intake, inventory rows, stability and turn rate. Modules add
 * mass, and by kind: the core sets energy and the tier limit, thrusters add up (the best one sets top speed), storage
 * adds rows and dust capacity.
 *
 * <p>Mass is a soft limit: over the budget, acceleration, braking and top speed drop and energy use rises, the more
 * the further over the budget the body is.
 */
public final class BodyStatsMath {
    /** Handling lost per unit of overload (mass/budget - 1). */
    static final double HANDLING_PENALTY = 2.0;
    static final double SPEED_PENALTY = 1.0;
    static final double ENERGY_PENALTY = 2.0;
    /** Fallbacks when data is broken (no core module, no sections); never happens in normal play. */
    static final float NO_CORE_CAPACITY = 100f;
    static final float MIN_HEALTH = 2f;
    static final float MIN_BUDGET = 0.1f;

    private BodyStatsMath() {
    }

    /** Stats of an installed section or module with its effectiveness (1, or less for a worn section or module, see {@link Wear}). */
    public record Installed<T>(T stats, float efficiency) {}

    /** All parts at full effectiveness. */
    public static BodyStats compute(ResourceKey<SizeClass> sizeKey, SizeClass size, List<SectionStats> sections,
                                    List<ModuleStats> modules) {
        return computeWorn(sizeKey, size, sections.stream().map(s -> new Installed<>(s, 1f)).toList(),
                modules.stream().map(m -> new Installed<>(m, 1f)).toList());
    }

    /** {@code stats} with {@code push} of its thrust, along and across the nose, and all else as it was: a body that carries a block still brakes. */
    public static BodyStats withPush(BodyStats stats, float push) {
        if (push == 1f) {
            return stats;
        }
        FlightStats f = stats.flight();
        return new BodyStats(stats.size(), stats.scale(), stats.sizeRank(), stats.mass(), stats.massBudget(), stats.coreTier(),
                new FlightStats(f.mass(), f.thrust() * push, f.brakeForce(), f.maxSpeed(), f.sideBrakeForce(), f.sideThrust() * push),
                stats.energyUse(), stats.energyCapacity(), stats.solarRate(), stats.maxHealth(), stats.reach(), stats.dustIntake(), stats.rows(),
                stats.dustCapacity(), stats.stability(), stats.turnRate(), stats.rollBoost(), stats.dysonSolar(), stats.turnsWithWeight());
    }

    /**
     * Sections' contributions (except mass and rows) scale with their effectiveness; so do the modules mounted on them
     * (a module's effectiveness is its own condition's times its section's, {@link Wear#effect}).
     */
    public static BodyStats computeWorn(ResourceKey<SizeClass> sizeKey, SizeClass size, List<Installed<SectionStats>> sections,
                                        List<Installed<ModuleStats>> modules) {
        return computeWorn(sizeKey, size, sections, modules, 0f);
    }

    /**
     * As {@link #computeWorn(ResourceKey, SizeClass, List, List)}, carrying {@code carriedMass} more that adds nothing else: a body docked
     * inside as the core, but for its parts that work in the frame (they are among {@code modules}), and the frame's idle cores.
     */
    public static BodyStats computeWorn(ResourceKey<SizeClass> sizeKey, SizeClass size, List<Installed<SectionStats>> sections,
                                        List<Installed<ModuleStats>> modules, float carriedMass) {
        float mass = carriedMass;
        float budget = 0f;
        float health = 0f;
        float reach = 0f;
        float intake = 0f;
        int rows = 0;
        float stability = 0f;
        float turnRate = 0f;
        float rollBoost = 0f;
        for (Installed<SectionStats> installed : sections) {
            SectionStats section = installed.stats();
            float e = installed.efficiency();
            mass += section.mass();
            // A worn-out section still carries and gathers: a body that couldn't lift itself or take in dust would be stranded in all but name.
            float carrying = Math.max(e, 1f - Wear.MAX_LOSS);
            budget += section.massBudget() * carrying;
            health += section.maxHealth() * e;
            reach += section.reach() * e;
            intake += section.dustIntake() * carrying;
            rows += section.baseRows();
            stability += section.stability() * e;
            turnRate += section.turnRate() * e;
        }
        float thrust = 0f;
        float brake = 0f;
        float topSpeed = 0f;
        float sideBrake = 0f;
        float sideThrust = 0f;
        // A datapack's section can hold two cores (the owner's answer, 2026-11-12): their stores and sunlight add up, and the weakest one sets the tier.
        int cores = 0;
        float energyCapacity = 0f;
        float solarRate = 0f;
        float dysonWeighted = 0f;
        int coreTier = 0;
        float dustCapacity = 0f;
        // Wear leaves the last thrusters a little life, but a save can hold them at nothing, and then the body limps on what it has.
        boolean limping = modules.stream().noneMatch(installed -> installed.efficiency() > 0f && installed.stats().thruster().isPresent());
        for (Installed<ModuleStats> installed : modules) {
            ModuleStats module = installed.stats();
            float e = limping && module.thruster().isPresent() ? 1f - Wear.MAX_LOSS : installed.efficiency();
            mass += module.mass();
            if (module.thruster().isPresent()) {
                ModuleStats.Thruster t = module.thruster().get();
                thrust += t.thrust() * e;
                brake += t.brake() * e;
                topSpeed = Math.max(topSpeed, t.topSpeed() * e);
                sideBrake += t.sideBrake() * e;
                sideThrust += t.sideThrust() * e;
            }
            if (module.core().isPresent()) {
                ModuleStats.Core core = module.core().get();
                energyCapacity += core.energyCapacity();
                solarRate += core.solarRate();
                dysonWeighted += core.solarRate() * core.dysonSolar();
                coreTier = cores++ == 0 ? module.tier() : Math.min(coreTier, module.tier());
            }
            if (module.storage().isPresent()) {
                rows += module.storage().get().rows();
                dustCapacity += module.storage().get().dustCapacity();
            }
            if (module.plating().isPresent()) {
                health += module.plating().get().health() * e;
            }
            if (module.stabiliser().isPresent()) {
                turnRate += module.stabiliser().get().turnRate() * e;
                rollBoost += module.stabiliser().get().rollSpeed() * e;
            }
        }
        if (cores == 0) {
            energyCapacity = NO_CORE_CAPACITY;
            solarRate = 1f;
        }
        // Each Dyson tier adds a share of the sunlight rate: weighted by each core's sunlight, so two cores gain what each would alone.
        float dysonSolar = solarRate > 0f ? dysonWeighted / solarRate : 0f;
        mass = Math.max(mass, 0.01f);
        budget = Math.max(budget, MIN_BUDGET);
        double overload = overload(mass, budget);
        double handling = 1.0 / (1.0 + HANDLING_PENALTY * overload);
        double speedFactor = 1.0 / (1.0 + SPEED_PENALTY * overload);
        double bySize = Math.min(topSpeed * size.speedFactor(), size.maxSpeed());
        FlightStats flight = new FlightStats(mass, thrust * handling, brake * handling,
                bySize * speedFactor / FlightStats.TICKS_PER_SECOND, sideBrake * handling, sideThrust * handling);
        return new BodyStats(sizeKey, size.scale(), size.rank(), mass, budget, coreTier, flight,
                (float) (1.0 + ENERGY_PENALTY * overload), energyCapacity, solarRate, Math.max(MIN_HEALTH, health), reach,
                intake, Math.min(BodyStats.MAX_ROWS, rows), (float) (dustCapacity * size.storageFactor()), stability, turnRate, rollBoost, dysonSolar,
                size.heavy());
    }

    /** How far over the budget: 0 within budget, 0.5 at 150% of it. */
    public static double overload(float mass, float budget) {
        return budget <= 0f ? 0.0 : Math.max(0.0, mass / budget - 1.0);
    }
}
