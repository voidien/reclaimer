package com.voidreclaimer.client.render;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.BlockPos;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.loading.json.raw.Model;
import software.bernie.geckolib.loading.json.typeadapter.KeyFramesAdapter;
import software.bernie.geckolib.loading.object.BakedModelFactory;
import software.bernie.geckolib.loading.object.GeometryTree;

/** A debris storm's rocks: the numbers {@link StillMesh} makes of the two stones' own models, and how a rock is turned. */
class DebrisRockLookTest {
    private static final int LIGHT = 0x00A00050;

    /** One corner as it was sent to be drawn. */
    private record Corner(Vector3f at, Vector3f normal, int colour, int light) {}

    @Test
    void aStoneIsDrawnWhereItsModelHasItAboutItsMiddle() throws Exception {
        for (String stone : DebrisRockRenderer.STONES) {
            List<Corner> corners = drawn(mesh(stone), new PoseStack());
            float[] bounds = {9, 9, 9, -9, -9, -9};
            for (Corner corner : corners) {
                for (int i = 0; i < 3; i++) {
                    bounds[i] = Math.min(bounds[i], corner.at.get(i));
                    bounds[i + 3] = Math.max(bounds[i + 3], corner.at.get(i));
                }
                assertEquals(-1, corner.colour);
                assertEquals(LIGHT, corner.light, "lit as it was told");
            }
            double[] model = RenderBoxFitTest.restBounds(stone);
            float[] wanted = {(float) model[0], (float) model[1] - DebrisRockRenderer.MIDDLE, (float) model[2],
                    (float) model[3], (float) model[4] - DebrisRockRenderer.MIDDLE, (float) model[5]};
            assertArrayEquals(wanted, bounds, 1e-3f, stone);
        }
    }

    @Test
    void everyFaceIsLitTheWayItFacesHoweverTheRockIsTurned() throws Exception {
        for (String stone : DebrisRockRenderer.STONES) {
            StillMesh mesh = mesh(stone);
            for (int id = 0; id < 20; id++) {
                PoseStack pose = new PoseStack();
                pose.mulPose(DebrisRockRenderer.turn(new Quaternionf(), id, 37.5f));
                List<Corner> corners = drawn(mesh, pose);
                assertTrue(corners.size() % 4 == 0 && !corners.isEmpty(), stone);
                for (int i = 0; i < corners.size(); i += 4) {
                    Vector3f a = corners.get(i).at;
                    Vector3f across = new Vector3f(corners.get(i + 1).at).sub(a).cross(new Vector3f(corners.get(i + 2).at).sub(a)).normalize();
                    assertEquals(1f, Math.abs(across.dot(corners.get(i).normal)), 1e-3f, stone + ", face " + i / 4);
                }
            }
        }
    }

    @Test
    void bothStonesFlyAndNoTwoRocksTurnAlike() {
        int[] of = new int[DebrisRockRenderer.STONES.length];
        List<Quaternionf> turns = new ArrayList<>();
        // Rocks launched one after another have ids in a row, or two apart.
        for (int id = 1000; id < 1200; id += 2) {
            of[DebrisRockRenderer.stone(id)]++;
            turns.add(DebrisRockRenderer.turn(new Quaternionf(), id, 0f));
        }
        for (int count : of) {
            assertTrue(count >= 25, "a stone is " + count + " of 100 rocks");
        }
        for (int i = 1; i < turns.size(); i++) {
            assertTrue(Math.abs(turns.get(i).dot(turns.get(i - 1))) < 0.9999f, "rock " + i + " is turned as the one before");
        }
    }

    @Test
    void aRockTurnsSmoothlyAndNeverStandsStill() {
        for (int id = 0; id < 200; id++) {
            for (float age = 0; age < 200; age += 7.3f) {
                Quaternionf now = DebrisRockRenderer.turn(new Quaternionf(), id, age);
                Quaternionf next = DebrisRockRenderer.turn(new Quaternionf(), id, age + 1f);
                double turned = Math.toDegrees(2 * Math.acos(Math.min(1, Math.abs(now.dot(next)))));
                assertTrue(turned > 1.5 && turned < 16, "rock " + id + " turned " + turned + " degrees in a tick");
            }
        }
    }

    @Test
    void aRockIsAsBrightInTheDarkAsInTheLight() {
        DebrisRockRenderer renderer = new DebrisRockRenderer(new EntityRendererProvider.Context(null, null, null, null, null, null, null));
        assertEquals(15, renderer.getBlockLightLevel(null, BlockPos.ZERO));
    }

    private static StillMesh mesh(String stone) throws Exception {
        String path = "/assets/void_reclaimer/geo/entity/" + stone + ".geo.json";
        var stream = DebrisRockLookTest.class.getResourceAsStream(path);
        assertNotNull(stream, path);
        try (var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            Model raw = KeyFramesAdapter.GEO_GSON.fromJson(JsonParser.parseReader(reader), Model.class);
            BakedGeoModel baked = BakedModelFactory.DEFAULT_FACTORY.constructGeoModel(GeometryTree.fromModel(raw));
            return StillMesh.of(baked, 0f, DebrisRockRenderer.MIDDLE, 0f);
        }
    }

    private static List<Corner> drawn(StillMesh mesh, PoseStack pose) {
        List<Corner> corners = new ArrayList<>();
        mesh.draw(pose.last(), new VertexConsumer() {
            @Override
            public void addVertex(float x, float y, float z, int colour, float u, float v, int overlay, int light, float nx, float ny, float nz) {
                corners.add(new Corner(new Vector3f(x, y, z), new Vector3f(nx, ny, nz), colour, light));
            }

            @Override
            public VertexConsumer addVertex(float x, float y, float z) {
                throw new AssertionError("whole corners only");
            }

            @Override
            public VertexConsumer setColor(int red, int green, int blue, int alpha) {
                return this;
            }

            @Override
            public VertexConsumer setUv(float u, float v) {
                return this;
            }

            @Override
            public VertexConsumer setUv1(int u, int v) {
                return this;
            }

            @Override
            public VertexConsumer setUv2(int u, int v) {
                return this;
            }

            @Override
            public VertexConsumer setNormal(float x, float y, float z) {
                return this;
            }
        }, LIGHT);
        return corners;
    }
}
