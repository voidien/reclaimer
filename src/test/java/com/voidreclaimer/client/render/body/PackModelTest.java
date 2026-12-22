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
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.joml.Matrix4d;
import org.joml.Vector3d;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The models of the Diver's four packs, both looks of each: what moves is a tree of bones apart from what stays on the back, so the game can
 * turn it, hide it or draw it alone. The back of what stays lies on the hatch, which is z 0 of the file, and all of it stands out to +z.
 */
class PackModelTest {
    /** How far a plate may sink into the hatch: its own hair and no more, in the file's units. */
    private static final double SUNK = 0.25;
    /** How far what moves stays off the hatch at least: past the back plate's own back, so only the plate touches the Diver. */
    private static final double CLEAR = 0.9;
    private static final double[] ENDS = {0, 1};
    /** Bones with nothing on them: only a place. */
    private static final Set<String> PLACES = Set.of("load");

    /**
     * A pack as the game will turn it.
     *
     * @param stays the bone that stays on the back
     * @param plate how high its back plate is at least
     * @param moves the other bones and what each hangs on, "" for the root
     */
    private record Pack(String id, String stays, double plate, Map<String, String> moves) {
    }

    private static final List<Pack> PACKS = List.of(
            new Pack("runner_pack", "cradle", 7, Map.of("bot", "", "fan_l", "bot", "fan_r", "bot", "arm_l", "bot", "arm_r", "bot", "crate", "bot")),
            new Pack("waker_pack", "frame", 7, Map.of("coil", "", "boom", "", "fore", "boom", "contact", "fore", "prong_l", "contact", "prong_r", "contact", "spark", "contact")),
            new Pack("crew_pack", "case", 6.5, Map.of("lid", "", "mast", "", "top", "mast", "ring", "top")),
            new Pack("lifter_pack", "hinge", 6.5, Map.of("cog", "", "arm_l", "", "fore_l", "arm_l", "hand_l", "fore_l", "arm_r", "", "fore_r", "arm_r", "hand_r", "fore_r", "load", "")));

    /** Every pack, salvaged and clean. */
    static Stream<Arguments> looks() {
        return PACKS.stream().flatMap(pack -> Stream.of(Arguments.of(pack.id, pack), Arguments.of(pack.id + "_mk2", pack)));
    }

    private static Map<String, JsonObject> bones(String id) throws IOException {
        String path = "/assets/void_reclaimer/geo/section/" + id + ".geo.json";
        var in = PackModelTest.class.getResourceAsStream(path);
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

    /** A turn of the file about a pivot. Those about x and z go the other way round, as the game reads them. */
    private static Matrix4d turn(JsonObject turned) {
        Matrix4d turn = new Matrix4d();
        if (turned.has("rotation")) {
            Vector3d pivot = vector(turned.get("pivot"));
            Vector3d angle = vector(turned.get("rotation"));
            turn.translate(pivot).rotateZ(Math.toRadians(-angle.z)).rotateY(Math.toRadians(angle.y)).rotateX(Math.toRadians(-angle.x)).translate(-pivot.x, -pivot.y, -pivot.z);
        }
        return turn;
    }

    /** Where a bone stands at rest: its own turn, inside those of all it hangs on. */
    private static Matrix4d stand(Map<String, JsonObject> bones, String name) {
        JsonObject bone = bones.get(name);
        Matrix4d under = bone.has("parent") ? stand(bones, bone.get("parent").getAsString()) : new Matrix4d();
        return under.mul(turn(bone));
    }

    /** The corner of least and the corner of greatest x, y and z of a cube on a bone that stands so. */
    private static Vector3d[] span(Matrix4d stand, JsonObject cube) {
        Vector3d origin = vector(cube.get("origin"));
        Vector3d size = vector(cube.get("size"));
        Matrix4d at = new Matrix4d(stand).mul(turn(cube));
        Vector3d[] range = {new Vector3d(Double.MAX_VALUE), new Vector3d(-Double.MAX_VALUE)};
        for (double x : ENDS) {
            for (double y : ENDS) {
                for (double z : ENDS) {
                    Vector3d corner = at.transformPosition(new Vector3d(origin.x + x * size.x, origin.y + y * size.y, origin.z + z * size.z));
                    range[0].min(corner);
                    range[1].max(corner);
                }
            }
        }
        return range;
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("looks")
    void whatMovesIsATreeApartFromWhatStays(String id, Pack pack) throws IOException {
        Map<String, String> parents = new LinkedHashMap<>();
        for (Map.Entry<String, JsonObject> bone : bones(id).entrySet()) {
            parents.put(bone.getKey(), bone.getValue().has("parent") ? bone.getValue().get("parent").getAsString() : "");
            assertEquals(!bone.getKey().equals(id) && !PLACES.contains(bone.getKey()), bone.getValue().has("cubes"), id + ": cubes on " + bone.getKey());
        }
        Map<String, String> expected = new HashMap<>(Map.of(id, "", pack.stays, id));
        pack.moves.forEach((bone, parent) -> expected.put(bone, parent.isEmpty() ? id : parent));
        assertEquals(expected, parents);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("looks")
    void itsPlateLiesFlatOnTheHatchAndAllOfItStandsOut(String id, Pack pack) throws IOException {
        Map<String, JsonObject> bones = bones(id);
        Vector3d low = new Vector3d(Double.MAX_VALUE);
        Vector3d high = new Vector3d(-Double.MAX_VALUE);
        for (Map.Entry<String, JsonObject> bone : bones.entrySet()) {
            boolean stays = bone.getKey().equals(pack.stays);
            for (JsonElement element : bone.getValue().has("cubes") ? bone.getValue().getAsJsonArray("cubes") : new JsonArray()) {
                JsonObject cube = element.getAsJsonObject();
                Vector3d[] span = span(stand(bones, bone.getKey()), cube);
                assertTrue(span[0].z > -SUNK, id + ": a cube of " + bone.getKey() + " goes " + -span[0].z + " into the Diver's back");
                assertTrue(stays || span[0].z > CLEAR, id + ": " + bone.getKey() + " touches the Diver's back, " + span[0].z);
                Vector3d angle = cube.has("rotation") ? vector(cube.get("rotation")) : new Vector3d();
                if (stays && angle.x == 0 && angle.y == 0 && span[0].z <= 0) {
                    low.min(span[0]);
                    high.max(span[1]);
                }
            }
        }
        assertTrue(high.x - low.x > 4 && high.y - low.y > pack.plate, id + ": no back plate on the hatch, only " + (high.x - low.x) + " by " + (high.y - low.y));
    }

    @ParameterizedTest
    @ValueSource(strings = {"lifter_pack", "lifter_pack_mk2"})
    void theLiftersHandsHoldTheLoadBetweenThem(String id) throws IOException {
        Map<String, JsonObject> bones = bones(id);
        Vector3d left = stand(bones, "hand_l").transformPosition(vector(bones.get("hand_l").get("pivot")));
        Vector3d right = stand(bones, "hand_r").transformPosition(vector(bones.get("hand_r").get("pivot")));
        assertTrue(left.x > 0 && right.x < 0, id + ": left and right are the Diver's own, " + left.x + ", " + right.x);
        double off = new Vector3d(left).add(right).mul(0.5).distance(vector(bones.get("load").get("pivot")));
        assertTrue(off < 0.01, id + ": the load is " + off + " off the middle of the hands");
    }
}
