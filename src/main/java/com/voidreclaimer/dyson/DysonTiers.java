package com.voidreclaimer.dyson;

/**
 * Config-free Dyson Sphere math: skybox tiers and the 0-1 values the sky is drawn from.
 *
 * <ul>
 *   <li>Tier 0: nothing launched.</li>
 *   <li>Tier 1: 1-{@value #SWARM_TIER_1_MAX} satellites. Tier 2: {@value #SWARM_TIER_1_MAX}+1 and more.</li>
 *   <li>Tier 3: at least {@code latticeStart} truss modules. Tier 4: {@code shellTotal} truss modules, the shell is complete.</li>
 * </ul>
 * Truss tiers take over from the satellite tiers, but only once tier 2 is reached (the owner, 2026-12-06): trusses launched before the
 * {@value #SWARM_TIER_1_MAX}+1st satellite count from the moment it goes up. A tier once reached is kept ({@code tierReached}).
 */
public final class DysonTiers {
    public static final int SWARM_TIER_1_MAX = 50;
    /** Satellites at which the swarm is drawn at full density. */
    public static final int SWARM_FULL = 500;

    /** The owner's numbers (2026-10-29): the lattice appears after 50 trusses, the shell is complete at 2000. The server config overrides both. */
    public static final long DEFAULT_LATTICE_START = 50;
    public static final long DEFAULT_SHELL_TOTAL = 2000;

    /** Sunlight left when the lattice first appears ("about 50% occluded"), and with the swarm at its densest. */
    private static final float LATTICE_SUNLIGHT = 0.5f;
    private static final float DENSE_SWARM_SUNLIGHT = 0.85f;

    private DysonTiers() {}

    /** The highest tier there is. */
    public static final int MAX_TIER = 4;

    /**
     * The sky's tier: what the counts give, never below {@code tierReached} (the highest tier the sphere has ever had). Trusses count toward
     * tiers 3 and 4 only once tier 2 is reached, by satellites now or by any tier reached before.
     */
    public static int tier(long satellites, long trusses, long latticeStart, long shellTotal, int tierReached) {
        int reached = clampTier(tierReached);
        boolean swarmUp = satellites > SWARM_TIER_1_MAX || reached >= 2;
        return Math.max(reached, counted(satellites, trusses, latticeStart, shellTotal, swarmUp));
    }

    public static int clampTier(int tier) {
        return Math.max(0, Math.min(MAX_TIER, tier));
    }

    private static int counted(long satellites, long trusses, long latticeStart, long shellTotal, boolean trussesCount) {
        long start = Math.max(1, latticeStart);
        long total = Math.max(start, shellTotal);
        if (trussesCount && trusses >= total) {
            return 4;
        }
        if (trussesCount && trusses >= start) {
            return 3;
        }
        if (satellites > SWARM_TIER_1_MAX) {
            return 2;
        }
        return satellites > 0 ? 1 : 0;
    }

    /**
     * What a tier asks for, counted in launches: {@code have} of {@code need}, satellites for tiers 1 and 2 and truss modules for 3 and
     * 4. {@code have} never passes {@code need}. For the objective's line and bar, which stood at half from the first launch while they
     * counted tiers (the owner's yes of 2026-11-23, row n1123d-objective-bar-launches). Tiers 3 and 4 ask for tier 2's satellites first
     * while it is not reached, since trusses count only from then on (the owner, 2026-12-06).
     */
    public record Toward(long have, long need, boolean trusses) {
        public float share() {
            return need <= 0 ? 1f : clamp01(have / (float) need);
        }
    }

    /** The launches toward {@code tier} (1 to 4; anything lower asks for nothing), with the sphere's {@code tierReached}. */
    public static Toward toward(int tier, long satellites, long trusses, long latticeStart, long shellTotal, int tierReached) {
        long start = Math.max(1, latticeStart);
        long total = Math.max(start, shellTotal);
        boolean swarmUp = satellites > SWARM_TIER_1_MAX || clampTier(tierReached) >= 2;
        if (tier >= 3 && swarmUp) {
            long need = tier >= 4 ? total : start;
            return new Toward(Math.max(0, Math.min(trusses, need)), need, true);
        }
        long need = tier >= 2 ? SWARM_TIER_1_MAX + 1 : tier == 1 ? 1 : 0;
        return new Toward(Math.max(0, Math.min(satellites, need)), need, false);
    }

    public static float swarmDensity(long satellites) {
        return clamp01(satellites / (float) SWARM_FULL);
    }

    /** Of {@code live} satellites, those that map signals at {@code mappingShare} (0 to 1), rounded down; the rest beam light. */
    public static long mappingSatellites(long live, double mappingShare) {
        if (live <= 0 || !(mappingShare > 0.0)) {
            return 0;
        }
        return Math.min(live, (long) Math.floor(live * Math.min(1.0, mappingShare)));
    }

    /**
     * 0 to 1: how much of the bonus past tier 2 the swarm gives with {@code live} satellites (the owner's answers of 2026-12-06, rows
     * n1206d-swarm-past-51 and n1206f-swarm-bonus-numbers): nothing at {@value #SWARM_TIER_1_MAX}+1 and below, rising evenly with each
     * satellite to all of it at {@value #SWARM_FULL}. Live satellites only, so it falls as they wear out.
     */
    public static float swarmBonus(long live) {
        long first = SWARM_TIER_1_MAX + 1L;
        return live <= first ? 0f : clamp01((live - first) / (float) (SWARM_FULL - first));
    }

    public static float shellProgress(long trusses, long shellTotal) {
        return shellTotal <= 0 ? 0f : clamp01(trusses / (float) shellTotal);
    }

    /**
     * Fraction of the star's light that still arrives, for the sky. Falls from 1 with the swarm, to 0.5 as the lattice
     * starts, and to 0 when the shell is complete. Not used for solar charging yet: the star going dark would also
     * cut off the AI's power, which needs the Dyson power beam first.
     */
    public static float sunlight(int tier, float shellProgress) {
        return switch (tier) {
            case 0, 1 -> 1f;
            case 2 -> DENSE_SWARM_SUNLIGHT;
            case 3 -> LATTICE_SUNLIGHT * (1f - shellProgress);
            default -> 0f;
        };
    }

    private static float clamp01(float value) {
        return Math.max(0f, Math.min(1f, value));
    }
}
