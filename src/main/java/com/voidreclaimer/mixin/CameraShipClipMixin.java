package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.voidreclaimer.client.camera.HelmCamera;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The third-person camera's pull-in rays ({@code Camera.getMaxZoom}) pass through the ship whose Helm the camera's entity sits at:
 * Sable makes them hit ships, so a pilot's camera was dragged onto their own hull (the owner's report of 2026-12-13). Other blocks
 * still stop it ({@link HelmCamera#passOwnShip}).
 */
@Mixin(Camera.class)
abstract class CameraShipClipMixin {
    @Shadow
    private Entity entity;

    @ModifyExpressionValue(method = "getMaxZoom", at = @At(value = "NEW", target = "net/minecraft/world/level/ClipContext"))
    private ClipContext void_reclaimer$passOwnShip(ClipContext context) {
        return HelmCamera.passOwnShip(context, entity);
    }
}
