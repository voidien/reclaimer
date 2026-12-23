package com.voidreclaimer.client.render.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** The Waker's boom between folded, as its models have it, and reaching, with no turn left. */
class WakerPoseTest {
    @Test
    void aJointUnfoldsToNoTurnAtAll() {
        assertEquals(-2.4f, WakerPose.folded(-2.4f, 0.0));
        assertEquals(-1.2f, WakerPose.folded(-2.4f, 0.5), 1e-6f);
        assertEquals(0f, WakerPose.folded(-2.4f, 1.0), 1e-6f);
    }

    /** Both looks have every bone the code moves, and their joints rest folded: with no turn at rest nothing would unfold. */
    @Test
    void bothModelsHaveTheBonesItMoves() throws Exception {
        for (String model : List.of("waker_pack", "waker_pack_mk2")) {
            Map<String, JsonObject> bones = new HashMap<>();
            String json;
            try (var in = WakerPoseTest.class.getResourceAsStream("/assets/void_reclaimer/geo/section/" + model + ".geo.json")) {
                json = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            }
            JsonParser.parseString(json).getAsJsonObject().getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject()
                    .getAsJsonArray("bones").forEach(bone -> bones.put(bone.getAsJsonObject().get("name").getAsString(), bone.getAsJsonObject()));
            for (String joint : WakerPose.JOINTS) {
                assertTrue(Math.abs(bones.get(joint).getAsJsonArray("rotation").get(0).getAsFloat()) > 1f, model + ": " + joint + " rests unfolded");
            }
            assertTrue(bones.keySet().containsAll(List.of("coil", "prong_l", "prong_r", "spark")), model + " has " + bones.keySet());
        }
    }
}
