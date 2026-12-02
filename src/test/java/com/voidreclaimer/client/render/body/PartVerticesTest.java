package com.voidreclaimer.client.render.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.junit.jupiter.api.Test;

class PartVerticesTest {
    /** One whole vertex as the one-call write gives it. */
    private record Vertex(float x, float y, float z, int colour, float u, float v, int overlay, int light, float nx, float ny, float nz) {}

    /** Keeps the vertices written whole, in one call each, and counts every other write. */
    private static final class Recorder implements VertexConsumer {
        final List<Vertex> whole = new ArrayList<>();
        int piecemeal;

        @Override
        public void addVertex(float x, float y, float z, int colour, float u, float v, int overlay, int light, float nx, float ny, float nz) {
            whole.add(new Vertex(x, y, z, colour, u, v, overlay, light, nx, ny, nz));
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            piecemeal++;
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            piecemeal++;
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            piecemeal++;
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            piecemeal++;
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            piecemeal++;
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            piecemeal++;
            return this;
        }
    }

    /**
     * A pass of a part as GeckoLib writes it: {@code count} vertices, each different in every field it shares between the passes,
     * with the pass's own colour and light. {@code shift} makes another part's vertices.
     */
    private static void pass(VertexConsumer out, int count, float shift, int colour, int light) {
        for (int i = 0; i < count; i++) {
            float f = i + shift;
            out.addVertex(f * 0.5f, -f, f * 2f + 1f, colour, (i % 16) / 16f, (i % 7) / 7f, OverlayTexture.pack(i % 16, i % 2 == 0), light,
                    (i % 3) - 1f, (i % 5) / 5f, -(i % 4) / 4f);
        }
    }

    private static final int WORN = 0xFFB08060;
    private static final int PART_LIGHT = LightTexture.pack(4, 9);
    private static final int ACCENT = 0xFF33CCFF;

    @Test
    void theBasePassGoesOnUnchangedInTheOneWholeVertexCall() {
        Recorder base = new Recorder();
        Recorder expected = new Recorder();
        PartVertices recorded = new PartVertices();
        pass(recorded.begin(base), 30, 0f, WORN, PART_LIGHT);
        recorded.end();
        pass(expected, 30, 0f, WORN, PART_LIGHT);
        assertEquals(0, base.piecemeal, "the base pass keeps BufferBuilder's one-call fast path");
        assertEquals(expected.whole, base.whole);
        assertTrue(recorded.whole());
        assertEquals(30, recorded.vertices());
    }

    @Test
    void theReplayIsTheAccentPassWithItsColourAndFullBright() {
        PartVertices recorded = new PartVertices();
        pass(recorded.begin(new Recorder()), 30, 0f, WORN, PART_LIGHT);
        recorded.end();
        Recorder replayed = new Recorder();
        recorded.replay(replayed, ACCENT, LightTexture.FULL_BRIGHT);
        // What the old second pass through GeckoLib wrote: the same vertices, with the accent colour at full brightness.
        Recorder secondPass = new Recorder();
        pass(secondPass, 30, 0f, ACCENT, LightTexture.FULL_BRIGHT);
        assertEquals(0, replayed.piecemeal, "the replay writes each vertex in the one whole-vertex call");
        assertEquals(secondPass.whole, replayed.whole, "the replay is the accent pass, value for value: not the base's worn colour or its light");
    }

    @Test
    void eachPartStartsAfresh() {
        PartVertices recorded = new PartVertices();
        pass(recorded.begin(new Recorder()), 40, 0f, WORN, PART_LIGHT);
        recorded.end();
        pass(recorded.begin(new Recorder()), 12, 100f, WORN, PART_LIGHT);
        recorded.end();
        Recorder replayed = new Recorder();
        recorded.replay(replayed, ACCENT, LightTexture.FULL_BRIGHT);
        Recorder secondPart = new Recorder();
        pass(secondPart, 12, 100f, ACCENT, LightTexture.FULL_BRIGHT);
        assertEquals(secondPart.whole, replayed.whole, "a part's accent replays only its own vertices, none left from the part before");
    }

    @Test
    void aBigPartIsKeptWhole() {
        PartVertices recorded = new PartVertices();
        pass(recorded.begin(new Recorder()), 5000, 3f, WORN, PART_LIGHT);
        recorded.end();
        Recorder replayed = new Recorder();
        recorded.replay(replayed, ACCENT, LightTexture.FULL_BRIGHT);
        Recorder secondPass = new Recorder();
        pass(secondPass, 5000, 3f, ACCENT, LightTexture.FULL_BRIGHT);
        assertEquals(secondPass.whole, replayed.whole);
    }

    @Test
    void aPiecemealVertexIsPassedOnButMarksThePartForTheOldAccentPass() {
        Recorder base = new Recorder();
        PartVertices recorded = new PartVertices();
        VertexConsumer tee = recorded.begin(base);
        tee.addVertex(1f, 2f, 3f).setColor(255, 255, 255, 255).setUv(0f, 0f).setUv1(0, 0).setUv2(0, 0).setNormal(0f, 1f, 0f);
        recorded.end();
        assertEquals(6, base.piecemeal, "every piece goes on to the base buffer");
        assertFalse(recorded.whole(), "a vertex the recording could not keep whole makes the accent pass go through GeckoLib again");
        pass(recorded.begin(base), 4, 0f, WORN, PART_LIGHT);
        recorded.end();
        assertTrue(recorded.whole(), "the next part starts whole again");
    }

    @Test
    void anyOnePiecemealWriteMarksThePart() {
        List<java.util.function.Consumer<VertexConsumer>> writes = List.of(
                c -> c.addVertex(1f, 2f, 3f), c -> c.setColor(1, 2, 3, 4), c -> c.setUv(0f, 1f),
                c -> c.setUv1(1, 2), c -> c.setUv2(3, 4), c -> c.setNormal(0f, 0f, 1f));
        PartVertices recorded = new PartVertices();
        for (int i = 0; i < writes.size(); i++) {
            Recorder base = new Recorder();
            writes.get(i).accept(recorded.begin(base));
            recorded.end();
            assertEquals(1, base.piecemeal, "piecemeal write " + i + " goes on to the base buffer");
            assertFalse(recorded.whole(), "piecemeal write " + i + " alone makes the accent pass go through GeckoLib again");
        }
    }
}
