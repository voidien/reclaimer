package com.voidreclaimer.api.holo;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.minecraft.client.renderer.MultiBufferSource;

/** One frame of a Holo Projector's picture, as a {@link HoloModeRenderer} draws it. <b>Client only.</b> */
public interface HoloPicture {
    /** The projector, as the client has it: its mode, its setting ({@code subject()}) and where it stands. */
    HoloProjector projector();

    /** The lines shown, as the mode or a player wrote them; empty for none. */
    List<String> lines();

    /** The projector's colour, {@code 0xRRGGBB}. */
    int color();

    /** The side of a model's or a globe's picture at the projector's scale, in blocks. */
    float size();

    /** How far above the block the picture floats, in blocks. */
    float height();

    /** Whether a flat picture turns to face the viewer, or stands along the block's facing. */
    boolean billboard();

    /** The game time with the partial tick, for animation. */
    float time();

    float partialTick();

    /** The hologram's flicker, 0 to 1: every alpha is multiplied by it. */
    float flicker();

    /** How far a model has turned, in degrees about the vertical, as the built-in models turn. */
    float spin();

    /**
     * Draws the beam from the block up to the picture, then moves the pose to the picture's middle, {@link #size()} across: where a model
     * is drawn. Push the pose before and pop it after.
     */
    void raise(PoseStack pose, MultiBufferSource buffers);

    /** Draws lines on a panel, as the text mode does, starting {@code height} blocks above the block. */
    void drawLines(List<String> lines, float height, PoseStack pose, MultiBufferSource buffers);
}
