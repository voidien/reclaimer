package com.voidreclaimer.api.milestone;

import com.voidreclaimer.api.dust.DustView;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/**
 * The player state milestone criteria look at. Kept to plain values so criteria stay unit-testable.
 *
 * @param dust         current dust reserve
 * @param collected    dust gathered over the whole game, per kind (clouds and drilling; not gifts or refunds)
 * @param blocksPlaced blocks the player has placed so far (by hand or with the Nanite Swarm)
 * @param dustCapacity storage per dust kind
 * @param dysonTier    current Dyson Sphere skybox tier (0 to 4), the same for every player
 * @param itemsMade    ids of the items the player has held at some point (only those some milestone asks for are recorded)
 * @param dimensionsVisited ids of the dimensions the player has set foot in
 * @param sectorsRestored sectors of ruined Earth restored so far, the same for every player
 * @param shieldUp     whether the Climate Shield is up, the same for every player
 * @param logsDecoded  how many logs of each kind have been decoded, the same for every player
 * @param archiveComplete whether every log there is has been decoded, the same for every player
 * @param reached      ids of the milestones the player has already reached, including any reached earlier in the same check
 * @param dysonTrusses Dyson Shell Truss Modules launched so far, the same for every player (0 in a context made without them)
 * @param dysonLaunched Dyson Swarm satellites launched ever, worn out ones too, the same for every player (0 in a context made without them)
 * @param discovered   ids of the {@code void_reclaimer:discovery_type}s the player has found (none in a context made without them)
 */
