package com.voidreclaimer.mixin;

import com.voidreclaimer.body.InventoryLock;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.wrapper.PlayerMainInvWrapper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * NeoForge's player item handler fills one slot at a time, past {@code InventoryLockMixin}: {@code ItemHandlerHelper.giveItemToPlayer}
 * uses it, and so can any addon. Here a slot {@link InventoryLock#keepsOut} refuses the item, so a locked slot takes nothing new
 * and the hand holding a tool takes an item only when nothing else is free, as with {@code Inventory#add}. What no slot takes,
 * {@code giveItemToPlayer} drops at the player; a direct caller gets it back. Only {@code insertItem} is covered:
 * {@code setStackInSlot} and {@code isItemValid} are not.
 */
@Mixin(PlayerMainInvWrapper.class)
public abstract class PlayerInvLockMixin {
    @Inject(method = "insertItem", at = @At("HEAD"), cancellable = true)
    private void void_reclaimer$keepOut(int slot, ItemStack stack, boolean simulate, CallbackInfoReturnable<ItemStack> cir) {
        if (InventoryLock.keepsOut(((PlayerMainInvWrapper) (Object) this).getInventoryPlayer(), slot)) {
            cir.setReturnValue(stack);
        }
    }
}
