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

/** The Lifter's two looks have the bones code turns by name; raised, its hands stand a block apart, and empty, they lie on the shoulders of both Divers. */
class LifterLookTest {
    private static Map<String, JsonObject> bones(String look) throws IOException {
        try (InputStream in = LifterLookTest.class.getResourceAsStream("/assets/void_reclaimer/geo/" + look + ".geo.json")) {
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

    /** The middle of {@code name}'s cubes, in the model file's own axes, with the hands at rest or as made. */
    private static Vector3f middle(Map<String, JsonObject> bones, String name, boolean resting) {
        Vector3f sum = new Vector3f();
        JsonArray cubes = bones.get(name).getAsJsonArray("cubes");
        for (JsonElement cube : cubes) {
            sum.add(vector(cube.getAsJsonObject(), "origin")).add(vector(cube.getAsJsonObject(), "size").mul(0.5f));
        }
        sum.div(cubes.size());
        Matrix4f pose = new Matrix4f();
        for (String at = name; at != null; at = bones.get(at).has("parent") ? bones.get(at).get("parent").getAsString() : null) {
            Vector3f turn = resting && LifterLook.RESTING.containsKey(at) ? new Vector3f(LifterLook.RESTING.get(at)) : vector(bones.get(at), "rotation");
            Vector3f pivot = vector(bones.get(at), "pivot");
            // GeckoLib turns by -x, -y and z in axes whose x is mirrored; in the file's own that is -x, y and -z.
            pose = new Matrix4f().translate(pivot).rotateZ((float) Math.toRadians(-turn.z)).rotateY((float) Math.toRadians(turn.y)).rotateX((float) Math.toRadians(-turn.x))
                    .translate(pivot.negate(new Vector3f())).mul(pose);
        }
        return pose.transformPosition(sum);
    }

    /** Where {@code point} of a pack's model stands on the Diver: at its rig's place for a pack, in the Diver's own model. */
    private static Vector3f worn(Map<String, JsonObject> diver, String rig, Vector3f point) throws IOException {
        try (InputStream in = LifterLookTest.class.getResourceAsStream("/assets/void_reclaimer/body_rigs/" + rig + ".json")) {
            assertNotNull(in, rig);
            JsonObject place = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject()
                    .getAsJsonObject("section_places").getAsJsonObject("pack");
            return new Vector3f(point).rotateY((float) Math.toRadians(place.get("yaw").getAsFloat())).mul(place.get("scale").getAsFloat())
                    .add(vector(place, "offset")).add(vector(diver.get(place.get("bone").getAsString()), "pivot"));
        }
    }

    @Test
    void bothLooksRaiseTheirHandsToTheLoad() throws IOException {
        for (String look : new String[] {"lifter_pack", "lifter_pack_mk2"}) {
            Map<String, JsonObject> bones = bones("section/" + look);
            assertTrue(bones.keySet().containsAll(LifterLook.RESTING.keySet()) && bones.containsKey(LifterLook.LOAD), look + " has " + bones.keySet());
            Vector3f load = vector(bones.get(LifterLook.LOAD), "pivot");
            for (String hand : new String[] {"hand_l", "hand_r"}) {
                Vector3f up = middle(bones, hand, false);
                assertTrue(up.distance(load) < 9f, look + "'s " + hand + " is raised to " + up + ", and the load is at " + load);
                assertEquals(LifterLook.LOAD_SIZE * 8f, Math.abs(up.x - load.x), 2.5f, look + "'s " + hand + " holds the load's side, at " + up);
            }
        }
    }

    @Test
    void emptyHandsLieOnTheShouldersOfBothDivers() throws IOException {
        for (String look : new String[] {"lifter_pack", "lifter_pack_mk2"}) {
            for (String[] rig : new String[][] {{"diver", "diver_mk1"}, {"diver_mk2", "diver_mk2"}}) {
                Map<String, JsonObject> diver = bones("entity/" + rig[1]);
                for (String side : new String[] {"l", "r"}) {
                    Vector3f hand = worn(diver, rig[0], middle(bones("section/" + look), "hand_" + side, true));
                    Vector3f low = new Vector3f(Float.MAX_VALUE);
                    Vector3f high = new Vector3f(-Float.MAX_VALUE);
                    for (JsonElement cube : diver.get("arm_" + side).getAsJsonArray("cubes")) {
                        Vector3f from = vector(cube.getAsJsonObject(), "origin");
                        low.min(from);
                        high.max(from.add(vector(cube.getAsJsonObject(), "size")));
                    }
                    String where = look + "'s hand_" + side + " lies at " + hand + " on " + rig[1] + ", whose shoulder goes from " + low + " to " + high;
                    assertTrue(hand.x > low.x && hand.x < high.x && hand.z > low.z && hand.z < high.z, where);
                    assertEquals(high.y, hand.y, 1f, where);
                }
            }
        }
    }
}
