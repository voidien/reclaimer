package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.voidreclaimer.space.hold.Holds;
import java.util.Optional;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import org.apache.commons.lang3.tuple.Pair;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Vanilla's in-a-block screen (the block's texture over the whole view) looks for its block at a body's world-upright eyes; a held body
 * sees by its eyes in its frame ({@link Holds#eyeBlock}), so it gets the screen of the block those are in, and none where they are clear
 * though its world-upright eyes are in a ceiling it stands on (known issue since held-ceiling-screen, 2026-11-19; it replaces
 * {@code HeldCamera}'s cancel of the screen, which could only hide it). A body that is not held is vanilla's.
 */
@Mixin(ScreenEffectRenderer.class)
public abstract class ScreenEffectRendererMixin {
    @ModifyReturnValue(method = "getOverlayBlock", at = @At("RETURN"))
    private static Pair<BlockState, BlockPos> void_reclaimer$byHeldEyes(Pair<BlockState, BlockPos> vanilla, Player player) {
        Optional<BlockPos> held = Holds.eyeBlock(player);
        if (held == null) {
            return vanilla;
        }
        return held.map(pos -> Pair.of(player.level().getBlockState(pos), pos)).orElse(null);
    }
}
