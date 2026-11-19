package com.voidreclaimer.mixin;

import net.minecraft.client.gui.screens.DeathScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * The death screen's count of ticks since it was built, which greys its buttons for the first second, for
 * {@code client/screen/DeathScreenCores}: rebuilt when a core's charges change, it keeps the buttons as they were.
 */
@Mixin(DeathScreen.class)
public interface DeathScreenAccessor {
    @Accessor("delayTicker")
    int void_reclaimer$delayTicker();

    @Accessor("delayTicker")
    void void_reclaimer$setDelayTicker(int ticks);
}
