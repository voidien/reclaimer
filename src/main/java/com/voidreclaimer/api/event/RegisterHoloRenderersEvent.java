package com.voidreclaimer.api.event;

import com.voidreclaimer.api.holo.HoloModeRenderer;
import java.util.function.BiConsumer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.Event;
import net.neoforged.fml.event.IModBusEvent;

/**
 * <b>Client only</b>, on the mod bus, once during client setup: say how each of your Holo Projector modes
 * ({@code void_reclaimer:holo_mode}) is drawn. The renderers are kept on the client by mode id and never synced, so a mode registered
 * only on the server, or one whose addon is gone, shows its lines instead (or "NO RENDERER" when it has none). One renderer per mode:
 * a second one for the same id replaces the one before it, a built-in mode's too, with a line in the log (the last one wins).
 */
public class RegisterHoloRenderersEvent extends Event implements IModBusEvent {
    private final BiConsumer<ResourceLocation, HoloModeRenderer> sink;

    public RegisterHoloRenderersEvent(BiConsumer<ResourceLocation, HoloModeRenderer> sink) {
        this.sink = sink;
    }

    /** Draws the mode {@code mode} with {@code renderer} from now on. */
    public void register(ResourceLocation mode, HoloModeRenderer renderer) {
        sink.accept(mode, renderer);
    }
}
