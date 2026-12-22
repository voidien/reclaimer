package com.voidreclaimer.mixin;

import com.voidreclaimer.flight.ThrusterFlight;
import com.voidreclaimer.space.StormInSpace;
import de.nightstudio.light_bulb_addon_create_crafts_and__addions.client.StormClient;
import de.nightstudio.light_bulb_addon_create_crafts_and__addions.weather.Storm;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The storm of Create: Advanced Electricity does not push a player in deep space or blow gusts there ({@link StormInSpace}): where its
 * client tick asks whether the level has weather, deep space answers no, which is the addon's own path for the Nether and the End. On ruined
 * Earth its push reaches a body flying on its thrusters and no other ({@link StormInSpace#pushes}), and once the Climate Shield is up the
 * answer there is no as well ({@link StormInSpace#blows}).
 */
@Mixin(value = StormClient.class, remap = false)
abstract class StormInSpaceMixin {
    @Redirect(method = "onClientTick", at = @At(value = "INVOKE",
            target = "Lde/nightstudio/light_bulb_addon_create_crafts_and__addions/weather/Storm;hasWeather(Lnet/minecraft/world/level/Level;)Z"))
    private static boolean void_reclaimer$noStormInSpace(Level level) {
        return StormInSpace.blows(level, Storm.hasWeather(level));
    }

    @Inject(method = "push", at = @At("HEAD"), cancellable = true)
    private static void void_reclaimer$noPushOnFoot(LocalPlayer player, Vec3 wind, CallbackInfo info) {
        if (!StormInSpace.pushes(player.level().dimension(), ThrusterFlight.isActive(player))) {
            info.cancel();
        }
    }
}
