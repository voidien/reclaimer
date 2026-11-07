package com.voidreclaimer.api.holo;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;

/**
 * Draws a Holo Projector's picture for one {@link HoloMode}, on the client. Registered by the mode's id in
 * {@link com.voidreclaimer.api.event.RegisterHoloRenderersEvent}; a mode with none shows its lines, or "NO RENDERER" when it has none,
 * so a mode an addon adds only on the server still reads.
 *
 * <p><b>Client only:</b> refer to it only from client code. The pose stands at the block's corner, as a block entity renderer's does.
 * Draw into the frame's shared buffers (no {@code endBatch}, no {@code Tesselator}), at full brightness, with every alpha times
 * {@link HoloPicture#flicker()}, and pop what you push.
 *
 * <p>A built-in renderer draws its picture only from the picture the projector hands it; handed a {@link HoloPicture} of your own, it
 * shows that picture's lines instead.
 */
@FunctionalInterface
public interface HoloModeRenderer {
    void render(HoloPicture picture, PoseStack pose, MultiBufferSource buffers);
}
