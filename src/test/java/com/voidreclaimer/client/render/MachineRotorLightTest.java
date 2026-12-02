package com.voidreclaimer.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Set;
import java.util.TreeSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import org.junit.jupiter.api.Test;

/** The light a machine's rotor is drawn with ({@link MachineRotorLight}), shared by its renderer and its Flywheel visual. */
class MachineRotorLightTest {
    private static int pack(int block, int sky) {
        return block << 4 | sky << 20;
    }

    private static Set<Long> sections(BlockPos pos, Direction.Axis axis) {
        return new TreeSet<>(MachineRotorLight.sections(pos, axis));
    }

    @Test
    void eachKindOfLightComesFromWhicheverEndHasMore() {
        // A lamp off one end, open sky off the other: the rotor is lit by both, not black and not only by one of them.
        assertEquals(pack(12, 15), MachineRotorLight.brighter(pack(12, 0), pack(3, 15)));
        assertEquals(pack(12, 15), MachineRotorLight.brighter(pack(3, 15), pack(12, 0)));
        assertEquals(pack(9, 4), MachineRotorLight.brighter(pack(9, 4), pack(9, 4)));
        assertEquals(pack(0, 0), MachineRotorLight.brighter(pack(0, 0), pack(0, 0)));
    }

    @Test
    void aRotorInTheMiddleOfASectionHearsOfThatSectionAlone() {
        BlockPos pos = new BlockPos(8, 70, 8);
        for (Direction.Axis axis : Direction.Axis.values()) {
            assertEquals(Set.of(SectionPos.asLong(pos)), sections(pos, axis), "axis " + axis);
        }
    }

    @Test
    void aRotorEndingAtASectionsEdgeHearsOfTheSectionPastItToo() {
        // The east end of a machine at x = 15 is at x = 16, in the next section; its west end is in its own.
        BlockPos east = new BlockPos(15, 70, 8);
        assertEquals(new TreeSet<>(Set.of(SectionPos.asLong(east), SectionPos.asLong(east.east()))), sections(east, Direction.Axis.X));
        // Across it, along z, both ends are in its own section.
        assertEquals(Set.of(SectionPos.asLong(east)), sections(east, Direction.Axis.Z));
        // At y = 0 a machine standing on the vertical axis reads below into the section under it.
        BlockPos floor = new BlockPos(-3, 0, -3);
        assertEquals(new TreeSet<>(Set.of(SectionPos.asLong(floor), SectionPos.asLong(floor.below()))), sections(floor, Direction.Axis.Y));
        // The west end of a machine at x = 16 is at x = 15, in the section before.
        BlockPos west = new BlockPos(16, 70, 8);
        assertEquals(new TreeSet<>(Set.of(SectionPos.asLong(west), SectionPos.asLong(west.west()))), sections(west, Direction.Axis.X));
    }
}
