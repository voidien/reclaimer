package com.voidreclaimer.client.render.body;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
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
import javax.imageio.ImageIO;
import org.joml.Matrix4d;
import org.joml.Vector3d;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The knight moves as a heavy walker in a cape should: read from the files the game reads, with straight lines between the keys as the game draws them.
 * Space here: 16 units a block at the size class's scale of 1, the front at -z.
 */
class KnightRigTest {
    private static final String ASSETS = "/assets/void_reclaimer/";
    /** Room on the renderer's bone list for what the modules add. */
    private static final int MAX_BONES = 56;
    /** Blocks a second of a walking and of a sprinting player: the Mech's size class changes neither. */
    private static final double WALK = 4.317;
    private static final double RUN = 5.612;

    private record Cube(Vector3d low, Vector3d high, Vector3d pivot, Vector3d turn, JsonObject faces) {
        Matrix4d place(Matrix4d bone) {
            return turned(new Matrix4d(bone).translate(pivot), turn).translate(-pivot.x, -pivot.y, -pivot.z);
        }
    }

    private record Bone(String name, String parent, Vector3d pivot, Vector3d turn, List<Cube> cubes) {
    }

    private static JsonObject json(String path) throws IOException {
        try (InputStream in = KnightRigTest.class.getResourceAsStream(ASSETS + path)) {
            assertNotNull(in, path);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static BufferedImage picture(String path) throws IOException {
        try (InputStream in = KnightRigTest.class.getResourceAsStream(ASSETS + path)) {
            assertNotNull(in, path);
            return ImageIO.read(in);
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
    private static Map<String, Bone> bones(String rig) throws IOException {
        Map<String, Bone> bones = new LinkedHashMap<>();
        for (JsonElement element : json("geo/entity/" + rig + ".geo.json").getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones")) {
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
                            point(numbers(cube, "pivot")), turn(numbers(cube, "rotation")), cube.getAsJsonObject("uv")));
                }
            }
            String name = bone.get("name").getAsString();
            bones.put(name, new Bone(name, bone.has("parent") ? bone.get("parent").getAsString() : null,
                    point(numbers(bone, "pivot")), turn(numbers(bone, "rotation")), cubes));
        }
        return bones;
    }

