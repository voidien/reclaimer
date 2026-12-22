package com.voidreclaimer.mixin;

import com.voidreclaimer.space.StormInSpace;
import de.nightstudio.light_bulb_addon_create_crafts_and__addions.weather.Storm;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * The storm's wind sound fades out in deep space, and on ruined Earth once the Climate Shield is up, as it does where the addon itself
 * finds no weather ({@link StormInSpace}, {@link StormInSpaceMixin}): a body that flies from Earth into space mid-storm stops hearing it.
 */
@Mixin(targets = "de.nightstudio.light_bulb_addon_create_crafts_and__addions.client.StormClient$WindSound", remap = false)
abstract class StormSoundInSpaceMixin {
    @Redirect(method = "tick", at = @At(value = "INVOKE",
            target = "Lde/nightstudio/light_bulb_addon_create_crafts_and__addions/weather/Storm;hasWeather(Lnet/minecraft/world/level/Level;)Z"))
    private boolean void_reclaimer$noWindSoundInSpace(Level level) {
        return StormInSpace.blows(level, Storm.hasWeather(level));
    }
}
