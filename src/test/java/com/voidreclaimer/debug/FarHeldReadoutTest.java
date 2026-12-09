package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

class FarHeldReadoutTest {
    @Test
    void noHeldChunkSaysSo() {
        assertEquals(List.of("No chunk of minecraft:overworld is held by a far screen"), FarHeldReadout.lines("minecraft:overworld", List.of()));
    }

    @Test
    void chunksAreListedInOrderWithWhatHoldsThem() {
        List<FarHeldReadout.Held> held = List.of(new FarHeldReadout.Held(ChunkPos.asLong(3, -2), 33),
                new FarHeldReadout.Held(ChunkPos.asLong(-1, 5), 31));
        assertEquals(List.of("2 chunks of void_reclaimer:deep_space held by a far screen",
                "  chunk -1 5 (blocks -16 80): a machine's, ticking, 2 chunks round",
                "  chunk 3 -2 (blocks 48 -32): a cable run's, loaded, not ticking"), FarHeldReadout.lines("void_reclaimer:deep_space", held));
    }

    @Test
    void oneChunkIsNotPlural() {
        assertEquals("1 chunk of x held by a far screen", FarHeldReadout.lines("x", List.of(new FarHeldReadout.Held(0L, 33))).get(0));
    }
}
