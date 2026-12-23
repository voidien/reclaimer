package com.voidreclaimer.client.render.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * An audit of every module attachment point on the whole-model rigs, from the rig and model files: each one touches the model, a
 * left and right pair mirrors, and neighbours leave room for their modules. A mount placed by eye and off by a few pixels is a block
 * off at a scale of 8.
 */
class BodyRigMountsTest {
    /** How far a module may stand off the model, in pixels. A module grows up from its mount, so its whole height counts. */
    private static final double TOUCHING = 1.6;
    /** The tallest module, in pixels: {@code dust_sensor}. */
    private static final double MODULE_HEIGHT = 5.0;
    /** The widest module's half width, in pixels: {@code dust_sensor}. */
    private static final double MODULE_HALF_WIDTH = 1.95;
    /** Mounts closer than this have modules that sink into each other, in pixels. */
    private static final double MIN_SPACING = 2.8;
    /** The Cogwheel Crown from its foot to the top of its teeth, in pixels. */
    private static final double CROWN_HEIGHT = 2.01;
    /** How far a pair may be from mirroring each other, across, up and along: a hair. */
    private static final double[] PAIR = {0.3, 0.3, 0.3};
    /** The salvaged Diver's halves come from two suits: one tank is bigger and hangs lower, and its left hand is a pincer. */
    private static final double[] SALVAGED_PAIR = {0.3, 1.6, 4.4};

    private record Cube(double[] from, double[] to) {
        double distance(double[] point) {
            double sum = 0;
            for (int i = 0; i < 3; i++) {
                double away = Math.max(Math.max(from[i] - point[i], 0), point[i] - to[i]);
                sum += away * away;
            }
            return Math.sqrt(sum);
        }
    }

    private record Bone(double[] pivot, double[] turn, List<Cube> cubes) {}

