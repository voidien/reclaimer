package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.tether.TetherData;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** {@code debug tether}'s lines (idea n1130a-debug-tether). */
class TetherReadoutTest {
    private static final GlobalPos ANCHOR = GlobalPos.of(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse("void_reclaimer:deep_space")),
            new BlockPos(10, 64, -3));

    @Test
    void noTetherIsItsLineAndTheRecallKey() {
        assertEquals(List.of("Dev's tether: none", "Recall key: not held"), TetherReadout.lines("Dev", TetherData.NONE, null, false, 0, 100L));
    }

    @Test
    void aClipReadsItsPlaceAndAHeldRecallKey() {
        TetherData tether = TetherData.NONE.withClip(ANCHOR).withRecalling(true).withTeleportReadyAt(140L);
        assertEquals(List.of("Dev's tether: anchored at 10 64 -3 in void_reclaimer:deep_space, clipped, recalling, recall ready in 2 s",
                        "The clip's place: the block there is void_reclaimer:tether_anchor, a Tether Anchor",
                        "Recall key: held for 37 ticks"),
                TetherReadout.lines("Dev", tether, "the block there is void_reclaimer:tether_anchor, a Tether Anchor", true, 37, 100L));
    }
}
