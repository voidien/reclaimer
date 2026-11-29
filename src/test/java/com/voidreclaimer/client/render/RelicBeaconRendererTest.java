package com.voidreclaimer.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Where a far wreck's beacon is drawn (n1128q-beacon-depth): at its true depth, so a wall in front of it hides it. */
class RelicBeaconRendererTest {
    /** A 12-chunk render distance's far plane: four render distances. */
    private static final float FAR = 12 * 16 * 4;

    /** Within two render distances (every loaded chunk) a beacon is drawn where it is, so the world round it meets it at its true depth. */
    @Test
    void aBeaconAmongTheChunksIsDrawnWhereItIs() {
        for (double distance : new double[] {50, 150, 300, FAR * 0.5}) {
            Vec3 drawn = RelicBeaconRenderer.drawn(distance * 0.6, distance * 0.8, 0, FAR);
            assertEquals(distance, drawn.length(), 1e-6, "a beacon " + distance + " blocks off");
        }
    }

    /**
     * Past the chunks a beacon is pulled in along its own line, never nearer than two render distances (so never in front of a wall the
     * chunks hold) and never past the far plane, and the same pixel: its direction is kept.
     */
    @Test
    void aBeaconPastTheChunksKeepsItsPixelAndStaysBehindThem() {
        double last = 0;
        for (double distance : new double[] {FAR * 0.6, 600, 1000, 2500, 10000}) {
            Vec3 truly = new Vec3(distance * 0.6, distance * 0.8, 0);
            Vec3 drawn = RelicBeaconRenderer.drawn(truly.x, truly.y, truly.z, FAR);
            assertTrue(drawn.length() >= FAR * 0.5 && drawn.length() < FAR * 0.95, "a beacon " + distance + " blocks off is drawn " + drawn.length());
            assertTrue(drawn.length() > last, "a further beacon is drawn further: " + drawn.length() + " after " + last);
            assertEquals(1.0, drawn.normalize().dot(truly.normalize()), 1e-9, "its direction");
            last = drawn.length();
        }
    }
}
