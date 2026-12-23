package com.voidreclaimer.client.render.body;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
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
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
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
 * The Diver walks on its boots, read from the files the game reads with straight lines between the keys, as the game draws them: a boot on
 * the ground stays where it stands, no move jumps at its seam, and the paint layer lies on plates only. Its front is at +z in the file.
 */
class DiverRigTest {
    private static final String ASSETS = "/assets/void_reclaimer/";
    /** Room on the renderer's bone list for what the modules and a pack add. */
    private static final int MAX_BONES = 56;
    /** The size class's scale the rig is made for: a unit of the file is a sixteenth of a block times this. */
    private static final double SCALE = 0.68;
    /** Blocks a second of a walking and of a sprinting player, before the size class's own pace. */
    private static final double WALK = 4.317;
    private static final double RUN = 5.612;

    private record Bone(String parent, Vector3d pivot, Vector3d turn, JsonArray cubes) {}

    private static InputStream open(String path) {
        InputStream in = DiverRigTest.class.getResourceAsStream(ASSETS + path);
        assertNotNull(in, path);
        return in;
    }

    private static JsonObject json(String path) throws IOException {
        try (InputStream in = open(path)) {
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static BufferedImage picture(JsonObject rig, String key) throws IOException {
        try (InputStream in = open(rig.get(key).getAsString().split(":")[1])) {
            return ImageIO.read(in);
        }
    }

    private static double[] numbers(JsonElement value) {
        JsonArray array = value == null ? null : value.isJsonObject() ? value.getAsJsonObject().getAsJsonArray("vector") : value.getAsJsonArray();
        return array == null ? new double[3] : new double[] {array.get(0).getAsDouble(), array.get(1).getAsDouble(), array.get(2).getAsDouble()};
    }

    /** The bones, a parent before its children, with z turned so the front is at -z and turns read as the game applies them. */
    private static Map<String, Bone> bones(String rig) throws IOException {
        Map<String, Bone> bones = new LinkedHashMap<>();
        for (JsonElement element : json("geo/entity/" + model(rig) + ".geo.json").getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones")) {
            JsonObject bone = element.getAsJsonObject();
            bones.put(bone.get("name").getAsString(), new Bone(bone.has("parent") ? bone.get("parent").getAsString() : null,
                    place(numbers(bone.get("pivot"))), turn(numbers(bone.get("rotation"))), bone.has("cubes") ? bone.getAsJsonArray("cubes") : new JsonArray()));
        }
        return bones;
    }

    private static Vector3d place(double[] file) {
        return new Vector3d(file[0], file[1], -file[2]);
    }

    private static Vector3d turn(double[] file) {
        return new Vector3d(file[0], -file[1], -file[2]);
    }

    /** The model a rig file draws: the body's own file, diver, is the salvaged look, from the Mk II core on it names the clean one. */
    private static String model(String rig) {
        return rig.equals("diver") ? "diver_mk1" : rig;
    }

    private static JsonObject moves(String rig) throws IOException {
        return json("animations/entity/" + model(rig) + ".animation.json").getAsJsonObject("animations");
    }

    private static TreeMap<Double, double[]> keys(JsonObject channel) {
        TreeMap<Double, double[]> keys = new TreeMap<>();
        channel.entrySet().forEach(key -> keys.put(Double.parseDouble(key.getKey()), numbers(key.getValue())));
        return keys;
    }

    /** A move's keys, by bone and channel. */
    private static Map<String, TreeMap<Double, double[]>> channels(JsonObject move) {
        Map<String, TreeMap<Double, double[]>> channels = new HashMap<>();
        move.getAsJsonObject("bones").entrySet().forEach(bone -> bone.getValue().getAsJsonObject().entrySet()
                .forEach(channel -> channels.put(bone.getKey() + " " + channel.getKey(), keys(channel.getValue().getAsJsonObject()))));
        return channels;
    }

    private static double[] at(TreeMap<Double, double[]> keys, double time) {
        if (keys == null) {
            return new double[3];
        }
        var before = keys.floorEntry(time);
        var after = keys.higherEntry(time);
        if (after == null) {
            return before.getValue();
        }
        double part = (time - before.getKey()) / (after.getKey() - before.getKey());
        double[] value = new double[3];
        for (int i = 0; i < 3; i++) {
            value[i] = before.getValue()[i] + (after.getValue()[i] - before.getValue()[i]) * part;
        }
        return value;
    }

    /** Where a bone is at a moment of a move. */
    private static Matrix4d pose(Map<String, Bone> bones, Map<String, TreeMap<Double, double[]>> move, String name, double time) {
        Bone bone = bones.get(name);
        Matrix4d matrix = bone.parent() == null ? new Matrix4d() : pose(bones, move, bone.parent(), time);
        Vector3d turn = turn(at(move.get(name + " rotation"), time)).add(bone.turn());
        return matrix.translate(place(at(move.get(name + " position"), time))).translate(bone.pivot())
                .rotateZ(Math.toRadians(turn.z)).rotateY(Math.toRadians(turn.y)).rotateX(Math.toRadians(turn.x))
                .translate(-bone.pivot().x, -bone.pivot().y, -bone.pivot().z);
    }

    /** The two ends of a boot's sole, heel first. */
    private static Vector3d[] sole(Bone boot) {
        double low = Double.MAX_VALUE;
        double front = Double.MAX_VALUE;
        double back = -Double.MAX_VALUE;
        for (JsonElement each : boot.cubes()) {
            double[] from = numbers(each.getAsJsonObject().get("origin"));
            double[] size = numbers(each.getAsJsonObject().get("size"));
            low = Math.min(low, from[1]);
            front = Math.min(front, -from[2] - size[2]);
            back = Math.max(back, -from[2]);
        }
        return new Vector3d[] {new Vector3d(boot.pivot().x, low, back), new Vector3d(boot.pivot().x, low, front + 0.5)};
    }

    /** The end of the sole that is down goes back as fast as the body goes forward at its size class's {@code walk_pace}, so the boot stays where it stands. */
    @ParameterizedTest
    @CsvSource({"diver, walk, " + WALK, "diver_mk2, walk, " + WALK, "diver, run, " + RUN, "diver_mk2, run, " + RUN})
    void aBootOnTheGroundDoesNotSlide(String rig, String gait, double speed) throws IOException {
        Map<String, Bone> bones = bones(rig);
        JsonObject animation = moves(rig).getAsJsonObject("animation.void_reclaimer." + model(rig) + "." + gait);
        var move = channels(animation);
        double pace = speed * com.voidreclaimer.body.BuiltinBodies.SIZE_CLASSES.get(com.voidreclaimer.body.BuiltinBodies.DIVER_SIZE).walkPace() * 16 / SCALE;
        int steps = 256;
        double tick = animation.get("animation_length").getAsDouble() / steps;
        for (String foot : new String[] {"foot_l", "foot_r"}) {
            Vector3d[] ends = sole(bones.get(foot));
            int standing = 0;
            double slide = 0;
            for (int i = 0; i < steps; i++) {
                Matrix4d now = pose(bones, move, foot, i * tick);
                Matrix4d next = pose(bones, move, foot, (i + 1) * tick);
                Vector3d heel = now.transformPosition(new Vector3d(ends[0]));
                Vector3d toe = now.transformPosition(new Vector3d(ends[1]));
                boolean onHeel = heel.y < toe.y;
                Vector3d down = onHeel ? heel : toe;
                Vector3d then = next.transformPosition(new Vector3d(ends[onHeel ? 0 : 1]));
                assertTrue(down.y > -0.35, rig + " " + gait + ": " + foot + " goes " + -down.y + " into the ground");
                if (down.y < 0.2 && then.y < 0.2) {
                    standing++;
                    slide += Math.abs((then.z - down.z) / tick - pace) / pace;
                }
            }
            assertTrue(standing > steps * 0.2, rig + " " + gait + ": " + foot + " is on the ground for " + standing + " of " + steps);
            assertTrue(slide / standing < 0.06, rig + " " + gait + ": " + foot + " slides at " + slide / standing + " of its speed");
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"diver", "diver_mk2"})
    void bothBootsStandStillWhileItIdles(String rig) throws IOException {
        Map<String, Bone> bones = bones(rig);
        for (String name : new String[] {"idle", "low_power", "brake"}) {
            JsonObject animation = moves(rig).getAsJsonObject("animation.void_reclaimer." + model(rig) + "." + name);
            var move = channels(animation);
            for (String foot : new String[] {"foot_l", "foot_r"}) {
                Vector3d ankle = bones.get(foot).pivot();
                Vector3d first = pose(bones, move, foot, 0).transformPosition(new Vector3d(ankle));
                for (int i = 1; i < 64; i++) {
                    Vector3d then = pose(bones, move, foot, animation.get("animation_length").getAsDouble() * i / 64).transformPosition(new Vector3d(ankle));
                    assertTrue(then.distance(first) < 0.2, rig + " " + name + ": " + foot + " wanders " + then.distance(first));
                }
            }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"diver", "diver_mk2"})
    void everyMoveEndsWhereItBegan(String rig) throws IOException {
        assertTrue(bones(rig).size() <= MAX_BONES, rig + " has " + bones(rig).size() + " bones");
        moves(rig).entrySet().forEach(move -> {
            double length = move.getValue().getAsJsonObject().get("animation_length").getAsDouble();
            channels(move.getValue().getAsJsonObject()).forEach((channel, keys) -> {
                String where = move.getKey() + " " + channel;
                assertEquals(0, keys.firstKey(), 1e-6, where);
                assertEquals(length, keys.lastKey(), 1e-3, where);
                double[] first = keys.firstEntry().getValue();
                double[] last = keys.lastEntry().getValue().clone();
                for (int i = 0; i < 3 && channel.endsWith("rotation"); i++) {
                    last[i] -= 360 * Math.round((last[i] - first[i]) / 360); // the hatch's wheel goes all the way round
                }
                assertArrayEquals(first, last, 0.02, where + " jumps at the seam");
            });
        });
    }

    /** Either mitt may hold the working tool, so the working layer moves both arms and leaves the rest to the move under it. */
    @ParameterizedTest
    @ValueSource(strings = {"diver", "diver_mk2"})
    void workingMovesTheArmsOnly(String rig) throws IOException {
        assertEquals(Set.of("arm_l", "fore_l", "hand_l", "arm_r", "fore_r", "hand_r"),
                moves(rig).getAsJsonObject("animation.void_reclaimer." + model(rig) + ".swing_tool_arms").getAsJsonObject("bones").keySet());
    }

    /** The paint layer lies on the texture texel for texel: the same size, only light greys, only on the plates it is meant for. */
    @ParameterizedTest
    @ValueSource(strings = {"diver", "diver_mk2"})
    void thePaintLayerCoversPlatesOnly(String rig) throws IOException {
        JsonObject spec = json("body_rigs/" + rig + ".json");
        BufferedImage skin = picture(spec, "texture");
        BufferedImage paint = picture(spec, "paint");
        assertEquals(skin.getWidth() + "x" + skin.getHeight(), paint.getWidth() + "x" + paint.getHeight());
        for (int i = 0; i < paint.getWidth() * paint.getHeight(); i++) {
            int argb = paint.getRGB(i % paint.getWidth(), i / paint.getWidth());
            if (argb >>> 24 != 0) {
                int red = argb >> 16 & 255;
                assertTrue(argb >>> 24 == 255 && red == (argb >> 8 & 255) && red == (argb & 255) && red >= 90, rig + ": not a light grey at texel " + i);
                assertEquals(255, skin.getRGB(i % paint.getWidth(), i / paint.getWidth()) >>> 24, rig + ": paint on nothing at texel " + i);
            }
        }
        Set<String> painted = new HashSet<>();
        double all = 0;
        double on = 0;
        for (var bone : bones(rig).entrySet()) {
            for (JsonElement cube : bone.getValue().cubes()) {
                for (var face : cube.getAsJsonObject().getAsJsonObject("uv").entrySet()) {
                    JsonArray uv = face.getValue().getAsJsonObject().getAsJsonArray("uv");
                    JsonArray size = face.getValue().getAsJsonObject().getAsJsonArray("uv_size");
                    int wide = Math.abs(size.get(0).getAsInt());
                    int tall = Math.abs(size.get(1).getAsInt());
                    int left = uv.get(0).getAsInt() + Math.min(0, size.get(0).getAsInt());
                    int top = uv.get(1).getAsInt() + Math.min(0, size.get(1).getAsInt());
                    all += wide * tall;
                    for (int i = 0; i < wide * tall; i++) {
                        if (paint.getRGB(left + i % wide, top + i / wide) >>> 24 != 0) {
                            on++;
                            painted.add(bone.getKey());
                        }
                    }
                }
            }
        }
        assertEquals(Set.of("helm", "chest", "fore_l", "fore_r", "shin_l", "shin_r"), painted, rig + ": the parts that take paint");
        assertTrue(on / all > 0.1 && on / all < 0.34, rig + ": paint on " + on / all + " of its faces");
    }
}