    private static JsonObject json(String path) throws Exception {
        var stream = BodyRigMountsTest.class.getResourceAsStream("/assets/void_reclaimer/" + path);
        assertNotNull(stream, path);
        try (var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    private static double[] vector(JsonArray array) {
        return new double[] {array.get(0).getAsDouble(), array.get(1).getAsDouble(), array.get(2).getAsDouble()};
    }

    private static Map<String, Bone> bones(JsonObject rig) throws Exception {
        String model = rig.get("model").getAsString().split(":")[1];
        Map<String, Bone> bones = new HashMap<>();
        for (JsonElement element : json(model).getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones")) {
            JsonObject bone = element.getAsJsonObject();
            List<Cube> cubes = new ArrayList<>();
            if (bone.has("cubes")) {
                for (JsonElement cube : bone.getAsJsonArray("cubes")) {
                    double[] from = vector(cube.getAsJsonObject().getAsJsonArray("origin"));
                    double[] size = vector(cube.getAsJsonObject().getAsJsonArray("size"));
                    cubes.add(new Cube(from, new double[] {from[0] + size[0], from[1] + size[1], from[2] + size[2]}));
                }
            }
            bones.put(bone.get("name").getAsString(), new Bone(bone.has("pivot") ? vector(bone.getAsJsonArray("pivot")) : new double[3],
                    bone.has("rotation") ? vector(bone.getAsJsonArray("rotation")) : new double[3], cubes));
        }
        return bones;
    }

    /** Which way a module on each mount grows, in the model file's axes: up, turned as its bone is at rest. */
    private static Map<String, double[]> ups(JsonObject rig, Map<String, Bone> bones) {
        Map<String, double[]> ups = new HashMap<>();
        for (var entry : rig.getAsJsonObject("mounts").entrySet()) {
            double[] turn = bones.get(entry.getValue().getAsJsonObject().get("bone").getAsString()).turn();
            Vector3d up = new Vector3d(0, 1, 0).rotateX(Math.toRadians(turn[0])).rotateY(Math.toRadians(-turn[1])).rotateZ(Math.toRadians(-turn[2]));
            ups.put(entry.getKey(), new double[] {up.x, up.y, -up.z});
        }
        return ups;
    }

    private static double[] along(double[] point, double[] up, double far) {
        return new double[] {point[0] + up[0] * far, point[1] + up[1] * far, point[2] + up[2] * far};
    }

    /** Each mount's point in the model file's axes. */
    private static Map<String, double[]> mounts(JsonObject rig, Map<String, Bone> bones) {
        Map<String, double[]> points = new HashMap<>();
        for (var entry : rig.getAsJsonObject("mounts").entrySet()) {
            JsonObject mount = entry.getValue().getAsJsonObject();
            Bone bone = bones.get(mount.get("bone").getAsString());
            assertNotNull(bone, entry.getKey() + " follows a bone that is not in the model: " + mount.get("bone"));
            double[] offset = mount.has("offset") ? vector(mount.getAsJsonArray("offset")) : new double[3];
            points.put(entry.getKey(), new double[] {bone.pivot()[0] + offset[0], bone.pivot()[1] + offset[1], bone.pivot()[2] + offset[2]});
        }
        return points;
    }

    @ParameterizedTest
    @ValueSource(strings = {"diver", "diver_mk2", "drone", "drone_gyroscope_mk2", "colossus", "knight_mk2", "mech"})
    void everyMountTouchesTheModel(String rigName) throws Exception {
        JsonObject rig = json("body_rigs/" + rigName + ".json");
        Map<String, Bone> bones = bones(rig);
        Map<String, double[]> ups = ups(rig, bones);
        mounts(rig, bones).forEach((name, point) -> {
            double nearest = Double.MAX_VALUE;
            for (double up = 0; up <= MODULE_HEIGHT; up += 0.5) {
                double[] along = along(point, ups.get(name), up);
                for (Bone bone : bones.values()) {
                    for (Cube cube : bone.cubes()) {
                        nearest = Math.min(nearest, cube.distance(along));
                    }
                }
            }
            assertTrue(nearest <= TOUCHING, rigName + " " + name + " floats " + nearest + " px off the model");
        });
    }

    /** A crown is a ring round the head, so a module whose foot is over its rim is clear of it, however near their middles are: the Diver's sensor. */
    private static boolean aboveTheCrown(JsonObject rig, Map.Entry<String, double[]> crown, Map.Entry<String, double[]> other, Map<String, double[]> ups) {
        if (!crown.getKey().endsWith("/void_reclaimer:cogwheel_crown")) {
            return false;
        }
        double[] up = ups.get(crown.getKey()), from = crown.getValue(), foot = other.getValue();
        double over = (foot[0] - from[0]) * up[0] + (foot[1] - from[1]) * up[1] + (foot[2] - from[2]) * up[2];
        return over >= CROWN_HEIGHT * scale(rig, crown.getKey());
    }

    private static double scale(JsonObject rig, String mount) {
        JsonObject place = rig.getAsJsonObject("mounts").getAsJsonObject(mount);
        return place.has("scale") ? place.get("scale").getAsDouble() : 1.0;
    }

    /** Measured between the middles of the two modules, so that two which grow different ways from one place, as on a Diver's tank, are told apart. */
    @ParameterizedTest
    @ValueSource(strings = {"diver", "diver_mk2", "drone", "drone_gyroscope_mk2", "knight_mk2", "mech"})
    void neighboursLeaveRoomForTheirModules(String rigName) throws Exception {
        JsonObject rig = json("body_rigs/" + rigName + ".json");
        Map<String, Bone> bones = bones(rig);
        Map<String, double[]> ups = ups(rig, bones);
        var points = new ArrayList<>(mounts(rig, bones).entrySet());
        for (int i = 0; i < points.size(); i++) {
            for (int j = i + 1; j < points.size(); j++) {
                // One trim's place on two cosmetic mounts is the same spot on purpose: a crown sits on the head whichever mount carries it.
                String item = points.get(i).getKey().replaceFirst("^[^/]*", "");
                if (!item.isEmpty() && points.get(j).getKey().endsWith(item)) {
                    continue;
                }
                double[] a = along(points.get(i).getValue(), ups.get(points.get(i).getKey()), middle(rig, points.get(i).getKey()));
                double[] b = along(points.get(j).getValue(), ups.get(points.get(j).getKey()), middle(rig, points.get(j).getKey()));
                double distance = Math.sqrt(Math.pow(a[0] - b[0], 2) + Math.pow(a[1] - b[1], 2) + Math.pow(a[2] - b[2], 2));
                if (aboveTheCrown(rig, points.get(i), points.get(j), ups) || aboveTheCrown(rig, points.get(j), points.get(i), ups)) {
                    continue;
                }
                // A place written for one item knows that item's size there, so a small crown needs less room than any module might.
                double room = item.isEmpty() && !points.get(j).getKey().contains("/") ? MIN_SPACING
                        : MIN_SPACING * (scale(rig, points.get(i).getKey()) + scale(rig, points.get(j).getKey())) / 2.0;
                assertTrue(distance >= room, rigName + ": " + points.get(i).getKey() + " and " + points.get(j).getKey() + " are " + distance + " px apart");
            }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"diver", "diver_mk2", "drone", "drone_gyroscope_mk2", "colossus", "knight_mk2", "mech"})
    void leftAndRightMountsMirrorEachOther(String rigName) throws Exception {
        JsonObject rig = json("body_rigs/" + rigName + ".json");
        Map<String, double[]> points = mounts(rig, bones(rig));
        double[] off = rigName.equals("diver") ? SALVAGED_PAIR : PAIR;
        points.forEach((name, point) -> {
            String other = name.contains("left") ? name.replace("left", "right") : name.contains("storage_1") ? name.replace("storage_1", "storage_2")
                    : name.contains("sensor_1") ? name.replace("sensor_1", "sensor_2") : null;
            if (other == null || !points.containsKey(other)) {
                return;
            }
            double[] mirror = points.get(other);
            assertEquals(point[0], -mirror[0], off[0], rigName + " " + name + " and " + other + " across");
            assertEquals(point[1], mirror[1], off[1], rigName + " " + name + " and " + other + " up");
            assertEquals(point[2], mirror[2], off[2], rigName + " " + name + " and " + other + " along");
        });
    }

    /** Its shoulder block hangs on the house, not on the arm: it must go when the arm does. */
    @Test
    void theColossussShouldersGoWithItsArms() throws Exception {
        JsonObject sockets = json("body_rigs/colossus.json").getAsJsonObject("sockets");
        assertTrue(sockets.getAsJsonArray("left_upper_arm").toString().contains("shoulder_l"), "the left shoulder would float with no arm");
        assertTrue(sockets.getAsJsonArray("right_upper_arm").toString().contains("shoulder_r"), "the right shoulder would float with no arm");
    }

    @Test
    void theMechsSensorsAndItsCrownAreSmallOnItsHelmAndTurnWithIt() throws Exception {
        for (String rigName : List.of("mech", "knight_mk2")) {
            JsonObject rig = json("body_rigs/" + rigName + ".json");
            JsonObject mounts = rig.getAsJsonObject("mounts");
            for (String name : List.of("head__mount_sensor_1", "head__mount_sensor_2")) {
                JsonObject mount = mounts.getAsJsonObject(name);
                assertEquals("helm", mount.get("bone").getAsString(), rigName + ": " + name + " should turn with the helm");
                assertTrue(mount.get("scale").getAsDouble() * MODULE_HEIGHT <= 3.12, rigName + ": " + name + " would stand taller than the helm");
            }
            assertEquals("helm", parent(rig, mounts.getAsJsonObject("mount_cosmetic_1/void_reclaimer:cogwheel_crown").get("bone").getAsString()), rigName + ": the crown is on the helm");
            assertEquals("chest", parent(rig, mounts.getAsJsonObject("mount_cosmetic_1/void_reclaimer:brass_trim").get("bone").getAsString()), rigName + ": the brass is on the chest");
            assertEquals("chest", mounts.getAsJsonObject("mount_utility_1").get("bone").getAsString(), rigName + ": the utility module would go with an empty back socket");
        }
    }

    /** How far above its mount a module's middle is: half its height at the size it is drawn, but a thruster's nozzle is level with its mount. */
    private static double middle(JsonObject rig, String mount) {
        return mount.contains("mount_thruster_") ? 0.0 : MODULE_HEIGHT / 2 * scale(rig, mount);
    }

    private static String parent(JsonObject rig, String name) throws Exception {
        for (JsonElement bone : json(rig.get("model").getAsString().split(":")[1]).getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones")) {
            if (bone.getAsJsonObject().get("name").getAsString().equals(name)) {
                return bone.getAsJsonObject().get("parent").getAsString();
            }
        }
        throw new AssertionError("no bone " + name);
    }

    /** The Brass Trim lies on the breastplate: each of its pieces touches the chest or the pack, or stands on one that does, and none reaches the arms' room or the belt. */
    @ParameterizedTest
    @ValueSource(strings = {"mech", "knight_mk2"})
    void theBrassTrimLiesOnTheBreastplate(String rigName) throws Exception {
        JsonObject rig = json("body_rigs/" + rigName + ".json");
        Map<String, Bone> bones = bones(rig);
        for (String mount : List.of("mount_cosmetic_1", "pelvis__mount_cosmetic_1")) {
            JsonObject place = rig.getAsJsonObject("mounts").getAsJsonObject(mount + "/void_reclaimer:brass_trim");
            double[] at = mounts(rig, bones).get(mount + "/void_reclaimer:brass_trim");
            int pieces = 0;
            for (JsonElement element : json("geo/module/brass_trim.geo.json").getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones")) {
                if (!element.getAsJsonObject().get("name").getAsString().equals(place.get("part").getAsString())) {
                    continue;
                }
                for (JsonElement cube : element.getAsJsonObject().getAsJsonArray("cubes")) {
                    double[] low = vector(cube.getAsJsonObject().getAsJsonArray("origin"));
                    double[] size = vector(cube.getAsJsonObject().getAsJsonArray("size"));
                    for (int i = 0; i < 3; i++) {
                        low[i] = at[i] + low[i] * scale(rig, mount + "/void_reclaimer:brass_trim");
                    }
                    double off = Double.MAX_VALUE;
                    for (int k = 0; k < 125; k++) {
                        double[] spot = {low[0] + size[0] * (k % 5) / 4, low[1] + size[1] * (k / 5 % 5) / 4, low[2] + size[2] * (k / 25) / 4};
                        off = Math.min(off, Math.min(nearest(bones.get("chest"), spot), nearest(bones.get("pack"), spot)));
                    }
                    // A bolt stands on a corner plate, not on the chest itself.
                    assertTrue(off <= 0.7, rigName + ": a piece of the trim at " + java.util.Arrays.toString(low) + " floats " + off + " px off");
                    assertTrue(Math.max(Math.abs(low[0]), Math.abs(low[0] + size[0])) < 5.5 && low[1] > 14.2, rigName + ": a piece of the trim reaches an arm or the belt");
                    pieces++;
                }
            }
            assertTrue(pieces >= 10, rigName + ": the trim has " + pieces + " pieces");
        }
    }

    private static double nearest(Bone bone, double[] point) {
        return bone.cubes().stream().mapToDouble(cube -> cube.distance(point)).min().orElseThrow();
    }
}
