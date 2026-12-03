package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.voidreclaimer.debug.SectionWatch;
import com.voidreclaimer.space.hold.SectionChanges;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Counts the changes of a section's blocks ({@link SectionChanges}): every block set in a loaded chunk comes through the section's
 * {@code setBlockState} (the level's, a ship's plot's, the client's own copy alike), and a client's whole section from the server through
 * {@code read}. A set that leaves the state it found (a block set again to what it was, every tick by some machines) is no change and is
 * not counted, so it never wakes a resting body. A section loaded or made anew is a new object, counted from nought. One field and one
 * compare a set, with nothing made: the hook hands the old state back as it came. A set that changed a block also reads one static field
 * and compares it with this section ({@code debug section watch}, {@link SectionWatch}): only the watched section's own sets go further.
 */
@Mixin(LevelChunkSection.class)
abstract class LevelChunkSectionChangesMixin implements SectionChanges {
    @Unique
    private int void_reclaimer$changes;

    @Override
    public int void_reclaimer$changes() {
        return void_reclaimer$changes;
    }

    @ModifyReturnValue(method = "setBlockState(IIILnet/minecraft/world/level/block/state/BlockState;Z)Lnet/minecraft/world/level/block/state/BlockState;",
            at = @At("RETURN"))
    private BlockState void_reclaimer$countSet(BlockState old, @Local(argsOnly = true) BlockState state,
            @Local(argsOnly = true, ordinal = 0) int x, @Local(argsOnly = true, ordinal = 1) int y, @Local(argsOnly = true, ordinal = 2) int z) {
        // Each block state is one object, so a set to the state already there gives back that very object.
        if (old != state) {
            void_reclaimer$changes++;
            // debug section watch: one static field and one compare a change; only the watched section object goes on (SectionWatch).
            if (SectionWatch.watched == (Object) this) {
                SectionWatch.saw((LevelChunkSection) (Object) this, x, y, z, old, state);
            }
        }
        return old;
    }

    @Inject(method = "read", at = @At("HEAD"))
    private void void_reclaimer$countRead(FriendlyByteBuf buffer, CallbackInfo ci) {
        void_reclaimer$changes++;
    }
}
