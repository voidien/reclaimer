package com.voidreclaimer.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.fail;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.voidreclaimer.dust.CloudShape;
import com.voidreclaimer.dust.DustBend;
import com.voidreclaimer.dust.DustCloud;
import com.voidreclaimer.dust.DustField;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.function.UnaryOperator;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.junit.jupiter.api.Test;

/**
 * The scanner's kept cloud mesh ({@link CloudMesh}) sends exactly the vertices the per-vertex way sent each frame before it was kept, for
 * seeded clouds far and near, bent by a black hole or not, from seeded cameras and poses; and a kept mesh is made again only when the
 * bend changes.
 */
class CloudMeshTest {
    private static final int RGB = 0xC08A4F;

    @Test
    void itSendsTheSameVerticesAsThePerVertexWay() {
        Random random = new Random(20261201L);
        for (int c = 0; c < 6; c++) {
            DustField plain = new DustField(random.nextLong());
            DustCloud cloud = cloudNear(plain, random);
            CloudShape shape = CloudShape.compute(plain, cloud);
            // Half the time a black hole beside the cloud bends the part of it within its reach and leaves the rest.
            DustField field = plain;
            if (c % 2 == 1) {
                Vec3 centre = cloud.center().add(cloud.radius() * (random.nextDouble() - 0.5), cloud.radius() * 0.8, 0);
                DustBend.Hole hole = new DustBend.Hole(centre, cloud.radius() * (0.6 + random.nextDouble()));
                field = plain.withBend(at -> at.distanceTo(hole.centre()) < hole.reach() ? hole : null);
            }
            UnaryOperator<Vec3> shown = field::shown;
            CloudMesh mesh = CloudMesh.of(shape, shown);
            for (int view = 0; view < 3; view++) {
                Vec3 cam = cloud.center().add(gaussian(random, cloud.radius() * 2));
                PoseStack pose = new PoseStack();
                pose.mulPose(new Quaternionf().rotateXYZ(random.nextFloat() * 6, random.nextFloat() * 6, random.nextFloat() * 6));
                pose.translate(random.nextFloat() * 4 - 2, random.nextFloat() * 4 - 2, random.nextFloat() * 4 - 2);
                Recorder oldQuads = new Recorder(), oldLines = new Recorder(), quads = new Recorder(), lines = new Recorder();
                perVertexShell(oldQuads, pose.last().pose(), shape, shown, cam);
                perVertexWires(oldLines, pose.last(), shape, shown, cam);
                mesh.drawShell(quads, pose.last().pose(), cam, RGB);
                mesh.drawWires(lines, pose.last(), cam, RGB);
                String what = "cloud " + c + " at " + cloud.center() + ", view " + view;
                assertSameCalls(oldQuads, quads, what + ", shell");
                assertSameCalls(oldLines, lines, what + ", wires");
                assertEquals(CloudShape.LAT_BANDS * CloudShape.LON_SEGMENTS * 4, quads.vertices, "every quad of the shell");
            }
        }
    }

    @Test
    void aKeptMeshIsMadeAgainOnlyWhenTheBendChanges() {
        Random random = new Random(7L);
        DustField plain = new DustField(1234L);
        DustCloud cloud = cloudNear(plain, random);
        CloudShape shape = CloudShape.compute(plain, cloud);
        DustBend.Hole hole = new DustBend.Hole(cloud.center().add(0, cloud.radius(), 0), cloud.radius());
        UnaryOperator<Vec3> bent = plain.withBend(at -> at.distanceTo(hole.centre()) < hole.reach() ? hole : null)::shown;
        UnaryOperator<Vec3> unbent = plain::shown;
        Vec3 cam = cloud.center().add(0, 0, cloud.radius() * 2);

        CloudMesh.Kept kept = new CloudMesh.Kept();
        CloudMesh first = kept.get(shape, DustBend.Source.NONE, unbent);
        assertSame(first, kept.get(shape, DustBend.Source.NONE, unbent), "the same bend keeps the mesh");
        CloudMesh near = kept.get(shape, hole, bent);
        assertNotSame(first, near, "a black hole coming near makes it again");
        assertSame(near, kept.get(shape, new DustBend.Hole(hole.centre(), hole.reach()), bent), "an equal hole keeps it");
        assertEquals(2, kept.made());
        assertSameCalls(perVertexShell(shape, bent, cam), shell(near, cam), "the kept mesh after the hole came is drawn bent");
        CloudMesh gone = kept.get(shape, DustBend.Source.NONE, unbent);
        assertNotSame(near, gone, "the hole going makes it again");
        assertSameCalls(perVertexShell(shape, unbent, cam), shell(gone, cam), "and it is drawn unbent again");
        assertNotSame(gone, kept.get(CloudShape.compute(plain, cloud), DustBend.Source.NONE, unbent), "a new shape makes it again");
        assertEquals(4, kept.made());
    }

    private static DustCloud cloudNear(DustField field, Random random) {
        // Cells far from the middle too, where a float of a world position is coarse, to hold that the camera is taken off in doubles.
        int spread = random.nextBoolean() ? 3 : 900;
        for (int tries = 0; tries < 2000; tries++) {
            Optional<DustCloud> cloud = field.cloudInCell(random.nextInt(2 * spread) - spread, random.nextInt(5) - 2,
                    random.nextInt(2 * spread) - spread);
            if (cloud.isPresent()) {
                return cloud.get();
            }
        }
        throw new AssertionError("no cloud in 2000 cells");
    }

