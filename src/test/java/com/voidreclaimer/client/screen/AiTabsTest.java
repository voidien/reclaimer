package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AiTabsTest {
    /** Both AI screens are 320 wide, with 6 px inside the frame on each side. */
    private static final int PANEL = 320;

    @Test
    void theBarFitsBesideTheLowPowerWarning() {
        // The warning ("PAUSED: low power", about 90 px) sits right of the bar in the same row.
        assertTrue(AiTabs.end() + 4 + 90 <= PANEL - 8, "bar ends at " + AiTabs.end());
    }

    @Test
    void theTabsSitInOrderWithoutTouching() {
        for (int i = 1; i < AiTabs.WIDTHS.length; i++) {
            assertEquals(AiTabs.x(i - 1) + AiTabs.WIDTHS[i - 1] + AiTabs.GAP, AiTabs.x(i));
        }
        assertEquals(6, AiTabs.x(AiTabs.INVENTORY), "the bar starts where the panel's content does");
    }

    @Test
    void chipsShareTheRowWhenADatapackAddsMany() {
        int room = PANEL - 12;
        assertEquals(AiTabs.CHIP_MOST, AiTabs.chipWidth(5, room), "the five built-in categories at their widest");
        for (int count = 1; count <= 20; count++) {
            int width = AiTabs.chipWidth(count, room);
            assertTrue(count * width + (count - 1) * AiTabs.GAP <= room, count + " chips of " + width + " overflow");
        }
    }
    @Test
    void kOpensTheTabLastClosedOnAndIgnoresNoTab() {
        AiTabs.closedOn(AiTabs.CODEX);
        assertEquals(AiTabs.CODEX, AiTabs.last());
        AiTabs.closedOn(AiTabs.INVENTORY);
        assertEquals(AiTabs.INVENTORY, AiTabs.last());
        AiTabs.closedOn(AiTabs.BODY);
        AiTabs.closedOn(-1);
        AiTabs.closedOn(AiTabs.CODEX + 1);
        assertEquals(AiTabs.BODY, AiTabs.last(), "a tab that isn't one is not remembered");
        AiTabs.closedOn(AiTabs.INVENTORY);
    }

    @Test
    void aTabsKeyClosesFromItsOwnTabAndOpensFromAnother() {
        for (int key = AiTabs.INVENTORY; key <= AiTabs.CODEX; key++) {
            for (int open = AiTabs.INVENTORY; open <= AiTabs.CODEX; open++) {
                assertEquals(key == open, AiTabs.closes(key, open), "key " + key + " on tab " + open);
            }
        }
        assertFalse(AiTabs.closes(AiTabs.BODY, AiTabs.REPLICATOR));
    }

    @Test
    void eachTabRoutesToItsOwnTarget() {
        assertEquals(AiTabs.Target.INVENTORY, AiTabs.route(AiTabs.INVENTORY));
        assertEquals(AiTabs.Target.REPLICATOR, AiTabs.route(AiTabs.REPLICATOR));
        assertEquals(AiTabs.Target.BODY, AiTabs.route(AiTabs.BODY));
        assertEquals(AiTabs.Target.CODEX, AiTabs.route(AiTabs.CODEX));
    }

    @Test
    void aNumberThatIsNoTabThrowsInsteadOfOpeningTheReplicator() {
        assertThrows(IllegalArgumentException.class, () -> AiTabs.route(-1));
        assertThrows(IllegalArgumentException.class, () -> AiTabs.route(AiTabs.CODEX + 1));
    }

    @Test
    void eachReplicatorTabStartsTheReplicatorsScreenOnItself() {
        assertEquals(ReplicatorScreen.Start.RECIPES, AiTabs.route(AiTabs.REPLICATOR).start());
        assertEquals(ReplicatorScreen.Start.BODY, AiTabs.route(AiTabs.BODY).start());
        assertEquals(ReplicatorScreen.Start.CODEX, AiTabs.route(AiTabs.CODEX).start());
        assertThrows(IllegalStateException.class, () -> AiTabs.route(AiTabs.INVENTORY).start(), "the Inventory is no Replicator tab");
    }
}
