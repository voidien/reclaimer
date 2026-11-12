package com.voidreclaimer.client.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.client.debug.LayerCensus.Seen;
import java.util.List;
import org.junit.jupiter.api.Test;

class LayerCensusTest {
    @Test
    void layersAreNumberedInOrderWithTheHiddenOnesSaid() {
        assertEquals(List.of("3 HUD layers, 1 hidden", "1: minecraft:hotbar", "2: create:goggle_info (hidden)", "3: void_reclaimer:boot"),
                LayerCensus.lines(List.of(new Seen("minecraft:hotbar", false), new Seen("create:goggle_info", true),
                        new Seen("void_reclaimer:boot", false))));
    }

    @Test
    void noLayersIsOnlyTheHeading() {
        assertEquals(List.of("0 HUD layers, 0 hidden"), LayerCensus.lines(List.of()));
    }
}
