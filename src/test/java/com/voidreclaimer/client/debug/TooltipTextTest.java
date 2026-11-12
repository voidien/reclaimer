package com.voidreclaimer.client.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.client.debug.TooltipText.Line;
import java.util.List;
import org.junit.jupiter.api.Test;

class TooltipTextTest {
    @Test
    void linesAreNumberedWithBlanksAndColoursSaid() {
        assertEquals(List.of("Tooltip of void_reclaimer:tank: 3 lines", "1: Tank", "2: (blank)", "3: 40 of 100 dust [yellow]"),
                TooltipText.lines("void_reclaimer:tank", List.of(new Line("Tank", ""), new Line("", ""), new Line("40 of 100 dust", "yellow"))));
    }

    @Test
    void oneLineIsALine() {
        assertEquals(List.of("Tooltip of minecraft:stick: 1 line", "1: Stick"),
                TooltipText.lines("minecraft:stick", List.of(new Line("Stick", ""))));
    }
}
