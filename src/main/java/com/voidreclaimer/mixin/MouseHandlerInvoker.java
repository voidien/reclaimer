package com.voidreclaimer.mixin;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Vanilla's cursor callback, so {@code /vrclient camcheck} ({@code client/debug/CamCheck}) moves the cursor the way GLFW does: the
 * movement is gathered and turned into the player's turn on the next frame by vanilla's own sensitivity, NeoForge's turn event, the orbit
 * camera's read of the cursor and our turn hooks ({@link HeldTurnMixin}). Client only; nothing else calls it.
 */
@Mixin(MouseHandler.class)
public interface MouseHandlerInvoker {
    @Invoker("onMove")
    void void_reclaimer$onMove(long window, double x, double y);
}
