package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.voidreclaimer.space.DimensionLock;
import java.util.Set;
import net.minecraft.server.commands.TeleportCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.RelativeMovement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A cross-dimension {@code /tp} into a dimension {@link DimensionLock} keeps the entity out of fails with the lock's line. Without it
 * the lock cancelled the dimension change and vanilla's {@code TeleportCommand} still said "Teleported ...", as it sends its line after
 * the loop whatever {@code teleportTo} returned (a known issue since 2026-11-19, fixed 2026-11-28). Thrown where vanilla throws its own
 * "Invalid position for teleport", just before the move, so targets before this one in a many-target {@code /tp} have moved, as with
 * that error. A {@code /tp} within one dimension is never refused: the lock is about getting in.
 */
@Mixin(TeleportCommand.class)
public abstract class TeleportCommandLockMixin {
    @WrapOperation(method = "performTeleport", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;teleportTo(Lnet/minecraft/server/level/ServerLevel;DDDLjava/util/Set;FF)Z"))
    private static boolean void_reclaimer$refuseLocked(Entity entity, ServerLevel level, double x, double y, double z, Set<RelativeMovement> relative,
            float yaw, float pitch, Operation<Boolean> original) throws CommandSyntaxException {
        if (entity.level().dimension() != level.dimension() && DimensionLock.refuses(entity, level.dimension())) {
            throw DimensionLock.LOCKED.create();
        }
        return original.call(entity, level, x, y, z, relative, yaw, pitch);
    }
}
