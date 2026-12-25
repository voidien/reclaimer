package com.voidreclaimer.hull;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class ClutterDriftTest {
    private static final long[] SEEDS = {0, 1, -1, 42, 987_654_321_012L, Long.MIN_VALUE};

    /** However it has wandered and turned, no corner of any look is outside its block, where the block beside would cut into it. */
    @Test
    void nothingEverLeavesItsBlock() throws Exception {
        for (FloatingClutterBlock.Look look : FloatingClutterBlock.Look.values()) {
            float far = 0;
            var model = JsonParser.parseString(new String(ClutterDriftTest.class.getResourceAsStream("/assets/void_reclaimer/models/block/floating_clutter_" + look.getSerializedName() + ".json").readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
            for (JsonElement element : model.getAsJsonArray("elements")) {
                for (int corner = 0; corner < 8; corner++) {
                    Vector3f at = new Vector3f();
                    for (int axis = 0; axis < 3; axis++) {
                        at.setComponent(axis, element.getAsJsonObject().getAsJsonArray((corner >> axis & 1) == 0 ? "from" : "to").get(axis).getAsFloat() / 16);
                    }
                    far = Math.max(far, at.sub(0.5f, look.middle, 0.5f).length());
                }
            }
            assertTrue(far + ClutterDrift.REACH <= 0.5f, look + " reaches " + far + " from its middle and drifts " + ClutterDrift.REACH);
        }
        for (long seed : SEEDS) {
            for (int tick = 0; tick < 6000; tick += 7) {
                ClutterDrift drift = ClutterDrift.at(seed, tick);
                assertTrue(Math.max(Math.abs(drift.x()), Math.max(Math.abs(drift.y()), Math.abs(drift.z()))) <= ClutterDrift.REACH, drift.toString());
                assertTrue(Math.abs(drift.pitch()) <= ClutterDrift.LEAN && Math.abs(drift.roll()) <= ClutterDrift.LEAN, drift.toString());
            }
        }
    }

    /** It moves all the time and slowly: under a sixteenth of a block and five degrees in half a second, also where its turn comes round and in an old world. */
    @Test
    void itDriftsSlowlyAndNeverJumps() {
        for (long seed : SEEDS) {
            for (double tick : new double[] {0, 1234, 1_000_000_007.0}) {
                for (int step = 0; step < 4000; step += 10) {
                    ClutterDrift was = ClutterDrift.at(seed, tick + step), is = ClutterDrift.at(seed, tick + step + 10);
                    assertNotEquals(was, is);
                    assertTrue(new Vector3f(was.x(), was.y(), was.z()).distance(new Vector3f(is.x(), is.y(), is.z())) < 1 / 16f, was + " to " + is);
                    float turned = Math.abs(is.yaw() - was.yaw());
                    assertTrue(Math.min(turned, 360 - turned) < 5 && Math.abs(is.pitch() - was.pitch()) < 5, was + " to " + is);
                }
            }
        }
    }

    /** Two side by side do not move as one. */
    @Test
    void eachHasADriftOfItsOwn() {
        ClutterDrift one = ClutterDrift.at(1, 500), two = ClutterDrift.at(2, 500);
        assertNotEquals(one.x(), two.x(), 1e-4f);
        assertNotEquals(one.yaw(), two.yaw(), 1e-2f);
        assertEquals(one, ClutterDrift.at(1, 500));
    }
}
