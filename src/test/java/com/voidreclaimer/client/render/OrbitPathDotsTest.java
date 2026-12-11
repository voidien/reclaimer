package com.voidreclaimer.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The Orbital Computer's dotted path ({@link OrbitPathDots}): dashes and gaps, thinned and fainter with distance, cut at the far plane. */
public class OrbitPathDotsTest {
    private static List<Vec3> line(double from, double to, int points) {
        List<Vec3> out = new ArrayList<>();
        for (int i = 0; i < points; i++) {
            out.add(new Vec3(from + (to - from) * i / (points - 1), 0, 0));
        }
        return out;
    }

    private static double drawn(List<OrbitPathDots.Dash> dashes) {
        return dashes.stream().mapToDouble(d -> d.from().distanceTo(d.to())).sum();
    }

    @Test
    void aboutHalfThePathIsDrawnTheRestGaps() {
        List<OrbitPathDots.Dash> dashes = OrbitPathDots.dashes(line(0, 100, 11), Vec3.ZERO, 1000);
        double share = drawn(dashes) / 100;
        assertTrue(share > 0.4 && share < 0.6, "drawn share " + share);
        assertTrue(dashes.size() > 10, "more than one long dash: " + dashes.size());
    }

    @Test
    void dashesFarOffAreLongerAndFainter() {
        List<OrbitPathDots.Dash> near = OrbitPathDots.dashes(line(10, 40, 31), Vec3.ZERO, 1000);
        List<OrbitPathDots.Dash> far = OrbitPathDots.dashes(line(600, 900, 31), Vec3.ZERO, 1000);
        assertTrue(drawn(far) / far.size() > 4 * drawn(near) / near.size(), "a far dash is longer, so the path is thinned");
        assertTrue(far.get(0).alpha() < near.get(0).alpha());
    }

    @Test
    void nothingPastTheFarPlaneAndNeverMoreThanTheMost() {
        assertTrue(OrbitPathDots.dashes(line(500, 900, 41), Vec3.ZERO, 400).isEmpty());
        List<Vec3> zigzag = new ArrayList<>();
        for (int i = 0; i < 256; i++) {
            zigzag.add(new Vec3(i % 2 == 0 ? 0 : 20, 0, i));
        }
        assertEquals(OrbitPathDots.MOST_DASHES, OrbitPathDots.dashes(zigzag, Vec3.ZERO, 1000).size());
        assertTrue(OrbitPathDots.dashes(List.of(Vec3.ZERO), Vec3.ZERO, 100).isEmpty());
    }
}
