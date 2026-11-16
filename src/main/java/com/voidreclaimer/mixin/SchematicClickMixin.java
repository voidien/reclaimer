package com.voidreclaimer.mixin;

import com.simibubi.create.content.schematics.client.SchematicHandler;
import com.voidreclaimer.blueprint.SchematicClicks;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Lets a right-click with a deployed schematic reach a block that takes one (the Blueprint Printer), as Create lets it reach its own
 * Schematicannon: Create's {@code SchematicHandler.onMouseInput} would hand it to its schematic tools and cancel it ({@link SchematicClicks}).
 * A sneaking click is Create's already, and goes on as before.
 */
@Mixin(value = SchematicHandler.class, remap = false)
abstract class SchematicClickMixin {
    @Inject(method = "onMouseInput", at = @At("HEAD"), cancellable = true)
    private void void_reclaimer$takesSchematics(int button, boolean pressed, CallbackInfoReturnable<Boolean> info) {
        if (!pressed || button != 1) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.player.isShiftKeyDown()) {
            return;
        }
        if (mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                && SchematicClicks.takes(mc.player.getItemInHand(InteractionHand.MAIN_HAND), mc.level.getBlockState(hit.getBlockPos()))) {
            info.setReturnValue(false);
        }
    }
}
