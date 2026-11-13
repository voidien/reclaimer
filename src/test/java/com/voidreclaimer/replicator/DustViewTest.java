package com.voidreclaimer.replicator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.dust.DustView;
import com.voidreclaimer.api.milestone.MilestoneContext;
import com.voidreclaimer.api.milestone.MilestoneCriterion;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.dust.DustKinds;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/**
 * A milestone criterion reads dust through {@link DustView} alone (i189), so an addon's own view, which is no {@code DustData}, is what
 * it asks. This view says a different thing with each method and nothing with {@code amounts()}: a criterion that reads another method
 * than it should, or builds a number from the amounts, gets a wrong one.
 */
class DustViewTest {
    private static final ResourceLocation KIND = DustKinds.METALLIC;

    private static final DustView ODD = new DustView() {
        @Override
        public float get(ResourceLocation kind) {
            return 3f;
        }

        @Override
        public float most() {
            return 9f;
        }

        @Override
        public float total() {
            return 12f;
        }

        @Override
        public int kindsHeld() {
            return 4;
        }

        @Override
        public boolean anyKindFull(float capacity) {
            return capacity <= 50f;
        }

        @Override
        public Map<ResourceLocation, Float> amounts() {
            return Map.of();
        }
    };

    private static MilestoneContext context(DustView held, DustView gathered, float capacity) {
        return new MilestoneContext(held, gathered, 0, capacity, 0, Set.of());
    }

    @Test
    void gatheredDustIsReadThroughTheViewsOwnMethods() {
        MilestoneContext context = context(DustData.EMPTY, ODD, Float.MAX_VALUE);
        assertTrue(new MilestoneCriteria.DustCollected(Optional.of(KIND), 3f).isReached(context), "one kind: get");
        assertFalse(new MilestoneCriteria.DustCollected(Optional.of(KIND), 3.5f).isReached(context), "one kind: get");
        assertTrue(new MilestoneCriteria.DustCollected(Optional.empty(), 9f, true).isReached(context), "of one kind: most");
        assertFalse(new MilestoneCriteria.DustCollected(Optional.empty(), 9.5f, true).isReached(context), "of one kind: most");
        assertTrue(new MilestoneCriteria.DustCollected(Optional.empty(), 12f).isReached(context), "all kinds: total");
        assertFalse(new MilestoneCriteria.DustCollected(Optional.empty(), 12.5f).isReached(context), "all kinds: total");
        assertTrue(new MilestoneCriteria.DustKindsHeld(4).isReached(context), "kinds held");
        assertFalse(new MilestoneCriteria.DustKindsHeld(5).isReached(context), "kinds held");
    }

    @Test
    void theReserveIsReadThroughTheViewsOwnMethods() {
        assertTrue(new MilestoneCriteria.DustFull(Optional.empty()).isReached(context(ODD, DustData.EMPTY, 50f)), "any kind: anyKindFull");
        assertFalse(new MilestoneCriteria.DustFull(Optional.empty()).isReached(context(ODD, DustData.EMPTY, 60f)), "any kind: anyKindFull");
        assertTrue(new MilestoneCriteria.DustFull(Optional.of(KIND)).isReached(context(ODD, DustData.EMPTY, 3f)), "one kind: get");
        assertFalse(new MilestoneCriteria.DustFull(Optional.of(KIND)).isReached(context(ODD, DustData.EMPTY, 50f)), "one kind: get");
        assertFalse(new MilestoneCriteria.DustFull(Optional.of(KIND)).isReached(context(ODD, DustData.EMPTY, 6f)), "one kind: get, not most");
    }

    private static final MilestoneProgress.Names NAMES = new MilestoneProgress.Names() {
        @Override
        public Component dustKind(ResourceLocation kind) {
            return Component.literal(kind.toString());
        }

        @Override
        public Component item(ResourceLocation item) {
            return Component.literal(item.toString());
        }

        @Override
        public Component dimension(ResourceLocation dimension) {
            return Component.literal(dimension.toString());
        }
    };

