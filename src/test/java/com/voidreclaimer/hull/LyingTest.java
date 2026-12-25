package com.voidreclaimer.hull;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

/** How paint lies on a plate that lies any way itself. */
class LyingTest {
    private static List<Lying> every() {
        List<Lying> every = new ArrayList<>();
        for (Direction facing : Direction.values()) {
            for (int turn = 0; turn < 4; turn++) {
                every.add(new Lying(facing, turn, false));
                every.add(new Lying(facing, turn, true));
            }
        }
        return every;
    }

    /** A block set down as it was made has every way where it was: what is saved on it means the world's own ways. */
    @Test
    void aPlainBlockHasItsWaysWhereTheyWere() {
        for (Direction way : Direction.values()) {
            assertEquals(way, Lying.PLAIN.world(way));
        }
    }

    @Test
    void theWaysOfATurnedBlockAreTakenToTheWorldAndBack() {
        for (Lying block : every()) {
            for (Direction way : Direction.values()) {
                assertEquals(way, block.local(block.world(way)), block + " " + way);
                assertEquals(block.world(way).getOpposite(), block.world(way.getOpposite()), block + " " + way);
            }
            assertEquals(6, List.of(Direction.values()).stream().map(block::world).distinct().count(), block.toString());
        }
    }

    /** What a mirror turned round has its right on the other hand, its top where it was. */
    @Test
    void aFlippedOneIsTheOtherWayRound() {
        for (Direction facing : Direction.values()) {
            for (int turn = 0; turn < 4; turn++) {
                Lying plain = new Lying(facing, turn, false);
                Lying flipped = new Lying(facing, turn, true);
                assertEquals(plain.right().getOpposite(), flipped.right(), plain.toString());
                assertEquals(plain.side(0), flipped.side(0), plain.toString());
            }
        }
    }

    /** A painted side of a turned block has its top and its right where the block's own turn takes them. */
    @Test
    void aSideLiesAsItsBlockTakesIt() {
        for (Lying block : every()) {
            for (Lying side : every()) {
                Lying now = side.within(block);
                assertEquals(block.world(side.facing()), now.facing(), side + " on " + block);
                assertEquals(block.world(side.right()), now.right(), side + " on " + block);
                for (int k = 0; k < 4; k += 2) {
                    assertEquals(block.world(side.side(k)), now.side(k), side + " on " + block);
                }
                assertEquals(side, now.onto(block), side + " on " + block);
            }
        }
    }
}
