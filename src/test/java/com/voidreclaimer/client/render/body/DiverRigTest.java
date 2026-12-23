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
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;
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
        return model(json("geo/entity/" + model(rig) + ".geo.json"));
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

    /** A box of a model: its bone's or element's name, its middle's frame with the axes along its edges, and half its size. */
    private record Box(String name, Matrix4d frame, Vector3d half) {
        /** A spot of the box, each of the three from -1 to 1. */
        Vector3d spot(double x, double y, double z) {
            return frame.transformPosition(new Vector3d(half).mul(x, y, z));
        }

        double lowest() {
            double low = Double.MAX_VALUE;
            for (int i = 0; i < 8; i++) {
                low = Math.min(low, spot((i & 1) * 2 - 1, (i >> 1 & 1) * 2 - 1, (i >> 2) * 2 - 1).y);
            }
            return low;
        }

        boolean holds(Vector3d spot) {
            Vector3d in = new Matrix4d(frame).invert().transformPosition(new Vector3d(spot)).absolute();
            return in.x < half.x && in.y < half.y && in.z < half.z;
        }
    }

    /** The boxes of a bone, each with its own turn, standing where {@code at} puts the bone. */
    private static List<Box> boxes(String name, Bone bone, Matrix4d at) {
        List<Box> boxes = new ArrayList<>();
        for (JsonElement each : bone.cubes()) {
            JsonObject cube = each.getAsJsonObject();
            double[] size = numbers(cube.get("size"));
            double[] from = numbers(cube.get("origin"));
            Vector3d pivot = place(numbers(cube.get("pivot")));
            Vector3d turn = turn(numbers(cube.get("rotation")));
            boxes.add(new Box(name, new Matrix4d(at).translate(pivot).rotateZ(Math.toRadians(turn.z)).rotateY(Math.toRadians(turn.y)).rotateX(Math.toRadians(turn.x))
                    .translate(-pivot.x, -pivot.y, -pivot.z).translate(from[0] + size[0] / 2, from[1] + size[1] / 2, -from[2] - size[2] / 2),
                    new Vector3d(size[0] / 2, size[1] / 2, size[2] / 2)));
        }
        return boxes;
    }

    private static Map<String, Bone> model(JsonObject geo) {
        Map<String, Bone> bones = new LinkedHashMap<>();
        for (JsonElement element : geo.getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones")) {
            JsonObject bone = element.getAsJsonObject();
            bones.put(bone.get("name").getAsString(), new Bone(bone.has("parent") ? bone.get("parent").getAsString() : null,
                    place(numbers(bone.get("pivot"))), turn(numbers(bone.get("rotation"))), bone.has("cubes") ? bone.getAsJsonArray("cubes") : new JsonArray()));
        }
        return bones;
    }

    /** The seat's boxes in sixteenths of a block, its front at -z: the Helm's chair, or the Uplink Seat. */
    private static List<Box> seat(boolean helm) throws IOException {
        List<Box> boxes = new ArrayList<>();
        if (helm) {
            model(json("geo/block/helm.geo.json")).forEach((name, bone) -> boxes.addAll(boxes(name, bone, new Matrix4d())));
            return boxes;
        }
        for (JsonElement each : json("models/block/uplink_seat.json").getAsJsonArray("elements")) {
            double[] from = numbers(each.getAsJsonObject().get("from"));
            double[] to = numbers(each.getAsJsonObject().get("to"));
            Matrix4d frame = new Matrix4d().translate(-8, 0, -8);
            JsonObject turned = each.getAsJsonObject().getAsJsonObject("rotation");
            if (turned != null) {
                double[] round = numbers(turned.get("origin"));
                String axis = turned.get("axis").getAsString();
                frame.translate(round[0], round[1], round[2]).rotate(Math.toRadians(turned.get("angle").getAsDouble()), axis.equals("x") ? 1 : 0, axis.equals("y") ? 1 : 0,
                        axis.equals("z") ? 1 : 0).translate(-round[0], -round[1], -round[2]);
            }
            boxes.add(new Box(each.getAsJsonObject().get("name").getAsString(), frame.translate((from[0] + to[0]) / 2, (from[1] + to[1]) / 2, (from[2] + to[2]) / 2),
                    new Vector3d((to[0] - from[0]) / 2, (to[1] - from[1]) / 2, (to[2] - from[2]) / 2)));
        }
        return boxes;
    }

    /**
     * In a Helm and in an Uplink Seat, at the height the game puts a rider of its size: on the cushion, its boots out over the edge, and a
     * Runner or a Crew Pack behind it clear of the seat (the Waker's frame and the Lifter's arms are too big for that:
     * {@code docs/progress/diver-seated.md} has the numbers).
     */
    @ParameterizedTest
    @CsvSource({"diver, true", "diver, false", "diver_mk2, true", "diver_mk2, false"})
    void aSeatedDiverSitsOnTheCushionWithItsPackClearOfTheBack(String rig, boolean helm) throws IOException {
        String where = rig + (helm ? " in a Helm" : " in an Uplink Seat");
        JsonObject spec = json("body_rigs/" + rig + ".json");
        assertEquals("seated", spec.getAsJsonObject("poses").get("seated").getAsString(), where);
        List<Box> seat = seat(helm);
        Box cushion = seat.stream().filter(box -> box.name().equals("cushion")).findFirst().orElseThrow();
        double feet = 16 * (1 - BodyLook.seatDrop(true, true, SCALE));
        Map<String, Bone> bones = bones(rig);
        JsonObject animation = moves(rig).getAsJsonObject("animation.void_reclaimer." + model(rig) + ".seated");
        var move = channels(animation);
        JsonObject packPlace = spec.getAsJsonObject("section_places").getAsJsonObject("pack");
        Vector3d hatch = new Vector3d(bones.get("pack").pivot()).add(place(numbers(packPlace.get("offset"))));
        double size = packPlace.get("scale").getAsDouble();
        for (int i = 0; i < 16; i++) {
            double time = animation.get("animation_length").getAsDouble() * i / 16;
            Matrix4d world = new Matrix4d().translate(0, feet, 0).scale(SCALE);
            double hips = Stream.of("body", "chest", "thigh_l", "thigh_r")
                    .flatMap(name -> boxes(name, bones.get(name), new Matrix4d(world).mul(pose(bones, move, name, time))).stream()).mapToDouble(Box::lowest).min().orElseThrow();
            assertEquals(cushion.spot(0, 1, 0).y, hips, 0.7, where + ": its hips and the cushion");
            for (String foot : new String[] {"foot_l", "foot_r"}) {
                Vector3d ankle = new Matrix4d(world).mul(pose(bones, move, foot, time)).transformPosition(new Vector3d(bones.get(foot).pivot()));
                assertTrue(ankle.z < cushion.spot(0, 0, -1).z, where + ": " + foot + " is over the cushion");
            }
            Matrix4d back = new Matrix4d(world).mul(pose(bones, move, "pack", time)).translate(hatch)
                    .rotateY(Math.toRadians(packPlace.get("yaw").getAsDouble())).scale(size);
            for (String pack : new String[] {"runner_pack", "crew_pack"}) {
                for (var part : model(json("geo/section/" + pack + (rig.equals("diver") ? "" : "_mk2") + ".geo.json")).entrySet()) {
                    for (Box box : boxes(part.getKey(), part.getValue(), back)) {
                        for (int k = 0; k < 125; k++) {
                            Vector3d spot = box.spot(k % 5 / 2.0 - 1, k / 5 % 5 / 2.0 - 1, k / 25 / 2.0 - 1);
                            seat.forEach(piece -> assertFalse(piece.holds(spot), where + ": the " + pack + "'s " + box.name() + " is in its " + piece.name()));
                        }
                    }
                }
            }
        }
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
