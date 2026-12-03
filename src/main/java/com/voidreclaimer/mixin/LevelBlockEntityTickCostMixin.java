package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.voidreclaimer.debug.TickCost;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.TickingBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * {@code /void_reclaimer debug tickcost}'s rows of our block entity types' ticks (row n1201d-tickcost-per-blockentity): each ticker's
 * {@code tick()} in {@code Level.tickBlockEntities} is timed under its type's row while a measurement runs on the server thread. Read only.
 * With none running it reads one field ({@link TickCost#blockEntityRow}) and calls the tick as it was; on the client it does the same.
 * MixinExtras passes in an {@link Operation} on every call, on or off, which the JIT normally removes.
 */
@Mixin(Level.class)
abstract class LevelBlockEntityTickCostMixin {
    @WrapOperation(method = "tickBlockEntities",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/entity/TickingBlockEntity;tick()V"))
    private void void_reclaimer$timeBlockEntityTick(TickingBlockEntity ticker, Operation<Void> original) {
        String row = TickCost.blockEntityRow(ticker);
        if (row == null) {
            original.call(ticker);
            return;
        }
        long started = System.nanoTime();
        original.call(ticker);
        TickCost.end(row, started);
    }
}
