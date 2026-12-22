package com.voidreclaimer.client.render.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.voidreclaimer.VoidReclaimer;
import java.awt.image.BufferedImage;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import javax.imageio.ImageIO;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4d;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/** The bodies' paint layers as files, and the Drone's and the Mech's two looks: which core wears which, and how wide the Drone is in the world. */
class BodyPaintLayersTest {
    /** A layer covers a few plates. Of the sheet's texels, which many plates may share, so only roughly what is seen. */
    private static final double LEAST = 0.05;
    private static final double MOST = 0.5;

    private static JsonObject json(String path) throws Exception {
        try (var reader = new InputStreamReader(stream(path), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    private static java.io.InputStream stream(String path) {
        var stream = BodyPaintLayersTest.class.getResourceAsStream("/assets/void_reclaimer/" + path);
        assertNotNull(stream, path);
        return stream;
    }

    /** Every rig file of ours, by name. */
    private static Map<String, BodyRigSpec> rigs() throws Exception {
        Map<String, BodyRigSpec> rigs = new TreeMap<>();
        try (var files = Files.list(Path.of(BodyPaintLayersTest.class.getResource("/assets/void_reclaimer/body_rigs").toURI()))) {
            for (Path file : files.toList()) {
                String name = file.getFileName().toString().replace(".json", "");
                rigs.put(name, BodyRigSpec.CODEC.parse(JsonOps.INSTANCE, json("body_rigs/" + name + ".json")).getOrThrow());
            }
        }
        return rigs;
    }

    private static BufferedImage image(ResourceLocation texture) throws Exception {
        try (var in = stream(texture.getPath())) {
            return ImageIO.read(in);
        }
    }

    @Test
    void everyPaintLayerIsNeutralGreyOnAFewPlatesAndNeverOnALight() throws Exception {
        int layers = 0;
        for (var rig : rigs().entrySet()) {
            if (rig.getValue().paint().isEmpty()) {
                continue;
            }
            layers++;
            BufferedImage texture = image(rig.getValue().texture());
            BufferedImage paint = image(rig.getValue().paint().get());
            assertEquals(texture.getWidth() + " x " + texture.getHeight(), paint.getWidth() + " x " + paint.getHeight(), rig.getKey());
            int solid = 0;
            int painted = 0;
            for (int y = 0; y < paint.getHeight(); y++) {
                for (int x = 0; x < paint.getWidth(); x++) {
                    int under = texture.getRGB(x, y);
                    int over = paint.getRGB(x, y);
                    String at = rig.getKey() + " at " + x + ", " + y;
                    solid += under >>> 24 == 0 ? 0 : 1;
                    if (over >>> 24 == 0) {
                        continue;
                    }
                    painted++;
                    int red = over >> 16 & 0xFF;
                    assertTrue(red == (over >> 8 & 0xFF) && red == (over & 0xFF), at + ": the colour is the player's, so the layer has none");
                    assertTrue(red >= 0x60, at + ": too dark to show a colour");
                    assertEquals(0xFF, under >>> 24, at + ": paint on nothing");
                    // Only what glows is this blue in our palette.
                    assertFalse((under & 0xFF) > 0xB0 && (under & 0xFF) > (under >> 16 & 0xFF) + 0x40, at + ": paint on a light");
                }
            }
            double share = (double) painted / solid;
            assertTrue(share >= LEAST && share <= MOST, rig.getKey() + ": paint covers " + share + " of its texture");
        }
        assertTrue(layers >= 4, "the Drone's two looks and the Mech's have a layer each");
    }

    @Test
    void theDroneIsSalvagedUntilACoreOfTheSecondMark() throws Exception {
        Map<String, BodyRigSpec> rigs = rigs();
        ResourceLocation drone = VoidReclaimer.id("drone");
        for (int tier = 0; tier <= 5; tier++) {
            BodyRigs.Rig rig = BodyRigs.look(drone, tier, id -> rigs.get(id.getPath()));
            assertEquals(tier < 2 ? "geo/entity/drone_gyroscope_mk1.geo.json" : "geo/entity/drone_gyroscope_mk2.geo.json", rig.model().getPath(), "a core of tier " + tier);
        }
        assertEquals(rigs.get("drone").scale(), rigs.get("drone_gyroscope_mk2").scale(), "a better core doesn't change its size");
        assertEquals(rigs.get("drone").sockets(), rigs.get("drone_gyroscope_mk2").sockets());
        assertEquals(rigs.get("drone").mounts().keySet(), rigs.get("drone_gyroscope_mk2").mounts().keySet());
        assertNotEquals(rigs.get("drone").paint(), rigs.get("drone_gyroscope_mk2").paint());
    }

    /** The owner's rule (2026-12-22): salvage until a Core Mk III. A Mech's parts need a Core Mk II, so with the Drone's rule none would ever be salvaged. */
    @Test
    void theMechIsTheSalvagedKnightUntilACoreOfTheThirdMark() throws Exception {
        Map<String, BodyRigSpec> rigs = rigs();
        for (int tier = 0; tier <= 5; tier++) {
            BodyRigs.Rig rig = BodyRigs.look(VoidReclaimer.id("mech"), tier, id -> rigs.get(id.getPath()));
            assertEquals(tier < 3 ? "geo/entity/knight_mk1.geo.json" : "geo/entity/knight_mk2.geo.json", rig.model().getPath(), "a core of tier " + tier);
            assertEquals(1f, rig.scale(), "drawn at its own size: it is made for a box of 1.8 blocks");
        }
        BodyRigSpec salvaged = rigs.get("mech");
        BodyRigSpec clean = rigs.get("knight_mk2");
        assertEquals(salvaged.sockets(), clean.sockets(), "a better core takes no part away");
        assertEquals(salvaged.mounts(), clean.mounts(), "nor moves a module");
        assertEquals(salvaged.poses(), clean.poses());
        assertEquals(salvaged.lean(), clean.lean());
        assertNotEquals(salvaged.paint(), clean.paint());
    }

    /** The owner's size (2026-12-22): about 0.8 of a block wide, so it still goes through a one-block crawlspace. */
    @Test
    void theDroneIsAboutFourFifthsOfABlockWide() throws Exception {
        for (String name : List.of("drone", "drone_gyroscope_mk2")) {
            BodyRigSpec spec = rigs().get(name);
            double[] low = {9e9, 9e9, 9e9};
            double[] high = {-9e9, -9e9, -9e9};
            for (JsonElement bone : json(spec.model().getPath()).getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones")) {
                if (bone.getAsJsonObject().has("cubes")) {
                    bone.getAsJsonObject().getAsJsonArray("cubes").forEach(cube -> reach(cube.getAsJsonObject(), low, high));
                }
            }
            double blocks = 0.4 * spec.scale() / 16.0;
            double wide = (high[0] - low[0]) * blocks;
            assertEquals(0.8, wide, 0.02, name + " in blocks");
            assertTrue((high[1] - low[1]) * blocks < 0.72, name + " is taller than its box");
            double middle = 0.36 + spec.offsetY() * blocks + (high[1] + low[1]) / 2 * blocks;
            assertEquals(0.36, middle, 0.05, name + ": its middle is its box's");
        }
    }

    private static Vector3d vector(JsonObject cube, String key) {
        JsonArray array = cube.has(key) ? cube.getAsJsonArray(key) : null;
        return array == null ? new Vector3d() : new Vector3d(array.get(0).getAsDouble(), array.get(1).getAsDouble(), array.get(2).getAsDouble());
    }

    /** Takes in a cube's corners, turned about its own pivot; its bones stand unturned at rest but for the flywheel, which is inside. */
    private static void reach(JsonObject cube, double[] low, double[] high) {
        Vector3d pivot = vector(cube, "pivot");
        Vector3d turn = vector(cube, "rotation");
        Matrix4d matrix = new Matrix4d().translate(pivot).rotateZ(Math.toRadians(turn.z)).rotateY(Math.toRadians(-turn.y)).rotateX(Math.toRadians(-turn.x))
                .translate(pivot.negate(new Vector3d()));
        Vector3d origin = vector(cube, "origin");
        Vector3d size = vector(cube, "size");
        for (int corner = 0; corner < 8; corner++) {
            Vector3d at = matrix.transformPosition(new Vector3d(origin).add((corner & 1) * size.x, (corner >> 1 & 1) * size.y, (corner >> 2) * size.z));
            for (int i = 0; i < 3; i++) {
                low[i] = Math.min(low[i], at.get(i));
                high[i] = Math.max(high[i], at.get(i));
            }
        }
    }
}
