package com.voidreclaimer.client.render.holo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.voidreclaimer.VoidReclaimer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.voidreclaimer.api.holo.HoloModeRenderer;
import com.voidreclaimer.api.holo.HoloPicture;
import com.voidreclaimer.api.holo.HoloProjector;
import com.voidreclaimer.display.HoloDisplay;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** The client's map of Holo Projector mode renderers, without a client. */
class HoloRenderersTest {
    @AfterEach
    void forget() {
        HoloRenderers.clear();
    }

    /** Every built-in mode id in {@link HoloDisplay.Mode}, read from its constants so a new one can't be missed. */
    private static Set<ResourceLocation> builtInModes() throws IllegalAccessException {
        Set<ResourceLocation> ids = new HashSet<>();
        for (Field field : HoloDisplay.Mode.class.getFields()) {
            if (Modifier.isStatic(field.getModifiers()) && field.getType() == ResourceLocation.class) {
                ids.add((ResourceLocation) field.get(null));
            }
        }
        return ids;
    }

    @Test
    void everyBuiltInModeHasAPicture() throws IllegalAccessException {
        Map<ResourceLocation, HoloModeRenderer> found = new HashMap<>();
        HoloProjectorRenderer.builtIns((id, renderer) -> {
            if (found.put(id, renderer) != null) {
                throw new AssertionError("two built-in renderers for " + id);
            }
        });
        Set<ResourceLocation> modes = builtInModes();
        assertEquals(7, modes.size(), "the scan of HoloDisplay.Mode found " + modes);
        assertEquals(modes, found.keySet());
    }

    @Test
    void anAddonsModeIsDrawnByItsOwnRenderer() {
        ResourceLocation tally = ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "tally");
        HoloModeRenderer renderer = (picture, pose, buffers) -> { };
        assertNull(HoloRenderers.get(tally), "a mode with no renderer falls back to its lines");
        HoloRenderers.register(tally, renderer);
        assertSame(renderer, HoloRenderers.get(tally));
    }

    @Test
    void aSecondRendererForAModeReplacesTheFirst() {
        HoloProjectorRenderer.builtIns(HoloRenderers::register);
        HoloModeRenderer builtIn = HoloRenderers.get(HoloDisplay.Mode.GLOBE);
        HoloModeRenderer other = (picture, pose, buffers) -> { };
        HoloModeRenderer last = (picture, pose, buffers) -> { };
        assertSame(builtIn, HoloRenderers.register(HoloDisplay.Mode.GLOBE, other), "it hands back the built-in picture it replaced");
        assertSame(other, HoloRenderers.get(HoloDisplay.Mode.GLOBE), "an addon redraws a built-in mode");
        assertSame(other, HoloRenderers.register(HoloDisplay.Mode.GLOBE, last));
        assertSame(last, HoloRenderers.get(VoidReclaimer.id("globe")), "the last one wins");
        assertThrows(IllegalArgumentException.class, () -> HoloRenderers.register(HoloDisplay.Mode.GLOBE, null));
    }

    /** An addon's picture that wraps ours, say: a built-in renderer draws its lines instead of failing on a cast. */
    @Test
    void aBuiltInHandedAnotherPictureDrawsItsLines() {
        Map<ResourceLocation, HoloModeRenderer> found = new HashMap<>();
        HoloProjectorRenderer.builtIns(found::put);
        for (Map.Entry<ResourceLocation, HoloModeRenderer> entry : found.entrySet()) {
            Foreign shown = new Foreign(List.of("hello"));
            entry.getValue().render(shown, null, null);
            assertEquals(List.of("hello"), shown.drawn, entry.getKey() + " drew the other picture's lines");
            Foreign blank = new Foreign(List.of());
            entry.getValue().render(blank, null, null);
            assertNull(blank.drawn, entry.getKey() + " drew nothing for a picture with no lines");
        }
    }

    /** A picture that is not the projector renderer's own; it remembers the lines it was asked to draw. */
    private static final class Foreign implements HoloPicture {
        private final List<String> lines;
        List<String> drawn;

        Foreign(List<String> lines) {
            this.lines = lines;
        }

        @Override public HoloProjector projector() { return null; }
        @Override public List<String> lines() { return lines; }
        @Override public int color() { return 0xFFFFFF; }
        @Override public float size() { return 1; }
        @Override public float height() { return 1; }
        @Override public boolean billboard() { return true; }
        @Override public float time() { return 0; }
        @Override public float partialTick() { return 0; }
        @Override public float flicker() { return 1; }
        @Override public float spin() { return 0; }
        @Override public void raise(PoseStack pose, MultiBufferSource buffers) { }

        @Override
        public void drawLines(List<String> lines, float height, PoseStack pose, MultiBufferSource buffers) {
            drawn = lines;
        }
    }
}
