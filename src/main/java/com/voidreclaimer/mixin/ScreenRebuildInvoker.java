package com.voidreclaimer.mixin;

import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Builds a screen's widgets again, firing NeoForge's init events, without {@code Screen.init}'s narration of the whole screen, for
 * {@code client/screen/DeathScreenCores}, whose cards are rebuilt when a core's charges change.
 */
@Mixin(Screen.class)
public interface ScreenRebuildInvoker {
    @Invoker("rebuildWidgets")
    void void_reclaimer$rebuildWidgets();
}
