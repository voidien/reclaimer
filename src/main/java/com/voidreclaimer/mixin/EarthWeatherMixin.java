package com.voidreclaimer.mixin;

import com.voidreclaimer.earth.RuinedEarth;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * No vanilla rain or thunder on ruined Earth (the Lightning Calls page, row {@code n1119h-light-vanilla}, answered as recommended
 * 2026-11-19). Earth has skylight, so its level would follow the overworld's weather, which cycles though nobody is there: a healed
 * sector, being plains, would get vanilla rain, vanilla lightning and its fire whenever the overworld storms. Earth's weather is the
 * mod's own (the Acid Drizzle, the space weather kinds), so its rain and thunder stay at none: {@code isRaining()} and
 * {@code isThundering()} read false, no vanilla bolt is spawned, and no rain packet goes to its players.
 */
@Mixin(ServerLevel.class)
abstract class EarthWeatherMixin {
    @Inject(method = "advanceWeatherCycle", at = @At("HEAD"), cancellable = true)
    private void void_reclaimer$noVanillaWeatherOnEarth(CallbackInfo ci) {
        ServerLevel level = (ServerLevel) (Object) this;
        if (RuinedEarth.is(level)) {
            level.setRainLevel(0.0F);
            level.setThunderLevel(0.0F);
            ci.cancel();
        }
    }
}
