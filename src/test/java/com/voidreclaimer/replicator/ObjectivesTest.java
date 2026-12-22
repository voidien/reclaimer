package com.voidreclaimer.replicator;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.milestone.Milestone;
import com.voidreclaimer.api.milestone.MilestoneContext;
import com.voidreclaimer.dust.DustData;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class ObjectivesTest {
    static final MilestoneProgress.Names NAMES = new MilestoneProgress.Names() {
        @Override
        public Component dustKind(ResourceLocation kind) {
            return Component.literal(kind.getPath());
        }

        @Override
        public Component item(ResourceLocation item) {
            return Component.literal(item.getPath());
        }

        @Override
        public Component dimension(ResourceLocation dimension) {
            return Component.literal(dimension.getPath());
        }
    };

    private static ResourceKey<Milestone> key(String name) {
        return ResourceKey.create(com.voidreclaimer.api.VoidReclaimerRegistries.MILESTONE, VoidReclaimer.id(name));
    }

    private static Milestones.Entry entry(String name, int order, com.voidreclaimer.api.milestone.MilestoneCriterion criterion) {
        return new Milestones.Entry(key(name), new Milestone(criterion, order));
    }

    private static MilestoneContext context(DustData collected, int blocks, Set<ResourceLocation> made, Set<ResourceLocation> reached) {
        return new MilestoneContext(DustData.EMPTY, collected, blocks, 100f, 0, made, Set.of(), 0, false, Map.of(), false, reached);
    }

    private static String key(Component line) {
        return ((TranslatableContents) line.getContents()).getKey();
    }

    private static Object[] args(Component line) {
        return ((TranslatableContents) line.getContents()).getArgs();
    }

    private static final MilestoneCriteria.DustCollected TWO_HUNDRED = new MilestoneCriteria.DustCollected(Optional.empty(), 200f, true);

    @Test
    void dustReadsAsItsNumbersAndShare() {
        var parts = MilestoneProgress.parts(TWO_HUNDRED, context(DustData.of(143, 20, 0, 0), 0, Set.of(), Set.of()), NAMES);
        assertEquals(1, parts.size());
        assertEquals(143f / 200f, parts.get(0).share(), 1e-4f);
        assertEquals("objective.void_reclaimer.dust_one_kind", key(parts.get(0).line()));
        assertEquals(143, args(parts.get(0).line())[0]);
        assertEquals(200, args(parts.get(0).line())[1]);
    }

    @Test
    void oneKindOfDustReadsInTheSingular() {
        // First Dust, the first objective a new player sees, read "0 of 1 kinds of dust" (2026-11-21).
        var one = MilestoneProgress.parts(new MilestoneCriteria.DustKindsHeld(1), context(DustData.EMPTY, 0, Set.of(), Set.of()), NAMES);
        assertEquals("objective.void_reclaimer.dust_kinds_one", key(one.get(0).line()));
        assertEquals(0, args(one.get(0).line())[0]);
        var two = MilestoneProgress.parts(new MilestoneCriteria.DustKindsHeld(2), context(DustData.of(5, 0, 0, 0), 0, Set.of(), Set.of()), NAMES);
        assertEquals("objective.void_reclaimer.dust_kinds", key(two.get(0).line()));
        assertEquals(1, args(two.get(0).line())[0]);
    }

    @Test
    void allOfAveragesItsPartsAndShowsTheFirstNotMet() {
        ResourceLocation core = VoidReclaimer.id("backup_core");
        var structure = new MilestoneCriteria.AllOf(List.of(new MilestoneCriteria.ItemsMade(List.of(core)), new MilestoneCriteria.BlocksPlaced(10)));
        var parts = MilestoneProgress.parts(structure, context(DustData.EMPTY, 3, Set.of(core), Set.of()), NAMES);
        assertEquals(2, parts.size());
        assertEquals((1f + 0.3f) / 2f, MilestoneProgress.share(parts), 1e-4f);
        assertEquals("objective.void_reclaimer.blocks", key(MilestoneProgress.line(parts)), "the line shows the part still to do");
    }

    @Test
    void itemsNameTheNextOneToMake() {
        ResourceLocation a = VoidReclaimer.id("a");
        ResourceLocation b = VoidReclaimer.id("b");
        var parts = MilestoneProgress.parts(new MilestoneCriteria.ItemsMade(List.of(a, b)), context(DustData.EMPTY, 0, Set.of(a), Set.of()), NAMES);
        assertEquals("objective.void_reclaimer.items_next", key(parts.get(0).line()));
        assertEquals(1, args(parts.get(0).line())[0]);
        assertEquals("b", ((Component) args(parts.get(0).line())[2]).getString());
    }

    @Test
    void theNextThreeAreUnreachedGoalsWhosePrerequisitesAreMet() {
        ResourceLocation first = VoidReclaimer.id("first");
        List<Milestones.Entry> ordered = List.of(
                entry("first", 1, new MilestoneCriteria.BlocksPlaced(1)),
                entry("second", 2, new MilestoneCriteria.BlocksPlaced(5)),
                entry("after_second", 3, new MilestoneCriteria.AllOf(List.of(new MilestoneCriteria.MilestoneReached(VoidReclaimer.id("second")),
                        new MilestoneCriteria.BlocksPlaced(50)))),
                entry("taught", 4, new MilestoneCriteria.Taught(Optional.empty(), 1)),
                entry("third", 5, TWO_HUNDRED),
                entry("fourth", 6, new MilestoneCriteria.DustKindsHeld(3)),
                entry("fifth", 7, new MilestoneCriteria.BlocksPlaced(80)));
        var next = Objectives.next(ordered, context(DustData.EMPTY, 2, Set.of(), Set.of(first)), NAMES, Objectives.SHOWN);
        assertEquals(List.of("second", "third", "fourth"), next.stream().map(o -> o.key().location().getPath()).toList(),
                "first is reached, after_second waits on second, taught is a discovery");
        assertTrue(next.get(0).share() > 0f && next.get(0).share() < 1f);
    }

    @Test
    void builtInMilestonesFollowTheOrderOfPlay() {
        // docs/progression.md, "The order of play": two kinds come before the core that takes all four, and the Dyson tiers between
        // Starship and Earth, so the Objectives panel reads in the order a player meets them.
        List<ResourceKey<Milestone>> play = List.of(Milestones.AWAKENING, Milestones.FIRST_DUST, Milestones.DIVERSIFIED, Milestones.FIRST_STRUCTURE,
                Milestones.EXPANSION, Milestones.STARSHIP, Milestones.DYSON_TIER_1, Milestones.DYSON_TIER_2, Milestones.EARTHFALL,
                Milestones.DYSON_TIER_3, Milestones.RESTORATION, Milestones.CLIMATE_SHIELD);
        for (int i = 1; i < play.size(); i++) {
            assertTrue(Milestones.BUILTIN.get(play.get(i - 1)).order() < Milestones.BUILTIN.get(play.get(i)).order(),
                    play.get(i - 1).location() + " before " + play.get(i).location());
        }
    }

    private static MilestoneContext atTier(int tier) {
        return new MilestoneContext(DustData.EMPTY, DustData.EMPTY, 0, 100f, tier, Set.of(), Set.of(), 0, false, Map.of(), false, Set.of());
    }

    @Test
    void aDysonTierCountsLaunchesWhenTheSpheresCountsAreKnown() {
        var sphere = new com.voidreclaimer.dyson.DysonSphereData(1, 0, 50, 2000);
        var two = MilestoneProgress.parts(new MilestoneCriteria.DysonTier(2), atTier(1), NAMES, sphere);
        assertEquals("objective.void_reclaimer.dyson_satellites", key(two.get(0).line()));
        assertArrayEquals(new Object[] {1, 2, 1L, 51L}, args(two.get(0).line()), "1 / 51 satellites (tier 2)");
        assertEquals(1f / 51f, MilestoneProgress.share(two), 1.0e-6f, "the bar is the launches', not half");

        var one = MilestoneProgress.parts(new MilestoneCriteria.DysonTier(1), atTier(0), NAMES, new com.voidreclaimer.dyson.DysonSphereData(0, 0, 50, 2000));
        assertEquals("objective.void_reclaimer.dyson_satellite", key(one.get(0).line()), "one satellite is not 'satellites'");
        assertArrayEquals(new Object[] {0, 1, 0L, 1L}, args(one.get(0).line()));

        var three = MilestoneProgress.parts(new MilestoneCriteria.DysonTier(3), atTier(2), NAMES, new com.voidreclaimer.dyson.DysonSphereData(51, 12, 50, 2000));
        assertEquals("objective.void_reclaimer.dyson_trusses", key(three.get(0).line()));
        assertArrayEquals(new Object[] {2, 3, 12L, 50L}, args(three.get(0).line()), "12 / 50 truss modules (tier 3)");
        assertEquals(12f / 50f, MilestoneProgress.share(three), 1.0e-6f);

        // Trusses count only once tier 2 is reached, so tier 3 asks for its satellites first (the owner, 2026-12-06).
        var early = MilestoneProgress.parts(new MilestoneCriteria.DysonTier(3), atTier(1), NAMES, new com.voidreclaimer.dyson.DysonSphereData(10, 60, 50, 2000));
        assertEquals("objective.void_reclaimer.dyson_satellites", key(early.get(0).line()), "tier 3 before tier 2 asks for trusses");
        assertArrayEquals(new Object[] {1, 3, 10L, 51L}, args(early.get(0).line()));
        assertEquals(10f / 51f, MilestoneProgress.share(early), 1.0e-6f);
    }

    @Test
    void aDysonTierAlreadyReachedIsAllOfItHoweverItWasReached() {
        // Trusses take over from satellites: tier 3, held by the tier reached with no satellite up now, has reached tier 1 all the same.
        var one = MilestoneProgress.parts(new MilestoneCriteria.DysonTier(1), atTier(3), NAMES, new com.voidreclaimer.dyson.DysonSphereData(0, 60, 50, 2000, 3));
        assertEquals(1f, MilestoneProgress.share(one), 0f);
        assertArrayEquals(new Object[] {1, 1, 1L, 1L}, args(one.get(0).line()));
    }

    @Test
    void aDysonTierWithNoCountsStillCountsTiers() {
        var two = MilestoneProgress.parts(new MilestoneCriteria.DysonTier(2), atTier(1), NAMES);
        assertEquals("objective.void_reclaimer.dyson", key(two.get(0).line()));
        assertEquals(0.5f, MilestoneProgress.share(two), 1.0e-6f);
    }

    @Test
    void afterStarshipTheObjectivesAreTheFirstTwoDysonTiersThenEarth() {
        List<Milestones.Entry> ordered = Milestones.BUILTIN.entrySet().stream().map(e -> new Milestones.Entry(e.getKey(), e.getValue()))
                .sorted(java.util.Comparator.comparingInt((Milestones.Entry e) -> e.milestone().order())).toList();
        Set<ResourceLocation> reached = java.util.stream.Stream.of(Milestones.AWAKENING, Milestones.FIRST_DUST, Milestones.DIVERSIFIED,
                Milestones.FIRST_STRUCTURE, Milestones.EXPANSION, Milestones.STARSHIP).map(ResourceKey::location).collect(java.util.stream.Collectors.toSet());
        var next = Objectives.next(ordered, context(DustData.EMPTY, 0, Set.of(), reached), NAMES, Objectives.SHOWN);
        assertEquals(List.of(Milestones.DYSON_TIER_1, Milestones.DYSON_TIER_2, Milestones.EARTHFALL), next.stream().map(Objectives.Objective::key).toList());
    }

    @Test
    void afterDysonTierTwoTheSwarmLogWaitsBehindEarthAndTheMonolith() {
        // The owner's answer of 2026-12-21 (row n1220d-objective-order): at order 56 "A Hundred Sails" was the pinned objective from
        // tier 2 through Earthfall and First Green (the 12-20 playthrough, items 87 and 101), so it never pointed at the portal.
        List<Milestones.Entry> ordered = Milestones.BUILTIN.entrySet().stream().map(e -> new Milestones.Entry(e.getKey(), e.getValue()))
                .sorted(java.util.Comparator.comparingInt((Milestones.Entry e) -> e.milestone().order())).toList();
        Set<ResourceLocation> reached = java.util.stream.Stream.of(Milestones.AWAKENING, Milestones.FIRST_DUST, Milestones.DIVERSIFIED,
                Milestones.FIRST_STRUCTURE, Milestones.EXPANSION, Milestones.STARSHIP, Milestones.DYSON_TIER_1, Milestones.DYSON_TIER_2)
                .map(ResourceKey::location).collect(java.util.stream.Collectors.toSet());
        var next = Objectives.next(ordered, context(DustData.EMPTY, 0, Set.of(), reached), NAMES, Objectives.SHOWN).stream().map(Objectives.Objective::key).toList();
        assertTrue(next.contains(Milestones.EARTHFALL), "Earthfall is an objective after tier 2: " + next);
        assertTrue(!next.contains(Milestones.SWARM_100), "the 100 log is not an objective right after tier 2: " + next);
        for (ResourceKey<Milestone> log : List.of(Milestones.SWARM_100, Milestones.SWARM_250)) {
            assertTrue(Milestones.BUILTIN.get(log).order() > Milestones.BUILTIN.get(Milestones.MONOLITH_RISEN).order(), log.location() + " after Standing");
            assertTrue(Milestones.BUILTIN.get(log).order() < Milestones.BUILTIN.get(Milestones.RESTORATION).order(), log.location() + " before Restoration");
        }
    }

    @Test
    void expansionIsNoObjectiveBeforeTheFirstBase() {
        // The owner's answer of 2026-12-22: Expansion waits for First Structure, so the panel names the base and not the 200 dust.
        List<Milestones.Entry> ordered = Milestones.BUILTIN.entrySet().stream().map(e -> new Milestones.Entry(e.getKey(), e.getValue()))
                .sorted(java.util.Comparator.comparingInt((Milestones.Entry e) -> e.milestone().order())).toList();
        Set<ResourceLocation> early = java.util.stream.Stream.of(Milestones.AWAKENING, Milestones.FIRST_DUST, Milestones.DIVERSIFIED)
                .map(ResourceKey::location).collect(java.util.stream.Collectors.toSet());
        var before = Objectives.next(ordered, context(DustData.EMPTY, 0, Set.of(), early), NAMES, Objectives.SHOWN).stream().map(Objectives.Objective::key).toList();
        assertTrue(before.contains(Milestones.FIRST_STRUCTURE) && !before.contains(Milestones.EXPANSION), "before the first base: " + before);
        early.add(Milestones.FIRST_STRUCTURE.location());
        var after = Objectives.next(ordered, context(DustData.EMPTY, 0, Set.of(), early), NAMES, Objectives.SHOWN).stream().map(Objectives.Objective::key).toList();
        assertTrue(after.contains(Milestones.EXPANSION), "after the first base: " + after);
    }
}
