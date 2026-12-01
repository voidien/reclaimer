package com.voidreclaimer.mixin;

import com.voidreclaimer.registry.KeepsUnread;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.SavedStacks;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.PatchedDataComponentMap;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A block that keeps what it can't read ({@link KeepsUnread}), set down from an item whose {@code void_reclaimer:kept_unread} carries a key
 * it has no list for, keeps that key ({@link SavedStacks#keepOtherKeys}; known issue kept-unread-other-keys). Only after
 * {@code applyComponents} has finished can a block entity's own components be set, as it replaces them last; every other block entity
 * passes through on one type check.
 */
@Mixin(BlockEntity.class)
abstract class BlockEntityKeptKeysMixin {
    @Inject(method = "applyComponents", at = @At("RETURN"))
    private void void_reclaimer$keepOtherKeys(DataComponentMap prototype, DataComponentPatch patch, CallbackInfo ci) {
        if ((Object) this instanceof KeepsUnread keeps) {
            SavedStacks.keepOtherKeys((BlockEntity) (Object) this, keeps,
                    PatchedDataComponentMap.fromPatch(prototype, patch).get(ModDataComponents.KEPT_UNREAD.get()));
        }
    }
}
