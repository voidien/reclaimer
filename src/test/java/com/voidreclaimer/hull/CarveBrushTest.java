package com.voidreclaimer.hull;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.BitSet;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** How much each brush of the Plate Carver takes, and that the carver's pieces are saved as they are. */
class CarveBrushTest {
    /** Every brush falls a block into equal parts, whichever piece is aimed at and whichever face is clicked. */
    @Test
    void aBrushFallsTheBlockIntoEqualParts() {
        for (Direction.Axis thin : CarvingTest.THIN) {
            Carving grid = Carving.empty(thin);
            for (Direction.Axis face : Direction.Axis.values()) {
                for (Direction.Axis row : Direction.Axis.values()) {
                    if (row == face) {
                        continue;
                    }
                    Direction.Axis column = Direction.Axis.values()[3 - face.ordinal() - row.ordinal()];
                    for (CarveBrush brush : CarveBrush.values()) {
                        int size = switch (brush) {
                            case PIECE -> 1;
                            case QUARTER -> 2;
                            case HALF -> 16;
                            case ROW -> grid.size(row);
                            case COLUMN -> grid.size(column);
                            case LAYER -> grid.size(row) * grid.size(column);
                            case COPY, STAMP -> Carving.PIECES;
                        };
                        for (int piece = 0; piece < Carving.PIECES; piece++) {
                            BitSet round = brush.round(grid, piece, face, row);
                            String what = brush + " round " + piece + ", thin along " + thin + ", clicked across " + face + ", its row along " + row;
                            assertEquals(size, round.cardinality(), what);
                            assertTrue(round.get(piece), what + " leaves out the piece aimed at");
                            for (int other = round.nextSetBit(0); other >= 0; other = round.nextSetBit(other + 1)) {
                                assertEquals(round, brush.round(grid, other, face, row), what + " is another part from " + other);
                            }
                        }
                    }
                }
            }
        }
    }

    /** A row runs across, a column up and down and a layer lies in the face: each keeps to its own places. */
    @Test
    void rowsColumnsAndLayersLieAsTheyAreNamed() {
        Carving grid = Carving.empty(Direction.Axis.Z);
        int piece = grid.index(1, 2, 5);
        CarveBrush.ROW.round(grid, piece, Direction.Axis.Z, Direction.Axis.X).stream().forEach(p ->
                assertTrue(grid.place(p, Direction.Axis.Y) == 2 && grid.place(p, Direction.Axis.Z) == 5, "a row has " + p));
        CarveBrush.COLUMN.round(grid, piece, Direction.Axis.Z, Direction.Axis.X).stream().forEach(p ->
                assertTrue(grid.place(p, Direction.Axis.X) == 1 && grid.place(p, Direction.Axis.Z) == 5, "a column has " + p));
        CarveBrush.LAYER.round(grid, piece, Direction.Axis.Z, Direction.Axis.X).stream().forEach(p -> assertEquals(5, grid.place(p, Direction.Axis.Z), "a layer has " + p));
    }

    /** The pieces come back from a save as they were, a gone mod's too, bare names are ours, and a count of none is no entry. */
    @Test
    void theCarversPiecesAreSaved() {
        ResourceLocation gone = ResourceLocation.parse("gone_mod:marble");
        CarverPieces pieces = CarverPieces.NONE.with(ResourceLocation.parse("minecraft:stone"), 40).with(gone, 130).with(ResourceLocation.parse("minecraft:stone"), -40);
        assertEquals(Map.of(gone, 130), pieces.pieces());
        assertEquals(Optional.of(ResourceLocation.parse("minecraft:stone")), pieces.last());
        assertEquals(pieces, CarverPieces.CODEC.parse(NbtOps.INSTANCE, CarverPieces.CODEC.encodeStart(NbtOps.INSTANCE, pieces).getOrThrow()).getOrThrow());
        CompoundTag bare = new CompoundTag();
        CompoundTag held = new CompoundTag();
        held.putInt("hull_plating", 7);
        bare.put("pieces", held);
        assertEquals(7, CarverPieces.CODEC.parse(NbtOps.INSTANCE, bare).getOrThrow().of(ResourceLocation.parse("void_reclaimer:hull_plating")));
        assertEquals(CarverPieces.NONE, CarverPieces.CODEC.parse(NbtOps.INSTANCE, new CompoundTag()).getOrThrow());
    }

    /** A stamp turns with the look: whichever way one looked copying and looks stamping, what was away from the player is away from them again. */
    @Test
    void aStampStandsToTheLookAsTheCopyDid() {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            for (Direction look : Direction.Plane.HORIZONTAL) {
                CarvePattern pattern = new CarvePattern(Carving.empty(Direction.Axis.Y), facing, look);
                assertEquals(facing, pattern.facing(look));
                assertEquals(facing.getClockWise(), pattern.facing(look.getClockWise()));
                assertEquals(facing.getOpposite(), pattern.facing(look.getOpposite()));
                assertEquals(pattern, CarvePattern.CODEC.parse(NbtOps.INSTANCE, CarvePattern.CODEC.encodeStart(NbtOps.INSTANCE, pattern).getOrThrow()).getOrThrow());
            }
        }
        CompoundTag up = (CompoundTag) CarvePattern.CODEC.encodeStart(NbtOps.INSTANCE, new CarvePattern(Carving.empty(Direction.Axis.Y), Direction.EAST, Direction.EAST)).getOrThrow();
        up.putString("facing", "up");
        assertEquals(Direction.NORTH, CarvePattern.CODEC.parse(NbtOps.INSTANCE, up).getOrThrow().facing());
    }
}
