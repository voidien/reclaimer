package com.voidreclaimer.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.body.BodyBoxes.Blocks;
import com.voidreclaimer.body.BodyBoxes.Box;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.world.phys.AABB;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/**
 * {@link Blocks#deeperThan} is {@code deepest(body, blocks) > margin} asked a faster way (the blocks kept by cell, the question ended at the
 * first block too deep): it has to say what {@link BodyBoxes#deepest} says for every body and block, whatever the shape of either.
 */
class BodyBoxesBlocksTest {
    private static final double[] MARGINS = {1.0E-3, 0.0, 0.2, 0.7};

    /** Whole blocks, slabs and thin posts that stand a block and a half tall (a fence's box reaches into the cell above), at random cells, {@code fill} of the cells. */
    private static List<Box> world(Random random, int size, double fill) {
        List<Box> blocks = new ArrayList<>();
        for (int x = 0; x < size; x++) {
            for (int y = 0; y < size; y++) {
                for (int z = 0; z < size; z++) {
                    if (random.nextDouble() >= fill) {
                        continue;
                    }
                    int kind = random.nextInt(4);
                    AABB shape = switch (kind) {
                        case 0 -> new AABB(x, y, z, x + 0.5, y + 1.0, z + 1.0);
                        case 1 -> new AABB(x + 0.375, y, z + 0.375, x + 0.625, y + 1.5, z + 0.625);
                        case 2 -> new AABB(x, y, z, x + 1.0, y + 0.5, z + 1.0);
                        default -> new AABB(x, y, z, x + 1.0, y + 1.0, z + 1.0);
                    };
                    blocks.add(Box.of(shape));
                }
            }
        }
        return blocks;
    }

    /** One to four boxes of any size, turned any way, somewhere in or beside the scene. */
    private static List<Box> body(Random random, int size) {
        List<Box> body = new ArrayList<>();
        for (int i = 1 + random.nextInt(4); i > 0; i--) {
            Vector3d middle = new Vector3d(random.nextDouble() * (size + 2) - 1, random.nextDouble() * (size + 2) - 1, random.nextDouble() * (size + 2) - 1);
            Vector3d half = new Vector3d(0.2 + random.nextDouble() * 2.5, 0.2 + random.nextDouble() * 2.5, 0.2 + random.nextDouble() * 2.5);
            Quaterniond turn = random.nextInt(3) == 0 ? new Quaterniond() : new Quaterniond().rotateXYZ(random.nextDouble() * 7, random.nextDouble() * 7, random.nextDouble() * 7);
            body.add(new Box("", middle, half, turn));
        }
        return body;
    }

    @Test
    void asksAsDeepestDoesForAnyBodyAndAnyBlocks() {
        Random random = new Random(11);
        int deep = 0;
        int clear = 0;
        for (int scene = 0; scene < 60; scene++) {
            List<Box> blocks = world(random, 7, new double[] {0.05, 0.3, 0.7, 1.0}[scene % 4]);
            Blocks indexed = new Blocks(blocks);
            for (int tries = 0; tries < 40; tries++) {
                List<Box> body = body(random, 7);
                double deepest = BodyBoxes.deepest(body, blocks);
                for (double margin : MARGINS) {
                    boolean expected = deepest > margin;
                    assertEquals(expected, indexed.deeperThan(body, margin),
                            "scene " + scene + ", try " + tries + ", margin " + margin + ", deepest " + deepest + ", " + blocks.size() + " blocks");
                    if (expected) {
                        deep++;
                    } else {
                        clear++;
                    }
                }
            }
        }
        // Both answers were given often, so the check is not one that every body passes.
        assertTrue(deep > 500 && clear > 500, deep + " deep and " + clear + " clear answers");
    }

    @Test
    void noBlocksAreNeverDeeperThanAnything() {
        assertTrue(!new Blocks(List.of()).deeperThan(body(new Random(2), 7), 0.0));
    }

    @Test
    void aBoxTouchingABlockIsNotDeeperThanTheMargin() {
        Blocks cube = new Blocks(List.of(Box.of(new AABB(0, 0, 0, 1, 1, 1))));
        assertTrue(!cube.deeperThan(List.of(Box.of(new AABB(1, 0, 0, 2, 1, 1))), 1.0E-3), "touching is clear");
        assertTrue(cube.deeperThan(List.of(Box.of(new AABB(0.5, 0, 0, 1.5, 1, 1))), 1.0E-3), "half a block in is deep");
    }
}
