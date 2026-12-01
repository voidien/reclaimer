package com.voidreclaimer.mixin;

import com.voidreclaimer.space.hold.SectionChanges;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Counts the sets of a section's blocks ({@link SectionChanges}): every block set in a loaded chunk comes through the section's
 * {@code setBlockState} (the level's, a ship's plot's, the client's own copy alike), and a client's whole section from the server through
 * {@code read}. A section loaded or made anew is a new object, counted from nought. One field and one add a set.
 */
@Mixin(LevelChunkSection.class)
abstract class LevelChunkSectionChangesMixin implements SectionChanges {
    @Unique
    private int void_reclaimer$changes;

    @Override
    public int void_reclaimer$changes() {
        return void_reclaimer$changes;
    }

    @Inject(method = "setBlockState(IIILnet/minecraft/world/level/block/state/BlockState;Z)Lnet/minecraft/world/level/block/state/BlockState;",
            at = @At("HEAD"))
    private void void_reclaimer$countSet(int x, int y, int z, BlockState state, boolean useLocks, CallbackInfoReturnable<BlockState> cir) {
        void_reclaimer$changes++;
    }

    @Inject(method = "read", at = @At("HEAD"))
    private void void_reclaimer$countRead(FriendlyByteBuf buffer, CallbackInfo ci) {
        void_reclaimer$changes++;
    }
}
