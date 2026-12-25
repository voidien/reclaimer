package com.voidreclaimer.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

/** A hull's plates lie on one sheet: each block's face goes on where the block beside it stops, on every side and across the repeat. */
class PlateSheetTest {
    private static float across(BlockPos pos, Direction face, float x, float z) {
        return PlateSheet.across(PlateSheet.place(PlateSheet.key(pos), face), face, x, z);
    }

    private static float down(BlockPos pos, Direction face, float y, float z) {
        return PlateSheet.down(PlateSheet.place(PlateSheet.key(pos), face), face, y, z);
    }

    /** Whether two places on a sheet that repeats are the same one. */
    private static void assertMeets(float a, float b, String where) {
        float apart = Math.abs(a - b) % 1;
        assertTrue(Math.min(apart, 1 - apart) < 1e-5f, where + ": " + a + " and " + b);
    }

    @Test
    void theBlockBesideGoesOnWhereThisOneStops() {
        for (BlockPos pos : BlockPos.betweenClosed(-5, -5, -5, 5, 5, 5)) {
            for (Direction face : Direction.values()) {
                for (Direction to : Direction.values()) {
                    if (to.getAxis() == face.getAxis()) {
                        continue;
                    }
                    // A point on the edge the two blocks share, as each of them sees it.
                    float x = .5f + to.getStepX() * .5f;
                    float y = .5f + to.getStepY() * .5f;
                    float z = .5f + to.getStepZ() * .5f;
                    BlockPos next = pos.relative(to);
                    String where = pos.toShortString() + " " + face + ", to the " + to;
                    assertMeets(across(pos, face, x, z), across(next, face, x - to.getStepX(), z - to.getStepZ()), where + ", across");
                    assertMeets(down(pos, face, y, z), down(next, face, y - to.getStepY(), z - to.getStepZ()), where + ", down");
                }
            }
        }
    }

    @Test
    void aFaceIsReadFromOutsideLeftToRightAndDown() {
        BlockPos corner = BlockPos.ZERO;
        for (Direction face : Direction.values()) {
            Direction right = switch (face) {
                case NORTH -> Direction.WEST;
                case EAST -> Direction.NORTH;
                case SOUTH, UP, DOWN -> Direction.EAST;
                case WEST -> Direction.SOUTH;
            };
            float left = across(corner, face, .5f - right.getStepX() * .5f, .5f - right.getStepZ() * .5f);
            assertEquals(.25f, across(corner, face, .5f + right.getStepX() * .5f, .5f + right.getStepZ() * .5f) - left, 1e-5f, face + " runs to its right");
            if (face.getAxis().isHorizontal()) {
                assertEquals(.25f, down(corner, face, 0, .5f) - down(corner, face, 1, .5f), 1e-5f, face + " runs down");
            }
        }
    }

    @Test
    void aSheetsSixteenPlacesAreAllUsed() {
        for (Direction face : Direction.values()) {
            Set<Integer> places = new HashSet<>();
            for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, 3, 3, 3)) {
                places.add(PlateSheet.place(PlateSheet.key(pos), face));
            }
            assertEquals(PlateSheet.PLACES, places.size(), face.toString());
        }
        assertEquals(PlateSheet.key(new BlockPos(1, 2, 3)), PlateSheet.key(new BlockPos(-3, -2, 7)), "it repeats every four blocks, below nought too");
    }

    @Test
    void everyPlateHasASheetFourTimesItsOwnSize() throws java.io.IOException {
        // The generated tag names every plate block; the grade classes themselves need a started game.
        String tag;
        try (java.io.InputStream in = PlateSheetTest.class.getResourceAsStream("/data/void_reclaimer/tags/block/hull_plating.json")) {
            tag = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        }
        java.util.List<String> plates = java.util.regex.Pattern.compile("void_reclaimer:(\\w+)").matcher(tag).results().map(found -> found.group(1))
                .filter(name -> name.endsWith("plating")).toList();
        assertEquals(15, plates.size(), "three grades and twelve paints: " + plates);
        for (String name : plates) {
            int plate = width("/assets/void_reclaimer/textures/block/" + name + ".png");
            assertEquals(plate * PlateSheet.BLOCKS, width("/assets/void_reclaimer/textures/block/" + name + "_sheet.png"), name);
        }
    }

    private static int width(String texture) throws java.io.IOException {
        try (java.io.InputStream in = PlateSheetTest.class.getResourceAsStream(texture)) {
            org.junit.jupiter.api.Assertions.assertNotNull(in, texture);
            java.awt.image.BufferedImage image = javax.imageio.ImageIO.read(in);
            assertEquals(image.getWidth(), image.getHeight(), texture);
            return image.getWidth();
        }
    }
}
