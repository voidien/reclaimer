package com.voidreclaimer.earth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

/** The boxes round a level's portal panes that the ships' look tests first ({@link PaneBoxes}, 2026-12-01, portal-travel-panes-x-ships). */
class PaneBoxesTest {
    private static final double REACH = ShipPortalTravel.PANE_REACH;

    /**
     * Over seeded portals (up to 32 x 32, standing either way, some far apart and some close) and ships' bounds of every size round
     * them, many just in or out of reach: a pane the old test finds near some ship is kept by the boxes, and one it finds near none is
     * not, so the look reads the same panes.
     */
    @Test
    void theBoxesKeepJustThePanesNearAShip() {
        int near = 0;
        int far = 0;
        int noneNear = 0;
        for (long seed = 0; seed < 300; seed++) {
            RandomSource random = RandomSource.create(seed);
            List<BlockPos> panes = panes(random);
            PaneBoxes boxes = PaneBoxes.of(panes);
            List<double[]> ships = ships(random, panes);
            boolean[] nearBoxes = boxes.nearBounds(ships);
            if (nearBoxes == null) {
                noneNear++;
            }
            for (int i = 0; i < panes.size(); i++) {
                BlockPos pane = panes.get(i);
                boolean old = false;
                for (double[] b : ships) {
                    old |= oldNear(b, pane);
                }
                boolean kept = nearBoxes != null && nearBoxes[boxes.boxOf(i)] && old;
                assertEquals(old, kept, "seed " + seed + ": the pane at " + pane + " is near a ship " + old + ", but the boxes say " + kept);
                if (old) {
                    near++;
                } else {
                    far++;
                }
            }
        }
        assertTrue(near > 1_000 && far > 1_000 && noneNear > 10, "the seeds gave " + near + " panes near a ship, " + far + " far and "
                + noneNear + " looks with no ship near any box, too few of one to prove much");
    }

    /** One pane's test is the one the look made before the boxes, word for word. */
    @Test
    void aPanesTestIsTheOldOne() {
        RandomSource random = RandomSource.create(1201L);
        for (int i = 0; i < 100_000; i++) {
            BlockPos pane = new BlockPos(random.nextInt(200) - 100, random.nextInt(200) - 100, random.nextInt(200) - 100);
            double[] b = bounds(random, pane);
            assertEquals(oldNear(b, pane), PaneBoxes.near(b[0], b[1], b[2], b[3], b[4], b[5], pane.getX(), pane.getY(), pane.getZ(),
                    pane.getX(), pane.getY(), pane.getZ()), "pane " + pane);
        }
    }

    /** The boxes made from a list are kept while the level holds that very list, and made again for a new one, which a new pane brings. */
    @Test
    void boxesAreMadeAgainForANewListOfPanes() {
        List<BlockPos> panes = List.copyOf(rect(new BlockPos(0, 64, 0), 4, 5, true));
        PaneBoxes made = PaneBoxes.of(panes);
        assertSame(made, PaneBoxes.kept(made, panes));
        List<BlockPos> more = new ArrayList<>(panes);
        BlockPos far = new BlockPos(5_000, 64, 5_000);
        more.add(far);
        PaneBoxes again = PaneBoxes.kept(made, List.copyOf(more));
        assertNotSame(made, again);
        boolean[] near = again.nearBounds(List.of(new double[] {far.getX() + 2.0, 60.0, far.getZ() + 2.0, far.getX() + 6.0, 70.0, far.getZ() + 6.0}));
        assertTrue(near != null && near[again.boxOf(more.size() - 1)], "a ship by the new pane is near none of the new boxes");
    }

    /** The test {@code ShipPortalTravel.nearAny} made for one pane before 2026-12-01, kept here to hold the new one to it. */
    private static boolean oldNear(double[] b, BlockPos pane) {
        return pane.getX() + 1 > b[0] - REACH && pane.getX() < b[3] + REACH
                && pane.getY() + 1 > b[1] - REACH && pane.getY() < b[4] + REACH
                && pane.getZ() + 1 > b[2] - REACH && pane.getZ() < b[5] + REACH;
    }

    /** One to four portals, each a rectangle of 1 to 32 panes a side, standing along x or z, within a few hundred blocks of each other. */
    private static List<BlockPos> panes(RandomSource random) {
        List<BlockPos> out = new ArrayList<>();
        int portals = 1 + random.nextInt(4);
        for (int p = 0; p < portals; p++) {
            BlockPos corner = new BlockPos(random.nextInt(600) - 300, random.nextInt(200) - 100, random.nextInt(600) - 300);
            out.addAll(rect(corner, 1 + random.nextInt(32), 1 + random.nextInt(32), random.nextBoolean()));
        }
        return List.copyOf(out);
    }

    private static List<BlockPos> rect(BlockPos corner, int width, int height, boolean alongX) {
        List<BlockPos> out = new ArrayList<>();
        for (int w = 0; w < width; w++) {
            for (int h = 0; h < height; h++) {
                out.add(alongX ? corner.offset(w, h, 0) : corner.offset(0, h, w));
            }
        }
        return out;
    }

    /** One to six ships' bounds, each round a random pane, from inside it to a little past the reach, or far off. */
    private static List<double[]> ships(RandomSource random, List<BlockPos> panes) {
        List<double[]> out = new ArrayList<>();
        int ships = 1 + random.nextInt(6);
        for (int s = 0; s < ships; s++) {
            BlockPos pane = panes.get(random.nextInt(panes.size()));
            out.add(random.nextInt(4) == 0 ? bounds(random, pane.offset(500 + random.nextInt(500), 0, 0)) : bounds(random, pane));
        }
        return out;
    }

    /** Bounds 0.5 to 20 blocks a side whose least corner lies up to a little past the reach from {@code pane} on each axis. */
    private static double[] bounds(RandomSource random, BlockPos pane) {
        double[] b = new double[6];
        double spread = REACH + 22.0;
        for (int axis = 0; axis < 3; axis++) {
            int at = axis == 0 ? pane.getX() : axis == 1 ? pane.getY() : pane.getZ();
            b[axis] = at + (random.nextDouble() * 2.0 - 1.0) * spread;
            b[axis + 3] = b[axis] + 0.5 + random.nextDouble() * 19.5;
        }
        return b;
    }
}
