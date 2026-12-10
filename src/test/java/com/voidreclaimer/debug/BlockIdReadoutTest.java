package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.control.BlockFinder;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class BlockIdReadoutTest {
    private static final BlockPos POS = new BlockPos(4, 64, -2);
    private static final UUID ID = UUID.fromString("12345678-0000-0000-0000-000000000001");

    private static BlockIdReadout.Facts facts(boolean entity, Optional<UUID> id, boolean refused, boolean plot, boolean lingering) {
        Optional<BlockFinder.Found> found = id.isPresent() && !lingering
                ? Optional.of(new BlockFinder.Found(null, POS, new Vec3(100.5, 70.25, 3))) : Optional.empty();
        return new BlockIdReadout.Facts("void_reclaimer:gravity_generator", POS, entity, id, refused, plot, lingering, found);
    }

    @Test
    void aBlockWithAnIdReadsAsItsIdAndWhereTheFinderFindsIt() {
        assertEquals(List.of("void_reclaimer:gravity_generator at 4 64 -2, in a ship's plot",
                "  id 12345678-0000-0000-0000-000000000001",
                "  the finder finds it here, at 100.5 70.3 3.0 in the world"),
                BlockIdReadout.lines(facts(true, Optional.of(ID), false, true, false)));
    }

    @Test
    void aBlockTheFinderCannotFindSaysWhy() {
        assertEquals(List.of("void_reclaimer:gravity_generator at 4 64 -2, in a removed ship's lingering plot",
                "  id 12345678-0000-0000-0000-000000000001",
                "  the finder finds nothing: it never reads a lingering plot or an unloaded chunk"),
                BlockIdReadout.lines(facts(true, Optional.of(ID), false, true, true)));
    }

    @Test
    void aBlockWithNoIdSaysWhy() {
        assertEquals("  no block entity: no id, a reference to it stays by place",
                BlockIdReadout.lines(facts(false, Optional.empty(), false, false, false)).get(1));
        assertEquals("  no id yet: one is given at the first reference (a pin, a Control Panel row)",
                BlockIdReadout.lines(facts(true, Optional.empty(), false, false, false)).get(1));
        assertEquals("  no id: its class saves no attachments, so a reference to it stays by place",
                BlockIdReadout.lines(facts(true, Optional.empty(), true, false, false)).get(1));
        assertEquals("void_reclaimer:gravity_generator at 4 64 -2", BlockIdReadout.lines(facts(false, Optional.empty(), false, false, false)).get(0));
    }
}
