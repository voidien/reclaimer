package com.voidreclaimer.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Whether a living thing holds jump, which vanilla keeps to itself, for a held climber going up a ladder ({@code Holds.walkPlayer}). */
@Mixin(LivingEntity.class)
public interface LivingEntityJumpingAccessor {
    @Accessor("jumping")
    boolean void_reclaimer$jumping();
}
