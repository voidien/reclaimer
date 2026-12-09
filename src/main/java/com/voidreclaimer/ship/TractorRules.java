package com.voidreclaimer.ship;

import com.voidreclaimer.api.body.SizeClass;
import java.util.Collection;

/** The Tractor Beam's rules that need no level: how heavy a vessel a body of a size class may drag. */
public final class TractorRules {
    private TractorRules() {}

    /**
     * The heaviest vessel a body of size class {@code own} drags: its own {@code tractor_most_mass}; else that of the biggest class below
     * or beside it in rank that sets one (the largest such, if two of a rank do); else {@code fallback}, the config {@code tractorMostMass}.
     * So a datapack class with no number drags as much as the class it grew from.
     */
    public static double mostMass(SizeClass own, Collection<SizeClass> all, double fallback) {
        if (own.tractorMostMass().isPresent()) {
            return own.tractorMostMass().get();
        }
        int bestRank = Integer.MIN_VALUE;
        double best = fallback;
        for (SizeClass other : all) {
            if (other.tractorMostMass().isEmpty() || other.rank() > own.rank()) {
                continue;
            }
            double mass = other.tractorMostMass().get();
            if (other.rank() > bestRank || other.rank() == bestRank && mass > best) {
                bestRank = other.rank();
                best = mass;
            }
        }
        return best;
    }
}
