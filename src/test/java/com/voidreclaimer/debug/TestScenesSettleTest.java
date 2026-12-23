package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

/** Which test scenes take their old ships away and are built after the ships settle (idea t1122b-scene-rebuild-settle). */
class TestScenesSettleTest {
    @Test
    void theScenesThatReplaceShipsAreTheOnesWithShipsOfTheirOwnNameAndWaitTheRingsSettle() {
        assertEquals(RingScene.SETTLE_TICKS, TestScenes.SETTLE_TICKS, "one settle for every scene");
        assertEquals("Heavy ", TestScenes.replacedShipsPrefix(TestScenes.Scene.HEAVY));
        assertEquals("Frames ", TestScenes.replacedShipsPrefix(TestScenes.Scene.FRAMES));
        assertEquals("Orbit Test ", TestScenes.replacedShipsPrefix(TestScenes.Scene.ORBIT));
        assertEquals("Boots ", TestScenes.replacedShipsPrefix(TestScenes.Scene.BOOTS));
        assertEquals("Portal ", TestScenes.replacedShipsPrefix(TestScenes.Scene.PORTAL));
        assertEquals("Portal ", TestScenes.replacedShipsPrefix(TestScenes.Scene.PORTAL_LOOSE));
        assertEquals("Balance ", TestScenes.replacedShipsPrefix(TestScenes.Scene.BALANCE));
        assertEquals("Mk II ", TestScenes.replacedShipsPrefix(TestScenes.Scene.MK2));
        assertEquals("Flyer portal ", TestScenes.replacedShipsPrefix(TestScenes.Scene.PORTAL_FLYER));
        assertEquals("Ship Rock ", TestScenes.replacedShipsPrefix(TestScenes.Scene.SHIP_ROCK));
        assertEquals("Perf hatches: ", TestScenes.replacedShipsPrefix(TestScenes.Scene.PERF_HATCHES));
        assertEquals("Perf holo: ", TestScenes.replacedShipsPrefix(TestScenes.Scene.PERF_HOLO));
        assertEquals("Perf items: ", TestScenes.replacedShipsPrefix(TestScenes.Scene.PERF_ITEMS));
        assertEquals("Perf bodies: ", TestScenes.replacedShipsPrefix(TestScenes.Scene.PERF_BODIES));
        assertEquals("Perf all: ", TestScenes.replacedShipsPrefix(TestScenes.Scene.PERF_ALL));
        assertEquals("Perf collide: ", TestScenes.replacedShipsPrefix(TestScenes.Scene.PERF_COLLIDE));
        assertEquals("Perf flyby: ", TestScenes.replacedShipsPrefix(TestScenes.Scene.PERF_FLYBY));
        assertEquals("Perf cameras: ", TestScenes.replacedShipsPrefix(TestScenes.Scene.PERF_CAMERAS));
    }

    @Test
    void theOtherScenesWaitForTheirOwnShipsOrHaveNoneToTake() {
        for (TestScenes.Scene other : TestScenes.Scene.values()) {
            switch (other) {
                case HEAVY, FRAMES, ORBIT, BOOTS, PORTAL, PORTAL_LOOSE, BALANCE, MK2, PORTAL_FLYER, SHIP_ROCK, PERF_HATCHES, PERF_HOLO, PERF_ITEMS, PERF_BODIES, PERF_ALL, PERF_COLLIDE, PERF_FLYBY, PERF_CAMERAS -> { }
                default -> assertNull(TestScenes.replacedShipsPrefix(other), other + " waits for its own ships or has none to take: the ring builds after its own settle, the ship scene leaves its old ships");
            }
        }
    }
}