    private static float share(MilestoneCriterion criterion, MilestoneContext context) {
        return MilestoneProgress.share(MilestoneProgress.parts(criterion, context, NAMES));
    }

    private static String why(MilestoneCriterion criterion, MilestoneContext context) {
        return MilestoneWhy.explain(criterion, context).get(0);
    }

    @Test
    void theProgressBarReadsTheViewsOwnMethods() {
        MilestoneContext gathered = context(DustData.EMPTY, ODD, Float.MAX_VALUE);
        assertEquals(0.5f, share(new MilestoneCriteria.DustCollected(Optional.of(KIND), 6f), gathered), 1e-6f, "one kind: get 3 of 6");
        assertEquals(0.5f, share(new MilestoneCriteria.DustCollected(Optional.empty(), 18f, true), gathered), 1e-6f, "of one kind: most 9 of 18");
        assertEquals(0.5f, share(new MilestoneCriteria.DustCollected(Optional.empty(), 24f), gathered), 1e-6f, "all kinds: total 12 of 24");
        assertEquals(0.5f, share(new MilestoneCriteria.DustKindsHeld(8), gathered), 1e-6f, "kinds held 4 of 8");
        assertEquals(0.5f, share(new MilestoneCriteria.DustFull(Optional.empty()), context(ODD, DustData.EMPTY, 18f)), 1e-6f, "any kind: most 9 of 18");
        assertEquals(0.5f, share(new MilestoneCriteria.DustFull(Optional.of(KIND)), context(ODD, DustData.EMPTY, 6f)), 1e-6f, "one kind: get 3 of 6");
    }

    @Test
    void theDebugTextReadsTheViewsOwnMethods() {
        MilestoneContext gathered = context(DustData.EMPTY, ODD, Float.MAX_VALUE);
        assertTrue(why(new MilestoneCriteria.DustCollected(Optional.of(KIND), 6f), gathered).endsWith(": 3/6"), "one kind: get");
        assertTrue(why(new MilestoneCriteria.DustCollected(Optional.empty(), 18f, true), gathered).endsWith(": 9/18"), "of one kind: most");
        assertTrue(why(new MilestoneCriteria.DustCollected(Optional.empty(), 24f), gathered).endsWith(": 12/24"), "all kinds: total");
        assertTrue(why(new MilestoneCriteria.DustKindsHeld(8), gathered).endsWith(": 4/8"), "kinds held");
        assertTrue(why(new MilestoneCriteria.DustFull(Optional.empty()), context(ODD, DustData.EMPTY, 18f)).endsWith(": 9/18"), "any kind: most");
        assertTrue(why(new MilestoneCriteria.DustFull(Optional.of(KIND)), context(ODD, DustData.EMPTY, 6f)).endsWith(": 3/6"), "one kind: get");
    }

    @Test
    void aContextKeepsTheViewsItWasGiven() {
        MilestoneContext context = context(ODD, DustData.of(1, 0, 0, 0), 100f);
        assertSame(ODD, context.dust());
        assertEquals(DustData.of(1, 0, 0, 0), context.collected());
        assertSame(ODD, context.withReached(Set.of()).dust(), "a copy with milestones reached keeps the view");
    }

    @Test
    void theGamesDustIsAViewThatAgreesWithItself() {
        DustView view = DustData.of(5, 2, 0, 1);
        assertEquals(5f, view.get(DustKinds.METALLIC), 1e-6f);
        assertEquals(0f, view.get(DustKinds.ICE), 1e-6f, "a kind with none reads 0");
        assertEquals(5f, view.most(), 1e-6f);
        assertEquals(8f, view.total(), 1e-6f);
        assertEquals(3, view.kindsHeld(), "a kind with none is not held");
        assertTrue(view.anyKindFull(5f));
        assertFalse(view.anyKindFull(6f));
        assertEquals(Map.of(DustKinds.METALLIC, 5f, DustKinds.SILICATE, 2f, DustKinds.CARBON, 1f), view.amounts());
        assertThrows(UnsupportedOperationException.class, () -> view.amounts().put(KIND, 1f), "the amounts are read-only");
    }
}
