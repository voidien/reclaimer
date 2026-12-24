package com.voidreclaimer.mixin;

import com.simibubi.create.content.contraptions.Contraption;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.voidreclaimer.ship.MovingParts;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A contraption that has set its blocks down, for whatever reason it stopped, says where: a Docking Clamp names a docked ship's blocks by their
 * cells, and a piston that reaches its end while docked leaves them in others.
 */
@Mixin(Contraption.class)
abstract class CreateContraptionSetDownMixin {
    @Inject(method = "addBlocksToWorld", at = @At("TAIL"))
    private void void_reclaimer$hasSetDown(Level level, StructureTransform transform, CallbackInfo callback) {
        if (level instanceof ServerLevel server) {
            MovingParts.hasSetDown(server, (Contraption) (Object) this, transform);
        }
    }
}
