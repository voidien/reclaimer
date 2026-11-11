package com.voidreclaimer.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.space.GravityField;
import com.voidreclaimer.space.GravityMode;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class FieldPreviewTest {
    private static final Vec3 CENTRE = new Vec3(0.5, 0.5, 0.5);

    private static Vec3 up(Direction facing) {
        return new Vec3(facing.getStepX(), facing.getStepY(), facing.getStepZ());
    }

    /** What the field itself does at a cell's middle: the preview must agree with it, cell for cell. */
    private static boolean pulled(FieldPreview.Shape shape, int x, int y, int z) {
        Vec3 at = CENTRE.add(x, y, z);
        Vec3 up = up(shape.facing());
        if (shape.box()) {
            Vec3[] axes = GravityField.boxAxes(shape.facing());
            return GravityField.inBox(CENTRE, up, new GravityField.Box(axes[0], axes[1], shape.width(), shape.height(), shape.depth()), at);
        }
        // The very middle of a point field pulls nowhere, though it is in the field.
        return (x == 0 && y == 0 && z == 0) || !GravityField.pull(shape.mode(), CENTRE, up, shape.radius(), 1.0, at).equals(Vec3.ZERO);
    }

    @Test
    void insideIsWhereTheFieldPulls() {
        for (Direction facing : Direction.values()) {
            for (FieldPreview.Shape shape : List.of(new FieldPreview.Shape(GravityMode.POINT, false, facing, 5, 0, 0, 0),
                    new FieldPreview.Shape(GravityMode.PLANE, false, facing, 5, 0, 0, 0), new FieldPreview.Shape(GravityMode.PLANE, true, facing, 0, 6, 3, 4))) {
                for (int x = -8; x <= 8; x++) {
                    for (int y = -8; y <= 8; y++) {
                        for (int z = -8; z <= 8; z++) {
                            assertEquals(pulled(shape, x, y, z), FieldPreview.inside(shape, x, y, z), shape + " at " + x + " " + y + " " + z);
                        }
                    }
                }
            }
        }
    }

    @Test
    void aSmallFieldShowsItsWholeSkinAndNothingInside() {
        FieldPreview.Shape shape = new FieldPreview.Shape(GravityMode.PLANE, true, Direction.UP, 0, 6, 3, 4);
        Set<BlockPos> cells = new HashSet<>(FieldPreview.cells(shape));
        // 7 x 3 x 5 cells; the 5 x 1 x 3 in the middle are not skin.
        assertEquals(7 * 3 * 5 - 5 * 3, cells.size());
        assertTrue(cells.contains(new BlockPos(-3, 0, -2)));
        assertTrue(cells.contains(new BlockPos(3, 2, 2)));
        assertFalse(cells.contains(new BlockPos(0, 1, 0)));
        assertFalse(cells.contains(new BlockPos(0, 3, 0)));
        assertFalse(cells.contains(new BlockPos(0, -1, 0)));
    }

    @Test
    void aPlaneSphereIsCutAtTheGeneratorsFace() {
        List<BlockPos> cells = FieldPreview.cells(new FieldPreview.Shape(GravityMode.PLANE, false, Direction.EAST, 6, 0, 0, 0));
        assertTrue(cells.stream().allMatch(cell -> cell.getX() >= 0));
        assertTrue(cells.contains(new BlockPos(6, 0, 0)));
        assertTrue(cells.contains(new BlockPos(0, 3, 3)), "the flat side is skin too");
        assertTrue(FieldPreview.cells(new FieldPreview.Shape(GravityMode.POINT, false, Direction.EAST, 6, 0, 0, 0)).contains(new BlockPos(-6, 0, 0)));
    }

    @Test
    void aBigFieldIsThinnedButABoxKeepsItsEdges() {
        FieldPreview.Shape sphere = new FieldPreview.Shape(GravityMode.POINT, false, Direction.UP, 64, 0, 0, 0);
        List<BlockPos> thinned = FieldPreview.cells(sphere);
        assertTrue(thinned.size() <= FieldPreview.MOST, "cells: " + thinned.size());
        assertTrue(thinned.size() > 300, "cells: " + thinned.size());
        assertTrue(thinned.contains(new BlockPos(64, 0, 0)));
        FieldPreview.Shape box = new FieldPreview.Shape(GravityMode.PLANE, true, Direction.UP, 0, 64, 64, 64);
        Set<BlockPos> cage = new HashSet<>(FieldPreview.cells(box));
        for (int along = -32; along <= 32; along++) {
            assertTrue(cage.contains(new BlockPos(along, 0, -32)), "floor edge at " + along);
            assertTrue(cage.contains(new BlockPos(32, 63, along)), "top edge at " + along);
        }
        assertTrue(cage.size() <= FieldPreview.MOST + 12 * 65, "cells: " + cage.size());
    }

    @Test
    void aFieldWiderThanTheGridIsSampledEveryFewBlocks() {
        FieldPreview.Shape huge = new FieldPreview.Shape(GravityMode.POINT, false, Direction.UP, 256, 0, 0, 0);
        assertEquals(4, FieldPreview.stride(huge));
        List<BlockPos> cells = FieldPreview.cells(huge);
        assertTrue(cells.size() <= FieldPreview.MOST && cells.size() > 300, "cells: " + cells.size());
        assertTrue(cells.stream().allMatch(cell -> cell.getX() % 4 == 0 && cell.getY() % 4 == 0 && cell.getZ() % 4 == 0));
    }
}
