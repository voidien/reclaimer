package com.voidreclaimer.client.render;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.voidreclaimer.launch.LaunchPad;
import com.voidreclaimer.terraform.SpireTower;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import org.joml.Matrix4d;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/**
 * The Launch Complex's and the Spire's render boxes cover their models (idea n1201c-render-box-from-model). Each renderer
 * grows its box by hand to a {@code MODEL_HEIGHT} measured from the model; an art drop with a taller or wider model would leave
 * the box stale, and NeoForge would cull the model whenever the box leaves the screen (Sodium skips that check, so a dev run
 * never shows it). This reads each {@code .geo.json}, places every cube as GeckoLib draws it (X flipped, a cube's turn about
 * its pivot, its bone and its bone's parents as they are at rest and at {@value #MOMENTS} moments of each animation), and checks the model
 * stays inside its box.
 */
class RenderBoxFitTest {
    private static final double EPS = 1e-6;
    /** Moments looked at in each animation: a collar that turns three times in one goes about 5 degrees between two. */
    private static final int MOMENTS = 200;

    private static JsonObject json(String path) throws Exception {
        var stream = RenderBoxFitTest.class.getResourceAsStream(path);
        assertNotNull(stream, path);
        try (var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    private static double[] vector(JsonArray array) {
        return new double[] {array.get(0).getAsDouble(), array.get(1).getAsDouble(), array.get(2).getAsDouble()};
    }

    /**
     * The model's drawn bounds in blocks, from the point GeckoLib's block renderer draws it about, at rest and through every animation of its
     * file: {lowX, lowY, lowZ, highX, highY, highZ}.
     */
    private static double[] drawnBounds(String model) throws Exception {
        return bounds(model, true);
    }

    /** The same at rest alone. */
    static double[] restBounds(String model) throws Exception {
        return bounds(model, false);
    }

    private static double[] bounds(String model, boolean moving) throws Exception {
        String animationPath = "/assets/void_reclaimer/animations/entity/" + model + ".animation.json";
        JsonObject animations = RenderBoxFitTest.class.getResource(animationPath) == null ? new JsonObject() : json(animationPath).getAsJsonObject("animations");
        JsonArray bones = json("/assets/void_reclaimer/geo/entity/" + model + ".geo.json").getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject()
                .getAsJsonArray("bones");
        double[] bounds = {Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
        reach(bones, new JsonObject(), 0, bounds);
        assertTrue(bounds[0] < bounds[3], model + " has no cubes");
        for (var entry : moving ? animations.entrySet() : java.util.Set.<Map.Entry<String, JsonElement>>of()) {
            JsonObject animation = entry.getValue().getAsJsonObject();
            JsonObject moved = animation.getAsJsonObject("bones");
            if (moved != null && !moved.isEmpty()) {
                double length = animation.get("animation_length").getAsDouble();
                for (int i = 0; i <= MOMENTS; i++) {
                    reach(bones, moved, length * i / MOMENTS, bounds);
                }
            }
        }
        return bounds;
    }

    /** Grows {@code bounds} by every cube of the model with its bones as {@code moved} has them {@code time} seconds in. */
    private static void reach(JsonArray bones, JsonObject moved, double time, double[] bounds) {
        Map<String, Matrix4d> placed = new HashMap<>();
        for (JsonElement boneElement : bones) {
            JsonObject bone = boneElement.getAsJsonObject();
            String name = bone.get("name").getAsString();
            Matrix4d at = new Matrix4d();
            if (bone.has("parent")) {
                Matrix4d parent = placed.get(bone.get("parent").getAsString());
                assertNotNull(parent, name + " comes before its parent in the file: teach this test another order");
                at.set(parent);
            }
            double[] rest = bone.has("rotation") ? vector(bone.getAsJsonArray("rotation")) : new double[3];
            JsonObject channels = moved.has(name) ? moved.getAsJsonObject(name) : new JsonObject();
            double[] turn = valueAt(channels, "rotation", time, 0);
            double[] move = valueAt(channels, "position", time, 0);
            double[] scale = valueAt(channels, "scale", time, 1);
            at.translate(-move[0] / 16.0, move[1] / 16.0, move[2] / 16.0);
            about(at, vector(bone.getAsJsonArray("pivot")), new double[] {rest[0] + turn[0], rest[1] + turn[1], rest[2] + turn[2]}, scale);
            placed.put(name, at);
            if (!bone.has("cubes")) {
                continue;
            }
            for (JsonElement cubeElement : bone.getAsJsonArray("cubes")) {
                JsonObject cube = cubeElement.getAsJsonObject();
                double[] from = vector(cube.getAsJsonArray("origin"));
                double[] size = vector(cube.getAsJsonArray("size"));
                Matrix4d turned = new Matrix4d(at);
                if (cube.has("rotation")) {
                    about(turned, vector(cube.has("pivot") ? cube.getAsJsonArray("pivot") : bone.getAsJsonArray("pivot")),
                            vector(cube.getAsJsonArray("rotation")), new double[] {1, 1, 1});
                }
                for (int mask = 0; mask < 8; mask++) {
                    Vector3d corner = turned.transformPosition(new Vector3d(-(from[0] + ((mask & 1) == 0 ? 0 : size[0])),
                            from[1] + ((mask & 2) == 0 ? 0 : size[1]), from[2] + ((mask & 4) == 0 ? 0 : size[2])).div(16.0));
                    for (int i = 0; i < 3; i++) {
                        bounds[i] = Math.min(bounds[i], corner.get(i));
                        bounds[i + 3] = Math.max(bounds[i + 3], corner.get(i));
                    }
                }
            }
        }
    }

    /** Turns and scales about a pivot of the file as GeckoLib does: X flipped, about Z, then Y, then X. */
    private static void about(Matrix4d at, double[] pivot, double[] degrees, double[] scale) {
        double x = -pivot[0] / 16.0;
        double y = pivot[1] / 16.0;
        double z = pivot[2] / 16.0;
        at.translate(x, y, z).rotateZ(Math.toRadians(degrees[2])).rotateY(Math.toRadians(-degrees[1])).rotateX(Math.toRadians(-degrees[0]))
                .scale(scale[0], scale[1], scale[2]).translate(-x, -y, -z);
    }

    /** A bone's channel at a moment, straight between its keys: an easing only changes when a pose is passed, not which are. */
    private static double[] valueAt(JsonObject channels, String channel, double time, double none) {
        if (!channels.has(channel)) {
            return new double[] {none, none, none};
        }
        double[] before = null;
        double beforeAt = 0;
        for (var key : channels.getAsJsonObject(channel).entrySet()) {
            double at = Double.parseDouble(key.getKey());
            double[] value = vector(key.getValue().getAsJsonObject().getAsJsonArray("vector"));
            if (at >= time) {
                if (before == null || at == beforeAt) {
                    return value;
                }
                double share = (time - beforeAt) / (at - beforeAt);
                return new double[] {before[0] + (value[0] - before[0]) * share, before[1] + (value[1] - before[1]) * share,
                        before[2] + (value[2] - before[2]) * share};
            }
            before = value;
            beforeAt = at;
        }
        return before;
    }

    /**
     * The box is the centre cell grown by {@code grow} each way across and {@code height} blocks up, and the model is drawn
     * standing on that cell's floor about its middle; any turn to the block's facing is a quarter turn about the up axis, so
     * the reach across is checked on both axes against the larger of the two.
     */
    private static void fits(String model, double grow, int height) throws Exception {
        double[] bounds = drawnBounds(model);
        double across = 0.5 + grow;
        double widest = Math.max(Math.max(-bounds[0], bounds[3]), Math.max(-bounds[2], bounds[5]));
        assertTrue(bounds[1] >= -EPS, model + " reaches " + bounds[1] + " below its floor; its render box starts at the floor");
        assertTrue(bounds[4] <= height + EPS, model + " stands " + bounds[4] + " blocks tall, above its render box's MODEL_HEIGHT " + height
                + ": raise MODEL_HEIGHT in its renderer");
        assertTrue(widest <= across + EPS, model + " reaches " + widest + " blocks from its middle, past its render box's " + across);
    }

    @Test
    void theSpiresRenderBoxCoversItsModel() throws Exception {
        fits("spire_tower", SpireTower.HALF, SpireTowerRenderer.MODEL_HEIGHT);
    }

    @Test
    void theLaunchComplexsRenderBoxCoversItsModel() throws Exception {
        fits("mass_driver", LaunchPad.HALF + 1, LaunchComplexRenderer.MODEL_HEIGHT);
    }
}