    private static Vec3 gaussian(Random random, double scale) {
        return new Vec3(random.nextGaussian() * scale, random.nextGaussian() * scale, random.nextGaussian() * scale);
    }

    private static Recorder shell(CloudMesh mesh, Vec3 cam) {
        Recorder quads = new Recorder();
        mesh.drawShell(quads, new Matrix4f(), cam, RGB);
        return quads;
    }

    private static Recorder perVertexShell(CloudShape shape, UnaryOperator<Vec3> shown, Vec3 cam) {
        Recorder quads = new Recorder();
        perVertexShell(quads, new Matrix4f(), shape, shown, cam);
        return quads;
    }

    // The way the renderer drew an outline each frame before the mesh was kept, word for word but for the names.

    private static void perVertexWires(VertexConsumer lines, PoseStack.Pose pose, CloudShape shape, UnaryOperator<Vec3> shown, Vec3 cam) {
        float r = (RGB >> 16 & 0xFF) / 255f, g = (RGB >> 8 & 0xFF) / 255f, b = (RGB & 0xFF) / 255f;
        for (int lat = 0; lat <= CloudShape.LAT_BANDS; lat++) {
            for (int lon = 0; lon < CloudShape.LON_SEGMENTS; lon++) {
                if (lat > 0 && lat < CloudShape.LAT_BANDS) {
                    line(lines, pose, shown.apply(shape.vertex(lat, lon)), shown.apply(shape.vertex(lat, lon + 1)), cam, r, g, b);
                }
                if (lat < CloudShape.LAT_BANDS && lon % 2 == 0) {
                    line(lines, pose, shown.apply(shape.vertex(lat, lon)), shown.apply(shape.vertex(lat + 1, lon)), cam, r, g, b);
                }
            }
        }
    }

    private static void line(VertexConsumer lines, PoseStack.Pose pose, Vec3 from, Vec3 to, Vec3 cam, float r, float g, float b) {
        Vec3 normal = to.subtract(from).normalize();
        lines.addVertex(pose, (float) (from.x - cam.x), (float) (from.y - cam.y), (float) (from.z - cam.z))
                .setColor(r, g, b, 0.55f).setNormal(pose, (float) normal.x, (float) normal.y, (float) normal.z);
        lines.addVertex(pose, (float) (to.x - cam.x), (float) (to.y - cam.y), (float) (to.z - cam.z))
                .setColor(r, g, b, 0.55f).setNormal(pose, (float) normal.x, (float) normal.y, (float) normal.z);
    }

    private static void perVertexShell(VertexConsumer quads, Matrix4f pose, CloudShape shape, UnaryOperator<Vec3> shown, Vec3 cam) {
        float r = (RGB >> 16 & 0xFF) / 255f, g = (RGB >> 8 & 0xFF) / 255f, b = (RGB & 0xFF) / 255f;
        for (int lat = 0; lat < CloudShape.LAT_BANDS; lat++) {
            for (int lon = 0; lon < CloudShape.LON_SEGMENTS; lon++) {
                quadVertex(quads, pose, shown.apply(shape.vertex(lat, lon)), cam, r, g, b);
                quadVertex(quads, pose, shown.apply(shape.vertex(lat + 1, lon)), cam, r, g, b);
                quadVertex(quads, pose, shown.apply(shape.vertex(lat + 1, lon + 1)), cam, r, g, b);
                quadVertex(quads, pose, shown.apply(shape.vertex(lat, lon + 1)), cam, r, g, b);
            }
        }
    }

    private static void quadVertex(VertexConsumer quads, Matrix4f pose, Vec3 p, Vec3 cam, float r, float g, float b) {
        quads.addVertex(pose, (float) (p.x - cam.x), (float) (p.y - cam.y), (float) (p.z - cam.z)).setColor(r, g, b, 0.07f);
    }

    private static void assertSameCalls(Recorder expected, Recorder actual, String what) {
        int n = Math.min(expected.calls.size(), actual.calls.size());
        for (int i = 0; i < n; i++) {
            if (!expected.calls.get(i).equals(actual.calls.get(i))) {
                fail(what + ": call " + i + " was " + actual.calls.get(i) + ", the per-vertex way sent " + expected.calls.get(i));
            }
        }
        assertEquals(expected.calls.size(), actual.calls.size(), what + ": how many calls");
    }

    /** Every call a buffer gets, its floats as written (exact, by their bits). */
    private static final class Recorder implements VertexConsumer {
        final List<String> calls = new ArrayList<>();
        int vertices;

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            vertices++;
            return add("vertex", x, y, z);
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            calls.add("colour " + r + " " + g + " " + b + " " + a);
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            return add("uv", u, v);
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            calls.add("uv1 " + u + " " + v);
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            calls.add("uv2 " + u + " " + v);
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            return add("normal", x, y, z);
        }

        private VertexConsumer add(String what, float... values) {
            StringBuilder call = new StringBuilder(what);
            for (float value : values) {
                call.append(' ').append(value).append(" (").append(Integer.toHexString(Float.floatToRawIntBits(value))).append(')');
            }
            calls.add(call.toString());
            return this;
        }
    }
}
