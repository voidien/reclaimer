package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.voidreclaimer.debug.TickCost;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;

/**
 * {@code /void_reclaimer debug tickcost}'s rows of every entity type's ticks (row n1201f-entity-tick-cost): {@code tickNonPassenger},
 * which the level's entity loop runs through {@code guardEntityTick} for each entity that rides nothing, is timed under the entity's type
 * while a measurement runs on the server thread, with NeoForge's entity tick events and its passengers' ticks inside it. Read only. With
 * none running it reads one field ({@link TickCost#entityRow}) and calls the tick as it was, plus the {@link Operation} MixinExtras
 * passes in on every call, on or off, which the JIT normally removes.
 */
@Mixin(ServerLevel.class)
abstract class ServerLevelEntityTickCostMixin {
    @WrapMethod(method = "tickNonPassenger")
    private void void_reclaimer$timeEntityTick(Entity entity, Operation<Void> original) {
        String row = TickCost.entityRow(entity);
        if (row == null) {
            original.call(entity);
            return;
        }
        long started = System.nanoTime();
        original.call(entity);
        TickCost.end(row, started);
    }
}
