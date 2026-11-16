package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.debug.PropulsionReadout.Row;
import com.voidreclaimer.debug.PropulsionReadout.State;
import java.util.List;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class PropulsionReadoutTest {
    private static Row there() {
        return new Row(new BlockPos(0, -1, 2), new BlockPos(10, 99, 12), State.THERE, "normal", 0.25f, "peripheral", 0f);
    }

    @Test
    void anEmptyListSaysSo() {
        assertEquals(List.of("This Helm has taken no Propulsion thrusters"), PropulsionReadout.lines(List.of()));
    }

    @Test
    void eachRowIsNumberedAndSaysWhereItStandsAndWhatItWillGiveBack() {
        List<String> lines = PropulsionReadout.lines(List.of(there(),
                new Row(new BlockPos(4, -1, 2), new BlockPos(14, 99, 12), State.GONE, "normal", 0.5f, "", 0f),
                new Row(new BlockPos(0, -1, 3200), new BlockPos(10, 99, 3210), State.UNLOADED, "normal", 1f, "", 0f)));
        assertEquals("This Helm has taken 3 Propulsion thrusters and not given them back", lines.get(0));
        assertEquals("  0: 10 99 12 (0 -1 2 from the Helm), now peripheral at 0%; gives back normal at 25%", lines.get(1));
        assertEquals("  1: 14 99 12 (4 -1 2 from the Helm), gone; gives back normal at 50%", lines.get(2));
        assertEquals("  2: 10 99 3210 (0 -1 3200 from the Helm), its chunk is not loaded; gives back normal at 100%", lines.get(3));
        assertEquals(5, lines.size());
        assertTrue(lines.get(4).contains("forget"), "the last line says what forget is for: " + lines.get(4));
    }

    @Test
    void oneThrusterReadsInTheSingular() {
        assertEquals("This Helm has taken 1 Propulsion thruster and not given it back", PropulsionReadout.lines(List.of(there())).get(0));
    }

    @Test
    void forgettingSaysHowManyWereGivenBackAndHowManyOnlyDropped() {
        assertEquals("Nothing on the list to forget", PropulsionReadout.forgot(0, 0));
        assertTrue(PropulsionReadout.forgot(1, 2).startsWith("Gave 1 back to its old mode and forgot 2 more"));
    }
}
