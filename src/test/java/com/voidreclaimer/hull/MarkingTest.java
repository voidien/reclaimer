package com.voidreclaimer.hull;

import static com.voidreclaimer.hull.Marking.EAST;
import static com.voidreclaimer.hull.Marking.NORTH;
import static com.voidreclaimer.hull.Marking.SOUTH;
import static com.voidreclaimer.hull.Marking.WEST;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.hull.MarkingGroup;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

/** The markings: each has its picture and its name, and a line turns to go on from the ones beside it. */
class MarkingTest {
    private static final Marking CORNER = Marking.BUILT_IN.get("line_corner");
    private static final Marking TEE = Marking.BUILT_IN.get("line_tee");

    @Test
    void everyMarkingHasItsPictureAndItsName() throws Exception {
        Path root = Path.of("").toAbsolutePath();
        while (!Files.exists(root.resolve("CLAUDE.md"))) {
            root = root.getParent();
        }
        String lang = Files.readString(root.resolve("src/generated/resources/assets/void_reclaimer/lang/en_us.json"));
        for (Marking marking : Marking.BUILT_IN.values()) {
            for (int wide = 1; wide <= (marking.circle() ? MarkRing.WIDEST : 1); wide++) {
                assertTrue(Files.exists(root.resolve("src/main/resources/assets/void_reclaimer/textures/" + marking.texture(wide).getPath() + ".png")), marking.texture(wide).toString());
            }
            assertTrue(lang.contains("\"marking.void_reclaimer." + marking.name() + "\""), "no name for " + marking.name());
        }
        for (MarkingGroup group : MarkingGroup.values()) {
            assertTrue(lang.contains("\"" + group.nameKey() + "\""), group.nameKey());
        }
    }

    /** What is saved: a name that changes loses its look in every world. */
    @Test
    void theNamesStayAsTheyWereSaved() {
        List<String> names = new ArrayList<>(List.of("line", "dashed_line", "line_corner", "line_tee", "line_cross", "double_line", "double_corner", "hazard_stripes",
                "hazard_corner", "arrow", "arrow_right", "arrow_left", "arrow_both_ways", "chevrons", "caution", "high_voltage", "radiation", "fire", "moving_parts",
                "landing_circle"));
        names.addAll(Arrays.asList("0123456789abcdefghijklmnopqrstuvwxyz".split("")));
        for (String name : names) {
            assertNotNull(Marking.BUILT_IN.get(name), name);
            assertEquals(name, Marking.BUILT_IN.get(name).name(), "saved by its bare name");
        }
        assertEquals(names.size(), Marking.BUILT_IN.size(), "a new marking joins this list");
    }

    @Test
    void aTurnTakesALinesEndsRoundClockwise() {
        assertEquals(EAST | SOUTH, CORNER.arms(0, false));
        assertEquals(SOUTH | WEST, CORNER.arms(1, false));
        assertEquals(WEST | NORTH, CORNER.arms(2, false));
        assertEquals(NORTH | EAST, CORNER.arms(3, false));
        assertEquals(WEST | SOUTH, CORNER.arms(0, true), "a mirrored corner goes the other way");
        assertEquals(EAST | SOUTH | WEST, TEE.arms(0, true));
    }

    @Test
    void aLineGoesOnFromTheOnesBesideIt() {
        assertEquals(0, Marking.LINE.join(0, 0), "as asked with nothing beside it");
        assertEquals(1, Marking.LINE.join(1, 0));
        assertEquals(1, Marking.LINE.join(0, NORTH) & 1, "up and down, to meet a line above it");
        assertEquals(0, Marking.LINE.join(1, WEST) & 1);
        for (int turn = 0; turn < 4; turn++) {
            for (int asked = 0; asked < 4; asked++) {
                assertEquals(turn, CORNER.join(asked, CORNER.arms(turn, false)), "a corner between two lines turns to meet both");
                assertEquals(turn, TEE.join(asked, TEE.arms(turn, false)));
            }
        }
        assertEquals(2, Marking.BUILT_IN.get("arrow").join(2, NORTH | EAST), "an arrow is no line");
    }

    @Test
    void theAskedTurnReadsTheRightWayUp() {
        for (Direction look : Direction.Plane.HORIZONTAL) {
            assertEquals(Direction.UP, top(look, Marking.BUILT_IN.get("a").asked(look, look)), "on a wall a letter is upright");
            assertEquals(look, top(Direction.UP, Marking.BUILT_IN.get("a").asked(Direction.UP, look)), "on a floor its top is away from the one who looks");
            assertEquals(look.getOpposite(), top(Direction.DOWN, Marking.BUILT_IN.get("a").asked(Direction.DOWN, look)));
            for (Direction facing : new Direction[] {Direction.UP, Direction.DOWN}) {
                int turn = Marking.LINE.asked(facing, look);
                assertTrue(OnFace.world(facing, OnFace.SIDES[turn + 1 & 3]).getAxis() == look.getAxis(), "a line runs the way they look");
            }
        }
    }

    private static Direction top(Direction facing, int turn) {
        return OnFace.world(facing, OnFace.SIDES[turn]);
    }
}
