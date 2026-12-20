package com.voidreclaimer.discovery.comet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.JsonOps;
import com.google.gson.JsonParser;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** A comet's tail (exploration plan item 7): where it is, how dense, and how a pack writes one. */
class CometTailTest {
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final Vec3 HEAD = new Vec3(100, 200, 300);
    private static final CometTail TAIL = CometTail.DEFAULT;

    @Test
    void itPointsAwayFromTheSun() {
        assertEquals(1.0, TAIL.density(HEAD, UP, HEAD), 1e-9, "full at the head");
        assertTrue(TAIL.density(HEAD, UP, HEAD.add(0, -80, 0)) > 0.5, "below the head, the sun being above");
        assertEquals(0.0, TAIL.density(HEAD, UP, HEAD.add(0, 10, 0)), "none on the sun's side");
        Vec3 tilted = new Vec3(1, 1, 0).normalize();
        assertTrue(TAIL.density(HEAD, tilted, HEAD.add(tilted.scale(-100))) > 0.0, "it follows a tilted sun");
        assertEquals(0.0, TAIL.density(HEAD, tilted, HEAD.add(0, -100, 0)), "and leaves straight down");
    }

    @Test
    void itThinsAlongAndOutAndEndsAtItsLengthAndRim() {
        double near = TAIL.density(HEAD, UP, HEAD.add(0, -20, 0));
        double far = TAIL.density(HEAD, UP, HEAD.add(0, -140, 0));
        assertTrue(near > far && far > 0.0, near + " then " + far);
        assertEquals(Math.sqrt(1.0 - 0.5), TAIL.density(HEAD, UP, HEAD.add(0, -80, 0)), 1e-9, "halfway on the axis: the root of a half");
        assertEquals(0.0, TAIL.density(HEAD, UP, HEAD.add(0, -160.5, 0)), "past its length");
        // Halfway down the radius is 18: 9 out is a quarter of the rim's square gone.
        assertEquals(Math.sqrt(0.5) * 0.75, TAIL.density(HEAD, UP, HEAD.add(9, -80, 0)), 1e-9);
        assertEquals(0.0, TAIL.density(HEAD, UP, HEAD.add(18.01, -80, 0)), "past the rim");
        assertTrue(TAIL.density(HEAD, UP, HEAD.add(5.9, 0, 0)) > 0.0, "at the head it is 6 wide");
        assertEquals(0.0, TAIL.density(HEAD, UP, HEAD.add(6.01, 0, 0)));
    }

    @Test
    void itsReachCoversEveryPointOfIt() {
        for (int along = 0; along <= 160; along += 4) {
            for (int out = 0; out <= 30; out += 2) {
                Vec3 point = HEAD.add(out, -along, 0);
                if (TAIL.density(HEAD, UP, point) > 0.0) {
                    assertTrue(point.distanceTo(HEAD) <= TAIL.reach(), point + " lies past the reach " + TAIL.reach());
                }
            }
        }
    }

    @Test
    void aPackMayLeaveOutAnyFieldAndAnEndNoNarrowerThanTheHead() {
        assertEquals(TAIL, CometTail.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{}")).getOrThrow());
        assertEquals(new CometTail(300, 6, 30), CometTail.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"length\": 300}")).getOrThrow());
        assertEquals(new CometTail(160, 10, 10), CometTail.CODEC.parse(JsonOps.INSTANCE,
                JsonParser.parseString("{\"head_radius\": 10, \"end_radius\": 4}")).getOrThrow(), "a narrowing end is read as the head's");
        assertTrue(CometTail.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"length\": 0}")).isError(), "no tail of no length");
    }
}
