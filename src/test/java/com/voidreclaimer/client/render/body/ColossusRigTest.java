package com.voidreclaimer.client.render.body;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.voidreclaimer.api.body.HitBox;
import com.voidreclaimer.api.body.Socket;
import com.voidreclaimer.body.BuiltinBodies;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.joml.Matrix4d;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * The Colossus walks as heavy as it is and its feet stand still: read from the files the game reads, with straight lines between the keys as the game
 * draws them. Space here: 16 units a block at a scale of 1, the front at -z.
 */
class ColossusRigTest {
    private static final String ASSETS = "/assets/void_reclaimer/";
    /** Room on the renderer's bone list for what the modules add. */
    private static final int MAX_BONES = 56;
    /** Blocks a second of a walking and of a sprinting player, before the size class's pace. */
    private static final double WALK = 4.317;
    private static final double RUN = 5.612;

    private record Cube(Vector3d low, Vector3d high, Vector3d pivot, Vector3d turn) {
        Matrix4d place(Matrix4d bone) {
            return turned(new Matrix4d(bone).translate(pivot), turn).translate(-pivot.x, -pivot.y, -pivot.z);
        }
    }

    private record Bone(String name, String parent, Vector3d pivot, Vector3d turn, List<Cube> cubes) {
    }

    private static JsonObject json(String path) throws IOException {
        try (InputStream in = ColossusRigTest.class.getResourceAsStream(ASSETS + path)) {
            assertNotNull(in, path);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static double[] numbers(JsonElement value) {
        JsonArray array = value.isJsonObject() ? value.getAsJsonObject().getAsJsonArray("vector") : value.getAsJsonArray();
        return new double[] {array.get(0).getAsDouble(), array.get(1).getAsDouble(), array.get(2).getAsDouble()};
    }

    private static Vector3d point(double[] file) {
        return new Vector3d(file[0], file[1], -file[2]);
    }

    private static Vector3d turn(double[] file) {
        return new Vector3d(file[0], -file[1], -file[2]);
    }

    private static double[] numbers(JsonObject of, String key) {
        return of.has(key) ? numbers(of.get(key)) : new double[3];
    }

    private static Matrix4d turned(Matrix4d matrix, Vector3d degrees) {
        return matrix.rotateZ(Math.toRadians(degrees.z)).rotateY(Math.toRadians(degrees.y)).rotateX(Math.toRadians(degrees.x));
    }

    /** The bones, a parent before its children. */
    private static Map<String, Bone> bones() throws IOException {
        Map<String, Bone> bones = new LinkedHashMap<>();
        for (JsonElement element : json("geo/entity/colossus.geo.json").getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones")) {
            JsonObject bone = element.getAsJsonObject();
            List<Cube> cubes = new ArrayList<>();
            if (bone.has("cubes")) {
                for (JsonElement each : bone.getAsJsonArray("cubes")) {
                    JsonObject cube = each.getAsJsonObject();
                    double[] origin = numbers(cube, "origin");
                    double[] size = numbers(cube, "size");
                    double grow = cube.has("inflate") ? cube.get("inflate").getAsDouble() : 0;
                    cubes.add(new Cube(new Vector3d(origin[0] - grow, origin[1] - grow, -origin[2] - size[2] - grow),
                            new Vector3d(origin[0] + size[0] + grow, origin[1] + size[1] + grow, -origin[2] + grow),
                            point(numbers(cube, "pivot")), turn(numbers(cube, "rotation"))));
                }
            }
            String name = bone.get("name").getAsString();
            bones.put(name, new Bone(name, bone.has("parent") ? bone.get("parent").getAsString() : null,
                    point(numbers(bone, "pivot")), turn(numbers(bone, "rotation")), cubes));
        }
        return bones;
    }

    private static JsonObject animation(String name) throws IOException {
        JsonObject animation = json("animations/entity/colossus.animation.json").getAsJsonObject("animations")
                .getAsJsonObject("animation.void_reclaimer.colossus." + name);
        assertNotNull(animation, "the Colossus has no " + name);
        return animation;
    }

    private static TreeMap<Double, double[]> keys(JsonObject channel) {
        TreeMap<Double, double[]> keys = new TreeMap<>();
        channel.entrySet().forEach(key -> keys.put(Double.parseDouble(key.getKey()), numbers(key.getValue())));
        return keys;
    }

    private static double[] at(JsonObject bone, String channel, double time, double otherwise) {
        if (bone == null || !bone.has(channel)) {
            return new double[] {otherwise, otherwise, otherwise};
        }
        TreeMap<Double, double[]> keys = keys(bone.getAsJsonObject(channel));
        var before = keys.floorEntry(time);
        var after = keys.higherEntry(time);
        if (before == null || after == null) {
            return before == null ? after.getValue() : before.getValue();
        }
        double part = (time - before.getKey()) / (after.getKey() - before.getKey());
        double[] value = new double[3];
        for (int i = 0; i < 3; i++) {
            value[i] = before.getValue()[i] + (after.getValue()[i] - before.getValue()[i]) * part;
        }
        return value;
    }

    /** Where each bone is at a moment. */
    private static Map<String, Matrix4d> pose(Map<String, Bone> bones, JsonObject animation, double time) {
        JsonObject moved = animation.getAsJsonObject("bones");
        Map<String, Matrix4d> pose = new HashMap<>();
        for (Bone bone : bones.values()) {
            JsonObject keys = moved.getAsJsonObject(bone.name());
            Matrix4d matrix = bone.parent() == null ? new Matrix4d() : new Matrix4d(pose.get(bone.parent()));
            matrix.translate(point(at(keys, "position", time, 0))).translate(bone.pivot());
            turned(matrix, turn(at(keys, "rotation", time, 0)).add(bone.turn()));
            pose.put(bone.name(), matrix.translate(-bone.pivot().x, -bone.pivot().y, -bone.pivot().z));
        }
        return pose;
    }

    private static double length(JsonObject animation) {
        return animation.get("animation_length").getAsDouble();
    }

    /** The body as built, or some of its bones: the low corner, then the high one. Flames and the modules' places do not count. */
    private static Vector3d[] bounds(java.util.function.Predicate<String> which) throws IOException {
        Map<String, Bone> bones = bones();
        Map<String, Matrix4d> rest = pose(bones, JsonParser.parseString("{\"bones\":{}}").getAsJsonObject(), 0);
        Vector3d low = new Vector3d(Double.MAX_VALUE);
        Vector3d high = new Vector3d(-Double.MAX_VALUE);
        for (Bone bone : bones.values()) {
            if (bone.name().startsWith("fx_") || !which.test(bone.name())) {
                continue;
            }
            for (Cube cube : bone.cubes()) {
                for (int i = 0; i < 8; i++) {
                    Vector3d corner = corner(cube, cube.place(rest.get(bone.name())), i);
                    low.min(corner);
                    high.max(corner);
                }
            }
        }
        return new Vector3d[] {low, high};
    }

    private static Vector3d corner(Cube cube, Matrix4d place, int i) {
        return place.transformPosition(new Vector3d((i & 1) == 0 ? cube.low().x : cube.high().x,
                (i & 2) == 0 ? cube.low().y : cube.high().y, (i & 4) == 0 ? cube.low().z : cube.high().z));
    }

    @Test
    void itStandsOnTheGroundNineBlocksTall() throws IOException {
        assertTrue(bones().size() <= MAX_BONES, "it has " + bones().size() + " bones");
        Vector3d[] all = bounds(name -> true);
        assertEquals(0, all[0].y, 0.1, "its soles are not on the ground");
        assertEquals(1.8 * 16, all[1].y, 0.5, "a body of 1.8 blocks at a scale of 1");
    }

    /** The hit boxes were there before the model: each arm section's box lies in the section drawn, and no arm reaches much further out than its boxes do. */
    @Test
    void itsArmsAreWhereTheirHitBoxesAre() throws IOException {
        for (Socket socket : BuiltinBodies.CHASSIS.get(BuiltinBodies.COLOSSUS).sockets()) {
            String side = socket.id().startsWith("left_") ? "_l" : "_r";
            Set<String> names = switch (socket.id().replaceFirst("^(left|right)_", "")) {
                case "upper_arm" -> Set.of("arm" + side, "shoulder" + side);
                case "forearm" -> Set.of("fore" + side);
                case "hand" -> side.equals("_r") ? Set.of("hand_r", "cutter") : Set.of("hand_l", "jaw_f", "jaw_b");
                default -> Set.of();
            };
            if (names.isEmpty()) {
                continue;
            }
            HitBox box = socket.boxes().getFirst();
            Vector3d middle = new Vector3d(box.at().x, box.at().y, -box.at().z).mul(16);
            Vector3d[] drawn = bounds(names::contains);
            for (int i = 0; i < 3; i++) {
                assertTrue(middle.get(i) > drawn[0].get(i) && middle.get(i) < drawn[1].get(i), socket.id() + ": its box's middle " + middle + " is outside " + drawn[0] + " to " + drawn[1]);
            }
            double out = Math.abs(middle.x) + box.size().x * 8;
            assertEquals(out, Math.max(-drawn[0].x, drawn[1].x), 1.0, socket.id() + " reaches further out than its box, or not as far");
        }
    }

    /** The part of the sole that stands on the ground goes back as fast as the body goes forward, at the size class's own pace and size. */
    @ParameterizedTest
    @CsvSource({"walk, " + WALK, "run, " + RUN})
    void itsFeetDoNotSlide(String gait, double player) throws IOException {
        var size = BuiltinBodies.SIZE_CLASSES.get(BuiltinBodies.COLOSSUS_SIZE);
        double speed = player * size.walkPace() * 16 / size.scale();
        Map<String, Bone> bones = bones();
        JsonObject animation = animation(gait);
        int steps = 216;
        double tick = length(animation) / steps;
        for (String foot : new String[] {"foot_l", "foot_r"}) {
            double x = bones.get(foot).pivot().x;
            Vector3d[] ends = {new Vector3d(x, 0, 3.3), new Vector3d(x, 0, -4.7)};
            int standing = 0;
            double slide = 0;
            double lowest = 1e9;
            for (int i = 0; i < steps; i++) {
                Matrix4d now = pose(bones, animation, i * tick).get(foot);
                Matrix4d next = pose(bones, animation, (i + 1) * tick).get(foot);
                Vector3d heel = now.transformPosition(new Vector3d(ends[0]));
                Vector3d toe = now.transformPosition(new Vector3d(ends[1]));
                Vector3d down = heel.y < toe.y ? heel : toe;
                Vector3d then = next.transformPosition(new Vector3d(heel.y < toe.y ? ends[0] : ends[1]));
                lowest = Math.min(lowest, down.y);
                if (down.y < 0.15 && then.y < 0.15) {
                    standing++;
                    slide += Math.abs((then.z - down.z) / tick - speed) / speed;
                }
            }
            assertTrue(standing > steps * 0.45, gait + ": " + foot + " is on the ground for " + standing + " of " + steps);
            assertTrue(slide / standing < 0.06, gait + ": " + foot + " slides at " + slide / standing + " of its speed");
            assertTrue(lowest > -0.15, gait + ": " + foot + " goes " + -lowest + " into the ground");
        }
    }

    @Test
    void everyLoopEndsWhereItBeganAndItsSolesBurnOnlyInFlight() throws IOException {
        for (var entry : json("animations/entity/colossus.animation.json").getAsJsonObject("animations").entrySet()) {
            JsonObject animation = entry.getValue().getAsJsonObject();
            for (var bone : animation.getAsJsonObject("bones").entrySet()) {
                for (var channel : bone.getValue().getAsJsonObject().entrySet()) {
                    TreeMap<Double, double[]> keys = keys(channel.getValue().getAsJsonObject());
                    String where = entry.getKey() + " " + bone.getKey() + " " + channel.getKey();
                    double[] first = keys.firstEntry().getValue();
                    double[] last = keys.lastEntry().getValue().clone();
                    if (bone.getKey().equals("cutter")) { // it may have gone round any number of times
                        last[0] %= 360;
                    }
                    assertEquals(0, keys.firstKey(), 1e-6, where);
                    assertEquals(length(animation), keys.lastKey(), 1e-3, where);
                    assertArrayEquals(first, last, 0.02, where + " jumps at the seam");
                }
            }
            if (!entry.getKey().endsWith(".swing")) {
                for (String flame : new String[] {"fx_flame_sole_l", "fx_flame_sole_r"}) {
                    double[] scale = at(animation.getAsJsonObject("bones").getAsJsonObject(flame), "scale", 0, 1);
                    assertEquals(entry.getKey().contains(".fly"), scale[1] > 0, entry.getKey() + ": " + flame);
                }
            }
        }
    }

    /** Its right arm works alone, over whatever the body does, and the cutter turns only then. */
    @Test
    void theToolSwingMovesOneArmAndRunsItsCutter() throws IOException {
        JsonObject swing = animation("swing").getAsJsonObject("bones");
        assertEquals(Set.of("arm_r", "fore_r", "hand_r", "cutter"), swing.keySet());
        assertTrue(keys(swing.getAsJsonObject("cutter").getAsJsonObject("rotation")).lastEntry().getValue()[0] != 0, "the cutter stands still");
        assertEquals("swing", json("body_rigs/colossus.json").getAsJsonObject("layers").getAsJsonObject("tool_arm").get("module_work").getAsString());
    }

    /** Every module the Colossus's own pieces and the Mech's limbs can carry has a place on it. */
    @Test
    void everyModuleHasAPlace() throws IOException {
        Set<String> places = json("body_rigs/colossus.json").getAsJsonObject("mounts").keySet();
        List<String> wanted = new ArrayList<>(List.of("mount_core_1", "mount_utility_1", "mount_utility_2", "mount_storage_1", "mount_storage_2", "mount_cosmetic_1",
                "pelvis__mount_cosmetic_1", "head__mount_sensor_1", "head__mount_sensor_2", "head__mount_sensor_3", "back__mount_storage_1", "back__mount_storage_2",
                "back__mount_thruster_1"));
        for (String side : List.of("left", "right")) {
            wanted.addAll(List.of(side + "_forearm__mount_tool_1", side + "_hand__mount_tool_1", side + "_hand__mount_tool_2", side + "_shin__mount_thruster_1",
                    side + "_foot__mount_thruster_1"));
        }
        assertEquals(new java.util.TreeSet<>(wanted), new java.util.TreeSet<>(places));
    }
}
