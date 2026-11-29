package com.voidreclaimer.mixin;

import com.voidreclaimer.space.StormInSpace;
import de.nightstudio.light_bulb_addon_create_crafts_and__addions.block.WindTurbineBlock;
import de.nightstudio.light_bulb_addon_create_crafts_and__addions.blockentity.WindTurbineBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A wind turbine of Create: Advanced Electricity used with an empty hand in deep space says why it stands still: there is no wind there
 * ({@link StormInSpace#wind}, {@link WindInSpaceMixin}), where the addon's own line would say only "wind 0 %". Elsewhere the addon's line
 * stands. Its own {@code use}, which its {@code useItemOn} reaches, answers an empty hand on the server only, as this does.
 */
@Mixin(value = WindTurbineBlock.class, remap = false)
abstract class WindTurbineSaysNoWindMixin {
    @Inject(method = "use", at = @At("HEAD"), cancellable = true)
    private void void_reclaimer$noWindHere(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit,
                                           CallbackInfoReturnable<InteractionResult> cir) {
        if (level.isClientSide || StormInSpace.wind(level) || !player.getItemInHand(hand).isEmpty()
                || !(level.getBlockEntity(pos) instanceof WindTurbineBlockEntity)) {
            return;
        }
        player.displayClientMessage(Component.translatable("message.void_reclaimer.wind_turbine.no_wind").withStyle(ChatFormatting.AQUA), true);
        cir.setReturnValue(InteractionResult.sidedSuccess(false));
    }
}
