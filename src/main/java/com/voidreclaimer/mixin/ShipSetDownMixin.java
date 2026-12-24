package com.voidreclaimer.mixin;

import com.voidreclaimer.control.SetDowns;
import com.voidreclaimer.link.ShipWrites;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.simulated_team.simulated.util.SimAssemblyHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Notes where a ship's blocks go as Simulated lays them down ({@link SetDowns}, and {@link ShipWrites} for the crash after it), whoever asked for it: a station, a clamp or a Physics Assembler. */
@Mixin(value = SimAssemblyHelper.class, remap = false)
abstract class ShipSetDownMixin {
    @Inject(method = "disassembleSubLevel", at = @At("HEAD"))
    private static void void_reclaimer$noteSetDown(Level level, SubLevel subLevel, BlockPos from, BlockPos to, Rotation rotation, boolean flag, CallbackInfo ci) {
        if (level instanceof ServerLevel server && subLevel instanceof ServerSubLevel ship) {
            SetDowns.note(server, ship, from, to, rotation);
            ShipWrites.setDown(server, ship, to);
        }
    }
}
