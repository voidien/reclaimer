package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class MilestoneTabStartTest {
    @Test
    void aWideTreeOpensWithItsRootAtTheLeft() {
        // A trunk 20 milestones long: 20 widgets of 28, the root at x 0.
        assertEquals(0, MilestoneTabStart.scrollX(0, 0, 20 * 28), 1e-9);
        // A root further in still lands at the left edge, but never past the tree's far end.
        assertEquals(-56, MilestoneTabStart.scrollX(56, 0, 20 * 28), 1e-9);
        assertEquals(-(20 * 28 - MilestoneTabStart.VIEW_WIDTH), MilestoneTabStart.scrollX(19 * 28, 0, 20 * 28), 1e-9);
    }

    @Test
    void aTallTreeOpensWithItsRootHalfwayDown() {
        double scroll = MilestoneTabStart.scrollY(135, 0, 300);
        assertEquals(MilestoneTabStart.VIEW_HEIGHT / 2, scroll + 135 + MilestoneTabStart.WIDGET_HEIGHT / 2, 1e-9, "root's middle at the view's middle");
        assertEquals(0, MilestoneTabStart.scrollY(0, 0, 300), 1e-9, "a root at the top stays at the top, not pulled past it");
    }

    @Test
    void aTreeThatFitsIsCentredAsVanillaDoes() {
        assertEquals(117 - (100 + 0) / 2, MilestoneTabStart.scrollX(0, 0, 100), 1e-9);
        assertEquals(56 - (81 + 0) / 2, MilestoneTabStart.scrollY(0, 0, 81), 1e-9);
    }
}
