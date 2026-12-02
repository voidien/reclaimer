package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.voidreclaimer.space.ItemRest;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A still loose item in deep space counts as on the ground for vanilla's test of whether it moves this tick ({@link ItemRest}), so it
 * moves one tick in four as a still item on a floor does. Only that first test is changed: the item's friction and bounce, read after it,
 * still see that nothing is under it. Both sides, as vanilla's own rule.
 */
@Mixin(ItemEntity.class)
abstract class ItemRestMixin {
    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/item/ItemEntity;onGround()Z", ordinal = 0))
    private boolean void_reclaimer$restInZeroG(boolean onGround) {
        return onGround || ItemRest.rests((ItemEntity) (Object) this);
    }
}