    private static JsonObject animation(String rig, String name) throws IOException {
        JsonObject animation = json("animations/entity/" + rig + ".animation.json").getAsJsonObject("animations")
                .getAsJsonObject("animation.void_reclaimer." + rig + "." + name);
        assertNotNull(animation, rig + " has no " + name);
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

    @ParameterizedTest
    @ValueSource(strings = {"knight_mk1", "knight_mk2"})
    void itStandsOnTheGroundAsTallAsAPlayer(String rig) throws IOException {
        Map<String, Bone> bones = bones(rig);
        assertTrue(bones.size() <= MAX_BONES, rig + " has " + bones.size() + " bones");
        Map<String, Matrix4d> rest = pose(bones, JsonParser.parseString("{\"bones\":{}}").getAsJsonObject(), 0);
        double low = Double.MAX_VALUE;
        double high = -Double.MAX_VALUE;
        for (Bone bone : bones.values()) {
            if (bone.name().startsWith("fx_") || bone.name().startsWith("mount_")) {
                continue;
            }
            for (Cube cube : bone.cubes()) {
                for (int i = 0; i < 8; i++) {
                    double y = corner(cube, cube.place(rest.get(bone.name())), i).y;
                    low = Math.min(low, y);
                    high = Math.max(high, y);
                }
            }
        }
        assertEquals(0, low, 0.1, rig + ": its soles are not on the ground");
        assertEquals(1.8 * 16, high, 1.6, rig + ": a body of 1.8 blocks");
    }

    private static Vector3d corner(Cube cube, Matrix4d place, int i) {
        return place.transformPosition(new Vector3d((i & 1) == 0 ? cube.low().x : cube.high().x,
                (i & 2) == 0 ? cube.low().y : cube.high().y, (i & 4) == 0 ? cube.low().z : cube.high().z));
    }

    /** The part of the sole that stands on the ground goes back as fast as the body goes forward. */
    @ParameterizedTest
    @CsvSource({"knight_mk1, walk, " + WALK, "knight_mk2, walk, " + WALK, "knight_mk1, run, " + RUN, "knight_mk2, run, " + RUN})
    void itsFeetDoNotSlide(String rig, String gait, double speed) throws IOException {
        Map<String, Bone> bones = bones(rig);
        JsonObject animation = animation(rig, gait);
        int steps = 216;
        double tick = length(animation) / steps;
        for (String foot : new String[] {"foot_l", "foot_r"}) {
            Bone bone = bones.get(foot);
            double front = 1e9;
            double back = -1e9;
            double sole = 1e9;
            for (Cube cube : bone.cubes()) {
                front = Math.min(front, cube.low().z);
                back = Math.max(back, cube.high().z);
                sole = Math.min(sole, cube.low().y);
            }
            Vector3d[] ends = {new Vector3d(bone.pivot().x, sole, back - 1), new Vector3d(bone.pivot().x, sole, front + 0.4)};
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
                if (down.y < 0.25 && then.y < 0.25) {
                    standing++;
                    slide += Math.abs((then.z - down.z) / tick - speed * 16) / (speed * 16);
                }
            }
            assertTrue(standing > steps * 0.33, rig + " " + gait + ": " + foot + " is on the ground for " + standing + " of " + steps);
            assertTrue(slide / standing < 0.06, rig + " " + gait + ": " + foot + " slides at " + slide / standing + " of its speed");
            assertTrue(lowest > -0.25, rig + " " + gait + ": " + foot + " goes " + -lowest + " into the ground");
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"knight_mk1", "knight_mk2"})
    void theCapeNeverCutsThroughTheLegs(String rig) throws IOException {
        Map<String, Bone> bones = bones(rig);
        for (String name : new String[] {"idle", "idle_long", "walk", "run", "fly", "fly_back", "fly_left", "fly_right", "seated"}) {
            JsonObject animation = animation(rig, name);
            for (int i = 0; i < 48; i++) {
                double time = length(animation) * i / 48;
                Map<String, Matrix4d> pose = pose(bones, animation, time);
                for (Bone cape : bones.values()) {
                    if (!cape.name().startsWith("cape_")) {
                        continue;
                    }
                    for (Cube plate : cape.cubes()) {
                        Matrix4d place = plate.place(pose.get(cape.name()));
                        for (int k = 0; k < 27; k++) {
                            Vector3d spot = new Vector3d(part(plate.low().x, plate.high().x, k % 3), part(plate.low().y, plate.high().y, k / 3 % 3),
                                    part(plate.low().z, plate.high().z, k / 9));
                            place.transformPosition(spot);
                            for (String leg : new String[] {"thigh_l", "thigh_r", "shin_l", "shin_r", "foot_l", "foot_r"}) {
                                for (Cube cube : bones.get(leg).cubes()) {
                                    Vector3d in = cube.place(pose.get(leg)).invert().transformPosition(new Vector3d(spot));
                                    boolean inside = in.x > cube.low().x && in.x < cube.high().x && in.y > cube.low().y && in.y < cube.high().y
                                            && in.z > cube.low().z && in.z < cube.high().z;
                                    assertFalse(inside, rig + " " + name + " at " + time + ": " + cape.name() + " is in " + leg);
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private static double part(double low, double high, int of) {
        return low + (high - low) * of / 2;
    }

    @ParameterizedTest
    @ValueSource(strings = {"knight_mk1", "knight_mk2"})
    void everyLoopEndsWhereItBeganAndNoFlameBurnsOnFoot(String rig) throws IOException {
        for (var entry : json("animations/entity/" + rig + ".animation.json").getAsJsonObject("animations").entrySet()) {
            JsonObject animation = entry.getValue().getAsJsonObject();
            boolean flying = entry.getKey().contains(".fly");
            for (var bone : animation.getAsJsonObject("bones").entrySet()) {
                for (var channel : bone.getValue().getAsJsonObject().entrySet()) {
                    TreeMap<Double, double[]> keys = keys(channel.getValue().getAsJsonObject());
                    String where = entry.getKey() + " " + bone.getKey() + " " + channel.getKey();
                    assertEquals(0, keys.firstKey(), 1e-6, where);
                    assertEquals(length(animation), keys.lastKey(), 1e-3, where);
                    assertArrayEquals(keys.firstEntry().getValue(), keys.lastEntry().getValue(), 0.02, where + " jumps at the seam");
                }
            }
            if (!entry.getKey().endsWith(".swing")) {
                for (String flame : new String[] {"fx_flame_back_l", "fx_flame_back_r", "fx_flame_sole_l", "fx_flame_sole_r"}) {
                    double most = 0;
                    for (int i = 0; i < 16; i++) {
                        most = Math.max(most, at(animation.getAsJsonObject("bones").getAsJsonObject(flame), "scale", length(animation) * i / 16, 1)[1]);
                    }
                    assertEquals(flying, most > 0, entry.getKey() + ": " + flame + " burns at " + most);
                }
            }
        }
    }

    /** The paint layer lies over the texture: the same size, only greys, only on plates, on about a fifth of the body. */
    @ParameterizedTest
    @ValueSource(strings = {"knight_mk1", "knight_mk2"})
    void thePaintLayerCoversAFewPlates(String rig) throws IOException {
        JsonObject spec = json("body_rigs/" + (rig.equals("knight_mk1") ? "mech" : rig) + ".json");
        BufferedImage skin = picture(spec.get("texture").getAsString().split(":")[1]);
        BufferedImage paint = picture(spec.get("paint").getAsString().split(":")[1]);
        assertEquals(skin.getWidth(), paint.getWidth());
        assertEquals(skin.getHeight(), paint.getHeight());
        double painted = 0;
        double all = 0;
        for (int y = 0; y < paint.getHeight(); y++) {
            for (int x = 0; x < paint.getWidth(); x++) {
                int argb = paint.getRGB(x, y);
                if (argb >>> 24 != 0) {
                    int red = argb >> 16 & 255;
                    assertTrue(argb >>> 24 == 255 && red == (argb >> 8 & 255) && red == (argb & 255) && red >= 90, rig + ": not a light grey at " + x + ", " + y);
                    assertEquals(255, skin.getRGB(x, y) >>> 24, rig + ": paint on nothing at " + x + ", " + y);
                }
            }
        }
        for (Bone bone : bones(rig).values()) {
            for (Cube cube : bone.cubes()) {
                for (var face : cube.faces().entrySet()) {
                    JsonArray at = face.getValue().getAsJsonObject().getAsJsonArray("uv");
                    JsonArray size = face.getValue().getAsJsonObject().getAsJsonArray("uv_size");
                    double x = at.get(0).getAsDouble() + size.get(0).getAsDouble() / 2;
                    double y = at.get(1).getAsDouble() + size.get(1).getAsDouble() / 2;
                    double area = Math.abs(size.get(0).getAsDouble() * size.get(1).getAsDouble());
                    all += area;
                    if (paint.getRGB((int) x, (int) y) >>> 24 != 0) {
                        painted += area;
                        assertTrue(bone.name().matches("(cape|tasset|fauld|pauldron)_.*|fore_l"), rig + ": paint on " + bone.name());
                    }
                }
            }
        }
        assertTrue(painted / all > 0.12 && painted / all < 0.34, rig + ": paint on " + painted / all + " of its faces");
    }

    @ParameterizedTest
    @ValueSource(strings = {"knight_mk1", "knight_mk2"})
    void theToolSwingMovesOneArmOnly(String rig) throws IOException {
        assertEquals(Set.of("pauldron_r", "arm_r", "fore_r", "hand_r"), animation(rig, "swing").getAsJsonObject("bones").keySet());
        assertEquals("swing", json("body_rigs/" + (rig.equals("knight_mk1") ? "mech" : rig) + ".json").getAsJsonObject("layers").getAsJsonObject("tool_arm").get("module_work").getAsString());
    }
}
