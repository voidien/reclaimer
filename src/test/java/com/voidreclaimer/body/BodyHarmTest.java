package com.voidreclaimer.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class BodyHarmTest {
    @Test
    void nothingFreeMeansNoMove() {
        assertTrue(BodyHarm.nearest(BodyHarm.RELIEF_RADIUS, offset -> false).isEmpty());
    }

    @Test
    void theNearestFreeSpotWinsWhateverTheOrderOfTheSearch() {
        BlockPos two = new BlockPos(0, 2, 0);
        BlockPos three = new BlockPos(3, 0, 0);
        assertEquals(Optional.of(two), BodyHarm.nearest(BodyHarm.RELIEF_RADIUS, offset -> offset.equals(two) || offset.equals(three)));
    }

    @Test
    void nearestMeansByDistanceAndNotByTheCubeShellItIsIn() {
        // A face three blocks off (distance squared 9) is nearer than a corner two blocks off each way (12), though the corner's shell is the smaller one.
        BlockPos corner = new BlockPos(2, 2, 2);
        BlockPos face = new BlockPos(3, 0, 0);
        assertEquals(Optional.of(face), BodyHarm.nearest(BodyHarm.RELIEF_RADIUS, offset -> offset.equals(corner) || offset.equals(face)));
    }

    @Test
    void ofTwoAsNearTheHigherOneWinsSoABodyInAFloorComesUp() {
        BlockPos up = new BlockPos(0, 1, 0);
        BlockPos down = new BlockPos(0, -1, 0);
        BlockPos side = new BlockPos(1, 0, 0);
        assertEquals(Optional.of(up), BodyHarm.nearest(BodyHarm.RELIEF_RADIUS, offset -> offset.equals(up) || offset.equals(down) || offset.equals(side)));
    }

    @Test
    void theOriginIsNeverAskedAndTheRadiusIsRespected() {
        assertTrue(BodyHarm.nearest(BodyHarm.RELIEF_RADIUS, offset -> offset.equals(BlockPos.ZERO)).isEmpty(), "the body's own place is where it is stuck");
        assertTrue(BodyHarm.nearest(BodyHarm.RELIEF_RADIUS, offset -> offset.getX() == BodyHarm.RELIEF_RADIUS + 1).isEmpty());
        assertEquals(Optional.of(new BlockPos(BodyHarm.RELIEF_RADIUS, 0, 0)), BodyHarm.nearest(BodyHarm.RELIEF_RADIUS, offset -> offset.getX() == BodyHarm.RELIEF_RADIUS && offset.getY() == 0 && offset.getZ() == 0));
    }

    @Test
    void aBodyIsLookedAtOnceASecondAndTheWideLookComesEveryFifthSecond() {
        int looks = 0;
        int wide = 0;
        for (int tick = 0; tick < 5 * BodyHarm.RELIEF_TICKS; tick++) {
            if (BodyHarm.due(tick)) {
                looks++;
                if (BodyHarm.wide(tick)) {
                    wide++;
                }
            }
            assertTrue(!BodyHarm.wide(tick) || BodyHarm.due(tick), "a wide look is always on a look tick: " + tick);
        }
        assertEquals(5, looks, "once a second for five seconds");
        assertEquals(1, wide, "one of them wide");
    }
    @Test
    void aSpotTheBodyCanLeaveBeatsANearerOneItCannot() {
        BlockPos pocket = new BlockPos(0, 1, 0);
        BlockPos open = new BlockPos(0, 2, 0);
        var pick = BodyHarm.pick(BodyHarm.offsets(BodyHarm.RELIEF_RADIUS), offset -> offset.equals(pocket) || offset.equals(open), offset -> offset.equals(open));
        assertEquals(Optional.of(new BodyHarm.Pick(open, true)), pick);
    }

    @Test
    void withNoSpotItCanLeaveTheNearestClearOneIsTaken() {
        BlockPos pocket = new BlockPos(0, 1, 0);
        BlockPos far = new BlockPos(0, 5, 0);
        var pick = BodyHarm.pick(BodyHarm.offsets(BodyHarm.RELIEF_RADIUS), offset -> offset.equals(pocket) || offset.equals(far), offset -> false);
        assertEquals(Optional.of(new BodyHarm.Pick(pocket, false)), pick);
    }

    @Test
    void aSpotThatIsNotClearIsNeverPickedHoweverOpenBeyond() {
        assertTrue(BodyHarm.pick(BodyHarm.offsets(BodyHarm.RELIEF_RADIUS), offset -> false, offset -> true).isEmpty());
    }

    @Test
    void aNearLookThatFindsOnlyAPocketLooksOutToTheWideRadiusAtOnce() {
        // L32's shaft: a pocket a block off, and the open shaft four blocks off, past the near look's three.
        BlockPos pocket = new BlockPos(1, 0, 0);
        BlockPos shaft = new BlockPos(0, 4, 0);
        assertEquals(Optional.of(new BodyHarm.Pick(shaft, true)), BodyHarm.look(false, offset -> offset.equals(pocket) || offset.equals(shaft), offset -> offset.equals(shaft)));
        assertEquals(Optional.of(new BodyHarm.Pick(shaft, true)), BodyHarm.look(true, offset -> offset.equals(pocket) || offset.equals(shaft), offset -> offset.equals(shaft)));
    }

    @Test
    void aNearLookThatFindsNothingClearWaitsForTheWideLook() {
        // The wide search is paid once a body has a spot to go to, not every second for a body deep in rock.
        BlockPos far = new BlockPos(0, 5, 0);
        assertTrue(BodyHarm.look(false, offset -> offset.equals(far), offset -> true).isEmpty());
        assertEquals(Optional.of(new BodyHarm.Pick(far, true)), BodyHarm.look(true, offset -> offset.equals(far), offset -> true));
    }

    @Test
    void aSpotIsLeftAlongTwentySixDirectionsStraightUpFirst() {
        assertEquals(26, BodyHarm.DIRECTIONS.size());
        assertEquals(26, new java.util.HashSet<>(BodyHarm.DIRECTIONS).size(), "each direction once");
        assertEquals(new net.minecraft.world.phys.Vec3(0.0, 1.0, 0.0), BodyHarm.DIRECTIONS.get(0));
        for (var direction : BodyHarm.DIRECTIONS) {
            assertEquals(1.0, direction.length(), 1.0E-9, "a unit vector: " + direction);
        }
    }
}
