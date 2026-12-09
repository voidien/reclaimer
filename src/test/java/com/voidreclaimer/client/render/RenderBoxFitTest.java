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
import org.joml.Matrix3d;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/**
 * The Launch Complex's and the Spire's render boxes cover their models (idea n1201c-render-box-from-model). Each renderer
 * grows its box by hand to a {@code MODEL_HEIGHT} measured from the model; an art drop with a taller or wider model would leave
 * the box stale, and NeoForge would cull the model whenever the box leaves the screen (Sodium skips that check, so a dev run
 * never shows it). This reads each {@code .geo.json}, places every cube as GeckoLib draws it (X flipped, a cube's turn about
 * its pivot), and checks the model stays inside its box. Bone turns and animated moves are not measured: neither model has
 * them (their idle animations move no bone), and the test fails if one appears, so that it is taught them rather than passing wrongly.
 */
class RenderBoxFitTest {
    private static final double EPS = 1e-6;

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

    /** The model's drawn bounds in blocks, from the point GeckoLib's block renderer draws it about: {lowX, lowY, lowZ, highX, highY, highZ}. */
    private static double[] drawnBounds(String model) throws Exception {
        String geoPath = "/assets/void_reclaimer/geo/entity/" + model + ".geo.json";
        String animationPath = "/assets/void_reclaimer/animations/entity/" + model + ".animation.json";
        if (RenderBoxFitTest.class.getResource(animationPath) != null) {
            for (var animation : json(animationPath).getAsJsonObject("animations").entrySet()) {
                JsonObject moved = animation.getValue().getAsJsonObject().getAsJsonObject("bones");
                assertTrue(moved == null || moved.isEmpty(),
                        model + "'s animation " + animation.getKey() + " moves bones now: teach this test their reach before trusting it");
            }
        }
        JsonArray bones = json(geoPath).getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones");
        double[] low = {Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE};
        double[] high = {-Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
        int cubes = 0;
        for (JsonElement boneElement : bones) {
            JsonObject bone = boneElement.getAsJsonObject();
            if (bone.has("rotation")) {
                double[] turn = vector(bone.getAsJsonArray("rotation"));
                assertTrue(turn[0] == 0 && turn[1] == 0 && turn[2] == 0,
                        model + "'s bone " + bone.get("name") + " is turned now: teach this test bone turns before trusting it");
            }
            if (!bone.has("cubes")) {
                continue;
            }
            for (JsonElement cubeElement : bone.getAsJsonArray("cubes")) {
                JsonObject cube = cubeElement.getAsJsonObject();
                double[] from = vector(cube.getAsJsonArray("origin"));
                double[] size = vector(cube.getAsJsonArray("size"));
                double[] angles = cube.has("rotation") ? vector(cube.getAsJsonArray("rotation")) : new double[3];
                JsonArray pivotJson = cube.has("pivot") ? cube.getAsJsonArray("pivot") : bone.getAsJsonArray("pivot");
                double[] pivot = pivotJson == null ? new double[3] : vector(pivotJson);
                Vector3d about = new Vector3d(-pivot[0], pivot[1], pivot[2]).div(16.0);
                Matrix3d turn = new Matrix3d().rotateZ(Math.toRadians(angles[2])).rotateY(Math.toRadians(-angles[1])).rotateX(Math.toRadians(-angles[0]));
                for (int mask = 0; mask < 8; mask++) {
                    Vector3d corner = new Vector3d(-(from[0] + ((mask & 1) == 0 ? 0 : size[0])), from[1] + ((mask & 2) == 0 ? 0 : size[1]),
                            from[2] + ((mask & 4) == 0 ? 0 : size[2])).div(16.0).sub(about);
                    turn.transform(corner).add(about);
                    double[] at = {corner.x, corner.y, corner.z};
                    for (int i = 0; i < 3; i++) {
                        low[i] = Math.min(low[i], at[i]);
                        high[i] = Math.max(high[i], at[i]);
                    }
                }
                cubes++;
            }
        }
        assertTrue(cubes > 0, model + " has no cubes");
        return new double[] {low[0], low[1], low[2], high[0], high[1], high[2]};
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
