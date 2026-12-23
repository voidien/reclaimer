package com.voidreclaimer.hull;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.function.IntPredicate;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.junit.jupiter.api.Test;

/** The pieces of a carved block: where each is, what they fill, and that a look is the same however it was cut. The game itself is not started, so blocks are names here. */
class CarvingTest {
    static final Direction.Axis[] THIN = {Direction.Axis.Y, Direction.Axis.Z};

    static Carving.Material block(String name) {
        CompoundTag saved = new CompoundTag();
        saved.putString("Name", name);
        return new Carving.Material(null, saved);
    }

    /** Pieces of stone where {@code stone} says, of glass where {@code glass} does, none elsewhere. */
    static Carving of(Direction.Axis thin, IntPredicate stone, IntPredicate glass) {
        Carving.Material[] by = new Carving.Material[Carving.PIECES];
        for (int i = 0; i < by.length; i++) {
            by[i] = stone.test(i) ? block("stone") : glass.test(i) ? block("glass") : null;
        }
        return Carving.of(thin, by);
    }

    static Carving stone(Direction.Axis thin, IntPredicate which) {
        return of(thin, which, i -> false);
    }

    static double volume(VoxelShape shape) {
        double[] sum = {0};
        shape.forAllBoxes((x0, y0, z0, x1, y1, z1) -> sum[0] += (x1 - x0) * (y1 - y0) * (z1 - z0));
        return sum[0];
    }

    @Test
    void everyPieceHasItsPlace() {
        for (Direction.Axis thin : THIN) {
            Carving carving = Carving.empty(thin);
            assertEquals(8, carving.size(thin));
            assertEquals(4, carving.size(Direction.Axis.X));
            java.util.Set<Vec3> seen = new java.util.HashSet<>();
            for (int piece = 0; piece < Carving.PIECES; piece++) {
                Vec3 middle = carving.middle(piece);
                assertTrue(seen.add(middle), "two pieces at " + middle);
                assertEquals(piece, carving.pieceAt(middle.x, middle.y, middle.z));
                assertEquals(piece, carving.index(carving.place(piece, Direction.Axis.X), carving.place(piece, Direction.Axis.Y), carving.place(piece, Direction.Axis.Z)));
            }
            assertEquals(Carving.PIECES - 1, carving.pieceAt(1, 1, 1), "the far corner is in the last piece");
            assertEquals(0, carving.pieceAt(0, 0, 0));
        }
    }

    @Test
    void theOutlineIsThePieces() {
        for (Direction.Axis thin : THIN) {
            for (int every : new int[] {1, 2, 3, 5, 127}) {
                Carving carving = stone(thin, i -> i % every == 0);
                assertEquals(carving.count() / 128.0, volume(carving.shape()), 1e-9, "every " + every + "th piece, thin along " + thin);
            }
            Carving one = stone(thin, i -> i == 77);
            Vec3 middle = one.middle(77);
            assertEquals(middle, one.shape().bounds().getCenter());
            assertEquals(1 / 8.0, one.shape().max(thin) - one.shape().min(thin), 1e-9, "a piece is an eighth thick");
        }
    }

    /** A ship bumps into a half cube once a quarter of it is there, and into the fullest where none is so full, so nothing carved can be flown through. */
    @Test
    void aHalfCubeCountsFromAQuarterFull() {
        for (Direction.Axis thin : THIN) {
            Carving all = stone(thin, i -> true);
            assertEquals(255, all.halves());
            assertEquals(0, Carving.empty(thin).halves());
            assertEquals(0b0000_1111, stone(thin, i -> all.middle(i).y < 0.5).halves(), "the lower half");
            assertEquals(0b1010_1010, stone(thin, i -> all.middle(i).x > 0.5).halves(), "the east half");
            assertEquals(0b1100_1100, stone(thin, i -> all.middle(i).z > 0.5).halves(), "the south half");
            IntPredicate low = i -> all.middle(i).x < 0.5 && all.middle(i).y < 0.5 && all.middle(i).z < 0.5;
            int[] n = {0};
            // Three of a half cube's sixteen beside one that is full are too few; four are enough.
            for (int few : new int[] {3, 4}) {
                n[0] = 0;
                Carving carving = stone(thin, i -> low.test(i) || all.middle(i).x > 0.5 && all.middle(i).y > 0.5 && all.middle(i).z > 0.5 && n[0]++ < few);
                assertEquals(few == 4 ? 0b1000_0001 : 1, carving.halves(), few + " pieces");
            }
            assertEquals(0b1000_0000, stone(thin, i -> i == 127).halves(), "one piece alone is its half cube");
        }
    }

    @Test
    void aLookIsTheSameHoweverItWasCut() {
        Carving all = stone(Direction.Axis.Y, i -> true);
        Carving once = all.with(i -> i < 40, null);
        Carving bits = all;
        for (int i = 39; i >= 0; i--) {
            int piece = i;
            bits = bits.with(p -> p == piece, null);
        }
        assertEquals(once, bits);
        assertEquals(once.hashCode(), bits.hashCode());
        assertEquals(88, once.count());
        assertNull(once.at(39));
        assertNotEquals(once, all);
        assertNotEquals(all, stone(Direction.Axis.Z, i -> true), "thin another way");
        // The last of a block's pieces takes its name off the list.
        Carving two = of(Direction.Axis.Y, i -> i < 100, i -> true);
        assertEquals(java.util.Map.of(block("stone"), 100, block("glass"), 28), two.counts());
        assertEquals(java.util.List.of(block("glass")), two.with(i -> i < 100, null).materials());
        assertEquals(0, two.with(i -> true, null).count());
    }

    /** 128 blocks in one: the numbers of its pieces go past what a signed byte holds. */
    @Test
    void everyPieceMayBeOfItsOwnBlock() {
        Carving.Material[] by = new Carving.Material[Carving.PIECES];
        for (int i = 0; i < by.length; i++) {
            by[i] = block("block_" + i);
        }
        Carving carving = Carving.of(Direction.Axis.Z, by);
        for (int i = 0; i < by.length; i++) {
            assertEquals(by[i], carving.at(i));
        }
        assertEquals(128, carving.count());
        assertEquals(255, carving.halves());
        assertTrue(carving.whole().isEmpty());
    }

    /** What stands north stands to the {@code facing} side once turned to it, and a turn back undoes it. */
    @Test
    void turnsGoTheWayTheBlockFaces() {
        Vec3 north = new Vec3(0.5, 0.25, 0);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            Vec3 turned = Turns.turn(north, Turns.to(facing));
            assertEquals(new Vec3(0.5 + facing.getStepX() * 0.5, 0.25, 0.5 + facing.getStepZ() * 0.5), turned, "north, facing " + facing);
            assertEquals(facing, Turns.to(facing).rotate(Direction.NORTH));
            Vec3 any = new Vec3(0.125, 0.75, 0.875);
            assertEquals(any, Turns.turn(Turns.turn(any, Turns.to(facing)), Turns.back(facing)));
            VoxelShape shape = stone(Direction.Axis.Y, i -> i % 3 == 0).shape();
            assertEquals(volume(shape), volume(Turns.turn(shape, Turns.to(facing))), 1e-9);
        }
        assertEquals(new Vec3(1, 0, 0.25), Turns.turn(new Vec3(0.25, 0, 0), Rotation.CLOCKWISE_90));
    }
}
