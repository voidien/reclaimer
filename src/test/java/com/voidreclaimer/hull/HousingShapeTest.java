package com.voidreclaimer.hull;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;

/** An Engine Housing is cut to what touches it, and what you bump into is what you see. */
class HousingShapeTest {
    private static double area(List<int[]> outline) {
        double twice = 0;
        for (int i = 0; i < outline.size(); i++) {
            int[] a = outline.get(i);
            int[] b = outline.get((i + 1) % outline.size());
            twice += a[0] * b[1] - b[0] * a[1];
        }
        return twice / 2;
    }

    /** Going round it always turns the same way, no point comes twice, and no two sides lie in one line. */
    @Test
    void everyOutlineIsARoundOne() {
        for (int sides = 0; sides < 16; sides++) {
            List<int[]> outline = HousingShape.outline(sides);
            for (int i = 0; i < outline.size(); i++) {
                int[] a = outline.get(i);
                int[] b = outline.get((i + 1) % outline.size());
                int[] c = outline.get((i + 2) % outline.size());
                assertTrue((b[0] - a[0]) * (c[1] - b[1]) - (b[1] - a[1]) * (c[0] - b[0]) > 0, "sides " + sides + ", corner " + (i + 1));
            }
        }
    }

    /** Its boxes fill the outline, but for half a step along a cut. */
    @Test
    void whatYouBumpIntoIsWhatYouSee() {
        for (Direction facing : Direction.values()) {
            for (int sides = 0; sides < 16; sides++) {
                double filled = HousingShape.boxes(facing, sides).toAabbs().stream().mapToDouble(box -> box.getXsize() * box.getYsize() * box.getZsize()).sum() * 256;
                assertEquals(area(HousingShape.outline(sides)), filled, 17, facing + ", sides " + sides);
                AABB all = HousingShape.boxes(facing, sides).bounds();
                assertEquals(3, all.getXsize() + all.getYsize() + all.getZsize(), 1e-6, facing + ", sides " + sides);
            }
        }
    }

    /** Eight round a thruster: the four beside it are whole, the four at the corners are cut from corner to corner. */
    @Test
    void eightInARingAreEightSided() {
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                if (x == 0 && z == 0) {
                    continue;
                }
                int sides = 0;
                for (int i = 0; i < 4; i++) {
                    Direction side = HousingShape.SIDES.get(i);
                    if (Math.abs(x + side.getStepX()) <= 1 && Math.abs(z + side.getStepZ()) <= 1) {
                        sides |= 1 << i;
                    }
                }
                List<int[]> outline = HousingShape.outline(sides);
                assertEquals(x == 0 || z == 0 ? 4 : 3, outline.size(), x + ", " + z);
                // What is left of a corner is its side toward the thruster.
                int cx = outline.stream().mapToInt(at -> at[0]).sum() / outline.size();
                int cz = outline.stream().mapToInt(at -> at[1]).sum() / outline.size();
                assertTrue(x == 0 || z == 0 || (8 - cx) * x > 0 && (8 - cz) * z > 0, "the corner at " + x + ", " + z + " keeps its outside");
            }
        }
        assertEquals(8, HousingShape.outline(0).size(), "one on its own");
        assertEquals(6, HousingShape.outline(1).size(), "the end of a row");
        assertEquals(4, HousingShape.outline(0b0101).size(), "in a row");
    }
}
