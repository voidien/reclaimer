package com.voidreclaimer.api.relic;

import javax.annotation.Nullable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/** A block the Salvage Tool takes out whole, where anything else would break it. */
public interface SalvagedWhole {
    /** What the Salvage Tool takes out of this block. */
    ItemStack salvaged(@Nullable BlockEntity entity);
}
