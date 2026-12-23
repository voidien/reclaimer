package com.voidreclaimer.earth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class RelaidTest {
    private static final BlockPos WAS = new BlockPos(1000, 64, -500);
    private static final BlockPos NOW = new BlockPos(-20, 5, 8);

    @Test
    void aBlockAndWhatStandsOnItStayTogetherThroughEveryQuarterTurn() {
        BlockPos chest = WAS.offset(3, 1, -2);
        for (int turns = 0; turns < 4; turns++) {
            Relaid relaid = new Relaid(WAS, NOW, turns);
            assertEquals(NOW, relaid.block(WAS), "the block the turn is about, " + turns + " turns");
            Vec3 onTop = relaid.point(Vec3.atBottomCenterOf(chest.above()));
            assertTrue(onTop.distanceTo(Vec3.atBottomCenterOf(relaid.block(chest).above())) < 1.0e-9, turns + " turns put what stood on the chest at " + onTop
                    + ", the chest at " + relaid.block(chest));
        }
        assertEquals(NOW.offset(3, 1, -2), new Relaid(WAS, NOW, 0).block(chest));
        assertEquals(NOW.offset(-2, 1, -3), new Relaid(WAS, NOW, 1).block(chest));
    }

    @Test
    void oneAfterAnotherIsTheSameAsBothInTurn() {
        BlockPos chest = WAS.offset(3, 1, -2), far = new BlockPos(20_000_512, 80, 20_000_512);
        for (int first = 0; first < 4; first++) {
            for (int second = 0; second < 4; second++) {
                Relaid out = new Relaid(WAS, NOW, first), back = new Relaid(NOW.offset(7, 0, 4), far, second);
                assertEquals(back.block(out.block(chest)), out.then(back).block(chest), first + " turns, then " + second);
                assertEquals(back.face(out.face(Direction.EAST)), out.then(back).face(Direction.EAST), first + " turns, then " + second);
            }
        }
    }

    @Test
    void aFaceAndAWayTurnAsTheBlocksDo() {
        for (int turns = 0; turns < 4; turns++) {
            Relaid relaid = new Relaid(WAS, NOW, turns);
            for (Direction face : Direction.values()) {
                BlockPos beside = relaid.block(WAS.relative(face));
                assertEquals(NOW.relative(relaid.face(face)), beside, face + " after " + turns + " turns");
                Vec3 way = relaid.way(Vec3.atLowerCornerOf(face.getNormal()));
                assertTrue(way.distanceTo(Vec3.atLowerCornerOf(relaid.face(face).getNormal())) < 1.0e-9, face + " as a way after " + turns + " turns: " + way);
            }
        }
        assertEquals(Direction.UP, new Relaid(WAS, NOW, 3).face(Direction.UP));
    }

    @Test
    void theOtherWayGivesTheOldPlaceBack() {
        for (int turns = 0; turns < 4; turns++) {
            Relaid laid = new Relaid(new BlockPos(5, 6, 7), new BlockPos(100, 60, -40), turns);
            BlockPos at = new BlockPos(9, 1, 3);
            assertEquals(at, laid.back().block(laid.block(at)), turns + " quarter turns");
        }
    }
}
