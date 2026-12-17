package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.voidreclaimer.space.ItemSleep;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A sleeping loose item ({@link ItemSleep}) takes a light tick in place of vanilla's, but on its full ticks: its age counts, so it despawns
 * on time and a client's spin keeps turning, its pickup delay counts down, and the despawn check runs (NeoForge's expiry event included).
 * An item's own {@code onEntityItemUpdate} still runs first each tick, as in vanilla's, so an addon item that works there is not slowed,
 * and so does the check of the blocks it is in ({@code entityInside}), which a move would run: a funnel, a belt, a pressure plate or a
 * portal reached by a sleeping item takes it at once. Its move, drag, merge and base tick wait for the full tick; an item that needs every
 * tick goes in {@code #void_reclaimer:stays_awake}. Both sides, as vanilla's tick. Also keeps each item's sleep, never saved.
 */
@Mixin(ItemEntity.class)
abstract class ItemSleepMixin implements ItemSleep.Sleeper {
    @Shadow
    private int age;
    @Shadow
    private int pickupDelay;

    @Unique
    private final ItemSleep.Clock void_reclaimer$sleep = new ItemSleep.Clock();

    @Override
    public ItemSleep.Clock void_reclaimer$sleepClock() {
        return void_reclaimer$sleep;
    }

    /**
     * A sleeping item's full tick looks for neighbours to merge with, where vanilla's still item looks on one tick in 40 ({@code tickCount
     * % 40}), which a full tick seldom meets: two sleeping items left side by side would hardly ever merge.
     */
    @ModifyExpressionValue(method = "tick", at = @At(value = "CONSTANT", args = "intValue=40"))
    private int void_reclaimer$mergeOnAFullTick(int every) {
        return ItemSleep.asleep((ItemEntity) (Object) this) ? 1 : every;
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void void_reclaimer$sleepInZeroG(CallbackInfo ci) {
        ItemEntity self = (ItemEntity) (Object) this;
        if (!ItemSleep.dozes(self)) {
            return;
        }
        ci.cancel();
        if (self.getItem().onEntityItemUpdate(self)) {
            return;
        }
        if (self.getItem().isEmpty()) {
            self.discard();
            return;
        }
        if (pickupDelay > 0 && pickupDelay != 32767) {
            pickupDelay--;
        }
        if (age != -32768) {
            age++;
        }
        if (!self.level().isClientSide && age >= self.lifespan) {
            // As vanilla's tick: the expiry event may lengthen its life; age is a short in the save, so the lifespan stays under its top.
            self.lifespan = Mth.clamp(self.lifespan + net.neoforged.neoforge.event.EventHooks.onItemExpire(self), 0, Short.MAX_VALUE - 1);
            if (age >= self.lifespan) {
                self.discard();
                return;
            }
        }
        ((EntityInsideBlocksInvoker) self).void_reclaimer$tryCheckInsideBlocks();
    }
}
