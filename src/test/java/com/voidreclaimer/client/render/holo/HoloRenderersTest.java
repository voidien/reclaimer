package com.voidreclaimer.client.render.holo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.holo.HoloModeRenderer;
import com.voidreclaimer.display.HoloDisplay;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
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
    void aSecondRendererForAModeIsRefused() {
        HoloProjectorRenderer.builtIns(HoloRenderers::register);
        HoloModeRenderer other = (picture, pose, buffers) -> { };
        assertThrows(IllegalStateException.class, () -> HoloRenderers.register(HoloDisplay.Mode.GLOBE, other));
        assertThrows(IllegalStateException.class, () -> HoloRenderers.register(VoidReclaimer.id("map"), other));
    }
}
