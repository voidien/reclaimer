package com.voidreclaimer.replicator;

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
    private static final MilestoneProgress.Names NAMES = new MilestoneProgress.Names() {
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
}
