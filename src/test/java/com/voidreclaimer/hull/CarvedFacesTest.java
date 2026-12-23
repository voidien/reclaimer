package com.voidreclaimer.hull;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Random;
import java.util.function.IntPredicate;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

/** The sides of a carved block that are drawn: all that show, none that don't, in few rectangles. */
class CarvedFacesTest {
    private static float area(CarvedFaces.Face face) {
        float area = 1;
        for (Direction.Axis axis : Direction.Axis.values()) {
            area *= axis == face.to().getAxis() ? 1 : face.most()[axis.ordinal()] - face.least()[axis.ordinal()];
        }
        return area;
    }

    /** What shows to {@code to} of {@code material}, counted piece by piece. */
    private static float shows(Carving carving, Direction to, int material, IntPredicate seeThrough) {
        float each = 1f / (carving.size(Direction.Axis.X) * carving.size(Direction.Axis.Y) * carving.size(Direction.Axis.Z)) * carving.size(to.getAxis());
        float sum = 0;
        for (int piece = 0; piece < Carving.PIECES; piece++) {
            int x = carving.place(piece, Direction.Axis.X) + to.getStepX();
            int y = carving.place(piece, Direction.Axis.Y) + to.getStepY();
            int z = carving.place(piece, Direction.Axis.Z) + to.getStepZ();
            boolean out = x < 0 || y < 0 || z < 0 || x >= carving.size(Direction.Axis.X) || y >= carving.size(Direction.Axis.Y) || z >= carving.size(Direction.Axis.Z);
            int behind = out ? -1 : carving.materialAt(carving.index(x, y, z));
            if (carving.materialAt(piece) == material && (behind < 0 || behind != material && seeThrough.test(behind))) {
                sum += each;
            }
        }
        return sum;
    }

    @Test
    void aWholeBlockHasItsSixSides() {
        for (Direction.Axis thin : CarvingTest.THIN) {
            List<CarvedFaces.Face> faces = CarvedFaces.of(CarvingTest.stone(thin, i -> true), i -> false);
            assertEquals(6, faces.size());
            for (CarvedFaces.Face face : faces) {
                assertTrue(face.edge());
                assertEquals(1f, area(face), 1e-6);
                assertEquals(face.to().getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1f : 0f, face.least()[face.to().getAxis().ordinal()]);
            }
        }
    }

    /** A half block's cut side is inside the block, so a neighbour never hides it; the five others touch the block's own sides. */
    @Test
    void aCutSideIsNoEdge() {
        Carving all = CarvingTest.stone(Direction.Axis.Y, i -> true);
        List<CarvedFaces.Face> faces = CarvedFaces.of(CarvingTest.stone(Direction.Axis.Y, i -> all.middle(i).y < 0.5), i -> false);
        assertEquals(6, faces.size());
        for (CarvedFaces.Face face : faces) {
            assertEquals(face.to() != Direction.UP, face.edge(), "the " + face.to() + " side");
            if (face.to() == Direction.UP) {
                assertEquals(0.5f, face.least()[1]);
            }
        }
    }

    @Test
    void whatShowsIsDrawnAndNothingElse() {
        Random random = new Random(5);
        for (int round = 0; round < 60; round++) {
            boolean[] stone = new boolean[Carving.PIECES];
            boolean[] glass = new boolean[Carving.PIECES];
            double full = random.nextDouble();
            for (int i = 0; i < Carving.PIECES; i++) {
                stone[i] = random.nextDouble() < full;
                glass[i] = random.nextDouble() < full;
            }
            Carving carving = CarvingTest.of(CarvingTest.THIN[round % 2], i -> stone[i], i -> glass[i]);
            IntPredicate seeThrough = m -> carving.materials().get(m).equals(CarvingTest.block("glass"));
            List<CarvedFaces.Face> faces = CarvedFaces.of(carving, seeThrough);
            for (Direction to : Direction.values()) {
                for (int material = 0; material < carving.materials().size(); material++) {
                    int of = material;
                    float drawn = (float) faces.stream().filter(f -> f.to() == to && f.material() == of).mapToDouble(CarvedFacesTest::area).sum();
                    assertEquals(shows(carving, to, material, seeThrough), drawn, 1e-4, "round " + round + ", " + to + ", material " + material);
                }
            }
        }
    }

    /** Stone shows through the glass before it; the glass has no side against the stone, and none between two panes. */
    @Test
    void stoneShowsBehindGlass() {
        Carving all = CarvingTest.stone(Direction.Axis.Y, i -> true);
        Carving carving = CarvingTest.of(Direction.Axis.Y, i -> all.middle(i).y < 0.5, i -> true);
        IntPredicate glass = m -> carving.materials().get(m).equals(CarvingTest.block("glass"));
        List<CarvedFaces.Face> faces = CarvedFaces.of(carving, glass);
        assertTrue(faces.stream().anyMatch(f -> f.to() == Direction.UP && !f.edge() && !glass.test(f.material())), "the stone's top is not drawn");
        assertFalse(faces.stream().anyMatch(f -> f.to() == Direction.DOWN && !f.edge()), "the glass is drawn against the stone");
        assertEquals(11, faces.size());
    }
}
