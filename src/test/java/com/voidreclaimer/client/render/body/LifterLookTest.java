package com.voidreclaimer.client.render.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** The Lifter's two looks have the bones code turns by name; folded, its hands hang together behind the back, and raised, they stand a block apart. */
class LifterLookTest {
    private static Map<String, JsonObject> bones(String look) throws IOException {
        try (InputStream in = LifterLookTest.class.getResourceAsStream("/assets/void_reclaimer/geo/section/" + look + ".geo.json")) {
            assertNotNull(in, look);
            Map<String, JsonObject> bones = new HashMap<>();
            for (JsonElement bone : JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject()
                    .getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones")) {
                bones.put(bone.getAsJsonObject().get("name").getAsString(), bone.getAsJsonObject());
            }
            return bones;
        }
    }

    private static Vector3f vector(JsonObject from, String key) {
        JsonArray at = from.getAsJsonArray(key);
        return at == null ? new Vector3f() : new Vector3f(at.get(0).getAsFloat(), at.get(1).getAsFloat(), at.get(2).getAsFloat());
    }

    /** The middle of {@code name}'s cubes, in the model file's own axes, with the arms folded or as made. */
    private static Vector3f middle(Map<String, JsonObject> bones, String name, boolean folded) {
        Vector3f sum = new Vector3f();
        JsonArray cubes = bones.get(name).getAsJsonArray("cubes");
        for (JsonElement cube : cubes) {
            sum.add(vector(cube.getAsJsonObject(), "origin")).add(vector(cube.getAsJsonObject(), "size").mul(0.5f));
        }
        sum.div(cubes.size());
        Matrix4f pose = new Matrix4f();
        for (String at = name; at != null; at = bones.get(at).has("parent") ? bones.get(at).get("parent").getAsString() : null) {
            Vector3f turn = folded && LifterLook.FOLDED.containsKey(at) ? new Vector3f(LifterLook.FOLDED.get(at)) : vector(bones.get(at), "rotation");
            Vector3f pivot = vector(bones.get(at), "pivot");
            // GeckoLib turns by -x, -y and z in axes whose x is mirrored; in the file's own that is -x, y and -z.
            pose = new Matrix4f().translate(pivot).rotateZ((float) Math.toRadians(-turn.z)).rotateY((float) Math.toRadians(turn.y)).rotateX((float) Math.toRadians(-turn.x))
                    .translate(pivot.negate(new Vector3f())).mul(pose);
        }
        return pose.transformPosition(sum);
    }

    @Test
    void bothLooksRaiseTheirHandsToTheLoadAndFoldThemBehindTheBack() throws IOException {
        for (String look : new String[] {"lifter_pack", "lifter_pack_mk2"}) {
            Map<String, JsonObject> bones = bones(look);
            assertTrue(bones.keySet().containsAll(LifterLook.FOLDED.keySet()) && bones.containsKey(LifterLook.LOAD), look + " has " + bones.keySet());
            Vector3f load = vector(bones.get(LifterLook.LOAD), "pivot");
            for (String hand : new String[] {"hand_l", "hand_r"}) {
                Vector3f up = middle(bones, hand, false);
                Vector3f down = middle(bones, hand, true);
                assertTrue(up.distance(load) < 9f, look + "'s " + hand + " is raised to " + up + ", and the load is at " + load);
                assertEquals(LifterLook.LOAD_SIZE * 8f, Math.abs(up.x - load.x), 2.5f, look + "'s " + hand + " holds the load's side, at " + up);
                assertTrue(down.y < 3f && down.y > -12f, look + "'s " + hand + " is folded down to " + down);
                assertTrue(down.z > 0f, look + "'s " + hand + " is behind the plate, at " + down);
            }
        }
    }
}
