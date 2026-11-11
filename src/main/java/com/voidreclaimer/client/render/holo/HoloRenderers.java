package com.voidreclaimer.client.render.holo;

import com.voidreclaimer.api.event.RegisterHoloRenderersEvent;
import com.voidreclaimer.api.holo.HoloModeRenderer;
import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModLoader;

/**
 * How each Holo Projector mode is drawn on this client, by mode id: the built-in modes' pictures, then whatever addons register in
 * {@link RegisterHoloRenderersEvent}. Not a synced registry, so a mode the client has no renderer for falls back to its lines.
 */
public final class HoloRenderers {
    private static final Map<ResourceLocation, HoloModeRenderer> BY_MODE = new HashMap<>();

    private HoloRenderers() {
    }

    /** Fills the map once, on the main thread during client setup. */
    public static void collect() {
        BY_MODE.clear();
        HoloProjectorRenderer.builtIns(HoloRenderers::register);
        ModLoader.postEvent(new RegisterHoloRenderersEvent(HoloRenderers::register));
    }

    /**
     * Sets a mode's renderer. A second one for the same mode replaces the first, so an addon can redraw a built-in mode (the owner's
     * answer of 2026-11-11; it was an error): the last one wins, and the log says so, so two addons can't silently fight over a picture.
     * Returns the renderer it replaced, or null.
     */
    @Nullable
    static HoloModeRenderer register(ResourceLocation mode, HoloModeRenderer renderer) {
        if (mode == null || renderer == null) {
            throw new IllegalArgumentException("a holo renderer needs a mode and a renderer");
        }
        HoloModeRenderer before = BY_MODE.put(mode, renderer);
        if (before != null) {
            com.voidreclaimer.VoidReclaimer.LOGGER.info("Holo mode {}: its renderer {} was replaced by {}", mode, before.getClass().getName(), renderer.getClass().getName());
        }
        return before;
    }

    /** The mode's renderer, or null when this client has none. */
    @Nullable
    public static HoloModeRenderer get(ResourceLocation mode) {
        return BY_MODE.get(mode);
    }

    /** For tests: forgets every renderer. */
    static void clear() {
        BY_MODE.clear();
    }
}
