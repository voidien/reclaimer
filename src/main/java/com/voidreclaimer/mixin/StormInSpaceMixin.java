package com.voidreclaimer.mixin;

import com.voidreclaimer.space.StormInSpace;
import de.nightstudio.light_bulb_addon_create_crafts_and__addions.client.StormClient;
import de.nightstudio.light_bulb_addon_create_crafts_and__addions.weather.Storm;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * The storm of Create: Advanced Electricity blows no gusts in deep space ({@link StormInSpace}): where its client tick asks whether the
 * level has weather, deep space answers no, which is the addon's own path for the Nether and the End. On ruined Earth the answer is no as
 * well once the Climate Shield is up ({@link StormInSpace#blows}).
 */
@Mixin(value = StormClient.class, remap = false)
abstract class StormInSpaceMixin {
    @Redirect(method = "onClientTick", at = @At(value = "INVOKE",
            target = "Lde/nightstudio/light_bulb_addon_create_crafts_and__addions/weather/Storm;hasWeather(Lnet/minecraft/world/level/Level;)Z"))
    private static boolean void_reclaimer$noStormInSpace(Level level) {
        return StormInSpace.blows(level, Storm.hasWeather(level));
    }
}
