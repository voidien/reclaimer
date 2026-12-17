package com.voidreclaimer.mixin;

import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Vanilla's check of the blocks an entity is in ({@code entityInside}: a funnel, a belt, a pressure plate, a portal), which a moving entity
 * runs at the end of each move: a sleeping item ({@code space/ItemSleep}) takes no move on its light ticks, so it runs the check itself.
 */
@Mixin(Entity.class)
public interface EntityInsideBlocksInvoker {
    @Invoker("tryCheckInsideBlocks")
    void void_reclaimer$tryCheckInsideBlocks();
}
