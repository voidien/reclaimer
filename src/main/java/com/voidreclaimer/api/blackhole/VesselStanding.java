package com.voidreclaimer.api.blackhole;

import com.voidreclaimer.blackhole.BlackHoleOrbits;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

/**
 * Where a vessel stands round the black hole whose pull reaches it (black holes Phase 5): in orbit, held still by its Station Anchor, or
 * neither, as the server judges it once a second with a few seconds' patience (an orbit counts after it has held for
 * {@code blackHoles.orbitEnterSeconds} and stops after {@code orbitLeaveSeconds} out of it, or at once when its closest pass dips under
 * the edge). This is the contract Phase 6's Matter Extractor, and an addon, read: never the orbit's own numbers. Not saved: after a load a
 * vessel is judged again from its live speed. Read on the server thread only (a CC: Tweaked peripheral method that reads it is
 * {@code mainThread = true}).
 *
 * @param standing where it stands
 * @param kind     the black hole's kind (a {@code void_reclaimer:black_hole_kind} id)
 * @param depth    how far out it was at the last look, in the black hole's edge radii (r)
 * @param hole     which black hole it is round (black holes Phase 6): that black hole's own key, the same for every vessel round it in
 *                 this level and different for any other, so two of one kind are told apart (a Matter Extractor's yield is shared
 *                 among those working the same one). Read it as a name, not a place; {@link #NO_HOLE} from the older three-part form
 */
public record VesselStanding(Standing standing, ResourceLocation kind, double depth, long hole) {
    /** The key of no black hole, which a standing made with the older three-part form names: no black hole's key is this. */
    public static final long NO_HOLE = Long.MIN_VALUE;

    /** A standing that names no one black hole ({@link #NO_HOLE}): the form a standing had before {@code hole} came. */
    public VesselStanding(Standing standing, ResourceLocation kind, double depth) {
        this(standing, kind, depth, NO_HOLE);
    }

    /**
     * In none of these, in orbit, or held still by a Station Anchor aboard. A fixed set: the standings the owner's answers name (an orbit,
     * or a station an Anchor holds; 2026-11-08 and n1129d-bh5-who-counts).
     */
    public enum Standing {
        NONE, ORBIT, HELD
    }

    /**
     * {@code ship}'s standing (by Sable's id) in {@code level}, as last judged. Empty while no black hole's pull reaches it, while it is not
     * loaded, always while {@code blackHoles.enabled} is off, and until its first judged look: the look that first sees a vessel (just
     * loaded or built, or come into a reach) only notes it, so a new vessel is empty for 20 to 39 ticks, and one round another black hole
     * than at the last look is empty for one look. A vessel unloaded or removed keeps its last standing until the next look, up to 19 ticks.
     */
    public static Optional<VesselStanding> of(ServerLevel level, UUID ship) {
        return BlackHoleOrbits.standing(level, ship);
    }
}