public record MilestoneContext(DustView dust, DustView collected, int blocksPlaced, float dustCapacity, int dysonTier,
                               Set<ResourceLocation> itemsMade, Set<ResourceLocation> dimensionsVisited, int sectorsRestored, boolean shieldUp,
                               java.util.Map<ResourceLocation, Integer> logsDecoded, boolean archiveComplete, Set<ResourceLocation> reached,
                               long dysonTrusses, long dysonLaunched, Set<ResourceLocation> discovered) {
    public MilestoneContext {
        itemsMade = Set.copyOf(itemsMade);
        discovered = Set.copyOf(discovered);
        dimensionsVisited = Set.copyOf(dimensionsVisited);
        logsDecoded = java.util.Map.copyOf(logsDecoded);
        reached = Set.copyOf(reached);
    }

    public MilestoneContext(DustView dust, DustView collected, int blocksPlaced, float dustCapacity, int dysonTier,
                            Set<ResourceLocation> itemsMade, Set<ResourceLocation> dimensionsVisited, int sectorsRestored, boolean shieldUp,
                            java.util.Map<ResourceLocation, Integer> logsDecoded, boolean archiveComplete) {
        this(dust, collected, blocksPlaced, dustCapacity, dysonTier, itemsMade, dimensionsVisited, sectorsRestored, shieldUp, logsDecoded, archiveComplete, Set.of());
    }

    /** A context from before truss counts: none launched. */
    public MilestoneContext(DustView dust, DustView collected, int blocksPlaced, float dustCapacity, int dysonTier,
                            Set<ResourceLocation> itemsMade, Set<ResourceLocation> dimensionsVisited, int sectorsRestored, boolean shieldUp,
                            java.util.Map<ResourceLocation, Integer> logsDecoded, boolean archiveComplete, Set<ResourceLocation> reached) {
        this(dust, collected, blocksPlaced, dustCapacity, dysonTier, itemsMade, dimensionsVisited, sectorsRestored, shieldUp, logsDecoded, archiveComplete, reached, 0L, 0L);
    }

    /** A context from before satellite counts: none launched. */
    public MilestoneContext(DustView dust, DustView collected, int blocksPlaced, float dustCapacity, int dysonTier,
                            Set<ResourceLocation> itemsMade, Set<ResourceLocation> dimensionsVisited, int sectorsRestored, boolean shieldUp,
                            java.util.Map<ResourceLocation, Integer> logsDecoded, boolean archiveComplete, Set<ResourceLocation> reached,
                            long dysonTrusses) {
        this(dust, collected, blocksPlaced, dustCapacity, dysonTier, itemsMade, dimensionsVisited, sectorsRestored, shieldUp, logsDecoded, archiveComplete, reached, dysonTrusses, 0L);
    }

    /** A context from before discoveries: none found. */
    public MilestoneContext(DustView dust, DustView collected, int blocksPlaced, float dustCapacity, int dysonTier,
                            Set<ResourceLocation> itemsMade, Set<ResourceLocation> dimensionsVisited, int sectorsRestored, boolean shieldUp,
                            java.util.Map<ResourceLocation, Integer> logsDecoded, boolean archiveComplete, Set<ResourceLocation> reached,
                            long dysonTrusses, long dysonLaunched) {
        this(dust, collected, blocksPlaced, dustCapacity, dysonTier, itemsMade, dimensionsVisited, sectorsRestored, shieldUp, logsDecoded, archiveComplete, reached,
                dysonTrusses, dysonLaunched, Set.of());
    }

    /** The same state with these discovery types found. */
    public MilestoneContext withDiscovered(Set<ResourceLocation> types) {
        return new MilestoneContext(dust, collected, blocksPlaced, dustCapacity, dysonTier, itemsMade, dimensionsVisited, sectorsRestored, shieldUp,
                logsDecoded, archiveComplete, reached, dysonTrusses, dysonLaunched, types);
    }

    /** The same state with these milestones counted as reached. */
    public MilestoneContext withReached(Set<ResourceLocation> milestones) {
        return new MilestoneContext(dust, collected, blocksPlaced, dustCapacity, dysonTier, itemsMade, dimensionsVisited, sectorsRestored, shieldUp,
                logsDecoded, archiveComplete, milestones, dysonTrusses, dysonLaunched, discovered);
    }

    /** The same state with this many Dyson Shell Truss Modules launched. */
    public MilestoneContext withDysonTrusses(long trusses) {
        return new MilestoneContext(dust, collected, blocksPlaced, dustCapacity, dysonTier, itemsMade, dimensionsVisited, sectorsRestored, shieldUp,
                logsDecoded, archiveComplete, reached, trusses, dysonLaunched, discovered);
    }

    /** The same state with this many Dyson Swarm satellites launched ever. */
    public MilestoneContext withDysonLaunched(long launched) {
        return new MilestoneContext(dust, collected, blocksPlaced, dustCapacity, dysonTier, itemsMade, dimensionsVisited, sectorsRestored, shieldUp,
                logsDecoded, archiveComplete, reached, dysonTrusses, launched, discovered);
    }

    public MilestoneContext(DustView dust, DustView collected, int blocksPlaced, float dustCapacity, int dysonTier,
                            Set<ResourceLocation> itemsMade, Set<ResourceLocation> dimensionsVisited, int sectorsRestored, boolean shieldUp) {
        this(dust, collected, blocksPlaced, dustCapacity, dysonTier, itemsMade, dimensionsVisited, sectorsRestored, shieldUp, java.util.Map.of(), false);
    }

    public MilestoneContext(DustView dust, DustView collected, int blocksPlaced, float dustCapacity, int dysonTier,
                            Set<ResourceLocation> itemsMade, Set<ResourceLocation> dimensionsVisited, int sectorsRestored) {
        this(dust, collected, blocksPlaced, dustCapacity, dysonTier, itemsMade, dimensionsVisited, sectorsRestored, false);
    }

    public MilestoneContext(DustView dust, DustView collected, int blocksPlaced, float dustCapacity, int dysonTier,
                            Set<ResourceLocation> itemsMade, Set<ResourceLocation> dimensionsVisited) {
        this(dust, collected, blocksPlaced, dustCapacity, dysonTier, itemsMade, dimensionsVisited, 0);
    }

    public MilestoneContext(DustView dust, DustView collected, int blocksPlaced, float dustCapacity, int dysonTier, Set<ResourceLocation> itemsMade) {
        this(dust, collected, blocksPlaced, dustCapacity, dysonTier, itemsMade, Set.of());
    }

    /** The shorthands below treat everything held as collected, which is what a test of one criterion wants. */
    public static MilestoneContext of(DustView dust) {
        return new MilestoneContext(dust, dust, 0, Float.MAX_VALUE, 0, Set.of());
    }

    public MilestoneContext(DustView dust, int blocksPlaced) {
        this(dust, dust, blocksPlaced, Float.MAX_VALUE, 0, Set.of());
    }

    public MilestoneContext(DustView dust, int blocksPlaced, float dustCapacity) {
        this(dust, dust, blocksPlaced, dustCapacity, 0, Set.of());
    }

    public MilestoneContext(DustView dust, int blocksPlaced, float dustCapacity, int dysonTier) {
        this(dust, dust, blocksPlaced, dustCapacity, dysonTier, Set.of());
    }

    public MilestoneContext(DustView dust, int blocksPlaced, float dustCapacity, int dysonTier, Set<ResourceLocation> itemsMade) {
        this(dust, dust, blocksPlaced, dustCapacity, dysonTier, itemsMade);
    }
}
