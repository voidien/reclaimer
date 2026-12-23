package com.voidreclaimer.hull;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.nbt.NbtOps;
import org.junit.jupiter.api.Test;

/** Which blocks a Plate Carver remembers and which of them it stamps, as they are copied, picked and forgotten. The game itself is not started. */
class CarvePatternsTest {
    /** A copy of the block with only piece {@code i}, seen looking {@code look}. */
    private static CarvePattern copy(int i, Direction look) {
        return new CarvePattern(CarvingTest.stone(Direction.Axis.Y, piece -> piece == i), Direction.NORTH, look);
    }

    private static CarvePatterns of(int count) {
        CarvePatterns all = CarvePatterns.NONE;
        for (int i = 0; i < count; i++) {
            all = all.with(copy(i, Direction.NORTH));
        }
        return all;
    }

    /** The pieces the patterns are of, in their order. */
    private static List<Integer> kept(CarvePatterns patterns) {
        return patterns.patterns().stream().map(each -> java.util.stream.IntStream.range(0, Carving.PIECES).filter(piece -> each.carving().at(piece) != null).findFirst().orElse(-1)).toList();
    }

    @Test
    void aCopyIsAddedAndPicked() {
        assertNull(CarvePatterns.NONE.now());
        CarvePatterns three = of(3);
        assertEquals(List.of(0, 1, 2), kept(three));
        assertEquals(copy(2, Direction.NORTH), three.now());
        assertEquals(copy(0, Direction.NORTH), three.pick(0).now());
    }

    /** Copied again, from another side too, a block has no second place: it is picked, and stands as it was seen last. */
    @Test
    void aBlockCopiedAgainIsOnlyPicked() {
        CarvePatterns again = of(CarvePatterns.MOST).with(copy(3, Direction.EAST));
        assertFalse(of(CarvePatterns.MOST).fullFor(copy(3, Direction.EAST)));
        assertEquals(kept(of(CarvePatterns.MOST)), kept(again));
        assertEquals(3, again.picked());
        assertEquals(Direction.EAST, again.now().look());
    }

    /** Full, it lets its oldest go, but never the one that was picked. */
    @Test
    void aFullOneForgetsItsOldest() {
        CarvePatterns full = of(CarvePatterns.MOST);
        CarvePattern more = copy(100, Direction.NORTH);
        assertFalse(of(CarvePatterns.MOST - 1).fullFor(more));
        assertTrue(full.fullFor(more));
        assertEquals(List.of(1, 2, 3, 4, 5, 6, 7, 100), kept(full.with(more)));
        assertEquals(List.of(0, 2, 3, 4, 5, 6, 7, 100), kept(full.pick(0).with(more)));
        assertSame(more, full.pick(0).with(more).now());
    }

    @Test
    void whatIsForgottenLeavesTheOnePickedAlone() {
        CarvePatterns five = of(5).pick(2);
        for (int gone = 0; gone < 5; gone++) {
            CarvePatterns left = five.without(gone);
            List<Integer> want = new ArrayList<>(List.of(0, 1, 2, 3, 4));
            want.remove(gone);
            assertEquals(want, kept(left));
            assertEquals(copy(gone == 2 ? 3 : 2, Direction.NORTH), left.now(), "without " + gone);
        }
        assertEquals(copy(3, Direction.NORTH), of(5).without(4).now(), "the last one picked and forgotten");
        assertNull(of(1).without(0).now());
    }

    /** A sender may claim any number of blocks: more than there are pieces is refused before one of them is read. */
    @Test
    void aCarvingOfTooManyBlocksIsRefusedAtOnce() {
        var sent = io.netty.buffer.Unpooled.buffer();
        sent.writeBoolean(true);
        net.minecraft.network.VarInt.write(sent, Carving.PIECES + 1);
        int said = sent.writerIndex();
        sent.writeZero(4_000);
        org.junit.jupiter.api.Assertions.assertThrows(io.netty.handler.codec.DecoderException.class, () -> Carving.STREAM_CODEC.decode(sent));
        assertEquals(said, sent.readerIndex());
    }

    /** One pattern alone, as it was saved first, is read as a list of one; more than fit, or a pick that is none of them, does no harm. */
    @Test
    void whatIsSavedIsRead() {
        CarvePattern one = new CarvePattern(Carving.empty(Direction.Axis.Y), Direction.EAST, Direction.SOUTH);
        CarvePattern other = new CarvePattern(Carving.empty(Direction.Axis.Z), Direction.WEST, Direction.NORTH);
        assertEquals(new CarvePatterns(List.of(one), 0), CarvePatterns.CODEC.parse(NbtOps.INSTANCE, CarvePattern.CODEC.encodeStart(NbtOps.INSTANCE, one).getOrThrow()).getOrThrow());
        CarvePatterns two = CarvePatterns.NONE.with(one).with(other).pick(0);
        assertEquals(two, CarvePatterns.CODEC.parse(NbtOps.INSTANCE, CarvePatterns.CODEC.encodeStart(NbtOps.INSTANCE, two).getOrThrow()).getOrThrow());
        List<CarvePattern> ten = java.util.stream.IntStream.range(0, 10).mapToObj(i -> copy(i, Direction.NORTH)).toList();
        assertEquals(List.of(1, 3, 4, 5, 6, 7, 8, 9), kept(new CarvePatterns(ten, 1)));
        assertEquals(copy(1, Direction.NORTH), new CarvePatterns(ten, 1).now());
        assertEquals(other, new CarvePatterns(List.of(one, other), 77).now());
        assertEquals(one, new CarvePatterns(List.of(one, other), -5).now());
    }
}
