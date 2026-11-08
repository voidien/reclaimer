package com.voidreclaimer.mixin;

import com.voidreclaimer.client.camera.HeldPick;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A held body's crosshair points from its eyes along its frame's up ({@link HeldPick}); vanilla's pick stands for everyone else. */
@Mixin(GameRenderer.class)
public abstract class HeldPickMixin {
    @Inject(method = "pick(F)V", at = @At("TAIL"))
    private void void_reclaimer$pickHeld(float partial, CallbackInfo info) {
        Minecraft mc = Minecraft.getInstance();
        HitResult held = HeldPick.pick(mc, partial);
        if (held != null) {
            mc.hitResult = held;
            mc.crosshairPickEntity = HeldPick.entityOf(held);
        }
    }
}
