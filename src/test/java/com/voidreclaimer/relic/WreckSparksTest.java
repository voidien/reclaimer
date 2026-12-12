package com.voidreclaimer.relic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class WreckSparksTest {
    private static final BlockPos PANEL = new BlockPos(10, -4, 7);
    private static final double[] ACROSS = {0.0, 0.2, 0.5, 0.9, 0.999};

    /**
     * Every spark starts outside the panel, just past the face it leaves and within that face's square: a spark lives 2 or 3 ticks at a
     * quarter speed, so one started inside the opaque panel was never seen (wreck-sparks-faces).
     */
    @Test
    void everySparkStartsJustOutsideTheFaceItLeaves() {
        for (Direction face : Direction.values()) {
            for (double u : ACROSS) {
                for (double v : ACROSS) {
                    Vec3 at = WreckSparksBlock.sparkAt(PANEL, face, u, v);
                    Vec3 local = at.subtract(PANEL.getX(), PANEL.getY(), PANEL.getZ());
                    boolean inside = local.x > 0 && local.x < 1 && local.y > 0 && local.y < 1 && local.z > 0 && local.z < 1;
                    assertTrue(!inside, face + " " + u + "," + v + ": the spark starts inside the panel at " + local);
                    double out = local.subtract(0.5, 0.5, 0.5).dot(new Vec3(face.getStepX(), face.getStepY(), face.getStepZ()));
                    assertEquals(WreckSparksBlock.OUT, out, 1.0E-9, face + ": how far out along the face");
                    for (Direction.Axis axis : Direction.Axis.values()) {
                        if (axis != face.getAxis()) {
                            double along = local.get(axis);
                            assertTrue(along >= 0 && along <= 1, face + ": off the face's square along " + axis + ", " + along);
                        }
                    }
                }
            }
        }
    }

    @Test
    void theTwoAcrossNumbersReachBothEdgesOfTheFace() {
        Vec3 low = WreckSparksBlock.sparkAt(PANEL, Direction.NORTH, 0.0, 0.0);
        Vec3 high = WreckSparksBlock.sparkAt(PANEL, Direction.NORTH, 1.0, 1.0);
        assertEquals(1.0, high.x - low.x, 1.0E-9);
        assertEquals(1.0, high.y - low.y, 1.0E-9);
        assertEquals(low.z, high.z, 1.0E-9);
    }
}
