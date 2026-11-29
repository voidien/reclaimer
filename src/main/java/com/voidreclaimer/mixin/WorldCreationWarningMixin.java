package com.voidreclaimer.mixin;

import com.mojang.serialization.Lifecycle;
import com.voidreclaimer.client.screen.ExperimentalWarning;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldOpenFlows;
import net.minecraft.world.flag.FeatureFlags;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Creates a world without vanilla's "Experimental Settings" warning when only datapack registries made it experimental
 * ({@link ExperimentalWarning}). {@code confirmWorldCreation} is the one place the warning is raised for a new world, and no event
 * reaches it; vanilla runs {@code loadWorld} itself when the warning is skipped, so this does the same and returns.
 */
@Mixin(WorldOpenFlows.class)
abstract class WorldCreationWarningMixin {
    @Inject(method = "confirmWorldCreation", at = @At("HEAD"), cancellable = true)
    private static void void_reclaimer$skipExperimentalWarning(
            Minecraft minecraft, CreateWorldScreen screen, Lifecycle lifecycle, Runnable loadWorld, boolean skipWarnings, CallbackInfo ci) {
        boolean experimentsChosen = FeatureFlags.isExperimental(screen.getUiState().getSettings().dataConfiguration().enabledFeatures());
        if (!skipWarnings && ExperimentalWarning.skip(lifecycle, experimentsChosen)) {
            loadWorld.run();
            ci.cancel();
        }
    }
}
