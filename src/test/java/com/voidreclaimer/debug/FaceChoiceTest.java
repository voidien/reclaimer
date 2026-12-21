package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Which face the debug aids take (aim-face, 2026-12-20): the open face nearest the eyes, never a buried one. */
class FaceChoiceTest {
    private static final BlockPos POS = new BlockPos(10, 81, 4);
    /** Eyes well above the block and a little east and south of it. */
    private static final Vec3 EYES = new Vec3(10.5 + 0.8, 81.5 + 3.0, 4.5 + 0.3);
    private static final Set<Direction> ALL = EnumSet.allOf(Direction.class);

    @Test
    void theFacesGoNearestTheEyesFirst() {
        assertEquals(List.of(Direction.UP, Direction.EAST, Direction.SOUTH, Direction.NORTH, Direction.WEST, Direction.DOWN),
                FaceChoice.byNearness(EYES, POS));
    }

    @Test
    void aTieKeepsTheGamesOrderSoTheFirstIsTheOldNearestFace() {
        // Straight above: north, south, west and east are all as near; the game's order keeps north before south, west before east.
        Vec3 above = new Vec3(10.5, 85.0, 4.5);
        assertEquals(List.of(Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.DOWN),
                FaceChoice.byNearness(above, POS));
        for (Vec3 eyes : List.of(EYES, above, new Vec3(3, 70, 9), new Vec3(10.6, 81.4, -2))) {
            Vec3 from = eyes.subtract(Vec3.atCenterOf(POS));
            assertEquals(Direction.getNearest(from.x, from.y, from.z), FaceChoice.byNearness(eyes, POS).get(0), "from " + eyes);
        }
    }

    @Test
    void aBuriedNearestFaceGivesWayToTheNextOpenOne() {
        assertEquals(Direction.UP, FaceChoice.pick(EYES, POS, ALL));
        assertEquals(Direction.EAST, FaceChoice.pick(EYES, POS, EnumSet.complementOf(EnumSet.of(Direction.UP))));
        assertEquals(Direction.SOUTH, FaceChoice.pick(EYES, POS, EnumSet.of(Direction.SOUTH, Direction.WEST, Direction.DOWN)));
        assertEquals(Direction.DOWN, FaceChoice.pick(EYES, POS, EnumSet.of(Direction.DOWN)));
        assertNull(FaceChoice.pick(EYES, POS, EnumSet.noneOf(Direction.class)));
    }

    @Test
    void useTakesANamedFaceOnlyWhenOpenAndTheNearestWhenAllAreBuried() {
        Set<Direction> upBuried = EnumSet.complementOf(EnumSet.of(Direction.UP));
        assertEquals(Direction.WEST, FaceChoice.forUse(EYES, POS, upBuried, Direction.WEST), "an open face named is used, near or not");
        assertNull(FaceChoice.forUse(EYES, POS, upBuried, Direction.UP), "a buried face named is refused");
        assertEquals(Direction.EAST, FaceChoice.forUse(EYES, POS, upBuried, null), "with none named, the open face nearest the eyes");
        assertEquals(Direction.UP, FaceChoice.forUse(EYES, POS, EnumSet.noneOf(Direction.class), null), "all buried: the nearest, as before");
    }

    @Test
    void aFacesCentreIsHalfABlockOutFromTheBlocksCentre() {
        assertEquals(new Vec3(10.5, 82.0, 4.5), FaceChoice.centre(POS, Direction.UP));
        assertEquals(new Vec3(10.5, 81.0, 4.5), FaceChoice.centre(POS, Direction.DOWN));
        assertEquals(new Vec3(10.5, 81.5, 4.0), FaceChoice.centre(POS, Direction.NORTH));
        assertEquals(new Vec3(11.0, 81.5, 4.5), FaceChoice.centre(POS, Direction.EAST));
    }

    @Test
    void theFacesLineNamesWhatBuriesEachAndWhatUseTakes() {
        List<Direction> order = FaceChoice.byNearness(EYES, POS);
        Map<Direction, String> buried = new LinkedHashMap<>();
        buried.put(Direction.UP, "Stone");
        buried.put(Direction.DOWN, "Asteroid Andesite");
        assertEquals("up buried (Stone), east open, south open, north open, west open, down buried (Asteroid Andesite); debug use takes its east face",
                FaceChoice.facesLine(order, buried));
        Map<Direction, String> all = new LinkedHashMap<>();
        for (Direction face : Direction.values()) {
            all.put(face, "Stone");
        }
        assertEquals("up buried (Stone), east buried (Stone), south buried (Stone), north buried (Stone), west buried (Stone), down buried (Stone);"
                + " every face is buried, so debug use takes the nearest, up", FaceChoice.facesLine(order, all));
    }
}
