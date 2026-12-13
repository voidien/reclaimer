package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.voidreclaimer.space.ZeroGDrops;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;

/**
 * An item added while a body's break is removing a block in zero-G is put at rest before anything else sees it ({@link ZeroGDrops#onAdd}).
 * Wrapping the whole method runs ahead of every injection into it, Sable's included, which moves an item spawned in a ship's plot to the
 * world with the ship's speed: stilled first, the item leaves a ship's block at the ship's own speed, as the block's loot does.
 */
@Mixin(ServerLevel.class)
abstract class ZeroGDropsAddMixin {
    @WrapMethod(method = "addFreshEntity")
    private boolean void_reclaimer$contentsAtRest(Entity entity, Operation<Boolean> original) {
        ZeroGDrops.onAdd((ServerLevel) (Object) this, entity);
        return original.call(entity);
    }
}
