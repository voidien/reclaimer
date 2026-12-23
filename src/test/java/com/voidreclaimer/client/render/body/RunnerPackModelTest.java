package com.voidreclaimer.client.render.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import org.joml.Matrix4d;
import org.joml.Vector3d;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The Runner's model, both looks: the bot is a tree of bones apart from the cradle, so the game can hide it while it is out and draw it
 * alone while it flies, and the crate is a bone of the bot's. The cradle's back lies on the hatch, which is z 0 of the file, and all of
 * it stands out to +z.
 */
class RunnerPackModelTest {
    /** How far a plate may sink into the hatch: its own hair and no more, in the file's units. */
    private static final double SUNK = 0.25;
    private static final double[] ENDS = {0, 1};

    private static Map<String, JsonObject> bones(String id) throws IOException {
        String path = "/assets/void_reclaimer/geo/section/" + id + ".geo.json";
        var in = RunnerPackModelTest.class.getResourceAsStream(path);
        assertNotNull(in, path);
        Map<String, JsonObject> bones = new LinkedHashMap<>();
        try (var reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            for (JsonElement bone : JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones")) {
                bones.put(bone.getAsJsonObject().get("name").getAsString(), bone.getAsJsonObject());
            }
        }
        return bones;
    }

    private static Vector3d vector(JsonElement value) {
        JsonArray array = value.getAsJsonArray();
        return new Vector3d(array.get(0).getAsDouble(), array.get(1).getAsDouble(), array.get(2).getAsDouble());
    }

    /** The least and the greatest z of a cube, its own turn counted. The file's turns about x and z go the other way round, as the game reads them. */
    private static double[] depth(JsonObject cube) {
        Vector3d origin = vector(cube.get("origin"));
        Vector3d size = vector(cube.get("size"));
        Matrix4d turn = new Matrix4d();
        if (cube.has("rotation")) {
            Vector3d pivot = vector(cube.get("pivot"));
            Vector3d angle = vector(cube.get("rotation"));
            turn.translate(pivot).rotateZ(Math.toRadians(-angle.z)).rotateY(Math.toRadians(angle.y)).rotateX(Math.toRadians(-angle.x)).translate(-pivot.x, -pivot.y, -pivot.z);
        }
        double[] range = {Double.MAX_VALUE, -Double.MAX_VALUE};
        for (double x : ENDS) {
            for (double y : ENDS) {
                for (double z : ENDS) {
                    double at = turn.transformPosition(new Vector3d(origin.x + x * size.x, origin.y + y * size.y, origin.z + z * size.z)).z;
                    range[0] = Math.min(range[0], at);
                    range[1] = Math.max(range[1], at);
                }
            }
        }
        return range;
    }

    @ParameterizedTest
    @ValueSource(strings = {"runner_pack", "runner_pack_mk2"})
    void theBotIsATreeApartFromTheCradleAndCarriesTheCrate(String id) throws IOException {
        Map<String, String> parents = new LinkedHashMap<>();
        for (Map.Entry<String, JsonObject> bone : bones(id).entrySet()) {
            parents.put(bone.getKey(), bone.getValue().has("parent") ? bone.getValue().get("parent").getAsString() : "");
            assertTrue(bone.getKey().equals(id) || bone.getValue().has("cubes"), id + ": nothing on " + bone.getKey());
        }
        assertEquals(Map.of(id, "", "cradle", id, "bot", id, "fan_l", "bot", "fan_r", "bot", "arm_l", "bot", "arm_r", "bot", "crate", "bot"), parents);
    }

    @ParameterizedTest
    @ValueSource(strings = {"runner_pack", "runner_pack_mk2"})
    void theCradleLiesFlatOnTheHatchAndAllOfItStandsOut(String id) throws IOException {
        boolean plate = false;
        for (Map.Entry<String, JsonObject> bone : bones(id).entrySet()) {
            for (JsonElement element : bone.getValue().has("cubes") ? bone.getValue().getAsJsonArray("cubes") : new JsonArray()) {
                JsonObject cube = element.getAsJsonObject();
                double[] depth = depth(cube);
                assertTrue(depth[0] > -SUNK, id + ": a cube of " + bone.getKey() + " goes " + -depth[0] + " into the Diver's back");
                assertTrue(bone.getKey().equals("cradle") || depth[0] > 1, id + ": " + bone.getKey() + " touches the Diver's back, " + depth[0]);
                Vector3d size = vector(cube.get("size"));
                plate |= bone.getKey().equals("cradle") && !cube.has("rotation") && depth[0] <= 0 && size.x > 4 && size.y > 7;
            }
        }
        assertTrue(plate, id + ": no back plate on the hatch");
    }
}
