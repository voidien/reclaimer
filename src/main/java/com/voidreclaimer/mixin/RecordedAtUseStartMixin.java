package com.voidreclaimer.mixin;

import com.voidreclaimer.ship.RecordedChanges;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import net.neoforged.neoforge.common.CommonHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Before NeoForge starts an item use's record of block changes, what another's code left recorded is taken away
 * ({@link RecordedChanges#beforeUse}), so the use tells only its own.
 */
@Mixin(value = CommonHooks.class, remap = false)
abstract class RecordedAtUseStartMixin {
    @Inject(method = "onPlaceItemIntoWorld", at = @At("HEAD"))
    private static void void_reclaimer$dropLeftRecorded(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
        RecordedChanges.beforeUse(context.getLevel());
    }
}
